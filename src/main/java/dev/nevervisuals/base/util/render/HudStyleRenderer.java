package dev.nevervisuals.base.util.render;

import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.pipeline.HudRenderPipeline;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.render.compat.GuiMatrixCompat;
import dev.nevervisuals.base.util.render.compat.GuiTextureRenderer;
import dev.nevervisuals.implement.menu.styled.UiIcons;

/**
 * Centralized unified obsidian renderer for all NeverVisuals HUD draggables.
 */
public final class HudStyleRenderer implements QuickImports {
   private HudStyleRenderer() {
   }

   public static float getDefaultRound() {
      return ModernHudStyle.getDefaultRound();
   }

   public static int getAccentColor() {
      return ColorUtil.getClientColor();
   }

   public static int getAccentColorSecondary() {
      return ColorUtil.getClientColorFade(180);
   }

   public static int getTextColor() {
      return ModernHudStyle.TEXT_COLOR;
   }

   public static int getSubTextColor() {
      return ModernHudStyle.SUB_TEXT_COLOR;
   }

   public static void drawPanel(Object matrix, float x, float y, float width, float height) {
      drawPanel(matrix, x, y, width, height, getDefaultRound());
   }

   public static void drawPanel(Object matrix, float x, float y, float width, float height, float round) {
      if (width <= 0.5F || height <= 0.5F) {
         return;
      }
      float r = Math.min(round > 0.0F ? round : getDefaultRound(), Math.min(width, height) * 0.5F);
      // Theme-synced translucent dark glass body (single-pass for high FPS)
      rectangle.render(
         ShapeProperties.create(matrix, x, y, width, height)
            .round(r)
            .thickness(0.75F)
            .outlineColor(ModernHudStyle.getBorderColor())
            .softness(0.3F)
            .color(ModernHudStyle.getBodyColor())
            .build()
      );
      // Crisp 1px top sheen highlight line inspired by NeverHud
      if (width > r * 2.0F + 2.0F) {
         float inset = Math.max(3.0F, r * 0.72F);
         rectangle.render(
            ShapeProperties.create(matrix, x + inset, y + 0.7F, width - inset * 2.0F, 0.75F)
               .round(0.35F)
               .color(ModernHudStyle.getHighlightColor())
               .build()
         );
      }
   }

   public static void drawPanel(Object matrix, float x, float y, float width, float height, float[] round) {
      drawPanel(matrix, x, y, width, height, round != null && round.length > 0 ? round[0] : getDefaultRound());
   }

   /**
    * Unified recessed inner card/slot/pill used across HUD widgets.
    */
   public static void drawSubCard(Object matrix, float x, float y, float width, float height, float round) {
      if (width <= 0.5F || height <= 0.5F) {
         return;
      }
      rectangle.render(
         ShapeProperties.create(matrix, x, y, width, height)
            .round(round)
            .thickness(0.65F)
            .outlineColor(ModernHudStyle.getSlotBorderColor())
            .color(ModernHudStyle.getSlotColor())
            .build()
      );
   }

   public static void drawPill(Object matrix, float x, float y, float width, float height) {
      drawPanel(matrix, x, y, width, height, Math.max(2.0F, height * 0.5F));
   }

   public static void drawHeaderBar(Object matrix, float x, float y, float width, float headerHeight) {
      float r = Math.min(getDefaultRound(), Math.min(width, headerHeight) * 0.5F);
      rectangle.render(
         ShapeProperties.create(matrix, x + 0.7F, y + 0.7F, Math.max(1.0F, width - 1.4F), Math.max(1.0F, headerHeight - 0.7F))
            .round(Math.max(1.0F, r - 0.5F), Math.max(1.0F, r - 0.5F), 0.0F, 0.0F)
            .color(ModernHudStyle.getHeaderColor())
            .build()
      );
   }

   public static void drawSeparator(Object matrix, float x, float y, float width) {
      rectangle.render(ShapeProperties.create(matrix, x, y, width, 0.7F).color(ModernHudStyle.getDividerColor()).build());
   }

   public static void drawVerticalSeparator(Object matrix, float x, float y, float height) {
      rectangle.render(ShapeProperties.create(matrix, x, y, 0.7F, height).color(ModernHudStyle.getDividerColor()).build());
   }

   public static void drawAccentStub(Object matrix, float x, float y, float width, float height) {
      rectangle.render(
         ShapeProperties.create(matrix, x, y, width, height)
            .round(Math.min(width, height) * 0.5F)
            .color(getAccentColor())
            .build()
      );
   }

   public static void drawBadge(Object matrix, float x, float y, float width, float height, float round, boolean accent) {
      int acc = getAccentColor();
      int fill = accent ? acc : ModernHudStyle.getSlotColor();
      int outline = accent ? acc : ModernHudStyle.getSlotBorderColor();
      rectangle.render(
         ShapeProperties.create(matrix, x, y, width, height)
            .round(round)
            .thickness(0.65F)
            .outlineColor(outline)
            .color(fill)
            .build()
      );
   }

   public static void drawDragHandle(Object matrix, float cx, float cy) {
      int col = 0xFF5A5E69;
      // Crisp 4-way crosshair move glyph
      rectangle.render(ShapeProperties.create(matrix, cx - 2.6F, cy - 0.45F, 5.2F, 0.9F).round(0.45F).color(col).build());
      rectangle.render(ShapeProperties.create(matrix, cx - 0.45F, cy - 2.6F, 0.9F, 5.2F).round(0.45F).color(col).build());
      // Diagonal arrow tips
      rectangle.render(ShapeProperties.create(matrix, cx - 2.8F, cy - 2.8F, 1.3F, 1.3F).round(0.6F).color(col).build());
      rectangle.render(ShapeProperties.create(matrix, cx + 1.5F, cy - 2.8F, 1.3F, 1.3F).round(0.6F).color(col).build());
      rectangle.render(ShapeProperties.create(matrix, cx - 2.8F, cy + 1.5F, 1.3F, 1.3F).round(0.6F).color(col).build());
      rectangle.render(ShapeProperties.create(matrix, cx + 1.5F, cy + 1.5F, 1.3F, 1.3F).round(0.6F).color(col).build());
   }

   public static void drawProgressBar(
      Object matrix, float x, float y, float width, float height, float progress, float ghostProgress, float round
   ) {
      float p = Math.max(0.0F, Math.min(1.0F, progress));
      float gp = Math.max(p, Math.min(1.0F, ghostProgress));
      float r = Math.min(round, height * 0.5F);
      rectangle.render(
         ShapeProperties.create(matrix, x, y, width, height)
            .round(r)
            .color(ModernHudStyle.BAR_TRACK)
            .build()
      );

      int acc = getAccentColor();
      if (gp > p + 0.005F) {
         float gw = Math.max(height, width * gp);
         rectangle.render(
            ShapeProperties.create(matrix, x, y, gw, height)
               .round(r)
               .color(ColorUtil.multAlpha(acc, 0.32F))
               .build()
         );
      }

      if (p > 0.005F) {
         float pw = Math.max(height, width * p);
         rectangle.render(
            ShapeProperties.create(matrix, x, y, pw, height)
               .round(r)
               .color(acc)
               .build()
         );
      }
   }

   public static void drawIcon(Object matrix, Identifier tex, float x, float y, float w, float h, int color) {
      HudRenderPipeline pipeline = HudRenderPipeline.getInstance();
      if (pipeline.isActive()) {
         Matrix4f snap = new Matrix4f(GuiMatrixCompat.positionMatrix(matrix));
         pipeline.recordVanilla(
            () -> GuiTextureRenderer.draw(snap, tex, x, y, w, h, color, 0.0F, FilterMode.LINEAR),
            HudRenderPipeline.VanillaLayer.AFTER_RECT
         );
      } else {
         GuiTextureRenderer.draw(matrix, tex, x, y, w, h, color, 0.0F, FilterMode.LINEAR);
      }
   }

   public static void drawLogoTile(Object matrix, float x, float y, float size) {
      drawIcon(matrix, UiIcons.NEVER_LOGO, x, y, size, size, getAccentColor());
   }

   public static void drawList(Object matrix, float x, float y, float width, float height, String title, Identifier icon) {
      float headerH = getFramedHeaderHeight();
      float round = getDefaultRound();
      drawPanel(matrix, x, y, width, height, round);
      drawHeaderBar(matrix, x, y, width, Math.min(headerH, height));
      drawSeparator(matrix, x + 0.7F, y + headerH, Math.max(1.0F, width - 1.4F));

      int iconColor = icon == UiIcons.SERVER_HOLYWORLD ? 0xFFFFFFFF : getAccentColor();
      if (icon != null) {
         drawIcon(matrix, icon, x + 7.5F, y + 5.5F, 9.0F, 9.0F, iconColor);
      }
      FontRenderer font = Fonts.getSize(12, Fonts.Type.INTER_BOLD);
      font.drawLeftInRow(matrix, title, x + (icon != null ? 20.0F : 8.0F), y, headerH, getTextColor());

      if (PlayerIntersectionUtil.isChatOrMenu(mc.screen)) {
         drawDragHandle(matrix, x + width - 11.0F, y + headerH * 0.5F);
      }
   }

   public static float getFramedHeaderHeight() {
      return 20.0F;
   }

   public static void drawFramedPanel(Object matrix, float x, float y, float width, float height, String title, String right, Identifier icon) {
      String label = right == null || right.isBlank() ? title : title + "  " + right;
      drawList(matrix, x, y, width, height, label, icon);
   }
}
