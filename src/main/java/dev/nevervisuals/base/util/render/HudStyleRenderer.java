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
import dev.nevervisuals.base.util.render.compat.GuiMatrixCompat;
import dev.nevervisuals.base.util.render.compat.GuiTextureRenderer;
import dev.nevervisuals.implement.features.modules.client.Theme;
import dev.nevervisuals.implement.menu.styled.UiIcons;

/**
 * Centralized renderer for NeverVisuals HUD draggables.
 */
public final class HudStyleRenderer implements QuickImports {
   private HudStyleRenderer() {
   }

   public static float getDefaultRound() {
      return 9.0F;
   }

   public static int getAccentColor() {
      return CompactHud.active()?CompactHud.BLUE:ColorUtil.getClientColor();
   }

   public static int getAccentColorSecondary() {
      return ColorUtil.getClientColorFade(180);
   }

   public static int getTextColor() {
      return 0xFFF5F7FB;
   }

   public static int getSubTextColor() {
      return 0xFFB4BED2;
   }

   public static void drawPanel(Object matrix, float x, float y, float width, float height) {
      drawPanel(matrix, x, y, width, height, getDefaultRound());
   }

   public static void drawPanel(Object matrix, float x, float y, float width, float height, float round) {
      drawPanel(matrix, x, y, width, height, new float[]{round, round, round, round});
   }

   public static void drawPanel(Object matrix, float x, float y, float width, float height, float[] round) {
      if (width <= 0.5F || height <= 0.5F) {
         return;
      }
      if (CompactHud.active()) {
         float radius=Math.min(8,height*.39F);
         for(int i=3;i>=1;i--) {
            float spread=i*1.5F;
            CompactHud.box(matrix,x-spread,y-spread+1,width+2*spread,height+2*spread,radius+spread,0x10060710);
         }
         CompactHud.box(matrix,x,y,width,height,radius,0xBB201D29);
         return;
      }
      float radius = Math.min(5.5F, Math.min(width, height) * 0.32F);
      rectangle.render(ShapeProperties.create(matrix, x, y, width, height)
         .round(radius).softness(0.45F).color(0xBD110F13).build());
   }

   /**
    * Unified recessed inner card/chip used identically in both Static and Liquid Glass.
    */
   public static void drawSubCard(Object matrix, float x, float y, float width, float height, float round) {
      if (width <= 0.5F || height <= 0.5F) {
         return;
      }
      rectangle.render(
         ShapeProperties.create(matrix, x, y, width, height)
            .round(round)
            .thickness(0.6F)
            .outlineColor(0x1CFFFFFF)
            .color(0x2A080C14)
            .build()
      );
   }

   public static void drawPill(Object matrix, float x, float y, float width, float height) {
      drawPanel(matrix, x, y, width, height, Math.max(2.0F, height * 0.5F));
   }

   public static void drawHeaderBar(Object matrix, float x, float y, float width, float headerHeight) {
      rectangle.render(
         ShapeProperties.create(matrix, x + 2.5F, y + 2.0F, Math.max(1.0F, width - 5.0F), Math.max(1.0F, headerHeight - 3.0F))
            .round(6.5F)
            .color(0x16FFFFFF)
            .build()
      );
   }

   public static void drawSeparator(Object matrix, float x, float y, float width) {
      rectangle.render(ShapeProperties.create(matrix, x, y, width, 0.75F).color(0x1EFFFFFF).build());
   }

   public static void drawVerticalSeparator(Object matrix, float x, float y, float height) {
      rectangle.render(ShapeProperties.create(matrix, x, y, 0.75F, height).color(0x22FFFFFF).build());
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
      int fill = accent ? ColorUtil.multAlpha(acc, 0.24F) : 0x24FFFFFF;
      int outline = accent ? ColorUtil.multAlpha(acc, 0.52F) : 0x26FFFFFF;
      rectangle.render(
         ShapeProperties.create(matrix, x, y, width, height)
            .round(round)
            .thickness(0.65F)
            .outlineColor(outline)
            .color(fill)
            .build()
      );
   }

   public static void drawProgressBar(
      Object matrix, float x, float y, float width, float height, float progress, float ghostProgress, float round
   ) {
      float p = Math.max(0.0F, Math.min(1.0F, progress));
      float gp = Math.max(p, Math.min(1.0F, ghostProgress));
      if (width >= 40 && height >= 2) {
         float step = (width + 1) / 10;
         int color = getAccentColor();
         for (int i = 0; i < 10; ++i) {
            float left = x + step * i;
            float cell = step - 1;
            float fill = Math.min(1, p * 10 - i);
            int track = gp * 10 > i ? ColorUtil.multAlpha(color, 0.35F) : 0x38FFFFFF;
            rectangle.render(ShapeProperties.create(matrix, left, y, cell, height).round(0.8F).color(track).build());
            if (fill > 0) rectangle.render(ShapeProperties.create(matrix, left, y, cell * fill, height)
               .round(Math.min(0.8F, cell * fill * 0.5F)).color(color).build());
         }
         return;
      }
      rectangle.render(
         ShapeProperties.create(matrix, x, y, width, height)
            .round(round)
            .thickness(0.5F)
            .outlineColor(0x18FFFFFF)
            .color(0x38070A12)
            .build()
      );

      int c1 = getAccentColor();
      int c2 = getAccentColorSecondary();
      if (gp > p + 0.005F) {
         float gw = Math.max(height, width * gp);
         rectangle.render(
            ShapeProperties.create(matrix, x, y, gw, height)
               .round(round)
               .color(ColorUtil.multAlpha(c1, 0.36F))
               .build()
         );
      }

      if (p > 0.005F) {
         float pw = Math.max(height, width * p);
         rectangle.render(
            ShapeProperties.create(matrix, x, y, pw, height)
               .round(round)
               .color(c1, c1, c2, c2)
               .build()
         );
         if (height >= 2.8F && pw > 4.0F) {
            rectangle.render(
               ShapeProperties.create(matrix, x + 1.0F, y + 0.5F, Math.max(1.0F, pw - 2.0F), 0.9F)
                  .round(0.45F)
                  .color(0x26FFFFFF)
                  .build()
            );
         }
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
      var font = Fonts.getSize(14, Fonts.Type.INTER_DEFAULT);
      if (CompactHud.active()) {
         String label=switch(title) {
            case "Effects" -> "Эффекты";
            case "Keybinds" -> "Бинды";
            case "Cooldowns" -> "Кулдауны";
            default -> title.startsWith("Inventory") ? "Инвентарь" : title;
         };
         drawPanel(matrix,x,y,width,height);
         font.drawLeftInRow(matrix,label,x+7,y+1,18,getTextColor());
         drawIcon(matrix,icon,x+width-15,y+6,8,8,CompactHud.BLUE);
         CompactHud.box(matrix,x+8+font.getStringWidth(label),y+10,Math.max(1,width-27-font.getStringWidth(label)),.5F,.2F,0x19FFFFFF);
         return;
      }
      float titleWidth = font.getStringWidth(title) + 24;
      float left = x + (width - titleWidth) / 2;
      drawPanel(matrix, left, y, titleWidth, 17);
      drawIcon(matrix, icon, left + 6, y + 5, 7, 7, getAccentColor());
      font.drawLeftInRow(matrix, title, left + 18, y, 17, getTextColor());
      if (height > 23) drawPanel(matrix, x, y + 19, width, height - 19);
   }

   public static float getFramedHeaderHeight() {
      return 19.0F;
   }

   public static void drawFramedPanel(Object matrix, float x, float y, float width, float height, String title, String right, Identifier icon) {
      String label = right == null || right.isBlank() ? title : title + "  " + right;
      drawList(matrix, x, y, width, height, label, icon);
   }
}
