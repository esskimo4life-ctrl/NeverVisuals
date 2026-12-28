package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.TerrainShard;
import java.util.List;
import org.joml.Matrix4f;

/**
 * Ported 6 LexoraVisuals kill effects rendered cleanly via NeverVisuals's EffectRenderContext:
 * Blood Nova, Blood Splatter, Cosmic Singularity, Divine Beam, Divine Wrath, Soul Ascension.
 */
final class LexoraKillVisual {
   private static final double TAU = Math.PI * 2.0;

   private LexoraKillVisual() {
   }

   static boolean render(
      KillEffectMode mode,
      EffectRenderContext ctx,
      double ox,
      double floor,
      double oz,
      double t,
      double sec,
      int primaryRgb,
      List<TerrainShard> shards
   ) {
      return switch (mode) {
         case BLOOD_NOVA -> {
            renderBloodNova(ctx, ox, floor, oz, t, sec, shards);
            yield true;
         }
         case BLOOD_SPLATTER -> {
            renderBloodSplatter(ctx, ox, floor, oz, t, sec, shards);
            yield true;
         }
         case COSMIC_SINGULARITY -> {
            renderCosmicSingularity(ctx, ox, floor, oz, t, sec, primaryRgb, shards);
            yield true;
         }
         case DIVINE_BEAM -> {
            renderDivineBeam(ctx, ox, floor, oz, t, sec);
            yield true;
         }
         case DIVINE_WRATH -> {
            renderDivineWrath(ctx, ox, floor, oz, t, sec, shards);
            yield true;
         }
         case SOUL_ASCENSION -> {
            renderSoulAscension(ctx, ox, floor, oz, t, sec, primaryRgb);
            yield true;
         }
         default -> false;
      };
   }

   private static void renderBloodNova(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec, List<TerrainShard> shards) {
      float fade = (float)Math.max(0.0, 1.0 - KillMeshHelper.smooth(0.55, 1.0, t));
      if (fade <= 0.01F) {
         return;
      }
      float r = (float)(0.4 + Math.pow(t, 0.55) * 4.2);
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.12, oz, r, r + 0.35, 40, 0xE61A28, fade * 0.9, sec);
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.25 + t * 1.4, oz, r * 0.65, r * 0.65 + 0.18, 32, 0xFF4A5A, fade * 0.65, -sec);
      });
      renderDroplets(ctx, ox, floor, oz, sec, 0xB80E1A, fade, shards, 1.2);
   }

   private static void renderBloodSplatter(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec, List<TerrainShard> shards) {
      float fade = (float)Math.max(0.0, 1.0 - KillMeshHelper.smooth(0.60, 1.0, t));
      if (fade <= 0.01F) {
         return;
      }
      float puddleR = (float)(0.5 + Math.min(1.0, t * 2.2) * 1.7);
      ctx.submitTranslucentQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.03, oz, 0.0, puddleR, 28, 0x7A0912, fade * 0.85, 0.0);
      });
      renderDroplets(ctx, ox, floor, oz, sec, 0xC81422, fade, shards, 0.95);
   }

   private static void renderCosmicSingularity(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec, int primaryRgb, List<TerrainShard> shards) {
      float grow = (float)KillMeshHelper.smooth(0.0, 0.25, t);
      float collapse = (float)(1.0 - KillMeshHelper.smooth(0.75, 1.0, t));
      float scale = grow * collapse;
      if (scale <= 0.01F) {
         return;
      }
      double cy = floor + 1.25;
      int rgb = primaryRgb == 0 ? 0x8B5CF6 : (primaryRgb & 0xFFFFFF);
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         float coreR = 0.45F * scale;
         KillMeshHelper.emitTiltedRing(m, vc, ox, cy, oz, coreR * 0.8, coreR * 3.8, 36, rgb, scale * 0.85, sec * 2.2, 0.35, 0.18);
         KillMeshHelper.emitTiltedRing(m, vc, ox, cy, oz, coreR * 0.4, coreR * 2.4, 30, 0xDAB8FF, scale * 0.92, -sec * 3.0, -0.25, 0.42);
         for (int i = 0; i < Math.min(48, shards.size()); i++) {
            double ang = i * 0.55 + sec * (2.6 + (i % 5) * 0.4);
            double dist = Math.max(0.15, (1.0 - t) * 3.2 + 0.2 * Math.sin(sec * 4.0 + i));
            double px = ox + Math.cos(ang) * dist;
            double py = cy + Math.sin(ang * 1.3 + i) * 0.55 * (1.0 - t);
            double pz = oz + Math.sin(ang) * dist;
            KillMeshHelper.emitShadedBox(m, vc, px, py, pz, 0.055 * scale, 0.055 * scale, 0.055 * scale, sec, ang, 0.0, i % 3 == 0 ? 0xFFFFFF : 0xA772FF, scale * 0.9, 12.0, 0.3, 0.2, 1.0);
         }
      });
   }

   private static void renderDivineBeam(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec) {
      float alpha = (float)(KillMeshHelper.smooth(0.0, 0.12, t) * (1.0 - KillMeshHelper.smooth(0.68, 1.0, t)));
      if (alpha <= 0.01F) {
         return;
      }
      float radius = (float)(0.42 + 0.25 * Math.sin(t * Math.PI)) * (float)(1.0 - t * 0.35);
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         drawPillar(vc, m, ox, floor, oz, radius, 26.0, 0xFFE57F, alpha * 0.65F, 16);
         drawPillar(vc, m, ox, floor, oz, radius * 0.45F, 26.0, 0xFFFFFF, alpha * 0.85F, 12);
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.08, oz, 0.3, 2.2 * Math.min(1.0, t * 2.0), 32, 0xFFD84A, alpha * 0.8, sec);
         for (int k = 0; k < 3; k++) {
            double ry = floor + 0.4 + ((sec * 2.4 + k * 2.2) % 6.0);
            KillMeshHelper.emitFlatRing(m, vc, ox, ry, oz, radius * 1.4, radius * 1.75, 24, 0xFFF3B0, alpha * 0.72, -sec * 1.8 + k);
         }
      });
   }

   private static void renderDivineWrath(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec, List<TerrainShard> shards) {
      float alpha = (float)(1.0 - KillMeshHelper.smooth(0.55, 1.0, t));
      if (alpha <= 0.01F) {
         return;
      }
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         if (t < 0.45) {
            drawPillar(vc, m, ox, floor, oz, 0.28F * (1.0F - (float)t), 28.0, 0xFFEA8A, alpha * 0.95F, 10);
         }
         float shockR = (float)(0.5 + Math.pow(t, 0.5) * 5.0);
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.10, oz, Math.max(0.1, shockR - 0.35), shockR, 36, 0xFFB830, alpha * 0.9, sec);
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.14, oz, 0.2, 2.0, 28, 0xFFE57F, alpha * 0.6, -sec);
      });
      renderDroplets(ctx, ox, floor, oz, sec, 0xFFD23A, alpha, shards, 1.35);
   }

   private static void renderSoulAscension(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec, int primaryRgb) {
      float alpha = (float)(KillMeshHelper.smooth(0.0, 0.15, t) * (1.0 - KillMeshHelper.smooth(0.70, 1.0, t)));
      if (alpha <= 0.01F) {
         return;
      }
      int col = primaryRgb == 0 ? 0x7AE4FF : (primaryRgb & 0xFFFFFF);
      double riseY = floor + 0.5 + t * 5.5;
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         KillMeshHelper.emitShadedSphere(m, vc, ox, riseY, oz, 0.28 * (1.0 + 0.12 * Math.sin(sec * 8.0)), 8, 12, 0xFFFFFF, alpha * 0.95, false, 0, 0, 1.0);
         KillMeshHelper.emitShadedSphere(m, vc, ox, riseY, oz, 0.44, 8, 12, col, alpha * 0.45, false, 0, 0, 1.0);
         for (int i = 0; i < 3; i++) {
            double ang = sec * 4.2 + i * (TAU / 3.0);
            double r = 0.55 + 0.2 * Math.sin(sec * 3.0 + i);
            for (int k = 0; k < 6; k++) {
               double ka = ang - k * 0.28;
               double ky = riseY - k * 0.22;
               float kf = alpha * (1.0F - k / 6.0F) * 0.8F;
               double sz = 0.07 * (1.0 - k / 8.0);
               KillMeshHelper.emitShadedBox(m, vc, ox + Math.cos(ka) * r, ky, oz + Math.sin(ka) * r, sz, sz, sz, sec, ka, 0.0, col, kf, 10, 0.2, 0.1, 1.0);
            }
         }
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.08, oz, 0.35, 1.15, 28, col, alpha * 0.7, sec);
      });
   }

   private static void renderDroplets(EffectRenderContext ctx, double ox, double floor, double oz, double sec, int rgb, float fade, List<TerrainShard> shards, double speedMul) {
      if (shards.isEmpty()) {
         return;
      }
      ctx.submitTranslucentQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         for (TerrainShard s : shards) {
            double px = ox + s.ox() + s.vx() * sec * speedMul;
            double py = Math.max(floor + 0.03, floor + s.oy() + s.vy() * sec * speedMul - 4.8 * sec * sec);
            double pz = oz + s.oz() + s.vz() * sec * speedMul;
            double sz = Math.max(0.03, s.sx());
            KillMeshHelper.emitShadedBox(m, vc, px, py, pz, sz, sz, sz, sec, s.phase(), 0.0, rgb, fade * 0.92, 16, 0.3, 0.15, 1.0);
         }
      });
   }

   private static void drawPillar(VertexConsumer vc, Matrix4f m, double cx, double y0, double cz, float rad, double h, int rgb, float alpha, int segs) {
      int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
      int r = (rgb >> 16) & 0xFF;
      int g = (rgb >> 8) & 0xFF;
      int b = rgb & 0xFF;
      float yf0 = (float)y0;
      float yf1 = (float)(y0 + h);
      for (int i = 0; i < segs; i++) {
         double a0 = (i * TAU) / segs;
         double a1 = ((i + 1) * TAU) / segs;
         float x0 = (float)cx + (float)Math.cos(a0) * rad;
         float z0 = (float)cz + (float)Math.sin(a0) * rad;
         float x1 = (float)cx + (float)Math.cos(a1) * rad;
         float z1 = (float)cz + (float)Math.sin(a1) * rad;
         vc.addVertex(m, x0, yf0, z0).setColor(r, g, b, a);
         vc.addVertex(m, x1, yf0, z1).setColor(r, g, b, a);
         vc.addVertex(m, x1, yf1, z1).setColor(r, g, b, 0);
         vc.addVertex(m, x0, yf1, z0).setColor(r, g, b, 0);
      }
   }
}
