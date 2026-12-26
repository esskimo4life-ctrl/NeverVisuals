package dev.nevervisuals.base.util.render;

import lombok.Generated;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.implement.features.modules.hud.HotBar;

/**
 * Unified HotBar status bars (Health, Armor, Hunger, Air, Experience) identical across Static & Liquid Glass.
 */
public final class HotBarStatusRenderer implements QuickImports {
   private static float currentScale = 1.0F;
   private static float lastHealthValue = Float.NaN;
   private static String cachedHealthText;
   private static float lastArmorValue = Float.NaN;
   private static String cachedArmorText;
   private static float lastFoodValue = Float.NaN;
   private static String cachedFoodText;
   private static float lastAirValue = Float.NaN;
   private static String cachedAirText;

   public static void setScale(float scale) {
      currentScale = scale;
   }

   private static float barCorner(int height, int radius) {
      return Math.min(height * 0.5F, Math.max(4.5F, radius));
   }

   public static void renderHealthBar(
      GuiGraphics context, int x, int y, int width, int height, int radius, float health, float maxHealth, float absorption
   ) {
      float healthProgress = Math.min(health / maxHealth, 1.0F);
      int healthFilledWidth = (int)(width * healthProgress);
      Matrix3x2fStack matrices = context.pose();
      float barRound = barCorner(height, radius);
      HudStyleRenderer.drawPanel(matrices, x, y, width, height, barRound);
      if (healthFilledWidth > 2) {
         int colorStart = ColorUtil.multDark(0xFFFF3855, 0.65F);
         int colorEnd = 0xFFFF5572;
         float fillRound = Math.max(0.5F, barRound - 0.5F);
         if (HotBar.getInstance().getBarsGlow().isValue()) {
            rectangle.render(
               ShapeProperties.create(matrices, x, y, healthFilledWidth, height)
                  .round(barRound)
                  .softness(10.0F)
                  .color(ColorUtil.multAlpha(colorEnd, 0.2F))
                  .build()
            );
         }

         rectangle.render(
            ShapeProperties.create(matrices, x + 1, y + 1, healthFilledWidth - 2, height - 2)
               .round(fillRound)
               .color(colorStart, colorEnd, colorEnd, colorStart)
               .build()
         );
      }

      if (absorption > 0.0F) {
         float maxAbsorption = mc.player != null ? mc.player.getMaxAbsorption() : 20.0F;
         float absorptionProgress = maxAbsorption > 0.0F ? Math.min(absorption / maxAbsorption, 1.0F) : 0.0F;
         int absorptionWidth = (int)(width * absorptionProgress);
         if (absorptionWidth > 2) {
            int absColorStart = ColorUtil.multDark(0xFFFFCA3A, 0.68F);
            int absColorEnd = 0xFFFFDC5E;
            float fillRound = Math.max(0.5F, barRound - 0.5F);
            if (HotBar.getInstance().getBarsGlow().isValue()) {
               rectangle.render(
                  ShapeProperties.create(matrices, x, y, absorptionWidth, height)
                     .round(barRound)
                     .softness(10.0F)
                     .color(ColorUtil.multAlpha(absColorEnd, 0.2F))
                     .build()
               );
            }

            rectangle.render(
               ShapeProperties.create(matrices, x + 1, y + 1, absorptionWidth - 2, height - 2)
                  .round(fillRound)
                  .color(absColorStart, absColorEnd, absColorEnd, absColorStart)
                  .build()
            );
         }
      }

      if (HotBar.getInstance().getBarsText().isValue()) {
         float totalHealth = health + absorption;
         if (totalHealth != lastHealthValue) {
            lastHealthValue = totalHealth;
            cachedHealthText = String.format("%.1f", totalHealth);
         }

         String text = cachedHealthText;
         float textHeight = 12.0F;
         float textY = y + (height - textHeight) / 2.0F;
         Fonts.getSize(12, Fonts.Type.INTER_BOLD).drawCenteredString(matrices, text, x + width / 2.0F, textY + 5.0F, HudStyleRenderer.getTextColor());
      }

      image.setTexture("textures/hotbar/hp.png").render(ShapeProperties.create(matrices, x + 2, y + 1.5F, 6.0, 6.0).color(HudStyleRenderer.getTextColor()).build());
   }

   public static void renderArmorBar(GuiGraphics context, int x, int y, int width, int height, int radius, float armor) {
      float progress = Math.min(armor / 20.0F, 1.0F);
      int filledWidth = (int)(width * progress);
      Matrix3x2fStack matrices = context.pose();
      float barRound = barCorner(height, radius);
      HudStyleRenderer.drawPanel(matrices, x, y, width, height, barRound);
      if (filledWidth > 2) {
         int colorStart = ColorUtil.multDark(0xFF4F9CFF, 0.65F);
         int colorEnd = 0xFF72B7FF;
         float fillRound = Math.max(0.5F, barRound - 0.5F);
         if (HotBar.getInstance().getBarsGlow().isValue()) {
            rectangle.render(
               ShapeProperties.create(matrices, x, y, filledWidth, height).round(barRound).softness(10.0F).color(ColorUtil.multAlpha(colorEnd, 0.2F)).build()
            );
         }

         rectangle.render(
            ShapeProperties.create(matrices, x + 1, y + 1, filledWidth - 2, height - 2)
               .round(fillRound)
               .color(colorStart, colorEnd, colorEnd, colorStart)
               .build()
         );
      }

      if (HotBar.getInstance().getBarsText().isValue()) {
         if (armor != lastArmorValue) {
            lastArmorValue = armor;
            cachedArmorText = String.format("%.0f", armor);
         }

         String text = cachedArmorText;
         float textHeight = 12.0F;
         float textY = y + (height - textHeight) / 2.0F;
         Fonts.getSize(12, Fonts.Type.INTER_BOLD).drawCenteredString(matrices, text, x + width / 2.0F, textY + 4.5F, HudStyleRenderer.getTextColor());
      }

      image.setTexture("textures/hotbar/armor.png").render(ShapeProperties.create(matrices, x + 2, y + 1.5F, 6.0, 6.0).color(HudStyleRenderer.getTextColor()).build());
   }

   public static void renderHungerBar(GuiGraphics context, int x, int y, int width, int height, int radius, float food, float saturation) {
      float totalFood = food + saturation;
      float progress = Math.min(totalFood / 40.0F, 1.0F);
      int filledWidth = (int)(width * progress);
      Matrix3x2fStack matrices = context.pose();
      float barRound = barCorner(height, radius);
      HudStyleRenderer.drawPanel(matrices, x, y, width, height, barRound);
      if (filledWidth > 2) {
         int colorStart = ColorUtil.multDark(0xFFFF9838, 0.65F);
         int colorEnd = 0xFFFFB85C;
         float fillRound = Math.max(0.5F, barRound - 0.5F);
         float barX = x + width - filledWidth;
         if (HotBar.getInstance().getBarsGlow().isValue()) {
            rectangle.render(
               ShapeProperties.create(matrices, barX, y, filledWidth, height).round(barRound).softness(10.0F).color(ColorUtil.multAlpha(colorEnd, 0.2F)).build()
            );
         }

         rectangle.render(
            ShapeProperties.create(matrices, barX + 1.0F, y + 1, filledWidth - 2, height - 2)
               .round(fillRound)
               .color(colorEnd, colorStart, colorStart, colorEnd)
               .build()
         );
      }

      if (HotBar.getInstance().getBarsText().isValue()) {
         if (totalFood != lastFoodValue) {
            lastFoodValue = totalFood;
            cachedFoodText = String.format("%.0f", totalFood);
         }

         String text = cachedFoodText;
         float textHeight = 12.0F;
         float textY = y + (height - textHeight) / 2.0F;
         Fonts.getSize(12, Fonts.Type.INTER_BOLD).drawCenteredString(matrices, text, x + width / 2.0F, textY + 5.0F, HudStyleRenderer.getTextColor());
      }

      image.setTexture("textures/hotbar/food.png")
         .render(ShapeProperties.create(matrices, x + width - 8, y + 1.5F, 6.0, 6.0).color(HudStyleRenderer.getTextColor()).build());
   }

   public static void renderAirBar(GuiGraphics context, int x, int y, int width, int height, int radius, float air, float maxAir) {
      float progress = Math.min(air / maxAir, 1.0F);
      int filledWidth = (int)(width * progress);
      Matrix3x2fStack matrices = context.pose();
      float barRound = barCorner(height, radius);
      HudStyleRenderer.drawPanel(matrices, x, y, width, height, barRound);
      if (filledWidth > 2) {
         int colorStart = ColorUtil.multDark(0xFF3AD5FF, 0.65F);
         int colorEnd = 0xFF7BE8FF;
         float fillRound = Math.max(0.5F, barRound - 0.5F);
         float barX = x + width - filledWidth;
         if (HotBar.getInstance().getBarsGlow().isValue()) {
            rectangle.render(
               ShapeProperties.create(matrices, barX, y, filledWidth, height).round(barRound).softness(10.0F).color(ColorUtil.multAlpha(colorEnd, 0.2F)).build()
            );
         }

         rectangle.render(
            ShapeProperties.create(matrices, barX + 1.0F, y + 1, filledWidth - 2, height - 2)
               .round(fillRound)
               .color(colorEnd, colorStart, colorStart, colorEnd)
               .build()
         );
      }

      if (HotBar.getInstance().getBarsText().isValue()) {
         if (air != lastAirValue) {
            lastAirValue = air;
            cachedAirText = String.format("%.0f", air);
         }

         String text = cachedAirText;
         float textHeight = 12.0F;
         float textY = y + (height - textHeight) / 2.0F;
         Fonts.getSize(12, Fonts.Type.INTER_BOLD).drawCenteredString(matrices, text, x + width / 2.0F, textY + 4.5F, HudStyleRenderer.getTextColor());
      }

      image.setTexture("textures/hotbar/air.png")
         .render(ShapeProperties.create(matrices, x + width - 8, y + 1.5F, 6.0, 6.0).color(HudStyleRenderer.getTextColor()).build());
   }

   public static void renderExperienceBar(GuiGraphics context, int x, int y, int width, int height, int radius, float experience, int experienceLevel) {
      float progress = Math.min(experience, 1.0F);
      int filledWidth = (int)(width * progress);
      Matrix3x2fStack matrices = context.pose();
      if (filledWidth > 2) {
         float barRound = barCorner(height, radius);
         float fillRound = Math.max(0.5F, barRound - 0.5F);
         int colorStart = ColorUtil.multDark(0xFF56E875, 0.65F);
         int colorEnd = 0xFF8CFF9E;
         if (HotBar.getInstance().getBarsGlow().isValue()) {
            rectangle.render(
               ShapeProperties.create(matrices, x, y, filledWidth, height).round(barRound).softness(3.0F).color(ColorUtil.multAlpha(colorEnd, 0.2F)).build()
            );
         }

         rectangle.render(
            ShapeProperties.create(matrices, x + 1, y + 1, filledWidth - 2, height - 2)
               .round(fillRound)
               .color(colorStart, colorEnd, colorEnd, colorStart)
               .build()
         );
      }
   }

   @Generated
   private HotBarStatusRenderer() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
