package dev.nevervisuals.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.nevervisuals.base.util.render.cosmetics.CustomTotemRenderer;
import dev.nevervisuals.base.util.render.cosmetics.WeaponCharmRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
   @WrapOperation(
      method = "submitArmWithItem(Lnet/minecraft/client/renderer/entity/state/ArmedEntityRenderState;Lnet/minecraft/client/renderer/item/ItemStackRenderState;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"
      )
   )
   private void never$render3DHandCosmetics(
      ItemStackRenderState instance,
      PoseStack matrices,
      SubmitNodeCollector queue,
      int light,
      int overlay,
      int outlineColor,
      Operation<Void> original,
      @Local(argsOnly = true) ArmedEntityRenderState state,
      @Local(argsOnly = true) ItemStack stack,
      @Local(argsOnly = true) HumanoidArm arm
   ) {
      if (state instanceof AvatarRenderState avatar) {
         if (CustomTotemRenderer.renderThirdPerson(avatar, stack, arm, matrices, queue, light)) {
            return;
         }
         original.call(new Object[]{instance, matrices, queue, light, overlay, outlineColor});
         WeaponCharmRenderer.renderThirdPerson(avatar, stack, arm, matrices, queue, light);
      } else {
         original.call(new Object[]{instance, matrices, queue, light, overlay, outlineColor});
      }
   }
}
