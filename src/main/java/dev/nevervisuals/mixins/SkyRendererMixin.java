package dev.nevervisuals.mixins;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.SkyRenderState;
import net.minecraft.world.level.MoonPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.base.util.render.world.WorldThemeVisuals;
import dev.nevervisuals.implement.features.modules.visuals.stylehub.StyleHubSkyRenderer;

@Mixin(SkyRenderer.class)
public class SkyRendererMixin {
   @Inject(method = "extractRenderState", at = @At("RETURN"))
   private void never$applyAtmosphereSky(ClientLevel level, float partialTick, Camera camera, SkyRenderState state, CallbackInfo ci) {
      WorldThemeVisuals.tintSky(state);
   }

   @Inject(method = "renderSkyDisc", at = @At("HEAD"), cancellable = true)
   private void never$renderStyleHubSky(int skyColor, CallbackInfo ci) {
      if (StyleHubSkyRenderer.renderCustomSky()) {
         ci.cancel();
      } else if (dev.nevervisuals.base.util.render.world.LexoraSkyRenderer.renderCustomSky()) {
         ci.cancel();
      }
   }

   @Inject(method = "renderDarkDisc", at = @At("HEAD"), cancellable = true)
   private void never$hideDarkDiscForStyleHubSky(CallbackInfo ci) {
      if (StyleHubSkyRenderer.isCustomSkyActive() || dev.nevervisuals.base.util.render.world.LexoraSkyRenderer.isCustomSkyActive()) {
         ci.cancel();
      }
   }

   @Inject(method = "renderSunriseAndSunset", at = @At("HEAD"), cancellable = true)
   private void never$hideSunriseForStyleHubSky(PoseStack poseStack, float sunAngle, int sunriseColor, CallbackInfo ci) {
      if (StyleHubSkyRenderer.isCustomSkyActive() || dev.nevervisuals.base.util.render.world.LexoraSkyRenderer.isCustomSkyActive()) {
         ci.cancel();
      }
   }

   @Inject(method = "renderSunMoonAndStars", at = @At("HEAD"), cancellable = true)
   private void never$hideCelestialsForStyleHubSky(
      PoseStack poseStack,
      float sunAngle,
      float moonAngle,
      float starAngle,
      MoonPhase moonPhase,
      float rainBrightness,
      float starBrightness,
      CallbackInfo ci
   ) {
      if (StyleHubSkyRenderer.shouldHideVanillaCelestials() || dev.nevervisuals.base.util.render.world.LexoraSkyRenderer.isCustomSkyActive()) {
         ci.cancel();
      }
   }
}
