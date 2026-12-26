package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;

record ShahedTargetVisual(
   EntitySnapshot snapshot,
   Vec3 initialFeet,
   Vec3 retreat,
   float eyeHeight,
   double approachYaw,
   float bodyYaw,
   float headYaw,
   float headPitch,
   float stride
) {
   static ShahedTargetVisual create(EntitySnapshot snapshot, Vec3 initialFeet, ShahedFlight flight, float eyeHeight) {
      LivingEntityRenderState state = snapshot.state();
      state.pose = Pose.STANDING;
      state.isUpsideDown = false;
      if (state instanceof HumanoidRenderState s) {
         s.isCrouching = false;
         s.isFallFlying = false;
         s.isVisuallySwimming = false;
         s.swimAmount = 0.0F;
      }
      double approachYaw = ShahedTargetPose.yawOf(flight.approachStart().subtract(initialFeet), state.bodyRot);
      return new ShahedTargetVisual(
         snapshot,
         initialFeet,
         flight.retreatDirection(),
         eyeHeight,
         approachYaw,
         state.bodyRot,
         state.yRot,
         state.xRot,
         state.walkAnimationPos
      );
   }

   void submit(EffectRenderContext ctx, Vec3 baseOffset, ShahedFlight.Frame frame, long elapsedNanos) {
      if (!ShahedTargetPose.visible(elapsedNanos)) {
         return;
      }
      ShahedTargetPose pose = this.poseAt(frame, elapsedNanos);
      this.submitAt(ctx, baseOffset, pose.feet(), pose.bodyYaw(), pose.headYaw(), pose.headPitch(), pose.stride(), pose.walkAmount());
   }

   private void submitAt(
      EffectRenderContext ctx,
      Vec3 baseOffset,
      Vec3 feet,
      float bodyYaw,
      float headYaw,
      float headPitch,
      float stride,
      float walkAmount
   ) {
      LivingEntityRenderState state = this.snapshot.state();
      state.bodyRot = bodyYaw;
      state.yRot = headYaw;
      state.xRot = headPitch;
      state.walkAnimationPos = stride;
      state.walkAnimationSpeed = walkAmount;
      PoseStack matrices = ctx.poseStack();
      Vec3 worldRel = baseOffset.add(feet);
      matrices.pushPose();
      try {
         matrices.translate(worldRel.x, worldRel.y, worldRel.z);
         ctx.submitEntity(this.snapshot);
      } finally {
         matrices.popPose();
      }
   }

   ShahedTargetPose poseAt(ShahedFlight.Frame frame, long elapsedNanos) {
      return ShahedTargetPose.sample(
         elapsedNanos,
         frame.position(),
         this.initialFeet,
         this.retreat,
         this.eyeHeight,
         this.approachYaw,
         this.bodyYaw,
         this.headYaw,
         this.headPitch,
         this.stride
      );
   }
}
