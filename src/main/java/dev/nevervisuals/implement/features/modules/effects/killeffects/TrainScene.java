package dev.nevervisuals.implement.features.modules.effects.killeffects;

import dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.SimPose;
import dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.TerrainShard;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import static dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.*;

/**
 * Train kill effect: gravel ballast + sleepers + gleaming steel rails + flashing crossing post
 * + express locomotive pulling 2 passenger cars that roar across and strike the fallen victim.
 */
final class TrainScene {
   private static final Identifier WISP = Identifier.fromNamespaceAndPath("nevervisuals", "textures/effect/wisp.png");
   static final double IMPACT_T = 0.44;
   private static final int STEEL = 0xC6CDD6;
   private static final int DARK_IRON = 0x22252C;
   private static final int CRIMSON = 0xA8231D;
   private static final int WOOD = 0x4A321F;

   private TrainScene() {
   }

   static void render(
      EffectRenderContext ctx,
      double ox, double oy, double oz,
      double trackYaw, double t, double sec, double durationSec,
      double ambient,
      ShahedDebrisTerrain terrain,
      List<TerrainShard> shards
   ) {
      double trackFade = smooth(0.0, 0.08, t) * (1.0 - smooth(0.84, 1.0, t));
      if (trackFade <= 0.01) {
         return;
      }

      double trackHalfLen = 16.0 * smooth(0.0, 0.22, t);
      double trainProgress = smooth(0.20, 0.80, t);
      double trainFrontX = -22.0 + 48.0 * ((t - 0.20) / 0.60);
      boolean trainActive = t >= 0.16 && t <= 0.86;
      double trainAlpha = trainActive ? smooth(0.16, 0.22, t) * (1.0 - smooth(0.78, 0.86, t)) : 0.0;

      // Track ballast, wooden sleepers, steel rails, crossing signal & train cars
      ctx.submitQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         Matrix4f tr = new Matrix4f(mat).translate((float)ox, (float)oy, (float)oz).rotateY((float)trackYaw);

         // Gravel ballast bed
         if (trackHalfLen > 0.2) {
            emitShadedBox(tr, vc, 0.0, 0.025, 0.0, trackHalfLen, 0.025, 1.05, 0.0, 0.0, 0.0, 0x4F4C4A, trackFade * 0.92, 6.0, 0.06, 0.02, ambient);
            // Wooden sleepers (ties)
            int ties = (int)(trackHalfLen * 1.65);
            for (int i = -ties; i <= ties; i++) {
               double tx = i * 0.60;
               if (Math.abs(tx) > trackHalfLen - 0.2) {
                  continue;
               }
               emitShadedBox(tr, vc, tx, 0.055, 0.0, 0.085, 0.025, 0.88, 0.0, 0.0, 0.0, WOOD, trackFade, 8.0, 0.06, 0.02, ambient);
            }
            // Twin gleaming parallel steel rails
            for (int s = -1; s <= 1; s += 2) {
               emitShadedBox(tr, vc, 0.0, 0.10, s * 0.56, trackHalfLen, 0.032, 0.042, 0.0, 0.0, 0.0, STEEL, trackFade, 48.0, 0.85, 0.30, ambient);
            }

            // Miniature railway crossing post
            double postX = -1.6;
            double postZ = -1.35;
            emitShadedBox(tr, vc, postX, 1.05, postZ, 0.05, 1.05, 0.05, 0.0, 0.0, 0.0, 0xD8DCE0, trackFade, 16.0, 0.20, 0.08, ambient);
            // Crossbuck X
            emitShadedBox(tr, vc, postX, 1.85, postZ + 0.05, 0.34, 0.05, 0.02, 0.0, 0.0, 0.72, 0xF4F4F5, trackFade, 12.0, 0.15, 0.06, ambient);
            emitShadedBox(tr, vc, postX, 1.85, postZ + 0.05, 0.34, 0.05, 0.02, 0.0, 0.0, -0.72, 0xF4F4F5, trackFade, 12.0, 0.15, 0.06, ambient);
            emitShadedBox(tr, vc, postX, 1.38, postZ + 0.06, 0.32, 0.11, 0.04, 0.0, 0.0, 0.0, DARK_IRON, trackFade, 12.0, 0.15, 0.06, ambient);
         }

         if (trainActive && trainAlpha > 0.01) {
            double wheelRot = -trainFrontX / 0.38;
            // Lead Express Locomotive (centered behind trainFrontX)
            double locoCenter = trainFrontX - 2.6;
            Matrix4f loco = new Matrix4f(tr).translate((float)locoCenter, 0.10F, 0.0F);
            // Dark iron undercarriage
            emitShadedBox(loco, vc, 0.0, 0.36, 0.0, 2.55, 0.16, 0.96, 0.0, 0.0, 0.0, DARK_IRON, trainAlpha, 18.0, 0.22, 0.10, ambient);
            // Wedge cowcatcher
            emitShadedBox(loco, vc, 2.75, 0.24, 0.0, 0.38, 0.20, 0.88, 0.0, 0.0, -0.45, 0x353942, trainAlpha, 26.0, 0.38, 0.15, ambient);
            // Crimson main body & boiler nose
            emitShadedBox(loco, vc, -0.35, 1.15, 0.0, 2.15, 0.72, 0.94, 0.0, 0.0, 0.0, CRIMSON, trainAlpha, 28.0, 0.42, 0.16, ambient);
            // Charcoal roof cap & aerodynamic nose stripe
            emitShadedBox(loco, vc, -0.30, 1.94, 0.0, 2.18, 0.12, 0.98, 0.0, 0.0, 0.0, DARK_IRON, trainAlpha, 22.0, 0.30, 0.12, ambient);
            emitShadedBox(loco, vc, 1.92, 0.95, 0.0, 0.45, 0.56, 0.86, 0.0, 0.0, -0.22, CRIMSON, trainAlpha, 30.0, 0.48, 0.18, ambient);
            // White speed stripe along sides
            for (int s = -1; s <= 1; s += 2) {
               emitShadedBox(loco, vc, 0.0, 0.92, s * 0.955, 2.28, 0.08, 0.02, 0.0, 0.0, 0.0, 0xF5E7C8, trainAlpha, 20.0, 0.25, 0.10, ambient);
               // Side cab windows
               emitShadedBox(loco, vc, 1.10, 1.38, s * 0.955, 0.42, 0.26, 0.02, 0.0, 0.0, 0.0, 0xFFF0B0, trainAlpha, 12.0, 0.15, 0.08, 1.0);
               emitShadedBox(loco, vc, -0.45, 1.38, s * 0.955, 0.60, 0.24, 0.02, 0.0, 0.0, 0.0, 0x263242, trainAlpha, 48.0, 0.72, 0.30, ambient);
               // Spinning flanged steel wheels + side rod
               for (double wx : new double[]{-1.75, -0.75, 0.55, 1.55}) {
                  Vec3 wc = new Vec3(wx, 0.28, s * 0.68);
                  emitTube(loco, vc, wc, wc.add(0.0, 0.0, s * 0.16), 0.30, 0.30, 10, DARK_IRON, trainAlpha, true, ambient);
                  emitTube(loco, vc, wc.add(0.0, 0.0, s * 0.16), wc.add(0.0, 0.0, s * 0.18), 0.18, 0.18, 8, STEEL, trainAlpha, true, ambient);
               }
               double rodY = 0.28 + Math.sin(wheelRot) * 0.10;
               double rodX = Math.cos(wheelRot) * 0.10;
               emitShadedBox(loco, vc, -1.25 + rodX, rodY, s * 0.89, 0.62, 0.04, 0.03, 0.0, 0.0, 0.0, STEEL, trainAlpha, 42.0, 0.72, 0.24, ambient);
            }
            // Smokestack
            emitTube(loco, vc, new Vec3(1.55, 1.98, 0.0), new Vec3(1.55, 2.52, 0.0), 0.20, 0.25, 10, DARK_IRON, trainAlpha, true, ambient);
            // Front windshield
            emitShadedBox(loco, vc, 2.02, 1.46, 0.0, 0.08, 0.25, 0.68, 0.0, 0.0, -0.18, 0xFFF3BF, trainAlpha, 30.0, 0.5, 0.2, 1.0);

            // 2 Coupled Passenger Cars
            for (int c = 1; c <= 2; c++) {
               double carCenter = locoCenter - c * 5.25;
               Matrix4f car = new Matrix4f(tr).translate((float)carCenter, 0.10F, 0.0F);
               emitShadedBox(car, vc, 2.55, 0.50, 0.0, 0.30, 0.12, 0.32, 0.0, 0.0, 0.0, DARK_IRON, trainAlpha, 16.0, 0.2, 0.08, ambient);
               emitShadedBox(car, vc, 0.0, 0.36, 0.0, 2.40, 0.15, 0.94, 0.0, 0.0, 0.0, DARK_IRON, trainAlpha, 18.0, 0.22, 0.10, ambient);
               emitShadedBox(car, vc, 0.0, 1.15, 0.0, 2.38, 0.68, 0.92, 0.0, 0.0, 0.0, c == 1 ? 0x263348 : 0x2B384F, trainAlpha, 26.0, 0.36, 0.14, ambient);
               emitShadedBox(car, vc, 0.0, 1.90, 0.0, 2.42, 0.11, 0.96, 0.0, 0.0, 0.0, 0x1D222B, trainAlpha, 20.0, 0.24, 0.10, ambient);
               for (int s = -1; s <= 1; s += 2) {
                  emitShadedBox(car, vc, 0.0, 0.88, s * 0.935, 2.36, 0.07, 0.02, 0.0, 0.0, 0.0, 0xF5E7C8, trainAlpha, 20.0, 0.25, 0.10, ambient);
                  for (int w = -2; w <= 2; w++) {
                     emitShadedBox(car, vc, w * 0.82, 1.34, s * 0.935, 0.28, 0.24, 0.02, 0.0, 0.0, 0.0, 0xFFE8A3, trainAlpha, 10.0, 0.1, 0.05, 1.0);
                  }
                  for (double wx : new double[]{-1.55, 1.55}) {
                     Vec3 wc = new Vec3(wx, 0.28, s * 0.68);
                     emitTube(car, vc, wc, wc.add(0.0, 0.0, s * 0.16), 0.28, 0.28, 10, DARK_IRON, trainAlpha, true, ambient);
                  }
               }
            }
         }
      });

      // Crossing alternating flashing red lights, twin locomotive headlight cones & impact sparks
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         Matrix4f tr = new Matrix4f(mat).translate((float)ox, (float)oy, (float)oz).rotateY((float)trackYaw);

         if (trackHalfLen > 0.2) {
            boolean flip = ((int)(sec * 4.5)) % 2 == 0;
            emitDiamond(tr, vc, -1.78, 1.38, -1.27, 0.11, 0.11, argb(0xFF2828, trackFade * (flip ? 0.98 : 0.22)));
            emitDiamond(tr, vc, -1.42, 1.38, -1.27, 0.11, 0.11, argb(0xFF2828, trackFade * (!flip ? 0.98 : 0.22)));
         }

         if (trainActive && trainAlpha > 0.01) {
            double noseX = trainFrontX - 0.18;
            for (int s = -1; s <= 1; s += 2) {
               Vec3 lamp = new Vec3(noseX, 1.06, s * 0.52);
               Vec3 beamEnd = new Vec3(noseX + 6.8, 0.35, s * 0.85);
               emitTube(tr, vc, lamp, beamEnd, 0.13, 0.95, 8, 0xFFE8A8, trainAlpha * 0.22, false, 1.0);
               emitDiamond(tr, vc, noseX + 0.08, 1.06, s * 0.52, 0.18, 0.18, argb(0xFFFCE4, trainAlpha * 0.95));
            }
         }

         // Violent orange steel-on-rail impact sparks at t >= IMPACT_T
         if (t >= IMPACT_T) {
            double dtAfter = sec - IMPACT_T * durationSec;
            if (dtAfter >= 0.0 && dtAfter < 1.3) {
               double sf = (1.0 - smooth(0.35, 1.3, dtAfter)) * trackFade;
               for (TerrainShard s : shards) {
                  SimPose sp = simulateAt(s, dtAfter, ox, oy, oz, terrain, 13.5, 0.45, 0.78);
                  emitDiamond(mat, vc, sp.x(), sp.y(), sp.z(), 0.036, 0.068, argb(s.rgb(), sf));
               }
            }
         }
      });

      // Billowing locomotive smokestack steam + impact dust cloud
      if (trainActive && trainAlpha > 0.01) {
         double cosY = Math.cos(trackYaw);
         double sinY = Math.sin(trackYaw);
         double stackLocalX = trainFrontX - 1.05;
         ctx.submitTexture(WISP, (pose, vc) -> {
            for (int i = 0; i < 12; i++) {
               double age = (i / 12.0 + sec * 1.4) % 1.0;
               double lx = stackLocalX - age * 4.5;
               double ly = 2.65 + age * 2.2;
               double lz = Math.sin(sec * 3.0 + i * 1.7) * 0.35 * age;
               double wx = ox + lx * cosY + lz * sinY;
               double wz = oz - lx * sinY + lz * cosY;
               double sz = 0.28 + age * 0.95;
               double sa = Math.sin(age * Math.PI) * 0.46 * trainAlpha;
               emitBillboard(pose, vc, wx, oy + ly, wz, sz, sz, age * 2.0 + i, 0xD8DFE6, sa);
            }
         });
      }
      if (t >= IMPACT_T) {
         double dtAfter = sec - IMPACT_T * durationSec;
         if (dtAfter >= 0.0 && dtAfter < 0.9) {
            double dp = dtAfter / 0.9;
            ctx.submitTexture(WISP, (pose, vc) -> {
               for (int i = 0; i < 10; i++) {
                  double a = TAU * i / 10.0;
                  double r = 0.3 + dp * 2.1;
                  double sz = 0.35 + dp * 0.55;
                  emitBillboard(pose, vc, ox + Math.cos(a) * r, oy + 0.25 + dp * 0.65, oz + Math.sin(a) * r, sz, sz * 0.75, a, 0xB8AFA4, (1.0 - dp) * 0.52);
               }
            });
         }
         if (dtAfter >= 0.0 && dtAfter < 0.35) {
            double p = dtAfter / 0.35;
            ctx.submitEmissiveTexture(KillEffectTextures.SHOCKWAVE_RING, (pose, vc) ->
               emitGroundDecal(pose, vc, ox, oy + 0.05, oz, 0.45 + p * 3.2, trackYaw, 0xFF9C40, (1.0 - p) * 0.85)
            );
         }
      }
   }
}
