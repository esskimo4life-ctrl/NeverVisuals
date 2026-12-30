package dev.nevervisuals.implement.features.draggables;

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
import dev.nevervisuals.implement.menu.styled.UiPalette;

/**
 * 1:1 borderless Armor HUD strip: armor icon above solid accent percentage pill badge.
 */
public class Armor extends AbstractDraggable {
   private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{
      EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
   };

   public Armor() {
      super("Armor", 260, 220, 104, 28, true);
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
      float warnFrac = (mod != null ? mod.warnThreshold.getValue() : 25.0F) / 100.0F;
      boolean pulseEnabled = mod == null || mod.pulseWarning.isValue();
      boolean elytraHud = mod == null || mod.elytraFlightHud.isValue();
      float pulse = 0.5F + 0.5F * (float)Math.sin(System.currentTimeMillis() * 0.012);

      float slotW = 22.0F;
      float gap = 3.0F;
      int count = Math.max(1, items.size());
      float innerW = count * slotW + (count - 1) * gap;
      float w = Math.max(30.0F, innerW + 8.0F);
      float h = 28.0F;
      this.setWidth(Math.round(w));
      this.setHeight(Math.round(h));

      Matrix3x2fStack matrix = context.pose();
      float x = this.getX();
      float y = this.getY();
      int accent = HudStyleRenderer.getAccentColor();

      // Single borderless dark rounded container
      HudStyleRenderer.drawPanel(matrix, x, y, w, h, 7.5F);

      if (!items.isEmpty()) {
         FontRenderer pctFont = Fonts.getSize(8, Fonts.Type.SF_BOLD);
         float sx = x + (w - innerW) * 0.5F;
         for (ItemStack stack : items) {
            boolean isElytra = stack.is(Items.ELYTRA);
            int pct = 100;
            boolean critical = false;
            boolean hasDur = stack.isDamageableItem() && stack.getMaxDamage() > 0;
            if (hasDur) {
               int remaining = Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
               float frac = Mth.clamp((float)remaining / stack.getMaxDamage(), 0.0F, 1.0F);
               pct = Math.round(frac * 100.0F);
               critical = frac <= warnFrac || (isElytra && remaining <= 25);
            }

            if (critical && pulseEnabled) {
               rectangle.render(
                  ShapeProperties.create(matrix, sx - 0.5F, y + 1.5F, slotW + 1.0F, h - 3.0F)
                     .round(4.5F)
                     .color(ColorUtil.multAlpha(0xFFEF4444, 0.16F + 0.18F * pulse))
                     .build()
               );
            }

            // Solid borderless accent pill badge under icon
            float badgeW = 20.0F;
            float badgeH = 8.5F;
            float bx = sx + (slotW - badgeW) * 0.5F;
            float by = y + h - badgeH - 2.5F;
            int badgeCol = critical ? 0xFFEF4444 : accent;
            rectangle.render(
               ShapeProperties.create(matrix, bx, by, badgeW, badgeH)
                  .round(3.5F)
                  .softness(0.2F)
                  .color(badgeCol)
                  .build()
            );
            String label = hasDur ? pct + "%" : "∞";
            pctFont.drawCenteredInRow(matrix, label, bx, by, badgeW, badgeH, UiPalette.contrastText(badgeCol));
            sx += slotW + gap;
         }

         float startX = x + (w - innerW) * 0.5F;
         HudRenderPipeline.getInstance().recordVanilla(() -> {
            float rx = startX;
            for (ItemStack stack : items) {
               float ix = rx + (slotW - 16.0F * 0.78F) * 0.5F - 1.0F;
               float iy = y + 1.5F;
               dev.nevervisuals.base.util.render.Render2DUtil.defaultDrawStack(context, stack, ix, iy, false, false, 0.78F);
               rx += slotW + gap;
            }
         }, HudRenderPipeline.VanillaLayer.AFTER_RECT);
      }

      // Dedicated borderless Elytra Flight Mini-Banner
      ItemStack chest = mc.player.getItemBySlot(EquipmentSlot.CHEST);
      boolean wearingElytra = !chest.isEmpty() && chest.is(Items.ELYTRA);
      boolean showElytraBanner = elytraHud && wearingElytra && (mc.player.isFallFlying() || PlayerIntersectionUtil.isChat(mc.screen));
      if (showElytraBanner && chest.getMaxDamage() > 0) {
         int remaining = Math.max(0, chest.getMaxDamage() - chest.getDamageValue());
         float frac = Mth.clamp((float)remaining / chest.getMaxDamage(), 0.0F, 1.0F);
         int pct = Math.round(frac * 100.0F);
         boolean critical = frac <= warnFrac || remaining <= 30;
         int eCol = critical ? 0xFFEF4444 : accent;

         float bannerW = Math.max(w, 108.0F);
         float bannerH = 15.0F;
         float bannerX = x + (w - bannerW) * 0.5F;
         float bannerY = y >= 22.0F ? y - 18.0F : y + h + 3.0F;

         HudStyleRenderer.drawPanel(matrix, bannerX, bannerY, bannerW, bannerH, 5.5F);
         FontRenderer bf = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
         String leftLbl = critical ? "ЭЛИТРЫ!" : "Элитры";
         String rightLbl = pct + "% (" + remaining + ")";
         bf.drawLeftInRow(matrix, leftLbl, bannerX + 6.0F, bannerY, bannerH - 2.0F, critical ? 0xFFFF6B6B : 0xFFFFFFFF);
         float rw = bf.getStringWidth(rightLbl);
         bf.drawLeftInRow(matrix, rightLbl, bannerX + bannerW - rw - 6.0F, bannerY, bannerH - 2.0F, eCol);

         float pBarX = bannerX + 5.0F;
         float pBarW = bannerW - 10.0F;
         float pBarY = bannerY + bannerH - 2.8F;
         rectangle.render(ShapeProperties.create(matrix, pBarX, pBarY, pBarW, 1.6F).round(0.8F).color(0x2AFFFFFF).build());
         rectangle.render(ShapeProperties.create(matrix, pBarX, pBarY, Math.max(1.6F, pBarW * frac), 1.6F).round(0.8F).color(eCol).build());
      }
   }
}
