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


   private static UiPalette cachedPalette;
   private static int cachedAccent = Integer.MIN_VALUE;

   private UiPalette(int accent) {
      this.accent = accent;
      this.accent2 = accent;

      // Subtle theme-tinted dark obsidian surfaces (harmonized across ClickGUI, HUD & ESC)
      this.windowBgTop = lerp(0xF60E0D14, accent, 0.045F);
      this.windowBgBot = lerp(0xF60B0A10, accent, 0.032F);
      this.windowOutline = lerp(0xFF262433, accent, 0.22F);
      this.windowOutlineThickness = 0.85F;
      this.windowRound = 12.0F;

      this.sidebarBg = lerp(0xFC0B0A10, accent, 0.035F);
      this.divider = lerp(0xFF1E1D28, accent, 0.14F);
      this.cardBg = lerp(0xFF14131C, accent, 0.055F);
      this.cardActiveBg = lerp(0xFF1B1926, accent, 0.11F);
      this.cardBorder = lerp(0xFF23222F, accent, 0.16F);
      this.cardRound = 8.0F;

      this.ctrlBg = lerp(0xFF1B1A26, accent, 0.065F);
      this.ctrlBorder = lerp(0xFF282736, accent, 0.18F);
      this.textPrimary = 0xFFF4F3F8;
      this.textSecondary = 0xFF9C99AA;
      this.textMuted = 0xFF6B6879;
   }

   public static int contrastText(int bgArgb) {
      int r = (bgArgb >> 16) & 0xFF;
      int g = (bgArgb >> 8) & 0xFF;
      int b = bgArgb & 0xFF;
      double lum = 0.299 * r + 0.587 * g + 0.114 * b;
      return lum > 168.0 ? 0xFF101116 : 0xFFFFFFFF;
   }

   public static UiPalette current() {
      int acc = ColorUtil.getClientColor();
      if (cachedPalette == null || cachedAccent != acc) {
         cachedAccent = acc;
         cachedPalette = new UiPalette(acc);
      }
      return cachedPalette;
   }

   public void panel(Object matrix, float x, float y, float w, float h, float radius, int color) {
      rectangle.render(ShapeProperties.create(matrix, x, y, w, h).round(radius).softness(0.45F).color(color).build());
   }

   public void drawCard(Object matrix, float x, float y, float w, float h, boolean active, boolean hovered) {
      int fill = active ? this.cardActiveBg : (hovered ? 0xFF15161D : this.cardBg);
      int border = active ? 0xFF23252F : (hovered ? 0xFF2A2C37 : this.cardBorder);
      rectangle.render(
         ShapeProperties.create(matrix, x, y, w, h)
            .round(this.cardRound)
            .thickness(0.75F)
            .softness(0.35F)
            .outlineColor(border)
            .color(fill)
            .build()
      );
   }

   public void drawControl(Object matrix, float x, float y, float w, float h, float round, boolean highlighted) {
      int fill = highlighted ? lerp(this.ctrlBg, this.accent, 0.16F) : this.ctrlBg;
      int border = highlighted ? lerp(this.ctrlBorder, withAlpha(this.accent, 0.65F), 0.60F) : this.ctrlBorder;
      rectangle.render(
         ShapeProperties.create(matrix, x, y, w, h)
            .round(round)
            .thickness(0.7F)
            .softness(0.3F)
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
      float w = 24.0F;
      float h = 12.5F;
      float r = h * 0.5F;
      int offTrack = 0xFF22242C;
      int track = lerp(offTrack, this.accent, p);
      int offBorder = 0xFF2D303A;
      int border = lerp(offBorder, this.accent, p);
      rectangle.render(
         ShapeProperties.create(matrix, x, y, w, h)
            .round(r)
            .thickness(0.65F)
            .outlineColor(border)
            .color(track)
            .build()
      );
      float knob = 8.5F;
      float kx = x + 2.0F + (w - 4.0F - knob) * p;
      float ky = y + (h - knob) * 0.5F;
      int knobCol = lerp(0xFF4D505E, contrastText(this.accent), p);
      rectangle.render(ShapeProperties.create(matrix, kx, ky, knob, knob).round(knob * 0.5F).color(knobCol).build());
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
