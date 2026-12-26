package dev.nevervisuals.implement.features.modules.effects.killeffects;

import net.minecraft.world.phys.Vec3;

record ShahedPaint(double dust, double seams, double soot) {
   static ShahedPaint sample(Vec3 center, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int material, int piece) {
      double dust = 0.9 + 0.2 * noise3(center.x * 5.0 + 3.0, center.y * 5.0 + 3.0, center.z * 5.0 + 3.0);
      double minX = Math.min(Math.min(a.x, b.x), Math.min(c.x, d.x));
      double maxX = Math.max(Math.max(a.x, b.x), Math.max(c.x, d.x));
      double minZ = Math.min(Math.min(a.z, b.z), Math.min(c.z, d.z));
      double maxZ = Math.max(Math.max(a.z, b.z), Math.max(c.z, d.z));
      double seams = 0.0;
      if (material <= 1 || material >= 4) {
         seams = Math.max(
            Math.max(band(minX, maxX, 1.27, 0.004), band(minX, maxX, 0.55, 0.003)),
            Math.max(band(minX, maxX, -0.35, 0.003), band(minX, maxX, -1.1, 0.004))
         );
         if (center.y > 0.12) {
            if (Math.abs(center.z) < 0.1) {
               seams = Math.max(seams, Math.max(band(minX, maxX, -0.02, 0.003), band(minX, maxX, 0.42, 0.003)));
            }
            if (Math.abs(center.x - 0.2) < 0.22) {
               seams = Math.max(seams, Math.max(band(minZ, maxZ, -0.1, 0.003), band(minZ, maxZ, 0.1, 0.003)));
            }
         }
      } else if (material == 2) {
         double az = Math.abs(center.z);
         double azMin = Math.min(Math.abs(minZ), Math.abs(maxZ));
         double azMax = Math.max(Math.abs(minZ), Math.abs(maxZ));
         seams = band(azMin, azMax, 0.32, 0.003) * 0.6;
         if (az > 0.42 && az < 1.13) {
            seams = Math.max(seams, band(minX, maxX, -1.27, 0.003));
         }
         if (center.x < -1.27) {
            seams = Math.max(seams, Math.max(band(azMin, azMax, 0.42, 0.003), band(azMin, azMax, 1.13, 0.003)));
         }
      }
      double shift = piece * 1.7;
      double soot = piece == 0 ? 0.0 : ShahedTiming.smooth(0.35, 0.75, fbm3(center.x * 7.0 + shift, center.y * 7.0 + shift, center.z * 7.0 + shift));
      return new ShahedPaint(dust, seams, soot);
   }

   int color(
      int material,
      int piece,
      Vec3 localPos,
      Vec3 normal,
      Vec3 viewDir,
      Vec3 sunDir,
      boolean lightScheme,
      double light,
      int alpha,
      double burnAge,
      double burnSeed,
      double edge
   ) {
      boolean flipped = normal.dot(viewDir) < 0.0;
      if (flipped) {
         normal = normal.scale(-1.0);
      }
      boolean shard = piece >= 4;
      double tone = material == 1 ? (lightScheme ? 0.96 : 1.12) : (material == 3 ? 0.96 : 1.0);
      double ndl = Math.max(0.0, normal.dot(sunDir));
      double hemi = 0.55 + 0.45 * normal.y;
      double diff = (0.4 * hemi + 0.8 * ndl) * light;
      double ndh = Math.max(0.0, normal.dot(sunDir.add(viewDir).normalize()));
      double spec = Math.pow(ndh, 20.0) * (lightScheme ? 0.22 : 0.1) * (shard ? 2.0 : 1.0);
      double fresnel = Math.pow(1.0 - Math.clamp(normal.dot(viewDir), 0.0, 1.0), 3.0) * 0.04;
      double add = (spec + fresnel) * light;
      double r = this.channel(lightScheme, shard ? 0.07 : 0.05, shard ? 0.2 : 0.55, tone) * diff + add;
      double g = this.channel(lightScheme, shard ? 0.07 : 0.053, shard ? 0.2 : 0.57, tone) * diff + add;
      double b = this.channel(lightScheme, shard ? 0.075 : 0.057, shard ? 0.21 : 0.57, tone) * diff + add;

      if (burnAge >= 0.0 && piece > 0) {
         double decay = Math.exp(-burnAge / (1.0 + 0.7 * hash11(piece * 3.7 + burnSeed)));
         double sootMul = (1.0 - 0.75 * Math.min(1.0, burnAge * 5.0) * (0.45 + 0.55 * this.soot)) * (flipped ? 0.4 : 1.0);
         double hot = Math.exp(-edge / 0.045) * decay;
         double flicker = 0.7 + 0.3 * noise2(burnAge * 11.0, (localPos.x + localPos.z) * 12.0);
         double cutGlow = 1.8 * flicker * hot;
         double coreGlow = Math.pow(hot, 4.0) * decay;
         double sOff = burnSeed * 9.0;
         double ember = ShahedTiming.smooth(0.72, 0.9, noise3(localPos.x * 14.0 + sOff, localPos.y * 14.0 + sOff, localPos.z * 14.0 + sOff))
            * decay * decay * 0.8 * flicker;
         r = r * sootMul + cutGlow + coreGlow + ember;
         g = g * sootMul + 0.33 * cutGlow + 0.78 * coreGlow + 0.3 * ember;
         b = b * sootMul + 0.06 * cutGlow + 0.45 * coreGlow + 0.05 * ember;
      }
      return (alpha << 24) | ShahedVisual.rgb(r, g, b);
   }

   private double channel(boolean lightScheme, double darkVal, double lightVal, double tone) {
      double base = (lightScheme ? lightVal : darkVal) * tone * this.dust;
      return mix(base, lightScheme ? base * 0.55 : base + 0.03, this.seams);
   }

   private static double band(double min, double max, double pos, double hw) {
      if (max - min < 1.0E-8) {
         return Math.abs(min - pos) <= hw ? 1.0 : 0.0;
      }
      return Math.max(0.0, Math.min(max, pos + hw) - Math.max(min, pos - hw)) / (max - min);
   }

   private static double fract(double v) {
      return v - Math.floor(v);
   }

   static double mix(double a, double b, double t) {
      return a + (b - a) * t;
   }

   private static double fade(double v) {
      double f = fract(v);
      return f * f * (3.0 - 2.0 * f);
   }

   private static double hash11(double p) {
      p = fract(p * 0.1031);
      p *= p + 33.33;
      return fract(p * (p + p));
   }

   static double hash21(double x, double y) {
      x = fract(x * 0.1031);
      y = fract(y * 0.1031);
      double d = x * (y + 33.33) + y * (x + 33.33) + x * (x + 33.33);
      return fract((x + y + 2.0 * d) * (x + d));
   }

   private static double hash31(double x, double y, double z) {
      x = fract(x * 0.1031);
      y = fract(y * 0.1031);
      z = fract(z * 0.1031);
      double d = x * (z + 31.32) + y * (y + 31.32) + z * (x + 31.32);
      return fract((x + y + 2.0 * d) * (z + d));
   }

   static double noise2(double x, double y) {
      double ix = Math.floor(x);
      double iy = Math.floor(y);
      double ux = fade(x);
      double uy = fade(y);
      return mix(
         mix(hash21(ix, iy), hash21(ix + 1.0, iy), ux),
         mix(hash21(ix, iy + 1.0), hash21(ix + 1.0, iy + 1.0), ux),
         uy
      );
   }

   private static double noise3(double x, double y, double z) {
      double ix = Math.floor(x);
      double iy = Math.floor(y);
      double iz = Math.floor(z);
      double ux = fade(x);
      double uy = fade(y);
      double uz = fade(z);
      double a = mix(mix(hash31(ix, iy, iz), hash31(ix + 1.0, iy, iz), ux), mix(hash31(ix, iy + 1.0, iz), hash31(ix + 1.0, iy + 1.0, iz), ux), uy);
      double b = mix(mix(hash31(ix, iy, iz + 1.0), hash31(ix + 1.0, iy, iz + 1.0), ux), mix(hash31(ix, iy + 1.0, iz + 1.0), hash31(ix + 1.0, iy + 1.0, iz + 1.0), ux), uy);
      return mix(a, b, uz);
   }

   private static double fbm3(double x, double y, double z) {
      double sum = 0.0;
      for (double amp = 0.5; amp >= 0.125; amp *= 0.5) {
         sum += amp * noise3(x, y, z);
         x = x * 2.07 + 11.3;
         y = y * 2.07 + 11.3;
         z = z * 2.07 + 11.3;
      }
      return sum / 0.875;
   }
}
