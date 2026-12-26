package dev.nevervisuals.base.util.render.compat;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL33;

public final class GuiTextureRenderer {
   private static final ShaderProgramKey GUI_TEXTURE_SHADER = new ShaderProgramKey(
      Identifier.fromNamespaceAndPath("minecraft", "core/never_gui_texture"),
      DefaultVertexFormat.POSITION_TEX_COLOR,
      ShaderDefines.EMPTY
   );

   private GuiTextureRenderer() {
   }

   public static void draw(
      Object matrices,
      Identifier texture,
      float x,
      float y,
      float width,
      float height,
      float u0,
      float v0,
      float u1,
      float v1,
      int color,
      float radius,
      FilterMode filterMode
   ) {
      Minecraft client = Minecraft.getInstance();
      if (client == null || texture == null || width <= 0.0F || height <= 0.0F) {
         return;
      }

      AbstractTexture abstractTexture = client.getTextureManager().getTexture(texture);
      if (abstractTexture == null) {
         return;
      }

      RenderSystem.assertOnRenderThread();
      int glTexId = RawFramebuffer.textureId(abstractTexture.getTexture());
      if (glTexId == 0) {
         return;
      }

      Matrix4f model = new Matrix4f(GuiMatrixCompat.positionMatrix(matrices));
      float r = ((color >> 16) & 0xFF) / 255.0F * GLCompat.getShaderRed();
      float g = ((color >> 8) & 0xFF) / 255.0F * GLCompat.getShaderGreen();
      float b = (color & 0xFF) / 255.0F * GLCompat.getShaderBlue();
      float a = ((color >>> 24) & 0xFF) / 255.0F * GLCompat.getShaderAlpha();
      int modulatedColor = ((Math.round(a * 255.0F) & 0xFF) << 24)
         | ((Math.round(r * 255.0F) & 0xFF) << 16)
         | ((Math.round(g * 255.0F) & 0xFF) << 8)
         | (Math.round(b * 255.0F) & 0xFF);

      boolean prevDepth = GLCompat.isDepthTestEnabled();
      try {
         GLCompat.enableBlend();
         GLCompat.defaultBlendFunc();
         GLCompat.disableCull();
         GLCompat.disableDepthTest();

         GlStateManager._activeTexture(33984);
         GlStateManager._bindTexture(glTexId);
         GL33.glBindSampler(0, 0);
         int glFilter = filterMode == FilterMode.NEAREST ? GL11.GL_NEAREST : GL11.GL_LINEAR;
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, glFilter);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, glFilter);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);

         LegacyShaderProgram shader = LegacyShaderProgram.bind(GUI_TEXTURE_SHADER);
         shader.getUniformOrDefault("ColorModulator").set(1.0F, 1.0F, 1.0F, 1.0F);
         shader.getUniformOrDefault("uUvRect").set(u0, v0, u1, v1);
         shader.getUniformOrDefault("uSize").set(width, height);
         shader.getUniformOrDefault("uRadius").set(Math.max(0.0F, radius));

         BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
         buffer.addVertex(model, x, y + height, 0.0F).setUv(u0, v1).setColor(modulatedColor);
         buffer.addVertex(model, x + width, y + height, 0.0F).setUv(u1, v1).setColor(modulatedColor);
         buffer.addVertex(model, x + width, y, 0.0F).setUv(u1, v0).setColor(modulatedColor);
         buffer.addVertex(model, x, y, 0.0F).setUv(u0, v0).setColor(modulatedColor);
         RawShaderDraw.draw(buffer.buildOrThrow());
      } finally {
         GlStateManager._activeTexture(33984);
         GlStateManager._bindTexture(0);
         GLCompat.enableCull();
         GLCompat.disableBlend();
         if (prevDepth) {
            GLCompat.enableDepthTest();
         }
         LegacyShaderProgram.restoreEngineProgram();
      }
   }

   public static void draw(Object matrices, Identifier texture, float x, float y, float width, float height, int color, float radius, FilterMode filterMode) {
      draw(matrices, texture, x, y, width, height, 0.0F, 0.0F, 1.0F, 1.0F, color, radius, filterMode);
   }

   public static void shutdown() {
   }
}
