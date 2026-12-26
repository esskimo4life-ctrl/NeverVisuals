package dev.nevervisuals.implement.menu.styled;

import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import dev.nevervisuals.api.system.pipeline.HudRenderPipeline;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.render.compat.GuiMatrixCompat;
import dev.nevervisuals.base.util.render.compat.GuiTextureRenderer;
import dev.nevervisuals.implement.features.modules.client.Theme;

/**
 * Never Visuals menu colors and controls.
 */
public final class UiPalette implements QuickImports {
   public final int accent;
   public final int accent2;
   public final int windowBgTop;
   public final int windowBgBot;
   public final int windowOutline;
   public final float windowOutlineThickness;
   public final float windowRound;

   public final int sidebarBg;
   public final int divider;
   public final int cardBg;
   public final int cardActiveBg;
   public final int cardBorder;
   public final float cardRound;

   public final int ctrlBg;
   public final int ctrlBorder;
   public final int textPrimary;
   public final int textSecondary;
   public final int textMuted;


   private UiPalette() {
      this.accent = ColorUtil.getClientColor();
      this.accent2 = this.accent;

      this.windowBgTop = 0xE9161217;
      this.windowBgBot = this.windowBgTop;
      this.windowOutline = 0x0AFFFFFF;
      this.windowOutlineThickness = 1.0F;
      this.windowRound = 16.0F;

      this.sidebarBg = 0xC1161217;
      this.divider = 0x16FFFFFF;
      this.cardBg = 0x99100E12;
      this.cardActiveBg = lerp(0xE51B161C, accent, 0.14F);
      this.cardBorder = 0x08FFFFFF;
      this.cardRound = 7.0F;

      this.ctrlBg = 0xB42A232A;
      this.ctrlBorder = 0x1FFFFFFF;
      this.textPrimary = 0xFFFFFFFF;
      this.textSecondary = 0xFFD5CDD2;
      this.textMuted = 0xFFA79BA4;
   }

   public static UiPalette current() {
      return new UiPalette();
   }

   public void panel(Object matrix, float x, float y, float w, float h, float radius, int color) {
      rectangle.render(ShapeProperties.create(matrix, x, y, w, h).round(radius).softness(0.45F).color(color).build());
   }

   public void drawCard(Object matrix, float x, float y, float w, float h, boolean active, boolean hovered) {
      int fill = active ? this.cardActiveBg : (hovered ? ColorUtil.overCol(this.cardBg, 0xFFFFFFFF, 0.08F) : this.cardBg);
      int border = active ? withAlpha(this.accent, 0.24F) : (hovered ? 0x48FFFFFF : this.cardBorder);
      rectangle.render(
         ShapeProperties.create(matrix, x, y, w, h)
            .round(this.cardRound)
            .thickness(0.85F)
            .softness(0.4F)
            .outlineColor(border)
            .color(fill)
            .build()
      );
   }

   public void drawControl(Object matrix, float x, float y, float w, float h, float round, boolean highlighted) {
      int fill = highlighted ? ColorUtil.overCol(this.ctrlBg, this.accent, 0.30F) : this.ctrlBg;
      int border = highlighted ? ColorUtil.overCol(this.ctrlBorder, this.accent, 0.80F) : this.ctrlBorder;
      rectangle.render(
         ShapeProperties.create(matrix, x, y, w, h)
            .round(round)
            .thickness(0.75F)
            .softness(0.4F)
            .outlineColor(border)
            .color(fill)
            .build()
      );
   }

   public void drawSwitch(Object matrix, float x, float y, boolean checked) {
      this.drawSwitchAnimated(matrix, x, y, checked ? 1.0F : 0.0F);
   }

   public void drawSwitchAnimated(Object matrix, float x, float y, float progress) {
      float p = Mth.clamp(progress, 0.0F, 1.0F);
      float w = 28.0F;
      float h = 16.0F;
      float r = 8.0F;
      int offTrack = 0x30FFFFFF;
      int track = lerp(offTrack, this.accent, p);
      int offBorder = 0x44FFFFFF;
      int onBorder = ColorUtil.overCol(this.accent, 0xFFFFFFFF, 0.30F);
      int border = lerp(offBorder, onBorder, p);
      rectangle.render(
         ShapeProperties.create(matrix, x - 4.0F, y - 2.0F, w, h)
            .round(r)
            .thickness(0.75F)
            .outlineColor(border)
            .color(track)
            .build()
      );
      float knob = 12.0F;
      float kx = (x - 4.0F + 2.0F) + (w - 4.0F - knob) * p;
      rectangle.render(ShapeProperties.create(matrix, kx, y - 2.0F + 2.0F, knob, knob).round(knob * 0.5F).color(0xFFFFFFFF).build());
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

   public static void drawNeverLogoTile(Object matrix, float x, float y, float size, int accentColor) {
      float r = size * 0.28F;
      rectangle.render(
         ShapeProperties.create(matrix, x, y, size, size)
            .round(r)
            .thickness(0.6F)
            .outlineColor(0x1BFFFFFF)
            .color(0xFF0A0A0D)
            .build()
      );
      float pad = size * 0.17F;
      drawIcon(matrix, UiIcons.NEVER_LOGO, x + pad, y + pad, size - pad * 2.0F, size - pad * 2.0F, accentColor);
   }

   public static int lerp(int a, int b, float t) {
      t = Mth.clamp(t, 0.0F, 1.0F);
      int aa = (a >>> 24) & 0xFF;
      int ar = (a >> 16) & 0xFF;
      int ag = (a >> 8) & 0xFF;
      int ab = a & 0xFF;
      int ba = (b >>> 24) & 0xFF;
      int br = (b >> 16) & 0xFF;
      int bg = (b >> 8) & 0xFF;
      int bb = b & 0xFF;
      return (Math.round(aa + (ba - aa) * t) << 24)
         | (Math.round(ar + (br - ar) * t) << 16)
         | (Math.round(ag + (bg - ag) * t) << 8)
         | Math.round(ab + (bb - ab) * t);
   }

   public static int withAlpha(int rgbOrArgb, float alpha01) {
      int a = Math.round(Mth.clamp(alpha01, 0.0F, 1.0F) * 255.0F);
      return (a << 24) | (rgbOrArgb & 0x00FFFFFF);
   }
}
