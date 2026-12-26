package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Realistic multi-stroke stepped-leader cloud-to-ground lightning with secondary sub-forks,
 * terrain-hugging Lichtenberg ground arcs, electrocution filaments, and volumetric thundercloud.
 */
final class EnergyVisual {
   private final KillEffectMode mode;
   private final Vec3 origin;
   private final double height;
   private final int rgb;
   private final long startedAtNanos;
   private final List<BranchPath> treePaths;
   private final List<BranchPath> groundArcs;
   private final List<List<Vec3>> bodyArcs;
   private final List<CloudPuff> cloudPuffs;

   private record BranchPath(List<Vec3> pts, int tier, double forkT) {
   }

   private record CloudPuff(double ox, double oy, double oz, double r, double phase) {
   }

   EnergyVisual(KillEffectMode mode, Vec3 origin, double height, int rgb, ShahedDebrisTerrain terrain, long startedAtNanos) {
      this.mode = mode;
      this.origin = origin;
      this.height = height;
      this.rgb = rgb & 0x00FFFFFF;
      this.startedAtNanos = startedAtNanos;

      if (mode == KillEffectMode.LIGHTNING) {
         long seed = Float.floatToIntBits((float) origin.x) * 73856093L
            ^ Float.floatToIntBits((float) origin.z) * 19349663L
            ^ startedAtNanos;
         Random rnd = new Random(seed);
         this.treePaths = buildLightningTree(height, rnd);
         this.groundArcs = buildGroundArcs(terrain, rnd);
         this.bodyArcs = buildBodyArcs(height, rnd);
         this.cloudPuffs = buildCloudPuffs(36.0 + height, rnd);
      } else {
         this.treePaths = List.of();
         this.groundArcs = List.of();
         this.bodyArcs = List.of();
         this.cloudPuffs = List.of();
      }
   }

   private static List<BranchPath> buildLightningTree(double height, Random rnd) {
      List<BranchPath> paths = new ArrayList<>();
      int segs = 32;
      double totalH = 36.0 + height;

      // Fractal midpoint-like stepped leader trunk
      List<Vec3> trunk = new ArrayList<>(segs + 1);
      double cx = 0.0;
      double cz = 0.0;
      trunk.add(new Vec3(0.0, 0.05, 0.0));
      for (int i = 1; i <= segs; i++) {
         double f = (double) i / segs;
         double envelope = Math.sin(f * Math.PI);
         cx += (rnd.nextDouble() - 0.5) * (0.45 + envelope * 1.45);
         cz += (rnd.nextDouble() - 0.5) * (0.45 + envelope * 1.45);
         trunk.add(new Vec3(cx, f * totalH, cz));
      }
      paths.add(new BranchPath(trunk, 0, 0.0));

      // 10 jagged primary branches + 14 finer secondary sub-forks
      for (int b = 0; b < 10; b++) {
         int idx = 4 + rnd.nextInt(segs - 8);
         Vec3 start = trunk.get(idx);
         double forkT = (double) idx / segs;
         double ang = KillMeshHelper.TAU * b / 10.0 + (rnd.nextDouble() - 0.5) * 0.7;
         double bLen = 3.2 + rnd.nextDouble() * 5.2;
         int bSegs = 7;
         List<Vec3> branch = new ArrayList<>(bSegs + 1);
         branch.add(start);
         Vec3 cur = start;
         double dx = Math.cos(ang);
         double dz = Math.sin(ang);
         for (int s = 1; s <= bSegs; s++) {
            cur = cur.add(
               dx * (bLen / bSegs) + (rnd.nextDouble() - 0.5) * 0.65,
               -(0.42 + rnd.nextDouble() * 0.62),
               dz * (bLen / bSegs) + (rnd.nextDouble() - 0.5) * 0.65
            );
            branch.add(cur);
         }
         paths.add(new BranchPath(branch, 1, forkT));

         // Sub-forks sprouting from primary branch
         int subCount = 1 + (b % 2);
         for (int sf = 0; sf < subCount; sf++) {
            int sIdx = 1 + rnd.nextInt(bSegs - 2);
            Vec3 subStart = branch.get(sIdx);
            double subAng = ang + (rnd.nextBoolean() ? 0.55 : -0.55) + (rnd.nextDouble() - 0.5) * 0.35;
            double subLen = 1.4 + rnd.nextDouble() * 2.2;
            int subSegs = 4;
            List<Vec3> sub = new ArrayList<>(subSegs + 1);
            sub.add(subStart);
            Vec3 sCur = subStart;
            for (int k = 1; k <= subSegs; k++) {
               sCur = sCur.add(
                  Math.cos(subAng) * (subLen / subSegs) + (rnd.nextDouble() - 0.5) * 0.35,
                  -(0.32 + rnd.nextDouble() * 0.42),
                  Math.sin(subAng) * (subLen / subSegs) + (rnd.nextDouble() - 0.5) * 0.35
               );
               sub.add(sCur);
            }
            paths.add(new BranchPath(sub, 2, forkT));
         }
      }
      return List.copyOf(paths);
   }

   private static List<BranchPath> buildGroundArcs(ShahedDebrisTerrain terrain, Random rnd) {
      List<BranchPath> arcs = new ArrayList<>(18);
      for (int i = 0; i < 10; i++) {
         double ang = KillMeshHelper.TAU * i / 10.0 + (rnd.nextDouble() - 0.5) * 0.38;
         List<Vec3> pts = new ArrayList<>(7);
         double r = 0.0;
         double baseH = terrain != null ? terrain.floor(0.0, 0.0, 0.25, -0.25) : 0.0;
         if (baseH == Double.NEGATIVE_INFINITY) {
            baseH = 0.0;
         }
         pts.add(new Vec3(0.0, baseH + 0.05, 0.0));
         double curY = baseH;
         for (int s = 1; s <= 6; s++) {
            r += 0.40 + rnd.nextDouble() * 0.36;
            double a = ang + (rnd.nextDouble() - 0.5) * 0.48;
            double px = Math.cos(a) * r;
            double pz = Math.sin(a) * r;
            double f = terrain != null ? terrain.floor(px, pz, curY + 0.6, curY - 0.8) : Double.NEGATIVE_INFINITY;
            if (f != Double.NEGATIVE_INFINITY) {
               curY = f;
            }
            pts.add(new Vec3(px, curY + 0.04 + rnd.nextDouble() * 0.04, pz));
         }
         arcs.add(new BranchPath(pts, 1, 0.0));

         // Ground sub-branch
         if (i % 2 == 0) {
            Vec3 forkPt = pts.get(2);
            double subAng = ang + (rnd.nextBoolean() ? 0.65 : -0.65);
            List<Vec3> sub = new ArrayList<>(4);
            sub.add(forkPt);
            double sr = Math.hypot(forkPt.x, forkPt.z);
            double sy = forkPt.y - 0.04;
            for (int k = 1; k <= 3; k++) {
               sr += 0.34 + rnd.nextDouble() * 0.25;
               double px = Math.cos(subAng + (rnd.nextDouble() - 0.5) * 0.3) * sr;
               double pz = Math.sin(subAng + (rnd.nextDouble() - 0.5) * 0.3) * sr;
               double f = terrain != null ? terrain.floor(px, pz, sy + 0.5, sy - 0.6) : Double.NEGATIVE_INFINITY;
               if (f != Double.NEGATIVE_INFINITY) {
                  sy = f;
               }
               sub.add(new Vec3(px, sy + 0.04, pz));
            }
            arcs.add(new BranchPath(sub, 2, 0.0));
         }
      }
      return List.copyOf(arcs);
   }

   private static List<List<Vec3>> buildBodyArcs(double height, Random rnd) {
      List<List<Vec3>> list = new ArrayList<>(6);
      for (int i = 0; i < 6; i++) {
         List<Vec3> pts = new ArrayList<>(6);
         double a0 = KillMeshHelper.TAU * i / 6.0;
         double y0 = 0.15 + rnd.nextDouble() * height * 0.85;
         for (int s = 0; s < 6; s++) {
            double ang = a0 + s * 0.65 + (rnd.nextDouble() - 0.5) * 0.4;
            double r = 0.28 + rnd.nextDouble() * 0.34;
            double y = Math.clamp(y0 + (s - 2.5) * 0.22 + (rnd.nextDouble() - 0.5) * 0.18, 0.08, height + 0.3);
            pts.add(new Vec3(Math.cos(ang) * r, y, Math.sin(ang) * r));
         }
         list.add(pts);
      }
      return List.copyOf(list);
   }

   private static List<CloudPuff> buildCloudPuffs(double topY, Random rnd) {
      List<CloudPuff> puffs = new ArrayList<>(16);
      puffs.add(new CloudPuff(0.0, topY + 0.8, 0.0, 3.2, 0.0));
      puffs.add(new CloudPuff(0.4, topY + 2.1, -0.3, 2.6, 1.2));
      for (int i = 0; i < 14; i++) {
         double ang = KillMeshHelper.TAU * i / 14.0 + (rnd.nextDouble() - 0.5) * 0.35;
         double dist = (i < 8 ? 2.0 : 4.2) + rnd.nextDouble() * 2.2;
         double heightOff = i < 8 ? (rnd.nextDouble() - 0.25) * 1.4 : 1.0 + rnd.nextDouble() * 1.6;
         puffs.add(new CloudPuff(
            Math.cos(ang) * dist,
            topY + heightOff,
            Math.sin(ang) * dist,
            1.6 + rnd.nextDouble() * 1.3,
            rnd.nextDouble() * KillMeshHelper.TAU
         ));
      }
      return List.copyOf(puffs);
   }

   void submit(EffectRenderContext ctx, Vec3 camera, long nowNanos) {
      long elapsed = nowNanos - this.startedAtNanos;
      if (elapsed < 0L || elapsed >= this.mode.durationNanos) {
         return;
      }
      double t = (double) elapsed / this.mode.durationNanos;
      Vec3 rel = this.origin.subtract(camera);
      PoseStack matrices = ctx.poseStack();
      matrices.pushPose();
      try {
         matrices.translate(rel.x, rel.y, rel.z);
         if (this.mode == KillEffectMode.LIGHTNING) {
            this.submitLightning(ctx, t);
         }
      } finally {
         matrices.popPose();
      }
   }

   private void submitLightning(EffectRenderContext ctx, double t) {
      // Physical 3-stroke return lightning envelope: leader -> strike 1 -> dip -> restrike 2 -> flicker 3 -> ionized trail
      double strike1 = KillMeshHelper.smooth(0.0, 0.025, t) * (1.0 - KillMeshHelper.smooth(0.09, 0.15, t));
      double strike2 = KillMeshHelper.smooth(0.16, 0.185, t) * (1.0 - KillMeshHelper.smooth(0.25, 0.33, t)) * 0.90;
      double strike3 = KillMeshHelper.smooth(0.35, 0.37, t) * (1.0 - KillMeshHelper.smooth(0.41, 0.50, t)) * 0.62;
      double decay = (1.0 - KillMeshHelper.smooth(0.46, 0.90, t)) * 0.26 * (0.55 + 0.45 * Math.sin(t * 115.0));
      double intensity = Math.clamp(Math.max(Math.max(strike1, strike2), Math.max(strike3, decay)), 0.0, 1.0);
      if (intensity <= 0.01) {
         return;
      }

      double leaderGrow = KillMeshHelper.smooth(0.0, 0.032, t);
      double sec = t * (this.mode.durationNanos * 1.0E-9);
      double windX = Math.max(0.0, t - 0.14) * 1.15;
      double windZ = Math.max(0.0, t - 0.14) * 0.55;
      ctx.submitEnergyQuads((pose, out) -> {
         Matrix4f mat = pose.pose();
         for (BranchPath bp : this.treePaths) {
            List<Vec3> path = bp.pts();
            int tier = bp.tier();
            double baseR = tier == 0 ? 0.115 : (tier == 1 ? 0.044 : 0.020);
            int n = path.size();
            for (int i = 0; i < n - 1; i++) {
               double frac = (double) i / (n - 1);
               if (tier == 0 && 1.0 - frac > leaderGrow) {
                  continue;
               }
               if (tier > 0 && t < 0.025 + (1.0 - bp.forkT()) * 0.02) {
                  continue;
               }
               double drift = tier == 0 ? frac * 0.65 : 0.35;
               Vec3 a = path.get(i).add(windX * drift, 0.0, windZ * drift);
               Vec3 b = path.get(i + 1).add(windX * drift, 0.0, windZ * drift);
               double taper = tier == 0 ? (0.90 + 0.20 * (1.0 - frac)) : (1.0 - frac * 0.68);
               double fadeTier = tier == 2 ? 0.72 : 1.0;
               int coronaCol = KillMeshHelper.mixRgb(this.rgb, 0x7A4CFF, KillMeshHelper.smooth(0.32, 0.85, t));
               // Wide outer blue-violet corona
               KillMeshHelper.emitTube(mat, out, a, b, baseR * 2.9 * taper, baseR * 2.6 * taper, 6, coronaCol, intensity * 0.36 * fadeTier, false, 1.0);
               // Mid ionized electric channel
               KillMeshHelper.emitTube(mat, out, a, b, baseR * 1.6 * taper, baseR * 1.45 * taper, 6, KillMeshHelper.mixRgb(coronaCol, 0xFFFFFF, 0.48), intensity * 0.64 * fadeTier, false, 1.0);
               // White-hot plasma core
               KillMeshHelper.emitTube(mat, out, a, b, baseR * 0.85 * taper, baseR * 0.75 * taper, 6, 0xFFFFFF, intensity * 0.98 * fadeTier, false, 1.0);
            }
         }

         // Internal cloud sheet-lightning veins during primary return strokes
         if (t < 0.35 && this.cloudPuffs.size() > 4) {
            double flash = Math.max(strike1, strike2);
            if (flash > 0.15) {
               for (int c = 1; c < Math.min(8, this.cloudPuffs.size()); c++) {
                  CloudPuff pA = this.cloudPuffs.get(c);
                  CloudPuff pB = this.cloudPuffs.get((c + 2) % Math.min(8, this.cloudPuffs.size()));
                  KillMeshHelper.emitBeam(
                     mat, out,
                     pA.ox(), pA.oy(), pA.oz(),
                     pB.ox(), pB.oy(), pB.oz(),
                     0.055, KillMeshHelper.argb(KillMeshHelper.mixRgb(this.rgb, 0xFFFFFF, 0.65), flash * 0.72)
                  );
               }
            }
         }

         // Terrain-hugging branching Lichtenberg ground arcs
         double groundProg = KillMeshHelper.smooth(0.025, 0.22, t);
         for (BranchPath arc : this.groundArcs) {
            List<Vec3> pts = arc.pts();
            int maxSeg = Math.max(1, (int) Math.ceil((pts.size() - 1) * groundProg));
            double w = arc.tier() == 1 ? 0.038 : 0.020;
            for (int i = 0; i < maxSeg; i++) {
               double fade = (1.0 - i / (double) (pts.size() - 1)) * intensity * (arc.tier() == 1 ? 1.0 : 0.75);
               KillMeshHelper.emitTube(mat, out, pts.get(i), pts.get(i + 1), w * 1.8, w * 1.3, 5, this.rgb, fade * 0.55, false, 1.0);
               KillMeshHelper.emitTube(mat, out, pts.get(i), pts.get(i + 1), w * 0.55, w * 0.38, 5, 0xFFFFFF, fade * 0.96, false, 1.0);
            }
         }

         // Crackling residual electrocution filaments around victim body
         if (t < 0.42) {
            double bodyFade = (1.0 - KillMeshHelper.smooth(0.18, 0.42, t)) * intensity;
            for (int aIdx = 0; aIdx < this.bodyArcs.size(); aIdx++) {
               if (((int) (t * 45.0) + aIdx) % 3 == 2) {
                  continue;
               }
               List<Vec3> arc = this.bodyArcs.get(aIdx);
               for (int i = 0; i < arc.size() - 1; i++) {
                  KillMeshHelper.emitBeam(mat, out, arc.get(i).x, arc.get(i).y, arc.get(i).z, arc.get(i + 1).x, arc.get(i + 1).y, arc.get(i + 1).z, 0.018, KillMeshHelper.argb(0xE8F7FF, bodyFade * 0.92));
               }
            }
         }

         // Brief intense plasma flash core at ground impact point
         if (t < 0.26) {
            double flash = (1.0 - t / 0.26) * intensity;
            KillMeshHelper.emitShadedSphere(mat, out, 0.0, this.height * 0.42, 0.0, 0.38 + (1.0 - flash) * 0.75, 8, 12, 0xEFF8FF, flash * 0.80, false, 1.0, 0.0, 1.0);
         }
      });

      // Volumetric overhead thundercloud cluster lit from underneath by lightning strikes
      if (t < 0.62) {
         double cloudAlpha = (1.0 - KillMeshHelper.smooth(0.32, 0.62, t)) * 0.78;
         if (cloudAlpha > 0.01) {
            int cloudRgb = KillMeshHelper.mixRgb(0x232A36, KillMeshHelper.mixRgb(this.rgb, 0xFFFFFF, 0.58), intensity * 0.90);
            ctx.submitTranslucentQuads((pose, vc) -> {
               Matrix4f mat = pose.pose();
               for (CloudPuff puff : this.cloudPuffs) {
                  KillMeshHelper.emitShadedSphere(
                     mat, vc,
                     puff.ox() + Math.sin(sec * 0.6 + puff.phase()) * 0.12, puff.oy(), puff.oz(),
                     puff.r(), 6, 10,
                     cloudRgb, cloudAlpha * 0.80,
                     true, 4.0, 0.08, 0.85
                  );
               }
            });
         }
      }
   }
}
