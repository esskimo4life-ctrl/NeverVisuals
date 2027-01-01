package dev.nevervisuals.mixins;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.CameraRenderState;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import dev.nevervisuals.base.util.render.world.WorldSaturationRenderer;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.api.system.shape.implement.Blur;
import dev.nevervisuals.base.util.render.atmosphere.AtmospherePostPipeline;
import dev.nevervisuals.base.util.render.compat.GuiRenderFlusher;
import dev.nevervisuals.base.util.render.compat.LegacyShaderProgram;
import dev.nevervisuals.base.util.render.compat.RawGlState;
import dev.nevervisuals.base.util.render.motionblur.MotionBlurEngine;
import dev.nevervisuals.base.util.render.targetesp.TargetDischargePipeline;
import dev.nevervisuals.base.util.render.world.WorldAtmospherePipeline;
import dev.nevervisuals.implement.features.modules.visuals.NoRender;
import dev.nevervisuals.implement.menu.MenuScreen;

@Mixin(value = GameRenderer.class, priority = 1001)
public abstract class GameRendererMixin implements GuiRenderFlusher {
   @Shadow
   @Final
   private Minecraft minecraft;
   @Shadow
   @Final
   private GuiRenderer guiRenderer;
   @Shadow @Final private net.minecraft.client.renderer.fog.FogRenderer fogRenderer;
   @Shadow @Final private net.minecraft.client.renderer.texture.OverlayTexture overlayTexture;

   @Override
   public void never$flushExtractedGui() {
      this.guiRenderer.render(this.fogRenderer.getBuffer(net.minecraft.client.renderer.fog.FogRenderer.FogMode.NONE));
   }

   @Inject(method = "render", at = @At("HEAD"))
   private void never$startFrame(CallbackInfo ci) {
      Blur.nextFrame();
      dev.nevervisuals.base.util.render.EnchantGlintEngine.syncFrame();
      if (this.overlayTexture instanceof dev.nevervisuals.api.accessor.IHitColorOverlay hitOverlay) {
         hitOverlay.never$syncHitColor();
      }
   }

   @Inject(method = "displayItemActivation", at = @At("HEAD"))
   private void never$onTotemActivation(net.minecraft.world.item.ItemStack stack, CallbackInfo ci) {
      if (stack != null && stack.is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING)) {
         dev.nevervisuals.base.util.render.cosmetics.CustomTotemRenderer.onTotemPop();
         dev.nevervisuals.implement.features.modules.hud.SessionAchievements.onTotemPop();
      }
   }

   @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
   private void onCalculateFov(net.minecraft.client.Camera camera, float f, boolean useFov, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Float> cir) {
      float mult = 1.0F;
      var zoom = dev.nevervisuals.implement.features.modules.visuals.Zoom.getInstance();
      if (zoom != null && zoom.isEnabled()) {
         mult *= zoom.getFovMultiplier();
      }
      var dynCam = dev.nevervisuals.implement.features.modules.visuals.DynamicCamera.getInstance();
      if (dynCam != null && dynCam.isEnabled()) {
         mult *= dynCam.getFovMultiplier();
      }
      if (Math.abs(mult - 1.0F) > 0.001F) {
         cir.setReturnValue(cir.getReturnValue() * mult);
      }
   }

   @Inject(method = "renderLevel", at = @At("RETURN"))
   public void afterRenderLevel(DeltaTracker tickCounter, CallbackInfo ci) {
      MotionBlurEngine.applyDeferredTemporalBlur();
      MotionBlurEngine.clearFrameAllocator();
      WorldSaturationRenderer.filter(this.minecraft,false);
   }

   @Inject(method = "render", at = @At("RETURN"))
   private void never$gradeGui(CallbackInfo ci) {
      WorldSaturationRenderer.filter(this.minecraft,true);
   }

   @Inject(method = "renderItemInHand", at = @At("HEAD"))
   private void never$beforeHandShader(float partialTick, boolean sleeping, Matrix4f modelViewMatrix, CallbackInfo ci) {
      dev.nevervisuals.base.util.render.handshader.HandShaderEngine.onBeforeHandRender();
   }

   @Inject(method = "renderItemInHand", at = @At("RETURN"))
   private void never$afterHandShader(float partialTick, boolean sleeping, Matrix4f modelViewMatrix, CallbackInfo ci) {
      dev.nevervisuals.base.util.render.handshader.HandShaderEngine.onAfterHandRender();
   }

   @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
   private void onBobHurt(PoseStack poseStack, float partialTick, CallbackInfo ci) {
      var dynCam = dev.nevervisuals.implement.features.modules.visuals.DynamicCamera.getInstance();
      if (dynCam != null && dynCam.isEnabled()) {
         dynCam.applyViewPhysics(poseStack, partialTick);
      }
      NoRender noRender = NoRender.getInstance();
      if (noRender != null && noRender.shouldCancel("HurtCam")) {
         ci.cancel();
      }
   }

   @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
   private void onBobView(PoseStack poseStack, float partialTick, CallbackInfo ci) {
      NoRender noRender = NoRender.getInstance();
      if (noRender != null && noRender.shouldCancel("ViewBob")) {
         ci.cancel();
      }
   }

   @Inject(method = "close", at = @At("HEAD"))
   private void never$releasePipelines(CallbackInfo ci) {
      AtmospherePostPipeline.release();
      WorldSaturationRenderer.closeFilter();
      TargetDischargePipeline.release();
   }
}
