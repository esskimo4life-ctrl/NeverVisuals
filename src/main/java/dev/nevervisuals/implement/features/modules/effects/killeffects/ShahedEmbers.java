package dev.nevervisuals.implement.features.modules.effects.killeffects;

import java.util.Random;
import net.minecraft.world.phys.Vec3;

final class ShahedEmbers {
   private final Vec3 hit;
   private final ShahedDebris.Terrain ground;
   private final Random random;
   private final Vec3 drift;
   private int lastStep = -1;

   ShahedEmbers(Vec3 hit, ShahedDebris.Terrain ground, double phase) {
      this.hit = hit;
      this.ground = ground;
      this.random = new Random(Double.doubleToLongBits(phase));
      this.drift = new Vec3(Math.cos(phase + 1.8) * 0.006, 0.0, Math.sin(phase + 1.8) * 0.006);
   }

   void tick(double postImpactSec, Sink sink) {
      if (postImpactSec < 0.0 || postImpactSec >= 1.8) {
         return;
      }
      int step = (int) Math.floor(postImpactSec * 20.0 + 1.0E-6);
      if (step <= this.lastStep) {
         return;
      }
      boolean first = this.lastStep < 0;
      this.lastStep = step;
      if (first && postImpactSec < 0.2) {
         for (int i = 0; i < 4; i++) {
            Vec3 dir = this.radial();
            sink.emit(
               this.hit.add(dir.scale(this.random.nextDouble() * 0.32)),
               dir.scale(0.025 + this.random.nextDouble() * 0.035).add(0.0, 0.06, 0.0)
            );
         }
      }
      if (this.ground != null && postImpactSec >= 0.35 && step % 6 == 0) {
         Vec3 p = this.radial().scale(Math.sqrt(this.random.nextDouble()) * 2.8);
         double floorY = this.ground.floor(p.x, p.z, 1.1, -1.5);
         if (Double.isFinite(floorY)) {
            sink.emit(
               p.add(0.0, floorY + 0.1, 0.0),
               this.drift.add(0.0, 0.015 + this.random.nextDouble() * 0.022, 0.0)
            );
         }
      }
   }

   private Vec3 radial() {
      double a = this.random.nextDouble() * 2.0 * Math.PI;
      return new Vec3(Math.cos(a), 0.0, Math.sin(a));
   }

   @FunctionalInterface
   interface Sink {
      void emit(Vec3 pos, Vec3 vel);
   }
}
