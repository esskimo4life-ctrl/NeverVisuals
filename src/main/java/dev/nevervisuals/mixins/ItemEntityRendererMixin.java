package dev.nevervisuals.mixins;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemClusterRenderState;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.implement.features.modules.visuals.ItemPhysics;

@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin {
   @Shadow
   @Final
   private RandomSource random;

   @Shadow
   public static void submitMultipleFromCount(PoseStack matrices, SubmitNodeCollector queue, int light, ItemClusterRenderState state, RandomSource random) {
   }

   @Inject(
      method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void onSubmit(ItemEntityRenderState state, PoseStack matrices, SubmitNodeCollector queue, CameraRenderState cameraState, CallbackInfo ci) {
      ItemPhysics physics = ItemPhysics.getInstance();
      if (physics == null || !physics.isEnabled() || state.item.isEmpty()) {
         return;
      }

      matrices.pushPose();
      float s = physics.scale.getValue();
      matrices.translate(0.0F, 0.04F * s, 0.0F);
      matrices.mulPose(Axis.XP.rotationDegrees(90.0F));
      float baseAngle = (state.seed % 360) + (physics.mode.isSelected("Spin") || physics.mode.isSelected("Never")
         ? (System.currentTimeMillis() % 36000L) / 25.0F * physics.spinSpeed.getValue()
         : 0.0F);
      matrices.mulPose(Axis.ZP.rotationDegrees(baseAngle));
      matrices.scale(s, s, s);
      this.random.setSeed(state.seed);
      submitMultipleFromCount(matrices, queue, state.lightCoords, state, this.random);
      matrices.popPose();
      ci.cancel();
   }
}
