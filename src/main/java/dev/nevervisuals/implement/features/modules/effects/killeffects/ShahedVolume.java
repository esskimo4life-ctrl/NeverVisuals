package dev.nevervisuals.implement.features.modules.effects.killeffects;

import java.util.List;
import net.minecraft.world.phys.Vec3;

final class ShahedVolume {
   private static final float END = 2.2999997F;

   private final Vec3 ground;
   private final double seed;
   private final double ambient;
   private final boolean grounded;
   private final Vec3 wind;
   private final List<Vec3> jetVelocities;

   ShahedVolume(Vec3 ground, double seed, double ambient, boolean grounded, Vec3 wind, List<Vec3> jetVelocities) {
      this.ground = ground;
      this.seed = seed;
      this.ambient = ambient;
      this.grounded = grounded;
      this.wind = wind;
      this.jetVelocities = List.copyOf(jetVelocities);
   }

   static double surgeFrontRadius(double t) {
      return t < 0.0 ? 0.0 : 7.5F * rise((float) t, 0.28F);
   }

   static double surgeWidth(double t) {
      return 0.3F + 0.6F * (float) t;
   }

   private static float surgeHeight(float t) {
      return 0.25F + 0.75F * (1.0F - exp(-2.0F * t));
   }

   private static float surgeDensity(float t) {
      return t < 0.0F ? 0.0F : 1.8F * smooth(0.01F, 0.06F, t) * exp(-t / 0.8F) * tail(t, 0.6F);
   }

   private static float exp(float x) {
      return (float) Math.exp(x);
   }

   private static float rise(float t, float tau) {
      return 1.0F - exp(-t / tau);
   }

   private static float tail(float t, float len) {
      return 1.0F - smooth(END - len, END, t);
   }

   private static float smooth(float a, float b, float x) {
      float t = Math.max(0.0F, Math.min(1.0F, (x - a) / (b - a)));
      return t * t * (3.0F - 2.0F * t);
   }

   static double noise3(double x, double y, double z) {
      return ShahedNoiseAtlas.sample(x, y, z, 0);
   }

   static double worley(double x, double y, double z) {
      return ShahedNoiseAtlas.sample(x, y, z, 1);
   }

   FireParameters fireParameters(Vec3 camera, double t) {
      float ft = (float) t;
      float dist = (float) camera.distanceTo(this.ground);
      float horizDist = (float) Math.hypot(camera.x - this.ground.x, camera.z - this.ground.z);

      float domeR = ft < 0.0F ? 0.0F : Math.min(3.0F * rise(ft, 0.055F) + 0.45F * ft, Math.max(0.9F, dist * 0.5F));
      float puffR = Math.min(0.8F + 1.3F * (1.0F - exp(-ft * 2.0F)), domeR * 0.8F);
      Vec3 domeC = this.ground.add(0.0, domeR * 0.35F + 0.12F * ft, 0.0);
      Vec3 puffC = this.ground.add(this.wind.scale(ft)).add(0.0, domeR * 0.5F + 3.0F * rise(ft, 0.6F) + 0.45F * ft, 0.0);
      float domeDens = ft < 0.0F ? 0.0F : 3.6F * smooth(0.0F, 0.015F, ft) * exp(-ft / 0.95F) * tail(ft, 0.8F);
      float puffDens = 4.0F * smooth(0.03F, 0.2F, ft) * (1.0F - 0.45F * smooth(0.9F, 1.9F, ft)) * tail(ft, 0.9F);
      float surgeF = this.grounded ? Math.min((float) surgeFrontRadius(ft), Math.max(3.0F, horizDist * 0.85F)) : 0.0F;
      float surgeH = surgeHeight(ft);
      float surgeW = (float) surgeWidth(ft);
      float jetDens = this.grounded && ft >= 0.0F ? 6.0F * smooth(0.0F, 0.02F, ft) * (1.0F - smooth(0.25F, 0.95F, ft)) : 0.0F;
      float jetTravel = ft < 0.0F ? 0.0F : rise(ft, 0.1F);
      float gravDrop = 4.9F * ft * ft;

      Vec3[] jetTips = new Vec3[this.jetVelocities.size()];
      double[] jetThickness = new double[this.jetVelocities.size()];
      double maxJetY = this.ground.y;
      double maxJetHoriz = 0.0;
      for (int i = 0; i < this.jetVelocities.size(); i++) {
         Vec3 v = this.jetVelocities.get(i);
         Vec3 p = this.ground.add(v.scale(jetTravel));
         Vec3 tip = new Vec3(p.x, Math.max(this.ground.y + 0.10000000149011612, p.y - gravDrop), p.z);
         jetTips[i] = tip;
         jetThickness[i] = 0.7F + 0.1F * ((float) v.length() - 5.5F);
         if (tip.y > maxJetY) {
            maxJetY = tip.y;
         }
         double h = Math.hypot(tip.x - this.ground.x, tip.z - this.ground.z);
         if (h > maxJetHoriz) {
            maxJetHoriz = h;
         }
      }

      double topY = Math.max(Math.max(domeC.y + domeR * 1.2F, puffC.y + puffR * 1.4F), maxJetY + 0.800000011920929);
      double botY = this.ground.y - 0.30000001192092896;
      double halfH = (topY - botY) * 0.5;
      double horizR = Math.max(Math.max(domeR * 1.35F, Math.hypot(puffC.x - this.ground.x, puffC.z - this.ground.z) + puffR * 1.4F), maxJetHoriz + 0.800000011920929);
      Vec3 boundCenter = new Vec3(this.ground.x, (topY + botY) * 0.5, this.ground.z);
      double boundRadius = Math.sqrt(halfH * halfH + horizR * horizR);
      float col = this.grounded ? 1.4F * smooth(0.6F, 1.2F, ft) * tail(ft, 0.7F) : 0.0F;

      return new FireParameters(
         this.ground,
         domeC,
         domeR,
         domeDens,
         ft < 0.0F ? 0.0 : exp(-ft / 0.28F),
         ft < 0.0F ? 0.0 : exp(-ft / 0.03F),
         puffC,
         puffR,
         puffDens,
         smooth(0.0F, 0.03F, ft) * exp(-ft / 0.6F),
         surgeF,
         surgeH,
         this.grounded ? surgeDensity(ft) : 0.0,
         surgeW,
         this.grounded ? surgeF + 2.5F * surgeW : 0.0,
         jetTips,
         jetDens,
         col,
         smooth(1.0F, END, ft),
         this.wind,
         this.seed,
         this.ambient,
         this.grounded,
         jetThickness,
         0.18F + 0.3F * ft,
         0.4F + 0.6F * ft,
         boundCenter,
         boundRadius
      );
   }

   double surgeDensity(Vec3 p, double t) {
      if (!this.grounded || t < 0.0 || t >= 2.299999713897705) {
         return 0.0;
      }
      double dy = p.y - this.ground.y;
      double h = surgeHeight((float) t);
      if (dy < -0.05 || dy >= h * 3.5) {
         return 0.0;
      }
      double radialOff = (Math.hypot(p.x - this.ground.x, p.z - this.ground.z) - surgeFrontRadius(t)) / surgeWidth(t);
      if (radialOff >= 2.5) {
         return 0.0;
      }
      double nx = p.x * 0.16 + this.seed * 0.7;
      double nz = p.z * 0.16 + this.seed * 0.7;
      double ny = dy * 0.3 - t * 0.12 + this.seed * 0.7;
      double n = noise3(nx, nz, ny) + (worley(nx, nz, ny) - 0.5) * 0.6;
      double frontEnv = Math.exp(-radialOff * radialOff) + 0.25 * (1.0 - ShahedTiming.smooth(-1.0, 0.0, radialOff));
      return surgeDensity((float) t) * frontEnv * Math.exp(-Math.max(dy, 0.0) / (h * (0.5 + n))) * ShahedTiming.smooth(0.4, 0.8, n + frontEnv * 0.1);
   }

   record FireParameters(
      Vec3 crater,
      Vec3 domeCenter,
      double domeRadius,
      double domeDensity,
      double domeFire,
      double domeFlash,
      Vec3 puffCenter,
      double puffRadius,
      double puffDensity,
      double puffFire,
      double surgeFront,
      double surgeHeight,
      double surgeDensity,
      double surgeWidth,
      double surgeBoundRadius,
      Vec3[] jetTips,
      double jetDensity,
      double column,
      double erode,
      Vec3 wind,
      double seed,
      double ambient,
      boolean grounded,
      double[] jetThickness,
      double jetRootRadius,
      double jetEndRadius,
      Vec3 boundCenter,
      double boundRadius
   ) {
   }
}
