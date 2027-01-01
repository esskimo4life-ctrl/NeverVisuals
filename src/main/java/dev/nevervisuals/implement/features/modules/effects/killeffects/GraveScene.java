package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.SimPose;
import dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.TerrainShard;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import static dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.*;

/**
 * Kill Grave: rising cracked earth mound + gothic granite headstone + plunging 3D greatsword
 * with impact dust, sparks, flickering candles, and soft ethereal light beam.
 */
final class GraveScene {
   private static final Identifier WISP = Identifier.fromNamespaceAndPath("nevervisuals", "textures/effect/wisp.png");
   private static final double IMPACT_T = 0.22;

   private GraveScene() {
   }

   static void render(
      EffectRenderContext ctx,
      double ox, double oy, double oz,
      double yaw, double t, double sec, double durationSec,
      int primaryRgb, double ambient,
      ShahedDebrisTerrain terrain,
      List<TerrainShard> shards
   ) {
      double fade = 1.0 - smooth(0.84, 1.0, t);
      if (fade <= 0.01) {
         return;
      }

      double rise = easeOutBack(smooth(0.0, 0.24, t));
      double sink = smooth(0.86, 1.0, t) * 0.85;
      double moundY = oy + Math.max(0.0, rise - 0.1) * 0.0 - sink * 0.22;

      double cosY = Math.cos(yaw);
      double sinY = Math.sin(yaw);

      // Soft ethereal vertical light beam after sword lands
      if (t >= IMPACT_T) {
         double postT = (t - IMPACT_T) / (1.0 - IMPACT_T);
         double beamAlpha = smooth(0.0, 0.08, postT) * (1.0 - smooth(0.58, 1.0, postT)) * 0.36;
         if (beamAlpha > 0.01) {
            ctx.submitEnergyQuads((pose, vc) -> {
               Matrix4f mat = pose.pose();
               emitBeam(mat, vc, ox, oy + 0.1, oz, ox, oy + 8.5, oz, 0.26, argb(primaryRgb, beamAlpha * 0.55));
               emitBeam(mat, vc, ox, oy + 0.1, oz, ox, oy + 7.2, oz, 0.10, argb(mixRgb(primaryRgb, 0xFFFFFF, 0.65), beamAlpha));
            });
         }
         // Impact shockwave ring
         if (postT < 0.24) {
            double sp = postT / 0.24;
            double rad = 0.35 + Math.pow(sp, 0.55) * 2.5;
            ctx.submitEmissiveTexture(KillEffectTextures.SHOCKWAVE_RING, (pose, vc) ->
               emitGroundDecal(pose, vc, ox, oy + 0.035, oz, rad, yaw, mixRgb(primaryRgb, 0xFFFFFF, 0.45), (1.0 - sp) * 0.85)
            );
         }
         // Soft billowing impact dust clouds
         double dtAfter = sec - IMPACT_T * durationSec;
         if (dtAfter >= 0.0 && dtAfter < 1.35) {
            double dp = dtAfter / 1.35;
            double dustAlpha = Math.sin(dp * Math.PI) * 0.50 * fade;
            ctx.submitTexture(WISP, (pose, vc) -> {
               for (int i = 0; i < 14; i++) {
                  double a = TAU * i / 14.0 + yaw;
                  double r = 0.35 + Math.pow(dp, 0.55) * 1.9;
                  double size = 0.32 + dp * 0.48;
                  emitBillboard(
                     pose, vc,
                     ox + Math.cos(a) * r, oy + 0.16 + dp * 0.42 + (i % 3) * 0.06, oz + Math.sin(a) * r,
                     size, size * 0.72, a + dp, 0x6B6155, dustAlpha
                  );
               }
            });
         }
      }

      // Main 3D dirt mound, granite gothic headstone, candles & greatsword
      double swordY;
      double swordTilt;
      if (t < IMPACT_T) {
         double u = t / IMPACT_T;
         swordY = oy + 7.5 * (1.0 - u * u) + 0.15;
         swordTilt = 0.08 * (1.0 - u);
      } else {
         double dtAfter = sec - IMPACT_T * durationSec;
         double recoil = dtAfter < 0.28 ? Math.sin(dtAfter * 38.0) * Math.exp(-dtAfter * 11.0) * 0.08 : 0.0;
         swordY = oy + 0.02 - sink;
         swordTilt = 0.11 + recoil;
      }

      final double finalSwordY = swordY;
      final double finalSwordTilt = swordTilt;
      final double stoneRise = Math.min(1.0, rise) * 0.96 - sink;

      ctx.submitQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         Matrix4f local = new Matrix4f(mat).translate((float)ox, (float)moundY, (float)oz).rotateY((float)yaw);

         // Cracked dirt burial mound
         double moundScale = Math.min(1.0, smooth(0.0, 0.18, t)) * fade;
         emitShadedBox(local, vc, 0.0, 0.06 * moundScale, 0.18, 0.56, 0.08 * moundScale, 0.88, 0.0, 0.0, 0.0, 0x4A3A2B, fade, 6.0, 0.06, 0.04, ambient);
         emitShadedBox(local, vc, 0.0, 0.13 * moundScale, 0.18, 0.42, 0.07 * moundScale, 0.68, 0.0, 0.0, 0.0, 0x3D2F22, fade, 6.0, 0.05, 0.04, ambient);
         for (int i = 0; i < 6; i++) {
            double a = i * TAU / 6.0 + 0.3;
            emitShadedBox(
               local, vc,
               Math.cos(a) * 0.54, 0.06 * moundScale, Math.sin(a) * 0.72 + 0.15,
               0.14, 0.07 * moundScale, 0.12,
               0.25 * Math.sin(a), a, 0.25 * Math.cos(a),
               0x5A493A, fade, 8.0, 0.06, 0.04, ambient
            );
         }

         // Gothic granite headstone behind the sword
         if (stoneRise > 0.02) {
            double sy = stoneRise * 0.55;
            // Base plinth
            emitShadedBox(local, vc, 0.0, 0.09 * Math.min(1.0, rise) - sink, -0.44, 0.44, 0.09, 0.20, 0.0, 0.0, 0.0, 0x3C3F47, fade, 14.0, 0.16, 0.08, ambient);
            // Main beveled slab
            emitShadedBox(local, vc, 0.0, sy, -0.44, 0.35, 0.44, 0.10, -0.05, 0.0, 0.0, 0x555A64, fade, 16.0, 0.18, 0.10, ambient);
            // Rounded/stepped gothic crown
            emitShadedBox(local, vc, 0.0, sy + 0.48, -0.44, 0.26, 0.10, 0.095, -0.05, 0.0, 0.0, 0x5D626C, fade, 16.0, 0.20, 0.10, ambient);
            emitShadedBox(local, vc, 0.0, sy + 0.60, -0.44, 0.14, 0.07, 0.09, -0.05, 0.0, 0.0, 0x676D78, fade, 18.0, 0.22, 0.12, ambient);
            // Recessed carved cross/emblem
            emitShadedBox(local, vc, 0.0, sy + 0.12, -0.335, 0.032, 0.22, 0.015, -0.05, 0.0, 0.0, 0x2B2D35, fade, 10.0, 0.10, 0.06, ambient);
            emitShadedBox(local, vc, 0.0, sy + 0.18, -0.335, 0.13, 0.032, 0.015, -0.05, 0.0, 0.0, 0x2B2D35, fade, 10.0, 0.10, 0.06, ambient);
            // Flanking little melted candles
            for (int side = -1; side <= 1; side += 2) {
               double cx = side * 0.46;
               double cz = -0.24;
               emitTube(local, vc, new Vec3(cx, 0.04, cz), new Vec3(cx, 0.22 - sink * 0.2, cz), 0.038, 0.034, 6, 0xEDE6D3, fade, true, ambient);
               // Wrought-iron gothic fence post with pointed finial spike
               double fx = side * 0.82;
               double fz = -0.44;
               emitTube(local, vc, new Vec3(fx, 0.0, fz), new Vec3(fx, 0.88 - sink * 0.5, fz), 0.038, 0.030, 6, 0x22252C, fade, true, ambient);
               emitShadedBox(local, vc, fx, 0.94 - sink * 0.5, fz, 0.048, 0.08, 0.048, 0, Math.PI * 0.25, 0, 0x353944, fade, 24.0, 0.45, 0.2, ambient);
               // Hanging dark iron chain links connecting post to headstone
               for (int link = 0; link < 4; link++) {
                  double f = (link + 0.5) / 4.0;
                  double lx = fx + (-side * 0.44) * f;
                  double ly = 0.72 - sink * 0.5 - Math.sin(f * Math.PI) * 0.14;
                  emitShadedBox(local, vc, lx, ly, fz, 0.048, 0.022, 0.022, 0, 0, (link % 2 == 0) ? 0.35 : -0.35, 0x2A2D36, fade, 20.0, 0.4, 0.15, ambient);
               }
            }
         }

         // Plunging 3D Greatsword planted into mound
         Matrix4f sword = new Matrix4f(mat)
            .translate((float)ox, (float)(finalSwordY + 0.05), (float)(oz + 0.12 * cosY))
            .rotateY((float)yaw)
            .rotateX((float)finalSwordTilt)
            .rotateZ(0.06F);
         // Beveled steel blade (embedded slightly in dirt)
         emitShadedBox(sword, vc, 0.0, 0.56, 0.0, 0.068, 0.58, 0.020, 0.0, 0.0, 0.0, 0xCFD8E3, fade, 52.0, 0.85, 0.35, ambient);
         emitShadedBox(sword, vc, 0.0, 0.56, 0.0, 0.022, 0.56, 0.028, 0.0, 0.0, 0.0, 0xEEF4FA, fade, 64.0, 0.92, 0.40, ambient);
         // Ornate brass crossguard
         emitShadedBox(sword, vc, 0.0, 1.15, 0.0, 0.28, 0.042, 0.048, 0.0, 0.0, 0.0, 0xD4AF37, fade, 40.0, 0.72, 0.25, ambient);
         emitShadedBox(sword, vc, -0.30, 1.17, 0.0, 0.045, 0.052, 0.045, 0.0, 0.0, 0.35, 0xE8C85A, fade, 42.0, 0.78, 0.28, ambient);
         emitShadedBox(sword, vc, 0.30, 1.17, 0.0, 0.045, 0.052, 0.045, 0.0, 0.0, -0.35, 0xE8C85A, fade, 42.0, 0.78, 0.28, ambient);
         // Leather-wrapped grip
         emitTube(sword, vc, new Vec3(0.0, 1.18, 0.0), new Vec3(0.0, 1.50, 0.0), 0.036, 0.032, 8, 0x3D2618, fade, true, ambient);
         // Accent pommel gem & brass collar
         emitShadedSphere(sword, vc, 0.0, 1.54, 0.0, 0.062, 6, 8, 0xD4AF37, fade, true, 40.0, 0.75, ambient);

         // Bouncing dirt clods & pebbles after sword slams in
         if (t >= IMPACT_T) {
            double dtAfter = sec - IMPACT_T * durationSec;
            for (TerrainShard s : shards) {
               if (s.crystal()) {
                  continue;
               }
               SimPose sp = simulateAt(s, dtAfter, ox, oy, oz, terrain, 14.5, 0.30, 0.72);
               emitShadedBox(mat, vc, sp.x(), sp.y(), sp.z(), s.sx(), s.sy(), s.sz(), sp.rx(), sp.ry(), sp.rz(), s.rgb(), fade, 8.0, 0.08, 0.04, ambient);
            }
         }
      });

      // Candle flames, sword pommel glow & golden impact sparks
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         if (stoneRise > 0.2) {
            for (int side = -1; side <= 1; side += 2) {
               double flick = 0.85 + 0.15 * Math.sin(sec * 18.0 + side * 2.4);
               double lx = side * 0.46;
               double lz = -0.24;
               double wx = ox + lx * cosY + lz * sinY;
               double wz = oz - lx * sinY + lz * cosY;
               emitDiamond(mat, vc, wx, oy + 0.28 - sink * 0.2, wz, 0.028 * flick, 0.060 * flick, argb(0xFFBC42, fade * 0.92));
            }
         }
         // Glowing carved rune / pommel core + 3 orbiting ethereal ghost wisps
         if (t >= IMPACT_T) {
            double glow = 0.75 + 0.25 * Math.sin(sec * 4.5);
            emitDiamond(mat, vc, ox, oy + 1.56 - sink, oz + 0.12 * cosY, 0.055 * glow, 0.055 * glow, argb(primaryRgb, fade * 0.85));
            // Glowing rune strip inside headstone cross
            double gx = ox - 0.325 * sinY;
            double gz = oz - 0.325 * cosY;
            emitDiamond(mat, vc, gx, oy + Math.max(0.1, stoneRise * 0.55) + 0.15, gz, 0.055 * glow, 0.12 * glow, argb(primaryRgb, fade * 0.72));
            // 3 orbiting ghost wisps circling the greatsword
            for (int w = 0; w < 3; w++) {
               double wa = sec * 2.1 + w * (TAU / 3.0);
               double wr = 0.76 + Math.sin(sec * 3.0 + w) * 0.12;
               double wy = oy + 0.55 + Math.sin(sec * 2.8 + w * 2.0) * 0.28 + (w * 0.24);
               emitShadedSphere(mat, vc, ox + Math.cos(wa) * wr, wy, oz + Math.sin(wa) * wr, 0.068, 6, 8, mixRgb(primaryRgb, 0xE0F2FE, 0.55), fade * 0.78, false, 0, 0, 1.0);
            }
            double dtAfter = sec - IMPACT_T * durationSec;
            for (TerrainShard s : shards) {
               if (!s.crystal()) {
                  continue;
               }
               SimPose sp = simulateAt(s, dtAfter, ox, oy, oz, terrain, 11.0, 0.42, 0.76);
               double sf = fade * (1.0 - smooth(0.2, 1.4, dtAfter));
               if (sf > 0.02) {
                  emitDiamond(mat, vc, sp.x(), sp.y(), sp.z(), 0.030, 0.052, argb(s.rgb(), sf));
               }
            }
         }
      });
   }
}
