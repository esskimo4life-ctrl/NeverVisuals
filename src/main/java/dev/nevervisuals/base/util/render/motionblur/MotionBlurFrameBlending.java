package dev.nevervisuals.base.util.render.motionblur;

import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.framegraph.FramePass;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.resource.ResourceHandle;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.mixins.accessor.MotionBlurPostChainAccessor;
import dev.nevervisuals.mixins.accessor.MotionBlurPostPassAccessor;
import dev.nevervisuals.mixins.accessor.MotionBlurShaderManagerAccessor;
import java.util.Arrays;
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

public final class MotionBlurFrameBlending {
   private static final int MAX_SAMPLES = 24;
   private static final Identifier FRAME_BLENDING_ID = Identifier.fromNamespaceAndPath("nevervisuals", "nv_motion_blur_frame_blending");
   private static final Identifier FRAME_BLENDING_GL_ID = Identifier.fromNamespaceAndPath("nevervisuals", "nv_motion_blur_frame_blending_gl");
   private static final Identifier ACCUMULATION_MAX_ID = Identifier.fromNamespaceAndPath("nevervisuals", "nv_motion_blur_accumulation_max");
   private static final Identifier ACCUMULATION_MIX_ID = Identifier.fromNamespaceAndPath("nevervisuals", "nv_motion_blur_accumulation_mix");
   private static final String[] SAMPLE_NAMES = new String[MAX_SAMPLES];

   private static final int COMBINE_UBO_SIZE = new Std140SizeCalculator()
      .putFloat().putInt()
      .putFloat().putFloat().putFloat().putFloat().putFloat().putFloat()
      .putFloat().putFloat().putFloat().putFloat().putFloat().putFloat()
      .putFloat().putFloat().putFloat().putFloat().putFloat().putFloat()
      .putFloat().putFloat().putFloat().putFloat().putFloat().putFloat()
      .putFloat().putFloat()
      .get();
   private static final int ACCUM_UBO_SIZE = new Std140SizeCalculator().putFloat().putInt().putInt().putInt().get();

   private static final MotionBlurManagedUniformBuffer.Ring combineUBORing = new MotionBlurManagedUniformBuffer.Ring("NV_MotionBlur_FrameBlendUBO", COMBINE_UBO_SIZE);
   private static final MotionBlurManagedUniformBuffer accumSimpleUBO = new MotionBlurManagedUniformBuffer("NV_MotionBlur_AccumUBO", ACCUM_UBO_SIZE);

   private static final RenderTarget[] historyTargets = new RenderTarget[MAX_SAMPLES];
   private static final MutableTextureInput[] historyInputs = new MutableTextureInput[MAX_SAMPLES];
   private static final double[] historyTimestamps = new double[MAX_SAMPLES];
   private static final int[] weightedIndices = new int[MAX_SAMPLES];
   private static final float[] weightedWeights = new float[MAX_SAMPLES];
   private static final int[] compactIndices = new int[MAX_SAMPLES];
   private static final float[] compactWeights = new float[MAX_SAMPLES];

   private static int historyWriteIndex;
   private static int historyFilled;
   private static float smoothedFps = 60.0F;
   private static int historyW;
   private static int historyH;

   private static RenderTarget accumReadTarget;
   private static RenderTarget accumWriteTarget;
   private static MutableTextureInput injectedMainInput;
   private static MutableTextureInput injectedPrevInput;
   private static boolean accumHasPrevious;
   private static int accumW;
   private static int accumH;

   private static final Set<String> loadErrorLogged = new HashSet<>();

   static {
      for (int i = 0; i < MAX_SAMPLES; i++) {
         SAMPLE_NAMES[i] = "Sample" + i;
      }
   }

   private MotionBlurFrameBlending() {
   }

   public static void applyFrameBlending(GraphicsResourceAllocator allocator, float fps, int requestedSamples, float strength) {
      Minecraft mc = Minecraft.getInstance();
      RenderTarget main = mc.getMainRenderTarget();
      if (main == null || main.width <= 0 || main.height <= 0 || main.getColorTexture() == null) {
         return;
      }

      if (fps > 0.0F && fps < 10000.0F) {
         smoothedFps += (fps - smoothedFps) * 0.15F;
      }

      int sampleCount = Math.clamp(requestedSamples, 1, MAX_SAMPLES);
      if (strength <= 0.0F) {
         historyWriteIndex = 0;
         historyFilled = 0;
         return;
      }

      ensureHistoryTargets(main.width, main.height);
      double nowSec = System.nanoTime() / 1.0E9;
      pushHistoryFrame(main, nowSec);

      int active = buildWeightedSampleList(nowSec, sampleCount, smoothedFps, strength);
      if (active <= 1) {
         return;
      }

      PostChain chain = loadPostChain(mc, sampleCount <= 12 ? FRAME_BLENDING_GL_ID : FRAME_BLENDING_ID, "frame_blending");
      if (chain == null) {
         return;
      }

      List<PostPass> passes = ((MotionBlurPostChainAccessor)chain).nvBlur$getPasses();
      if (passes.isEmpty()) {
         return;
      }
      PostPass pass = passes.getFirst();
      Map<String, GpuBuffer> uniforms = ((MotionBlurPostPassAccessor)pass).nvBlur$getCustomUniforms();

      float totalWeight = 0.0F;
      for (int i = 0; i < active; i++) {
         totalWeight += compactWeights[i];
      }
      float invTotal = totalWeight > 1.0E-5F ? 1.0F / totalWeight : 1.0F;

      try {
         GpuBuffer ubo = combineUBORing.putNext(chain, uniforms, "FrameBlendParamsUniforms");
         final int finalActive = active;
         MotionBlurGpuUtil.writeStd140(ubo, COMBINE_UBO_SIZE, b -> {
            b.putFloat(invTotal).putInt(finalActive);
            for (int i = 0; i < MAX_SAMPLES; i++) {
               b.putFloat(i < finalActive ? compactWeights[i] : 0.0F);
            }
            b.putFloat(0.0F).putFloat(0.0F);
         });

         for (int i = 0; i < finalActive; i++) {
            RenderTarget src = historyTargets[compactIndices[i]];
            if (src == null || src.getColorTextureView() == null) {
               return;
            }
            MutableTextureInput input = historyInputs[i];
            if (input == null) {
               input = new MutableTextureInput(SAMPLE_NAMES[i], src);
               historyInputs[i] = input;
            } else {
               input.setTarget(src);
            }
            setSampler(pass, SAMPLE_NAMES[i], input);
         }

         chain.process(main, allocator);
      } catch (RuntimeException e) {
         if (!combineUBORing.resetIfClosed(e)) {
            throw e;
         }
      }
   }

   public static void applyAccumulationMax(GraphicsResourceAllocator allocator, float strength) {
      applyAccumulationInternal(allocator, Math.clamp(strength * 0.65F, 0.05F, 0.96F), true);
   }

   public static void applyAccumulationMix(GraphicsResourceAllocator allocator, float strength) {
      applyAccumulationInternal(allocator, Math.clamp(strength * 0.55F, 0.05F, 0.94F), false);
   }

   private static void applyAccumulationInternal(GraphicsResourceAllocator allocator, float blendFactor, boolean maxMode) {
      Minecraft mc = Minecraft.getInstance();
      RenderTarget main = mc.getMainRenderTarget();
      if (main == null || main.width <= 0 || main.height <= 0 || main.getColorTexture() == null) {
         return;
      }

      ensureAccumTargets(main.width, main.height);
      if (!accumHasPrevious) {
         copyTexture(main, accumReadTarget);
         accumHasPrevious = true;
         return;
      }

      PostChain chain = loadPostChain(mc, maxMode ? ACCUMULATION_MAX_ID : ACCUMULATION_MIX_ID, maxMode ? "accumulation_max" : "accumulation_mix");
      if (chain == null) {
         copyTexture(main, accumReadTarget);
         return;
      }

      List<PostPass> passes = ((MotionBlurPostChainAccessor)chain).nvBlur$getPasses();
      if (passes.isEmpty()) {
         return;
      }
      PostPass pass = passes.getFirst();

      if (injectedMainInput == null) {
         injectedMainInput = new MutableTextureInput("Main", main);
      } else {
         injectedMainInput.setTarget(main);
      }
      if (injectedPrevInput == null) {
         injectedPrevInput = new MutableTextureInput("Prev", accumReadTarget);
      } else {
         injectedPrevInput.setTarget(accumReadTarget);
      }
      setSampler(pass, "Main", injectedMainInput);
      setSampler(pass, "Prev", injectedPrevInput);

      try {
         GpuBuffer ubo = accumSimpleUBO.put(chain, ((MotionBlurPostPassAccessor)pass).nvBlur$getCustomUniforms(), "AccumulationUniforms");
         MotionBlurGpuUtil.writeStd140(ubo, ACCUM_UBO_SIZE, b -> b.putFloat(blendFactor).putInt(0).putInt(0).putInt(0));
         copyTexture(main, accumWriteTarget);
         chain.process(main, allocator);
         copyTexture(main, accumReadTarget);
      } catch (RuntimeException e) {
         if (!accumSimpleUBO.resetIfClosed(e)) {
            throw e;
         }
      }
   }

   public static void invalidate() {
      for (int i = 0; i < historyTargets.length; i++) {
         if (historyTargets[i] != null) {
            historyTargets[i].destroyBuffers();
            historyTargets[i] = null;
         }
         historyInputs[i] = null;
      }
      historyWriteIndex = 0;
      historyFilled = 0;
      historyW = 0;
      historyH = 0;

      if (accumReadTarget != null) {
         accumReadTarget.destroyBuffers();
         accumReadTarget = null;
      }
      if (accumWriteTarget != null) {
         accumWriteTarget.destroyBuffers();
         accumWriteTarget = null;
      }
      injectedMainInput = null;
      injectedPrevInput = null;
      accumHasPrevious = false;
      accumW = 0;
      accumH = 0;

      combineUBORing.reset();
      accumSimpleUBO.reset();
   }

   private static void ensureHistoryTargets(int w, int h) {
      if (historyW == w && historyH == h && historyTargets[0] != null) {
         return;
      }
      for (int i = 0; i < historyTargets.length; i++) {
         if (historyTargets[i] != null) {
            historyTargets[i].destroyBuffers();
         }
         historyTargets[i] = new TextureTarget("NV_MotionBlur_History_" + i, w, h, false);
         historyInputs[i] = null;
      }
      historyW = w;
      historyH = h;
      historyWriteIndex = 0;
      historyFilled = 0;
   }

   private static void ensureAccumTargets(int w, int h) {
      if (accumW == w && accumH == h && accumReadTarget != null && accumWriteTarget != null) {
         return;
      }
      if (accumReadTarget != null) accumReadTarget.destroyBuffers();
      if (accumWriteTarget != null) accumWriteTarget.destroyBuffers();
      accumReadTarget = new TextureTarget("NV_MotionBlur_AccumRead", w, h, false);
      accumWriteTarget = new TextureTarget("NV_MotionBlur_AccumWrite", w, h, false);
      accumW = w;
      accumH = h;
      accumHasPrevious = false;
   }

   private static void pushHistoryFrame(RenderTarget main, double nowSec) {
      RenderTarget dst = historyTargets[historyWriteIndex];
      if (dst == null) {
         return;
      }
      copyTexture(main, dst);
      historyTimestamps[historyWriteIndex] = nowSec;
      historyWriteIndex = (historyWriteIndex + 1) % MAX_SAMPLES;
      if (historyFilled < MAX_SAMPLES) {
         historyFilled++;
      }
   }

   private static int buildWeightedSampleList(double nowSec, int maxSamples, float fps, float strength) {
      Arrays.fill(weightedWeights, 0.0F);
      if (historyFilled <= 1) {
         return 0;
      }
      double windowSec = Math.clamp(strength * (maxSamples / Math.max(24.0F, fps)), 0.008, 0.14);
      int count = Math.min(historyFilled, maxSamples);
      int compactCount = 0;
      for (int i = 0; i < count; i++) {
         int idx = (historyWriteIndex - 1 - i + MAX_SAMPLES) % MAX_SAMPLES;
         double age = nowSec - historyTimestamps[idx];
         if (age > windowSec && compactCount >= 2) {
            break;
         }
         float w = (float)Math.exp(-3.2 * (i / (double)Math.max(1, count - 1)));
         compactIndices[compactCount] = idx;
         compactWeights[compactCount] = Math.max(0.05F, w);
         compactCount++;
      }
      return compactCount;
   }

   private static PostChain loadPostChain(Minecraft mc, Identifier id, String label) {
      try {
         ShaderManager.CompilationCache cache = ((MotionBlurShaderManagerAccessor)mc.getShaderManager()).nvBlur$getCompilationCache();
         if (cache == null) {
            return null;
         }
         PostChain chain = cache.getOrLoadPostChain(id, LevelTargetBundle.MAIN_TARGETS);
         loadErrorLogged.remove(label);
         return chain;
      } catch (Exception e) {
         if (loadErrorLogged.add(label)) {
            LoggerUtil.error("[NeverVisuals] Failed to load post chain " + label + ": " + e.getMessage());
         }
         return null;
      }
   }

   private static void setSampler(PostPass pass, String samplerName, PostPass.Input replacement) {
      List<PostPass.Input> inputs = ((MotionBlurPostPassAccessor)pass).nvBlur$getInputs();
      for (int i = 0; i < inputs.size(); i++) {
         if (samplerName.equals(inputs.get(i).samplerName())) {
            inputs.set(i, replacement);
            return;
         }
      }
      inputs.add(replacement);
   }

   private static void copyTexture(RenderTarget src, RenderTarget dst) {
      if (src == null || dst == null || src.getColorTexture() == null || dst.getColorTexture() == null) {
         return;
      }
      RenderSystem.getDevice()
         .createCommandEncoder()
         .copyTextureToTexture(src.getColorTexture(), dst.getColorTexture(), 0, 0, 0, 0, 0, src.width, src.height);
   }

   private static final class MutableTextureInput implements PostPass.Input {
      private final String samplerName;
      private RenderTarget target;

      MutableTextureInput(String samplerName, RenderTarget target) {
         this.samplerName = samplerName;
         this.target = target;
      }

      void setTarget(RenderTarget target) {
         this.target = target;
      }

      @Override
      public void addToPass(FramePass pass, Map<Identifier, ResourceHandle<RenderTarget>> targets) {
      }

      @Override
      public GpuTextureView texture(Map<Identifier, ResourceHandle<RenderTarget>> targets) {
         return this.target.getColorTextureView();
      }

      @Override
      public String samplerName() {
         return this.samplerName;
      }

      @Override
      public boolean bilinear() {
         return false;
      }
   }
}
