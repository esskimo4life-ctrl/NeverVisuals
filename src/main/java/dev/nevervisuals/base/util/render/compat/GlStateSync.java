package dev.nevervisuals.base.util.render.compat;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.nevervisuals.api.accessor.IGlCommandEncoderReset;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;

/**
 * Synchronizes Minecraft's GlStateManager and GlCommandEncoder caches after raw OpenGL rendering.
 */
public final class GlStateSync {
   private static final int GL_PIXEL_UNPACK_BUFFER = 0x88EC;
   private static final int GL_RASTERIZER_DISCARD = 0x8C89;

   private GlStateSync() {
   }

   public static void resetAllAfterRawGl() {
      RenderSystem.assertOnRenderThread();

      GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
      GL20.glUseProgram(0);
      GL30.glBindVertexArray(0);
      GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
      GL15.glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);

      for (int i = 0; i < GlStateManager.TEXTURES.length; i++) {
         GL33.glBindSampler(i, 0);
         GlStateManager.TEXTURES[i].binding = -1;
      }
      GL13.glActiveTexture(GL13.GL_TEXTURE0);
      GlStateManager.activeTexture = 0;

      GL11.glDisable(GL11.GL_BLEND);
      GlStateManager.BLEND.mode.enabled = false;
      GlStateManager.BLEND.srcRgb = -1;
      GlStateManager.BLEND.dstRgb = -1;
      GlStateManager.BLEND.srcAlpha = -1;
      GlStateManager.BLEND.dstAlpha = -1;

      GL11.glDisable(GL11.GL_DEPTH_TEST);
      GlStateManager.DEPTH.mode.enabled = false;
      GlStateManager.DEPTH.func = -1;

      GL11.glDepthMask(true);
      GlStateManager.DEPTH.mask = true;

      GL11.glDisable(GL11.GL_CULL_FACE);
      GlStateManager.CULL.enable.enabled = false;

      GL11.glDisable(GL11.GL_SCISSOR_TEST);
      GlStateManager.SCISSOR.mode.enabled = false;

      GL11.glDisable(GL11.GL_STENCIL_TEST);
      GL11.glDisable(GL_RASTERIZER_DISCARD);

      GL11.glColorMask(true, true, true, true);
      GlStateManager.COLOR_MASK.red = true;
      GlStateManager.COLOR_MASK.green = true;
      GlStateManager.COLOR_MASK.blue = true;
      GlStateManager.COLOR_MASK.alpha = true;

      GlStateManager.readFbo = -1;
      GlStateManager.writeFbo = -1;

      var encoder = RenderSystem.getDevice().createCommandEncoder();
      if (encoder instanceof IGlCommandEncoderReset reset) {
         reset.never$resetCachedState();
      }
   }

   public static void invalidateTextureCache() {
      for (int i = 0; i < GlStateManager.TEXTURES.length; i++) {
         GlStateManager.TEXTURES[i].binding = -1;
      }
   }
}
