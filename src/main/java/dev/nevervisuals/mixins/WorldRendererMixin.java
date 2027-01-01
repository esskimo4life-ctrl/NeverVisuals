package dev.nevervisuals.mixins;

import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.base.util.math.ProjectionUtil;
import dev.nevervisuals.base.util.render.HitRangeCircleRenderer;
import dev.nevervisuals.implement.features.modules.visuals.HitRange;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import dev.nevervisuals.base.util.render.atmosphere.AtmospherePostPipeline;
import dev.nevervisuals.base.util.render.atmosphere.PhysicalSnowMeshRenderer;
import dev.nevervisuals.base.util.render.atmosphere.StormLightningRenderer;
import dev.nevervisuals.base.util.render.entitymask.EntityMaskStateCache;
import dev.nevervisuals.base.util.render.cosmetics.PetWalker;
import dev.nevervisuals.base.util.render.targetesp.TargetDischargePipeline;
import dev.nevervisuals.base.util.render.world.WorldAtmospherePipeline;
import dev.nevervisuals.core.Main;
import dev.nevervisuals.implement.features.modules.cosmetics.Pet;
import dev.nevervisuals.implement.features.modules.effects.Afterimage;
import dev.nevervisuals.implement.features.modules.effects.ElytraTrails;
import dev.nevervisuals.implement.features.modules.effects.HitWaves;
import dev.nevervisuals.implement.features.modules.effects.ShootingStars;
import dev.nevervisuals.implement.features.modules.effects.Souls;
import dev.nevervisuals.implement.features.modules.effects.killeffects.KillEffectBridge;
import dev.nevervisuals.implement.features.modules.visuals.BlockHighLight;
import dev.nevervisuals.implement.features.modules.visuals.LootBeams;
import dev.nevervisuals.implement.features.modules.visuals.Trajectories;
import dev.nevervisuals.implement.features.modules.visuals.stylehub.StyleHubSkyRenderer;
import dev.nevervisuals.implement.features.modules.client.HolyWorldHelper;

@Mixin(LevelRenderer.class)
public abstract class WorldRendererMixin {
   @Shadow
   @Final
   private LevelRenderState levelRenderState;

   @ModifyVariable(method = "renderLevel", at = @At("HEAD"), argsOnly = true, ordinal = 0)
   private boolean never$disableVanillaBlockOutline(boolean renderBlockOutline) {
      BlockHighLight blockHighLight = BlockHighLight.getInstance();
      return blockHighLight != null && blockHighLight.isState() && !blockHighLight.mode.isSelected("Cubes") ? false : renderBlockOutline;
   }

   @Inject(method = "renderLevel", at = @At("HEAD"))
   private void never$onRenderHead(
      GraphicsResourceAllocator allocator,
      DeltaTracker tickCounter,
      boolean renderBlockOutline,
      net.minecraft.client.Camera camera,
      Matrix4f positionMatrix,
      Matrix4f projectionMatrix,
      Matrix4f cullingMatrix,
      GpuBufferSlice fogBuffer,
      Vector4f fogColor,
      boolean renderEntityOutlines,
      CallbackInfo ci
   ) {
      WorldAtmospherePipeline.captureLevelProjection(projectionMatrix);
      Frustum frustum = new Frustum(positionMatrix, cullingMatrix);
      Vec3 eye = camera.position();
      frustum.prepare(eye.x, eye.y, eye.z);
      ProjectionUtil.setCurrentFrustum(frustum);
      AtmospherePostPipeline.prepareFrame(Minecraft.getInstance(), tickCounter.getGameTimeDeltaPartialTick(false));
   }

   @Inject(method = "addCloudsPass", at = @At("HEAD"), cancellable = true)
   private void never$cancelVanillaClouds(
      FrameGraphBuilder graph,
      CloudStatus cloudStatus,
      Vec3 cameraPos,
      long seed,
      float tickProgress,
      int color,
      float cloudHeight,
      CallbackInfo ci
   ) {
      if (AtmospherePostPipeline.shouldHideVanillaClouds() || StyleHubSkyRenderer.isCustomSkyActive()) {
         ci.cancel();
      }
   }

   @Inject(method = "renderLevel", at = @At("RETURN"))
   private void never$onRenderReturn(
      GraphicsResourceAllocator allocator,
      DeltaTracker tickCounter,
      boolean renderBlockOutline,
      net.minecraft.client.Camera camera,
      Matrix4f positionMatrix,
      Matrix4f projectionMatrix,
      Matrix4f cullingMatrix,
      GpuBufferSlice fogBuffer,
      Vector4f fogColor,
      boolean renderEntityOutlines,
      CallbackInfo ci
   ) {
      float partial = tickCounter.getGameTimeDeltaPartialTick(false);
      CameraRenderState cameraState = this.levelRenderState.cameraRenderState;
      Matrix4f resolvedProj = projectionMatrix;
      AtmospherePostPipeline.render(
         this.levelRenderState,
         cameraState,
         positionMatrix,
         projectionMatrix,
         fogColor,
         partial
      );
      WorldAtmospherePipeline.render(this.levelRenderState, cameraState, fogColor, partial);
      if (resolvedProj != null) {
         TargetDischargePipeline.render(this.levelRenderState, cameraState, positionMatrix, resolvedProj);
      }
      KillEffectBridge.renderGpu(cameraState, new Matrix4f(positionMatrix), projectionMatrix);
      Main.dispatchWorldRender(cameraState, new Matrix4f(positionMatrix), projectionMatrix, tickCounter);
   }

   @Inject(method = "submitEntities", at = @At("HEAD"))
   private void never$captureEntityEspStates(PoseStack poseStack, LevelRenderState state, SubmitNodeCollector collector, CallbackInfo ci) {
      EntityMaskStateCache.capture(state.entityRenderStates);
   }

   @Inject(method = "submitEntities", at = @At("TAIL"))
   private void never$submitFirstPersonPet(PoseStack poseStack, LevelRenderState state, SubmitNodeCollector collector, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return;
      }
      Vec3 camPos = mc.gameRenderer.getMainCamera().position();
      Pet pet = Pet.getInstance();
      if (pet != null && pet.isEnabled() && !mc.gameRenderer.getMainCamera().isDetached()) {
         float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
         PetWalker.submitWorld(mc.player, pet.toCosmeticData(), poseStack, collector, camPos, partial);
      }
      Afterimage afterimage = Afterimage.getInstance();
      if (afterimage != null && afterimage.isEnabled()) {
         afterimage.submitWorld(poseStack, collector, camPos);
      }
      HitWaves hitWaves = HitWaves.getInstance();
      if (hitWaves != null && hitWaves.isEnabled()) {
         hitWaves.submitWorld(poseStack, collector, camPos);
      }
      Souls souls = Souls.getInstance();
      if (souls != null && souls.isEnabled()) {
         souls.submitWorld(poseStack, collector, camPos);
      }
      HolyWorldHelper hwHelper = HolyWorldHelper.getInstance();
      if (hwHelper != null && hwHelper.isEnabled()) {
         hwHelper.submitWorld(poseStack, collector, camPos);
      }
      ElytraTrails elytraTrails = ElytraTrails.getInstance();
      if (elytraTrails != null && elytraTrails.isEnabled()) {
         elytraTrails.submitWorld(poseStack, collector, camPos);
      }
      ShootingStars shootingStars = ShootingStars.getInstance();
      if (shootingStars != null && shootingStars.isEnabled()) {
         shootingStars.submitWorld(poseStack, collector, camPos);
      }
      dev.nevervisuals.implement.features.modules.effects.WorldSprays worldSprays =
         dev.nevervisuals.implement.features.modules.effects.WorldSprays.getInstance();
      if (worldSprays != null && worldSprays.isEnabled()) {
         worldSprays.submitWorld(poseStack, collector, camPos);
      }
      KillEffectBridge.submitEntities(poseStack, collector, state.cameraRenderState);
      StormLightningRenderer.tickAndSubmit(poseStack, collector, camPos);
      PhysicalSnowMeshRenderer.submitWorld(poseStack, collector, camPos);
      Trajectories trajectories = Trajectories.getInstance();
      if (trajectories != null && trajectories.isEnabled()) {
         trajectories.submitWorld(poseStack, collector, camPos);
      }
      LootBeams lootBeams = LootBeams.getInstance();
      if (lootBeams != null && lootBeams.isEnabled()) {
         lootBeams.submitWorld(poseStack, collector, camPos);
      }
      HitRange hitRange = HitRange.getInstance();
      if (hitRange != null && hitRange.isEnabled()) {
         if (hitRange.showSelf.isValue()) {
            if (mc.getEntityRenderDispatcher().extractEntity(mc.player, 0.0F) instanceof AvatarRenderState avatar) {
               poseStack.pushPose();
               poseStack.translate(HitRange.playerPos);
               collector.submitCustomGeometry(poseStack, HitRangeCircleRenderer.getCurrentType(hitRange, avatar), (pose, vc) ->
                  HitRangeCircleRenderer.drawCircle(hitRange, pose, vc, avatar)
               );
               poseStack.popPose();
            }
         }
      }
   }
}
