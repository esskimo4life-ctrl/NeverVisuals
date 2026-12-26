package dev.nevervisuals.base.util.render.world;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.world.level.material.FogType;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector4f;
import dev.nevervisuals.base.util.render.atmosphere.AtmospherePostPipeline;
import dev.nevervisuals.base.util.render.targetesp.TargetDischargePipeline;
import dev.nevervisuals.implement.features.modules.world.Atmosphere;
import dev.nevervisuals.implement.features.modules.world.Fog;
import dev.nevervisuals.implement.features.modules.world.Rtx;

public final class WorldAtmospherePipeline {
   private static final Matrix4f CAPTURED_PROJECTION = new Matrix4f();
   private static boolean projectionCaptured;
   private static final Matrix4f CAPTURED_VIEW = new Matrix4f();
   private static boolean viewCaptured;

   private static RtxReflectionRenderer rtxReflectionRenderer;
   private static RtxRayRenderer rtxRayRenderer;
   private static WorldSaturationRenderer saturationRenderer;
   private static FogBlurRenderer fogBlurRenderer;

   private WorldAtmospherePipeline() {
   }

   public static void captureLevelProjection(Matrix4fc projection) {
      if (projection != null) {
         CAPTURED_PROJECTION.set(projection);
         projectionCaptured = true;
      }
   }

   public static void captureLevelView(Matrix4fc view) {
      if (view != null) {
         CAPTURED_VIEW.set(view);
         viewCaptured = true;
      }
   }

   public static Matrix4f resolveProjection(CameraRenderState cameraState) {
      if (projectionCaptured) {
         return new Matrix4f(CAPTURED_PROJECTION);
      }
      return null;
   }

   public static Matrix4f resolveViewRotation(CameraRenderState cameraState) {
      if (viewCaptured) {
         return new Matrix4f(CAPTURED_VIEW);
      }
      if (cameraState != null && cameraState.orientation != null) {
         return new Matrix4f().rotation(new Quaternionf(cameraState.orientation).conjugate());
      }
      return new Matrix4f();
   }

   public static void render(LevelRenderState levelState, CameraRenderState cameraState, Vector4f fogColor, float partialTick) {
      Minecraft minecraft = Minecraft.getInstance();
      ClientLevel level = minecraft.level;
      Fog fog = Fog.getInstance();
      Rtx rtx = Rtx.getInstance();
      Atmosphere atmosphere = Atmosphere.getInstance();

      if (level == null || levelState == null || cameraState == null || !cameraState.initialized) {
         return;
      }

      boolean fogBlurActive = fog != null && fog.usesFogBlur();
      boolean rtxActive = rtx != null && rtx.isEnabled();
      boolean stormPuddlesActive = atmosphere != null
         && atmosphere.isEnabled()
         && atmosphere.currentMode() == Atmosphere.Mode.STORM
         && !(rtxActive && rtx.usesReflections());

      if (!fogBlurActive && !rtxActive && !stormPuddlesActive) {
         releaseUnused(fog, rtx, false);
         return;
      }

      if (minecraft.gameRenderer == null || minecraft.gameRenderer.getMainCamera().getFluidInCamera() != FogType.NONE) {
         return;
      }

      Matrix4f projection = resolveProjection(cameraState);
      if (projection == null) {
         return;
      }

      try {
         if (rtxActive && rtx.usesReflections()) {
            if (rtxReflectionRenderer == null) rtxReflectionRenderer = new RtxReflectionRenderer();
            rtxReflectionRenderer.render(minecraft, rtx, cameraState, levelState.skyRenderState, projection);
         } else if (stormPuddlesActive) {
            if (rtxReflectionRenderer == null) rtxReflectionRenderer = new RtxReflectionRenderer();
            float stormStrength = 0.65F + 0.35F * (atmosphere.haze.getValue() / 100.0F);
            rtxReflectionRenderer.renderForStorm(minecraft, cameraState, levelState.skyRenderState, projection, stormStrength);
         }

         if (fogBlurActive) {
            if (fogBlurRenderer == null) fogBlurRenderer = new FogBlurRenderer();
            fogBlurRenderer.render(minecraft, fog, cameraState, projection);
         }

         if (rtxActive && rtx.usesRays()) {
            if (rtxRayRenderer == null) rtxRayRenderer = new RtxRayRenderer();
            rtxRayRenderer.render(minecraft, rtx, cameraState, levelState.skyRenderState, projection);
         }


         if (rtxActive && rtx.usesSaturation()) {
            if (saturationRenderer == null) saturationRenderer = new WorldSaturationRenderer();
            saturationRenderer.render(minecraft, rtx);
         }
      } finally {
         RenderTarget rt = minecraft.getMainRenderTarget();
         if (rt != null) {
            GlStateManager._viewport(0, 0, rt.width, rt.height);
         }
      }

      releaseUnused(fog, rtx, stormPuddlesActive);
   }

   public static void resetOnWorldChange() {
      WetnessState.INSTANCE.reset();
      AtmospherePostPipeline.resetOnWorldChange();
      TargetDischargePipeline.reset();
      if (rtxReflectionRenderer != null) rtxReflectionRenderer.reset();
      if (rtxRayRenderer != null) rtxRayRenderer.reset();
      if (saturationRenderer != null) saturationRenderer.reset();
      if (fogBlurRenderer != null) fogBlurRenderer.reset();
   }

   private static void releaseUnused(Fog fog, Rtx rtx, boolean stormPuddlesActive) {
      if (fog == null || !fog.usesFogBlur()) {
         if (fogBlurRenderer != null) { fogBlurRenderer.release(); fogBlurRenderer = null; }
      }
      if ((rtx == null || !rtx.isEnabled() || !rtx.usesReflections()) && !stormPuddlesActive) {
         if (rtxReflectionRenderer != null) { rtxReflectionRenderer.release(); rtxReflectionRenderer = null; }
      }
      if (rtx == null || !rtx.isEnabled() || !rtx.usesRays()) {
         if (rtxRayRenderer != null) { rtxRayRenderer.release(); rtxRayRenderer = null; }
      }
      if (rtx == null || !rtx.isEnabled() || !rtx.usesSaturation()) {
         if (saturationRenderer != null) { saturationRenderer.release(); saturationRenderer = null; }
      }
   }
}
