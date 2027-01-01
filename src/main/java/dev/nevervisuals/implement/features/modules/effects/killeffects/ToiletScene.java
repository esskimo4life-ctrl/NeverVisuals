package dev.nevervisuals.implement.features.modules.effects.killeffects;

import dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.SimPose;
import dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.TerrainShard;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import static dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.*;

/**
 * Toilet kill effect: glossy white porcelain toilet positioned 2.1m ahead along runYaw.
 * Victim sprints over, trips head-first into the bowl (splash droplets!), then gets flushed
 * down a spinning blue-white whirlpool before the ceramic lid slams shut.
 */
final class ToiletScene {
   static final double DIST_AHEAD = 2.1;
   static final double PLUNGE_T = 0.44;
   static final double FLUSH_START_T = 0.50;
   static final double FLUSH_END_T = 0.84;
   private static final int PORCELAIN = 0xF3F6FA;
   private static final int PORCELAIN_SHADE = 0xDCE3EC;
   private static final int CHROME = 0xC8D1DC;
   private static final int WATER = 0x2088D8;

   private ToiletScene() {
   }

   static void render(
      EffectRenderContext ctx,
      double ox, double oy, double oz,
      double runYaw, double t, double sec, double durationSec,
      double ambient,
      ShahedDebrisTerrain terrain,
      List<TerrainShard> shards
   ) {
      double fade = smooth(0.0, 0.08, t) * (1.0 - smooth(0.90, 1.0, t));
      if (fade <= 0.01) {
         return;
      }
      double pop = easeOutBack(smooth(0.0, 0.14, t));
      double tx = ox + Math.sin(runYaw) * DIST_AHEAD;
      double tz = oz + Math.cos(runYaw) * DIST_AHEAD;

      // Flush handle pulls down at FLUSH_START_T
      double handleAngle = t >= FLUSH_START_T && t <= FLUSH_START_T + 0.16
         ? Math.sin(((t - FLUSH_START_T) / 0.16) * Math.PI) * 0.72
         : 0.0;
      // Lid slams shut at t = 0.85
      double lidClose = smooth(0.83, 0.89, t);
      double lidPitch = -1.48 + lidClose * 1.48; // open upright (-85 deg) -> shut flat (0 deg)

      ctx.submitQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         Matrix4f base = new Matrix4f(mat)
            .translate((float)tx, (float)oy, (float)tz)
            .rotateY((float)runYaw)
            .scale((float)Math.min(1.08, pop), (float)Math.min(1.08, pop), (float)Math.min(1.08, pop));

         // Sculpted pedestal base (local +Z points away from running victim -> cistern sits at +Z)
         emitTube(base, vc, new Vec3(0.0, 0.0, -0.05), new Vec3(0.0, 0.14, -0.05), 0.30, 0.23, 12, PORCELAIN_SHADE, fade, true, ambient);
         emitTube(base, vc, new Vec3(0.0, 0.14, -0.05), new Vec3(0.0, 0.42, -0.05), 0.22, 0.36, 12, PORCELAIN, fade, true, ambient);

         // 12-sided thick bowl rim ring
         int segs = 12;
         double rimY = 0.48;
         double rIn = 0.24;
         double rOut = 0.37;
         for (int i = 0; i < segs; i++) {
            double a0 = TAU * i / segs;
            double a1 = TAU * (i + 1) / segs;
            double mx = Math.cos((a0 + a1) * 0.5) * 0.305;
            double mz = Math.sin((a0 + a1) * 0.5) * 0.305 - 0.05;
            double segW = 2.0 * Math.PI * 0.32 / segs * 0.62;
            emitShadedBox(base, vc, mx, rimY, mz, segW, 0.055, 0.075, 0.0, -(a0 + a1) * 0.5 + Math.PI * 0.5, 0.0, PORCELAIN, fade, 48.0, 0.65, 0.22, ambient);
            // Dark recessed interior wall
            double ix = Math.cos((a0 + a1) * 0.5) * rIn;
            double iz = Math.sin((a0 + a1) * 0.5) * rIn - 0.05;
            emitShadedBox(base, vc, ix, 0.36, iz, segW * 0.85, 0.09, 0.025, 0.0, -(a0 + a1) * 0.5 + Math.PI * 0.5, 0.0, 0xBAC6D6, fade, 24.0, 0.3, 0.1, ambient);
         }
         // Seat ring on top
         for (int i = 0; i < segs; i++) {
            double a = TAU * (i + 0.5) / segs;
            emitShadedBox(base, vc, Math.cos(a) * 0.30, rimY + 0.068, Math.sin(a) * 0.30 - 0.05, 0.095, 0.016, 0.055, 0.0, -a + Math.PI * 0.5, 0.0, 0xFFFFFF, fade, 52.0, 0.7, 0.25, ambient);
         }
         // Deep blue water pool inside bowl
         emitTube(base, vc, new Vec3(0.0, 0.26, -0.05), new Vec3(0.0, 0.36, -0.05), 0.12, rIn - 0.01, 12, WATER, fade * 0.92, true, ambient);

         // Rectangular rear cistern tank (at +Z so victim runs into the front open bowl)
         emitShadedBox(base, vc, 0.0, 0.78, 0.38, 0.34, 0.34, 0.16, 0.0, 0.0, 0.0, PORCELAIN, fade, 44.0, 0.60, 0.20, ambient);
         emitShadedBox(base, vc, 0.0, 1.14, 0.38, 0.365, 0.036, 0.18, 0.0, 0.0, 0.0, 0xFFFFFF, fade, 52.0, 0.72, 0.24, ambient);
         // Chrome top dual-flush button & rear water supply pipe
         emitShadedBox(base, vc, 0.0, 1.185, 0.38, 0.065, 0.015, 0.042, 0.0, 0.0, 0.0, CHROME, fade, 62.0, 0.90, 0.35, ambient);
         emitTube(base, vc, new Vec3(-0.22, 0.12, 0.56), new Vec3(-0.22, 0.56, 0.56), 0.024, 0.024, 6, CHROME, fade, true, ambient);
         emitTube(base, vc, new Vec3(-0.22, 0.56, 0.56), new Vec3(-0.22, 0.56, 0.42), 0.024, 0.024, 6, CHROME, fade, true, ambient);
         // Chrome flush lever on left side of cistern
         Matrix4f lever = new Matrix4f(base).translate(-0.36F, 1.00F, 0.36F).rotateX((float)handleAngle);
         emitShadedBox(lever, vc, -0.02, 0.0, -0.06, 0.025, 0.022, 0.075, 0.0, 0.0, 0.0, CHROME, fade, 60.0, 0.88, 0.35, ambient);

         // Hinged ceramic lid (pivots near back of bowl at z = 0.22)
         Matrix4f lid = new Matrix4f(base).translate(0.0F, (float)(rimY + 0.08), 0.22F).rotateX((float)lidPitch);
         emitShadedBox(lid, vc, 0.0, 0.02, -0.26, 0.30, 0.024, 0.28, 0.0, 0.0, 0.0, 0xFFFFFF, fade, 52.0, 0.72, 0.24, ambient);

         // 3D splashing blue water droplets & white foam bubbles after head-first plunge!
         if (t >= PLUNGE_T) {
            double dtAfter = sec - PLUNGE_T * durationSec;
            if (dtAfter >= 0.0 && dtAfter < 1.35) {
               double df = 1.0 - smooth(0.45, 1.35, dtAfter);
               for (TerrainShard s : shards) {
                  SimPose sp = simulateAt(s, dtAfter, tx, oy + 0.42, tz, terrain, 13.0, 0.30, 0.74);
                  emitShadedBox(
                     mat, vc, sp.x(), sp.y(), sp.z(),
                     s.sx(), s.sy(), s.sz(),
                     sp.rx(), sp.ry(), sp.rz(),
                     s.rgb(), df * fade, 48.0, 0.75, 0.30, ambient
                  );
               }
            }
         }
      });

      // Spinning blue-white whirlpool vortex + whipping toilet-paper ribbon during flush (0.50 -> 0.84)
      if (t >= FLUSH_START_T && t <= FLUSH_END_T) {
         double u = (t - FLUSH_START_T) / (FLUSH_END_T - FLUSH_START_T);
         double vf = Math.sin(u * Math.PI) * fade;
         double spin = sec * 18.0;
         ctx.submitQuads((pose, vc) -> {
            Matrix4f mat = pose.pose();
            // 14-segment swirling white toilet-paper ribbon whipped into the vortex
            for (int i = 0; i < 14; i++) {
               double frac = i / 14.0;
               double a = spin * 0.75 + frac * TAU * 1.6;
               double rad = 0.24 * (1.0 - frac * 0.55);
               double ry = oy + 0.52 - frac * 0.20 + Math.sin(sec * 12.0 + i) * 0.02;
               emitShadedBox(mat, vc, tx + Math.cos(a) * rad, ry, tz + Math.sin(a) * rad, 0.055, 0.008, 0.042, 0.25, -a, 0.18, 0xF8FAFC, vf * 0.95, 20.0, 0.2, 0.1, ambient);
            }
         });
         ctx.submitEnergyQuads((pose, vc) -> {
            Matrix4f mat = pose.pose();
            emitFlatRing(mat, vc, tx, oy + 0.42, tz, 0.08, 0.23, 20, 0x7DD3FC, vf * 0.88, spin);
            emitFlatRing(mat, vc, tx, oy + 0.40, tz, 0.04, 0.16, 16, 0xFFFFFF, vf * 0.82, -spin * 1.4);
            for (int i = 0; i < 6; i++) {
               double a = spin + TAU * i / 6.0;
               double r = 0.06 + 0.16 * (1.0 - u * 0.4);
               emitDiamond(mat, vc, tx + Math.cos(a) * r, oy + 0.44 + Math.sin(sec * 12.0 + i) * 0.04, tz + Math.sin(a) * r, 0.032, 0.032, argb(0xE0F2FE, vf * 0.90));
            }
         });
      }
   }
}
