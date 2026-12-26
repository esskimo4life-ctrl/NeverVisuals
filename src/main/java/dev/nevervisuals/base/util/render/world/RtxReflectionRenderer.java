package dev.nevervisuals.base.util.render.world;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.state.SkyRenderState;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.base.util.render.atmosphere.StormLightningRenderer;
import dev.nevervisuals.implement.features.modules.world.Rtx;

public final class RtxReflectionRenderer {
   private static final double ORIGIN_WRAP = 65536.0;
   private static final float SHARP_ENOUGH = 0.995F;
   private static final int UNIFORM_SIZE = new Std140SizeCalculator()
      .putMat4f()
      .putMat4f()
      .putVec4()
      .putVec4()
      .putVec4()
      .putVec4()
      .putVec4()
      .putVec4()
      .putVec4()
      .get();

   private final GpuBuffer uniforms = WorldPostFx.createUniforms("NeverVisuals RTX Reflection UBO", UNIFORM_SIZE);
   private final WorldPostTarget sceneCopy = new WorldPostTarget("nevervisuals-rtx-reflection-scene", WorldPostPipelines.EFFECT_FORMAT, false);
   private final KawaseBlur roughBlur = new KawaseBlur("nevervisuals-rtx-rough");
   private boolean blurActive;
   private boolean failed;

   public void render(Minecraft minecraft, Rtx feature, CameraRenderState cameraState, SkyRenderState skyState, Matrix4fc levelProjection) {
      if (this.failed || feature == null || !feature.isEnabled() || !feature.usesReflections()) {
         return;
      }

      RenderTarget mainTarget = minecraft.getMainRenderTarget();
      if (!valid(mainTarget) || cameraState == null || !cameraState.initialized) {
         return;
      }

      try {
         WetnessState wet = WetnessState.INSTANCE;
         wet.update(feature);
         float wetness = wet.wetness();
         if (wetness <= 0.004F) {
            this.releaseBlur();
            return;
         }

         this.executeReflections(
            "NeverVisuals RTX Reflections",
            minecraft,
            mainTarget,
            cameraState,
            skyState,
            wet,
            levelProjection,
            wetness,
            feature.sharpness.getValue(),
            feature.puddles.getValue(),
            feature.darkening.getValue(),
            feature.surfaceAngle.getValue(),
            feature.reflectSteps.getValue(),
            feature.reflectDistance.getValue(),
            feature.reflectThickness.getValue(),
            feature.fresnel.getValue(),
            feature.reflectStrength.getValue(),
            feature.reflectRipples.isValue() ? feature.rippleAmount.getValue() : 0.0F,
            feature.waveAmount.getValue(),
            feature.puddleScale.getValue(),
            0.0F
         );
      } catch (Throwable t) {
         this.failed = true;
         LoggerUtil.error("[NeverVisuals] RTX Reflections failed and were disabled: " + t.getMessage());
      }
   }

   public void renderForStorm(Minecraft minecraft, CameraRenderState cameraState, SkyRenderState skyState, Matrix4fc levelProjection, float stormStrength) {
      if (this.failed || stormStrength <= 0.01F) {
         return;
      }
      RenderTarget mainTarget = minecraft.getMainRenderTarget();
      if (!valid(mainTarget) || cameraState == null || !cameraState.initialized) {
         return;
      }

      try {
         WetnessState wet = WetnessState.INSTANCE;
         wet.updateStorm(stormStrength);
         float wetness = wet.wetness();
         if (wetness <= 0.004F) {
            this.releaseBlur();
            return;
         }

         this.executeReflections(
            "NeverVisuals Storm Puddles",
            minecraft,
            mainTarget,
            cameraState,
            skyState,
            wet,
            levelProjection,
            wetness,
            0.76F,
            0.70F,
            0.40F,
            0.78F,
            28.0F,
            28.0F,
            0.34F,
            0.84F,
            0.75F,
            0.65F,
            0.16F,
            5.5F,
            StormLightningRenderer.currentFlashIntensity()
         );
      } catch (Throwable t) {
         this.failed = true;
         LoggerUtil.error("[NeverVisuals] Storm puddles failed and were disabled: " + t.getMessage());
      }
   }

   private void executeReflections(
      String passName,
      Minecraft minecraft,
      RenderTarget mainTarget,
      CameraRenderState cameraState,
      SkyRenderState skyState,
      WetnessState wet,
      Matrix4fc levelProjection,
      float wetness,
      float sharpness,
      float puddles,
      float darkening,
      float surfaceAngle,
      float steps,
      float distance,
      float thickness,
      float fresnel,
      float strength,
      float rippleAmount,
      float waveAmount,
      float puddleScale,
      float lightningBoost
   ) {
      Matrix4f viewProjection = new Matrix4f(levelProjection).mul(WorldAtmospherePipeline.resolveViewRotation(cameraState));
      Matrix4f inverseViewProjection = new Matrix4f(viewProjection).invert();
      TextureTarget scene = this.sceneCopy.ensure(mainTarget.width, mainTarget.height);
      if (scene == null || scene.getColorTexture() == null || scene.getColorTextureView() == null) {
         return;
      }

      RenderSystem.getDevice()
         .createCommandEncoder()
         .copyTextureToTexture(mainTarget.getColorTexture(), scene.getColorTexture(), 0, 0, 0, 0, 0, mainTarget.width, mainTarget.height);

      GpuTextureView blurred;
      if (sharpness >= SHARP_ENOUGH) {
         blurred = scene.getColorTextureView();
         this.releaseBlur();
      } else {
         blurred = this.roughBlur.run(scene.getColorTextureView(), mainTarget.width, mainTarget.height, 2, 2.0F, WorldPostFx.linearSampler());
         this.blurActive = true;
      }

      GpuTextureView blurredView = blurred;
      this.writeUniforms(
         cameraState,
         skyState,
         wet,
         viewProjection,
         inverseViewProjection,
         wetness,
         sharpness,
         puddles,
         darkening,
         surfaceAngle,
         steps,
         distance,
         thickness,
         fresnel,
         strength,
         rippleAmount,
         waveAmount,
         puddleScale,
         lightningBoost
      );
      WorldPostFx.pass(passName, WorldPostPipelines.RTX_REFLECTIONS, mainTarget, pass -> {
         pass.setUniform("RtxReflectionUniforms", this.uniforms);
         pass.bindTexture("SceneSampler", scene.getColorTextureView(), WorldPostFx.linearSampler());
         pass.bindTexture("BlurredSampler", blurredView, WorldPostFx.linearSampler());
         pass.bindTexture("DepthSampler", mainTarget.getDepthTextureView(), WorldPostFx.nearestSampler());
      });
   }

   private void writeUniforms(
      CameraRenderState cameraState,
      SkyRenderState skyState,
      WetnessState wet,
      Matrix4f viewProjection,
      Matrix4f inverseViewProjection,
      float wetness,
      float sharpness,
      float puddles,
      float darkening,
      float surfaceAngle,
      float steps,
      float distance,
      float thickness,
      float fresnel,
      float strength,
      float rippleAmount,
      float waveAmount,
      float puddleScale,
      float lightningBoost
   ) {
      boolean depthZeroToOne = false;
      int skyColor = skyState != null ? skyState.skyColor : 0xFF6A8DC8;
      float rippleDensity = Math.min(wet.rainAmount() * 1.4F, 0.85F);
      float skyR = Math.min(1.0F, ColorUtil.redf(skyColor) + lightningBoost * 0.32F);
      float skyG = Math.min(1.0F, ColorUtil.greenf(skyColor) + lightningBoost * 0.38F);
      float skyB = Math.min(1.0F, ColorUtil.bluef(skyColor) + lightningBoost * 0.50F);

      WorldPostFx.writeUniforms(this.uniforms, UNIFORM_SIZE, builder -> builder
         .putMat4f(inverseViewProjection)
         .putMat4f(viewProjection)
         .putVec4((float)wrap(cameraState.pos.x()), (float)cameraState.pos.y(), (float)wrap(cameraState.pos.z()), depthZeroToOne ? 1.0F : 0.0F)
         .putVec4(wetness, puddles, darkening, surfaceAngle)
         .putVec4(steps, distance, thickness, stepGrowth(steps))
         .putVec4(fresnel, sharpness, strength, 1.0F / Math.max(distance, 1.0F))
         .putVec4(rippleAmount * (rippleDensity > 0.0F ? 1.0F : 0.0F), wet.ripplePhase(), rippleDensity, waveAmount * 0.4F)
         .putVec4(skyR, skyG, skyB, 0.55F)
         .putVec4(1.0F / Math.max(puddleScale, 0.5F), wet.drift(), 0.0F, 0.0F)
      );
   }

   public void reset() {
      this.failed = false;
      WetnessState.INSTANCE.reset();
   }

   public void release() {
      this.sceneCopy.release();
      this.releaseBlur();
      this.uniforms.close();
      WetnessState.INSTANCE.reset();
   }

   private void releaseBlur() {
      if (this.blurActive) {
         this.roughBlur.release();
         this.blurActive = false;
      }
   }

   private static float stepGrowth(float steps) {
      return 1.0F + 2.2F / Math.max(steps, 4.0F);
   }

   private static double wrap(double value) {
      return value - Math.floor(value / ORIGIN_WRAP) * ORIGIN_WRAP;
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
