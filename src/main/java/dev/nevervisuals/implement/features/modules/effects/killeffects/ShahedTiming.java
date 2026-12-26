package dev.nevervisuals.implement.features.modules.effects.killeffects;

final class ShahedTiming {
   static final double IMPACT = 1.9;
   static final double FIRE_END = 4.2;
   static final double END = 10.9;
   static final double AFTERMATH = 9.0;
   static final long IMPACT_NANOS = 1_900_000_000L;
   static final long END_NANOS = 10_900_000_000L;
   static final double SCORCH_RADIUS = 2.8;
   static final double CRATER_RADIUS = 1.45;
   private static final double PROP_SPEED = 150.0;
   private static final double PROP_BRAKE = 1.8;

   private ShahedTiming() {
   }

   static double smooth(double edge0, double edge1, double x) {
      double t = Math.clamp((x - edge0) / (edge1 - edge0), 0.0, 1.0);
      return t * t * (3.0 - 2.0 * t);
   }

   static double appear(double t) {
      return smooth(0.0, 0.35, t);
   }

   static double propAngle(double t) {
      if (t <= IMPACT) {
         return PROP_SPEED * t;
      }
      return 285.0 - PROP_SPEED * Math.expm1(-PROP_BRAKE * (t - IMPACT)) / PROP_BRAKE;
   }

   static double propBlur(double t) {
      double rate = PROP_SPEED * Math.exp(-PROP_BRAKE * Math.max(0.0, t - IMPACT));
      return Math.min(Math.PI, rate * 1.5 / 60.0);
   }

   static double smokeFade(double t) {
      return 1.0 - smooth(7.8, AFTERMATH, t);
   }

   static GroundState ground(double t) {
      double fade = 1.0 - smooth(7.8, AFTERMATH, t);
      double glow = 0.9 * Math.exp(-t / 0.07) + 0.3 * Math.exp(-t / 0.6) + 0.08 * (1.0 - smooth(1.0, AFTERMATH, t));
      return new GroundState(smooth(0.0, 0.12, t) * fade, smooth(0.0, 0.08, t) * fade, smooth(0.25, 1.1, t), glow);
   }

   record GroundState(double scorch, double crater, double debris, double glow) {
   }
}
