package dev.nevervisuals.base.util.render.targetesp;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.render.TargetRenderer;
import dev.nevervisuals.base.util.render.entitymask.EntityMaskRenderer;
import dev.nevervisuals.base.util.render.entitymask.EntityMaskTargetMatcher;
import dev.nevervisuals.base.util.render.entitymask.EntityMaskDispatcherBridge;
import dev.nevervisuals.base.util.render.entitymask.EntityMaskStateCache;
import dev.nevervisuals.base.util.render.world.WorldAtmospherePipeline;
import dev.nevervisuals.base.util.render.world.WorldPostFx;
import dev.nevervisuals.base.util.render.world.WorldPostPipelines;
import dev.nevervisuals.implement.features.modules.visuals.FriendsTargetRender;
import dev.nevervisuals.implement.features.modules.visuals.TargetRender;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

/**
 * TargetESP GPU "Discharge" multi-pass silhouette shader.
 */
public final class TargetDischargePipeline {
   public record DischargeTarget(LivingEntity entity, float alpha, float red, int baseColor) {
   }

   private static final class EntityDischargeState {
      float rotation = 0.0F;
      float pulse = 0.0F;
      int lastHurtTime = 0;
      boolean lastDead = false;
      long lastUpdateNanos = 0L;
   }

   private static final float CAPTURE_SCALE = 0.75F;
   private static final float TAU = (float) (Math.PI * 2.0);
   private static final float SCAN_SPEED = 2.6179938F; // 150 deg/sec

   private static final int BLUR_UBO_SIZE = new Std140SizeCalculator().putVec4().get();
   private static final int DISCHARGE_UBO_SIZE = new Std140SizeCalculator().putVec4().putVec4().putVec4().putVec4().get();

   private static final Map<Integer, EntityDischargeState> STATES = new HashMap<>();
   private static final long START_NANOS = System.nanoTime();

   private static TextureTarget captureTarget;
   private static TextureTarget blurPrimary;
   private static TextureTarget blurSecondary;
   private static SubmitNodeStorage isolatedStorage;
   private static FeatureRenderDispatcher isolatedDispatcher;
   private static GpuBuffer blurUniforms;
   private static GpuBuffer dischargeUniforms;
   private static boolean failed = false;

   private TargetDischargePipeline() {
   }

   public static void render(
      LevelRenderState levelRenderState,
      CameraRenderState cameraState,
      Matrix4fc viewMatrix,
      Matrix4fc projectionMatrix
   ) {
      if (failed || levelRenderState == null || cameraState == null || !cameraState.initialized || projectionMatrix == null) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null || mc.player == null || mc.gameRenderer == null) {
         return;
      }

      List<DischargeTarget> targets = collectTargets();
      if (targets.isEmpty()) {
         STATES.clear();
         return;
      }

      List<EntityRenderState> cachedStates = EntityMaskStateCache.currentStates();
      if (cachedStates.isEmpty() || !(mc.getEntityRenderDispatcher() instanceof EntityMaskDispatcherBridge bridge)) {
         return;
      }

      RenderTarget mainTarget = mc.getMainRenderTarget();
      if (mainTarget == null || mainTarget.width <= 0 || mainTarget.height <= 0 || mainTarget.getColorTextureView() == null) {
         return;
      }

      try {
         ensureResources(mc, mainTarget.width, mainTarget.height);
         if (captureTarget == null || blurPrimary == null || blurSecondary == null || isolatedDispatcher == null) {
            return;
         }

         List<Entity> entityList = new ArrayList<>(targets.size());
         for (DischargeTarget dt : targets) {
            entityList.add(dt.entity());
         }

         mc.getEntityRenderDispatcher().prepare(
            mc.gameRenderer.getMainCamera(),
            mc.crosshairPickEntity != null ? mc.crosshairPickEntity : mc.player
         );

         PoseStack poseStack = new PoseStack();
         Matrix4f viewProj = new Matrix4f(projectionMatrix).mul(WorldAtmospherePipeline.resolveViewRotation(cameraState));
         long nowNanos = System.nanoTime();
         float shaderTime = ((nowNanos - START_NANOS) * 1.0E-9F) % 1000.0F;
         double depthClear = 1.0;

         Iterator<Map.Entry<Integer, EntityDischargeState>> stateIt = STATES.entrySet().iterator();
         while (stateIt.hasNext()) {
            int id = stateIt.next().getKey();
            boolean active = false;
            for (DischargeTarget dt : targets) {
               if (dt.entity().getId() == id) {
                  active = true;
                  break;
               }
            }
            if (!active) {
               stateIt.remove();
            }
         }

         GpuSampler linearSampler = WorldPostFx.linearSampler();
         GpuSampler nearestSampler = WorldPostFx.nearestSampler();

         for (DischargeTarget targetEntry : targets) {
            LivingEntity entity = targetEntry.entity();
            if (targetEntry.alpha() <= 0.01F) {
               continue;
            }

            EntityRenderState matchedState = findMatchingState(entity, cachedStates);
            if (matchedState == null) {
               continue;
            }

            EntityDischargeState animState = updateEntityState(entity, nowNanos);

            // 1. Render sharp RGB+A silhouette into captureTarget
            renderEntityCapture(levelRenderState, bridge, poseStack, matchedState, depthClear);

            // 2. Mask pass: convert alpha into RGB+A in blurPrimary
            WorldPostFx.pass("TargetESP Discharge Mask", WorldPostPipelines.TARGET_DISCHARGE_MASK, blurPrimary.getColorTextureView(), pass -> {
               pass.bindTexture("Sampler0", captureTarget.getColorTextureView(), nearestSampler);
            });

            // 3. Separable Gaussian blur pass (horizontal -> blurSecondary, vertical -> blurPrimary)
            Vec3 entityPos = MathUtil.interpolate(entity);
            Vec3 camPos = cameraState.pos;
            float dist = (float) Math.max(0.5, entityPos.add(0.0, entity.getBbHeight() * 0.5, 0.0).distanceTo(camPos));
            float pixelsPerBlock = Math.abs(projectionMatrix.m11()) * mainTarget.height / (2.0F * dist);
            float scaledBlurWorld = Math.abs(projectionMatrix.m11()) * mainTarget.height * 0.07F / (2.0F * dist);
            float blurRadius = Mth.clamp(scaledBlurWorld * 0.5F, 0.5F, 16.0F);

            WorldPostFx.writeUniforms(blurUniforms, BLUR_UBO_SIZE, b ->
               b.putVec4(1.0F / blurPrimary.width, 0.0F, blurRadius, 0.0F)
            );
            WorldPostFx.pass("TargetESP Discharge Blur H", WorldPostPipelines.TARGET_DISCHARGE_BLUR, blurSecondary.getColorTextureView(), pass -> {
               pass.setUniform("TargetDischargeBlurUniforms", blurUniforms);
               pass.bindTexture("Sampler0", blurPrimary.getColorTextureView(), linearSampler);
            });

            WorldPostFx.writeUniforms(blurUniforms, BLUR_UBO_SIZE, b ->
               b.putVec4(0.0F, 1.0F / blurSecondary.height, blurRadius, 0.0F)
            );
            WorldPostFx.pass("TargetESP Discharge Blur V", WorldPostPipelines.TARGET_DISCHARGE_BLUR, blurPrimary.getColorTextureView(), pass -> {
               pass.setUniform("TargetDischargeBlurUniforms", blurUniforms);
               pass.bindTexture("Sampler0", blurSecondary.getColorTextureView(), linearSampler);
            });

            // 4. Compute exact screen-space scan uniforms
            float height = Math.max(0.4F, entity.getBbHeight());
            float margin = Math.min(0.12F, height * 0.2F);
            float scanBottom = margin;
            float scanTop = height - margin;
            float scanFrac = 0.5F - 0.5F * Mth.cos(animState.rotation);
            float bandWorldY = Mth.lerp(scanFrac, scanBottom, scanTop);
            float bandDir = Mth.sin(animState.rotation);

            Vec3 relBase = entityPos.subtract(camPos);
            float[] centerUv = projectUv(viewProj, relBase.x, relBase.y + height * 0.5, relBase.z);
            if (centerUv == null) {
               continue;
            }
            float[] topUv = projectUv(viewProj, relBase.x, relBase.y + scanTop, relBase.z);
            float[] bottomUv = projectUv(viewProj, relBase.x, relBase.y + scanBottom, relBase.z);
            float[] bandUv = projectUv(viewProj, relBase.x, relBase.y + bandWorldY, relBase.z);

            float scale = Math.max(1.0E-4F, pixelsPerBlock / mainTarget.height);
            float aspect = (float) mainTarget.width / Math.max(1.0F, (float) mainTarget.height);
            float bandV = bandUv != null ? bandUv[1] : -1.0F;
            float scanSpan = (topUv != null && bottomUv != null) ? (topUv[1] - bottomUv[1]) : ((scanTop - scanBottom) * scale);
            float flash = Math.max(animState.pulse, targetEntry.red() * 0.65F);

            int rgb = targetEntry.baseColor();
            float r = ColorUtil.redf(rgb);
            float g = ColorUtil.greenf(rgb);
            float b = ColorUtil.bluef(rgb);
            float a = Mth.clamp(targetEntry.alpha(), 0.0F, 1.0F);

            WorldPostFx.writeUniforms(dischargeUniforms, DISCHARGE_UBO_SIZE, builder ->
               builder
                  .putVec4(shaderTime, flash, centerUv[0], centerUv[1])
                  .putVec4(scale, aspect, bandV, bandDir)
                  .putVec4(0.0F, animState.rotation, scanSpan, 0.0F)
                  .putVec4(r, g, b, a)
            );

            // 5. Final composite onto mainTarget
            WorldPostFx.pass("TargetESP Discharge Composite", WorldPostPipelines.TARGET_DISCHARGE_COMPOSITE, mainTarget.getColorTextureView(), pass -> {
               pass.setUniform("TargetDischargeUniforms", dischargeUniforms);
               pass.bindTexture("Sampler0", blurPrimary.getColorTextureView(), linearSampler);
               pass.bindTexture("Sampler1", captureTarget.getColorTextureView(), linearSampler);
            });
         }
      } catch (Throwable t) {
         failed = true;
         LoggerUtil.error("[NeverVisuals] TargetESP Discharge pipeline failed and was disabled: " + t.getMessage());
      }
   }

   private static List<DischargeTarget> collectTargets() {
      List<DischargeTarget> out = new ArrayList<>();
      TargetRender tr = TargetRender.getInstance();
      if (tr != null && tr.isEnabled() && "Discharge".equals(tr.getTargetRenderType().getSelected())) {
         tr.collectDischargeTargets(out);
      }
      FriendsTargetRender ftr = FriendsTargetRender.getInstance();
      if (ftr != null && ftr.isEnabled() && "Discharge".equals(ftr.getTargetEspType().getSelected())) {
         ftr.collectDischargeTargets(out);
      }
      return out;
   }

   private static EntityRenderState findMatchingState(LivingEntity entity, List<EntityRenderState> cachedStates) {
      List<Entity> single = List.of(entity);
      for (EntityRenderState s : cachedStates) {
         if (EntityMaskTargetMatcher.matchingTarget(s, single) == entity) {
            return s;
         }
      }
      return null;
   }

   private static EntityDischargeState updateEntityState(LivingEntity entity, long nowNanos) {
      EntityDischargeState st = STATES.computeIfAbsent(entity.getId(), k -> {
         EntityDischargeState created = new EntityDischargeState();
         created.lastUpdateNanos = nowNanos;
         created.lastHurtTime = entity.hurtTime;
         created.lastDead = entity.isDeadOrDying() || !entity.isAlive();
         return created;
      });
      float dt = st.lastUpdateNanos == 0L ? 0.016F : Math.min(0.05F, (nowNanos - st.lastUpdateNanos) * 1.0E-9F);
      st.lastUpdateNanos = nowNanos;

      boolean dead = entity.isDeadOrDying() || !entity.isAlive();
      if (entity.hurtTime > st.lastHurtTime || (dead && !st.lastDead)) {
         st.pulse = 1.0F;
      } else {
         st.pulse = Math.max(0.0F, st.pulse - dt * 3.2F);
      }
      st.lastHurtTime = entity.hurtTime;
      st.lastDead = dead;
      st.rotation = (st.rotation + dt * SCAN_SPEED * (1.0F + 2.0F * st.pulse)) % TAU;
      return st;
   }

   private static void renderEntityCapture(
      LevelRenderState levelRenderState,
      EntityMaskDispatcherBridge bridge,
      PoseStack poseStack,
      EntityRenderState state,
      double depthClear
   ) {
      var encoder = RenderSystem.getDevice().createCommandEncoder();
      encoder.clearColorAndDepthTextures(
         captureTarget.getColorTexture(),
         0,
         captureTarget.getDepthTexture(),
         depthClear
      );

      Component prevName = state.nameTag;
      boolean prevFire = state.displayFireAnimation;
      float prevShadow = state.shadowRadius;
      var prevLeash = state.leashStates;
      int prevOutline = state.outlineColor;

      SubmitNodeStorage storage = isolatedStorage;
      storage.clear();
      double camX = levelRenderState.cameraRenderState.pos.x();
      double camY = levelRenderState.cameraRenderState.pos.y();
      double camZ = levelRenderState.cameraRenderState.pos.z();
      GpuTextureView prevColor = RenderSystem.outputColorTextureOverride;
      GpuTextureView prevDepth = RenderSystem.outputDepthTextureOverride;
      Matrix4fStack mvStack = RenderSystem.getModelViewStack();
      boolean prevSuppress = EntityMaskRenderer.isSuppressHitRange();
      EntityMaskRenderer.setSuppressHitRange(true);

      try {
         state.nameTag = null;
         state.displayFireAnimation = false;
         state.shadowRadius = 0.0F;
         state.leashStates = null;
         state.outlineColor = 0;

         RenderSystem.outputColorTextureOverride = captureTarget.getColorTextureView();
         RenderSystem.outputDepthTextureOverride = captureTarget.getDepthTextureView();
         mvStack.pushMatrix();
         mvStack.mul(WorldAtmospherePipeline.resolveViewRotation(levelRenderState.cameraRenderState));

         bridge.submitForMask(
            state,
            levelRenderState.cameraRenderState,
            state.x - camX,
            state.y - camY,
            state.z - camZ,
            poseStack,
            storage
         );
         isolatedDispatcher.renderAllFeatures();
         isolatedDispatcher.endFrame();
      } finally {
         storage.clear();
         EntityMaskRenderer.setSuppressHitRange(prevSuppress);
         mvStack.popMatrix();
         RenderSystem.outputColorTextureOverride = prevColor;
         RenderSystem.outputDepthTextureOverride = prevDepth;
         state.nameTag = prevName;
         state.displayFireAnimation = prevFire;
         state.shadowRadius = prevShadow;
         state.leashStates = prevLeash;
         state.outlineColor = prevOutline;
      }
   }

   private static float[] projectUv(Matrix4f viewProj, double rx, double ry, double rz) {
      Vector4f clip = viewProj.transform(new Vector4f((float) rx, (float) ry, (float) rz, 1.0F));
      if (clip.w <= 1.0E-4F) {
         return null;
      }
      return new float[]{
         (clip.x / clip.w) * 0.5F + 0.5F,
         (clip.y / clip.w) * 0.5F + 0.5F
      };
   }

   private static void ensureResources(Minecraft mc, int mainW, int mainH) {
      if (isolatedStorage == null) {
         isolatedStorage = new SubmitNodeStorage();
      }
      if (isolatedDispatcher == null) {
         isolatedDispatcher = new FeatureRenderDispatcher(
            isolatedStorage,
            mc.getBlockRenderer(),
            mc.renderBuffers().bufferSource(),
            mc.getAtlasManager(),
            mc.renderBuffers().outlineBufferSource(),
            mc.renderBuffers().crumblingBufferSource(),
            mc.font
         );
      }
      if (blurUniforms == null) {
         blurUniforms = WorldPostFx.createUniforms("NeverVisuals Discharge Blur UBO", BLUR_UBO_SIZE);
      }
      if (dischargeUniforms == null) {
         dischargeUniforms = WorldPostFx.createUniforms("NeverVisuals Discharge UBO", DISCHARGE_UBO_SIZE);
      }

      int capW = Math.max(1, Math.round(mainW * CAPTURE_SCALE));
      int capH = Math.max(1, Math.round(mainH * CAPTURE_SCALE));
      if (captureTarget == null || captureTarget.width != capW || captureTarget.height != capH) {
         if (captureTarget != null) {
            captureTarget.destroyBuffers();
         }
         captureTarget = new TextureTarget("nevervisuals-discharge-capture", capW, capH, true);
      }

      int blurW = Math.max(1, capW / 2);
      int blurH = Math.max(1, capH / 2);
      if (blurPrimary == null || blurPrimary.width != blurW || blurPrimary.height != blurH) {
         if (blurPrimary != null) {
            blurPrimary.destroyBuffers();
         }
         if (blurSecondary != null) {
            blurSecondary.destroyBuffers();
         }
         blurPrimary = new TextureTarget("nevervisuals-discharge-blur-a", blurW, blurH, false);
         blurSecondary = new TextureTarget("nevervisuals-discharge-blur-b", blurW, blurH, false);
      }
   }

   public static void reset() {
      failed = false;
      STATES.clear();
   }

   public static void release() {
      STATES.clear();
      if (captureTarget != null) {
         captureTarget.destroyBuffers();
         captureTarget = null;
      }
      if (blurPrimary != null) {
         blurPrimary.destroyBuffers();
         blurPrimary = null;
      }
      if (blurSecondary != null) {
         blurSecondary.destroyBuffers();
         blurSecondary = null;
      }
      if (blurUniforms != null) {
         blurUniforms.close();
         blurUniforms = null;
      }
      if (dischargeUniforms != null) {
         dischargeUniforms.close();
         dischargeUniforms = null;
      }
   }
}
