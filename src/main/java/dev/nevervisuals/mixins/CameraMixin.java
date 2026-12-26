package dev.nevervisuals.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.event.events.render.CameraRollEvent;
import dev.nevervisuals.implement.features.modules.visuals.CustomF5;
import dev.nevervisuals.implement.features.modules.visuals.FreeLook;
import dev.nevervisuals.implement.features.modules.visuals.Zoom;

@Mixin(Camera.class)
public class CameraMixin {
   @Shadow
   private Quaternionf rotation;
   @Shadow
   private Vector3f forwards;
   @Shadow
   private Vector3f up;
   @Shadow
   private Vector3f left;

   @WrapOperation(
      method = "setup",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F")
   )
   private float modifyCameraYaw(Entity entity, float partialTick, Operation<Float> original) {
      float yaw = original.call(entity, partialTick);
      FreeLook freeLook = FreeLook.getInstance();
      return freeLook != null && freeLook.isEnabled() ? freeLook.resolveCameraYaw(yaw) : yaw;
   }

   @WrapOperation(
      method = "setup",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F")
   )
   private float modifyCameraPitch(Entity entity, float partialTick, Operation<Float> original) {
      float pitch = original.call(entity, partialTick);
      FreeLook freeLook = FreeLook.getInstance();
      return freeLook != null && freeLook.isEnabled() ? freeLook.resolveCameraPitch(pitch) : pitch;
   }

   @Inject(method = "setRotation", at = @At("TAIL"))
   private void onSetRotation(float yaw, float pitch, CallbackInfo ci) {
      CameraRollEvent event = CameraRollEvent.INSTANCE.set(yaw, pitch, 0.0F);
      EventManager.callEvent(event);
      float roll = event.getRoll();
      if (roll != 0.0F) {
         float yawRad = (180.0F - yaw) * (float) (Math.PI / 180.0);
         float pitchRad = -pitch * (float) (Math.PI / 180.0);
         float rollRad = roll * (float) (Math.PI / 180.0);
         this.rotation.identity();
         this.rotation.rotateY(yawRad);
         this.rotation.rotateX(pitchRad);
         this.rotation.rotateZ(rollRad);
         this.forwards.set(0.0F, 0.0F, 1.0F).rotate(this.rotation);
         this.up.set(0.0F, 1.0F, 0.0F).rotate(this.rotation);
         this.left.set(1.0F, 0.0F, 0.0F).rotate(this.rotation);
      }
   }

   @ModifyVariable(method = "getMaxZoom(F)F", at = @At("HEAD"), argsOnly = true)
   private float modifyCameraDistance(float maxZoom) {
      CustomF5 customF5 = CustomF5.getInstance();
      if (customF5 != null && customF5.isEnabled()) {
         return customF5.getCameraDistance();
      }
      return maxZoom;
   }

   @Inject(method = "getMaxZoom(F)F", at = @At("HEAD"), cancellable = true)
   private void onGetMaxZoom(float maxZoom, CallbackInfoReturnable<Float> cir) {
      CustomF5 customF5 = CustomF5.getInstance();
      if (customF5 != null && customF5.isEnabled() && customF5.isNoClip()) {
         cir.setReturnValue(maxZoom);
      }
   }
}
