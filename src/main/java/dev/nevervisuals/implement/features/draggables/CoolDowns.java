package dev.nevervisuals.implement.features.draggables;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundCooldownPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.event.events.packet.PacketEvent;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.animation.Animation;
import dev.nevervisuals.api.system.animation.Direction;
import dev.nevervisuals.api.system.animation.implement.DecelerateAnimation;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.pipeline.HudRenderPipeline;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.other.StopWatch;
import dev.nevervisuals.base.util.other.StringUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.base.util.render.Render2DUtil;
import dev.nevervisuals.implement.menu.styled.UiIcons;

/**
 * Unified modern Cooldowns HUD (identical layout across Static & Liquid Glass).
 */
public class CoolDowns extends AbstractDraggable {
   public final List<CoolDown> list = new ArrayList<>();

   public static CoolDowns getInstance() {
      return Instance.getDraggable(CoolDowns.class);
   }

   public CoolDowns() {
      super("CoolDowns", 120, 10, 128, 26, true);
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
      FontRenderer rowFont = Fonts.getSize(14, Fonts.Type.INTER_DEFAULT);
      FontRenderer timeFont = Fonts.getSize(13, Fonts.Type.INTER_DEFAULT);
      boolean showHeader = dev.nevervisuals.implement.features.modules.hud.CoolDowns.getInstance().getShowHeader().isValue();
      float headerH = showHeader ? HudStyleRenderer.getFramedHeaderHeight() : 0.0F;
      float rowH = 14.5F;
      float rowGap = 0.0F;

      float w = 110.0F;
      float rowsH = 0.0F;
      for (int i = 0; i < this.list.size(); i++) {
         CoolDown c = this.list.get(i);
         float anim = c.anim.getOutput().floatValue();
         int time = -c.time.elapsedTime() / 1000;
         String dur = StringUtil.getDuration(time);
         String name = c.stack.getHoverName().getString();
         w = Math.max(w, 25.0F + rowFont.getStringWidth(name) + 4.0F + timeFont.getStringWidth(dur) + 14.0F);
         rowsH += (rowH + (i + 1 < this.list.size() ? rowGap : 0.0F)) * anim;
      }
      float topPad = showHeader ? headerH + 4.5F : 5.0F;
      float h = Math.max(showHeader ? headerH + 4.0F : 20.0F, topPad + rowsH + (this.list.isEmpty() ? 0.0F : 4.5F));
      this.setWidth(Math.round(w));
      this.setHeight(Math.round(h));

      float x = this.getX();
      float y = this.getY();
      if (showHeader) {
         HudStyleRenderer.drawList(matrix, x, y, w, h, "Cooldowns", UiIcons.HUD_COOLDOWNS);
      } else {
         HudStyleRenderer.drawPanel(matrix, x, y, w, h);
      }

      final float panelW = w;
      float cardInset = 2.0F;
      float cy = y + topPad;

      for (CoolDown cd : this.list) {
         float anim = cd.anim.getOutput().floatValue();
         if (anim > 0.02F) {
            long remMs = Math.max(0L, -cd.time.elapsedTime());
            int time = (int)(remMs / 1000L);
            String dur = StringUtil.getDuration(time);
            String name = cd.stack.getHoverName().getString();
            float ry = cy;
            float cardW = panelW - cardInset * 2.0F;
            float cardX = x + cardInset;

            MathUtil.setAlpha(anim, () -> {
               HudRenderPipeline.getInstance().recordVanilla(
                  () -> Render2DUtil.defaultDrawStack(context, cd.stack, cardX + 3.0F, ry + 3.0F, false, false, 0.56F),
                  HudRenderPipeline.VanillaLayer.AFTER_RECT
               );
               rowFont.drawLeftInRow(matrix, name, cardX + 18.0F, ry, rowH, HudStyleRenderer.getTextColor());

               int timeCol = time <= 5
                  ? ColorUtil.overCol(HudStyleRenderer.getTextColor(), 0xFF7CDE6B, MathUtil.blinking(1000.0, 8.0F))
                  : 0xFFB7ADB2;
               float dw = timeFont.getStringWidth(dur);
               float bw = Math.max(24.0F, dw + 9.0F);
               float bx = cardX + cardW - 4.0F - bw;
               float by = ry + 2.2F;
               timeFont.drawCenteredInRow(matrix, dur, bx, by, bw, 11.0F, timeCol);

            });
         }
         cy += (rowH + rowGap) * anim;
      }
   }

   public record CoolDown(ItemStack stack, StopWatch time, Animation anim, long maxDurationMs) {
   }
}
