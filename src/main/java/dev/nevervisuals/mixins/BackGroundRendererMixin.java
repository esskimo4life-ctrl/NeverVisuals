package dev.nevervisuals.mixins;

import java.nio.ByteBuffer;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import dev.nevervisuals.base.util.render.atmosphere.AtmospherePostPipeline;
import dev.nevervisuals.implement.features.modules.world.Atmosphere;
import dev.nevervisuals.implement.features.modules.world.Fog;

@Mixin(FogRenderer.class)
public abstract class BackGroundRendererMixin {
   @Shadow
   protected abstract void updateBuffer(ByteBuffer buffer, int offset, Vector4f fogColor, float environmentalStart, float environmentalEnd, float renderDistanceStart, float renderDistanceEnd, float skyEnd, float cloudEnd);

   @Redirect(
      method = "setupFog(Lnet/minecraft/client/Camera;ILnet/minecraft/client/DeltaTracker;FLnet/minecraft/client/multiplayer/ClientLevel;)Lorg/joml/Vector4f;",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/fog/FogRenderer;updateBuffer(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V"
      )
   )
   private void never$modifyFogBeforeUpload(
      FogRenderer instance,
      ByteBuffer buffer,
      int offset,
      Vector4f fogColor,
      float environmentalStart,
      float environmentalEnd,
      float renderDistanceStart,
      float renderDistanceEnd,
      float skyEnd,
      float cloudEnd,
      Camera camera,
      int viewDistance,
      DeltaTracker tickCounter,
      float skyDarkness,
      ClientLevel world
   ) {
      FogData fogData = new FogData();
      fogData.environmentalStart = environmentalStart;
      fogData.environmentalEnd = environmentalEnd;
      fogData.renderDistanceStart = renderDistanceStart;
      fogData.renderDistanceEnd = renderDistanceEnd;
      fogData.skyEnd = skyEnd;
      fogData.cloudEnd = cloudEnd;

      Fog fog = Fog.getInstance();
      if (fog != null) {
         boolean inFluid = camera.getFluidInCamera() != FogType.NONE && !fog.affectFluids.isValue();
         boolean blind = !fog.clearBlindness.isValue()
            && camera.entity() instanceof LivingEntity living
            && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS));
         if (!inFluid && !blind) {
            fog.applyToFogData(fogData, fogColor, viewDistance * 16.0F);
         }
      }

      Atmosphere atmosphere = Atmosphere.getInstance();
      if (atmosphere != null && atmosphere.isEnabled() && camera.getFluidInCamera() == FogType.NONE) {
         AtmospherePostPipeline.captureTerrainFog(fogData, fogColor, viewDistance * 16.0F);
         atmosphere.applyTerrainFogColor(fogData, fogColor, viewDistance * 16.0F);
      }

      this.updateBuffer(
         buffer,
         offset,
         fogColor,
         fogData.environmentalStart,
         fogData.environmentalEnd,
         fogData.renderDistanceStart,
         fogData.renderDistanceEnd,
         fogData.skyEnd,
         fogData.cloudEnd
      );
   }
}
