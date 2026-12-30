package dev.nevervisuals.implement.features.draggables;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundCooldownPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.event.events.packet.PacketEvent;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.animation.Animation;
import dev.nevervisuals.api.system.animation.Direction;
import dev.nevervisuals.api.system.animation.implement.DecelerateAnimation;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.pipeline.HudRenderPipeline;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.other.StopWatch;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.base.util.render.Render2DUtil;
import dev.nevervisuals.implement.menu.styled.UiIcons;

/**
 * Unified 1:1 obsidian Cooldowns HUD.
 */
public class CoolDowns extends AbstractDraggable {
   public final List<CoolDown> list = new ArrayList<>();

   public static CoolDowns getInstance() {
      return Instance.getDraggable(CoolDowns.class);
   }

   public CoolDowns() {
      super("CoolDowns", 120, 10, 128, 40, true);
   }

   @Override
   public boolean visible() {
      return !this.list.isEmpty() || PlayerIntersectionUtil.isChatOrMenu(mc.screen);
   }

   @Override
   public void tick() {
      this.list.removeIf(c -> c.anim.isFinished(Direction.BACKWARDS));
      if (mc.player != null && !this.list.isEmpty()) {
         for (CoolDown c : this.list) {
            if (!mc.player.getCooldowns().isOnCooldown(c.stack)) {
               c.anim.setDirection(Direction.BACKWARDS);
            }
         }
      }
   }

   @Override
   public void packet(PacketEvent e) {
      if (PlayerIntersectionUtil.nullCheck()) {
         return;
      }
      switch (e.getPacket()) {
         case ClientboundCooldownPacket c -> {
            Item item = (Item)BuiltInRegistries.ITEM.getValue(c.cooldownGroup());
            for (CoolDown cd : this.list) {
               if (cd.stack.getItem().equals(item)) {
                  cd.anim.setDirection(Direction.BACKWARDS);
               }
            }
            if (c.duration() != 0) {
               ItemStack stack = this.findItemStack(item);
               long totalMs = Math.max(50L, c.duration() * 50L);
               this.list.add(new CoolDown(stack, new StopWatch().setMs(-totalMs), new DecelerateAnimation().setMs(150).setValue(1.0), totalMs));
            }
         }
         case ClientboundRespawnPacket ignored -> this.list.clear();
         default -> {}
      }
   }

   private ItemStack findItemStack(Item item) {
      if (mc.player == null) {
         return item.getDefaultInstance();
      }
      if (mc.player.getMainHandItem().getItem().equals(item)) {
         return mc.player.getMainHandItem();
      }
      if (mc.player.getOffhandItem().getItem().equals(item)) {
         return mc.player.getOffhandItem();
      }
      for (ItemStack stack : mc.player.getInventory().getNonEquipmentItems()) {
         if (stack.getItem().equals(item)) {
            return stack;
         }
      }
      return item.getDefaultInstance();
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      Matrix3x2fStack matrix = context.pose();
      FontRenderer rowFont = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);
      FontRenderer timeFont = Fonts.getSize(10, Fonts.Type.SF_BOLD);
      boolean showHeader = dev.nevervisuals.implement.features.modules.hud.CoolDowns.getInstance().getShowHeader().isValue();
      float headerH = showHeader ? HudStyleRenderer.getFramedHeaderHeight() : 0.0F;
      float rowH = 16.0F;

      boolean preview = this.list.isEmpty() && PlayerIntersectionUtil.isChatOrMenu(mc.screen);
      float w = 126.0F;
      float rowsH = 0.0F;
      if (preview) {
         w = Math.max(w, 26.0F + rowFont.getStringWidth("Item Name") + 14.0F + timeFont.getStringWidth("0.0s") + 12.0F);
         rowsH = rowH;
      } else {
         for (CoolDown c : this.list) {
            float anim = c.anim.getOutput().floatValue();
            long remMs = Math.max(0L, -c.time.elapsedTime());
            String dur = formatSeconds(remMs);
            String name = c.stack.getHoverName().getString();
            w = Math.max(w, 26.0F + rowFont.getStringWidth(name) + 14.0F + timeFont.getStringWidth(dur) + 12.0F);
            rowsH += rowH * anim;
         }
      }

      float topPad = showHeader ? headerH + 3.0F : 4.0F;
      float h = Math.max(showHeader ? headerH + 4.0F : 22.0F, topPad + rowsH + (rowsH > 0.0F ? 4.0F : 0.0F));
      this.setWidth(Math.round(w));
      this.setHeight(Math.round(h));

      float x = this.getX();
      float y = this.getY();
      if (showHeader) {
         HudStyleRenderer.drawList(matrix, x, y, w, h, "Cooldowns", UiIcons.HUD_COOLDOWNS);
      } else {
         HudStyleRenderer.drawPanel(matrix, x, y, w, h);
      }

      float cy = y + topPad;
      if (preview) {
         ItemStack pearl = Items.ENDER_PEARL.getDefaultInstance();
         float ry = cy;
         HudRenderPipeline.getInstance().recordVanilla(
            () -> Render2DUtil.defaultDrawStack(context, pearl, x + 7.0F, ry + 3.0F, false, false, 0.62F),
            HudRenderPipeline.VanillaLayer.AFTER_RECT
         );
         rowFont.drawLeftInRow(matrix, "Ender Pearl", x + 22.0F, ry, rowH, HudStyleRenderer.getTextColor());
         String dur = "5.9s";
         float dw = timeFont.getStringWidth(dur);
         timeFont.drawLeftInRow(matrix, dur, x + w - 9.0F - dw, ry, rowH, HudStyleRenderer.getSubTextColor());
         return;
      }

      for (CoolDown cd : this.list) {
         float anim = cd.anim.getOutput().floatValue();
         if (anim > 0.02F) {
            long remMs = Math.max(0L, -cd.time.elapsedTime());
            String dur = formatSeconds(remMs);
            String name = cd.stack.getHoverName().getString();
            float ry = cy;
            final float panelW = w;
            MathUtil.setAlpha(anim, () -> {
               HudRenderPipeline.getInstance().recordVanilla(
                  () -> Render2DUtil.defaultDrawStack(context, cd.stack, x + 7.0F, ry + 3.0F, false, false, 0.62F),
                  HudRenderPipeline.VanillaLayer.AFTER_RECT
               );
               rowFont.drawLeftInRow(matrix, name, x + 22.0F, ry, rowH, HudStyleRenderer.getTextColor());

               int muted = HudStyleRenderer.getSubTextColor();
               int timeCol = remMs <= 5000L
                  ? ColorUtil.overCol(muted, HudStyleRenderer.getAccentColor(), MathUtil.blinking(1000.0, 8.0F))
                  : muted;
               float dw = timeFont.getStringWidth(dur);
               timeFont.drawLeftInRow(matrix, dur, x + panelW - 9.0F - dw, ry, rowH, timeCol);
            });
         }
         cy += rowH * anim;
      }
   }

   private static String formatSeconds(long remMs) {
      long totalSec = Math.max(0L, (remMs + 999L) / 1000L);
      if (totalSec >= 60L) {
         return String.format(Locale.US, "%02d:%02d", totalSec / 60L, totalSec % 60L);
      }
      float sec = Math.max(0.0F, remMs / 1000.0F);
      return String.format(Locale.US, "%.1fs", sec);
   }

   public record CoolDown(ItemStack stack, StopWatch time, Animation anim, long maxDurationMs) {
   }
}
