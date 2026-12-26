package dev.nevervisuals.base.util.render.compat;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

public final class RawFramebuffer {
   private static final int CLEAR_COLOR = 0;
   private static int framebuffer;

   private RawFramebuffer() {
   }

   public static RawFramebuffer.Binding bind(RenderTarget target) {
      RenderSystem.assertOnRenderThread();
      int[] vp = new int[4];
      GL11.glGetIntegerv(GL11.GL_VIEWPORT, vp);
      RawFramebuffer.Binding previous = new RawFramebuffer.Binding(GL11.glGetInteger(36006), GL11.glGetInteger(36010), vp[0], vp[1], vp[2], vp[3]);
      bindDirect(target);
      return previous;
   }

   public static void bindDirect(RenderTarget target) {
      RenderSystem.assertOnRenderThread();
      if (framebuffer == 0) {
         framebuffer = GL30.glGenFramebuffers();
      }

      GL30.glBindFramebuffer(36160, framebuffer);
      GL30.glFramebufferTexture2D(36160, 36064, 3553, textureId(target == null ? null : target.getColorTexture()), 0);
      GL30.glFramebufferTexture2D(36160, 36096, 3553, textureId(target == null ? null : target.getDepthTexture()), 0);
      GL11.glDrawBuffer(36064);
      if (target != null && target.width > 0 && target.height > 0) {
         GlStateManager._viewport(0, 0, target.width, target.height);
      }
   }

   public static boolean hasManagedBinding() {
      return framebuffer != 0 && GL11.glGetInteger(36006) == framebuffer;
   }

   public static void copy(RenderTarget source, RenderTarget target, boolean copyDepth) {
      if (isUsable(source) && isUsable(target)) {
         int width = Math.min(source.width, target.width);
         int height = Math.min(source.height, target.height);
         CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
         encoder.copyTextureToTexture(source.getColorTexture(), target.getColorTexture(), 0, 0, 0, 0, 0, width, height);
         if (copyDepth && source.getDepthTexture() != null && target.getDepthTexture() != null) {
            encoder.copyTextureToTexture(source.getDepthTexture(), target.getDepthTexture(), 0, 0, 0, 0, 0, width, height);
         }
      }
   }

   public static void clear(RenderTarget target) {
      if (isUsable(target)) {
         CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
         if (target.getDepthTexture() != null) {
            encoder.clearColorAndDepthTextures(target.getColorTexture(), CLEAR_COLOR, target.getDepthTexture(), 1.0);
         } else {
            encoder.clearColorTexture(target.getColorTexture(), CLEAR_COLOR);
         }
      }
   }

   public static boolean isUsable(RenderTarget target) {
      return target != null
         && target.getColorTexture() != null
         && !target.getColorTexture().isClosed()
         && (target.getDepthTexture() == null || !target.getDepthTexture().isClosed());
   }

   public static int textureId(GpuTexture texture) {
      return texture instanceof GlTexture glTexture && !glTexture.isClosed() ? glTexture.glId() : 0;
   }

   public static final class Binding implements AutoCloseable {
      private final int drawFramebuffer;
      private final int readFramebuffer;
      private final int vpX;
      private final int vpY;
      private final int vpW;
      private final int vpH;
      private boolean closed;

      private Binding(int drawFramebuffer, int readFramebuffer, int vpX, int vpY, int vpW, int vpH) {
         this.drawFramebuffer = drawFramebuffer;
         this.readFramebuffer = readFramebuffer;
         this.vpX = vpX;
         this.vpY = vpY;
         this.vpW = vpW;
         this.vpH = vpH;
      }

      @Override
      public void close() {
         if (!this.closed) {
            this.closed = true;
            GL30.glBindFramebuffer(36009, this.drawFramebuffer);
            GL30.glBindFramebuffer(36008, this.readFramebuffer);
            GlStateManager._viewport(this.vpX, this.vpY, this.vpW, this.vpH);
         }
      }
   }
}
