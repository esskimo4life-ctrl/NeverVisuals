package dev.nevervisuals.mixins;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import dev.nevervisuals.implement.features.modules.client.Optimizations;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FramerateLimitTracker.class)
public class FramerateLimitTrackerMixin {
   @Shadow
   @Final
   private Minecraft minecraft;

   @Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true)
   private void never$clampUnfocusedFps(CallbackInfoReturnable<Integer> cir) {
      if (this.minecraft != null && !this.minecraft.isWindowActive()) {
         Optimizations opt = Optimizations.getInstance();
         if (opt != null && opt.isUnfocusedLimitEnabled()) {
            int current = cir.getReturnValue();
            int limit = opt.getUnfocusedFps();
            if (current <= 0 || current > limit) {
               cir.setReturnValue(limit);
            }
         }
      }
   }
}
