package dev.nevervisuals.implement.features.modules.effects.killeffects;

import net.minecraft.world.phys.Vec3;

final class ShahedFlight {
   static final double NOSE_OFFSET = 1.72;
   private static final int SEGMENTS = 256;
   private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
   private static final long FRAME_STEP_NANOS = 30_000_000L;

   private final Vec3 start;
   private final Vec3 climb;
   private final Vec3 dive;
   private final Vec3 end;
   private final Vec3 impact;
   private final Vec3 impactForward;
   private final double[] distances = new double[SEGMENTS + 1];

   ShahedFlight(Vec3 approachDir, float targetHeight, boolean mirror) {
      Vec3 flat = new Vec3(approachDir.x, 0.0, approachDir.z);
      Vec3 forward = flat.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
      Vec3 back = forward.scale(-1.0);
      Vec3 lateral = new Vec3(-forward.z, 0.0, forward.x).scale(mirror ? 1.0 : -1.0);
      this.impact = new Vec3(0.0, Math.max(0.5F, targetHeight * 0.55F), 0.0);
      this.start = back.scale(34.0).add(lateral.scale(-6.0)).add(0.0, 16.0, 0.0);
      this.climb = back.scale(14.0).add(lateral.scale(16.0)).add(0.0, 15.0, 0.0);
      Vec3 climbDir = new Vec3(this.climb.x, 0.0, this.climb.z).normalize();
      this.dive = this.impact.add(climbDir.scale(6.5)).add(0.0, 9.5, 0.0);
      this.impactForward = this.impact.subtract(this.dive).normalize();
      this.end = this.impact.subtract(this.impactForward.scale(NOSE_OFFSET));

      Vec3 prev = this.start;
      for (int i = 1; i <= SEGMENTS; i++) {
         Vec3 curr = this.position((double) i / SEGMENTS);
         this.distances[i] = this.distances[i - 1] + prev.distanceTo(curr);
         prev = curr;
      }
   }

   Vec3 impactPoint() {
      return this.impact;
   }

   Vec3 approachStart() {
      return this.start;
   }

   Vec3 retreatDirection() {
      return new Vec3(this.impactForward.x, 0.0, this.impactForward.z).normalize();
   }

   private Vec3 sample(long elapsedNanos) {
      double u = Math.clamp((double) elapsedNanos / 1.9E9, 0.0, 1.0);
      double targetDist = this.distances[SEGMENTS] * (0.55 * u + 0.45 * u * u);
      int lo = 0;
      int hi = SEGMENTS;
      while (hi - lo > 1) {
         int mid = (lo + hi) >>> 1;
         if (this.distances[mid] <= targetDist) {
            lo = mid;
         } else {
            hi = mid;
         }
      }
      double span = this.distances[hi] - this.distances[lo];
      double t = (lo + (span > 1.0E-6 ? (targetDist - this.distances[lo]) / span : 0.0)) / SEGMENTS;
      return this.position(t);
   }

   private Vec3 position(double t) {
      double inv = 1.0 - t;
      return this.start
         .scale(inv * inv * inv)
         .add(this.climb.scale(3.0 * inv * inv * t))
         .add(this.dive.scale(3.0 * inv * t * t))
         .add(this.end.scale(t * t * t));
   }

   Frame frame(long elapsedNanos, double phase) {
      long clamped = Math.clamp(elapsedNanos, 0L, ShahedTiming.IMPACT_NANOS);
      Vec3 pos = this.sample(clamped);
      Vec3 prev = this.sample(clamped - FRAME_STEP_NANOS);
      Vec3 next = this.sample(clamped + FRAME_STEP_NANOS);
      Vec3 tangent = next.subtract(prev);
      Vec3 forward = tangent.lengthSqr() < 1.0E-8 ? this.impactForward : tangent.normalize();
      Vec3 rawRight = forward.cross(UP);
      Vec3 right = rawRight.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : rawRight.normalize();
      Vec3 rawUp = right.cross(forward).normalize();
      Vec3 accel = prev.add(next).subtract(pos.scale(2.0)).scale(1111.111111111111);
      double tSec = clamped * 1.0E-9;
      double bank = Math.clamp(0.75 * Math.atan2(accel.dot(right), 9.8), -0.8, 0.8)
         + 0.05 * Math.sin(6.1 * tSec + phase)
         + 0.025 * Math.sin(14.3 * tSec + 2.0 * phase);
      Vec3 bankedUp = rawUp.scale(Math.cos(bank)).add(right.scale(Math.sin(bank)));
      Vec3 side = forward.cross(bankedUp).normalize();
      double pitchJitter = 0.02 * Math.sin(9.7 * tSec + 3.0 * phase);
      Vec3 pitchedForward = forward.scale(Math.cos(pitchJitter)).add(bankedUp.scale(Math.sin(pitchJitter))).normalize();
      Vec3 up = side.cross(pitchedForward).normalize();
      return new Frame(pos, pitchedForward, up, side);
   }

   record Frame(Vec3 position, Vec3 forward, Vec3 up, Vec3 side) {
      Vec3 rotate(Vec3 v) {
         return this.forward.scale(v.x).add(this.up.scale(v.y)).add(this.side.scale(v.z));
      }
   }
}
