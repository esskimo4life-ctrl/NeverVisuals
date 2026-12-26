package dev.nevervisuals.mixins;

import dev.nevervisuals.implement.features.modules.client.Optimizations;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WeatherEffectRenderer.class)
public class WeatherEffectRendererMixin {
   @Inject(method = "render", at = @At("HEAD"), cancellable = true)
   private void never$hideVanillaWeather(CallbackInfo ci) {
      Optimizations opt = Optimizations.getInstance();
      if (opt != null && opt.isReduceWeather()) {
         ci.cancel();
      }
   }
}
