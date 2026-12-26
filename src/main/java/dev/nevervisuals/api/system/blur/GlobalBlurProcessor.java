package dev.nevervisuals.api.system.blur;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.base.util.render.compat.GuiRenderFlusher;
import dev.nevervisuals.base.util.render.compat.RawFramebuffer;
import dev.nevervisuals.base.util.render.world.KawaseBlur;
import dev.nevervisuals.base.util.render.world.WorldPostFx;

public class GlobalBlurProcessor implements QuickImports {
   public static final GlobalBlurProcessor INSTANCE = new GlobalBlurProcessor();
   private final KawaseBlur kawase = new KawaseBlur("nevervisuals-global-blur");
   private TextureTarget resultTarget;
   private TextureTarget sceneTarget;
   private long frameCounter = 0L;
   private long preparedFrame = -1L;
   private boolean loggedFailure = false;

   public void nextFrame() {
      this.frameCounter++;
   }

   public void prepareIfNeeded() {
      if (this.preparedFrame == this.frameCounter) {
         return;
      }
      this.prepare();
      this.preparedFrame = this.frameCounter;
   }

   public void prepare() {
      if (mc == null || mc.gameRenderer == null) {
         return;
      }

      RenderTarget mcBuffer = mc.getMainRenderTarget();
      if (mcBuffer == null || mcBuffer.getColorTexture() == null || mcBuffer.getColorTextureView() == null || mcBuffer.width <= 0 || mcBuffer.height <= 0) {
         return;
      }

      try {
         ((GuiRenderFlusher) mc.gameRenderer).never$flushExtractedGui();
      } catch (Throwable t) {
         if (!this.loggedFailure) {
            this.loggedFailure = true;
            LoggerUtil.warn("[NeverVisuals] GlobalBlur flush failed: " + t.getMessage());
         }
      }

      try {
         if (this.sceneTarget == null || this.sceneTarget.width != mcBuffer.width || this.sceneTarget.height != mcBuffer.height) {
            if (this.sceneTarget != null) {
               this.sceneTarget.destroyBuffers();
            }
            this.sceneTarget = new TextureTarget("never_global_scene", mcBuffer.width, mcBuffer.height, false);
         }
         RenderSystem.getDevice()
            .createCommandEncoder()
            .copyTextureToTexture(mcBuffer.getColorTexture(), this.sceneTarget.getColorTexture(), 0, 0, 0, 0, 0, mcBuffer.width, mcBuffer.height);

         TextureTarget out = this.kawase.runToTarget(
            this.sceneTarget.getColorTextureView(),
            mcBuffer.width,
            mcBuffer.height,
            4,
            2.4F,
            2.4F,
            1.0F,
            1.0F,
            WorldPostFx.linearSampler()
         );
         if (out != null && out.getColorTexture() != null) {
            if (this.resultTarget == null || this.resultTarget.width != out.width || this.resultTarget.height != out.height) {
               if (this.resultTarget != null) {
                  this.resultTarget.destroyBuffers();
               }
               this.resultTarget = new TextureTarget("never_global_blur", out.width, out.height, false);
            }
            RenderSystem.getDevice()
               .createCommandEncoder()
               .copyTextureToTexture(out.getColorTexture(), this.resultTarget.getColorTexture(), 0, 0, 0, 0, 0, out.width, out.height);
         }
      } catch (Throwable t) {
         if (!this.loggedFailure) {
            this.loggedFailure = true;
            LoggerUtil.warn("[NeverVisuals] GlobalBlur prepare failed: " + t.getMessage());
         }
      } finally {
         GlStateManager._viewport(0, 0, mcBuffer.width, mcBuffer.height);
      }
   }

   public int getBlurredTexture() {
      if (this.resultTarget != null && this.resultTarget.getColorTexture() != null) {
         return RawFramebuffer.textureId(this.resultTarget.getColorTexture());
      }
      if (this.sceneTarget != null && this.sceneTarget.getColorTexture() != null) {
         return RawFramebuffer.textureId(this.sceneTarget.getColorTexture());
      }
      return mc.gameRenderer != null && mc.getMainRenderTarget() != null
         ? RawFramebuffer.textureId(mc.getMainRenderTarget().getColorTexture())
         : 0;
   }

   public int getSceneTexture() {
      if (this.sceneTarget != null && this.sceneTarget.getColorTexture() != null) {
         return RawFramebuffer.textureId(this.sceneTarget.getColorTexture());
      }
      return this.getBlurredTexture();
   }

   public boolean isReady() {
      return this.resultTarget != null && this.resultTarget.getColorTexture() != null;
   }
}
