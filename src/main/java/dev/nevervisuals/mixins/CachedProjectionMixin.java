package dev.nevervisuals.mixins;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import net.minecraft.client.renderer.CachedPerspectiveProjectionMatrixBuffer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nevervisuals.implement.features.modules.visuals.AspectRatio;

@Mixin(CachedPerspectiveProjectionMatrixBuffer.class)
public class CachedProjectionMixin {
   @Shadow
   private int width;

   @Unique
   private boolean never$isHud3d;

   @Unique
   private float never$lastAppliedAspect = Float.NaN;

   @Inject(method = "<init>", at = @At("TAIL"))
   private void never$captureLabel(String label, float zNear, float zFar, CallbackInfo ci) {
      this.never$isHud3d = "3d hud".equals(label);
   }

   @Inject(method = "getBuffer", at = @At("HEAD"))
   private void never$invalidateIfAspectChanged(int width, int height, float fov, CallbackInfoReturnable<GpuBufferSlice> cir) {
      if (!this.never$isHud3d) {
         return;
      }
      float defaultAspect = (float)width / Math.max(1, height);
      float desired = AspectRatio.resolveAspect(defaultAspect, true);
      if (Float.compare(desired, this.never$lastAppliedAspect) != 0) {
         this.width = -1;
         this.never$lastAppliedAspect = desired;
      }
   }

   @Inject(method = "createProjectionMatrix", at = @At("RETURN"))
   private void never$applyHudAspect(int width, int height, float fov, CallbackInfoReturnable<Matrix4f> cir) {
      if (!this.never$isHud3d) {
         return;
      }
      float defaultAspect = (float)width / Math.max(1, height);
      AspectRatio.applyToMatrix(cir.getReturnValue(), defaultAspect, true);
   }
}
