package dev.nevervisuals.base.util.render;

import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.implement.features.modules.hud.Watermark;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import net.minecraft.resources.Identifier;

/**
 * Modern HUD styling helper (Classic & Neo-Glass, Dark & Light themes).
 * Replaces the removed CompactHud / HUD 2 layout as NeverVisuals's second HUD mode.
 */
public final class ModernHudStyle implements QuickImports {
   private ModernHudStyle() {
   }

   public static boolean active() {
      return Watermark.isModernHud();
   }

   public static boolean isDark() {
      Watermark wm = Watermark.getInstance();
      return wm == null || wm.modernDarkTheme.isValue();
   }

   public static boolean isNeoGlass() {
      Watermark wm = Watermark.getInstance();
      return wm != null && wm.modernHudStyle.isSelected("Neo-Glass");
   }

   public static boolean isBlurEnabled() {
      Watermark wm = Watermark.getInstance();
      return wm != null && wm.modernHudBlur.isValue();
   }

   public static int getAccentColor() {
      return ColorUtil.getClientColor();
   }

   public static int getTextColor() {
      return isDark() ? 0xFFF1F1F6 : 0xFF0C0C10;
   }

   public static int getSubTextColor() {
      return isDark() ? 0xFF8E8E9F : 0xFF22222E;
   }

   public static int getIconColor() {
      return isDark() ? 0xFFFFFFFF : 0xFF0C0C10;
   }

   public static int getSeparatorColor() {
      int base = isDark() ? 0xFF2A2A38 : 0xFF555566;
      return UiPalette.lerp(base, getAccentColor(), 0.25F);
   }

   public static int getSlotBgColor() {
      int base = isDark() ? 0xCC13141C : 0xCCE6EAF2;
      return UiPalette.lerp(base, getAccentColor(), 0.08F);
   }

   public static int getBarTrackColor() {
      int base = isDark() ? 0x881E1F2A : 0x88D5D9E4;
      return UiPalette.lerp(base, getAccentColor(), 0.10F);
   }

   public static float getDefaultRound() {
      return isNeoGlass() ? 8.5F : 6.0F;
   }

   public static void drawPanel(Object matrix, float x, float y, float width, float height, float round) {
      if (width <= 0.5F || height <= 0.5F) {
         return;
      }
      boolean dark = isDark();
      boolean neo = isNeoGlass();
      boolean blur = isBlurEnabled();
      int accent = getAccentColor();
      float r = Math.min(round > 0.0F ? round : getDefaultRound(), Math.min(width, height) * 0.45F);

      int bg;
      int border;
      if (dark) {
         int baseBg = neo ? (blur ? 0xBE0B0C12 : 0xE20C0D14) : (blur ? 0xCC0A0B10 : 0xEA0B0C11);
         bg = UiPalette.lerp(baseBg, accent, neo ? 0.11F : 0.08F);
         int baseBorder = neo ? 0x36FFFFFF : 0x24FFFFFF;
         border = UiPalette.lerp(baseBorder, UiPalette.withAlpha(accent, neo ? 0.56F : 0.40F), 0.70F);
      } else {
         int baseBg = neo ? (blur ? 0xCCF4F5FA : 0xE8F6F7FB) : (blur ? 0xDCEFF1F6 : 0xEEF4F5FA);
         bg = UiPalette.lerp(baseBg, accent, 0.07F);
         int baseBorder = neo ? 0x2C000000 : 0x20000000;
         border = UiPalette.lerp(baseBorder, UiPalette.withAlpha(accent, 0.45F), 0.45F);
      }

      if (neo) {
         // Soft outer glow/shadow layer for Neo-Glass depth
         rectangle.render(
            ShapeProperties.create(matrix, x - 1.2F, y - 0.8F, width + 2.4F, height + 2.4F)
               .round(r + 1.2F)
               .softness(1.2F)
               .color(dark ? 0x28000000 : 0x16000000)
               .build()
         );
      }

      rectangle.render(
         ShapeProperties.create(matrix, x, y, width, height)
            .round(r)
            .thickness(neo ? 0.75F : 0.65F)
            .outlineColor(border)
            .softness(0.35F)
            .color(bg)
            .build()
      );

      if (neo) {
         // Subtle top glass specular highlight tinted with theme accent
         float hiW = Math.max(4.0F, width - r * 1.4F);
         int hiCol = dark ? UiPalette.lerp(0x32FFFFFF, UiPalette.withAlpha(accent, 0.55F), 0.35F) : 0x66FFFFFF;
         rectangle.render(
            ShapeProperties.create(matrix, x + r * 0.7F, y + 0.8F, hiW, 0.7F)
               .round(0.35F)
               .color(hiCol)
               .build()
         );
      }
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
      FontRenderer font = Fonts.getSize(13, Fonts.Type.INTER_BOLD);
      float round = getDefaultRound();
      drawPanel(matrix, x, y, width, height, round);
      String label = switch (title) {
         case "Effects" -> "Potions";
         case "Keybinds" -> "Keybinds";
         case "Cooldowns" -> "Cooldowns";
         default -> title;
      };
      int accent = getAccentColor();
      HudStyleRenderer.drawIcon(matrix, icon, x + 7.0F, y + 5.5F, 8.0F, 8.0F, accent);
      font.drawLeftInRow(matrix, label, x + 18.0F, y, 18.5F, getTextColor());
      // Crisp separator under header
      rectangle.render(
         ShapeProperties.create(matrix, x + 6.0F, y + 18.0F, Math.max(1.0F, width - 12.0F), 0.65F)
            .color(UiPalette.lerp(isDark() ? 0x24FFFFFF : 0x20000000, UiPalette.withAlpha(accent, 0.35F), 0.45F))
            .build()
      );
   }

   public static void drawRing(Object m, float cx, float cy, float radius, float ratio, int color) {
      float clamped = Math.max(0.0F, Math.min(1.0F, ratio));
      float size = radius * 2.0F;
      float x = cx - radius;
      float y = cy - radius;
      int track = isDark() ? 0x38FFFFFF : 0x30000000;
      arc.render(
         ShapeProperties.create(m, x, y, size, size)
            .round(0.22F)
            .thickness(0.24F)
            .end(360.0F)
            .color(track)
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
      float xp = player.experienceProgress;
      float h = 13.0F;
      drawPanel(m, x, y, width, h, 5.5F);
      FontRenderer f = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      float barArea = Math.max(30.0F, (width - 42.0F) * 0.5F);
      // HP bar
      float hpFrac = Math.max(0.0F, Math.min(1.0F, hp / maxHp));
      float hpX = x + 6.0F;
      rectangle.render(ShapeProperties.create(m, hpX, y + 5.0F, barArea, 3.0F).round(1.5F).color(getBarTrackColor()).build());
      rectangle.render(ShapeProperties.create(m, hpX, y + 5.0F, Math.max(3.0F, barArea * hpFrac), 3.0F).round(1.5F).color(0xFFEF5A6F).build());
      f.drawLeftInRow(m, String.valueOf(Math.round(hp)), hpX + barArea + 3.0F, y, h, getTextColor());
      // XP center badge
      String lvl = String.valueOf(player.experienceLevel);
      f.drawCenteredInRow(m, lvl, x + width * 0.5F - 10.0F, y, 20.0F, h, getAccentColor());
      // Food bar
      float foodFrac = Math.max(0.0F, Math.min(1.0F, food / 20.0F));
      float fdX = x + width - 6.0F - barArea;
      rectangle.render(ShapeProperties.create(m, fdX, y + 5.0F, barArea, 3.0F).round(1.5F).color(getBarTrackColor()).build());
      rectangle.render(ShapeProperties.create(m, fdX, y + 5.0F, Math.max(3.0F, barArea * foodFrac), 3.0F).round(1.5F).color(0xFFF5B74F).build());
      String fStr = String.valueOf(food);
      float fw = f.getStringWidth(fStr);
      f.drawLeftInRow(m, fStr, fdX - fw - 3.0F, y, h, getTextColor());
   }
}
