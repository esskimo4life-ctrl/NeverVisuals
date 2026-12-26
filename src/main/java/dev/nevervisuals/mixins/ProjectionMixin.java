package dev.nevervisuals.mixins;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nevervisuals.implement.features.modules.visuals.AspectRatio;

@Mixin(GameRenderer.class)
public class ProjectionMixin {
   @Shadow
   @Final
   private Minecraft minecraft;

   @Inject(method = "getProjectionMatrix", at = @At("RETURN"))
   private void never$applyAspectRatio(float fov, CallbackInfoReturnable<Matrix4f> cir) {
      if (this.minecraft == null || this.minecraft.getWindow() == null) {
         return;
      }
      float defaultAspect = (float)this.minecraft.getWindow().getWidth() / Math.max(1, this.minecraft.getWindow().getHeight());
      AspectRatio.applyToMatrix(cir.getReturnValue(), defaultAspect, false);
   }
}
