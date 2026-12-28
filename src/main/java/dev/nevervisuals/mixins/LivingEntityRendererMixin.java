package dev.nevervisuals.mixins;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.nevervisuals.base.util.render.HitRangeCircleRenderer;
import dev.nevervisuals.base.util.render.entitymask.EntityMaskRenderer;
import dev.nevervisuals.implement.features.modules.cosmetics.figura.FiguraAvatarLayer;
import dev.nevervisuals.implement.features.modules.visuals.HitRange;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
   @Inject(
      method = "getRenderType(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;ZZZ)Lnet/minecraft/client/renderer/rendertype/RenderType;",
      at = @At("HEAD"),
      cancellable = true
   )
   private void never$hideVanillaBodyForFigura(
      LivingEntityRenderState state, boolean bodyVisible, boolean translucent, boolean glowing, CallbackInfoReturnable<RenderType> cir
   ) {
      if (state instanceof AvatarRenderState avatar && FiguraAvatarLayer.shouldUseNativeAvatar(avatar.id)) {
         cir.setReturnValue(null);
      }
   }

   @Inject(
      method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
      at = @At("TAIL")
   )
   private void never$renderHitRange(
      LivingEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState, CallbackInfo ci
   ) {
      if (!(state instanceof AvatarRenderState avatar) || EntityMaskRenderer.isSuppressHitRange()) {
         return;
      }
      HitRange mod = HitRange.getInstance();
      LocalPlayer player = Minecraft.getInstance().player;
      if (mod == null || !mod.isEnabled() || player == null || player.getId() == avatar.id) {
         return;
      }
      Vec3 entityPos = new Vec3(state.x, state.y, state.z);
      if (!entityPos.closerThan(player.position(), mod.maxDistance.getValue())) {
         return;
      }
      if (mod.nearestOnly.isValue() && (HitRange.nearestTarget == null || HitRange.nearestTarget.getId() != avatar.id)) {
         return;
      }
      if (avatar.deathTime > 0.0F || avatar.isInvisibleToPlayer || avatar.bedOrientation != null) {
         return;
      }
      collector.submitCustomGeometry(poseStack, HitRangeCircleRenderer.getCurrentType(mod, avatar), (pose, vc) ->
         HitRangeCircleRenderer.drawCircle(mod, pose, vc, avatar)
      );
   }
}
