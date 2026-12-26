package dev.nevervisuals.api.system.shape.implement;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL20;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.Shape;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.render.compat.GLCompat;
import dev.nevervisuals.base.util.render.compat.LegacyShaderProgram;
import dev.nevervisuals.base.util.render.compat.RawFramebuffer;
import dev.nevervisuals.base.util.render.compat.RawShaderDraw;

public class Image implements Shape, QuickImports {
   private static final ShaderProgramKey TEXTURE_SHADER = new ShaderProgramKey(
      Identifier.fromNamespaceAndPath("minecraft", "core/never_gui_texture"), DefaultVertexFormat.POSITION_TEX_COLOR, ShaderDefines.EMPTY
   );
   private String texture;
   private Identifier cachedTextureId;
   private int iconCodepoint = -1;

   public Image setIcon(int codepoint) {
      this.iconCodepoint = codepoint;
      this.texture = null;
      this.cachedTextureId = null;
      return this;
   }

   public Image setTexture(String texture) {
      if (texture != this.texture && (texture == null || !texture.equals(this.texture))) {
         this.cachedTextureId = null;
      }

      this.texture = texture;
      this.iconCodepoint = -1;
      return this;
   }

   @Override
   public void render(ShapeProperties shape) {
      if (this.iconCodepoint >= 0) {
         this.renderIcon(shape);
      } else {
         this.renderTexture(shape);
      }
   }

   private void renderIcon(ShapeProperties shape) {
      PoseStack matrix = shape.getMatrix();
      float size = Math.min(shape.getWidth(), shape.getHeight());
      FontRenderer iconFont = Fonts.getSize((int)size, Fonts.Type.ICONS);
      if (iconFont.getPixelSize() != size) {
         iconFont = new FontRenderer(iconFont.getMsdfFont(), size);
      }

      int color = shape.getColor().x;
      float rotation = shape.getRotation();
      if (rotation != 0.0F) {
         float cx = shape.getX() + size * 0.5F;
         float cy = shape.getY() + size * 0.5F;
         matrix.pushPose();
         matrix.translate(cx, cy, 0.0F);
         matrix.mulPose(Axis.ZP.rotationDegrees(rotation));
         matrix.translate(-cx, -cy, 0.0F);
         iconFont.drawIcon(matrix, this.iconCodepoint, shape.getX(), shape.getY(), size, color);
         matrix.popPose();
      } else {
         iconFont.drawIcon(matrix, this.iconCodepoint, shape.getX(), shape.getY(), size, color);
      }
   }

   private void renderTexture(ShapeProperties shape) {
      PoseStack matrix = shape.getMatrix();
      GLCompat.enableBlend();
      GLCompat.defaultBlendFunc();
      GLCompat.disableCull();
      GLCompat.disableDepthTest();
      Identifier id = this.cachedTextureId;
      if (id == null) {
         id = Identifier.parse(this.texture);
         this.cachedTextureId = id;
      }

      GLCompat.setShaderTexture(0, id);
      AbstractTexture tex = mc.getTextureManager().getTexture(id);
      if (tex != null) {
         int glId = RawFramebuffer.textureId(tex.getTexture());
         GlStateManager._activeTexture(33984);
         GlStateManager._bindTexture(glId);
         GL20.glTexParameteri(3553, 10241, 9729);
         GL20.glTexParameteri(3553, 10240, 9729);
      }

      float width = shape.getWidth();
      float x = shape.getX() + width;
      float y = shape.getY();
      matrix.pushPose();
      matrix.translate(x, y, 0.0F);
      matrix.mulPose(Axis.ZP.rotationDegrees(shape.getRotation()));
      matrix.translate(-x, -y, 0.0F);
      BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
      Matrix4f positionMatrix = matrix.last().pose();
      float rotatedWidth = shape.getHeight();
      float rotatedHeight = width;
      int color = shape.getColor().x;
      buffer.addVertex(positionMatrix, x, y + rotatedHeight, 0.0F).setUv(0.0F, 0.0F).setColor(color);
      buffer.addVertex(positionMatrix, x + rotatedWidth, y + rotatedHeight, 0.0F).setUv(0.0F, 1.0F).setColor(color);
      buffer.addVertex(positionMatrix, x + rotatedWidth, y, 0.0F).setUv(1.0F, 1.0F).setColor(color);
      buffer.addVertex(positionMatrix, x, y, 0.0F).setUv(1.0F, 0.0F).setColor(color);
      LegacyShaderProgram shader = LegacyShaderProgram.bind(TEXTURE_SHADER);
      shader.getUniformOrDefault("uRadius").set(0.0F);
      RawShaderDraw.draw(buffer.buildOrThrow());
      matrix.popPose();
      GLCompat.enableCull();
      GLCompat.disableBlend();
      LegacyShaderProgram.restoreEngineProgram();
   }
}
