package dev.nevervisuals.base.util.render.handshader;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.base.util.render.compat.RawFramebuffer;
import dev.nevervisuals.base.util.render.compat.RawGlState;
import dev.nevervisuals.base.util.render.shader.Shader;
import dev.nevervisuals.implement.features.modules.visuals.HandShaders;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/**
 * GLES 3.2 / MobileGlues safe Hand Shaders engine.
 * Uses RenderSystem CommandEncoder copyTextureToTexture into managed TextureTargets
 * and binds the main RenderTarget FBO explicitly during compositing.
 */
public final class HandShaderEngine {
   private static TextureTarget beforeTarget = null;
   private static TextureTarget afterTarget = null;
   private static int texW = -1;
   private static int texH = -1;
   private static int vao = -1;
   private static int vbo = -1;
   private static Shader shader = null;
   private static boolean capturedBefore = false;
   private static boolean disabled = false;

   private HandShaderEngine() {
   }

   public static void onBeforeHandRender() {
      capturedBefore = false;
      if (disabled) {
         return;
      }
      HandShaders mod = HandShaders.getInstance();
      if (mod == null || !mod.isEnabled()) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null || mc.player == null || mc.getWindow() == null || !mc.options.getCameraType().isFirstPerson()) {
         return;
      }
      RenderTarget main = mc.getMainRenderTarget();
      if (!RawFramebuffer.isUsable(main) || main.width <= 0 || main.height <= 0) {
         return;
      }
      try {
         ensureTargets(main.width, main.height);
         RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
            main.getColorTexture(), beforeTarget.getColorTexture(), 0, 0, 0, 0, 0, main.width, main.height
         );
         capturedBefore = true;
      } catch (Throwable t) {
         disabled = true;
         LoggerUtil.error("[NeverVisuals] HandShaderEngine disabled during capture: " + t.getMessage());
      }
   }

   public static void onAfterHandRender() {
      if (!capturedBefore || disabled) {
         return;
      }
      capturedBefore = false;
      HandShaders mod = HandShaders.getInstance();
      if (mod == null || !mod.isEnabled()) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      RenderTarget main = mc.getMainRenderTarget();
      if (!RawFramebuffer.isUsable(main) || main.width != texW || main.height != texH || main.width <= 0 || main.height <= 0) {
         return;
      }
      try {
         RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
            main.getColorTexture(), afterTarget.getColorTexture(), 0, 0, 0, 0, 0, main.width, main.height
         );
         int beforeTex = RawFramebuffer.textureId(beforeTarget.getColorTexture());
         int afterTex = RawFramebuffer.textureId(afterTarget.getColorTexture());
         if (beforeTex <= 0 || afterTex <= 0) {
            return;
         }

         try (RawGlState ignored = RawGlState.capture(); RawFramebuffer.Binding ignoredFb = RawFramebuffer.bind(main)) {
            if (shader == null) {
               shader = new Shader("handshader", "hand_overlay");
            }
            ensureQuad();

            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GlStateManager._blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);

            int col = mod.getEffectiveColor();
            float r = ((col >> 16) & 0xFF) / 255.0F;
            float g = ((col >> 8) & 0xFF) / 255.0F;
            float b = (col & 0xFF) / 255.0F;

            shader.bind();
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, beforeTex);
            shader.setUniform1i("uBeforeTex", 0);
            GlStateManager._activeTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, afterTex);
            shader.setUniform1i("uAfterTex", 1);
            shader.setUniform2f("uResolution", main.width, main.height);
            shader.setUniform3f("uColor", r, g, b);
            shader.setUniform1f("uTime", (float)(System.currentTimeMillis() % 10_000_000L) / 1000.0F);
            shader.setUniform1f("uSpeed", mod.speed.getValue());
            shader.setUniform1f("uGlow", mod.glow.getValue());
            shader.setUniform1i("uMode", modeIndex(mod.mode.getSelected()));
            shader.setUniform1i("uShaderOnly", mod.shaderOnly.isValue() ? 1 : 0);

            GL30.glBindVertexArray(vao);
            GL11.glDrawArrays(GL11.GL_TRIANGLE_STRIP, 0, 4);
            GL30.glBindVertexArray(0);
            shader.unbind();
         }
      } catch (Throwable t) {
         disabled = true;
         LoggerUtil.error("[NeverVisuals] HandShaderEngine disabled during composite: " + t.getMessage());
      }
   }

   private static int modeIndex(String mode) {
      return switch (mode == null ? "" : mode) {
         case "Stars" -> 1;
         case "Web" -> 2;
         case "Plasma" -> 3;
         case "Fire" -> 4;
         case "Smoke" -> 5;
         case "Snow" -> 6;
         case "Stripes" -> 7;
         case "Solid" -> 8;
         default -> 0;
      };
   }

   private static void ensureTargets(int w, int h) {
      if (beforeTarget == null || afterTarget == null || w != texW || h != texH) {
         if (beforeTarget != null) beforeTarget.destroyBuffers();
         if (afterTarget != null) afterTarget.destroyBuffers();
         beforeTarget = new TextureTarget("never_hand_before", w, h, false);
         afterTarget = new TextureTarget("never_hand_after", w, h, false);
         texW = w;
         texH = h;
      }
   }

   private static void ensureQuad() {
      if (vao != -1) {
         return;
      }
      float[] verts = new float[]{
         -1.0F, -1.0F, 0.0F, 0.0F,
          1.0F, -1.0F, 1.0F, 0.0F,
         -1.0F,  1.0F, 0.0F, 1.0F,
          1.0F,  1.0F, 1.0F, 1.0F
      };
      vao = GL30.glGenVertexArrays();
      vbo = GL15.glGenBuffers();
      GL30.glBindVertexArray(vao);
      GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
      GL15.glBufferData(GL15.GL_ARRAY_BUFFER, verts, GL15.GL_STATIC_DRAW);
      GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 16, 0L);
      GL20.glEnableVertexAttribArray(0);
      GL20.glVertexAttribPointer(1, 2, GL11.GL_FLOAT, false, 16, 8L);
      GL20.glEnableVertexAttribArray(1);
      GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
      GL30.glBindVertexArray(0);
   }
}
