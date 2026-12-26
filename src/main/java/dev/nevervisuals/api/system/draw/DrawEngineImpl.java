package dev.nevervisuals.api.system.draw;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.BufferRenderer;
import org.joml.Matrix4f;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.render.compat.GLCompat;

public class DrawEngineImpl implements DrawEngine, QuickImports {
   @Override
   public void quad(Matrix4f matrix4f, BufferBuilder buffer, float x, float y, float width, float height) {
      buffer.addVertex(matrix4f, x, y, 0.0F);
      buffer.addVertex(matrix4f, x, y + height, 0.0F);
      buffer.addVertex(matrix4f, x + width, y + height, 0.0F);
      buffer.addVertex(matrix4f, x + width, y, 0.0F);
   }

   @Override
   public void quad(Matrix4f matrix4f, BufferBuilder buffer, float x, float y, float width, float height, int color) {
      buffer.addVertex(matrix4f, x, y, 0.0F).setColor(color);
      buffer.addVertex(matrix4f, x, y + height, 0.0F).setColor(color);
      buffer.addVertex(matrix4f, x + width, y + height, 0.0F).setColor(color);
      buffer.addVertex(matrix4f, x + width, y, 0.0F).setColor(color);
   }

   @Override
   public void quad(Matrix4f matrix4f, float x, float y, float width, float height, int color) {
      GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
      BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
      buffer.addVertex(matrix4f, x, y + height, 0.0F).setUv(0.0F, 0.0F).setColor(color);
      buffer.addVertex(matrix4f, x + width, y + height, 0.0F).setUv(0.0F, 1.0F).setColor(color);
      buffer.addVertex(matrix4f, x + width, y, 0.0F).setUv(1.0F, 1.0F).setColor(color);
      buffer.addVertex(matrix4f, x, y, 0.0F).setUv(1.0F, 0.0F).setColor(color);
      BufferRenderer.drawWithGlobalProgram(buffer.buildOrThrow());
   }
}
