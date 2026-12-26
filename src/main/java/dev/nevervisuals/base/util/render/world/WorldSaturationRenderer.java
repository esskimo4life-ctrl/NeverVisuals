package dev.nevervisuals.base.util.render.world;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.implement.features.modules.world.Rtx;

public final class WorldSaturationRenderer {
   private static final int UNIFORM_SIZE = new Std140SizeCalculator().putVec4().get();
   private final GpuBuffer uniforms = WorldPostFx.createUniforms("NeverVisuals Saturation UBO", UNIFORM_SIZE);
   private final WorldPostTarget sceneCopy = new WorldPostTarget("nevervisuals-saturation-scene", WorldPostPipelines.EFFECT_FORMAT, false);
   private boolean failed;

   public void render(Minecraft minecraft, Rtx feature) {
      if (this.failed || feature == null || !feature.isEnabled() || !feature.usesSaturation()) {
         return;
      }

      apply(minecraft,Math.clamp(1+feature.saturation.getValue(),0F,3F),0,0);
   }

   private static WorldSaturationRenderer filter;
   public static void filter(Minecraft mc, boolean afterGui) {
      var mod=dev.nevervisuals.implement.features.modules.world.Saturation.instance;
      if (mc.level==null || mod==null || !mod.isEnabled()) {
         closeFilter();
         return;
      }
      if (mod.full.isValue()!=afterGui) return;
      if (filter==null) filter=new WorldSaturationRenderer();
      filter.apply(mc,mod.amount.getValue()/100,mod.vibrance.getValue()/100,mod.brightness.getValue()/100);
   }

   public static void closeFilter() {
      if (filter!=null) { filter.release(); filter=null; }
   }

   private void apply(Minecraft minecraft,float sat,float vibrance,float brightness) {
      if (failed) return;
      RenderTarget target = minecraft.getMainRenderTarget();
      if (target == null || target.width <= 0 || target.height <= 0 || target.getColorTexture() == null || target.getColorTextureView() == null) {
         return;
      }

      try {
         TextureTarget scene = this.sceneCopy.ensure(target.width, target.height);
         RenderSystem.getDevice()
            .createCommandEncoder()
            .copyTextureToTexture(target.getColorTexture(), scene.getColorTexture(), 0, 0, 0, 0, 0, target.width, target.height);

         WorldPostFx.writeUniforms(this.uniforms, UNIFORM_SIZE, builder -> builder.putVec4(sat, vibrance, brightness, 0.0F));

         WorldPostFx.pass("NeverVisuals Saturation", WorldPostPipelines.WORLD_SATURATION, target.getColorTextureView(), pass -> {
            pass.setUniform("SaturationUniforms", this.uniforms);
            pass.bindTexture("SceneSampler", scene.getColorTextureView(), WorldPostFx.linearSampler());
         });
      } catch (Throwable t) {
         this.failed = true;
         LoggerUtil.error("[NeverVisuals] Saturation pass failed and was disabled: " + t.getMessage());
      }
   }

   public void reset() {
      this.failed = false;
   }

   public void release() {
      this.sceneCopy.release();
      this.uniforms.close();
   }
}
