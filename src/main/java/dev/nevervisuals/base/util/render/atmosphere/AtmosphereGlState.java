package dev.nevervisuals.base.util.render.atmosphere;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.nevervisuals.base.util.render.compat.GlStateSync;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;

/**
 * GLES 3.2 / MobileGlues safe GL state guard for Atmosphere's raw GL passes.
 * Never touches glPolygonMode or GL_FRAMEBUFFER_SRGB and syncs cached state through GlStateManager.
 */
final class AtmosphereGlState implements AutoCloseable {
   private static final int TRACKED_UNITS = 9;
   private static final int GL_RASTERIZER_DISCARD = 0x8C89;

   private final int drawFbo;
   private final int readFbo;
   private final int program;
   private final int vao;
   private final int arrayBuffer;
   private final int unpackBuffer;
   private final int activeTexture;
   private final int[] viewport = new int[4];
   private final int[] textures = new int[TRACKED_UNITS];
   private final int[] samplers = new int[TRACKED_UNITS];
   private final boolean blend;
   private final boolean depthTest;
   private final boolean cull;
   private final boolean scissor;
   private final boolean stencil;
   private final boolean rasterizerDiscard;
   private final boolean depthMask;
   private final boolean colorMaskR;
   private final boolean colorMaskG;
   private final boolean colorMaskB;
   private final boolean colorMaskA;
   private final int blendSrcRgb;
   private final int blendDstRgb;
   private final int blendSrcAlpha;
   private final int blendDstAlpha;
   private final int blendEqRgb;
   private final int blendEqAlpha;
   private final int depthFunc;
   private boolean closed;

   AtmosphereGlState() {
      RenderSystem.assertOnRenderThread();
      this.drawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
      this.readFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
      this.program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
      this.vao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
      this.arrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
      this.unpackBuffer = GL11.glGetInteger(0x88EF); // GL_PIXEL_UNPACK_BUFFER_BINDING
      this.activeTexture = GL11.glGetInteger(0x84E0); // GL_ACTIVE_TEXTURE

      IntBuffer vp = BufferUtils.createIntBuffer(4);
      GL11.glGetIntegerv(GL11.GL_VIEWPORT, vp);
      vp.get(this.viewport);

      for (int i = 0; i < TRACKED_UNITS; i++) {
         GlStateManager._activeTexture(0x84C0 + i);
         this.textures[i] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
         this.samplers[i] = GL11.glGetInteger(0x8919); // GL_SAMPLER_BINDING
      }
      GlStateManager._activeTexture(this.activeTexture);

      this.blend = GL11.glIsEnabled(GL11.GL_BLEND);
      this.depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
      this.cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
      this.scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
      this.stencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
      this.rasterizerDiscard = GL11.glIsEnabled(GL_RASTERIZER_DISCARD);
      this.depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);

      ByteBuffer cm = BufferUtils.createByteBuffer(4);
      GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, cm);
      this.colorMaskR = cm.get(0) != 0;
      this.colorMaskG = cm.get(1) != 0;
      this.colorMaskB = cm.get(2) != 0;
      this.colorMaskA = cm.get(3) != 0;

      this.blendSrcRgb = GL11.glGetInteger(0x80C9);
      this.blendDstRgb = GL11.glGetInteger(0x80C8);
      this.blendSrcAlpha = GL11.glGetInteger(0x80CB);
      this.blendDstAlpha = GL11.glGetInteger(0x80CA);
      this.blendEqRgb = GL11.glGetInteger(0x8009);
      this.blendEqAlpha = GL11.glGetInteger(0x883D);
      this.depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
   }

   @Override
   public void close() {
      if (this.closed) {
         return;
      }
      this.closed = true;
      GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, this.drawFbo);
      GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, this.readFbo);
      GlStateManager._viewport(this.viewport[0], this.viewport[1], this.viewport[2], this.viewport[3]);

      for (int i = 0; i < TRACKED_UNITS; i++) {
         GlStateManager._activeTexture(0x84C0 + i);
         GlStateManager._bindTexture(this.textures[i]);
         GL33.glBindSampler(i, this.samplers[i]);
      }
      GlStateManager._activeTexture(this.activeTexture);

      GlStateManager._blendFuncSeparate(this.blendSrcRgb, this.blendDstRgb, this.blendSrcAlpha, this.blendDstAlpha);
      GL20.glBlendEquationSeparate(this.blendEqRgb, this.blendEqAlpha);
      GlStateManager._depthFunc(this.depthFunc);
      GlStateManager._depthMask(this.depthMask);
      GlStateManager._colorMask(this.colorMaskR, this.colorMaskG, this.colorMaskB, this.colorMaskA);

      if (this.blend) GlStateManager._enableBlend(); else GlStateManager._disableBlend();
      if (this.depthTest) GlStateManager._enableDepthTest(); else GlStateManager._disableDepthTest();
      if (this.cull) GlStateManager._enableCull(); else GlStateManager._disableCull();
      if (this.scissor) GlStateManager._enableScissorTest(); else GlStateManager._disableScissorTest();
      if (this.stencil) GL11.glEnable(GL11.GL_STENCIL_TEST); else GL11.glDisable(GL11.GL_STENCIL_TEST);
      if (this.rasterizerDiscard) GL11.glEnable(GL_RASTERIZER_DISCARD); else GL11.glDisable(GL_RASTERIZER_DISCARD);

      GL20.glUseProgram(this.program);
      GL30.glBindVertexArray(this.vao);
      GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.arrayBuffer);
      GL15.glBindBuffer(0x88EC, this.unpackBuffer);

      GlStateSync.resetAllAfterRawGl();
      if (this.drawFbo > 0) {
         GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, this.drawFbo);
      }
      if (this.readFbo > 0) {
         GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, this.readFbo);
      }
      GlStateManager._viewport(this.viewport[0], this.viewport[1], this.viewport[2], this.viewport[3]);
   }
}
