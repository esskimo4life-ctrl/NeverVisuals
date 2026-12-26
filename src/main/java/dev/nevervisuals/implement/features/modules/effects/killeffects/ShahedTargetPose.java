package dev.nevervisuals.implement.features.modules.effects.killeffects;

import net.minecraft.world.phys.Vec3;

record ShahedTargetPose(Vec3 feet, float bodyYaw, float headYaw, float headPitch, float stride, float walkAmount) {
   private static final double STEP_DISTANCE = 0.65;
   private static final double WALK_START = 0.2;
   private static final double WALK_LENGTH = 1.1;
   private static final double ACCEL = 0.25;
   private static final double BRAKE = 0.32;

   static boolean visible(long elapsedNanos) {
      return elapsedNanos >= 0L && elapsedNanos < ShahedTiming.IMPACT_NANOS;
   }

   static ShahedTargetPose sample(
      long elapsedNanos,
      Vec3 dronePos,
      Vec3 initialFeet,
      Vec3 retreatDir,
      float eyeHeight,
      double approachYaw,
      float baseBodyYaw,
      float baseHeadYaw,
      float baseHeadPitch,
      float baseStride
   ) {
      double t = elapsedNanos * 1.0E-9;
      Gait gait = gait(t);
      double retreatDist = STEP_DISTANCE * (ShahedTiming.smooth(0.0, 0.42, gait.advance) - ShahedTiming.smooth(0.48, 1.0, gait.advance));
      Vec3 feet = initialFeet.scale(1.0 - gait.advance).add(retreatDir.scale(retreatDist));
      Vec3 toDrone = dronePos.subtract(feet).subtract(0.0, eyeHeight, 0.0);
      double horiz = Math.hypot(toDrone.x, toDrone.z);
      double lookYaw = yawOf(toDrone, approachYaw);
      double lookPitch = Math.clamp(Math.toDegrees(Math.atan2(-toDrone.y, horiz)), -85.0, 85.0);
      double targetYaw = baseBodyYaw + wrap(approachYaw - baseBodyYaw) + wrap(lookYaw - approachYaw);
      double headTurn = ShahedTiming.smooth(0.0, 0.35, t);
      double bodyYaw = lerp(baseBodyYaw, targetYaw, ShahedTiming.smooth(0.04, 0.6, t));
      double headAbsYaw = lerp(baseBodyYaw + baseHeadYaw, targetYaw, headTurn);
      double headPitch = lerp(baseHeadPitch, lookPitch, headTurn);
      return new ShahedTargetPose(
         feet,
         (float) bodyYaw,
         (float) Math.clamp(headAbsYaw - bodyYaw, -85.0, 85.0),
         (float) headPitch,
         baseStride + (float) (4.0 * Math.PI * gait.advance / 0.6662),
         (float) (0.65 * gait.weight)
      );
   }

   static double yawOf(Vec3 v, double fallback) {
      return Math.hypot(v.x, v.z) < 1.0E-4 ? fallback : Math.toDegrees(Math.atan2(-v.x, v.z));
   }

   private static double lerp(double a, double b, double t) {
      return a + t * (b - a);
   }

   private static double wrap(double deg) {
      return deg - 360.0 * Math.floor((deg + 180.0) / 360.0);
   }

   static Gait gait(double t) {
      double u = t - WALK_START;
      if (u <= 0.0) {
         return new Gait(0.0, 0.0);
      }
      if (u >= WALK_LENGTH) {
         return new Gait(1.0, 0.0);
      }
      double brakeStart = WALK_LENGTH - BRAKE;
      double eff = WALK_LENGTH - 0.5 * (ACCEL + BRAKE);
      if (u < ACCEL) {
         return new Gait(u * u / (2.0 * ACCEL * eff), u / ACCEL);
      }
      if (u <= brakeStart) {
         return new Gait((u - 0.5 * ACCEL) / eff, 1.0);
      }
      double rem = WALK_LENGTH - u;
      return new Gait(1.0 - rem * rem / (2.0 * BRAKE * eff), rem / BRAKE);
   }

   record Gait(double advance, double weight) {
   }
}
