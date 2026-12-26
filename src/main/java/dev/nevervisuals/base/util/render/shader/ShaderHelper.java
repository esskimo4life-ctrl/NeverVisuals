package dev.nevervisuals.base.util.render.shader;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.render.compat.RawShaderDraw;

public final class ShaderHelper implements QuickImports {
   private ShaderHelper() {
   }

   public static void drawFullScreenQuad() {
      RenderSystem.assertOnRenderThread();
      BufferBuilder bufferBuilder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
      bufferBuilder.addVertex(-1.0F, -1.0F, 0.0F);
      bufferBuilder.addVertex(1.0F, -1.0F, 0.0F);
      bufferBuilder.addVertex(1.0F, 1.0F, 0.0F);
      bufferBuilder.addVertex(-1.0F, 1.0F, 0.0F);
      RawShaderDraw.draw(bufferBuilder.buildOrThrow());
   }
}
