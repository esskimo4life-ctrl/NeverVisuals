package dev.nevervisuals.implement.features.draggables;
import dev.nevervisuals.base.util.render.ModernHudStyle;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.pipeline.HudRenderPipeline;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;

/**
 * Compact armor strip with remaining durability bars, critical pulsing warnings, and Elytra flight banner.
 */
public class Armor extends AbstractDraggable {
   private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{
      EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
   };

   public Armor() {
      super("Armor", 260, 220, 94, 37, true);
   }

   @Override
   public boolean visible() {
      if (mc.player == null) {
         return false;
      }
      if (PlayerIntersectionUtil.isChatOrMenu(mc.screen)) {
         return true;
      }
      for (EquipmentSlot slot : ARMOR_SLOTS) {
         if (!mc.player.getItemBySlot(slot).isEmpty()) {
            return true;
         }
      }
      return false;
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      if (mc.player == null) {
         return;
      }
      List<ItemStack> items = new ArrayList<>(4);
      for (EquipmentSlot slot : ARMOR_SLOTS) {
         ItemStack s = mc.player.getItemBySlot(slot);
         if (!s.isEmpty()) {
            items.add(s);
         }
      }
      if (items.isEmpty() && !PlayerIntersectionUtil.isChatOrMenu(mc.screen)) {
         return;
      }

      dev.nevervisuals.implement.features.modules.hud.Armor mod = dev.nevervisuals.implement.features.modules.hud.Armor.getInstance();
      boolean showBars = mod == null || mod.showDurabilityBars.isValue();
      float warnFrac = (mod != null ? mod.warnThreshold.getValue() : 25.0F) / 100.0F;
      boolean pulseEnabled = mod == null || mod.pulseWarning.isValue();
      boolean elytraHud = mod == null || mod.elytraFlightHud.isValue();
      float pulse = 0.5F + 0.5F * (float)Math.sin(System.currentTimeMillis() * 0.012);

      boolean compact = ModernHudStyle.active();
      float slotW = compact ? 31.0F : 20.0F;
      float gap = 2.0F;
      int count = Math.max(1, items.size());
      float innerW = count * slotW + (count - 1) * gap;
      float w = Math.max(48.0F, innerW + 10.0F);
      float h = compact ? 18.0F : 26.0F;
      this.setWidth(Math.round(w));
      this.setHeight(Math.round(h));

      Matrix3x2fStack matrix = context.pose();
      float x = this.getX();
      float y = this.getY();
      HudStyleRenderer.drawPanel(matrix, x, y, w, h, HudStyleRenderer.getDefaultRound());

      if (!items.isEmpty()) {
         FontRenderer small = Fonts.getSize(compact ? 11 : 10, Fonts.Type.INTER_BOLD);
         FontRenderer alertFont = Fonts.getSize(9, Fonts.Type.INTER_BOLD);
         float sx = x + (w - innerW) * 0.5F;
         for (ItemStack stack : items) {
            boolean isElytra = stack.is(Items.ELYTRA);
            if (stack.isDamageableItem() && stack.getMaxDamage() > 0) {
               int remaining = Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
               float frac = Mth.clamp((float)remaining / stack.getMaxDamage(), 0.0F, 1.0F);
               int pct = Math.round(frac * 100.0F);
               boolean critical = frac <= warnFrac || (isElytra && remaining <= 25);
               int durCol = critical ? 0xFFFF4D4D : (frac > 0.5F ? (compact ? 0xFF4ADE80 : 0xFF4ADE80) : 0xFFFACC15);

               if (critical && pulseEnabled) {
                  int bgCol = ColorUtil.multAlpha(0xFFFF3B3B, 0.20F + 0.25F * pulse);
                  int outCol = ColorUtil.multAlpha(0xFFFF4D4D, 0.55F + 0.40F * pulse);
                  rectangle.render(
                     ShapeProperties.create(matrix, sx - 0.5F, y + 1.5F, slotW + 1.0F, h - 3.0F)
                        .round(3.5F)
                        .thickness(0.75F)
                        .outlineColor(outCol)
                        .color(bgCol)
                        .build()
                  );
               } else if (isElytra) {
                  rectangle.render(
                     ShapeProperties.create(matrix, sx - 0.5F, y + 1.5F, slotW + 1.0F, h - 3.0F)
                        .round(3.5F)
                        .thickness(0.65F)
                        .outlineColor(0x6638BDF8)
                        .color(0x1438BDF8)
                        .build()
                  );
               }

               int textCol = critical ? 0xFFFF6B6B : (frac > 0.5F ? HudStyleRenderer.getSubTextColor() : 0xFFFACC15);
               if (compact) {
                  small.drawCenteredInRow(matrix, pct + "%", sx + 10.0F, y + 1.0F, 21.0F, h - (showBars ? 5.0F : 2.0F), textCol);
               } else {
                  small.drawCenteredInRow(matrix, pct + "%", sx, y + 13.5F, slotW, 8.0F, textCol);
               }

               if (showBars) {
                  float barW = slotW - 3.0F;
                  float barX = sx + 1.5F;
                  float barY = y + h - 3.6F;
                  float barH = 1.8F;
                  rectangle.render(ShapeProperties.create(matrix, barX, barY, barW, barH).round(0.9F).color(ModernHudStyle.getBarTrackColor()).build());
                  rectangle.render(ShapeProperties.create(matrix, barX, barY, Math.max(barH, barW * frac), barH).round(0.9F).color(durCol).build());
               }

               if (isElytra && critical) {
                  alertFont.drawCenteredInRow(matrix, "!", sx + slotW - 6.0F, y + 1.0F, 6.0F, 7.0F, 0xFFFF5A5A);
               }
            }
            sx += slotW + gap;
         }

         float startX = x + (w - innerW) * 0.5F;
         HudRenderPipeline.getInstance().recordVanilla(() -> {
            float rx = startX;
            for (ItemStack stack : items) {
               float ix = rx + (compact ? 0.5F : 4.2F);
               float iy = compact ? y + 2.5F : y + 1.8F;
               float is = compact ? 0.62F : 0.72F;
               dev.nevervisuals.base.util.render.Render2DUtil.defaultDrawStack(context, stack, ix, iy, false, false, is);
               rx += slotW + gap;
            }
         }, HudRenderPipeline.VanillaLayer.AFTER_RECT);
      }

      // Dedicated Elytra Flight Mini-Banner
      ItemStack chest = mc.player.getItemBySlot(EquipmentSlot.CHEST);
      boolean wearingElytra = !chest.isEmpty() && chest.is(Items.ELYTRA);
      boolean showElytraBanner = elytraHud && wearingElytra && (mc.player.isFallFlying() || PlayerIntersectionUtil.isChat(mc.screen));
      if (showElytraBanner && chest.getMaxDamage() > 0) {
         int remaining = Math.max(0, chest.getMaxDamage() - chest.getDamageValue());
         float frac = Mth.clamp((float)remaining / chest.getMaxDamage(), 0.0F, 1.0F);
         int pct = Math.round(frac * 100.0F);
         boolean critical = frac <= warnFrac || remaining <= 30;
         int eCol = critical ? 0xFFFF4D4D : (frac > 0.5F ? 0xFF38BDF8 : 0xFFFACC15);

         float bannerW = Math.max(w, 108.0F);
         float bannerH = 15.0F;
         float bannerX = x + (w - bannerW) * 0.5F;
         float bannerY = y >= 22.0F ? y - 18.0F : y + h + 3.0F;

         HudStyleRenderer.drawPanel(matrix, bannerX, bannerY, bannerW, bannerH, 5.0F);
         if (critical && pulseEnabled) {
            rectangle.render(
               ShapeProperties.create(matrix, bannerX, bannerY, bannerW, bannerH)
                  .round(5.0F)
                  .thickness(0.75F)
                  .outlineColor(ColorUtil.multAlpha(0xFFFF4D4D, 0.55F + 0.40F * pulse))
                  .color(ColorUtil.multAlpha(0xFFFF3B3B, 0.16F + 0.18F * pulse))
                  .build()
            );
         }

         FontRenderer bf = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
         String leftLbl = critical ? "ЭЛИТРЫ!" : "Элитры";
         String rightLbl = pct + "% (" + remaining + ")";
         bf.drawLeftInRow(matrix, leftLbl, bannerX + 6.0F, bannerY, bannerH - 2.0F, critical ? 0xFFFF6B6B : 0xFFFFFFFF);
         float rw = bf.getStringWidth(rightLbl);
         bf.drawLeftInRow(matrix, rightLbl, bannerX + bannerW - rw - 6.0F, bannerY, bannerH - 2.0F, eCol);

         float pBarX = bannerX + 5.0F;
         float pBarW = bannerW - 10.0F;
         float pBarY = bannerY + bannerH - 3.0F;
         rectangle.render(ShapeProperties.create(matrix, pBarX, pBarY, pBarW, 1.8F).round(0.9F).color(ModernHudStyle.getBarTrackColor()).build());
         rectangle.render(ShapeProperties.create(matrix, pBarX, pBarY, Math.max(1.8F, pBarW * frac), 1.8F).round(0.9F).color(eCol).build());
      }
   }
}
