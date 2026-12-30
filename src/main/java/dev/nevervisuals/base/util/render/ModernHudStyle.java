package dev.nevervisuals.base.util.render;

import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import net.minecraft.resources.Identifier;

/**
 * Single unified borderless dark translucent HUD palette synced to client Theme color.
 */
public final class ModernHudStyle implements QuickImports {
   public static final int BODY_BG = 0xCE131318;
   public static final int HEADER_BG = 0xD8131318;
   public static final int SLOT_BG = 0x26FFFFFF;
   public static final int TEXT_COLOR = 0xFFF5F5F8;
   public static final int SUB_TEXT_COLOR = 0xFF9C9CA8;
   public static final int BAR_TRACK = 0x33FFFFFF;

   private ModernHudStyle() {
   }

   public static boolean active() {
      return true;
   }

   public static boolean isDark() {
      return true;
   }

   public static int getAccentColor() {
      return ColorUtil.getClientColor();
   }

   public static int getBodyColor() {
      return UiPalette.lerp(BODY_BG, getAccentColor(), 0.045F);
   }

   public static int getHeaderColor() {
      return UiPalette.lerp(HEADER_BG, getAccentColor(), 0.055F);
   }

   public static int getSlotColor() {
      return SLOT_BG;
   }

   public static int getSlotBgColor() {
      return SLOT_BG;
   }

   public static int getTextColor() {
      return TEXT_COLOR;
   }

   public static int getSubTextColor() {
      return SUB_TEXT_COLOR;
   }

   public static int getIconColor() {
      return 0xFFF5F5F8;
   }

   public static int getBarTrackColor() {
      return BAR_TRACK;
   }

   public static float getDefaultRound() {
      return 7.5F;
   }

   public static void drawPanel(Object matrix, float x, float y, float width, float height, float round) {
      HudStyleRenderer.drawPanel(matrix, x, y, width, height, round > 0.0F ? round : getDefaultRound());
   }

   public static void drawTwoBubblePanel(
      Object matrix,
      float x1,
      float y1,
      float w1,
      float h1,
      float x2,
      float y2,
      float w2,
      float h2,
      float radius
   ) {
      drawPanel(matrix, x1, y1, w1, h1, radius);
      drawPanel(matrix, x2, y2, w2, h2, radius);
   }

   public static void drawList(Object matrix, float x, float y, float width, float height, String title, Identifier icon) {
      HudStyleRenderer.drawList(matrix, x, y, width, height, title, icon);
   }

   public static void drawRing(Object m, float cx, float cy, float radius, float ratio, int color) {
      float clamped = Math.max(0.0F, Math.min(1.0F, ratio));
      float size = radius * 2.0F;
      float x = cx - radius;
      float y = cy - radius;
      arc.render(
         ShapeProperties.create(m, x, y, size, size)
            .round(0.22F)
            .thickness(0.18F)
            .end(360.0F)
            .color(0x36FFFFFF)
            .build()
      );
      if (clamped > 0.005F) {
         arc.render(
            ShapeProperties.create(m, x, y, size, size)
               .round(0.22F)
               .thickness(0.18F)
               .end(360.0F * clamped)
               .color(color)
               .build()
         );
      }
   }
}
