package dev.nevervisuals.mixins;

import com.mojang.blaze3d.opengl.GlProgram;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.nevervisuals.api.accessor.IGlCommandEncoderReset;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(targets = "com.mojang.blaze3d.opengl.GlCommandEncoder")
public abstract class GlCommandEncoderMixin implements IGlCommandEncoderReset {
   @Shadow
   private RenderPipeline lastPipeline;

   @Shadow
   private GlProgram lastProgram;

   @Unique
   @Override
   public void never$resetCachedState() {
      this.lastPipeline = null;
      this.lastProgram = null;
   }
}
