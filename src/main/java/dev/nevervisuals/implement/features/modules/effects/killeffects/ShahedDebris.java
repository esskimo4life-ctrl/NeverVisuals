package dev.nevervisuals.implement.features.modules.effects.killeffects;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

final class ShahedDebris {
   private static final int STEPS_PER_SECOND = 100;
   private static final double STEP = 0.01;
   private static final double CLEARANCE = 0.002;

   private ShahedDebris() {
   }

   static Track simulate(
      Terrain terrain,
      Vec3 startCenter,
      Vec3 velocity,
      Vec3 axis,
      double spin,
      double gravity,
      double duration,
      List<Vec3> probes
   ) {
      int steps = (int) Math.ceil(duration * STEPS_PER_SECOND);
      Vec3 pos = startCenter;
      double angle = 0.0;
      double vx = velocity.x;
      double vy = velocity.y;
      double vz = velocity.z;
      double[] prevY = new double[probes.size()];
      for (int i = 0; i < probes.size(); i++) {
         prevY[i] = startCenter.y + probes.get(i).y;
      }
      Contact firstContact = null;
      boolean settled = false;
      List<Pose> samples = new ArrayList<>(steps + 1);
      samples.add(new Pose(startCenter, 0.0));

      for (int step = 1; step <= steps; step++) {
         vy -= gravity * STEP;
         angle += spin * STEP;
         pos = pos.add(vx * STEP, vy * STEP, vz * STEP);

         Rotation rot = new Rotation(axis, angle);
         double maxPen = 0.0;
         Vec3 hitPoint = null;
         for (int i = 0; i < probes.size(); i++) {
            Vec3 wp = pos.add(rot.apply(probes.get(i)));
            double floorY = terrain.floor(wp.x, wp.z, prevY[i] + 0.018, wp.y - CLEARANCE);
            double pen = floorY + CLEARANCE - wp.y;
            if (pen > maxPen) {
               maxPen = pen;
               hitPoint = new Vec3(wp.x, floorY, wp.z);
            }
            prevY[i] = wp.y;
         }

         if (hitPoint != null) {
            double impactSpeed = Math.max(0.0, -vy);
            if (firstContact == null) {
               firstContact = new Contact(step * STEP, hitPoint, impactSpeed);
            }
            pos = pos.add(0.0, maxPen, 0.0);
            for (int i = 0; i < prevY.length; i++) {
               prevY[i] += maxPen;
            }
            double damp = vy > 0.0 ? 0.9 : (impactSpeed > 0.9 ? 0.54 : 0.79);
            vx *= damp;
            vz *= damp;
            spin *= damp;
            if (vy <= 0.0) {
               vy = impactSpeed > 0.9 ? Math.min(1.65, impactSpeed * 0.31) : 0.0;
            }
            settled = vy == 0.0 && vx * vx + vz * vz < 0.023 && Math.abs(spin) < 0.21;
         }

         samples.add(new Pose(pos, angle));
         if (settled) {
            break;
         }
      }

      return new Track(List.copyOf(samples), settled, firstContact);
   }

   record Contact(double time, Vec3 point, double speed) {
   }

   record Pose(Vec3 center, double angle) {
   }

   static final class Rotation {
      private final Vec3 axis;
      private final double sin;
      private final double cos;

      Rotation(Vec3 axis, double angle) {
         this.axis = axis;
         this.sin = Math.sin(angle);
         this.cos = Math.cos(angle);
      }

      Vec3 apply(Vec3 v) {
         return v.scale(this.cos)
            .add(this.axis.cross(v).scale(this.sin))
            .add(this.axis.scale(this.axis.dot(v) * (1.0 - this.cos)));
      }
   }

   interface Terrain {
      double floor(double x, double z, double prevTop, double curBottom);
   }

   record Track(List<Pose> samples, boolean settled, Contact firstContact) {
      Pose at(double time) {
         if (time < 0.0) {
            return null;
         }
         double idx = time * STEPS_PER_SECOND;
         int last = this.samples.size() - 1;
         if (idx >= last) {
            return (this.settled || idx <= last + 1) ? this.samples.get(last) : null;
         }
         int i = (int) idx;
         Pose p0 = this.samples.get(i);
         Pose p1 = this.samples.get(i + 1);
         double t = idx - i;
         return new Pose(p0.center.lerp(p1.center, t), p0.angle + (p1.angle - p0.angle) * t);
      }
   }
}
