package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

record EntityVisual(
   KillEffectMode mode,
   EntitySnapshot snapshot,
   Vec3 origin,
   float height,
   double yaw, double viewYaw,
   long startedAtNanos
) {
   static EntityVisual capture(
      EntityRenderDispatcher dispatcher,
      LivingEntity entity,
      Vec3 origin, Vec3 viewer,
      KillEffectMode mode,
      long startedAtNanos
   ) {
      boolean supported = switch (mode) {
         case BUS, LIGHTNING, SPIRIT, BURN, FREEZE, BALLOON, SINGULARITY, PIANO, METEOR, TORNADO, SAKURA, SLASH, SHATTER -> true;
         default -> false;
      };
      if (!supported) {
         return null;
      }
      EntitySnapshot snapshot = captureModel(dispatcher, entity);
      if (snapshot == null) {
         return null;
      }
      return new EntityVisual(mode, snapshot, origin, entity.getBbHeight(), Math.toRadians(entity.getYRot()), Math.atan2(viewer.x-origin.x,viewer.z-origin.z), startedAtNanos);
   }

   static EntitySnapshot captureModel(EntityRenderDispatcher dispatcher, LivingEntity entity) {
      if (entity.isInvisible()) {
         return null;
      }
      EntitySnapshot snapshot = EntitySnapshot.capture(dispatcher, entity);
      if (snapshot == null) {
         return null;
      }
      LivingEntityRenderState state = snapshot.state();
      state.deathTime = 0.0F;
      state.walkAnimationSpeed = 0.0F;
      state.hasRedOverlay = false;
      state.displayFireAnimation = false;
      state.nameTag = null;
      if (state.pose == Pose.DYING) {
         state.pose = Pose.STANDING;
      }
      return snapshot;
   }

   void submit(EffectRenderContext ctx, Vec3 camera, long nowNanos) {
      long elapsed = nowNanos - this.startedAtNanos;
      if (elapsed < 0L || elapsed >= this.mode.durationNanos) {
         return;
      }
      double t = (double) elapsed / this.mode.durationNanos;
      double sec = elapsed * 1.0E-9;
      double dx = 0.0;
      double dy = 0.0;
      double dz = 0.0;
      double pitchDeg = 0.0;
      double rollDeg = 0.0;
      double yawSpinDeg = 0.0;
      double scaleXZ = 1.0 - ShahedTiming.smooth(0.78, 1.0, t);
      double scaleY = scaleXZ;

      switch (this.mode) {
         case LIGHTNING -> {
            if (t >= 0.24) {
               return;
            }
            double spasm = Math.sin(sec * 128.0);
            double tremble = ShahedTiming.smooth(0.0, 0.08, t);
            dx = spasm * 0.045 * tremble;
            dz = Math.cos(sec * 108.0) * 0.045 * tremble;
            double dissolve = ShahedTiming.smooth(0.06, 0.24, t);
            scaleXZ = 1.0 - dissolve;
            scaleY = (1.0 + 0.14 * dissolve) * (1.0 - dissolve);
         }
         case SPIRIT -> {
            dy = 12 * Ritual.lift(t);
            yawSpinDeg = 125 * Ritual.lift(t);
            pitchDeg = -14 * Math.sin(Math.PI * Ritual.lift(t));
            scaleXZ = scaleY = 1 - ShahedTiming.smooth(.52,.66,t);
         }
         case BUS -> {
            if (sec >= 4.04) return;
            double boarding = Van.boarding(sec);
            double depth = -2.05 * boarding;
            dx = Math.sin(viewYaw) * depth;
            dz = Math.cos(viewYaw) * depth;
            dy = .54 * boarding + .13 * Math.sin(Math.PI * boarding);
            rollDeg = 10 * Math.sin(Math.PI * boarding);
            scaleXZ = scaleY = (1 - ShahedTiming.smooth(3.78,4.04,sec))
               * Math.min(1, 1.8 / Math.max(.1,height));
         }
         case BURN -> {
            double charProg = ShahedTiming.smooth(0.16, 0.86, t);
            double slump = ShahedTiming.smooth(0.08, 0.72, t);
            dx = Math.sin(sec * 34.0) * 0.025 * (1.0 - charProg);
            dz = Math.cos(sec * 29.0) * 0.025 * (1.0 - charProg);
            dy = -this.height * 0.28 * slump;
            pitchDeg = 22.0 * slump;
            scaleXZ = (1.0 - charProg) * (1.0 - 0.10 * slump);
            scaleY = (1.0 - 0.42 * slump) * (1.0 - charProg);
         }
         case FREEZE -> {
            scaleXZ = t < 0.38 ? 1.0 : 0.0;
            scaleY = scaleXZ;
         }
         case BALLOON -> {
            scaleXZ = 1.0 - ShahedTiming.smooth(0.0, 0.09, t);
            scaleY = scaleXZ * (1.0 - 0.5 * ShahedTiming.smooth(0.0, 0.09, t));
         }
         case SINGULARITY -> {
            double u = Math.min(1.0, t / 0.74);
            double pull = ShahedTiming.smooth(0.06, 0.96, u);
            dy = this.height * 0.22 * ShahedTiming.smooth(0.0, 0.85, u);
            double orbitR = 0.28 * Math.sin(Math.PI * u) * (1.0 - pull);
            double orbitAng = u * u * 18.0 + this.yaw;
            dx = Math.cos(orbitAng) * orbitR;
            dz = Math.sin(orbitAng) * orbitR;
            yawSpinDeg = 1440.0 * u * u;
            pitchDeg = 24.0 * Math.sin(Math.PI * u);
            scaleXZ = 1.0 - ShahedTiming.smooth(0.08, 0.94, u);
            scaleY = (1.0 + 1.55 * Math.sin(Math.PI * u)) * (1.0 - ShahedTiming.smooth(0.52, 0.96, u));
         }
         case PIANO -> {
            if (t >= 0.28) {
               double fade = 1.0 - ShahedTiming.smooth(0.76, 1.0, t);
               scaleXZ = 1.72 * fade;
               scaleY = 0.07 * fade;
            } else {
               scaleXZ = 1.0;
               scaleY = 1.0;
            }
         }
         case METEOR -> {
            if (t < 0.38) {
               scaleXZ = 1.0;
               scaleY = 1.0;
            } else {
               double blast = ShahedTiming.smooth(0.38, 0.56, t);
               dy = -this.height * 0.35 * blast;
               pitchDeg = 72.0 * blast;
               scaleXZ = 1.0 - blast;
               scaleY = (1.0 - 0.55 * blast) * (1.0 - blast);
            }
         }
         case TORNADO -> {
            double u = Math.min(1.0, t / 0.85);
            double lift = ShahedTiming.smooth(0.05, 0.92, u);
            dy = 4.6 * lift;
            double orbitR = (0.35 + 0.85 * lift) * (1.0 - ShahedTiming.smooth(0.70, 1.0, u));
            double orbitAng = sec * 11.5 + this.yaw;
            dx = Math.cos(orbitAng) * orbitR;
            dz = Math.sin(orbitAng) * orbitR;
            yawSpinDeg = 1620.0 * u;
            pitchDeg = 18.0 * Math.sin(u * Math.PI);
            rollDeg = Math.cos(sec * 9.0) * 14.0 * lift;
            scaleXZ = 1.0 - ShahedTiming.smooth(0.60, 0.95, u);
            scaleY = scaleXZ;
         }
         case SAKURA -> {
            double fade = 1.0 - ShahedTiming.smooth(0.015, 0.12, t);
            dy = 0.75 * ShahedTiming.smooth(0.0, 0.12, t);
            yawSpinDeg = 95.0 * t;
            scaleXZ = fade;
            scaleY = fade;
         }
         case SLASH -> {
            if (t < 0.38) {
               double tremor = t > 0.08 ? Math.sin(sec * 110.0) * 0.025 : 0.0;
               dx = tremor;
               scaleXZ = 1.0;
               scaleY = 1.0;
            } else {
               double cutFade = 1.0 - ShahedTiming.smooth(0.42, 0.78, t);
               dx = Math.cos(this.yaw) * 0.32 * ShahedTiming.smooth(0.38, 0.65, t);
               dy = -0.25 * ShahedTiming.smooth(0.38, 0.78, t);
               pitchDeg = -28.0 * ShahedTiming.smooth(0.38, 0.78, t);
               scaleXZ = cutFade;
               scaleY = cutFade;
            }
         }
         case SHATTER -> {
            scaleXZ = t < 0.22 ? 1.0 : 0.0;
            scaleY = scaleXZ;
         }
         default -> {
         }
      }

      if (scaleXZ <= 0.001 || scaleY <= 0.001) {
         return;
      }
      double pivotY = this.height * 0.5;
      PoseStack matrices = ctx.poseStack();
      matrices.pushPose();
      try {
         matrices.translate(
            this.origin.x - camera.x + dx,
            this.origin.y - camera.y + dy + pivotY,
            this.origin.z - camera.z + dz
         );
         Quaternionf q = new Quaternionf()
            .rotationY((float) (Math.toRadians(yawSpinDeg) - this.yaw))
            .rotateX((float) Math.toRadians(pitchDeg))
            .rotateZ((float) Math.toRadians(rollDeg))
            .rotateY((float) this.yaw);
         matrices.rotateAround(q, 0.0F, 0.0F, 0.0F);
         matrices.scale((float) scaleXZ, (float) scaleY, (float) scaleXZ);
         matrices.translate(0.0, -pivotY, 0.0);
         ctx.submitEntity(this.snapshot);
      } finally {
         matrices.popPose();
      }
   }
}
