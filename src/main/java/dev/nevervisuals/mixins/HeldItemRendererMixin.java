package dev.nevervisuals.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.event.events.item.HandAnimationEvent;
import dev.nevervisuals.api.event.events.item.HandOffsetEvent;
import dev.nevervisuals.api.event.events.item.HandScaleEvent;

@Mixin(ItemInHandRenderer.class)
public abstract class HeldItemRendererMixin {
   @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = Shift.AFTER))
   private void onRenderFirstPersonItem(
      AbstractClientPlayer player,
      float tickDelta,
      float pitch,
      InteractionHand hand,
      float swingProgress,
      ItemStack stack,
      float equipProgress,
      PoseStack matrices,
      SubmitNodeCollector orderedRenderCommandQueue,
      int light,
      CallbackInfo ci
   ) {
      HandOffsetEvent offsetEvent = new HandOffsetEvent(matrices, stack, hand);
      EventManager.callEvent(offsetEvent);
   }

   @WrapOperation(
      method = "renderArmWithItem",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"
      )
   )
   private void onRenderItem(
      ItemInHandRenderer instance,
      LivingEntity entity,
      ItemStack stack,
      ItemDisplayContext mode,
      PoseStack matrices,
      SubmitNodeCollector orderedRenderCommandQueue,
      int light,
      Operation<Void> original,
      @Local(ordinal = 0, argsOnly = true) InteractionHand hand,
      @Local(ordinal = 2, argsOnly = true) float swingProgress
   ) {
      HandScaleEvent scaleEvent = new HandScaleEvent(matrices, stack, hand);
      EventManager.callEvent(scaleEvent);
      if (scaleEvent.getScale() != 1.0F) {
         matrices.pushPose();
         float scale = scaleEvent.getScale();
         matrices.scale(scale, scale, scale);
         if (!dev.nevervisuals.base.util.render.cosmetics.CustomTotemRenderer.renderFirstPerson(
               entity, stack, mode, hand, matrices, orderedRenderCommandQueue, light
            )) {
            original.call(new Object[]{instance, entity, stack, mode, matrices, orderedRenderCommandQueue, light});
            dev.nevervisuals.base.util.render.cosmetics.WeaponCharmRenderer.renderInHand(
               entity, stack, mode, hand, swingProgress, matrices, orderedRenderCommandQueue, light
            );
         }
         matrices.popPose();
      } else {
         if (!dev.nevervisuals.base.util.render.cosmetics.CustomTotemRenderer.renderFirstPerson(
               entity, stack, mode, hand, matrices, orderedRenderCommandQueue, light
            )) {
            original.call(new Object[]{instance, entity, stack, mode, matrices, orderedRenderCommandQueue, light});
            dev.nevervisuals.base.util.render.cosmetics.WeaponCharmRenderer.renderInHand(
               entity, stack, mode, hand, swingProgress, matrices, orderedRenderCommandQueue, light
            );
         }
      }
   }

   @WrapOperation(
      method = "renderArmWithItem",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;swingArm(FLcom/mojang/blaze3d/vertex/PoseStack;ILnet/minecraft/world/entity/HumanoidArm;)V",
         ordinal = 2
      )
   )
   private void onSwingArmMainHand(
      ItemInHandRenderer instance,
      float swingProgress,
      PoseStack matrices,
      int armX,
      HumanoidArm arm,
      Operation<Void> original,
      @Local(ordinal = 0, argsOnly = true) AbstractClientPlayer player,
      @Local(ordinal = 0, argsOnly = true) InteractionHand hand,
      @Local(ordinal = 3, argsOnly = true) float equipProgress
   ) {
      int i = arm == HumanoidArm.RIGHT ? 1 : -1;
      float baseY = -0.52F + equipProgress * -0.6F;
      var swingEditor = dev.nevervisuals.implement.features.modules.visuals.SwingEditor.getInstance();
      if (swingEditor != null && swingEditor.isEnabled()) {
         var mgr = dev.nevervisuals.implement.features.modules.visuals.swinganim.SwingManager.getInstance();
         mgr.setSwingBack(swingEditor.swingBack.isValue());
         mgr.setSpeed(swingEditor.speed.getValue());
         mgr.applyToPose(matrices, swingProgress, arm);
         return;
      }
      matrices.translate(-i * 0.56F, -baseY, 0.72F);
      HandAnimationEvent event = new HandAnimationEvent(matrices, hand, swingProgress);
      EventManager.callEvent(event);
      if (!event.isCancelled()) {
         matrices.translate(i * 0.56F, baseY, -0.72F);
         original.call(new Object[]{instance, swingProgress, matrices, armX, arm});
      }
   }
}
