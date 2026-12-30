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
 * Centralized unified borderless HUD renderer for all NeverVisuals draggables.
 * Zero outlines/borders anywhere — clean translucent rounded panels & detached header pills.
 */
public final class HudStyleRenderer implements QuickImports {
   public static final float HEADER_PILL_H = 16.5F;
   public static final float HEADER_GAP = 3.5F;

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
      rectangle.render(
         ShapeProperties.create(matrix, x, y, width, height)
            .round(r)
            .softness(0.35F)
            .color(ModernHudStyle.getBodyColor())
            .build()
      );
   }

   public static void drawPanel(Object matrix, float x, float y, float width, float height, float[] round) {
      drawPanel(matrix, x, y, width, height, round != null && round.length > 0 ? round[0] : getDefaultRound());
   }

   /**
    * Borderless subtle inner slot/pill fill.
    */
   public static void drawSubCard(Object matrix, float x, float y, float width, float height, float round) {
      if (width <= 0.5F || height <= 0.5F) {
         return;
      }
      float r = Math.min(round, Math.min(width, height) * 0.5F);
      rectangle.render(
         ShapeProperties.create(matrix, x, y, width, height)
            .round(r)
            .softness(0.25F)
            .color(0x22FFFFFF)
            .build()
      );
   }

   public static void drawPill(Object matrix, float x, float y, float width, float height) {
      drawPanel(matrix, x, y, width, height, Math.max(2.0F, height * 0.5F));
   }

   public static void drawHeaderBar(Object matrix, float x, float y, float width, float headerHeight) {
      if (width <= 0.5F || headerHeight <= 0.5F) {
         return;
      }
      float r = Math.min(getDefaultRound(), Math.min(width, headerHeight) * 0.5F);
      rectangle.render(
         ShapeProperties.create(matrix, x, y, width, headerHeight)
            .round(r, r, 0.0F, 0.0F)
            .color(ModernHudStyle.getHeaderColor())
            .build()
      );
   }

   public static void drawSeparator(Object matrix, float x, float y, float width) {
      // Intentionally kept minimal & subtle without hard borders
      rectangle.render(ShapeProperties.create(matrix, x, y, width, 0.6F).color(0x16FFFFFF).build());
   }

   public static void drawVerticalSeparator(Object matrix, float x, float y, float height) {
      rectangle.render(ShapeProperties.create(matrix, x, y, 0.6F, height).color(0x16FFFFFF).build());
   }

   public static void drawAccentStub(Object matrix, float x, float y, float width, float height) {
      rectangle.render(
         ShapeProperties.create(matrix, x, y, width, height)
            .round(Math.min(width, height) * 0.5F)
            .color(getAccentColor())
            .build()
      );
   }

   /**
    * Borderless rounded badge pill (accent fill or subtle translucent fill).
    */
   public static void drawBadge(Object matrix, float x, float y, float width, float height, float round, boolean accent) {
      if (width <= 0.5F || height <= 0.5F) {
         return;
      }
      float r = Math.min(round, Math.min(width, height) * 0.5F);
      int fill = accent ? getAccentColor() : 0x26FFFFFF;
      rectangle.render(
         ShapeProperties.create(matrix, x, y, width, height)
            .round(r)
            .softness(0.25F)
            .color(fill)
            .build()
      );
   }

   public static void drawDragHandle(Object matrix, float cx, float cy) {
      int col = 0x66FFFFFF;
      rectangle.render(ShapeProperties.create(matrix, cx - 2.4F, cy - 0.4F, 4.8F, 0.8F).round(0.4F).color(col).build());
      rectangle.render(ShapeProperties.create(matrix, cx - 0.4F, cy - 2.4F, 0.8F, 4.8F).round(0.4F).color(col).build());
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
               .color(ColorUtil.multAlpha(acc, 0.30F))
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

   /**
    * 1:1 detached floating header pill centered above a separate borderless body card.
    */
   public static void drawList(Object matrix, float x, float y, float width, float height, String title, Identifier icon) {
      float totalHeader = getFramedHeaderHeight();
      FontRenderer font = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      float textW = title == null ? 0.0F : font.getStringWidth(title);
      float iconExtra = icon != null ? 13.0F : 0.0F;
      float pillW = Math.min(width, Math.max(42.0F, 14.0F + iconExtra + textW));
      float pillX = x + (width - pillW) * 0.5F;

      // Floating header pill
      drawPanel(matrix, pillX, y, pillW, HEADER_PILL_H, 6.5F);
      float contentW = iconExtra + textW;
      float contentX = pillX + (pillW - contentW) * 0.5F;
      int iconColor = icon == UiIcons.SERVER_HOLYWORLD ? 0xFFFFFFFF : getAccentColor();
      if (icon != null) {
         drawIcon(matrix, icon, contentX, y + (HEADER_PILL_H - 9.0F) * 0.5F, 9.0F, 9.0F, iconColor);
      }
      if (title != null && !title.isEmpty()) {
         font.drawLeftInRow(matrix, title, contentX + iconExtra, y, HEADER_PILL_H, getTextColor());
      }

      // Separate borderless body card below
      float bodyY = y + totalHeader;
      float bodyH = Math.max(10.0F, height - totalHeader);
      drawPanel(matrix, x, bodyY, width, bodyH, 7.5F);

      if (PlayerIntersectionUtil.isChatOrMenu(mc.screen)) {
         drawDragHandle(matrix, x + width - 7.5F, bodyY + 6.5F);
      }
   }

   public static float getFramedHeaderHeight() {
      return HEADER_PILL_H + HEADER_GAP;
   }

   public static void drawFramedPanel(Object matrix, float x, float y, float width, float height, String title, String right, Identifier icon) {
      String label = right == null || right.isBlank() ? title : title + " " + right;
      drawList(matrix, x, y, width, height, label, icon);
   }
}
