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
         case DIVINE_WRATH -> {
            renderDivineWrath(ctx, ox, floor, oz, t, sec, shards);
            yield true;
         }
         case SPIRIT -> {
            renderSoulAscension(ctx, ox, floor, oz, t, sec, primaryRgb);
            yield true;
         }
         case COFFIN -> {
            renderCoffinDance(ctx, ox, floor, oz, t, sec, shards);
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
         case ORBITAL_STRIKE -> {
            renderOrbitalStrike(ctx, ox, floor, oz, t, sec, shards);
            yield true;
         }
         case DARK_GRASP -> {
            renderDarkGrasp(ctx, ox, floor, oz, t, sec, shards);
            yield true;
         }
         case DRAGON_SWOOP -> {
            renderDragonSwoop(ctx, ox, floor, oz, t, sec, shards);
            yield true;
         }
         default -> false;
      };
   }

   /**
    * Unified Blood Nova (merged Blood Nova + Blood Splatter): pulsing glossy dark crimson pool,
    * glowing arterial ground fissures, 8 erupting 3D ruby crystal spires, dual shockwaves & blood shards.
    */
   private static void renderBloodNova(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec, List<TerrainShard> shards) {
      float grow = (float)KillMeshHelper.smooth(0.0, 0.16, t);
      float fade = (float)Math.max(0.0, 1.0 - KillMeshHelper.smooth(0.68, 1.0, t));
      float alpha = grow * fade;
      if (alpha <= 0.01F) {
         return;
      }
      double poolR = 0.55 + Math.min(1.0, t * 2.0) * 1.95;
      float rShock = (float)(0.45 + Math.pow(t, 0.52) * 4.4);

      ctx.submitTranslucentQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         // Glossy dark crimson blood pool base
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.03, oz, 0.0, poolR, 32, 0x5A060D, alpha * 0.90, 0.0);
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.04, oz, poolR * 0.48, poolR * 0.85, 28, 0x8F0B18, alpha * 0.72, sec * 0.2);
      });

      // Solid opaque 3D ruby crystal spires (depthWrite=true -> clean occlusion!)
      ctx.submitQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         double spireGrow = KillMeshHelper.easeOutBack(Math.min(1.0, t / 0.28));
         for (int i = 0; i < 8; i++) {
            double ang = i * (TAU / 8.0) + 0.22;
            double dist = 0.62 + (i % 2) * 0.38;
            double h = (1.25 + (i % 3) * 0.45) * spireGrow * fade;
            if (h <= 0.05) continue;
            double bx = ox + Math.cos(ang) * dist;
            double bz = oz + Math.sin(ang) * dist;
            double tilt = 0.30 + (i % 2) * 0.14;
            int col = (i % 2 == 0) ? 0xC81422 : 0x8E0D1B;
            KillMeshHelper.emitHexCrystal(
               m, vc, bx, floor, bz,
               Math.cos(ang) * Math.sin(tilt), Math.cos(tilt), Math.sin(ang) * Math.sin(tilt),
               h, 0.16 + (i % 2) * 0.05, col, alpha * 0.96, 28, 0.75, 0.30, 1.0
            );
         }
      });

      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         // Dual expanding crimson shockwaves
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.11, oz, Math.max(0.1, rShock - 0.34), rShock, 40, 0xE61A28, fade * 0.90, sec);
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.24 + t * 1.4, oz, Math.max(0.08, rShock * 0.64 - 0.18), rShock * 0.64, 32, 0xFF4A5A, fade * 0.68, -sec);
         // 6 glowing arterial fissure veins radiating across pool
         for (int i = 0; i < 6; i++) {
            double ang = i * (TAU / 6.0);
            KillMeshHelper.emitBeam(m, vc, ox, floor + 0.055, oz, ox + Math.cos(ang) * (poolR * 0.96), floor + 0.055, oz + Math.sin(ang) * (poolR * 0.96), 0.036, KillMeshHelper.argb(0xFF2840, alpha * 0.85));
         }
      });
      renderDroplets(ctx, ox, floor, oz, sec, 0xC81422, fade, shards, 1.25);
   }

   /**
    * Unified Divine Wrath (merged Divine Beam + Divine Wrath):
    * Overhead triple Ophanim halo rings + huge 3D angelic wings of light,
    * colossal plunging engraved Golden Greatsword of Judgment, sky-piercing light pillar,
    * radial golden lightning bolts & shockwave dome!
    */
   private static void renderDivineWrath(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec, List<TerrainShard> shards) {
      double impactAt = 0.26;
      float grow = (float)KillMeshHelper.smooth(0.0, 0.10, t);
      float fade = (float)(1.0 - KillMeshHelper.smooth(0.76, 1.0, t));
      float alpha = grow * fade;
      if (alpha <= 0.01F) {
         return;
      }

      double swordY;
      double recoil = 0.0;
      if (t < impactAt) {
         double p = t / impactAt;
         swordY = floor + (1.0 - p * p) * 14.0;
      } else {
         double dt = t - impactAt;
         swordY = floor - 0.12;
         recoil = Math.sin(dt * 48.0) * Math.exp(-dt * 12.0) * 0.06;
      }

      final double sy = swordY;
      final double sTilt = recoil;

      // Giant engraved 3D Golden Greatsword of Judgment (opaque depthWrite=true!)
      ctx.submitQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         // Ivory-gold chamfered double-edged blade
         KillMeshHelper.emitShadedBox(m, vc, ox, sy + 1.45, oz, 0.20, 1.35, 0.045, sTilt, 0.25, 0, 0xFFFBEB, alpha, 40, 0.85, 0.35, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, ox, sy + 1.45, oz, 0.075, 1.32, 0.072, sTilt, 0.25, 0, 0xF59E0B, alpha, 48, 0.90, 0.35, 1.0);
         // Beveled tapered tip
         KillMeshHelper.emitShadedBox(m, vc, ox, sy + 0.10, oz, 0.12, 0.20, 0.038, sTilt, 0.25, 0, 0xFDE68A, alpha, 42, 0.8, 0.3, 1.0);
         // Ornate winged golden crossguard
         KillMeshHelper.emitShadedBox(m, vc, ox, sy + 2.86, oz, 0.86, 0.10, 0.11, sTilt, 0.25, 0, 0xF59E0B, alpha, 44, 0.85, 0.3, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, ox - 0.95, sy + 3.00, oz, 0.24, 0.09, 0.09, sTilt, 0.25, 0.35, 0xFBBF24, alpha, 46, 0.85, 0.3, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, ox + 0.95, sy + 3.00, oz, 0.24, 0.09, 0.09, sTilt, 0.25, -0.35, 0xFBBF24, alpha, 46, 0.85, 0.3, 1.0);
         // Leather grip & lit golden pommel
         KillMeshHelper.emitShadedBox(m, vc, ox, sy + 3.36, oz, 0.075, 0.42, 0.075, sTilt, 0.25, 0, 0x451A03, alpha, 16, 0.3, 0.1, 1.0);
         KillMeshHelper.emitShadedSphere(m, vc, ox, sy + 3.86, oz, 0.16, 8, 12, 0xFDE047, alpha, true, 48, 0.9, 1.0);
      });

      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         // Sky-piercing golden pillar beam
         float pillarR = (float)(0.42 + 0.28 * Math.sin(t * Math.PI)) * (1.0F - (float)t * 0.28F);
         drawPillar(vc, m, ox, floor, oz, pillarR, 26.0, 0xFDE047, alpha * 0.48F, 18);
         drawPillar(vc, m, ox, floor, oz, pillarR * 0.42F, 26.0, 0xFFFFFF, alpha * 0.72F, 14);

         // Overhead triple rotating Ophanim golden halo rings (at floor + 6.2)
         double oyTop = floor + 6.2;
         KillMeshHelper.emitTiltedRing(m, vc, ox, oyTop, oz, 1.55, 1.82, 32, 0xFDE047, alpha * 0.82, sec * 1.4, 0.35, 0.15);
         KillMeshHelper.emitTiltedRing(m, vc, ox, oyTop, oz, 1.15, 1.38, 28, 0xFEF08A, alpha * 0.86, -sec * 2.1, -0.55, 0.72);
         KillMeshHelper.emitTiltedRing(m, vc, ox, oyTop, oz, 0.78, 0.96, 24, 0xFFFFFF, alpha * 0.90, sec * 2.8, 1.15, -0.35);

         // Giant translucent angelic light wings fanning out behind the overhead halo
         float wingFlap = (float)Math.sin(sec * 2.2) * 0.18F;
         for (int side : new int[]{-1, 1}) {
            for (int f = 0; f < 5; f++) {
               double ang = 0.25 + f * 0.26 + wingFlap;
               double len = 2.6 - f * 0.30;
               double wx = ox + side * (0.9 + Math.cos(ang) * len * 0.65);
               double wy = oyTop + 0.3 + Math.sin(ang) * len * 0.45 - f * 0.28;
               KillMeshHelper.emitShadedBox(m, vc, wx, wy, oz - 0.18, len * 0.48, 0.14, 0.04, 0, side * 0.18, side * (0.45 - f * 0.16 + wingFlap), 0xFEF3C7, alpha * 0.56, 20, 0.4, 0.2, 1.0);
            }
         }

         if (t >= impactAt) {
            double st = (t - impactAt) / (1.0 - impactAt);
            float sf = (float)Math.max(0.0, 1.0 - KillMeshHelper.smooth(0.22, 1.0, st));
            float shockR = (float)(0.55 + Math.pow(st, 0.46) * 5.2);
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.10, oz, Math.max(0.1, shockR - 0.38), shockR, 40, 0xFBBF24, sf * 0.92, sec);
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.16, oz, Math.max(0.08, shockR * 0.55 - 0.18), shockR * 0.55, 32, 0xFFFFFF, sf * 0.72, -sec);
            // 6 jagged radial golden lightning arcs across the ground
            for (int i = 0; i < 6; i++) {
               double baseA = i * (TAU / 6.0) + Math.floor(sec * 8.0) * 0.22;
               double px = ox, pz = oz;
               for (int seg = 1; seg <= 4; seg++) {
                  double dist = seg * 0.85 * Math.min(1.0, st * 2.5);
                  double jA = baseA + Math.sin(sec * 24.0 + i * 3.1 + seg * 1.7) * 0.28;
                  double nx = ox + Math.cos(jA) * dist;
                  double nz = oz + Math.sin(jA) * dist;
                  KillMeshHelper.emitBeam(m, vc, px, floor + 0.12, pz, nx, floor + 0.16 + (seg % 2) * 0.08, nz, 0.042 * sf, KillMeshHelper.argb(0xFEF08A, sf * 0.90));
                  px = nx; pz = nz;
               }
            }
         }
      });
      if (t >= impactAt) {
         renderDroplets(ctx, ox, floor, oz, (t - impactAt) * 2.4, 0xFDE047, fade, shards, 1.35);
      }
   }

   /**
    * Unified SPIRIT / Souls (Angelic Soul Ascension):
    * Ground summoning rune -> rising ethereal humanoid soul core with flapping translucent 3D spirit wings
    * + 3 counter-rotating runic halo rings -> circular sky portal gate absorbing the soul!
    */
   private static void renderSoulAscension(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec, int primaryRgb) {
      float alpha = (float)(KillMeshHelper.smooth(0.0, 0.12, t) * (1.0 - KillMeshHelper.smooth(0.80, 1.0, t)));
      if (alpha <= 0.01F) {
         return;
      }
      int col = primaryRgb == 0 ? 0x7AE4FF : (primaryRgb & 0xFFFFFF);
      double rise = KillMeshHelper.smooth(0.05, 0.86, t);
      double riseY = floor + 0.65 + rise * 5.6;
      double wingFlap = Math.sin(sec * 5.5) * 0.42;

      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         // Ground cyan-gold summoning rune circle
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.06, oz, 0.72, 1.35, 36, col, alpha * 0.72, sec * 1.1);
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.08, oz, 0.25, 0.56, 24, 0xFFFFFF, alpha * 0.65, -sec * 1.8);

         // Sky portal gate opening overhead at floor + 6.7
         double gateGrow = KillMeshHelper.smooth(0.28, 0.52, t);
         if (gateGrow > 0.01) {
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 6.7, oz, 0.2 * gateGrow, 1.75 * gateGrow, 36, col, alpha * gateGrow * 0.88, sec * 2.0);
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 6.72, oz, 0.0, 1.25 * gateGrow, 28, 0xE0F2FE, alpha * gateGrow * 0.55, -sec * 2.4);
         }

         // Ghostly articulated player silhouette rising toward the portal (NO spheres!)
         float sFade = alpha * (float)(1.0 - KillMeshHelper.smooth(0.76, 0.92, t));
         KillMeshHelper.emitGhostPlayerSilhouette(m, vc, ox, riseY - 0.55, oz, sec * 0.65, 1.0, col, 0xFFFFFF, sFade * 0.92, sec);

         // Articulated flapping 3D spirit wings flanking the ascending soul
         for (int side : new int[]{-1, 1}) {
            for (int f = 0; f < 4; f++) {
               double fLen = 0.95 - f * 0.16;
               double ang = wingFlap * 0.6 + f * 0.12;
               double wx = ox + side * (0.28 + Math.cos(ang) * fLen * 0.62);
               double wy = riseY + 0.28 - f * 0.14 + Math.sin(ang) * 0.22;
               KillMeshHelper.emitShadedBox(m, vc, wx, wy, oz - 0.10, fLen * 0.46, 0.075, 0.025, 0, side * wingFlap, side * (0.28 - f * 0.12), 0xE0F2FE, sFade * 0.76, 16, 0.4, 0.2, 1.0);
            }
         }

         // 3 counter-rotating tilted runic halo rings orbiting the soul
         KillMeshHelper.emitTiltedRing(m, vc, ox, riseY + 0.15, oz, 0.75, 0.88, 28, col, sFade * 0.80, sec * 2.6, 0.45, 0.22);
         KillMeshHelper.emitTiltedRing(m, vc, ox, riseY + 0.15, oz, 0.62, 0.72, 24, 0xFFFFFF, sFade * 0.75, -sec * 3.2, -0.52, -0.30);
         KillMeshHelper.emitTiltedRing(m, vc, ox, riseY + 0.15, oz, 0.92, 1.02, 28, 0xBAE6FD, sFade * 0.56, sec * 1.9, 0.85, -0.45);

         // Trailing spiral ribbon motes
         for (int i = 0; i < 3; i++) {
            double ang = sec * 4.2 + i * (TAU / 3.0);
            double r = 0.65 + 0.18 * Math.sin(sec * 3.0 + i);
            for (int k = 0; k < 6; k++) {
               double ka = ang - k * 0.30;
               double ky = riseY - k * 0.24;
               float kf = sFade * (1.0F - k / 6.0F) * 0.82F;
               double sz = 0.07 * (1.0 - k / 8.0);
               KillMeshHelper.emitShadedBox(m, vc, ox + Math.cos(ka) * r, ky, oz + Math.sin(ka) * r, sz, sz, sz, sec, ka, 0.0, col, kf, 10, 0.2, 0.1, 1.0);
            }
         }
      });
   }

   /**
    * Enriched Coffin Dance: 4 dapper dancers with white gloves, gold lapel strips, cufflinks,
    * animated knee-bend stride, beveled oak coffin with corner brass brackets & diagonal stage spotlights!
    */
   private static void renderCoffinDance(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec, List<TerrainShard> shards) {
      float pop = (float)KillMeshHelper.smooth(0.0, 0.12, t);
      float fade = (float)(1.0 - KillMeshHelper.smooth(0.84, 1.0, t));
      float alpha = pop * fade;
      if (alpha <= 0.01F) {
         return;
      }

      double bounce = Math.abs(Math.sin(sec * 7.2)) * 0.15;
      double sway = Math.sin(sec * 3.6) * 0.10;
      double rock = Math.sin(sec * 7.2) * 0.065;

      double[][] offsets = {
         {-0.58, -0.62}, {0.58, -0.62},
         {-0.58, 0.62}, {0.58, 0.62}
      };

      ctx.submitQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         for (int i = 0; i < offsets.length; i++) {
            double phase = (i % 2 == 0) ? 0.0 : Math.PI;
            double stride = Math.sin(sec * 7.2 + phase) * 0.12;
            double knee = Math.max(0.0, Math.sin(sec * 7.2 + phase)) * 0.05;
            double bx = ox + offsets[i][0] + sway;
            double bz = oz + offsets[i][1];
            double by = floor + bounce * (0.75 + 0.25 * pop);

            // Legs + shoes
            KillMeshHelper.emitShadedBox(m, vc, bx - 0.10, by + 0.34 + knee, bz + stride, 0.09, 0.30, 0.09, stride * 1.4, 0, 0, 0x181920, alpha, 10, 0.2, 0.1, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx + 0.10, by + 0.34, bz - stride, 0.09, 0.30, 0.09, -stride * 1.4, 0, 0, 0x181920, alpha, 10, 0.2, 0.1, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx - 0.10, by + 0.05 + knee, bz + stride + 0.03, 0.095, 0.05, 0.12, 0, 0, 0, 0x090A0E, alpha, 18, 0.4, 0.15, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx + 0.10, by + 0.05, bz - stride + 0.03, 0.095, 0.05, 0.12, 0, 0, 0, 0x090A0E, alpha, 18, 0.4, 0.15, 1.0);
            // Black suit jacket + gold lapel strips
            KillMeshHelper.emitShadedBox(m, vc, bx, by + 0.96, bz, 0.22, 0.31, 0.12, 0, 0, rock * 0.4, 0x1D1F27, alpha, 10, 0.2, 0.1, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx - 0.08, by + 1.04, bz + 0.126, 0.025, 0.18, 0.012, 0, 0, rock * 0.4 - 0.12, 0xD4AF37, alpha, 22, 0.5, 0.2, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx + 0.08, by + 1.04, bz + 0.126, 0.025, 0.18, 0.012, 0, 0, rock * 0.4 + 0.12, 0xD4AF37, alpha, 22, 0.5, 0.2, 1.0);
            // Crisp white shirt & black tie
            KillMeshHelper.emitShadedBox(m, vc, bx, by + 1.02, bz + 0.124, 0.065, 0.22, 0.015, 0, 0, rock * 0.4, 0xF0F2F7, alpha, 10, 0.1, 0.1, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx, by + 0.98, bz + 0.142, 0.025, 0.18, 0.01, 0, 0, rock * 0.4, 0x111217, alpha, 10, 0.1, 0.1, 1.0);
            // Raised arms + white ceremonial gloves
            double armIn = offsets[i][0] < 0 ? 0.22 : -0.22;
            KillMeshHelper.emitShadedBox(m, vc, bx + armIn * 0.85, by + 1.24, bz, 0.08, 0.24, 0.08, 0, 0, offsets[i][0] < 0 ? -0.35 : 0.35, 0x1D1F27, alpha, 10, 0.2, 0.1, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx + armIn * 0.92, by + 1.48, bz, 0.085, 0.065, 0.085, 0, 0, 0, 0xF8FAFC, alpha, 14, 0.2, 0.1, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx - armIn * 0.95, by + 1.00, bz + 0.04, 0.08, 0.24, 0.08, 0.15, 0, 0, 0x1D1F27, alpha, 10, 0.2, 0.1, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx - armIn * 0.95, by + 0.76, bz + 0.08, 0.082, 0.065, 0.082, 0, 0, 0, 0xF8FAFC, alpha, 14, 0.2, 0.1, 1.0);
            // Head, glossy sunglasses & top hat with gold band
            KillMeshHelper.emitShadedBox(m, vc, bx, by + 1.46, bz, 0.19, 0.19, 0.19, 0, sway * 1.4, rock * 0.5, 0x6E4730, alpha, 10, 0.15, 0.1, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx, by + 1.47, bz + 0.195, 0.17, 0.05, 0.018, 0, sway * 1.4, rock * 0.5, 0x0B0C10, alpha, 28, 0.8, 0.25, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx - 0.07, by + 1.49, bz + 0.214, 0.045, 0.012, 0.008, 0, sway * 1.4, rock * 0.5, 0xE2E8F0, alpha, 32, 0.9, 0.3, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx, by + 1.66, bz, 0.28, 0.025, 0.28, 0, sway * 1.4, rock * 0.5, 0x15161D, alpha, 10, 0.2, 0.1, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx, by + 1.72, bz, 0.188, 0.045, 0.188, 0, sway * 1.4, rock * 0.5, 0xEAB308, alpha, 24, 0.6, 0.25, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, bx, by + 1.88, bz, 0.18, 0.16, 0.18, 0, sway * 1.4, rock * 0.5, 0x15161D, alpha, 10, 0.2, 0.1, 1.0);
         }

         // Beveled oak coffin with brass corner brackets, raised border trim & golden cross
         double cx = ox + sway;
         double cy = floor + 1.54 + bounce;
         double cz = oz;
         KillMeshHelper.emitShadedBox(m, vc, cx, cy - 0.16, cz, 0.42, 0.05, 0.96, rock * 0.5, 0, rock, 0x3B2112, alpha, 10, 0.15, 0.1, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, cx, cy + 0.06, cz, 0.46, 0.20, 1.00, rock * 0.5, 0, rock, 0x5A351E, alpha, 12, 0.22, 0.1, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, cx, cy + 0.28, cz, 0.51, 0.045, 1.04, rock * 0.5, 0, rock, 0x462815, alpha, 14, 0.25, 0.1, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, cx, cy + 0.34, cz, 0.41, 0.032, 0.92, rock * 0.5, 0, rock, 0x6A3E24, alpha, 14, 0.25, 0.1, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, cx, cy + 0.382, cz, 0.062, 0.024, 0.62, rock * 0.5, 0, rock, 0xFACC15, alpha, 28, 0.75, 0.3, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, cx, cy + 0.382, cz - 0.18, 0.30, 0.024, 0.062, rock * 0.5, 0, rock, 0xFACC15, alpha, 28, 0.75, 0.3, 1.0);
         for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
               KillMeshHelper.emitShadedBox(m, vc, cx + sx * 0.49, cy + 0.06, cz + sz * 0.46, 0.036, 0.036, 0.14, rock * 0.5, 0, rock, 0xD4AF37, alpha, 24, 0.65, 0.25, 1.0);
               KillMeshHelper.emitShadedBox(m, vc, cx + sx * 0.45, cy + 0.06, cz + sz * 0.97, 0.055, 0.22, 0.055, rock * 0.5, 0, rock, 0xEAB308, alpha, 24, 0.65, 0.25, 1.0);
            }
         }
      });

      // Stage spotlight beams + golden celebratory motes
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         KillMeshHelper.emitFlatRing(m, vc, ox + sway, floor + 0.06, oz, 0.85, 1.25, 32, 0xD4AF37, alpha * 0.42, sec * 1.4);
         emitCone(vc, m, ox - 0.9, floor + 0.04, oz, 0.15, 1.35, 5.5, 0xFDE047, alpha * 0.14F, 16);
         emitCone(vc, m, ox + 0.9, floor + 0.04, oz, 0.15, 1.35, 5.5, 0xF59E0B, alpha * 0.14F, 16);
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

   /**
    * NEW: Orbital Plasma Cannon Strike — crimson laser lock-on with 3 concentric holographic
    * reticles & 4 inward corner brackets -> colossal white-hot cyan plasma beam, 5 spiraling
    * helix rings, toroidal mushroom shockwave & debris!
    */
   private static void renderOrbitalStrike(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec, List<TerrainShard> shards) {
      double fireAt = 0.28;
      float fade = (float)(1.0 - KillMeshHelper.smooth(0.80, 1.0, t));
      if (fade <= 0.01F) return;

      if (t < fireAt) {
         double p = t / fireAt;
         double ease = p * p;
         ctx.submitEnergyQuads((pose, vc) -> {
            Matrix4f m = pose.pose();
            // Thin crimson laser targeting beam descending from orbit
            drawPillar(vc, m, ox, floor + 0.04, oz, 0.055F + (float)ease * 0.04F, 26.0, 0xFF385C, 0.85F, 10);
            // 3 concentric rotating holographic lock-on reticles tightening inward
            double r1 = 3.2 - ease * 1.95;
            double r2 = 2.1 - ease * 1.15;
            double r3 = 1.25 - ease * 0.65;
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.07, oz, Math.max(0.1, r1 - 0.14), r1, 36, 0xFF385C, 0.78, sec * 3.0);
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.09, oz, Math.max(0.1, r2 - 0.10), r2, 32, 0x38BDF8, 0.85, -sec * 4.2);
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.11, oz, Math.max(0.08, r3 - 0.08), r3, 24, 0xFFFFFF, 0.92, sec * 5.0);
            // 4 inward-moving holographic corner lock brackets
            double br = 2.6 - ease * 1.5;
            for (int i = 0; i < 4; i++) {
               double a = i * (TAU / 4.0) + sec * 1.4;
               double bx = ox + Math.cos(a) * br;
               double bz = oz + Math.sin(a) * br;
               KillMeshHelper.emitShadedBox(m, vc, bx, floor + 0.16, bz, 0.18, 0.04, 0.04, 0, -a, 0, 0xFF385C, 0.92, 20, 0.4, 0.2, 1.0);
            }
         });
         return;
      }

      double st = (t - fireAt) / (1.0 - fireAt);
      float beamPow = (float)(1.0 - KillMeshHelper.smooth(0.45, 1.0, st));
      ctx.submitTranslucentQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         // Scorched blue-white crater disc
         double cr = 1.65 + st * 1.1;
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.03, oz, 0.0, cr, 32, 0x0F172A, fade * 0.88, 0.0);
      });
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         if (beamPow > 0.02F) {
            // Multi-layered colossal plasma orbital cannon beam
            float coreR = 0.36F * (0.65F + 0.35F * beamPow);
            drawPillar(vc, m, ox, floor, oz, coreR, 28.0, 0xFFFFFF, beamPow * 0.95F, 16);
            drawPillar(vc, m, ox, floor, oz, coreR * 2.4F, 28.0, 0x38BDF8, beamPow * 0.52F, 20);
            drawPillar(vc, m, ox, floor, oz, coreR * 3.8F, 28.0, 0x0284C7, beamPow * 0.22F, 20);
            // 5 spiraling helix energy rings sweeping down/up the column
            for (int k = 0; k < 5; k++) {
               double ry = floor + 0.3 + ((sec * 4.5 + k * 1.6) % 8.5);
               KillMeshHelper.emitTiltedRing(m, vc, ox, ry, oz, coreR * 2.2, coreR * 2.9, 28, 0x7DD3FC, beamPow * 0.82, sec * 4.0 + k, 0.22 * Math.sin(k + sec), 0.18 * Math.cos(k));
            }
         }
         // Glowing plasma crater core & expanding shockwave dome
         float shockR = (float)(0.6 + Math.pow(st, 0.44) * 5.8);
         float sf = (float)Math.max(0.0, 1.0 - KillMeshHelper.smooth(0.18, 1.0, st));
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.07, oz, 0.0, 1.15 * fade, 28, 0x7DD3FC, fade * 0.82, 0.0);
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.12, oz, Math.max(0.1, shockR - 0.45), shockR, 40, 0x38BDF8, sf * 0.92, sec);
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.32 + st * 2.8, oz, Math.max(0.1, shockR * 0.45 - 0.28), shockR * 0.45, 32, 0xE0F2FE, sf * 0.72, -sec * 1.6);
         KillMeshHelper.emitFresnelDome(m, vc, ox, floor + 0.02, oz, 0.5 + Math.pow(st, 0.5) * 4.6, 10, 18, 0x38BDF8, sf * 0.55);
      });
      renderDroplets(ctx, ox, floor, oz, st * 2.4, 0x7DD3FC, fade, shards, 1.45);
   }

   /**
    * NEW: Dark Grasp — abyssal sculk rift opens beneath victim, two colossal articulated 3D
    * hands with 5 curled 2-joint fingers & glowing cyan claws erupt, grab victim's soul orb
    * and drag it violently down into the darkness!
    */
   private static void renderDarkGrasp(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec, List<TerrainShard> shards) {
      float riftOpen = (float)KillMeshHelper.smooth(0.0, 0.18, t);
      float riftClose = (float)(1.0 - KillMeshHelper.smooth(0.82, 1.0, t));
      float riftAlpha = riftOpen * riftClose;
      if (riftAlpha <= 0.01F) return;

      // Hands rise (0.12..0.38), clamp victim (0.38..0.54), yank downward (0.54..0.82)
      double rise = KillMeshHelper.smooth(0.10, 0.36, t);
      double pull = KillMeshHelper.smooth(0.52, 0.80, t);
      double clamp = KillMeshHelper.smooth(0.32, 0.50, t);
      double handLift = (rise - pull * 1.15) * 1.45;
      double handSpread = 1.12 - clamp * 0.56;
      double fingerCurl = 0.25 + clamp * 0.92;
      double soulY = floor + 1.15 + Math.sin(sec * 6.0) * 0.05 - pull * 1.45;

      int obs = 0x0B131C;
      int palmCol = 0x11202B;
      int vein = 0x06B6D4;

      ctx.submitTranslucentQuads((pose, vc) -> {
         // Abyssal dark sculk rift pool
         KillMeshHelper.emitFlatRing(pose.pose(), vc, ox, floor + 0.03, oz, 0.0, 1.45 * riftAlpha, 32, 0x02060B, riftAlpha * 0.96, 0.0);
      });

      // Solid opaque hands with hierarchically connected 2-joint curling fingers
      ctx.submitQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         if (handLift > -0.35) {
            for (int side : new int[]{-1, 1}) {
               double hx = ox + side * handSpread;
               double hy = floor + handLift;
               double leanZ = -side * (0.18 + clamp * 0.14);

               // Thick emerging forearm & wrist
               KillMeshHelper.emitShadedBox(m, vc, hx + side * 0.10, hy - 0.36, oz, 0.22, 0.42, 0.18, 0, 0, leanZ, obs, riftAlpha, 14, 0.3, 0.15, 1.0);
               // Wide sculpted palm
               KillMeshHelper.emitShadedBox(m, vc, hx, hy + 0.24, oz, 0.12, 0.28, 0.28, 0, 0, leanZ, palmCol, riftAlpha, 16, 0.35, 0.15, 1.0);
               // 4 hierarchically connected 2-joint curling fingers + sharp cyan claws
               for (int f = 0; f < 4; f++) {
                  double fz = oz + (-0.21 + f * 0.14);
                  double fLen = (f == 1 || f == 2) ? 0.34 : 0.28;
                  double seg1 = fLen * 0.56;
                  double seg2 = fLen * 0.48;
                  double ang1 = side * fingerCurl * 0.62;
                  double ang2 = side * fingerCurl * 1.18;
                  // Knuckle base anchored at top edge of palm
                  double kx = hx - Math.sin(leanZ) * 0.26;
                  double ky = hy + 0.24 + Math.cos(leanZ) * 0.26;
                  double m1x = kx - Math.sin(ang1) * (seg1 * 0.5);
                  double m1y = ky + Math.cos(ang1) * (seg1 * 0.5);
                  double jx = kx - Math.sin(ang1) * seg1;
                  double jy = ky + Math.cos(ang1) * seg1;
                  KillMeshHelper.emitShadedBox(m, vc, m1x, m1y, fz, 0.056, seg1 * 0.52, 0.052, 0, 0, ang1, palmCol, riftAlpha, 16, 0.35, 0.15, 1.0);
                  double m2x = jx - Math.sin(ang2) * (seg2 * 0.5);
                  double m2y = jy + Math.cos(ang2) * (seg2 * 0.5);
                  double tx = jx - Math.sin(ang2) * seg2;
                  double ty = jy + Math.cos(ang2) * seg2;
                  KillMeshHelper.emitShadedBox(m, vc, m2x, m2y, fz, 0.048, seg2 * 0.52, 0.044, 0, 0, ang2, obs, riftAlpha, 18, 0.4, 0.2, 1.0);
                  // Glowing cyan claw tip anchored directly at distal tip
                  KillMeshHelper.emitShadedBox(m, vc, tx - Math.sin(ang2) * 0.045, ty + Math.cos(ang2) * 0.045, fz, 0.032, 0.065, 0.032, 0, 0, ang2, 0x22D3EE, riftAlpha, 26, 0.7, 0.3, 1.0);
               }
               // Opposing thumb wrapping forward
               KillMeshHelper.emitShadedBox(m, vc, hx - side * 0.12, hy + 0.30, oz + 0.32, 0.06, 0.18, 0.06, 0.45, 0, side * (0.5 + clamp * 0.5), palmCol, riftAlpha, 16, 0.35, 0.15, 1.0);
               KillMeshHelper.emitShadedBox(m, vc, hx - side * 0.18, hy + 0.44, oz + 0.38, 0.035, 0.075, 0.035, 0.55, 0, side * 1.0, 0x22D3EE, riftAlpha, 24, 0.7, 0.3, 1.0);
            }
         }
      });

      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         // Pulsing cyan sculk rift rim & veins
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.055, oz, 1.12 * riftAlpha, 1.56 * riftAlpha, 36, vein, riftAlpha * 0.85, sec * 1.6);
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.07, oz, 0.65 * riftAlpha, 0.92 * riftAlpha, 28, 0x22D3EE, riftAlpha * 0.62, -sec * 2.2);
         // Ghostly soul silhouette trapped between the hands (never spheres!)
         if (soulY > floor + 0.08) {
            float sf = riftAlpha * (float)(1.0 - KillMeshHelper.smooth(0.68, 0.82, t));
            KillMeshHelper.emitGhostPlayerSilhouette(m, vc, ox, soulY - 0.85, oz, sec * 0.5, 0.85, 0x22D3EE, 0xECFEFF, sf * 0.82, sec);
         }
         // Closing cyan sonic shockwave ring
         if (t > 0.76) {
            double ct = (t - 0.76) / 0.24;
            float r = (float)(0.4 + ct * 3.8);
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.12, oz, Math.max(0.1, r - 0.28), r, 32, 0x22D3EE, (1.0 - ct) * 0.90, sec * 2.0);
         }
      });
   }

   /**
    * NEW: Dragon Swoop — full sculpted articulated 3D Ender Dragon swooping along a parabolic
    * dive arc with animated flapping 2-segment bat wings, opening jaw, glowing magenta eyes,
    * whipping spiked tail, shooting a volumetric purple-magenta dragonfire breath cone!
    */
   private static void renderDragonSwoop(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec, List<TerrainShard> shards) {
      float alpha = (float)(KillMeshHelper.smooth(0.0, 0.08, t) * (1.0 - KillMeshHelper.smooth(0.88, 1.0, t)));
      if (alpha <= 0.01F) return;

      // Parabolic swoop flight path passing right over victim at t = 0.46
      double u = (t - 0.46) * 2.0; // -0.92 .. +1.08
      double dz = u * 9.5;
      double dy = floor + 2.65 + u * u * 7.2;
      double dx = ox + Math.sin(u * 1.4) * 0.6;
      double pitch = Math.atan2(2.0 * u * 7.2, 9.5) * 0.65; // nose down arriving, nose up pulling away
      double flap = Math.sin(sec * 8.2) * 0.62;
      boolean breathing = t >= 0.24 && t <= 0.68;
      double jawOpen = breathing ? 0.48 : 0.08;

      int scaleDark = 0x16121E;
      int scaleMid = 0x251F33;
      int bone = 0x52525B;
      int mem = 0x3B0764;

      // Opaque dragon body & bone spars (depthWrite=true!)
      ctx.submitQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         Matrix4f d = new Matrix4f(m).translate((float)dx, (float)dy, (float)(oz + dz)).rotateX((float)-pitch);

         // Heavy armored dragon torso
         KillMeshHelper.emitShadedBox(d, vc, 0, 0, 0, 0.46, 0.42, 1.15, 0, 0, 0, scaleDark, alpha, 16, 0.4, 0.18, 1.0);
         for (int s = -1; s <= 1; s++) {
            KillMeshHelper.emitShadedBox(d, vc, 0, 0.50, s * 0.55, 0.09, 0.14, 0.18, 0, 0, 0, bone, alpha, 20, 0.5, 0.2, 1.0);
         }

         for (int n = 1; n <= 4; n++) {
            double ny = 0.05 + Math.sin(sec * 6.0 - n * 0.5) * 0.08;
            double nz = 1.05 + n * 0.42;
            KillMeshHelper.emitShadedBox(d, vc, 0, ny, nz, 0.22, 0.22, 0.24, 0, 0, 0, scaleMid, alpha, 16, 0.4, 0.18, 1.0);
            KillMeshHelper.emitShadedBox(d, vc, 0, ny + 0.26, nz, 0.07, 0.10, 0.11, 0, 0, 0, bone, alpha, 20, 0.5, 0.2, 1.0);
         }

         double hz = 3.02;
         double hy = 0.10 + Math.sin(sec * 6.0 - 2.0) * 0.08;
         KillMeshHelper.emitShadedBox(d, vc, 0, hy, hz, 0.34, 0.28, 0.36, 0, 0, 0, scaleDark, alpha, 18, 0.45, 0.2, 1.0);
         KillMeshHelper.emitShadedBox(d, vc, 0, hy + 0.02, hz + 0.52, 0.22, 0.14, 0.30, 0, 0, 0, scaleMid, alpha, 18, 0.45, 0.2, 1.0);
         KillMeshHelper.emitShadedBox(d, vc, 0, hy - 0.18 - jawOpen * 0.18, hz + 0.46, 0.20, 0.08, 0.28, jawOpen, 0, 0, scaleDark, alpha, 16, 0.4, 0.15, 1.0);
         for (int side : new int[]{-1, 1}) {
            KillMeshHelper.emitShadedBox(d, vc, side * 0.22, hy + 0.34, hz - 0.18, 0.07, 0.12, 0.24, -0.35, 0, 0, bone, alpha, 22, 0.5, 0.2, 1.0);
         }

         for (int k = 1; k <= 4; k++) {
            double tx = Math.sin(sec * 7.5 - k * 0.7) * k * 0.14;
            double ty = Math.cos(sec * 6.5 - k * 0.6) * k * 0.06;
            double tz = -1.15 - k * 0.58;
            double w = 0.22 - k * 0.03;
            KillMeshHelper.emitShadedBox(d, vc, tx, ty, tz, w, w, 0.30, 0, 0, 0, scaleMid, alpha, 16, 0.4, 0.18, 1.0);
            KillMeshHelper.emitShadedBox(d, vc, tx, ty + w + 0.06, tz, 0.055, 0.09, 0.11, 0, 0, 0, bone, alpha, 20, 0.5, 0.2, 1.0);
         }

         // Inner & outer wing bone spars chained from shoulder -> elbow -> tip
         for (int side : new int[]{-1, 1}) {
            double innerRoll = side * flap;
            double outerRoll = side * (flap * 1.42 - 0.22);
            double shX = side * 0.44, shY = 0.20;
            double elX = shX + side * 1.62 * Math.cos(flap);
            double elY = shY + 1.62 * Math.sin(flap);
            double ix = (shX + elX) * 0.5;
            double iy = (shY + elY) * 0.5;
            KillMeshHelper.emitShadedBox(d, vc, ix, iy, 0.28, 0.85, 0.085, 0.095, 0, 0, innerRoll, bone, alpha, 20, 0.45, 0.2, 1.0);
            double oAng = flap * 1.42 - 0.22;
            double oxW = elX + side * 0.90 * Math.cos(oAng);
            double oyW = elY + 0.90 * Math.sin(oAng);
            KillMeshHelper.emitShadedBox(d, vc, oxW, oyW, 0.12, 0.92, 0.068, 0.078, 0, 0, outerRoll, bone, alpha, 20, 0.45, 0.2, 1.0);
         }
      });

      // Translucent bat wing membranes (depthWrite=false)
      ctx.submitTranslucentQuads((pose, vc) -> {
         Matrix4f d = new Matrix4f(pose.pose()).translate((float)dx, (float)dy, (float)(oz + dz)).rotateX((float)-pitch);
         for (int side : new int[]{-1, 1}) {
            double innerRoll = side * flap;
            double outerRoll = side * (flap * 1.42 - 0.22);
            double shX = side * 0.44, shY = 0.20;
            double elX = shX + side * 1.62 * Math.cos(flap);
            double elY = shY + 1.62 * Math.sin(flap);
            double ix = (shX + elX) * 0.5;
            double iy = (shY + elY) * 0.5;
            double oAng = flap * 1.42 - 0.22;
            double oxW = elX + side * 0.90 * Math.cos(oAng);
            double oyW = elY + 0.90 * Math.sin(oAng);
            KillMeshHelper.emitShadedBox(d, vc, ix, iy - 0.04, -0.36, 0.82, 0.024, 0.62, 0, 0, innerRoll, mem, alpha * 0.82, 16, 0.35, 0.15, 1.0);
            KillMeshHelper.emitShadedBox(d, vc, oxW, oyW - 0.04, -0.42, 0.88, 0.020, 0.52, 0, 0, outerRoll, 0x581C87, alpha * 0.78, 16, 0.35, 0.15, 1.0);
         }
      });

      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         Matrix4f d = new Matrix4f(m).translate((float)dx, (float)dy, (float)(oz + dz)).rotateX((float)-pitch);
         // Glowing magenta Ender Dragon eyes
         double hz = 3.30;
         double hy = 0.18 + Math.sin(sec * 6.0 - 2.0) * 0.08;
         KillMeshHelper.emitShadedBox(d, vc, -0.18, hy, hz, 0.075, 0.048, 0.04, 0, 0, 0, 0xF0ABFC, alpha, 28, 0.8, 0.3, 1.0);
         KillMeshHelper.emitShadedBox(d, vc, 0.18, hy, hz, 0.075, 0.048, 0.04, 0, 0, 0, 0xF0ABFC, alpha, 28, 0.8, 0.3, 1.0);

         // Purple-magenta dragonfire breath beam & swirling ground vortex
         if (breathing) {
            float bt = (float)Math.sin(((t - 0.24) / 0.44) * Math.PI);
            KillMeshHelper.emitBeam(m, vc, dx, dy - 0.15, oz + dz + 2.8, ox, floor + 0.18, oz, 0.32 * bt, KillMeshHelper.argb(0xC084FC, bt * 0.72));
            KillMeshHelper.emitBeam(m, vc, dx, dy - 0.15, oz + dz + 2.8, ox, floor + 0.18, oz, 0.14 * bt, KillMeshHelper.argb(0xFAE8FF, bt * 0.88));
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.07, oz, 0.2, 2.25 * bt, 32, 0xA855F7, bt * 0.82, sec * 3.0);
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.10, oz, 0.55 * bt, 1.45 * bt, 28, 0xE879F9, bt * 0.65, -sec * 3.8);
            // Rising magenta flame orbs
            for (int i = 0; i < 12; i++) {
               double a = i * (TAU / 12.0) + sec * 3.2;
               double r = 0.4 + (i % 4) * 0.42;
               double py = floor + 0.2 + ((sec * 2.2 + i * 0.28) % 2.2);
               KillMeshHelper.emitShadedSphere(m, vc, ox + Math.cos(a) * r, py, oz + Math.sin(a) * r, 0.11, 6, 8, 0xE879F9, bt * 0.82, false, 0, 0, 1.0);
            }
         }
      });
   }

   /**
    * True horizontal Minecraft End Portal: 12-block sculpted End Stone + dark-teal frame ring,
    * 12 glowing Eyes of Ender locking sequentially into sockets, starry cosmic End void aperture,
    * swirling emerald-cyan vortex rings, and victim soul pulled downward into the abyss.
    */
   private static void renderEndPortal(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec, int primaryRgb, List<TerrainShard> shards) {
      float grow = (float)KillMeshHelper.smooth(0.0, 0.14, t);
      float close = (float)(1.0 - KillMeshHelper.smooth(0.80, 1.0, t));
      float alpha = grow * close;
      if (alpha <= 0.01F) {
         return;
      }

      // 12 perimeter frame positions on a 5x5 grid (skipping the 4 corners)
      double step = 0.48;
      double half = 0.235;
      double[][] frames = {
         {-1, -2}, {0, -2}, {1, -2},
         { 2, -1}, {2,  0}, {2,  1},
         { 1,  2}, {0,  2}, {-1, 2},
         {-2,  1}, {-2, 0}, {-2, -1}
      };

      float portalOpen = (float)KillMeshHelper.smooth(0.14, 0.30, t) * close;
      double frameLift = (1.0 - grow) * -0.18;

      ctx.submitQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         // 12 sculpted End Portal Frame blocks
         for (int i = 0; i < frames.length; i++) {
            double fx = ox + frames[i][0] * step;
            double fz = oz + frames[i][1] * step;
            double fy = floor + frameLift;
            float blockPop = (float)KillMeshHelper.smooth(i * 0.010, i * 0.010 + 0.08, t);
            double h = 0.38 * blockPop;
            if (h <= 0.01) continue;

            // End Stone lower body (pale warm sandstone)
            KillMeshHelper.emitShadedBox(m, vc, fx, fy + h * 0.40, fz, half, h * 0.40, half, 0, 0, 0, 0xDFDCA2, alpha, 10, 0.18, 0.08, 1.0);
            // Stepped dark-teal top frame cap
            KillMeshHelper.emitShadedBox(m, vc, fx, fy + h * 0.88, fz, half * 1.01, h * 0.14, half * 1.01, 0, 0, 0, 0x2B5E5B, alpha, 12, 0.30, 0.12, 1.0);
            // Inner recessed obsidian-teal socket lip
            KillMeshHelper.emitShadedBox(m, vc, fx, fy + h * 1.02, fz, half * 0.72, 0.025, half * 0.72, 0, 0, 0, 0x163839, alpha, 10, 0.25, 0.10, 1.0);
            // 4 decorative emerald corner inlays on top of each frame block
            for (int cx : new int[]{-1, 1}) {
               for (int cz : new int[]{-1, 1}) {
                  KillMeshHelper.emitShadedBox(m, vc, fx + cx * half * 0.66, fy + h * 1.03, fz + cz * half * 0.66, 0.036, 0.018, 0.036, 0, 0, 0, 0x4AA38F, alpha, 14, 0.35, 0.15, 1.0);
               }
            }

            // Glowing Eye of Ender dropping into socket sequentially
            double eyeStart = 0.04 + i * 0.014;
            if (t >= eyeStart) {
               float ep = (float)KillMeshHelper.smooth(eyeStart, eyeStart + 0.08, t);
               double eyeDrop = (1.0 - ep) * 0.65;
               double ey = fy + h + 0.075 + eyeDrop;
               // Eye outer shell (lit glossy emerald)
               KillMeshHelper.emitShadedSphere(m, vc, fx, ey, fz, 0.105, 6, 10, 0x18B87E, alpha * ep, true, 32, 0.7, 1.0);
               // Eye vertical dark slit pupil facing center
               double yawToCenter = Math.atan2(ox - fx, oz - fz);
               KillMeshHelper.emitShadedBox(m, vc, fx, ey + 0.02, fz, 0.022, 0.068, 0.075, 0, yawToCenter, 0, 0x051814, alpha * ep, 16, 0.5, 0.2, 1.0);
            }
         }

         // Deep cosmic midnight End void floor inside the 3x3 aperture
         if (portalOpen > 0.01F) {
            double voidHalf = step * 1.48 * portalOpen;
            KillMeshHelper.emitShadedBox(m, vc, ox, floor + 0.24, oz, voidHalf, 0.02, voidHalf, 0, 0, 0, 0x03050C, Math.min(0.96F, portalOpen * 1.1F), 4, 0.0, 0.0, 1.0);
            KillMeshHelper.emitShadedBox(m, vc, ox, floor + 0.265, oz, voidHalf * 0.86, 0.012, voidHalf * 0.86, 0, 0, 0, 0x071222, portalOpen * 0.88F, 6, 0.0, 0.0, 1.0);
         }
      });

      // Additive cosmic End void stars, emerald-cyan swirling vortex, and victim soul pulled down
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         if (portalOpen > 0.01F) {
            // Layered parallax twinkling stars inside the End portal aperture
            for (int i = 0; i < 34; i++) {
               double ang = i * 2.39996 + sec * (0.25 + (i % 4) * 0.09);
               double dist = (0.06 + ((i * 0.073) % 0.62)) * portalOpen;
               double sx = ox + Math.cos(ang) * dist;
               double sz = oz + Math.sin(ang) * dist;
               double tw = 0.45 + 0.55 * Math.sin(sec * (3.5 + (i % 5)) + i * 1.7);
               int scol = switch (i % 4) {
                  case 0 -> 0x34D399;
                  case 1 -> 0x22D3EE;
                  case 2 -> 0xA78BFA;
                  default -> 0xD1FAE5;
               };
               double ssz = (0.018 + (i % 3) * 0.010) * portalOpen;
               KillMeshHelper.emitShadedBox(m, vc, sx, floor + 0.285 + (i % 3) * 0.008, sz, ssz, ssz * 0.4, ssz, 0, sec + i, 0, scol, portalOpen * tw, 18, 0.4, 0.2, 1.0);
            }

            // Swirling emerald & cyan vortex rings on the portal plane
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.28, oz, 0.12 * portalOpen, 0.66 * portalOpen, 32, 0x10B981, portalOpen * 0.65, sec * 2.4);
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.295, oz, 0.28 * portalOpen, 0.52 * portalOpen, 28, 0x2DD4BF, portalOpen * 0.55, -sec * 3.1);
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.31, oz, 0.58 * portalOpen, 0.72 * portalOpen, 36, 0x67E8F9, portalOpen * 0.42, sec * 1.6);

            // Victim's ghostly emerald-cyan silhouette dragged downward into the void (NO spheres!)
            double drag = KillMeshHelper.smooth(0.24, 0.82, t);
            double soulY = floor + 1.55 - drag * 1.55;
            if (soulY > floor + 0.15) {
               float sf = (float)(1.0 - KillMeshHelper.smooth(0.68, 0.86, t)) * portalOpen;
               double gs = Math.max(0.35, 0.90 - drag * 0.32);
               KillMeshHelper.emitGhostPlayerSilhouette(m, vc, ox, soulY - 1.2 * gs, oz, sec * 1.6, gs, 0x10B981, 0xECFDF5, sf * 0.80, sec);
            }

            // Rising / spiraling Ender wisps around the frame
            int nWisp = Math.min(20, shards.size());
            for (int i = 0; i < nWisp; i++) {
               double ang = i * (TAU / nWisp) + sec * 2.2;
               double r = 0.82 + Math.sin(sec * 2.5 + i) * 0.22 - drag * 0.28;
               double wy = floor + 0.32 + ((sec * 0.85 + i * 0.29) % 1.45);
               double sz = 0.032 + (i % 3) * 0.010;
               int col = (i % 3 == 0) ? 0xA7F3D0 : ((i % 3 == 1) ? 0x10B981 : 0x22D3EE);
               KillMeshHelper.emitShadedBox(m, vc, ox + Math.cos(ang) * r, wy, oz + Math.sin(ang) * r, sz, sz, sz, sec, ang, 0, col, portalOpen * 0.85, 16, 0.4, 0.2, 1.0);
            }
         }
         // Outer ground ambient emerald rune ring
         KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.04, oz, 1.08, 1.38, 36, 0x10B981, alpha * 0.42, sec * 0.9);
      });
   }

   /**
    * Sculpted circular 24-segment multi-tier metallic UFO saucer with bevelled titanium hull,
    * radial deck ribs, translucent cyan glass cockpit dome & alien silhouette, 12 chasing neon
    * rim pods, underside plasma emitter bay, volumetric conical tractor beam & warp flash.
    */
   private static void renderUfo(EffectRenderContext ctx, double ox, double floor, double oz, double t, double sec) {
      double ufoY;
      float beamAlpha = 0.0F;
      float orbY = -1.0F;
      float warpScale = 1.0F;
      double bank = 0.0;
      if (t < 0.20) {
         double p = KillMeshHelper.smooth(0.0, 0.20, t);
         ufoY = floor + 13.0 - p * 8.8;
         bank = (1.0 - p) * 0.24;
      } else if (t < 0.78) {
         ufoY = floor + 4.2 + Math.sin(sec * 2.6) * 0.16;
         double bt = (t - 0.20) / 0.58;
         beamAlpha = (float)Math.sin(Math.min(1.0, bt) * Math.PI) * 0.92F;
         orbY = (float)(floor + 0.50 + bt * 3.55);
         bank = Math.sin(sec * 1.9) * 0.055;
      } else {
         double p = KillMeshHelper.smooth(0.78, 1.0, t);
         ufoY = floor + 4.2 + p * p * 18.0;
         warpScale = (float)(1.0 + p * 0.35);
         bank = -p * 0.18;
      }
      float alpha = (float)(1.0 - KillMeshHelper.smooth(0.90, 1.0, t));
      double finalY = ufoY;
      double yaw = sec * 0.85;
      double tiltX = bank;
      double tiltZ = Math.cos(sec * 2.1) * 0.055;
      float ws = warpScale;

      // Opaque metallic saucer hull (depthWrite=true!)
      ctx.submitQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         emitRadialTier(vc, m, ox, finalY, oz, 0.92 * ws, 1.66 * ws, -0.22, 0.00, 24, 0x334155, alpha, tiltX, tiltZ);
         emitRadialTier(vc, m, ox, finalY, oz, 1.66 * ws, 1.66 * ws, 0.00, 0.09, 24, 0x64748B, alpha, tiltX, tiltZ);
         emitRadialTier(vc, m, ox, finalY, oz, 1.66 * ws, 1.06 * ws, 0.09, 0.26, 24, 0x94A3B8, alpha, tiltX, tiltZ);
         emitRadialTier(vc, m, ox, finalY, oz, 1.06 * ws, 0.72 * ws, 0.26, 0.34, 24, 0xCBD5E1, alpha, tiltX, tiltZ);
         emitRadialTier(vc, m, ox, finalY, oz, 0.56 * ws, 0.92 * ws, -0.32, -0.22, 20, 0x1E293B, alpha, tiltX, tiltZ);
         for (int i = 0; i < 6; i++) {
            double ang = yaw + i * (TAU / 6.0);
            double rx = ox + Math.cos(ang) * 1.18 * ws;
            double rz = oz + Math.sin(ang) * 1.18 * ws;
            KillMeshHelper.emitShadedBox(m, vc, rx, finalY + 0.19, rz, 0.36 * ws, 0.045, 0.065 * ws, 0, -ang, tiltZ, 0x475569, alpha, 14, 0.45, 0.2, 1.0);
         }
         // Lit alien pilot silhouette inside cupola
         KillMeshHelper.emitShadedSphere(m, vc, ox, finalY + 0.48, oz, 0.15 * ws, 6, 10, 0x14532D, alpha * 0.96, true, 16, 0.3, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, ox, finalY + 0.36, oz, 0.14 * ws, 0.08, 0.10 * ws, 0, yaw, tiltZ, 0x052E16, alpha * 0.95, 10, 0.2, 0.1, 1.0);
      });

      // Translucent cyan-teal glass cockpit cupola dome (depthWrite=false)
      ctx.submitTranslucentQuads((pose, vc) ->
         KillMeshHelper.emitShadedSphere(pose.pose(), vc, ox, finalY + 0.34, oz, 0.62 * ws, 10, 18, 0x38BDF8, alpha * 0.46, true, 48, 0.85, 1.0)
      );

      float fBeam = beamAlpha;
      float fOrbY = orbY;
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         // 12 chasing neon perimeter light pods
         for (int i = 0; i < 12; i++) {
            double ang = i * (TAU / 12.0) + sec * 4.2;
            double lx = ox + Math.cos(ang) * 1.60 * ws;
            double lz = oz + Math.sin(ang) * 1.60 * ws;
            double pulse = 0.65 + 0.35 * Math.sin(sec * 8.0 - i * 0.8);
            int col = (i % 2 == 0) ? 0x4ADE80 : 0x22D3EE;
            KillMeshHelper.emitShadedSphere(m, vc, lx, finalY + 0.045, lz, 0.095 * ws, 6, 8, col, alpha * pulse, false, 0, 0, 1.0);
         }
         // Cockpit console glow ring inside dome
         KillMeshHelper.emitFlatRing(m, vc, ox, finalY + 0.34, oz, 0.44 * ws, 0.54 * ws, 24, 0x67E8F9, alpha * 0.72, -sec * 2.0);
         // Underside spinning reactor core & plasma rings
         KillMeshHelper.emitFlatRing(m, vc, ox, finalY - 0.31, oz, 0.14 * ws, 0.48 * ws, 24, 0x4ADE80, alpha * 0.82, sec * 3.8);
         KillMeshHelper.emitFlatRing(m, vc, ox, finalY - 0.25, oz, 0.56 * ws, 0.76 * ws, 24, 0x22D3EE, alpha * 0.65, -sec * 2.6);

         if (fBeam > 0.02F) {
            double beamH = finalY - floor - 0.28;
            // Dual-layer volumetric conical tractor beam (inner bright core + wide outer shroud)
            emitCone(vc, m, ox, floor + 0.04, oz, 1.28, 0.52, beamH, 0x4ADE80, fBeam * 0.28F, 24);
            emitCone(vc, m, ox, floor + 0.04, oz, 0.72, 0.30, beamH, 0xA7F3D0, fBeam * 0.42F, 20);
            // 4 rising horizontal scan rings sweeping upward inside the tractor beam
            for (int rIdx = 0; rIdx < 4; rIdx++) {
               double prog = ((sec * 0.75 + rIdx * 0.25) % 1.0);
               double ry = floor + 0.12 + prog * beamH;
               double rad = 1.20 * (1.0 - prog) + 0.46 * prog;
               KillMeshHelper.emitFlatRing(m, vc, ox, ry, oz, rad * 0.82, rad, 28, 0x6EE7B7, fBeam * (float)Math.sin(prog * Math.PI) * 0.85, sec * 1.8);
            }
            // Ground illumination circle
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.05, oz, 0.15, 1.48, 32, 0x4ADE80, fBeam * 0.72, sec * 2.0);
            // Ghostly abducted victim silhouette ascending tractor beam (NO spheres!)
            KillMeshHelper.emitGhostPlayerSilhouette(m, vc, ox, Math.max(floor + 0.05, fOrbY - 0.8), oz, sec * 3.0, 0.78, 0x4ADE80, 0xECFDF5, fBeam * 0.85, sec);
         }
         // Hyperspace departure flash ring
         if (t > 0.78) {
            double wt = (t - 0.78) / 0.22;
            float wRad = (float)(1.2 + wt * 3.8);
            KillMeshHelper.emitFlatRing(m, vc, ox, finalY - 0.32, oz, Math.max(0.2, wRad - 0.45), wRad, 32, 0xA7F3D0, (1.0 - wt) * 0.90, sec * 4.0);
         }
      });
   }

   /**
    * Detailed forged cast-iron Minecraft blacksmith anvil: 4 corner feet pads, stepped plinth,
    * 3-tier tapered curved waist with side ribs, flared neck, brushed-steel striking face,
    * recessed hardy hole, protruding tapered horn & squared heel, wind-shear streaks & sparks.
    */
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
         anvilY = floor + (1.0 - p * p) * 13.0;
      } else {
         double bounceT = Math.min(1.0, (t - impactAt) / 0.18);
         double bounce = Math.sin(bounceT * Math.PI) * 0.22 * (1.0 - bounceT);
         anvilY = floor + bounce;
         squash = bounceT < 0.32 ? 0.84 + bounceT * 0.5 : 1.0;
      }
      int ironDeep = 0x1A1D24;
      int ironDark = 0x252A34;
      int ironMid = 0x383F4E;
      int steelTop = 0x677286;
      double yBase = anvilY;
      double sq = squash;
      double rotY = 0.38; // slight heroic 3/4 silhouette

      ctx.submitQuads((pose, vc) -> {
         Matrix4f m = pose.pose();
         double cos = Math.cos(rotY), sin = Math.sin(rotY);

         // 4 forged corner feet pads
         for (int fx : new int[]{-1, 1}) {
            for (int fz : new int[]{-1, 1}) {
               double lx = fx * 0.44, lz = fz * 0.44;
               double wx = ox + lx * cos + lz * sin;
               double wz = oz - lx * sin + lz * cos;
               KillMeshHelper.emitShadedBox(m, vc, wx, yBase + 0.06 * sq, wz, 0.22, 0.06 * sq, 0.20, 0, rotY, 0, ironDeep, fade, 10, 0.25, 0.12, 1.0);
            }
         }
         // Stepped wide cast-iron base plinth
         KillMeshHelper.emitShadedBox(m, vc, ox, yBase + 0.17 * sq, oz, 0.58, 0.10 * sq, 0.58, 0, rotY, 0, ironDark, fade, 12, 0.30, 0.15, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, ox, yBase + 0.31 * sq, oz, 0.46, 0.06 * sq, 0.46, 0, rotY, 0, ironMid, fade, 12, 0.32, 0.15, 1.0);
         // 3-tier tapered curved waist
         KillMeshHelper.emitShadedBox(m, vc, ox, yBase + 0.48 * sq, oz, 0.30, 0.12 * sq, 0.36, 0, rotY, 0, ironDeep, fade, 12, 0.30, 0.15, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, ox, yBase + 0.68 * sq, oz, 0.25, 0.11 * sq, 0.32, 0, rotY, 0, ironDark, fade, 12, 0.30, 0.15, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, ox, yBase + 0.85 * sq, oz, 0.34, 0.07 * sq, 0.48, 0, rotY, 0, ironMid, fade, 14, 0.38, 0.18, 1.0);

         // Heavy forged main anvil head body
         KillMeshHelper.emitShadedBox(m, vc, ox, yBase + 1.12 * sq, oz, 0.48, 0.21 * sq, 0.72, 0, rotY, 0, ironMid, fade, 16, 0.45, 0.22, 1.0);
         // Brushed-steel specular top striking face
         KillMeshHelper.emitShadedBox(m, vc, ox, yBase + 1.35 * sq, oz, 0.49, 0.04 * sq, 0.73, 0, rotY, 0, steelTop, fade, 22, 0.65, 0.30, 1.0);

         // Tapered protruding forged blacksmith horn (+local Z)
         double h1z = 0.86, h2z = 1.08, h3z = 1.24;
         KillMeshHelper.emitShadedBox(m, vc, ox + h1z * sin, yBase + 1.16 * sq, oz + h1z * cos, 0.34, 0.15 * sq, 0.18, 0, rotY, 0, ironDark, fade, 16, 0.45, 0.20, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, ox + h2z * sin, yBase + 1.19 * sq, oz + h2z * cos, 0.22, 0.11 * sq, 0.15, 0, rotY, 0, ironMid, fade, 18, 0.50, 0.22, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, ox + h3z * sin, yBase + 1.22 * sq, oz + h3z * cos, 0.11, 0.07 * sq, 0.12, 0, rotY, 0, steelTop, fade, 20, 0.60, 0.25, 1.0);

         // Squared blacksmith heel (-local Z) & hardy hole recess
         double heelZ = -0.82;
         KillMeshHelper.emitShadedBox(m, vc, ox + heelZ * sin, yBase + 1.20 * sq, oz + heelZ * cos, 0.40, 0.12 * sq, 0.18, 0, rotY, 0, ironDark, fade, 16, 0.42, 0.20, 1.0);
         double holeZ = -0.62;
         KillMeshHelper.emitShadedBox(m, vc, ox + holeZ * sin, yBase + 1.385 * sq, oz + holeZ * cos, 0.09, 0.015 * sq, 0.09, 0, rotY, 0, 0x0A0C10, fade, 8, 0.1, 0.05, 1.0);
      });

      if (t < impactAt) {
         double p = t / impactAt;
         ctx.submitEnergyQuads((pose, vc) -> {
            Matrix4f m = pose.pose();
            // Conical wind-shear speed streaks above falling anvil
            emitCone(vc, m, ox, yBase + 1.4, oz, 0.72, 0.18, 4.4, 0xE2E8F0, 0.36F, 14);
            // Ground target warning ring expanding to exact anvil footprint
            double tr = 1.65 - p * 0.90;
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.05, oz, Math.max(0.15, tr - 0.16), tr, 28, 0x94A3B8, (float)(0.25 + p * 0.55), sec * 2.0);
         });
      } else {
         double st = (t - impactAt) / (1.0 - impactAt);
         float sf = (float)Math.max(0.0, 1.0 - KillMeshHelper.smooth(0.18, 1.0, st));
         ctx.submitEnergyQuads((pose, vc) -> {
            Matrix4f m = pose.pose();
            // Dual radial shockwave crater rings
            float r = (float)(0.45 + Math.pow(st, 0.42) * 4.2);
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.07, oz, Math.max(0.1, r - 0.34), r, 36, 0xFACC15, sf * 0.92, sec);
            KillMeshHelper.emitFlatRing(m, vc, ox, floor + 0.10, oz, Math.max(0.08, r * 0.62 - 0.18), r * 0.62, 28, 0xFB923C, sf * 0.68, -sec);
            // Molten iron & gold impact spark arcs
            double spSec = st * 2.1;
            for (int i = 0; i < 24; i++) {
               double ang = i * (TAU / 24.0) + (i % 3) * 0.18;
               double spd = 2.0 + (i % 5) * 0.55;
               double sx = ox + Math.cos(ang) * spd * spSec;
               double sz = oz + Math.sin(ang) * spd * spSec;
               double sy = Math.max(floor + 0.04, floor + 0.35 + (2.8 + (i % 4) * 0.65) * spSec - 5.2 * spSec * spSec);
               int scol = (i % 3 == 0) ? 0xFEF08A : ((i % 3 == 1) ? 0xF97316 : 0xFDE047);
               KillMeshHelper.emitShadedBox(m, vc, sx, sy, sz, 0.042, 0.042, 0.042, spSec * 4, ang, 0, scol, sf, 20, 0.5, 0.25, 1.0);
            }
            // 5 orbiting golden comic impact stars above the anvil
            for (int i = 0; i < 5; i++) {
               double ang = sec * 4.6 + i * (TAU / 5.0);
               double sx = ox + Math.cos(ang) * 0.88;
               double sz = oz + Math.sin(ang) * 0.88;
               double sy = yBase + 1.80 + Math.sin(sec * 7.0 + i) * 0.12;
               KillMeshHelper.emitShadedBox(m, vc, sx, sy, sz, 0.095, 0.095, 0.095, sec * 2.0, ang, 0.55, 0xFDE047, sf, 20, 0.6, 0.25, 1.0);
            }
         });
         renderDroplets(ctx, ox, floor, oz, st * 2.0, 0x64748B, sf, shards, 1.2);
      }
   }

   private static void emitRadialTier(
      VertexConsumer vc, Matrix4f m, double cx, double cy, double cz,
      double rBot, double rTop, double yBot, double yTop, int segs,
      int rgb, float alpha, double tiltX, double tiltZ
   ) {
      int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
      int br = (rgb >> 16) & 0xFF;
      int bg = (rgb >> 8) & 0xFF;
      int bb = rgb & 0xFF;
      double cosX = Math.cos(tiltX), sinX = Math.sin(tiltX);
      double cosZ = Math.cos(tiltZ), sinZ = Math.sin(tiltZ);
      for (int i = 0; i < segs; i++) {
         double a0 = (i * TAU) / segs;
         double a1 = ((i + 1) * TAU) / segs;
         double amid = (a0 + a1) * 0.5;
         // Directional shading around rim for metallic cylindrical volume
         float shade = (float)(0.62 + 0.38 * (0.5 + 0.5 * Math.cos(amid - 0.85)));
         if (yTop > yBot && rTop < rBot) shade = Math.min(1.0F, shade * 1.12F);
         int r = Math.min(255, Math.round(br * shade));
         int g = Math.min(255, Math.round(bg * shade));
         int b = Math.min(255, Math.round(bb * shade));

         float[] p00 = tiltPoint(Math.cos(a0) * rBot, yBot, Math.sin(a0) * rBot, cosX, sinX, cosZ, sinZ);
         float[] p10 = tiltPoint(Math.cos(a1) * rBot, yBot, Math.sin(a1) * rBot, cosX, sinX, cosZ, sinZ);
         float[] p11 = tiltPoint(Math.cos(a1) * rTop, yTop, Math.sin(a1) * rTop, cosX, sinX, cosZ, sinZ);
         float[] p01 = tiltPoint(Math.cos(a0) * rTop, yTop, Math.sin(a0) * rTop, cosX, sinX, cosZ, sinZ);
         vc.addVertex(m, (float)cx + p00[0], (float)cy + p00[1], (float)cz + p00[2]).setColor(r, g, b, a);
         vc.addVertex(m, (float)cx + p10[0], (float)cy + p10[1], (float)cz + p10[2]).setColor(r, g, b, a);
         vc.addVertex(m, (float)cx + p11[0], (float)cy + p11[1], (float)cz + p11[2]).setColor(r, g, b, a);
         vc.addVertex(m, (float)cx + p01[0], (float)cy + p01[1], (float)cz + p01[2]).setColor(r, g, b, a);
      }
   }

   private static float[] tiltPoint(double x, double y, double z, double cosX, double sinX, double cosZ, double sinZ) {
      double x1 = x * cosZ - y * sinZ;
      double y1 = x * sinZ + y * cosZ;
      double y2 = y1 * cosX - z * sinX;
      double z2 = y1 * sinX + z * cosX;
      return new float[]{(float)x1, (float)y2, (float)z2};
   }

   private static void emitCone(
      VertexConsumer vc, Matrix4f m, double cx, double y0, double cz,
      double radBottom, double radTop, double h, int rgb, float alpha, int segs
   ) {
      int aBot = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
      int aTop = Math.max(0, Math.min(255, Math.round(alpha * 0.55F * 255.0F)));
      int r = (rgb >> 16) & 0xFF;
      int g = (rgb >> 8) & 0xFF;
      int b = rgb & 0xFF;
      float yf0 = (float)y0;
      float yf1 = (float)(y0 + h);
      for (int i = 0; i < segs; i++) {
         double a0 = (i * TAU) / segs;
         double a1 = ((i + 1) * TAU) / segs;
         float xb0 = (float)(cx + Math.cos(a0) * radBottom);
         float zb0 = (float)(cz + Math.sin(a0) * radBottom);
         float xb1 = (float)(cx + Math.cos(a1) * radBottom);
         float zb1 = (float)(cz + Math.sin(a1) * radBottom);
         float xt0 = (float)(cx + Math.cos(a0) * radTop);
         float zt0 = (float)(cz + Math.sin(a0) * radTop);
         float xt1 = (float)(cx + Math.cos(a1) * radTop);
         float zt1 = (float)(cz + Math.sin(a1) * radTop);
         vc.addVertex(m, xb0, yf0, zb0).setColor(r, g, b, aBot);
         vc.addVertex(m, xb1, yf0, zb1).setColor(r, g, b, aBot);
         vc.addVertex(m, xt1, yf1, zt1).setColor(r, g, b, aTop);
         vc.addVertex(m, xt0, yf1, zt0).setColor(r, g, b, aTop);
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
