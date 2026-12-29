package dev.nevervisuals.base.util.render;

import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import net.minecraft.resources.Identifier;

/**
 * Unified obsidian HUD styling helper (sole HUD style for NeverVisuals).
 */
public final class ModernHudStyle implements QuickImports {
   public static final int BODY_BG = 0xF2101113;
   public static final int HEADER_BG = 0xF616171A;
   public static final int BORDER = 0xFF212328;
   public static final int DIVIDER = 0xFF1F2126;
   public static final int SLOT_BG = 0xFF1A1C21;
   public static final int SLOT_BORDER = 0xFF262930;
   public static final int TEXT_COLOR = 0xFFF2F4F8;
   public static final int SUB_TEXT_COLOR = 0xFF7D818D;
   public static final int BAR_TRACK = 0xFF1C1E23;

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

   public static int getTextColor() {
      return TEXT_COLOR;
   }

   public static int getSubTextColor() {
      return SUB_TEXT_COLOR;
   }

   public static int getIconColor() {
      return 0xFFFFFFFF;
   }

   public static int getSeparatorColor() {
      return DIVIDER;
   }

   public static int getSlotBgColor() {
      return SLOT_BG;
   }

   public static int getBarTrackColor() {
      return BAR_TRACK;
   }

   public static float getDefaultRound() {
      return 7.0F;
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
            .thickness(0.24F)
            .end(360.0F)
            .color(0xFF23262D)
            .build()
      );
      if (clamped > 0.005F) {
         arc.render(
            ShapeProperties.create(m, x, y, size, size)
               .round(0.22F)
               .thickness(0.24F)
               .end(360.0F * clamped)
               .color(color)
               .build()
         );
      }
   }

   public static void drawStatusStrip(Object m, float x, float y, float width) {
      var player = mc.player;
      if (player == null) {
         return;
      }
      float hp = player.getHealth() + player.getAbsorptionAmount();
      float maxHp = Math.max(1.0F, player.getMaxHealth());
      int food = player.getFoodData().getFoodLevel();
      float h = 13.0F;
      drawPanel(m, x, y, width, h, 5.5F);
      FontRenderer f = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      float barArea = Math.max(30.0F, (width - 42.0F) * 0.5F);
      // HP bar
      float hpFrac = Math.max(0.0F, Math.min(1.0F, hp / maxHp));
      float hpX = x + 6.0F;
      rectangle.render(ShapeProperties.create(m, hpX, y + 5.0F, barArea, 3.0F).round(1.5F).color(BAR_TRACK).build());
      rectangle.render(ShapeProperties.create(m, hpX, y + 5.0F, Math.max(3.0F, barArea * hpFrac), 3.0F).round(1.5F).color(0xFFEF5A6F).build());
      f.drawLeftInRow(m, String.valueOf(Math.round(hp)), hpX + barArea + 3.0F, y, h, TEXT_COLOR);
      // XP center badge
      String lvl = String.valueOf(player.experienceLevel);
      f.drawCenteredInRow(m, lvl, x + width * 0.5F - 10.0F, y, 20.0F, h, getAccentColor());
      // Food bar
      float foodFrac = Math.max(0.0F, Math.min(1.0F, food / 20.0F));
      float fdX = x + width - 6.0F - barArea;
      rectangle.render(ShapeProperties.create(m, fdX, y + 5.0F, barArea, 3.0F).round(1.5F).color(BAR_TRACK).build());
      rectangle.render(ShapeProperties.create(m, fdX, y + 5.0F, Math.max(3.0F, barArea * foodFrac), 3.0F).round(1.5F).color(0xFFF5B74F).build());
      String fStr = String.valueOf(food);
      float fw = f.getStringWidth(fStr);
      f.drawLeftInRow(m, fStr, fdX - fw - 3.0F, y, h, TEXT_COLOR);
   }
}
