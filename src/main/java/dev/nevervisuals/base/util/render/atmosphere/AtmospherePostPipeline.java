package dev.nevervisuals.base.util.render.atmosphere;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.base.util.render.entitymask.EntityMaskRenderer;
import dev.nevervisuals.base.util.render.entitymask.EntityMaskDispatcherBridge;
import dev.nevervisuals.base.util.render.entitymask.EntityMaskStateCache;
import dev.nevervisuals.base.util.render.compat.RawFramebuffer;
import dev.nevervisuals.base.util.render.world.WorldAtmospherePipeline;
import dev.nevervisuals.implement.features.modules.world.Atmosphere;
import dev.nevervisuals.implement.features.modules.world.Atmosphere.Mode;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryStack;

/**
 * GPU renderer for Atmosphere volumetric post-processing.
 */
public final class AtmospherePostPipeline {
   private static final int FULLSCREEN_FLOATS = 12; // 3 vertices * (pos.xy + uv.xy)
   private static final AtmospherePostPipeline INSTANCE = new AtmospherePostPipeline();

   private final WeatherParticles particles = new WeatherParticles();
   private final WorldSunShadow worldShadow = new WorldSunShadow();
   private final SnowEdgeColumns snowEdges = new SnowEdgeColumns();
   private final SnowFieldSimulation snowField = new SnowFieldSimulation();
   private WorldSunShadow.Region shadowRegion;
   private boolean snowEdgesReady;
   private boolean snowFieldReady;

   private final Matrix4f viewProjection = new Matrix4f();
   private final Matrix4f inverseViewProjection = new Matrix4f();
   private final Vector4f sunClip = new Vector4f();

   private AtmosphereProgram program;
   private AtmosphereProgram highlights;
   private AtmosphereProgram blur;
   private AtmosphereProgram lightingPass;

   private int fullscreenVao;
   private int fullscreenVbo;
   private int copyTexture;
   private int copyFbo;
   private int targetFbo;
   private int weatherFbo;
   private int nearestSampler;
   private int dummyTexture;

   private int width;
   private int height;
   private int attachedColor;
   private int weatherColor;
   private int weatherDepth;

   private final int[] bloomTextures = new int[2];
   private final int[] bloomFbos = new int[2];
   private int bloomWidth;
   private int bloomHeight;

   private int lightingFbo;
   private int lightingTexture;
   private int softnessTexture;
   private int lightingWidth;
   private int lightingHeight;
   private boolean lightingPackedDepth;
   private boolean lightingDisabled;

   private TextureTarget entityMaskTarget;
   private SubmitNodeStorage entityMaskStorage;
   private FeatureRenderDispatcher entityMaskDispatcher;
   private boolean entityMaskReady;
   private boolean entityMaskDisabled;
   private boolean weatherDepthDisabled;

   private float capturedFogStart;
   private float capturedFogEnd;
   private float capturedFogAlpha;
   private float capturedFogBlocks;

   private boolean failed;
   private final long startTime = System.nanoTime();
   private long lastFrame;

   private AtmospherePostPipeline() {
   }

   public static void captureTerrainFog(FogData fogData, Vector4f fogColor, float renderDistanceBlocks) {
      if (Atmosphere.normalTerrainFog(fogData, fogColor, renderDistanceBlocks)) {
         INSTANCE.capturedFogStart = fogData.renderDistanceStart;
         INSTANCE.capturedFogEnd = fogData.renderDistanceEnd;
         INSTANCE.capturedFogAlpha = fogColor != null ? Mth.clamp(fogColor.w, 0.0F, 1.0F) : 1.0F;
         INSTANCE.capturedFogBlocks = renderDistanceBlocks;
      } else {
         INSTANCE.capturedFogEnd = 0.0F;
         INSTANCE.capturedFogAlpha = 0.0F;
         INSTANCE.capturedFogBlocks = renderDistanceBlocks;
      }
   }

   public static void prepareFrame(Minecraft mc, float partialTick) {
      INSTANCE.prepareFrameInternal(mc);
   }

   public static boolean shouldHideVanillaClouds() {
      Minecraft mc = Minecraft.getInstance();
      Atmosphere mod = Atmosphere.getInstance();
      return mod != null && mod.clouds.getValue() > 0.0F && canRenderOpenSky(mc);
   }

   public static void render(
      LevelRenderState levelState,
      CameraRenderState cameraState,
      Matrix4fc viewMatrix,
      Matrix4fc projectionMatrix,
      Vector4f fogColor,
      float partialTick
   ) {
      INSTANCE.renderInternal(levelState, cameraState, viewMatrix, projectionMatrix, fogColor);
   }

   public static void resetOnWorldChange() {
      INSTANCE.failed = false;
      INSTANCE.particles.reset();
      INSTANCE.snowField.reset();
      INSTANCE.shadowRegion = null;
      INSTANCE.snowEdgesReady = false;
      INSTANCE.snowFieldReady = false;
      INSTANCE.lastFrame = 0L;
      StormLightningRenderer.reset();
   }

   public static SnowFieldSimulation snowField() {
      return INSTANCE.snowField;
   }

   public static void release() {
      INSTANCE.closeResources();
   }

   public static boolean isPipelineReady() {
      return INSTANCE.program != null && !INSTANCE.failed;
   }

   public static boolean canRenderOpenSky(Minecraft mc) {
      Atmosphere mod = Atmosphere.getInstance();
      if (INSTANCE.failed || mod == null || !mod.isEnabled() || mc == null || mc.level == null || mc.gameRenderer == null) {
         return false;
      }
      Camera camera = mc.gameRenderer.getMainCamera();
      RenderTarget rt = mc.getMainRenderTarget();
      return mc.level.dimensionType().hasSkyLight()
         && camera.isInitialized()
         && camera.getFluidInCamera() == FogType.NONE
         && RawFramebuffer.textureId(rt == null ? null : rt.getColorTexture()) > 0
         && RawFramebuffer.textureId(rt == null ? null : rt.getDepthTexture()) > 0;
   }

   private void prepareFrameInternal(Minecraft mc) {
      this.shadowRegion = null;
      this.snowEdgesReady = false;
      this.snowFieldReady = false;
      Atmosphere mod = Atmosphere.getInstance();
      if (this.failed || mod == null || !mod.isEnabled() || mc == null || mc.level == null || mc.gameRenderer == null) {
         this.snowField.reset();
         return;
      }
      Camera camera = mc.gameRenderer.getMainCamera();
      ClientLevel level = mc.level;
      if (!level.dimensionType().hasSkyLight() || !camera.isInitialized() || camera.getFluidInCamera() != FogType.NONE) {
         return;
      }
      if (mod.lighting.getValue() > 0.0F) {
         float[] sun = mod.parameters(level.getDayTime()).sunDirection();
         this.shadowRegion = this.worldShadow.update(level, camera.blockPosition(), sun);
      }
      Mode mode = mod.currentMode();
      if (mode == Mode.SNOW && mod.snowCover.getValue() > 0.0F && mod.snowDepth.getValue() > 0.0F) {
         this.snowEdges.update(level, camera.blockPosition());
         this.snowEdgesReady = this.snowEdges.texture() != 0;
         this.snowField.update(mc, level, camera.blockPosition(), mod);
         this.snowFieldReady = this.snowField.isActive() && this.snowField.texture() != 0;
      } else {
         this.snowField.reset();
      }
   }

   private void renderInternal(
      LevelRenderState levelState,
      CameraRenderState cameraState,
      Matrix4fc viewMatrix,
      Matrix4fc projectionMatrix,
      Vector4f fogColor
   ) {
      Minecraft mc = Minecraft.getInstance();
      Atmosphere mod = Atmosphere.getInstance();
      if (this.failed || mod == null || !mod.isEnabled() || mc.level == null || mc.gameRenderer == null || levelState == null || cameraState == null) {
         return;
      }
      Camera camera = mc.gameRenderer.getMainCamera();
      if (!camera.isInitialized() || camera.getFluidInCamera() != FogType.NONE) {
         return;
      }
      RenderTarget mainTarget = mc.getMainRenderTarget();
      int color = RawFramebuffer.textureId(mainTarget == null ? null : mainTarget.getColorTexture());
      int depth = RawFramebuffer.textureId(mainTarget == null ? null : mainTarget.getDepthTexture());
      if (color <= 0 || depth <= 0 || mainTarget.width < 2 || mainTarget.height < 2 || projectionMatrix == null) {
         return;
      }

      try (AtmosphereGlState ignored = new AtmosphereGlState(); MemoryStack stack = MemoryStack.stackPush()) {
         if (this.entityMaskDisabled) {
            this.entityMaskReady = false;
         } else {
            try {
               this.entityMaskReady = this.renderEntityMask(mc, levelState, mainTarget);
            } catch (Throwable t) {
               this.entityMaskReady = false;
               this.entityMaskDisabled = true;
               LoggerUtil.error("[NeverVisuals] Atmosphere entity mask disabled (GLES fallback): " + t.getMessage());
            }
         }

         GL15.glBindBuffer(0x88EC, 0);
         if (this.program == null) {
            this.initialize();
         }
         this.resize(mainTarget.width, mainTarget.height);

         if (color != this.attachedColor) {
            attach(this.targetFbo, GL30.GL_COLOR_ATTACHMENT0, color);
            this.attachedColor = color;
         }

         GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, this.targetFbo);
         GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, this.copyFbo);
         GlStateManager._disableScissorTest();
         GL30.glBlitFramebuffer(0, 0, this.width, this.height, 0, 0, this.width, this.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);

         GlStateManager._viewport(0, 0, this.width, this.height);
         GlStateManager._disableCull();
         GL11.glDisable(GL11.GL_STENCIL_TEST);
         GL11.glDisable(0x8C89); // GL_RASTERIZER_DISCARD
         GlStateManager._colorMask(true, true, true, true);
         GlStateManager._depthMask(false);
         GlStateManager._disableDepthTest();
         GlStateManager._disableBlend();

         ClientLevel world = mc.level;
         Atmosphere.VisualState s = mod.parameters(world.getDayTime());
         this.viewProjection.set(projectionMatrix).mul(WorldAtmospherePipeline.resolveViewRotation(cameraState));
         this.inverseViewProjection.set(this.viewProjection).invert();

         Vec3 camPos = camera.position();
         BlockPos camBlock = camera.blockPosition();
         boolean hasSky = world.dimensionType().hasSkyLight();
         float outside = hasSky ? world.getBrightness(LightLayer.SKY, camBlock) / 15.0F : 0.0F;
         long now = System.nanoTime();
         float dt = mc.isPaused() ? 0.0F : (this.lastFrame == 0L ? 0.016F : Math.min(0.08F, Math.max(0.001F, (now - this.lastFrame) * 1.0E-9F)));
         this.lastFrame = now;

         boolean depthZeroToOne = false;
         float bloom = mod.bloom.getValue() / 100.0F;
         float lighting = mod.lighting.getValue() / 100.0F;
         Mode mode = mod.currentMode();
         boolean sunMode = hasSky && mode != Mode.SNOW && mode != Mode.STORM;
         float shafts = sunMode && (mode == Mode.DAWN || mode == Mode.AUTUMN || mode == Mode.JAPAN || mode == Mode.SUNSET)
            ? s.godRays() * lighting * (mode == Mode.JAPAN ? 1.0F : outside)
            : 0.0F;

         float[] sun = s.sunDirection();
         Vector4f clip = this.viewProjection.transform(this.sunClip.set(sun[0], sun[1], sun[2], 0.0F));
         float sunX = 0.5F;
         float sunY = 0.5F;
         float sunFade = 0.0F;
         if (sunMode && clip.w > 0.0001F) {
            sunX = clip.x / clip.w * 0.5F + 0.5F;
            sunY = clip.y / clip.w * 0.5F + 0.5F;
            float outsideEdge = Math.max(Math.abs(sunX - 0.5F), Math.abs(sunY - 0.5F)) - 0.5F;
            sunFade = Mth.clamp(1.0F - outsideEdge * 8.0F, 0.0F, 1.0F);
         }

         GL30.glBindVertexArray(this.fullscreenVao);
         boolean useLighting = !this.lightingDisabled && (lighting > 0.0F || s.softness() > 0.0F);
         if (bloom > 0.0F) {
            this.renderBloom();
         }
         if (useLighting) {
            useLighting = this.renderLighting(depth, depthZeroToOne, lighting, s.softness(), shafts, sunX, sunY, sunFade);
         }

         GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, this.targetFbo);
         GlStateManager._viewport(0, 0, this.width, this.height);
         this.program.bind();

         bindTex(0, this.copyTexture, this.nearestSampler);
         bindTex(1, depth, this.nearestSampler);
         bindTex(2, bloom > 0.0F ? this.bloomTextures[0] : this.dummyTexture, 0);
         bindTex(3, useLighting ? this.lightingTexture : this.dummyTexture, 0);
         bindTex(4, useLighting && s.softness() > 0.0F ? this.softnessTexture : this.dummyTexture, 0);
         int shadowTex = this.shadowRegion != null && this.worldShadow.texture() != 0 ? this.worldShadow.texture() : this.dummyTexture;
         bindTex(5, shadowTex, 0);
         int snowTex = this.snowEdgesReady && this.snowEdges.texture() != 0 ? this.snowEdges.texture() : this.dummyTexture;
         bindTex(6, snowTex, 0);
         int entityTex = this.entityMaskReady && this.entityMaskTarget != null
            ? RawFramebuffer.textureId(this.entityMaskTarget.getColorTexture())
            : 0;
         bindTex(7, entityTex > 0 ? entityTex : this.dummyTexture, 0);
         int snowFieldTex = this.snowFieldReady && this.snowField.texture() != 0 ? this.snowField.texture() : this.dummyTexture;
         bindTex(8, snowFieldTex, 0);

         GL20.glUniform1i(this.program.at("uScene"), 0);
         GL20.glUniform1i(this.program.at("uDepth"), 1);
         GL20.glUniform1i(this.program.at("uBloomTexture"), 2);
         GL20.glUniform1i(this.program.at("uLightTexture"), 3);
         GL20.glUniform1i(this.program.at("uSoftTexture"), 4);
         GL20.glUniform1i(this.program.at("uShadowMap"), 5);
         GL20.glUniform1i(this.program.at("uSnowColumns"), 6);
         GL20.glUniform1i(this.program.at("uEntityMask"), 7);
         GL20.glUniform1i(this.program.at("uSnowField"), 8);

         FloatBuffer matrixBuf = stack.mallocFloat(16);
         GL20.glUniformMatrix4fv(this.program.at("uInverseViewProjection"), false, this.inverseViewProjection.get(matrixBuf));
         GL20.glUniform2f(this.program.at("uResolution"), this.width, this.height);
         GL20.glUniform3f(this.program.at("uCameraPos"), (float)camPos.x, (float)camPos.y, (float)camPos.z);

         GL20.glUniform1i(this.program.at("uMode"), s.mode());
         GL20.glUniform1f(this.program.at("uTime"), (float)((now - this.startTime) * 1.0E-9));
         float effectiveBlocks = Math.max(24.0F, (mc.options != null ? mc.options.getEffectiveRenderDistance() : 8) * 16.0F);
         GL20.glUniform1f(this.program.at("uDistance"), effectiveBlocks);
         GL20.glUniform1f(this.program.at("uRenderBlocks"), effectiveBlocks);
         if (this.capturedFogEnd > 0.0F) {
            float fogStart = Math.max(8.0F, Math.min(this.capturedFogStart, effectiveBlocks * 0.56F));
            float fogEnd = Math.max(fogStart + Math.max(10.0F, effectiveBlocks * 0.28F), Math.min(this.capturedFogEnd, effectiveBlocks * 0.98F));
            GL20.glUniform3f(this.program.at("uTerrainFog"), fogStart, fogEnd, Math.max(this.capturedFogAlpha, 0.94F));
         } else {
            GL20.glUniform3f(this.program.at("uTerrainFog"), effectiveBlocks * 0.48F, effectiveBlocks * 0.96F, 0.96F);
         }
         GL20.glUniform1f(this.program.at("uOutside"), outside);
         GL20.glUniform1f(this.program.at("uHasSky"), hasSky ? 1.0F : 0.0F);
         GL20.glUniform1f(this.program.at("uClouds"), mod.clouds.getValue() / 100.0F);
         GL20.glUniform1f(this.program.at("uBloom"), bloom);

         GL20.glUniform3f(this.program.at("uSkyTop"), s.skyTop()[0], s.skyTop()[1], s.skyTop()[2]);
         GL20.glUniform3f(this.program.at("uSkyHorizon"), s.skyHorizon()[0], s.skyHorizon()[1], s.skyHorizon()[2]);
         GL20.glUniform3f(this.program.at("uFogCool"), s.fogCool()[0], s.fogCool()[1], s.fogCool()[2]);
         GL20.glUniform3f(this.program.at("uFogWarm"), s.fogWarm()[0], s.fogWarm()[1], s.fogWarm()[2]);
         GL20.glUniform3f(this.program.at("uSunColor"), s.sunColor()[0], s.sunColor()[1], s.sunColor()[2]);
         GL20.glUniform3f(this.program.at("uSunDirection"), s.sunDirection()[0], s.sunDirection()[1], s.sunDirection()[2]);
         GL20.glUniform3f(this.program.at("uSunScreen"), sunX, sunY, sunFade);

         GL20.glUniform1f(this.program.at("uDensity"), s.density());
         GL20.glUniform1f(this.program.at("uScatterHeight"), s.scatterHeight());
         GL20.glUniform1f(this.program.at("uShafts"), shafts);
         GL20.glUniform1f(this.program.at("uSoftness"), s.softness());
         GL20.glUniform1f(this.program.at("uLighting"), lighting);
         GL20.glUniform1f(this.program.at("uHaze"), s.haze());
         GL20.glUniform1f(this.program.at("uGrade"), s.grade());
         GL20.glUniform1f(this.program.at("uVignette"), s.vignette());
         GL20.glUniform1f(this.program.at("uDepthZeroToOne"), depthZeroToOne ? 1.0F : 0.0F);
         GL20.glUniform1f(this.program.at("uLightingPackedDepth"), this.lightingPackedDepth ? 1.0F : 0.0F);

         if (this.shadowRegion != null && lighting > 0.0F) {
            float shadowMul = mode == Mode.SNOW || mode == Mode.STORM ? 0.33F : 0.56F;
            GL20.glUniform3f(this.program.at("uShadowOffset"), -this.shadowRegion.x(), -this.shadowRegion.y(), -this.shadowRegion.z());
            GL20.glUniform4f(
               this.program.at("uShadowLayout"),
               WorldSunShadow.SIZE,
               WorldSunShadow.HEIGHT,
               WorldSunShadow.SAMPLES,
               this.shadowRegion.direction()
            );
            GL20.glUniform2f(this.program.at("uShadowProjection"), this.shadowRegion.slope(), this.shadowRegion.phase());
            GL20.glUniform1f(this.program.at("uShadowStrength"), lighting * shadowMul);
         } else {
            GL20.glUniform3f(this.program.at("uShadowOffset"), 0.0F, 0.0F, 0.0F);
            GL20.glUniform4f(this.program.at("uShadowLayout"), 64.0F, 48.0F, 4.0F, 1.0F);
            GL20.glUniform2f(this.program.at("uShadowProjection"), 0.0F, 0.0F);
            GL20.glUniform1f(this.program.at("uShadowStrength"), 0.0F);
         }

         if (this.snowEdgesReady) {
            GL20.glUniform3f(this.program.at("uSnowOffset"), -this.snowEdges.x(), 0.0F, -this.snowEdges.z());
         } else {
            GL20.glUniform3f(this.program.at("uSnowOffset"), 0.0F, 0.0F, 0.0F);
         }
         GL20.glUniform1f(this.program.at("uSnowCover"), mode == Mode.SNOW ? mod.snowCover.getValue() / 100.0F : 0.0F);
         GL20.glUniform1f(this.program.at("uSnowDepth"), this.snowEdgesReady ? mod.snowDepth.getValue() / 100.0F : 0.0F);
         GL20.glUniform3f(this.program.at("uSnowFieldOffset"), -this.snowField.originX(), SnowFieldSimulation.GRID_BLOCKS, -this.snowField.originZ());
         GL20.glUniform1f(this.program.at("uSnowFieldActive"), this.snowFieldReady ? 1.0F : 0.0F);
         GL20.glUniform1f(this.program.at("uSnowMeshRadius"), PhysicalSnowMeshRenderer.MESH_RADIUS);
         GL20.glUniform1f(this.program.at("uGroundLitter"), (mode == Mode.JAPAN || mode == Mode.AUTUMN) ? mod.groundLitter.getValue() / 100.0F : 0.0F);
         GL20.glUniform1f(this.program.at("uLightningFlash"), mode == Mode.STORM ? StormLightningRenderer.currentFlashIntensity() : 0.0F);

         GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);

         if (s.amount() > 0.0F && hasSky) {
            if (!this.weatherDepthDisabled && (color != this.weatherColor || depth != this.weatherDepth)) {
               GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, this.weatherFbo);
               GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, color, 0);
               GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, depth, 0);
               if (GL30.glCheckFramebufferStatus(GL30.GL_DRAW_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
                  this.weatherDepthDisabled = true;
                  GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, 0, 0);
                  GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, this.targetFbo);
               } else {
                  this.weatherColor = color;
                  this.weatherDepth = depth;
               }
            } else {
               GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, this.weatherDepthDisabled ? this.targetFbo : this.weatherFbo);
            }
            if (this.weatherDepthDisabled) {
               GlStateManager._disableDepthTest();
            } else {
               GlStateManager._enableDepthTest();
               GlStateManager._depthFunc(GL11.GL_LEQUAL);
            }
            GlStateManager._enableBlend();
            GL20.glBlendEquationSeparate(GL14.GL_FUNC_ADD, GL14.GL_FUNC_ADD);
            GlStateManager._blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
            Matrix4f rot = WorldAtmospherePipeline.resolveViewRotation(cameraState);
            this.particles.draw(
               world,
               camera,
               this.viewProjection,
               rot.m00(),
               rot.m10(),
               rot.m20(),
               rot.m01(),
               rot.m11(),
               rot.m21(),
               mode,
               s.amount(),
               s.speed(),
               mod.gusts.getValue() / 100.0F,
               dt,
               depth,
               this.nearestSampler,
               this.width,
               this.height,
               this.weatherDepthDisabled,
               depthZeroToOne
            );
         } else {
            this.particles.clearInactive();
         }
      } catch (Exception err) {
         this.failed = true;
         LoggerUtil.error("[NeverVisuals] Atmosphere renderer failed and was disabled: " + err.getMessage());
         this.closeResources();
      }
   }

   private boolean renderLighting(
      int depth,
      boolean depthZeroToOne,
      float strength,
      float softness,
      float shafts,
      float sunX,
      float sunY,
      float sunFade
   ) throws IOException {
      if (this.lightingDisabled) {
         return false;
      }
      int w = Math.max(1, (this.width + 3) / 4);
      int h = Math.max(1, (this.height + 3) / 4);
      GlStateManager._activeTexture(GL13.GL_TEXTURE0);
      if (this.lightingPass == null) {
         this.lightingPass = new AtmosphereProgram("fullscreen.vsh", "lighting.fsh");
         this.lightingFbo = GL30.glGenFramebuffers();
         this.lightingTexture = GL11.glGenTextures();
         this.softnessTexture = GL11.glGenTextures();
      }
      if (w != this.lightingWidth || h != this.lightingHeight) {
         this.lightingPackedDepth = false;
         allocate(this.lightingTexture, this.lightingFbo, w, h, GL30.GL_RGBA16F, GL30.GL_HALF_FLOAT, GL30.GL_COLOR_ATTACHMENT0);
         allocate(this.softnessTexture, this.lightingFbo, w, h, GL11.GL_RGBA8, GL11.GL_UNSIGNED_BYTE, GL30.GL_COLOR_ATTACHMENT1);
         GL20.glDrawBuffers(new int[]{GL30.GL_COLOR_ATTACHMENT0, GL30.GL_COLOR_ATTACHMENT1});
         if (GL30.glCheckFramebufferStatus(GL30.GL_DRAW_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
            // MobileGlues / GLES 3.2 fallback when float FBO attachment is unsupported
            this.lightingPackedDepth = true;
            allocate(this.lightingTexture, this.lightingFbo, w, h, GL11.GL_RGBA8, GL11.GL_UNSIGNED_BYTE, GL30.GL_COLOR_ATTACHMENT0);
            allocate(this.softnessTexture, this.lightingFbo, w, h, GL11.GL_RGBA8, GL11.GL_UNSIGNED_BYTE, GL30.GL_COLOR_ATTACHMENT1);
            GL20.glDrawBuffers(new int[]{GL30.GL_COLOR_ATTACHMENT0, GL30.GL_COLOR_ATTACHMENT1});
            if (GL30.glCheckFramebufferStatus(GL30.GL_DRAW_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
               this.lightingDisabled = true;
               LoggerUtil.error("[NeverVisuals] Atmosphere lighting pass disabled (MRT FBO incomplete)");
               return false;
            }
         }
         this.lightingWidth = w;
         this.lightingHeight = h;
      }

      GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, this.lightingFbo);
      GlStateManager._viewport(0, 0, w, h);
      bindTex(0, this.copyTexture, 0);
      bindTex(1, depth, this.nearestSampler);
      this.lightingPass.bind();
      GL20.glUniform1i(this.lightingPass.at("uScene"), 0);
      GL20.glUniform1i(this.lightingPass.at("uDepth"), 1);
      try (MemoryStack stack = MemoryStack.stackPush()) {
         FloatBuffer matrix = stack.mallocFloat(16);
         GL20.glUniformMatrix4fv(this.lightingPass.at("uInverseViewProjection"), false, this.inverseViewProjection.get(matrix));
      }
      GL20.glUniform2f(this.lightingPass.at("uSize"), w, h);
      GL20.glUniform3f(this.lightingPass.at("uSunScreen"), sunX, sunY, strength > 0.0F ? sunFade : 0.0F);
      GL20.glUniform1f(this.lightingPass.at("uSoftness"), softness);
      GL20.glUniform1f(this.lightingPass.at("uShafts"), shafts);
      GL20.glUniform1f(this.lightingPass.at("uDepthZeroToOne"), depthZeroToOne ? 1.0F : 0.0F);
      GL20.glUniform1f(this.lightingPass.at("uPackDepth"), this.lightingPackedDepth ? 1.0F : 0.0F);
      GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
      return true;
   }

   private void renderBloom() {
      int w = Math.max(1, this.width / 4);
      int h = Math.max(1, this.height / 4);
      GlStateManager._activeTexture(GL13.GL_TEXTURE0);
      GL33.glBindSampler(0, 0);
      if (w != this.bloomWidth || h != this.bloomHeight) {
         for (int i = 0; i < this.bloomTextures.length; i++) {
            allocate(this.bloomTextures[i], this.bloomFbos[i], w, h, GL11.GL_RGBA8, GL11.GL_UNSIGNED_BYTE, GL30.GL_COLOR_ATTACHMENT0);
            if (GL30.glCheckFramebufferStatus(GL30.GL_DRAW_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
               throw new IllegalStateException("Atmosphere bloom framebuffer is incomplete");
            }
         }
         this.bloomWidth = w;
         this.bloomHeight = h;
      }

      GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, this.bloomFbos[0]);
      GlStateManager._viewport(0, 0, w, h);
      GlStateManager._bindTexture(this.copyTexture);
      this.highlights.bind();
      GL20.glUniform1i(this.highlights.at("uSource"), 0);
      GL20.glUniform2f(this.highlights.at("uPixel"), 1.0F / this.width, 1.0F / this.height);
      GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);

      this.blur.bind();
      GL20.glUniform1i(this.blur.at("uSource"), 0);
      this.blurPass(0, 1, 1.5F / w, 0.0F);
      this.blurPass(1, 0, 0.0F, 1.5F / h);
   }

   private void blurPass(int source, int destination, float dx, float dy) {
      GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, this.bloomFbos[destination]);
      GlStateManager._bindTexture(this.bloomTextures[source]);
      GL20.glUniform2f(this.blur.at("uStep"), dx, dy);
      GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
   }

   private void initialize() throws IOException {
      this.program = new AtmosphereProgram("fullscreen.vsh", "atmosphere.fsh");
      this.highlights = new AtmosphereProgram("fullscreen.vsh", "highlights.fsh");
      this.blur = new AtmosphereProgram("fullscreen.vsh", "blur.fsh");

      this.fullscreenVao = GL30.glGenVertexArrays();
      this.fullscreenVbo = GL15.glGenBuffers();
      GL30.glBindVertexArray(this.fullscreenVao);
      FloatBuffer tri = BufferUtils.createFloatBuffer(FULLSCREEN_FLOATS);
      tri.put(new float[]{-1.0F, -1.0F, 0.0F, 0.0F, 3.0F, -1.0F, 2.0F, 0.0F, -1.0F, 3.0F, 0.0F, 2.0F}).flip();
      GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.fullscreenVbo);
      GL15.glBufferData(GL15.GL_ARRAY_BUFFER, tri, GL15.GL_STATIC_DRAW);
      GL20.glEnableVertexAttribArray(0);
      GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 4 * Float.BYTES, 0L);
      GL20.glEnableVertexAttribArray(1);
      GL20.glVertexAttribPointer(1, 2, GL11.GL_FLOAT, false, 4 * Float.BYTES, 2L * Float.BYTES);

      this.copyFbo = GL30.glGenFramebuffers();
      this.targetFbo = GL30.glGenFramebuffers();
      this.weatherFbo = GL30.glGenFramebuffers();
      this.copyTexture = GL11.glGenTextures();

      this.nearestSampler = GL33.glGenSamplers();
      GL33.glSamplerParameteri(this.nearestSampler, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
      GL33.glSamplerParameteri(this.nearestSampler, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
      GL33.glSamplerParameteri(this.nearestSampler, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
      GL33.glSamplerParameteri(this.nearestSampler, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
      GL33.glSamplerParameteri(this.nearestSampler, GL14.GL_TEXTURE_COMPARE_MODE, GL11.GL_NONE);

      this.dummyTexture = GL11.glGenTextures();
      GlStateManager._activeTexture(GL13.GL_TEXTURE0);
      GlStateManager._bindTexture(this.dummyTexture);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
      ByteBuffer pixel = BufferUtils.createByteBuffer(4).put((byte)0).put((byte)0).put((byte)0).put((byte)0).flip();
      GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, 1, 1, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixel);

      GL11.glGenTextures(this.bloomTextures);
      GL30.glGenFramebuffers(this.bloomFbos);
   }

   private void resize(int w, int h) {
      if (this.width == w && this.height == h) {
         return;
      }
      this.weatherColor = 0;
      this.weatherDepth = 0;
      GlStateManager._activeTexture(GL13.GL_TEXTURE0);
      allocate(this.copyTexture, this.copyFbo, w, h, GL11.GL_RGBA8, GL11.GL_UNSIGNED_BYTE, GL30.GL_COLOR_ATTACHMENT0);
      if (GL30.glCheckFramebufferStatus(GL30.GL_DRAW_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
         throw new IllegalStateException("Atmosphere copy framebuffer is incomplete");
      }
      this.width = w;
      this.height = h;
   }

   private static void bindTex(int unit, int tex, int sampler) {
      GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit);
      GlStateManager._bindTexture(tex);
      GL33.glBindSampler(unit, sampler);
   }

   private static void attach(int framebuffer, int attachment, int texture) {
      GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
      GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, attachment, GL11.GL_TEXTURE_2D, texture, 0);
      if (GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
         throw new IllegalStateException("Atmosphere scene framebuffer is incomplete");
      }
   }

   private static void allocate(int texture, int framebuffer, int w, int h, int internalFormat, int pixelType, int attachment) {
      GlStateManager._bindTexture(texture);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
      GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, w, h, 0, GL11.GL_RGBA, pixelType, (ByteBuffer)null);
      GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
      GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, attachment, GL11.GL_TEXTURE_2D, texture, 0);
   }

   private boolean renderEntityMask(Minecraft mc, LevelRenderState levelRenderState, RenderTarget mainTarget) {
      List<EntityRenderState> states = EntityMaskStateCache.currentStates();
      if (states.isEmpty() || !(mc.getEntityRenderDispatcher() instanceof EntityMaskDispatcherBridge bridge)) {
         return false;
      }
      if (this.entityMaskStorage == null) {
         this.entityMaskStorage = new SubmitNodeStorage();
      }
      if (this.entityMaskDispatcher == null) {
         this.entityMaskDispatcher = new FeatureRenderDispatcher(
            this.entityMaskStorage,
            mc.getBlockRenderer(),
            mc.renderBuffers().bufferSource(),
            mc.getAtlasManager(),
            mc.renderBuffers().outlineBufferSource(),
            mc.renderBuffers().crumblingBufferSource(),
            mc.font
         );
      }
      if (this.entityMaskTarget == null || this.entityMaskTarget.width != mainTarget.width || this.entityMaskTarget.height != mainTarget.height) {
         if (this.entityMaskTarget != null) {
            this.entityMaskTarget.destroyBuffers();
         }
         this.entityMaskTarget = new TextureTarget("nevervisuals-atmosphere-entities", mainTarget.width, mainTarget.height, true);
      }

      var encoder = RenderSystem.getDevice().createCommandEncoder();
      encoder.clearColorTexture(this.entityMaskTarget.getColorTexture(), 0);
      encoder.copyTextureToTexture(
         mainTarget.getDepthTexture(),
         this.entityMaskTarget.getDepthTexture(),
         0, 0, 0, 0, 0,
         mainTarget.width, mainTarget.height
      );

      mc.getEntityRenderDispatcher().prepare(
         mc.gameRenderer.getMainCamera(),
         mc.crosshairPickEntity != null ? mc.crosshairPickEntity : mc.player
      );

      SubmitNodeStorage storage = this.entityMaskStorage;
      storage.clear();
      PoseStack poseStack = new PoseStack();
      double camX = levelRenderState.cameraRenderState.pos.x();
      double camY = levelRenderState.cameraRenderState.pos.y();
      double camZ = levelRenderState.cameraRenderState.pos.z();
      GpuTextureView prevColor = RenderSystem.outputColorTextureOverride;
      GpuTextureView prevDepth = RenderSystem.outputDepthTextureOverride;
      Matrix4fStack mvStack = RenderSystem.getModelViewStack();
      boolean prevSuppress = EntityMaskRenderer.isSuppressHitRange();
      EntityMaskRenderer.setSuppressHitRange(true);

      try {
         RenderSystem.outputColorTextureOverride = this.entityMaskTarget.getColorTextureView();
         RenderSystem.outputDepthTextureOverride = this.entityMaskTarget.getDepthTextureView();
         mvStack.pushMatrix();
         mvStack.mul(WorldAtmospherePipeline.resolveViewRotation(levelRenderState.cameraRenderState));

         for (EntityRenderState state : states) {
            bridge.submitForMask(state, levelRenderState.cameraRenderState, state.x - camX, state.y - camY, state.z - camZ, poseStack, storage);
         }
         this.entityMaskDispatcher.renderAllFeatures();
         this.entityMaskDispatcher.endFrame();
      } finally {
         storage.clear();
         EntityMaskRenderer.setSuppressHitRange(prevSuppress);
         mvStack.popMatrix();
         RenderSystem.outputColorTextureOverride = prevColor;
         RenderSystem.outputDepthTextureOverride = prevDepth;
      }
      return true;
   }

   private void closeResources() {
      StormLightningRenderer.reset();
      this.particles.close();
      this.worldShadow.close();
      this.snowEdges.close();
      this.snowField.close();
      this.shadowRegion = null;
      this.snowEdgesReady = false;
      this.snowFieldReady = false;
      this.entityMaskReady = false;
      this.entityMaskDisabled = false;
      this.lightingPackedDepth = false;
      this.lightingDisabled = false;
      this.weatherDepthDisabled = false;
      if (this.entityMaskTarget != null) {
         this.entityMaskTarget.destroyBuffers();
         this.entityMaskTarget = null;
      }
      if (this.program != null) this.program.close();
      if (this.highlights != null) this.highlights.close();
      if (this.blur != null) this.blur.close();
      if (this.lightingPass != null) this.lightingPass.close();
      this.program = null;
      this.highlights = null;
      this.blur = null;
      this.lightingPass = null;
      if (this.fullscreenVbo != 0) GL15.glDeleteBuffers(this.fullscreenVbo);
      if (this.fullscreenVao != 0) GL30.glDeleteVertexArrays(this.fullscreenVao);
      if (this.copyFbo != 0) GL30.glDeleteFramebuffers(this.copyFbo);
      if (this.targetFbo != 0) GL30.glDeleteFramebuffers(this.targetFbo);
      if (this.weatherFbo != 0) GL30.glDeleteFramebuffers(this.weatherFbo);
      if (this.copyTexture != 0) GL11.glDeleteTextures(this.copyTexture);
      if (this.nearestSampler != 0) GL33.glDeleteSamplers(this.nearestSampler);
      if (this.dummyTexture != 0) GL11.glDeleteTextures(this.dummyTexture);
      if (this.lightingFbo != 0) GL30.glDeleteFramebuffers(this.lightingFbo);
      if (this.lightingTexture != 0) GL11.glDeleteTextures(this.lightingTexture);
      if (this.softnessTexture != 0) GL11.glDeleteTextures(this.softnessTexture);
      for (int i = 0; i < this.bloomTextures.length; i++) {
         if (this.bloomTextures[i] != 0) GL11.glDeleteTextures(this.bloomTextures[i]);
         if (this.bloomFbos[i] != 0) GL30.glDeleteFramebuffers(this.bloomFbos[i]);
         this.bloomTextures[i] = 0;
         this.bloomFbos[i] = 0;
      }
      this.fullscreenVao = 0;
      this.fullscreenVbo = 0;
      this.copyFbo = 0;
      this.targetFbo = 0;
      this.weatherFbo = 0;
      this.copyTexture = 0;
      this.nearestSampler = 0;
      this.dummyTexture = 0;
      this.lightingFbo = 0;
      this.lightingTexture = 0;
      this.softnessTexture = 0;
      this.lightingWidth = 0;
      this.lightingHeight = 0;
      this.bloomWidth = 0;
      this.bloomHeight = 0;
      this.width = 0;
      this.height = 0;
      this.attachedColor = 0;
      this.weatherColor = 0;
      this.weatherDepth = 0;
      this.lastFrame = 0L;
   }
}
