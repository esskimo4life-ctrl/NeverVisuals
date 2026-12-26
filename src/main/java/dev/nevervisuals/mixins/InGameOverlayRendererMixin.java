package dev.nevervisuals.mixins;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.implement.features.modules.visuals.NoRender;

@Mixin(ScreenEffectRenderer.class)
public class InGameOverlayRendererMixin {
   @Inject(
      method = "renderFire(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private static void cancelFireOverlay(PoseStack matrices, net.minecraft.client.renderer.MultiBufferSource queue, TextureAtlasSprite sprite, CallbackInfo ci) {
      NoRender noRender = NoRender.getInstance();
      if (noRender != null && noRender.shouldCancel("Fire")) {
         ci.cancel();
      }
   }

   @Inject(method = "renderItemActivationAnimation", at = @At("HEAD"), cancellable = true)
   private void cancelTotemOverlay(PoseStack matrices, float tickDelta, SubmitNodeCollector queue, CallbackInfo ci) {
      NoRender noRender = NoRender.getInstance();
      if (noRender != null && noRender.shouldCancel("TotemOverlay")) {
         ci.cancel();
      }
   }

   @Inject(method = "renderWater", at = @At("HEAD"), cancellable = true)
   private static void cancelWaterOverlay(Minecraft client, PoseStack matrices, net.minecraft.client.renderer.MultiBufferSource queue, CallbackInfo ci) {
      NoRender noRender = NoRender.getInstance();
      if (noRender != null && noRender.shouldCancel("WaterOverlay")) {
         ci.cancel();
      }
   }

   @Inject(method = "renderTex", at = @At("HEAD"), cancellable = true)
   private static void cancelBlockOverlay(TextureAtlasSprite sprite, PoseStack matrices, net.minecraft.client.renderer.MultiBufferSource queue, CallbackInfo ci) {
      NoRender noRender = NoRender.getInstance();
      if (noRender != null && noRender.shouldCancel("Pumpkin")) {
         ci.cancel();
      }
   }
}
