package dev.nevervisuals.base.util.render.compat;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.MeshData.DrawState;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL33;

public final class LegacyRenderLayers {
   private static final ShaderProgramKey IMMEDIATE_TEXTURE_SHADER = new ShaderProgramKey(
      Identifier.fromNamespaceAndPath("minecraft", "core/never_texture"), DefaultVertexFormat.POSITION_TEX_COLOR, ShaderDefines.EMPTY
   );
   private static final ShaderProgramKey IMMEDIATE_COLOR_SHADER = new ShaderProgramKey(
      Identifier.fromNamespaceAndPath("minecraft", "core/never_position_color"), DefaultVertexFormat.POSITION_COLOR, ShaderDefines.EMPTY
   );
   private static boolean worldPass;

   public static boolean isWorldPass() {
      return worldPass;
   }

   public static RenderType texturedQuads(Identifier texture) {
      return RenderTypes.beaconBeam(texture, true);
   }

   public static RenderType colorTriangles() {
      return RenderTypes.debugQuads();
   }

   public static RenderType colorQuads() {
      return RenderTypes.debugQuads();
   }

   private LegacyRenderLayers() {
   }

   public static void setWorldPass(boolean value) {
      worldPass = value;
   }

   public static void draw(MeshData buffer, Identifier texture) {
      draw(buffer, texture, LegacyRenderLayers.BlendMode.TRANSLUCENT, true);
   }

   public static void draw(MeshData buffer, Identifier texture, boolean additiveBlend) {
      draw(buffer, texture, additiveBlend ? LegacyRenderLayers.BlendMode.ADDITIVE : LegacyRenderLayers.BlendMode.TRANSLUCENT, true);
   }

   public static void draw(MeshData buffer, Identifier texture, LegacyRenderLayers.BlendMode blendMode, boolean depthTest) {
      if (buffer != null) {
         drawImmediate(buffer, texture, blendMode, depthTest);
      }
   }

   private static void drawImmediate(MeshData buffer, Identifier texture, LegacyRenderLayers.BlendMode blendMode, boolean depthTest) {
      DrawState params = buffer.drawState();
      VertexFormat format = params.format();
      boolean textured = format == DefaultVertexFormat.POSITION_TEX_COLOR || format == DefaultVertexFormat.POSITION_TEX;
      ShaderProgramKey shaderKey;
      if (textured) {
         shaderKey = IMMEDIATE_TEXTURE_SHADER;
      } else {
         if (format != DefaultVertexFormat.POSITION_COLOR
            && format != DefaultVertexFormat.POSITION_COLOR_NORMAL
            && format != DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH) {
            buffer.close();
            return;
         }

         shaderKey = IMMEDIATE_COLOR_SHADER;
      }

      if (textured && texture != null) {
         GLCompat.setShaderTexture(0, texture);
      }

      GlStateManager._activeTexture(33984);
      GL33.glBindSampler(0, 0);
      if (textured) {
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
      }

      GlStateManager._enableBlend();
      applyBlend(blendMode);
      if (worldPass && depthTest) {
         GlStateManager._enableDepthTest();
         GlStateManager._depthFunc(515);
      } else {
         GlStateManager._disableDepthTest();
      }
      GlStateManager._disableCull();
      LegacyShaderProgram.bind(shaderKey);
      if (format == DefaultVertexFormat.POSITION_TEX) {
         int program = GL11.glGetInteger(35725);
         int colorLoc = GL20.glGetAttribLocation(program, "Color");
         if (colorLoc >= 0) {
            GL20.glVertexAttrib4f(colorLoc, 1.0F, 1.0F, 1.0F, 1.0F);
         }
      }

      RawShaderDraw.draw(buffer);
   }

   private static void applyBlend(LegacyRenderLayers.BlendMode mode) {
      switch (mode) {
         case TRANSLUCENT:
            GlStateManager._blendFuncSeparate(770, 771, 1, 771);
            break;
         case ADDITIVE:
            GlStateManager._blendFuncSeparate(770, 1, 1, 1);
            break;
         case SCREEN:
            GlStateManager._blendFuncSeparate(1, 769, 1, 769);
            break;
         case CONSTANT_ALPHA:
            GlStateManager._blendFuncSeparate(770, 32772, 1, 32772);
            break;
         case DESTINATION_ALPHA:
            GlStateManager._blendFuncSeparate(772, 773, 1, 773);
            break;
         case INVERT:
            GlStateManager._blendFuncSeparate(775, 769, 1, 769);
      }
   }

   public enum BlendMode {
      TRANSLUCENT,
      ADDITIVE,
      SCREEN,
      CONSTANT_ALPHA,
      DESTINATION_ALPHA,
      INVERT;
   }
}
