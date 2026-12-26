package dev.nevervisuals.base.util.render.world;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.implement.features.modules.world.Fog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.CameraRenderState;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

public final class FogBlurRenderer {
   private static final int UNIFORM_SIZE = new Std140SizeCalculator().putMat4f().putVec4().putVec4().putVec4().putVec4().putVec4().putVec4().get();
   private final GpuBuffer uniforms = WorldPostFx.createUniforms("NeverVisuals FogBlur UBO", UNIFORM_SIZE);
   private final WorldPostTarget sceneCopy = new WorldPostTarget("nevervisuals-fogblur-scene", WorldPostPipelines.EFFECT_FORMAT, false);
   private final KawaseBlur blur = new KawaseBlur("nevervisuals-fog-blur");
   private final Matrix4f inverseViewProjection = new Matrix4f();
   private boolean failed;

   public void render(Minecraft minecraft, Fog fog, CameraRenderState cameraState, Matrix4fc projection) {
      if (this.failed || fog == null || !fog.usesFogBlur() || projection == null || cameraState == null || !cameraState.initialized) {
         return;
      }

      RenderTarget target = minecraft.getMainRenderTarget();
      if (target == null
         || target.width <= 0
         || target.height <= 0
         || target.getColorTexture() == null
         || target.getColorTextureView() == null
         || target.getDepthTextureView() == null) {
         return;
      }

      try {
         TextureTarget scene = this.sceneCopy.ensure(target.width, target.height);
         RenderSystem.getDevice()
            .createCommandEncoder()
            .copyTextureToTexture(target.getColorTexture(), scene.getColorTexture(), 0, 0, 0, 0, 0, target.width, target.height);

         float strength = fog.blurStrength.getValue();
         float offset = Math.clamp(0.8F + strength * 0.14F, 0.8F, 3.6F);
         int levels = strength >= 10.0F ? 4 : 3;
         GpuTextureView blurred = this.blur.run(scene.getColorTextureView(), target.width, target.height, levels, offset, WorldPostFx.linearSampler());
         if (blurred == null) {
            return;
         }

         this.inverseViewProjection.set(projection).mul(WorldAtmospherePipeline.resolveViewRotation(cameraState)).invert();

         float renderDistBlocks = Math.max(64.0F, (minecraft.options != null ? minecraft.options.getEffectiveRenderDistance() : 8) * 16.0F);
         float startDist = Math.min(fog.blurDistance.getValue(), renderDistBlocks * 0.85F);
         float endDist = Math.min(renderDistBlocks * 0.92F, Math.max(startDist + 24.0F, startDist * 2.4F));
         boolean depthZeroToOne = false;

         int c1 = ColorUtil.getClientColor();
         int c2 = fog.colorMode.isSelected("Custom") ? fog.getBaseFogRgb() : c1;
         float tintMix = fog.blurTint.isValue() ? 0.45F : 0.0F;
         float tintEnabled = fog.blurTint.isValue() ? 1.0F : 0.0F;
         float animTime = minecraft.level != null ? (float)(minecraft.level.getGameTime() % 7200L) / 20.0F * 2.5F : 0.0F;

         WorldPostFx.writeUniforms(this.uniforms, UNIFORM_SIZE, builder -> {
            builder.putMat4f(this.inverseViewProjection)
               .putVec4(strength, startDist, endDist, depthZeroToOne ? 1.0F : 0.0F)
               .putVec4(ColorUtil.redf(c1), ColorUtil.greenf(c1), ColorUtil.bluef(c1), 1.0F)
               .putVec4(ColorUtil.redf(c2), ColorUtil.greenf(c2), ColorUtil.bluef(c2), 1.0F)
               .putVec4(ColorUtil.redf(c1), ColorUtil.greenf(c1), ColorUtil.bluef(c1), 1.0F)
               .putVec4(ColorUtil.redf(c2), ColorUtil.greenf(c2), ColorUtil.bluef(c2), 1.0F)
               .putVec4(tintMix, animTime, tintEnabled, 0.0F);
         });

         WorldPostFx.pass("NeverVisuals FogBlur", WorldPostPipelines.FOG_BLUR, target.getColorTextureView(), pass -> {
            pass.setUniform("FogBlurUniforms", this.uniforms);
            pass.bindTexture("SceneSampler", scene.getColorTextureView(), WorldPostFx.linearSampler());
            pass.bindTexture("BlurSampler", blurred, WorldPostFx.linearSampler());
            pass.bindTexture("DepthSampler", target.getDepthTextureView(), WorldPostFx.nearestSampler());
         });
      } catch (Throwable t) {
         this.failed = true;
         LoggerUtil.error("[NeverVisuals] FogBlur pass failed and was disabled: " + t.getMessage());
      }
   }

   public void reset() {
      this.failed = false;
   }

   public void release() {
      this.sceneCopy.release();
      this.blur.release();
      this.uniforms.close();
   }
}
