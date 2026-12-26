package dev.nevervisuals.base.util.render.world;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.state.SkyRenderState;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.implement.features.modules.world.Rtx;

public final class RtxRayRenderer {
   private static final float LIGHT_DISTANCE = 512.0F;
   private static final float NEAR_PLANE_GUARD = 0.5F;
   private static final float OFFSCREEN_REACH = 0.35F;
   private static final int UNIFORM_SIZE = new Std140SizeCalculator().putVec4().putVec4().putVec4().putVec4().get();

   private final GpuBuffer uniforms = WorldPostFx.createUniforms("NeverVisuals RTX Ray UBO", UNIFORM_SIZE);
   private final WorldPostTarget occlusion = new WorldPostTarget("nevervisuals-rtx-ray-occlusion", WorldPostPipelines.RTX_RAY_FORMAT, false);
   private final Vector4f lightClip = new Vector4f();
   private boolean failed;

   public void render(Minecraft minecraft, Rtx feature, CameraRenderState cameraState, SkyRenderState skyState, Matrix4fc levelProjection) {
      if (this.failed || feature == null || !feature.isEnabled() || !feature.usesRays()) {
         return;
      }

      RenderTarget mainTarget = minecraft.getMainRenderTarget();
      if (!valid(mainTarget) || cameraState == null || !cameraState.initialized) {
         return;
      }

      try {
         Matrix4f viewProjection = new Matrix4f(levelProjection).mul(WorldAtmospherePipeline.resolveViewRotation(cameraState));
         float sunAngle = skyState != null ? skyState.sunAngle : 0.0F;
         float sunUp = (float)Math.cos(sunAngle);
         float sunEast = -((float)Math.sin(sunAngle));
         boolean daylight = sunUp >= 0.0F;
         if (!daylight && !feature.moonRays.isValue()) {
            return;
         }

         float directionX = daylight ? sunEast : -sunEast;
         float directionY = daylight ? sunUp : -sunUp;
         float elevation = Math.abs(sunUp);
         float horizonFade = Math.clamp(elevation * 5.0F, 0.0F, 1.0F);
         float elevationShape = 0.4F + 0.6F * (1.0F - elevation);
         float sourceStrength = horizonFade * elevationShape * (daylight ? 1.0F : 0.32F);
         if (sourceStrength <= 0.001F) {
            return;
         }

         this.lightClip.set(directionX * LIGHT_DISTANCE, directionY * LIGHT_DISTANCE, 0.0F, 1.0F);
         viewProjection.transform(this.lightClip);
         if (this.lightClip.w <= NEAR_PLANE_GUARD) {
            return;
         }

         float lightU = this.lightClip.x / this.lightClip.w * 0.5F + 0.5F;
         float lightV = this.lightClip.y / this.lightClip.w * 0.5F + 0.5F;
         float screenFade = offscreenFade(lightU, lightV);
         if (screenFade <= 0.001F) {
            return;
         }

         int halfWidth = Math.max(1, mainTarget.width / 2);
         int halfHeight = Math.max(1, mainTarget.height / 2);
         TextureTarget occlusionTarget = this.occlusion.ensure(halfWidth, halfHeight);
         if (occlusionTarget == null || occlusionTarget.getColorTextureView() == null) {
            return;
         }

         float aspect = mainTarget.height > 0 ? (float)mainTarget.width / mainTarget.height : 1.0F;
         this.writeUniforms(feature, lightU, lightV, aspect, screenFade * sourceStrength);

         WorldPostFx.pass("NeverVisuals RTX Ray Occlusion", WorldPostPipelines.RTX_RAY_OCCLUSION, occlusionTarget.getColorTextureView(), pass -> {
            pass.setUniform("RtxRayUniforms", this.uniforms);
            pass.bindTexture("SceneSampler", mainTarget.getColorTextureView(), WorldPostFx.linearSampler());
            pass.bindTexture("DepthSampler", mainTarget.getDepthTextureView(), WorldPostFx.nearestSampler());
         });

         WorldPostFx.pass("NeverVisuals RTX Rays", WorldPostPipelines.RTX_RAYS, mainTarget, pass -> {
            pass.setUniform("RtxRayUniforms", this.uniforms);
            pass.bindTexture("OcclusionSampler", occlusionTarget.getColorTextureView(), WorldPostFx.linearSampler());
         });
      } catch (Throwable t) {
         this.failed = true;
         LoggerUtil.error("[NeverVisuals] RTX Rays failed and were disabled: " + t.getMessage());
      }
   }

   private void writeUniforms(Rtx feature, float lightU, float lightV, float aspect, float strengthScale) {
      int tint = feature.rayColor.getColor();
      float samples = feature.raySamples.getValue();
      float spread = feature.raySpread.getValue();
      WorldPostFx.writeUniforms(this.uniforms, UNIFORM_SIZE, builder -> builder
         .putVec4(lightU, lightV, aspect, strengthScale)
         .putVec4(ColorUtil.redf(tint), ColorUtil.greenf(tint), ColorUtil.bluef(tint), feature.rayTint.getValue())
         .putVec4(samples, feature.rayDensity.getValue(), feature.rayDecay.getValue(), 1.0F / Math.max(spread * spread, 0.0025F))
         .putVec4(0.72F, feature.rayEmissive.getValue(), feature.rayStrength.getValue() * 2.0F, WorldPostFx.shaderTime())
      );
   }

   public void reset() {
      this.failed = false;
   }

   public void release() {
      this.occlusion.release();
      this.uniforms.close();
   }

   private static float offscreenFade(float u, float v) {
      float outsideU = Math.max(0.0F, Math.abs(u - 0.5F) - 0.5F);
      float outsideV = Math.max(0.0F, Math.abs(v - 0.5F) - 0.5F);
      float outside = (float)Math.sqrt(outsideU * outsideU + outsideV * outsideV);
      return 1.0F - Math.clamp(outside / OFFSCREEN_REACH, 0.0F, 1.0F);
   }

   private static boolean valid(RenderTarget target) {
      return target != null
         && target.width > 0
         && target.height > 0
         && target.getColorTexture() != null
         && target.getColorTextureView() != null
         && target.getDepthTexture() != null
         && target.getDepthTextureView() != null;
   }
}
