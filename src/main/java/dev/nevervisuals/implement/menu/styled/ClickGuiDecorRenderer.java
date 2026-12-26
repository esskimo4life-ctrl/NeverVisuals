package dev.nevervisuals.implement.menu.styled;

import com.mojang.blaze3d.textures.FilterMode;
import java.util.Random;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.render.compat.GuiTextureRenderer;

public final class ClickGuiDecorRenderer implements QuickImports {
   private static final Identifier TEX_SNOW = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/snowflake.png");
   private static final Identifier TEX_PETAL = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/petal.png");
   private static final Identifier TEX_SPARK = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/spark.png");
   private static final Identifier TEX_GLOW = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/glow.png");

   private static final int PARTICLE_COUNT = 48;
   private static final int[] SAKURA_SHADES = new int[]{0xFFFFB7D5, 0xFFFFD6E8, 0xFFFF9EC6};

   private static final class Particle {
      float x;
      float y;
      float vx;
      float vy;
      float size;
      float rot;
      float rotSpeed;
      float phase;
      float alpha;
      int variant;
   }

   private final Particle[] particles = new Particle[PARTICLE_COUNT];
   private final Random rng = new Random(20261222L);
   private String lastMode = "";
   private float lastW = -1.0F;
   private float lastH = -1.0F;

   public ClickGuiDecorRenderer() {
      for (int i = 0; i < PARTICLE_COUNT; i++) {
         this.particles[i] = new Particle();
      }
   }

   public void renderParticles(Matrix3x2fStack stack, float sw, float sh, float dt, UiPalette p, String mode) {
      if (mode == null || "Выкл".equals(mode) || sw <= 1.0F || sh <= 1.0F) {
         return;
      }
      if (!mode.equals(this.lastMode) || Math.abs(sw - this.lastW) > 120.0F || Math.abs(sh - this.lastH) > 120.0F) {
         this.seedAll(sw, sh, mode);
         this.lastMode = mode;
         this.lastW = sw;
         this.lastH = sh;
      }

      float t = (System.currentTimeMillis() % 600000L) * 0.001F;
      boolean isSnow = "Снег".equals(mode);
      boolean isSakura = "Сакура".equals(mode);
      Identifier mainTex = isSnow ? TEX_SNOW : (isSakura ? TEX_PETAL : TEX_SPARK);
      int snowColor = ColorUtil.overCol(0xFFEAF4FF, p.accent, 0.14F);
      int sparkCore = ColorUtil.overCol(p.accent, 0xFFFFFFFF, 0.45F);

      for (Particle pt : this.particles) {
         if (isSnow) {
            pt.x += (pt.vx + Mth.sin(t * 1.1F + pt.phase) * 14.0F) * dt;
            pt.y += pt.vy * dt;
            pt.rot += pt.rotSpeed * dt;
            if (pt.y > sh + pt.size) {
               this.resetParticle(pt, sw, sh, mode, false);
            }
            if (pt.x < -pt.size) pt.x = sw + pt.size;
            if (pt.x > sw + pt.size) pt.x = -pt.size;
         } else if (isSakura) {
            pt.x += (pt.vx + Mth.sin(t * 1.6F + pt.phase) * 20.0F) * dt;
            pt.y += pt.vy * dt;
            pt.rot += (pt.rotSpeed + Mth.cos(t * 1.4F + pt.phase) * 0.8F) * dt;
            if (pt.y > sh + pt.size || pt.x > sw + pt.size * 2.0F) {
               this.resetParticle(pt, sw, sh, mode, false);
            }
         } else {
            // Искры: float gently upward and twinkle
            pt.x += (pt.vx + Mth.sin(t * 2.2F + pt.phase) * 10.0F) * dt;
            pt.y += pt.vy * dt;
            pt.rot += pt.rotSpeed * dt;
            if (pt.y < -pt.size * 2.0F) {
               this.resetParticle(pt, sw, sh, mode, false);
            }
         }

         float drawAlpha = pt.alpha;
         int baseRgb;
         if (isSnow) {
            baseRgb = snowColor;
         } else if (isSakura) {
            baseRgb = SAKURA_SHADES[pt.variant % SAKURA_SHADES.length];
         } else {
            float twinkle = 0.45F + 0.55F * (0.5F + 0.5F * Mth.sin(t * 3.8F + pt.phase * 2.0F));
            drawAlpha *= twinkle;
            baseRgb = sparkCore;
         }

         int argb = UiPalette.withAlpha(baseRgb, drawAlpha);
         float half = pt.size * 0.5F;
         stack.pushMatrix();
         stack.translate(pt.x, pt.y);
         if (!isSnow && !isSakura) {
            float haloSize = pt.size * 2.6F;
            float hh = haloSize * 0.5F;
            int haloArgb = UiPalette.withAlpha(p.accent, drawAlpha * 0.42F);
            GuiTextureRenderer.draw(stack, TEX_GLOW, -hh, -hh, haloSize, haloSize, 0.0F, 0.0F, 1.0F, 1.0F, haloArgb, 0.0F, FilterMode.LINEAR);
         }
         stack.rotate(pt.rot);
         GuiTextureRenderer.draw(stack, mainTex, -half, -half, pt.size, pt.size, 0.0F, 0.0F, 1.0F, 1.0F, argb, 0.0F, FilterMode.LINEAR);
         stack.popMatrix();
      }
   }

   private void seedAll(float sw, float sh, String mode) {
      for (Particle pt : this.particles) {
         this.resetParticle(pt, sw, sh, mode, true);
      }
   }

   private void resetParticle(Particle pt, float sw, float sh, String mode, boolean randomY) {
      boolean isSnow = "Снег".equals(mode);
      boolean isSakura = "Сакура".equals(mode);
      pt.phase = this.rng.nextFloat() * 6.2831855F;
      pt.variant = this.rng.nextInt(3);
      pt.rot = this.rng.nextFloat() * 6.2831855F;
      if (isSnow) {
         pt.x = this.rng.nextFloat() * sw;
         pt.size = 6.0F + this.rng.nextFloat() * 9.0F;
         pt.y = randomY ? this.rng.nextFloat() * sh : -pt.size - this.rng.nextFloat() * 24.0F;
         pt.vx = -6.0F + this.rng.nextFloat() * 12.0F;
         pt.vy = 22.0F + this.rng.nextFloat() * 24.0F;
         pt.rotSpeed = -0.6F + this.rng.nextFloat() * 1.2F;
         pt.alpha = 0.38F + this.rng.nextFloat() * 0.44F;
      } else if (isSakura) {
         pt.x = randomY ? this.rng.nextFloat() * sw : -20.0F + this.rng.nextFloat() * (sw * 0.9F);
         pt.size = 8.0F + this.rng.nextFloat() * 10.0F;
         pt.y = randomY ? this.rng.nextFloat() * sh : -pt.size - this.rng.nextFloat() * 28.0F;
         pt.vx = 10.0F + this.rng.nextFloat() * 16.0F;
         pt.vy = 24.0F + this.rng.nextFloat() * 26.0F;
         pt.rotSpeed = -1.6F + this.rng.nextFloat() * 3.2F;
         pt.alpha = 0.45F + this.rng.nextFloat() * 0.40F;
      } else {
         pt.x = this.rng.nextFloat() * sw;
         pt.size = 4.5F + this.rng.nextFloat() * 6.5F;
         pt.y = randomY ? this.rng.nextFloat() * sh : sh + pt.size + this.rng.nextFloat() * 24.0F;
         pt.vx = -8.0F + this.rng.nextFloat() * 16.0F;
         pt.vy = -(20.0F + this.rng.nextFloat() * 28.0F);
         pt.rotSpeed = -1.8F + this.rng.nextFloat() * 3.6F;
         pt.alpha = 0.55F + this.rng.nextFloat() * 0.45F;
      }
   }

   public void renderGarland(
      Matrix3x2fStack stack,
      float navX,
      float navY,
      float navW,
      float navH,
      float mainX,
      float mainY,
      float mainW,
      float mainH,
      UiPalette p
   ) {
      float t = (System.currentTimeMillis() % 600000L) * 0.001F;
      int[] colors = new int[]{0xFFFF4D5E, 0xFFFFD166, 0xFF4ADE80, 0xFF60A5FA, p.accent};
      this.drawHorizontalSpan(stack, mainX + 10.0F, mainX + mainW - 10.0F, mainY + 1.0F, 15, 4.5F, t, colors, 0);
      this.drawHorizontalSpan(stack, navX + 8.0F, navX + navW - 8.0F, navY + 1.0F, 4, 3.5F, t, colors, 15);
      this.drawVerticalSpan(stack, mainX + mainW - 1.0F, mainY + 18.0F, mainY + mainH - 18.0F, 9, 1.0F, t, colors, 19);
      this.drawVerticalSpan(stack, navX + 1.0F, navY + 18.0F, navY + navH - 18.0F, 6, -1.0F, t, colors, 28);
   }

   private void drawHorizontalSpan(
      Matrix3x2fStack stack, float x1, float x2, float y, int bulbCount, float sag, float t, int[] colors, int indexOffset
   ) {
      if (bulbCount <= 0 || x2 <= x1) {
         return;
      }
      int segs = bulbCount * 4;
      float span = x2 - x1;
      for (int i = 0; i < segs; i++) {
         float f0 = (float)i / segs;
         float f1 = (float)(i + 1) / segs;
         float lx = x1 + span * f0;
         float rx = x1 + span * f1;
         float ly = y + sag * Mth.sin((float)Math.PI * ((i % 4) / 4.0F));
         float ry = y + sag * Mth.sin((float)Math.PI * (((i + 1) % 4) / 4.0F));
         float midY = (ly + ry) * 0.5F;
         rectangle.render(ShapeProperties.create(stack, lx, midY - 0.7F, (rx - lx) + 0.5F, 1.4F).round(0.7F).color(0xD820232C).build());
      }
      for (int i = 0; i < bulbCount; i++) {
         float bx = x1 + span * ((i + 0.5F) / bulbCount);
         float by = y + sag;
         int idx = indexOffset + i;
         int baseColor = colors[idx % colors.length];
         float tw = 0.55F + 0.45F * Mth.sin(t * 2.8F + idx * 1.15F);
         this.drawBulb(stack, bx, by, baseColor, tw, 18.0F + 4.0F * tw, 4.4F, 5.6F);
      }
   }

   private void drawVerticalSpan(
      Matrix3x2fStack stack, float x, float y1, float y2, int bulbCount, float outwardSign, float t, int[] colors, int indexOffset
   ) {
      if (bulbCount <= 0 || y2 <= y1) {
         return;
      }
      rectangle.render(ShapeProperties.create(stack, x - 0.7F, y1, 1.4F, y2 - y1).round(0.7F).color(0xD820232C).build());
      float span = y2 - y1;
      for (int i = 0; i < bulbCount; i++) {
         float by = y1 + span * ((i + 0.5F) / bulbCount);
         float bx = x + outwardSign * 2.4F;
         int idx = indexOffset + i;
         int baseColor = colors[idx % colors.length];
         float tw = 0.55F + 0.45F * Mth.sin(t * 2.8F + idx * 1.15F);
         this.drawBulb(stack, bx, by, baseColor, tw, 14.0F + 4.0F * tw, 3.8F, 4.8F);
      }
   }

   private void drawBulb(Matrix3x2fStack stack, float bx, float by, int baseColor, float tw, float glowSize, float bw, float bh) {
      float gh = glowSize * 0.5F;
      int glowCol = UiPalette.withAlpha(baseColor, 0.22F + 0.24F * tw);
      GuiTextureRenderer.draw(stack, TEX_GLOW, bx - gh, by + bh * 0.45F - gh, glowSize, glowSize, 0.0F, 0.0F, 1.0F, 1.0F, glowCol, 0.0F, FilterMode.LINEAR);
      // Socket cap
      rectangle.render(ShapeProperties.create(stack, bx - 1.5F, by - 1.4F, 3.0F, 2.2F).round(0.6F).color(0xFF1A1D24).build());
      // Bulb body
      int bulbCol = ColorUtil.overCol(baseColor, 0xFFFFFFFF, 0.10F + 0.25F * tw);
      rectangle.render(ShapeProperties.create(stack, bx - bw * 0.5F, by + 0.4F, bw, bh).round(bw * 0.5F).color(0xFF000000 | (bulbCol & 0xFFFFFF)).build());
      // Specular highlight dot
      rectangle.render(ShapeProperties.create(stack, bx - bw * 0.25F, by + 1.4F, 1.4F, 1.4F).round(0.7F).color(UiPalette.withAlpha(0xFFFFFFFF, 0.72F)).build());
   }

   public static void renderSantaHat(Object matrix, float iconX, float iconY, float iconSize) {
      UiPalette.drawIcon(matrix, UiIcons.SANTA_HAT, iconX - iconSize * 0.30F, iconY - iconSize * 0.52F, iconSize * 1.05F, iconSize * 1.05F, 0xFFFFFFFF);
   }
}
