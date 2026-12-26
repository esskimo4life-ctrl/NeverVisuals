package dev.nevervisuals.implement.features.modules.effects.killeffects;

import net.minecraft.world.phys.Vec3;

record ShahedGroundPaint(
   Vec3 position,
   double soot,
   double blanket,
   double soil,
   double inside,
   double rim,
   double shade,
   double wallScale,
   double charred,
   double clod,
   double clodLight,
   double scorchEmber,
   double craterEmber,
   double distanceSquared
) {
   static ShahedGroundPaint sample(Vec3 pos, Vec3 light, double seed) {
      double x = pos.x;
      double z = pos.z;
      double r = Math.hypot(x, z);
      double nx = x / Math.max(r, 1.0E-4);
      double nz = z / Math.max(r, 1.0E-4);

      double scorchR = r / ShahedTiming.SCORCH_RADIUS + (fbm(x * 1.3, z * 1.3, seed * 7.0) - 0.5) * 0.6;
      double streak = ShahedPaint.noise2(Math.atan2(z, x) * 4.0, seed * 11.0) * (1.0 - ShahedTiming.smooth(0.6, 1.4, scorchR));
      double soot = Math.max(1.0 - ShahedTiming.smooth(0.5, 1.0, scorchR), streak * 0.5 * (1.0 - ShahedTiming.smooth(0.9, 1.4, scorchR)));

      double craterEdge = ShahedTiming.CRATER_RADIUS * (0.85 + 0.3 * fbm(nx * 1.8, nz * 1.8, seed * 13.0));
      double cr = r / craterEdge;
      double soilNoise = fbm(x * 7.0, z * 7.0, seed * 3.0);
      double ejectaReach = 1.4 + 1.1 * fbm(nx * 3.0, nz * 3.0, seed * 21.0);
      double blanket = (1.0 - ShahedTiming.smooth(ejectaReach * 0.55, ejectaReach, cr))
         * ShahedTiming.smooth(0.35, 0.6, fbm(x * 3.5, z * 3.5, seed * 17.0) + 0.25 * (1.0 - cr / ejectaReach));

      double rimU = (cr - 1.05) / 0.22;
      double dhdr = (cr < 1.0 ? cr / craterEdge : 0.0) - (2.0 * rimU / 0.22 * (0.13 * Math.exp(-rimU * rimU))) / craterEdge;
      Vec3 normal = new Vec3(-dhdr * nx, 1.0, -dhdr * nz).normalize();
      double shade = (0.45 * (0.55 + 0.45 * normal.y) + 0.8 * Math.max(0.0, normal.dot(light))) / (0.45 + 0.8 * Math.max(0.0, light.y));
      double inside = 1.0 - ShahedTiming.smooth(0.95, 1.02, cr);
      double rim = (1.0 - ShahedTiming.smooth(1.0, 1.35, cr)) * (1.0 - inside);
      double charred = 1.0 - ShahedTiming.smooth(0.1, 0.8, cr + (soilNoise - 0.5) * 0.4);

      double cellSize = 0.3;
      double gx = Math.floor(x / cellSize);
      double gz = Math.floor(z / cellSize);
      double lx = light.x + 1.0E-4;
      double lz = light.z + 1.0E-4;
      double lLen = Math.hypot(lx, lz);
      double clod = 0.0;
      double clodLight = 0.0;
      for (int dz = -1; dz <= 1; dz++) {
         for (int dx = -1; dx <= 1; dx++) {
            double cx = gx + dx;
            double cz = gz + dz;
            double px = (cx + 0.2 + 0.6 * ShahedPaint.hash21(cx + 37.0 * seed, cz + 37.0 * seed)) * cellSize;
            double pz = (cz + 0.2 + 0.6 * ShahedPaint.hash21(cx * 1.7 + 11.0 * seed, cz * 1.7 + 11.0 * seed)) * cellSize;
            double pr = Math.hypot(px, pz) / ShahedTiming.CRATER_RADIUS;
            double prob = ShahedTiming.smooth(0.9, 1.15, pr) * (1.0 - ShahedTiming.smooth(1.5, 3.2, pr)) * 0.7;
            if (ShahedPaint.hash21(cx * 2.3 + 5.0 * seed, cz * 2.3 + 5.0 * seed) > prob) {
               continue;
            }
            double rad = ShahedPaint.mix(0.035, 0.085, ShahedPaint.hash21(cx * 3.1 + seed, cz * 3.1 + seed))
               * ShahedPaint.mix(1.0, 0.6, ShahedTiming.smooth(1.2, 3.0, pr));
            double ux = (x - px) / rad;
            double uz = (z - pz) / rad;
            double w = 1.0 - ShahedTiming.smooth(0.7, 1.0, Math.hypot(ux, uz));
            if (w > clod) {
               clod = w;
               clodLight = Math.clamp((ux * lx + uz * lz) / lLen, -1.0, 1.0);
            }
         }
      }

      double scorchEmber = ShahedTiming.smooth(0.74, 0.86, ShahedPaint.noise2(x * 5.5 + seed * 13.0, z * 5.5 + seed * 13.0))
         * (1.0 - ShahedTiming.smooth(0.15, 0.7, scorchR))
         * (1.0 - 0.8 * inside);
      double craterEmber = ShahedTiming.smooth(0.8, 0.9, ShahedPaint.noise2(x * 9.0 + seed * 5.0, z * 9.0 + seed * 5.0))
         * charred * inside * 0.6;
      return new ShahedGroundPaint(
         pos,
         soot,
         blanket,
         0.75 + 0.5 * soilNoise,
         inside,
         rim,
         shade,
         ShahedPaint.mix(0.5, 1.0, ShahedTiming.smooth(0.0, 0.95, cr)),
         charred,
         clod,
         clodLight,
         scorchEmber,
         craterEmber,
         r * r
      );
   }

   int color(Frame frame, double ambient) {
      ShahedTiming.GroundState g = frame.time;
      double cClod = this.clod * g.debris() * g.crater();
      double cRim = this.rim * g.crater() * 0.8;
      double cIn = this.inside * g.crater() * 0.75;
      double cBlanket = this.blanket * g.debris() * g.crater() * 0.85;
      double wRim = cRim * (1.0 - cClod);
      double wIn = cIn * (1.0 - cRim) * (1.0 - cClod);
      double wBlanket = cBlanket * (1.0 - cIn) * (1.0 - cRim) * (1.0 - cClod);
      double wSoot = this.soot * g.scorch() * 0.72 * (1.0 - cBlanket) * (1.0 - cIn) * (1.0 - cRim) * (1.0 - cClod);

      double soilLit = this.soil
         * (cClod * 0.8 * (0.75 + 0.45 * this.clodLight)
            + wRim * this.shade
            + wBlanket * 0.9
            + wIn * this.shade * this.wallScale * 0.62 * (1.0 - this.charred))
         * ambient;
      double charLit = wIn * this.shade * this.wallScale * this.charred * ambient;
      double ember = (this.scorchEmber * frame.scorchHeat + this.craterEmber * frame.craterHeat)
         * g.crater()
         * (0.7 + 0.3 * ShahedPaint.noise2(frame.tau * 7.0, this.position.x * 3.0 + this.position.z * 2.0))
         * 1.6;
      double glow = Math.exp(-this.distanceSquared / frame.glowWidth) * g.glow() * 0.55;
      double cover = cClod + wRim + wIn + wBlanket + wSoot;
      double alpha = cover + (1.0 - cover) * Math.clamp(ember + glow, 0.0, 1.0);
      if (alpha <= 0.0) {
         return 0;
      }
      double r = (0.36 * soilLit + 0.03 * charLit + 0.025 * wSoot + ember + glow) / alpha;
      double gr = (0.27 * soilLit + 0.027 * charLit + 0.021 * wSoot + 0.36 * ember + 0.52 * glow) / alpha;
      double b = (0.19 * soilLit + 0.025 * charLit + 0.018 * wSoot + 0.08 * ember + 0.2 * glow) / alpha;
      return (ShahedVisual.channel(alpha) << 24) | ShahedVisual.rgb(r, gr, b);
   }

   private static double fbm(double x, double z, double seed) {
      x += seed;
      z += seed;
      double sum = 0.0;
      for (double amp = 0.5; amp >= 0.0625; amp *= 0.5) {
         sum += amp * ShahedPaint.noise2(x, z);
         x = x * 2.03 + 17.1;
         z = z * 2.03 + 17.1;
      }
      return sum / 0.9375;
   }

   record Frame(double tau, ShahedTiming.GroundState time, double scorchHeat, double craterHeat, double glowWidth) {
      Frame(double tau) {
         this(
            tau,
            ShahedTiming.ground(tau),
            (0.25 + 0.75 * Math.exp(-tau / 1.3)) * Math.exp(-tau / 6.0),
            (0.3 + 0.7 * Math.exp(-tau / 1.2)) * Math.exp(-tau / 5.0),
            7.0 + 7.0 * Math.exp(-tau / 0.08)
         );
      }
   }
}
