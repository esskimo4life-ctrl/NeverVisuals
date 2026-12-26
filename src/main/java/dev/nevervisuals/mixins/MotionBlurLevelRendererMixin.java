package dev.nevervisuals.mixins;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import dev.nevervisuals.base.util.render.motionblur.MotionBlurEngine;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.CameraRenderState;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LevelRenderer.class, priority = 800)
public class MotionBlurLevelRendererMixin {
   @Unique
   private final Matrix4f nvBlur$prevModelView = new Matrix4f();
   @Unique
   private final Matrix4f nvBlur$prevProjection = new Matrix4f();
   @Unique
   private double nvBlur$prevCamX;
   @Unique
   private double nvBlur$prevCamY;
   @Unique
   private double nvBlur$prevCamZ;
   @Unique
   private boolean nvBlur$previousFrameReady;

   @Inject(method = "renderLevel", at = @At("HEAD"))
   private void nvBlur$onRenderHead(
      GraphicsResourceAllocator allocator,
      DeltaTracker deltaTracker,
      boolean renderBlockOutline,
      net.minecraft.client.Camera camera,
      Matrix4f positionMatrix,
      Matrix4f projectionMatrix,
      Matrix4f cullingMatrix,
      GpuBufferSlice fogBuffer,
      Vector4f fogColor,
      boolean renderEntityOutlines,
      CallbackInfo ci
   ) {
      double cx = camera.position().x();
      double cy = camera.position().y();
      double cz = camera.position().z();

      if (!MotionBlurEngine.shouldRun()) {
         MotionBlurEngine.clearFrameAllocator();
         nvBlur$remember(positionMatrix, projectionMatrix, cx, cy, cz);
         return;
      }

      MotionBlurEngine.captureAllocator(allocator);
      MotionBlurEngine.beginFrame();

      if (!this.nvBlur$previousFrameReady) {
         nvBlur$remember(positionMatrix, projectionMatrix, cx, cy, cz);
      }

      MotionBlurEngine.setFrameMotionBlur(
         positionMatrix,
         this.nvBlur$prevModelView,
         projectionMatrix,
         this.nvBlur$prevProjection,
         (float)(cx - this.nvBlur$prevCamX),
         (float)(cy - this.nvBlur$prevCamY),
         (float)(cz - this.nvBlur$prevCamZ)
      );
      nvBlur$remember(positionMatrix, projectionMatrix, cx, cy, cz);
   }

   @Inject(
      method = "method_62214",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;renderAllFeatures()V"),
      require = 0
   )
   private void nvBlur$beforeEntities(CallbackInfo ci) {
      if (!nvBlur$shouldUseSpecialSingleBlur()) {
         MotionBlurEngine.applyPreEntityVelocityOnly(false);
      }
   }

   @Inject(method = "renderLevel", at = @At("TAIL"))
   private void nvBlur$onRenderTail(
      GraphicsResourceAllocator allocator,
      DeltaTracker deltaTracker,
      boolean renderBlockOutline,
      net.minecraft.client.Camera camera,
      Matrix4f positionMatrix,
      Matrix4f projectionMatrix,
      Matrix4f cullingMatrix,
      GpuBufferSlice fogBuffer,
      Vector4f fogColor,
      boolean renderEntityOutlines,
      CallbackInfo ci
   ) {
      if (MotionBlurEngine.usesVelocityBlur() && MotionBlurEngine.shouldRun()) {
         if (nvBlur$shouldUseSpecialSingleBlur()) {
            MotionBlurEngine.applyPreEntityVelocityOnly(true);
         } else {
            MotionBlurEngine.applyPostRenderVelocityOnly();
         }
      }
   }

   @Unique
   private void nvBlur$remember(Matrix4fc mv, Matrix4fc proj, double x, double y, double z) {
      this.nvBlur$prevModelView.set(mv);
      this.nvBlur$prevProjection.set(proj);
      this.nvBlur$prevCamX = x;
      this.nvBlur$prevCamY = y;
      this.nvBlur$prevCamZ = z;
      this.nvBlur$previousFrameReady = true;
   }

   @Unique
   private static boolean nvBlur$shouldUseSpecialSingleBlur() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.options.getCameraType() != CameraType.FIRST_PERSON) {
         return true;
      }
      return mc.player != null && mc.player.isPassenger();
   }
}
