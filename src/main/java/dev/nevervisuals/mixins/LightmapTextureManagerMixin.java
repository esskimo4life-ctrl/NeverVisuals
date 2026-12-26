package dev.nevervisuals.mixins;

import net.minecraft.client.renderer.LightTexture;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.event.events.render.LightmapUpdateEvent;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.render.world.WorldThemeVisuals;
import dev.nevervisuals.implement.features.modules.world.Bright;
import dev.nevervisuals.implement.features.modules.world.Light;

@Mixin(LightTexture.class)
public class LightmapTextureManagerMixin {
   @Shadow
   private boolean updateLightTexture;
   @Unique
   private boolean never$prevBrightActive;
   @Unique
   private boolean never$prevLightActive;
   @Unique
   private final Vector3f cachedSkyLightVec = new Vector3f();
   @Unique
   private final Vector3f cachedAmbientVec = new Vector3f();

   @Inject(method = "updateLightTexture(F)V", at = @At("HEAD"))
   private void never$forceUpdateAndDispatch(float partialTicks, CallbackInfo ci) {
      Bright bright = Bright.getInstance();
      Light light = Light.getInstance();
      boolean brightActive = bright != null && bright.isState();
      boolean lightActive = light != null && light.isState();
      boolean themeChanged = WorldThemeVisuals.pollLightmapUpdateNeeded();
      if (brightActive || lightActive || brightActive != this.never$prevBrightActive || lightActive != this.never$prevLightActive || themeChanged) {
         this.updateLightTexture = true;
      }
      this.never$prevBrightActive = brightActive;
      this.never$prevLightActive = lightActive;
      EventManager.callEvent(LightmapUpdateEvent.INSTANCE.set((LightTexture)(Object)this));
   }

   @Redirect(
      method = "updateLightTexture(F)V",
      at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F")
   )
   private float never$applyBrightGamma(float zero, float vanillaBrightness) {
      float brightness = Math.max(zero, vanillaBrightness);
      Bright bright = Bright.getInstance();
      if (bright != null && bright.isState()) {
         return Math.max(brightness, bright.getBrightSetting().getValue() * 10.0F);
      }
      return brightness;
   }

   @ModifyArg(
      method = "updateLightTexture(F)V",
      at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putVec3(Lorg/joml/Vector3fc;)Lcom/mojang/blaze3d/buffers/Std140Builder;", ordinal = 0),
      index = 0
   )
   private Vector3fc never$modifySkyLightColor(Vector3fc skyColor) {
      Vector3fc current = skyColor;
      Light light = Light.getInstance();
      if (light != null && light.isState()) {
         int color = light.getUseCustomLightColor().isValue() ? light.getLightColor().getColor() : ColorUtil.getClientColor();
         this.cachedSkyLightVec.set(ColorUtil.redf(color), ColorUtil.greenf(color), ColorUtil.bluef(color));
         current = this.cachedSkyLightVec;
      }
      return WorldThemeVisuals.tintSkyLightColor(current);
   }

   @ModifyArg(
      method = "updateLightTexture(F)V",
      at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putVec3(Lorg/joml/Vector3fc;)Lcom/mojang/blaze3d/buffers/Std140Builder;", ordinal = 1),
      index = 0
   )
   private Vector3fc never$modifyAmbientColor(Vector3fc ambientColor) {
      Vector3fc current = ambientColor;
      Light light = Light.getInstance();
      if (light != null && light.isState()) {
         int color = light.getUseCustomLightColor().isValue() ? light.getLightColor().getColor() : ColorUtil.getClientColor();
         this.cachedAmbientVec.set(ColorUtil.redf(color), ColorUtil.greenf(color), ColorUtil.bluef(color));
         current = this.cachedAmbientVec;
      }
      return WorldThemeVisuals.tintAmbientColor(current);
   }
}
