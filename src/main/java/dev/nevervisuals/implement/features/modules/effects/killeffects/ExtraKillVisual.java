package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.TerrainShard;
import java.util.List;
import org.joml.Matrix4f;

/**
 * Additional kill effects rendered via NeverVisuals's EffectRenderContext:
 * Blood Nova, Blood Splatter, Cosmic Singularity, Divine Beam, Divine Wrath, Soul Ascension.
 */
final class ExtraKillVisual {
   private static final double TAU = Math.PI * 2.0;

   private ExtraKillVisual() {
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
         case COFFIN -> {
            renderCoffinDance(ctx, ox, floor, oz, t, sec, shards);
            yield true;
         }
         case ICE_PRISON -> {
            renderIcePrison(ctx, ox, floor, oz, t, sec, shards);
            yield true;
         }
         case END_PORTAL -> {
            renderEndPortal(ctx, ox, floor, oz, t, sec, primaryRgb, shards);
            yield true;
         }
         case UFO -> {
            renderUfo(ctx, ox, floor, oz, t, sec);
            yield true;
         }
         case ANVIL_DROP -> {
            renderAnvilDrop(ctx, ox, floor, oz, t, sec, shards);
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

   private static void renderCoffinDance(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec, List<TerrainShard> shards) {
      float pop = (float)KillMeshHelper.smooth(0.0, 0.12, t);
      float fade = (float)(1.0 - KillMeshHelper.smooth(0.84, 1.0, t));
      float alpha = pop * fade;
      if (alpha <= 0.01F) {
         return;
      }

      double bounce = Math.abs(Math.sin(sec * 7.2)) * 0.14;
      double sway = Math.sin(sec * 3.6) * 0.10;
      double rock = Math.sin(sec * 7.2) * 0.06;

      double[][] offsets = {
         {-0.58, -0.62}, {0.58, -0.62},
         {-0.58, 0.62}, {0.58, 0.62}
      };

      // Render 4 coffin bearers + wooden coffin with gold cross & handles
      ctx.submitTranslucentQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         for (int i = 0; i < offsets.length; i++) {
            double phase = (i % 2 == 0) ? 0.0 : Math.PI;
            double stride = Math.sin(sec * 7.2 + phase) * 0.10;
            double bx = ox + offsets[i][0] + sway;
            double bz = oz + offsets[i][1];
            double by = floor + bounce * (0.75 + 0.25 * pop);

            // Legs (black suit trousers)
            KillMeshHelper.emitShadedBox(m, vc, bx - 0.10, by + 0.34, bz + stride, 0.09, 0.34, 0.09, 0, 0, 0, 0x181920, alpha, 10, 0.2, 0.1, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx + 0.10, by + 0.34, bz - stride, 0.09, 0.34, 0.09, 0, 0, 0, 0x181920, alpha, 10, 0.2, 0.1, 1.0);
            // Torso (black jacket)
            KillMeshHelper.emitShadedBox(m, vc, bx, by + 0.96, bz, 0.22, 0.31, 0.12, 0, 0, rock * 0.4, 0x1D1F27, alpha, 10, 0.2, 0.1, 1.0);
            // White shirt strip & dark tie
            KillMeshHelper.emitShadedBox(m, vc, bx, by + 1.02, bz + 0.125, 0.07, 0.22, 0.015, 0, 0, rock * 0.4, 0xF0F2F7, alpha, 10, 0.1, 0.1, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx, by + 0.98, bz + 0.142, 0.025, 0.18, 0.01, 0, 0, rock * 0.4, 0x111217, alpha, 10, 0.1, 0.1, 1.0);
            // Raised arms supporting coffin
            double armIn = offsets[i][0] < 0 ? 0.22 : -0.22;
            KillMeshHelper.emitShadedBox(m, vc, bx + armIn * 0.85, by + 1.24, bz, 0.08, 0.26, 0.08, 0, 0, offsets[i][0] < 0 ? -0.35 : 0.35, 0x1D1F27, alpha, 10, 0.2, 0.1, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx - armIn * 0.95, by + 1.00, bz + 0.04, 0.08, 0.26, 0.08, 0.15, 0, 0, 0x1D1F27, alpha, 10, 0.2, 0.1, 1.0);
            // Head + sunglasses
            KillMeshHelper.emitShadedBox(m, vc, bx, by + 1.46, bz, 0.19, 0.19, 0.19, 0, sway * 1.4, rock * 0.5, 0x6E4730, alpha, 10, 0.15, 0.1, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx, by + 1.47, bz + 0.195, 0.17, 0.05, 0.018, 0, sway * 1.4, rock * 0.5, 0x0B0C10, alpha, 18, 0.6, 0.2, 1.0);
            // Top hat brim, gold band & crown
            KillMeshHelper.emitShadedBox(m, vc, bx, by + 1.66, bz, 0.27, 0.025, 0.27, 0, sway * 1.4, rock * 0.5, 0x15161D, alpha, 10, 0.2, 0.1, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx, by + 1.72, bz, 0.185, 0.045, 0.185, 0, sway * 1.4, rock * 0.5, 0xD4AF37, alpha, 20, 0.5, 0.2, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx, by + 1.88, bz, 0.18, 0.16, 0.18, 0, sway * 1.4, rock * 0.5, 0x15161D, alpha, 10, 0.2, 0.1, 1.0);
         }

         // Carried oak coffin with gold cross & handles
         double cx = ox + sway;
         double cy = floor + 1.52 + bounce;
         double cz = oz;
         KillMeshHelper.emitShadedBox(m, vc, cx, cy - 0.16, cz, 0.42, 0.05, 0.94, rock * 0.5, 0, rock, 0x3B2112, alpha, 10, 0.15, 0.1, 1.0); // base
         KillMeshHelper.emitShadedBox(m, vc, cx, cy + 0.06, cz, 0.46, 0.20, 0.98, rock * 0.5, 0, rock, 0x5A351E, alpha, 10, 0.18, 0.1, 1.0); // body
         KillMeshHelper.emitShadedBox(m, vc, cx, cy + 0.29, cz, 0.50, 0.05, 1.02, rock * 0.5, 0, rock, 0x462815, alpha, 10, 0.2, 0.1, 1.0);  // lid
         // Gold cross on lid
         KillMeshHelper.emitShadedBox(m, vc, cx, cy + 0.355, cz, 0.06, 0.02, 0.58, rock * 0.5, 0, rock, 0xE8C14F, alpha, 22, 0.6, 0.25, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, cx, cy + 0.355, cz - 0.18, 0.28, 0.02, 0.06, rock * 0.5, 0, rock, 0xE8C14F, alpha, 22, 0.6, 0.25, 1.0);
         // 4 gold side handles
         for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
               KillMeshHelper.emitShadedBox(m, vc, cx + sx * 0.49, cy + 0.06, cz + sz * 0.46, 0.035, 0.035, 0.14, rock * 0.5, 0, rock, 0xD4AF37, alpha, 22, 0.6, 0.25, 1.0);
            }
         }
      });

      // Celebratory golden motes rising around the coffin
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         KillMeshHelper.emitFlatRing(m, vc, ox + sway, floor + 0.06, oz, 0.85, 1.15, 32, 0xD4AF37, alpha * 0.38, sec * 1.4);
         int count = Math.min(24, shards.size());
         for (int i = 0; i < count; i++) {
            TerrainShard s = shards.get(i);
            double ang = s.phase() + sec * (0.9 + (i % 4) * 0.25);
            double rad = 0.85 + (i % 5) * 0.18;
            double py = floor + 0.2 + ((sec * 0.95 + i * 0.31) % 2.6);
            double sz = 0.035 + (i % 3) * 0.012;
            KillMeshHelper.emitShadedBox(m, vc, ox + Math.cos(ang) * rad, py, oz + Math.sin(ang) * rad, sz, sz, sz, sec, ang, 0, 0xFFD966, alpha * 0.82, 12, 0.4, 0.2, 1.0);
         }
      });
   }

   private static void renderIcePrison(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec, List<TerrainShard> shards) {
      double shatterAt = 0.52;
      if (t < shatterAt) {
         float grow = (float)KillMeshHelper.smooth(0.0, 0.16, t);
         float alpha = 0.72F * grow;
         ctx.submitTranslucentQuads((pose, vc) -> {
            Matrix4f m = pose.pose();
            // Core faceted ice monolith
            KillMeshHelper.emitShadedBox(m, vc, ox, floor + 1.08 * grow, oz, 0.56, 1.08 * grow, 0.56, 0.0, 0.06, 0.0, 0x7CE8FF, alpha, 14, 0.6, 0.3, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, ox, floor + 1.10 * grow, oz, 0.42, 0.96 * grow, 0.42, 0.0, -0.05, 0.0, 0xD8F6FF, alpha * 0.65F, 12, 0.4, 0.2, 1.0);
            // Jagged frost spikes erupting around the base
            for (int i = 0; i < 6; i++) {
               double ang = i * (TAU / 6.0);
               double sx = ox + Math.cos(ang) * 0.68;
               double sz = oz + Math.sin(ang) * 0.68;
               double h = (0.65 + (i % 2) * 0.28) * grow;
               KillMeshHelper.emitShadedBox(m, vc, sx, floor + h * 0.5, sz, 0.14, h * 0.5, 0.14, Math.sin(ang) * 0.35, ang, Math.cos(ang) * 0.35, 0xA8EEFF, alpha, 14, 0.5, 0.2, 1.0);
            }
         });
         ctx.submitEnergyQuads((pose, vc) -> {
            Matrix4f m = pose.pose();
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.06, oz, 0.72, 1.05, 32, 0x7CE8FF, 0.85 * grow, sec * 1.4);
         });
      } else {
         double st = (t - shatterAt) / (1.0 - shatterAt);
         float fade = (float)Math.max(0.0, 1.0 - KillMeshHelper.smooth(0.25, 1.0, st));
         double blastSec = st * 2.2;
         ctx.submitEnergyQuads((pose, vc) -> {
            Matrix4f m = pose.pose();
            float r = (float)(0.45 + Math.pow(st, 0.5) * 4.0);
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.09, oz, Math.max(0.1, r - 0.30), r, 36, 0x9EE8FF, fade * 0.9, sec);
         });
         renderDroplets(ctx, ox, floor, oz, blastSec, 0x9EE8FF, fade, shards, 1.25);
      }
   }

   private static void renderEndPortal(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec, int primaryRgb, List<TerrainShard> shards) {
      float grow = (float)KillMeshHelper.smooth(0.0, 0.16, t);
      float close = (float)(1.0 - KillMeshHelper.smooth(0.76, 1.0, t));
      float alpha = grow * close;
      if (alpha <= 0.01F) {
         return;
      }
      int obs = 0x161224;
      int rune = primaryRgb == 0 ? 0xA855F7 : (primaryRgb & 0xFFFFFF);
      double h = 2.65 * grow;
      ctx.submitTranslucentQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         // Obsidian portal pillars & lintel
         KillMeshHelper.emitShadedBox(m, vc, ox - 0.95, floor + h * 0.5, oz, 0.16, h * 0.5, 0.18, 0, 0, 0, obs, alpha, 10, 0.25, 0.12, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, ox + 0.95, floor + h * 0.5, oz, 0.16, h * 0.5, 0.18, 0, 0, 0, obs, alpha, 10, 0.25, 0.12, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, ox, floor + h, oz, 1.12, 0.18, 0.20, 0, 0, 0, obs, alpha, 10, 0.25, 0.12, 1.0);
         // Swirling dark violet inner membrane
         KillMeshHelper.emitShadedBox(m, vc, ox, floor + h * 0.5, oz, 0.80, h * 0.46, 0.04, 0, 0, 0, 0x3B0764, alpha * 0.82F, 12, 0.4, 0.2, 1.0);
      });
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         KillMeshHelper.emitTiltedRing(m, vc, ox, floor + h * 0.5, oz, 0.35, 0.82, 32, rune, alpha * 0.90, sec * 2.8, 1.57, 0.0);
         KillMeshHelper.emitTiltedRing(m, vc, ox, floor + h * 0.5, oz, 0.22, 0.56, 24, 0xE879F9, alpha * 0.85, -sec * 3.6, 1.57, 0.0);
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.06, oz, 0.45, 1.35, 32, rune, alpha * 0.72, sec * 1.4);
         // Soul orbs spiraling into the vortex
         for (int i = 0; i < 12; i++) {
            double ang = i * (TAU / 12.0) + sec * 3.2;
            double dist = (1.0 - t) * 1.85 + 0.12;
            double px = ox + Math.cos(ang) * dist;
            double py = floor + h * 0.5 + Math.sin(ang * 1.4 + i) * 0.72 * (1.0 - t * 0.5);
            double pz = oz + Math.sin(ang) * dist * 0.65;
            KillMeshHelper.emitShadedBox(m, vc, px, py, pz, 0.055, 0.055, 0.055, sec, ang, 0, i % 2 == 0 ? 0xF0ABFC : rune, alpha * 0.95, 14, 0.3, 0.2, 1.0);
         }
      });
   }

   private static void renderUfo(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec) {
      double ufoY;
      float beamAlpha = 0.0F;
      float orbY = -1.0F;
      if (t < 0.22) {
         double p = KillMeshHelper.smooth(0.0, 0.22, t);
         ufoY = floor + 11.5 - p * 7.7;
      } else if (t < 0.78) {
         ufoY = floor + 3.8 + Math.sin(sec * 2.8) * 0.16;
         double bt = (t - 0.22) / 0.56;
         beamAlpha = (float)Math.sin(Math.min(1.0, bt) * Math.PI) * 0.85F;
         orbY = (float)(floor + 0.55 + bt * 3.1);
      } else {
         double p = KillMeshHelper.smooth(0.78, 1.0, t);
         ufoY = floor + 3.8 + p * p * 16.0;
      }
      float alpha = (float)(1.0 - KillMeshHelper.smooth(0.90, 1.0, t));
      double tilt = Math.sin(sec * 2.2) * 0.08;
      double finalY = ufoY;

      ctx.submitTranslucentQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         // Chunky metallic saucer hull
         KillMeshHelper.emitShadedBox(m, vc, ox, finalY, oz, 1.25, 0.14, 1.25, 0, sec * 0.9, tilt, 0x64748B, alpha, 14, 0.45, 0.2, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, ox, finalY - 0.14, oz, 0.95, 0.12, 0.95, 0, sec * 0.9, tilt, 0x334155, alpha, 12, 0.35, 0.15, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, ox, finalY + 0.16, oz, 0.86, 0.10, 0.86, 0, sec * 0.9, tilt, 0x94A3B8, alpha, 14, 0.5, 0.2, 1.0);
         // Translucent cyan glass cockpit dome
         KillMeshHelper.emitShadedSphere(m, vc, ox, finalY + 0.36, oz, 0.54, 8, 12, 0x38BDF8, alpha * 0.72, false, 0, 0, 1.0);
      });

      float fBeam = beamAlpha;
      float fOrbY = orbY;
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         // 8 chasing neon rim lights
         for (int i = 0; i < 8; i++) {
            double ang = i * (TAU / 8.0) + sec * 3.8;
            double lx = ox + Math.cos(ang) * 1.18;
            double lz = oz + Math.sin(ang) * 1.18;
            int col = (i % 2 == 0) ? 0x4ADE80 : 0x22D3EE;
            KillMeshHelper.emitShadedBox(m, vc, lx, finalY, lz, 0.11, 0.08, 0.11, 0, ang, 0, col, alpha, 18, 0.6, 0.3, 1.0);
         }
         if (fBeam > 0.02F) {
            // Tractor beam glowing cone
            drawPillar(vc, m, ox, floor + 0.04, oz, 0.92F, finalY - floor - 0.18, 0x4ADE80, fBeam * 0.52F, 20);
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.06, oz, 0.25, 1.15, 28, 0x4ADE80, fBeam * 0.78, sec * 2.2);
            // Rising abducted soul orb
            KillMeshHelper.emitShadedSphere(m, vc, ox, fOrbY, oz, 0.26, 8, 12, 0xE8FFF0, fBeam, false, 0, 0, 1.0);
            KillMeshHelper.emitShadedSphere(m, vc, ox, fOrbY, oz, 0.40, 8, 12, 0x4ADE80, fBeam * 0.48, false, 0, 0, 1.0);
         }
      });
   }

   private static void renderAnvilDrop(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec, List<TerrainShard> shards) {
      double impactAt = 0.24;
      float fade = (float)(1.0 - KillMeshHelper.smooth(0.76, 1.0, t));
      if (fade <= 0.01F) {
         return;
      }
      double anvilY;
      double squash = 1.0;
      if (t < impactAt) {
         double p = t / impactAt;
         anvilY = floor + (1.0 - p * p) * 12.0;
      } else {
         double bounceT = Math.min(1.0, (t - impactAt) / 0.16);
         double bounce = Math.sin(bounceT * Math.PI) * 0.18 * (1.0 - bounceT);
         anvilY = floor + bounce;
         squash = bounceT < 0.35 ? 0.86 + bounceT * 0.4 : 1.0;
      }
      int iron = 0x333742;
      int ironDark = 0x20232B;
      double yBase = anvilY;
      double sq = squash;

      ctx.submitTranslucentQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         // Massive 3D voxel anvil (base + waist + flared top head)
         KillMeshHelper.emitShadedBox(m, vc, ox, yBase + 0.16 * sq, oz, 0.62, 0.16 * sq, 0.56, 0, 0, 0, ironDark, fade, 12, 0.3, 0.15, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, ox, yBase + 0.40 * sq, oz, 0.42, 0.10 * sq, 0.38, 0, 0, 0, iron, fade, 12, 0.3, 0.15, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, ox, yBase + 0.72 * sq, oz, 0.28, 0.24 * sq, 0.32, 0, 0, 0, ironDark, fade, 12, 0.3, 0.15, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, ox, yBase + 1.14 * sq, oz, 0.52, 0.26 * sq, 0.82, 0, 0, 0, iron, fade, 14, 0.4, 0.2, 1.0);
      });

      if (t < impactAt) {
         // Falling speed streaks
         ctx.submitEnergyQuads((pose, vc) -> {
            Matrix4f m = pose.pose();
            drawPillar(vc, m, ox, yBase + 1.3, oz, 0.48F, 3.8, 0xE2E8F0, 0.45F, 12);
         });
      } else {
         double st = (t - impactAt) / (1.0 - impactAt);
         float sf = (float)Math.max(0.0, 1.0 - KillMeshHelper.smooth(0.18, 1.0, st));
         ctx.submitEnergyQuads((pose, vc) -> {
            Matrix4f m = pose.pose();
            float r = (float)(0.5 + Math.pow(st, 0.45) * 3.8);
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.08, oz, Math.max(0.1, r - 0.32), r, 32, 0xFACC15, sf * 0.9, sec);
            // Orbiting golden comic impact stars
            for (int i = 0; i < 4; i++) {
               double ang = sec * 5.0 + i * (TAU / 4.0);
               KillMeshHelper.emitShadedBox(m, vc, ox + Math.cos(ang) * 0.72, yBase + 1.65, oz + Math.sin(ang) * 0.72, 0.10, 0.10, 0.10, sec, ang, 0.4, 0xFDE047, sf, 18, 0.5, 0.2, 1.0);
            }
         });
         renderDroplets(ctx, ox, floor, oz, st * 2.0, 0x94A3B8, sf, shards, 1.15);
      }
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
