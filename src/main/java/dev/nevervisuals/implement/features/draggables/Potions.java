package dev.nevervisuals.implement.features.draggables;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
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
import dev.nevervisuals.base.util.other.StringUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.base.util.render.Render2DUtil;
import dev.nevervisuals.implement.menu.styled.UiIcons;

/**
 * Unified 1:1 obsidian Potions HUD.
 */
public class Potions extends AbstractDraggable {
   private final List<Potion> list = new ArrayList<>();

   public Potions() {
      super("Potions", 210, 10, 126, 42, true);
   }

   @Override
   public boolean visible() {
      return !this.list.isEmpty() || PlayerIntersectionUtil.isChatOrMenu(mc.screen);
   }

   @Override
   public void tick() {
      this.list.removeIf(p -> p.anim.isFinished(Direction.BACKWARDS));
      for (Potion p : this.list) {
         p.effect.tickClient();
      }
      if (mc.player != null) {
         for (MobEffectInstance active : mc.player.getActiveEffects()) {
            String id = active.getEffect().getRegisteredName();
            boolean exists = false;
            for (Potion p : this.list) {
               if (p.effect.getEffect().getRegisteredName().equals(id)) {
                  exists = true;
                  p.maxDuration = Math.max(p.maxDuration, Math.max(1, active.getDuration()));
                  break;
               }
            }
            if (!exists) {
               Potion np = new Potion(active, new DecelerateAnimation().setMs(150).setValue(1.0));
               np.maxDuration = Math.max(1, active.getDuration());
               this.list.add(np);
            }
         }
      }

      boolean useRoman = dev.nevervisuals.implement.features.modules.hud.Potions.getInstance().getRomanNumerals().isValue();
      for (Potion p : this.list) {
         MobEffectInstance effect = p.effect;
         p.cachedName = ((MobEffect)effect.getEffect().value()).getDisplayName().getString();
         int amp = effect.getAmplifier();
         p.cachedLvl = amp > 0 ? " " + (useRoman ? StringUtil.toRoman(amp + 1) : (amp + 1)) : "";
         p.cachedDuration = this.getDuration(effect);
         p.cachedEffectColor = 0xFF000000 | ((MobEffect)effect.getEffect().value()).getColor();
         p.cachedIsBeneficial = ((MobEffect)effect.getEffect().value()).isBeneficial();
         p.cachedIsBlinking = !effect.isInfiniteDuration() && effect.getDuration() <= 160;
      }
   }

   @Override
   public void packet(PacketEvent e) {
      switch (e.getPacket()) {
         case ClientboundUpdateMobEffectPacket effect -> {
            if (!PlayerIntersectionUtil.nullCheck() && effect.getEntityId() == Objects.requireNonNull(mc.player).getId()) {
               Holder<MobEffect> effectId = effect.getEffect();
               String typeId = effectId.getRegisteredName();
               for (Potion p : this.list) {
                  if (p.effect.getEffect().getRegisteredName().equals(typeId)) {
                     p.anim.setDirection(Direction.BACKWARDS);
                  }
               }
               Potion np = new Potion(
                  new MobEffectInstance(
                     effectId,
                     effect.getEffectDurationTicks(),
                     effect.getEffectAmplifier(),
                     effect.isEffectAmbient(),
                     effect.isEffectVisible(),
                     effect.effectShowsIcon()
                  ),
                  new DecelerateAnimation().setMs(150).setValue(1.0)
               );
               np.maxDuration = Math.max(1, effect.getEffectDurationTicks());
               this.list.add(np);
            }
         }
         case ClientboundRemoveMobEffectPacket effect -> {
            String typeId = effect.effect().getRegisteredName();
            for (Potion p : this.list) {
               if (p.effect.getEffect().getRegisteredName().equals(typeId)) {
                  p.anim.setDirection(Direction.BACKWARDS);
               }
            }
         }
         case ClientboundRespawnPacket ignored -> this.list.clear();
         case ClientboundLoginPacket ignored -> this.list.clear();
         default -> {}
      }
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      Matrix3x2fStack matrix = context.pose();
      FontRenderer rowFont = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);
      FontRenderer timeFont = Fonts.getSize(10, Fonts.Type.SF_BOLD);
      dev.nevervisuals.implement.features.modules.hud.Potions mod = dev.nevervisuals.implement.features.modules.hud.Potions.getInstance();

      boolean showHeader = mod.getShowHeader().isValue();
      boolean coloredEffects = mod.getColoredEffects().isValue();
      float rowH = 16.0F;
      float headerH = showHeader ? HudStyleRenderer.getFramedHeaderHeight() : 0.0F;
      boolean preview = this.list.isEmpty() && PlayerIntersectionUtil.isChatOrMenu(mc.screen);

      float targetW = 124.0F;
      float rowsH = 0.0F;
      if (preview) {
         targetW = Math.max(targetW, 24.0F + rowFont.getStringWidth("Potion Name") + 14.0F + timeFont.getStringWidth("0:00") + 12.0F);
         rowsH = rowH;
      } else {
         for (Potion p : this.list) {
            float a = p.anim.getOutput().floatValue();
            float rowW = 24.0F + rowFont.getStringWidth(p.cachedName + p.cachedLvl) + 14.0F + timeFont.getStringWidth(p.cachedDuration) + 12.0F;
            targetW = Math.max(targetW, rowW);
            rowsH += rowH * a;
         }
      }
      float topPad = showHeader ? headerH + 3.0F : 4.0F;
      float totalH = Math.max(showHeader ? headerH + 4.0F : 22.0F, topPad + rowsH + (rowsH > 0.0F ? 4.0F : 0.0F));
      this.setWidth(Math.round(targetW));
      this.setHeight(Math.round(totalH));

      float x = this.getX();
      float y = this.getY();
      if (showHeader) {
         HudStyleRenderer.drawList(matrix, x, y, targetW, totalH, "Effects", UiIcons.HUD_POTIONS);
      } else {
         HudStyleRenderer.drawPanel(matrix, x, y, targetW, totalH);
      }

      float cy = y + topPad;
      if (preview) {
         HudStyleRenderer.drawIcon(matrix, UiIcons.HUD_POTIONS, x + 8.0F, cy + 3.0F, 10.0F, 10.0F, HudStyleRenderer.getAccentColor());
         rowFont.drawLeftInRow(matrix, "Speed II", x + 22.0F, cy, rowH, HudStyleRenderer.getTextColor());
         String dur = "02:09";
         float tw = timeFont.getStringWidth(dur);
         timeFont.drawLeftInRow(matrix, dur, x + targetW - 9.0F - tw, cy, rowH, HudStyleRenderer.getSubTextColor());
         return;
      }

      final float panelW = targetW;
      for (Potion p : this.list) {
         float anim = p.anim.getOutput().floatValue();
         if (anim > 0.02F) {
            float rowY = cy;
            MathUtil.setAlpha(anim, () -> {
               Identifier tex = this.getEffectTexture(p.effect);
               if (tex != null) {
                  HudRenderPipeline.getInstance().recordVanilla(
                     () -> Render2DUtil.drawTexture(matrix, tex, (int)(x + 7.5F), (int)(rowY + 3.0F), 10.0F, 10.0F, 0.0F, 0.0F, 18, 18, 18, 18, -1),
                     HudRenderPipeline.VanillaLayer.AFTER_RECT
                  );
               }

               int nameCol = coloredEffects ? (p.cachedIsBeneficial ? 0xFF45DF95 : 0xFFFF7A7A) : HudStyleRenderer.getTextColor();
               int muted = HudStyleRenderer.getSubTextColor();
               int timeCol = p.cachedIsBlinking
                  ? ColorUtil.overCol(muted, 0xFFFF6868, MathUtil.blinking(1000.0, 8.0F))
                  : muted;

               rowFont.drawLeftInRow(matrix, p.cachedName + p.cachedLvl, x + 22.0F, rowY, rowH, nameCol);
               float tw = timeFont.getStringWidth(p.cachedDuration);
               timeFont.drawLeftInRow(matrix, p.cachedDuration, x + panelW - 9.0F - tw, rowY, rowH, timeCol);
            });
         }
         cy += rowH * anim;
      }
   }

   private Identifier getEffectTexture(MobEffectInstance effect) {
      Identifier effectId = BuiltInRegistries.MOB_EFFECT.getKey((MobEffect)effect.getEffect().value());
      return effectId == null ? null : Identifier.fromNamespaceAndPath(effectId.getNamespace(), "textures/mob_effect/" + effectId.getPath() + ".png");
   }

   private String getDuration(MobEffectInstance pe) {
      if (pe.isInfiniteDuration()) {
         return "inf";
      }
      int secs = pe.getDuration() / 20;
      return secs >= 3600 ? String.format("%d:%02d:%02d", secs / 3600, (secs / 60) % 60, secs % 60) : String.format("%d:%02d", secs / 60, secs % 60);
   }

   private static class Potion {
      final MobEffectInstance effect;
      final Animation anim;
      int maxDuration = 1;
      int cachedEffectColor = -1;
      String cachedName = "";
      String cachedLvl = "";
      String cachedDuration = "";
      boolean cachedIsBeneficial = false;
      boolean cachedIsBlinking = false;

      Potion(MobEffectInstance effect, Animation anim) {
         this.effect = effect;
         this.anim = anim;
      }
   }
}
