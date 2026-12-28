package dev.nevervisuals.base.util.render.motionblur;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.implement.features.modules.visuals.MotionBlur;
import dev.nevervisuals.mixins.accessor.MotionBlurPostChainAccessor;
import dev.nevervisuals.mixins.accessor.MotionBlurPostPassAccessor;
import dev.nevervisuals.mixins.accessor.MotionBlurShaderManagerAccessor;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4fc;

public final class MotionBlurEngine {
   private static final int UBO_SIZE = new Std140SizeCalculator()
      .putMat4f().putMat4f().putMat4f().putMat4f()
      .putVec3().putVec2().putFloat().putInt().putInt().putInt().putInt()
      .get();

   private static final MotionBlurFrameTimer frameTimer = new MotionBlurFrameTimer();
   private static final MotionBlurCameraState cameraState = new MotionBlurCameraState();
   private static final Set<String> loadErrorLogged = new HashSet<>();

   private static final MotionBlurManagedUniformBuffer preEntityUBO = new MotionBlurManagedUniformBuffer("NV_MotionBlur_PreEntityUBO", UBO_SIZE);
   private static final MotionBlurManagedUniformBuffer f5EntityUBO = new MotionBlurManagedUniformBuffer("NV_MotionBlur_F5EntityUBO", UBO_SIZE);
   private static final MotionBlurManagedUniformBuffer postRenderUBO = new MotionBlurManagedUniformBuffer("NV_MotionBlur_PostRenderUBO", UBO_SIZE);

   private static GraphicsResourceAllocator frameAllocator;
   private static boolean deferredTemporalApplied;

   private MotionBlurEngine() {
   }

   public static boolean shouldRun() {
      MotionBlur mod = MotionBlur.getInstance();
      if (mod == null || !mod.isEnabled()) {
         return false;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return false;
      }
      if (mod.disableInMenus.isValue() && mc.gui != null && mc.screen != null) {
         return false;
      }
      return mod.strength.getValue() > 0.001F;
   }

   public static boolean usesVelocityBlur() {
      MotionBlur mod = MotionBlur.getInstance();
      if (mod == null) {
         return false;
      }
      String m = mod.mode.getSelected();
      return "Velocity".equals(m) || "Hybrid".equals(m);
   }

   public static void captureAllocator(GraphicsResourceAllocator allocator) {
      frameAllocator = allocator;
   }

   public static void clearFrameAllocator() {
      frameAllocator = null;
   }

   public static void beginFrame() {
      frameTimer.beginFrame();
      deferredTemporalApplied = false;
   }

   public static void setFrameMotionBlur(
      Matrix4fc curModelView, Matrix4fc prevModelView, Matrix4fc curProj, Matrix4fc prevProj, float dx, float dy, float dz
   ) {
      cameraState.setFrame(curModelView, prevModelView, curProj, prevProj, dx, dy, dz);
   }

   public static void applyPreEntityVelocityOnly(boolean f5SingleBlur) {
      if (!shouldRun() || !usesVelocityBlur() || frameAllocator == null) {
         return;
      }
      MotionBlur mod = MotionBlur.getInstance();
      Minecraft mc = Minecraft.getInstance();
      RenderTarget main = mc.getMainRenderTarget();
      if (main == null || main.width <= 0 || main.height <= 0 || main.getColorTexture() == null) {
         return;
      }

      String chainName = f5SingleBlur ? "nv_motion_blur_velocity_f5" : "nv_motion_blur_velocity_pre";
      PostChain chain = loadProcessor(mc, chainName);
      if (chain == null) {
         return;
      }

      MotionBlurStrengthCalc.Result res = MotionBlurStrengthCalc.calculate(
         mod.strength.getValue(), frameTimer.getFPS(), frameTimer.getRefreshRate(),
         mod.fpsScale.isValue(), mod.rrc.isValue(), mod.samples.getInt(), mod.quality.getSelected()
      );
      int profile = mod.weighted.isValue() ? 1 : 0;
      int useDepth = mod.useDepth.isValue() ? 1 : 0;
      MotionBlurManagedUniformBuffer uboHolder = f5SingleBlur ? f5EntityUBO : preEntityUBO;

      try {
         if (writeUniforms(chain, "PreEntityBlurUniforms", uboHolder, res.strength(), main.width, main.height, profile, res.sampleAmount(), useDepth)) {
            chain.process(main, frameAllocator);
         }
      } catch (RuntimeException e) {
         if (!uboHolder.resetIfClosed(e)) {
            throw e;
         }
      }
   }

   public static void applyPostRenderVelocityOnly() {
      if (!shouldRun() || !usesVelocityBlur() || frameAllocator == null) {
         return;
      }
      MotionBlur mod = MotionBlur.getInstance();
      Minecraft mc = Minecraft.getInstance();
      RenderTarget main = mc.getMainRenderTarget();
      if (main == null || main.width <= 0 || main.height <= 0 || main.getColorTexture() == null) {
         return;
      }

      PostChain chain = loadProcessor(mc, "nv_motion_blur_velocity_post");
      if (chain == null) {
         return;
      }

      MotionBlurStrengthCalc.Result res = MotionBlurStrengthCalc.calculate(
         mod.strength.getValue(), frameTimer.getFPS(), frameTimer.getRefreshRate(),
         mod.fpsScale.isValue(), mod.rrc.isValue(), mod.samples.getInt(), mod.quality.getSelected()
      );
      int profile = mod.weighted.isValue() ? 1 : 0;
      int useDepth = mod.useDepth.isValue() ? 1 : 0;

      try {
         if (writeUniforms(chain, "PostRenderBlurUniforms", postRenderUBO, res.strength(), main.width, main.height, profile, res.sampleAmount(), useDepth)) {
            chain.process(main, frameAllocator);
         }
      } catch (RuntimeException e) {
         if (!postRenderUBO.resetIfClosed(e)) {
            throw e;
         }
      }
   }

   public static void applyDeferredTemporalBlur() {
      if (deferredTemporalApplied || frameAllocator == null || !shouldRun()) {
         return;
      }
      deferredTemporalApplied = true;
      MotionBlur mod = MotionBlur.getInstance();
      String m = mod.mode.getSelected();
      if ("Hybrid".equals(m) || "Frame Blending".equals(m)) {
         MotionBlurFrameBlending.applyFrameBlending(frameAllocator, frameTimer.getFPS(), mod.frameBlendSamples.getInt(), mod.strength.getValue());
      } else if ("Accumulation".equals(m)) {
         if ("Max".equals(mod.accumMode.getSelected())) {
            MotionBlurFrameBlending.applyAccumulationMax(frameAllocator, mod.strength.getValue());
         } else {
            MotionBlurFrameBlending.applyAccumulationMix(frameAllocator, mod.strength.getValue());
         }
      }
   }

   public static void invalidate() {
      preEntityUBO.reset();
      f5EntityUBO.reset();
      postRenderUBO.reset();
      MotionBlurFrameBlending.invalidate();
      frameAllocator = null;
      deferredTemporalApplied = false;
   }

   private static PostChain loadProcessor(Minecraft mc, String name) {
      try {
         ShaderManager.CompilationCache cache = ((MotionBlurShaderManagerAccessor)mc.getShaderManager()).nvBlur$getCompilationCache();
         if (cache == null) {
            return null;
         }
         PostChain chain = cache.getOrLoadPostChain(Identifier.fromNamespaceAndPath("nevervisuals", name), LevelTargetBundle.MAIN_TARGETS);
         loadErrorLogged.remove(name);
         return chain;
      } catch (Exception e) {
         if (loadErrorLogged.add(name)) {
            LoggerUtil.error("[NeverVisuals] Failed to load post chain " + name + ": " + e.getMessage());
         }
         return null;
      }
   }

   private static boolean writeUniforms(
      PostChain chain,
      String uniformName,
      MotionBlurManagedUniformBuffer bufferHolder,
      float strength,
      float width,
      float height,
      int profile,
      int samples,
      int useDepth
   ) {
      List<PostPass> passes = ((MotionBlurPostChainAccessor)chain).nvBlur$getPasses();
      if (passes.isEmpty()) {
         return false;
      }
      Map<String, GpuBuffer> uniforms = ((MotionBlurPostPassAccessor)passes.getFirst()).nvBlur$getCustomUniforms();
      if (!uniforms.containsKey(uniformName)) {
         return false;
      }
      try {
         GpuBuffer ubo = bufferHolder.put(chain, uniforms, uniformName);
         MotionBlurGpuUtil.writeStd140(ubo, UBO_SIZE, b -> b
            .putMat4f(cameraState.getMvInverse())
            .putMat4f(cameraState.getProjInverse())
            .putMat4f(cameraState.getPrevModelView())
            .putMat4f(cameraState.getPrevProjection())
            .putVec3(cameraState.getDx(), cameraState.getDy(), cameraState.getDz())
            .putVec2(width, height)
            .putFloat(strength)
            .putInt(samples)
            .putInt(profile)
            .putInt(useDepth)
            .putInt(0)
         );
         return true;
      } catch (RuntimeException e) {
         if (bufferHolder.resetIfClosed(e)) {
            return false;
         }
         throw e;
      }
   }
}
