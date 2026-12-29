package dev.nevervisuals.implement.menu.styled;

import com.mojang.blaze3d.textures.FilterMode;
import java.awt.Color;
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

   private static final int PARTICLE_COUNT = 72;
   private static final int[] SAKURA_SHADES = new int[]{0xFFFFB7D5, 0xFFFFD6E8, 0xFFFF9EC6, 0xFFFFE5F1};
   private static final int[] CLASSIC_COLORS = new int[]{0xFFFF4D5E, 0xFFFFD166, 0xFF45DF95, 0xFF60A5FA, 0xFFC084FC};
   private static final int[] WINTER_COLORS = new int[]{0xFFF0F8FF, 0xFF7DD3FC, 0xFF38BDF8, 0xFFC7D2FE};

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
      float depth; // 0.35 (far) .. 1.0 (near)
      int variant;
   }

   private final Particle[] particles = new Particle[PARTICLE_COUNT];
   private final Random rng = new Random(20261229L);
   private String lastMode = "";
   private float lastW = -1.0F;
   private float lastH = -1.0F;

   // Occasional shooting star state for "Звёзды" mode
   private boolean meteorActive;
   private float meteorX;
   private float meteorY;
   private float meteorVx;
   private float meteorVy;
   private float meteorLife;
   private float meteorMaxLife;
   private float nextMeteorDelay = 2.4F;

   private static final class RopeNode {
      float x;
      float y;
      float oldX;
      float oldY;
      float pinRelX;
      float pinRelY;
      boolean pinned;
      float bulbAngle;
      float bulbAngVel;
      float prevVx;
   }

   private static final int ROPE_COUNT = 25;
   private final RopeNode[] rope = new RopeNode[ROPE_COUNT];
   private boolean ropeInit = false;
   private float ropeMainW = -1.0F;
   private float ropeSegLen = 24.0F;
   private int grabbedNode = -1;
   private int hoveredNode = -1;
   private float prevCursorX = Float.NaN;
   private float prevCursorY = Float.NaN;

   public ClickGuiDecorRenderer() {
      for (int i = 0; i < PARTICLE_COUNT; i++) {
         this.particles[i] = new Particle();
      }
      for (int i = 0; i < ROPE_COUNT; i++) {
         this.rope[i] = new RopeNode();
      }
   }

   public void resetGarland() {
      this.ropeInit = false;
      this.grabbedNode = -1;
      this.hoveredNode = -1;
   }

   private void initRope(float mainX, float mainY, float mainW) {
      float x1 = mainX + 10.0F;
      float x2 = mainX + mainW - 10.0F;
      float span = Math.max(40.0F, x2 - x1);
      float topY = mainY + 1.5F;
      this.ropeMainW = mainW;
      this.ropeSegLen = (span / (ROPE_COUNT - 1)) * 1.07F;
      this.grabbedNode = -1;

      for (int i = 0; i < ROPE_COUNT; i++) {
         float f = i / (float) (ROPE_COUNT - 1);
         float x = x1 + span * f;
         // 3 graceful festoon arches between pins at indices 0, 8, 16, 24
         float archPhase = ((i % 8) / 8.0F);
         boolean isPin = (i == 0 || i == 8 || i == 16 || i == 24);
         float y = isPin ? topY : (topY + 12.0F * Mth.sin((float) Math.PI * archPhase));
         RopeNode n = this.rope[i];
         n.x = x;
         n.y = y;
         n.oldX = x;
         n.oldY = y;
         n.pinRelX = x - mainX;
         n.pinRelY = y - mainY;
         n.pinned = isPin;
         n.bulbAngle = 0.0F;
         n.bulbAngVel = 0.0F;
         n.prevVx = 0.0F;
      }
      this.ropeInit = true;
   }

   public boolean onGarlandMouseClicked(double mx, double my, int button, float mainX, float mainY, boolean physicsEnabled) {
      if (!physicsEnabled || !this.ropeInit) {
         return false;
      }
      int hit = this.findClosestNode((float) mx, (float) my, 12.0F);
      if (hit < 0) {
         return false;
      }
      RopeNode n = this.rope[hit];
      if (button == 0) {
         this.grabbedNode = hit;
         n.x = (float) mx;
         n.y = (float) my;
         if (n.pinned) {
            n.pinRelX = n.x - mainX;
            n.pinRelY = n.y - mainY;
         }
         return true;
      }
      if (button == 1) {
         n.pinned = !n.pinned;
         if (n.pinned) {
            n.pinRelX = n.x - mainX;
            n.pinRelY = n.y - mainY;
            n.oldX = n.x;
            n.oldY = n.y;
         }
         return true;
      }
      return false;
   }

   public boolean onGarlandMouseDragged(double mx, double my, float mainX, float mainY) {
      if (this.grabbedNode < 0 || !this.ropeInit) {
         return false;
      }
      RopeNode n = this.rope[this.grabbedNode];
      float dx = (float) mx - n.x;
      float dy = (float) my - n.y;
      n.oldX = n.x - Mth.clamp(dx, -22.0F, 22.0F);
      n.oldY = n.y - Mth.clamp(dy, -22.0F, 22.0F);
      n.x = (float) mx;
      n.y = (float) my;
      if (n.pinned) {
         n.pinRelX = n.x - mainX;
         n.pinRelY = n.y - mainY;
      }
      return true;
   }

   public boolean onGarlandMouseReleased(int button) {
      if (this.grabbedNode >= 0) {
         this.grabbedNode = -1;
         return true;
      }
      return false;
   }

   private int findClosestNode(float mx, float my, float maxDist) {
      int best = -1;
      float bestD2 = maxDist * maxDist;
      for (int i = 0; i < ROPE_COUNT; i++) {
         RopeNode n = this.rope[i];
         float dx = mx - n.x;
         float dy = my - (n.y + 3.0F);
         float d2 = dx * dx + dy * dy;
         if (d2 <= bestD2) {
            bestD2 = d2;
            best = i;
         }
      }
      return best;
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
         this.meteorActive = false;
      }

      float t = (System.currentTimeMillis() % 600000L) * 0.001F;
      boolean isSnow = "Снег".equals(mode);
      boolean isSakura = "Сакура".equals(mode);
      boolean isFireflies = "Светлячки".equals(mode);
      boolean isStars = "Звёзды".equals(mode);

      int snowBase = ColorUtil.overCol(0xFFEAF6FF, p.accent, 0.12F);
      int sparkCore = ColorUtil.overCol(p.accent, 0xFFFFFFFF, 0.50F);

      for (Particle pt : this.particles) {
         float speedMul = 0.45F + 0.55F * pt.depth;

         if (isSnow) {
            float gust = Mth.sin(t * 0.55F) * 16.0F + Mth.sin(t * 1.15F + pt.phase) * 14.0F;
            pt.x += (pt.vx + gust) * speedMul * dt;
            pt.y += pt.vy * speedMul * dt;
            pt.rot += pt.rotSpeed * dt;
            if (pt.y > sh + pt.size * 1.5F) {
               this.resetParticle(pt, sw, sh, mode, false);
            }
            if (pt.x < -pt.size * 1.5F) pt.x = sw + pt.size * 1.5F;
            if (pt.x > sw + pt.size * 1.5F) pt.x = -pt.size * 1.5F;
         } else if (isSakura) {
            float sway = Mth.sin(t * 1.4F + pt.phase) * 22.0F;
            pt.x += (pt.vx + sway) * speedMul * dt;
            pt.y += pt.vy * speedMul * dt;
            pt.rot += (pt.rotSpeed + Mth.cos(t * 1.25F + pt.phase) * 0.9F) * dt;
            if (pt.y > sh + pt.size * 2.0F || pt.x > sw + pt.size * 2.5F) {
               this.resetParticle(pt, sw, sh, mode, false);
            }
         } else if (isFireflies) {
            pt.x += (pt.vx + Mth.sin(t * 0.85F + pt.phase) * 18.0F) * speedMul * dt;
            pt.y += (pt.vy + Mth.cos(t * 0.72F + pt.phase * 1.3F) * 14.0F) * speedMul * dt;
            if (pt.x < -24.0F) pt.x = sw + 24.0F;
            if (pt.x > sw + 24.0F) pt.x = -24.0F;
            if (pt.y < -24.0F) pt.y = sh + 24.0F;
            if (pt.y > sh + 24.0F) pt.y = -24.0F;
         } else if (isStars) {
            // Very subtle celestial drift
            pt.x += pt.vx * dt;
            pt.y += pt.vy * dt;
            if (pt.x < -10.0F) pt.x = sw + 10.0F;
            if (pt.x > sw + 10.0F) pt.x = -10.0F;
            if (pt.y < -10.0F) pt.y = sh + 10.0F;
            if (pt.y > sh + 10.0F) pt.y = -10.0F;
         } else {
            // Искры: rising glowing embers with gentle drift
            pt.x += (pt.vx + Mth.sin(t * 2.1F + pt.phase) * 11.0F) * speedMul * dt;
            pt.y += pt.vy * speedMul * dt;
            pt.rot += pt.rotSpeed * dt;
            if (pt.y < -pt.size * 2.5F) {
               this.resetParticle(pt, sw, sh, mode, false);
            }
         }

         // Smooth edge fade
         float edgeY = 1.0F;
         if (!isStars) {
            float topFade = Mth.clamp((pt.y + 8.0F) / 36.0F, 0.0F, 1.0F);
            float botFade = Mth.clamp((sh - pt.y + 8.0F) / 36.0F, 0.0F, 1.0F);
            edgeY = Math.min(topFade, botFade);
         }
         float drawAlpha = pt.alpha * (0.45F + 0.55F * pt.depth) * edgeY;
         if (drawAlpha <= 0.015F) {
            continue;
         }

         if (isSnow) {
            float half = pt.size * 0.5F;
            stack.pushMatrix();
            stack.translate(pt.x, pt.y);
            if (pt.depth > 0.72F) {
               float halo = pt.size * 2.2F;
               float hh = halo * 0.5F;
               GuiTextureRenderer.draw(stack, TEX_GLOW, -hh, -hh, halo, halo, 0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(0xFFCDE9FF, drawAlpha * 0.30F), 0.0F, FilterMode.LINEAR);
            }
            stack.rotate(pt.rot);
            GuiTextureRenderer.draw(stack, TEX_SNOW, -half, -half, pt.size, pt.size, 0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(snowBase, drawAlpha), 0.0F, FilterMode.LINEAR);
            stack.popMatrix();
         } else if (isSakura) {
            int shade = SAKURA_SHADES[pt.variant % SAKURA_SHADES.length];
            float tumbleY = 0.45F + 0.55F * Math.abs(Mth.cos(t * 2.2F + pt.phase));
            float half = pt.size * 0.5F;
            stack.pushMatrix();
            stack.translate(pt.x, pt.y);
            if (pt.depth > 0.75F) {
               float halo = pt.size * 2.0F;
               float hh = halo * 0.5F;
               GuiTextureRenderer.draw(stack, TEX_GLOW, -hh, -hh, halo, halo, 0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(shade, drawAlpha * 0.22F), 0.0F, FilterMode.LINEAR);
            }
            stack.rotate(pt.rot);
            stack.scale(1.0F, tumbleY);
            GuiTextureRenderer.draw(stack, TEX_PETAL, -half, -half, pt.size, pt.size, 0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(shade, drawAlpha), 0.0F, FilterMode.LINEAR);
            stack.popMatrix();
         } else if (isFireflies) {
            float pulse = 0.35F + 0.65F * (0.5F + 0.5F * Mth.sin(t * (1.8F + pt.depth * 1.4F) + pt.phase));
            float fa = drawAlpha * pulse;
            int coreRgb = (pt.variant == 0) ? ColorUtil.overCol(p.accent, 0xFFFFFFFF, 0.55F) : 0xFFFFE590;
            int haloRgb = (pt.variant == 0) ? p.accent : 0xFFFFB84D;
            float outer = pt.size * (3.6F + 1.2F * pulse);
            float oh = outer * 0.5F;
            float inner = pt.size * 1.6F;
            float ih = inner * 0.5F;
            GuiTextureRenderer.draw(stack, TEX_GLOW, pt.x - oh, pt.y - oh, outer, outer, 0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(haloRgb, fa * 0.34F), 0.0F, FilterMode.LINEAR);
            GuiTextureRenderer.draw(stack, TEX_GLOW, pt.x - ih, pt.y - ih, inner, inner, 0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(coreRgb, fa * 0.90F), 0.0F, FilterMode.LINEAR);
            float dot = Math.max(1.8F, pt.size * 0.48F);
            rectangle.render(ShapeProperties.create(stack, pt.x - dot * 0.5F, pt.y - dot * 0.5F, dot, dot).round(dot * 0.5F).color(UiPalette.withAlpha(0xFFFFFFFF, fa)).build());
         } else if (isStars) {
            float tw = 0.30F + 0.70F * (0.5F + 0.5F * Mth.sin(t * (1.4F + (pt.variant * 0.9F)) + pt.phase * 2.0F));
            float sa = drawAlpha * tw;
            int tint = pt.variant == 0 ? 0xFFFFFFFF : (pt.variant == 1 ? 0xFFCFE6FF : ColorUtil.overCol(0xFFFFFFFF, p.accent, 0.35F));
            if (pt.depth > 0.65F) {
               float halo = pt.size * (2.6F + tw * 0.8F);
               float hh = halo * 0.5F;
               GuiTextureRenderer.draw(stack, TEX_GLOW, pt.x - hh, pt.y - hh, halo, halo, 0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(tint, sa * 0.42F), 0.0F, FilterMode.LINEAR);
            }
            float half = pt.size * 0.5F;
            GuiTextureRenderer.draw(stack, TEX_SPARK, pt.x - half, pt.y - half, pt.size, pt.size, 0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(tint, sa), 0.0F, FilterMode.LINEAR);
         } else {
            // Искры: rising glowing embers with subtle stretched tail
            float flicker = 0.42F + 0.58F * (0.5F + 0.5F * Mth.sin(t * 4.4F + pt.phase * 2.3F));
            float ea = drawAlpha * flicker;
            float half = pt.size * 0.5F;
            // Subtle stretched tail behind rising spark
            float tailLen = pt.size * (1.8F + pt.depth * 1.4F);
            rectangle.render(
               ShapeProperties.create(stack, pt.x - 0.55F, pt.y, 1.1F, tailLen)
                  .round(0.55F)
                  .color(UiPalette.withAlpha(p.accent, ea * 0.28F))
                  .build()
            );
            stack.pushMatrix();
            stack.translate(pt.x, pt.y);
            float haloOuter = pt.size * 3.2F;
            float ho = haloOuter * 0.5F;
            float haloInner = pt.size * 1.5F;
            float hi = haloInner * 0.5F;
            GuiTextureRenderer.draw(stack, TEX_GLOW, -ho, -ho, haloOuter, haloOuter, 0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(p.accent, ea * 0.36F), 0.0F, FilterMode.LINEAR);
            GuiTextureRenderer.draw(stack, TEX_GLOW, -hi, -hi, haloInner, haloInner, 0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(sparkCore, ea * 0.72F), 0.0F, FilterMode.LINEAR);
            stack.rotate(pt.rot);
            GuiTextureRenderer.draw(stack, TEX_SPARK, -half, -half, pt.size, pt.size, 0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(0xFFFFFFFF, ea), 0.0F, FilterMode.LINEAR);
            stack.popMatrix();
         }
      }

      if (isStars) {
         this.updateAndRenderShootingStar(stack, sw, sh, dt, p);
      }
   }

   private void updateAndRenderShootingStar(Matrix3x2fStack stack, float sw, float sh, float dt, UiPalette p) {
      if (!this.meteorActive) {
         this.nextMeteorDelay -= dt;
         if (this.nextMeteorDelay <= 0.0F) {
            this.meteorActive = true;
            this.meteorLife = 0.0F;
            this.meteorMaxLife = 0.65F + this.rng.nextFloat() * 0.35F;
            this.meteorX = sw * (0.15F + this.rng.nextFloat() * 0.55F);
            this.meteorY = sh * (0.04F + this.rng.nextFloat() * 0.25F);
            float spd = 290.0F + this.rng.nextFloat() * 140.0F;
            this.meteorVx = spd;
            this.meteorVy = spd * (0.42F + this.rng.nextFloat() * 0.22F);
         }
         return;
      }

      this.meteorLife += dt;
      if (this.meteorLife >= this.meteorMaxLife) {
         this.meteorActive = false;
         this.nextMeteorDelay = 3.2F + this.rng.nextFloat() * 4.2F;
         return;
      }

      this.meteorX += this.meteorVx * dt;
      this.meteorY += this.meteorVy * dt;
      float prog = this.meteorLife / this.meteorMaxLife;
      float fade = prog < 0.2F ? prog / 0.2F : (1.0F - prog) / 0.8F;
      int steps = 10;
      for (int i = 0; i < steps; i++) {
         float k = i / (float)steps;
         float tx = this.meteorX - this.meteorVx * 0.012F * i;
         float ty = this.meteorY - this.meteorVy * 0.012F * i;
         float sz = Math.max(1.0F, (1.0F - k) * 3.0F);
         int col = UiPalette.withAlpha(ColorUtil.overCol(0xFFFFFFFF, p.accent, k * 0.65F), fade * (1.0F - k) * 0.85F);
         rectangle.render(ShapeProperties.create(stack, tx - sz * 0.5F, ty - sz * 0.5F, sz, sz).round(sz * 0.5F).color(col).build());
      }
      GuiTextureRenderer.draw(stack, TEX_GLOW, this.meteorX - 7.0F, this.meteorY - 7.0F, 14.0F, 14.0F, 0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(0xFFFFFFFF, fade * 0.72F), 0.0F, FilterMode.LINEAR);
   }

   private void seedAll(float sw, float sh, String mode) {
      for (Particle pt : this.particles) {
         this.resetParticle(pt, sw, sh, mode, true);
      }
   }

   private void resetParticle(Particle pt, float sw, float sh, String mode, boolean randomY) {
      boolean isSnow = "Снег".equals(mode);
      boolean isSakura = "Сакура".equals(mode);
      boolean isFireflies = "Светлячки".equals(mode);
      boolean isStars = "Звёзды".equals(mode);

      pt.phase = this.rng.nextFloat() * 6.2831855F;
      pt.variant = this.rng.nextInt(4);
      pt.depth = 0.35F + this.rng.nextFloat() * 0.65F;
      pt.rot = this.rng.nextFloat() * 6.2831855F;

      if (isSnow) {
         pt.x = this.rng.nextFloat() * sw;
         pt.size = 4.5F + pt.depth * 9.5F;
         pt.y = randomY ? this.rng.nextFloat() * sh : -pt.size - this.rng.nextFloat() * 28.0F;
         pt.vx = -6.0F + this.rng.nextFloat() * 12.0F;
         pt.vy = 20.0F + this.rng.nextFloat() * 24.0F;
         pt.rotSpeed = -0.75F + this.rng.nextFloat() * 1.5F;
         pt.alpha = 0.42F + this.rng.nextFloat() * 0.46F;
      } else if (isSakura) {
         pt.x = randomY ? this.rng.nextFloat() * sw : -24.0F + this.rng.nextFloat() * (sw * 0.9F);
         pt.size = 6.5F + pt.depth * 9.5F;
         pt.y = randomY ? this.rng.nextFloat() * sh : -pt.size - this.rng.nextFloat() * 32.0F;
         pt.vx = 11.0F + this.rng.nextFloat() * 16.0F;
         pt.vy = 22.0F + this.rng.nextFloat() * 26.0F;
         pt.rotSpeed = -1.7F + this.rng.nextFloat() * 3.4F;
         pt.alpha = 0.48F + this.rng.nextFloat() * 0.40F;
      } else if (isFireflies) {
         pt.x = this.rng.nextFloat() * sw;
         pt.y = this.rng.nextFloat() * sh;
         pt.size = 3.0F + pt.depth * 4.5F;
         pt.vx = -9.0F + this.rng.nextFloat() * 18.0F;
         pt.vy = -7.0F + this.rng.nextFloat() * 14.0F;
         pt.rotSpeed = 0.0F;
         pt.alpha = 0.55F + this.rng.nextFloat() * 0.40F;
         pt.variant = this.rng.nextInt(2);
      } else if (isStars) {
         pt.x = this.rng.nextFloat() * sw;
         pt.y = this.rng.nextFloat() * sh;
         pt.size = 2.6F + pt.depth * 5.2F;
         pt.vx = -1.5F + this.rng.nextFloat() * 3.0F;
         pt.vy = -0.8F + this.rng.nextFloat() * 1.6F;
         pt.rotSpeed = 0.0F;
         pt.alpha = 0.45F + this.rng.nextFloat() * 0.50F;
         pt.variant = this.rng.nextInt(3);
      } else {
         pt.x = this.rng.nextFloat() * sw;
         pt.size = 3.2F + pt.depth * 5.8F;
         pt.y = randomY ? this.rng.nextFloat() * sh : sh + pt.size + this.rng.nextFloat() * 28.0F;
         pt.vx = -8.0F + this.rng.nextFloat() * 16.0F;
         pt.vy = -(24.0F + this.rng.nextFloat() * 30.0F);
         pt.rotSpeed = -2.0F + this.rng.nextFloat() * 4.0F;
         pt.alpha = 0.55F + this.rng.nextFloat() * 0.42F;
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
      UiPalette p,
      String mode
   ) {
      this.renderGarlandInteractive(stack, mainX, mainY, mainW, mainH, 0.016F, -9999.0F, -9999.0F, p, mode, false);
   }

   public void renderGarlandInteractive(
      Matrix3x2fStack stack,
      float mainX,
      float mainY,
      float mainW,
      float mainH,
      float dt,
      float mx,
      float my,
      UiPalette p,
      String mode,
      boolean physicsEnabled
   ) {
      if (mode == null || "Выкл".equals(mode)) {
         return;
      }
      float t = (System.currentTimeMillis() % 600000L) * 0.001F;
      if (!this.ropeInit || Math.abs(mainW - this.ropeMainW) > 4.0F) {
         this.initRope(mainX, mainY, mainW);
      }

      float stepDt = Mth.clamp(dt, 0.004F, 0.04F);
      float cursorVx = Float.isNaN(this.prevCursorX) ? 0.0F : Mth.clamp(mx - this.prevCursorX, -20.0F, 20.0F);
      float cursorVy = Float.isNaN(this.prevCursorY) ? 0.0F : Mth.clamp(my - this.prevCursorY, -20.0F, 20.0F);
      this.prevCursorX = mx;
      this.prevCursorY = my;

      if (!physicsEnabled) {
         this.initRope(mainX, mainY, mainW);
         this.hoveredNode = -1;
      } else {
         this.hoveredNode = this.grabbedNode >= 0 ? this.grabbedNode : this.findClosestNode(mx, my, 12.0F);
         // 1. Verlet integration for free nodes + anchor update for pinned nodes
         float grav = 680.0F * stepDt * stepDt;
         for (int i = 0; i < ROPE_COUNT; i++) {
            RopeNode n = this.rope[i];
            if (i == this.grabbedNode) {
               if (n.pinned) {
                  n.pinRelX = n.x - mainX;
                  n.pinRelY = n.y - mainY;
               }
               continue;
            }
            if (n.pinned) {
               n.oldX = n.x;
               n.oldY = n.y;
               n.x = mainX + n.pinRelX;
               n.y = mainY + n.pinRelY;
               continue;
            }
            float vx = (n.x - n.oldX) * 0.985F;
            float vy = (n.y - n.oldY) * 0.985F;
            n.oldX = n.x;
            n.oldY = n.y;

            // Gentle breeze + cursor brush interaction
            float brushX = 0.0F;
            float brushY = 0.0F;
            float dxm = n.x - mx;
            float dym = n.y - my;
            float d2 = dxm * dxm + dym * dym;
            if (d2 < 484.0F && (Math.abs(cursorVx) > 0.2F || Math.abs(cursorVy) > 0.2F)) {
               float falloff = 1.0F - (float) Math.sqrt(d2) / 22.0F;
               brushX = cursorVx * falloff * 0.36F;
               brushY = cursorVy * falloff * 0.36F;
            }
            n.x += vx + brushX;
            n.y += vy + grav + brushY;
         }

         // 2. Relax distance constraints (10 iterations for taut realistic cord)
         for (int iter = 0; iter < 10; iter++) {
            for (int i = 0; i < ROPE_COUNT - 1; i++) {
               RopeNode a = this.rope[i];
               RopeNode b = this.rope[i + 1];
               float dx = b.x - a.x;
               float dy = b.y - a.y;
               float dist = (float) Math.sqrt(dx * dx + dy * dy);
               if (dist < 0.001F) {
                  continue;
               }
               float diff = (dist - this.ropeSegLen) / dist;
               boolean lockA = a.pinned || i == this.grabbedNode;
               boolean lockB = b.pinned || (i + 1) == this.grabbedNode;
               if (lockA && lockB) {
                  continue;
               }
               if (lockA) {
                  b.x -= dx * diff;
                  b.y -= dy * diff;
               } else if (lockB) {
                  a.x += dx * diff;
                  a.y += dy * diff;
               } else {
                  a.x += dx * diff * 0.5F;
                  a.y += dy * diff * 0.5F;
                  b.x -= dx * diff * 0.5F;
                  b.y -= dy * diff * 0.5F;
               }
            }
         }

         // 3. Per-bulb mini-pendulum angular physics (bulbs swing & tilt!)
         for (int i = 0; i < ROPE_COUNT; i++) {
            RopeNode n = this.rope[i];
            float vx = (n.x - n.oldX) / stepDt;
            float ax = Mth.clamp((vx - n.prevVx) / stepDt, -1600.0F, 1600.0F);
            n.prevVx = vx;
            float angAcc = -32.0F * Mth.sin(n.bulbAngle) - 4.2F * n.bulbAngVel - ax * 0.018F;
            n.bulbAngVel += angAcc * stepDt;
            n.bulbAngle = Mth.clamp(n.bulbAngle + n.bulbAngVel * stepDt, -1.45F, 1.45F);
         }
      }

      // 4. Render smooth rotated cord segments between every node pair
      for (int i = 0; i < ROPE_COUNT - 1; i++) {
         RopeNode a = this.rope[i];
         RopeNode b = this.rope[i + 1];
         float dx = b.x - a.x;
         float dy = b.y - a.y;
         float len = (float) Math.sqrt(dx * dx + dy * dy);
         if (len < 0.5F) {
            continue;
         }
         float ang = (float) Math.atan2(dy, dx);
         stack.pushMatrix();
         stack.translate(a.x, a.y);
         stack.rotate(ang);
         rectangle.render(ShapeProperties.create(stack, 0.0F, 0.55F, len + 0.6F, 1.2F).round(0.6F).color(0x45000000).build());
         rectangle.render(ShapeProperties.create(stack, 0.0F, -0.65F, len + 0.6F, 1.3F).round(0.65F).color(0xFF1A1C24).build());
         rectangle.render(ShapeProperties.create(stack, 0.0F, -0.55F, len + 0.6F, 0.45F).color(0x35FFFFFF).build());
         stack.popMatrix();
      }

      // 5. Render swinging glowing bulbs & metallic pin anchors
      for (int i = 0; i < ROPE_COUNT; i++) {
         RopeNode n = this.rope[i];
         int baseColor = resolveGarlandColor(mode, i, ROPE_COUNT, t, p);
         float tw = resolveGarlandBrightness(mode, i, ROPE_COUNT, t);

         stack.pushMatrix();
         stack.translate(n.x, n.y);
         stack.rotate(n.bulbAngle);
         this.drawBulb(stack, 0.0F, 0.0F, baseColor, tw, 17.5F + 5.5F * tw, 4.1F, 5.6F);
         stack.popMatrix();

         // Subtle anchor pin marker for pinned/hovered nodes
         if (physicsEnabled && (n.pinned || i == this.hoveredNode || i == this.grabbedNode)) {
            boolean hot = (i == this.hoveredNode || i == this.grabbedNode);
            float r = hot ? 3.2F : 2.2F;
            rectangle.render(
               ShapeProperties.create(stack, n.x - r, n.y - r, r * 2.0F, r * 2.0F)
                  .round(r)
                  .thickness(0.75F)
                  .outlineColor(hot ? p.accent : 0xFF555966)
                  .color(n.pinned ? (hot ? p.accent : 0xFF282B36) : 0x33101116)
                  .build()
            );
         }
      }
   }

   private void drawCornerDrape(
      Matrix3x2fStack stack,
      float x,
      float y1,
      float length,
      float outwardSign,
      int bulbCount,
      float t,
      UiPalette p,
      String mode,
      int indexOffset,
      int totalBulbs
   ) {
      int segs = 10;
      float sagX = 3.2F * outwardSign;
      for (int i = 0; i < segs; i++) {
         float f0 = i / (float)segs;
         float f1 = (i + 1) / (float)segs;
         float y0 = y1 + length * f0;
         float yy1 = y1 + length * f1;
         float sx = x + sagX * Mth.sin((float)Math.PI * ((f0 + f1) * 0.5F));
         rectangle.render(ShapeProperties.create(stack, sx - 0.6F, y0, 1.2F, (yy1 - y0) + 0.6F).round(0.6F).color(0xFF1A1C24).build());
      }
      for (int i = 0; i < bulbCount; i++) {
         float f = (i + 0.6F) / (bulbCount + 0.2F);
         float by = y1 + length * f;
         float bx = x + sagX * Mth.sin((float)Math.PI * f) + outwardSign * 2.0F;
         int idx = indexOffset + i;
         int baseColor = resolveGarlandColor(mode, idx, totalBulbs, t, p);
         float tw = resolveGarlandBrightness(mode, idx, totalBulbs, t);
         this.drawBulb(stack, bx, by, baseColor, tw, 15.0F + 5.0F * tw, 3.8F, 5.0F);
      }
   }

   private static int resolveGarlandColor(String mode, int idx, int total, float t, UiPalette p) {
      return switch (mode) {
         case "Неон" -> switch (idx % 3) {
            case 0 -> p.accent;
            case 1 -> 0xFF00F0FF;
            default -> 0xFFFF2E93;
         };
         case "Зима" -> WINTER_COLORS[idx % WINTER_COLORS.length];
         case "Радуга" -> {
            float hue = ((idx / (float)Math.max(1, total)) + t * 0.16F) % 1.0F;
            yield 0xFF000000 | (Color.HSBtoRGB(hue, 0.85F, 1.0F) & 0xFFFFFF);
         }
         case "Бегущие огни" -> CLASSIC_COLORS[idx % CLASSIC_COLORS.length];
         case "Волна" -> {
            int[] wavePal = new int[]{p.accent, ColorUtil.overCol(p.accent, 0xFFFFFFFF, 0.35F), 0xFF7DD3FC, ColorUtil.overCol(p.accent, 0xFFFF6BA8, 0.45F)};
            yield wavePal[idx % wavePal.length];
         }
         default -> CLASSIC_COLORS[idx % CLASSIC_COLORS.length]; // Классика
      };
   }

   private static float resolveGarlandBrightness(String mode, int idx, int total, float t) {
      return switch (mode) {
         case "Волна" -> 0.25F + 0.75F * (0.5F + 0.5F * Mth.cos(t * 3.8F - idx * 0.62F));
         case "Бегущие огни" -> {
            int step = (int)(t * 5.2F);
            int rel = Math.floorMod(idx - step, 4);
            yield rel == 0 ? 1.0F : (rel == 1 ? 0.55F : (rel == 2 ? 0.25F : 0.12F));
         }
         case "Неон" -> 0.48F + 0.52F * (0.5F + 0.5F * Mth.sin(t * 4.2F + idx * 0.85F));
         case "Зима" -> 0.40F + 0.60F * (0.5F + 0.5F * Mth.sin(t * 1.9F + idx * 1.37F));
         case "Радуга" -> 0.72F + 0.28F * (0.5F + 0.5F * Mth.sin(t * 2.6F + idx * 0.5F));
         default -> 0.42F + 0.58F * (0.5F + 0.5F * Mth.sin(t * 2.4F + idx * 1.65F)); // Классика
      };
   }

   private void drawBulb(Matrix3x2fStack stack, float bx, float by, int baseColor, float tw, float glowSize, float bw, float bh) {
      // Dual-layer radial bloom (wide soft outer + bright tight inner)
      float outerSize = glowSize * 1.15F;
      float oh = outerSize * 0.5F;
      GuiTextureRenderer.draw(stack, TEX_GLOW, bx - oh, by + bh * 0.55F - oh, outerSize, outerSize, 0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(baseColor, 0.12F + 0.26F * tw), 0.0F, FilterMode.LINEAR);
      float innerSize = glowSize * 0.58F;
      float ih = innerSize * 0.5F;
      GuiTextureRenderer.draw(stack, TEX_GLOW, bx - ih, by + bh * 0.55F - ih, innerSize, innerSize, 0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(ColorUtil.overCol(baseColor, 0xFFFFFFFF, 0.35F), 0.18F + 0.36F * tw), 0.0F, FilterMode.LINEAR);

      // Tiny wire stem + dark metallic socket cap
      rectangle.render(ShapeProperties.create(stack, bx - 0.55F, by - 0.6F, 1.1F, 1.4F).color(0xFF1A1C24).build());
      rectangle.render(ShapeProperties.create(stack, bx - 1.55F, by + 0.4F, 3.1F, 2.0F).round(0.6F).color(0xFF232630).build());

      // Rounded teardrop glass bulb
      int bulbRgb = ColorUtil.overCol(ColorUtil.overCol(0xFF181A22, baseColor, 0.32F + 0.68F * tw), 0xFFFFFFFF, 0.08F + 0.24F * tw);
      rectangle.render(ShapeProperties.create(stack, bx - bw * 0.5F, by + 1.8F, bw, bh).round(bw * 0.5F).color(0xFF000000 | (bulbRgb & 0xFFFFFF)).build());

      // Inner bright filament core
      float coreW = bw * 0.46F;
      float coreH = bh * 0.42F;
      rectangle.render(ShapeProperties.create(stack, bx - coreW * 0.5F, by + 3.1F, coreW, coreH).round(coreW * 0.5F).color(UiPalette.withAlpha(0xFFFFFFFF, 0.25F + 0.65F * tw)).build());

      // Specular glass highlight dot
      rectangle.render(ShapeProperties.create(stack, bx - bw * 0.28F, by + 2.6F, 1.25F, 1.25F).round(0.6F).color(UiPalette.withAlpha(0xFFFFFFFF, 0.78F)).build());
   }
}
