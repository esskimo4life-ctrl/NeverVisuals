package net.minecraft.client.render;

import com.mojang.blaze3d.vertex.MeshData;
import dev.nevervisuals.base.util.render.compat.GLCompat;
import dev.nevervisuals.base.util.render.compat.LegacyRenderLayers;

public final class BufferRenderer {
   private BufferRenderer() {
   }

   public static void draw(MeshData buffer) {
      if (buffer != null) {
         LegacyRenderLayers.draw(buffer, GLCompat.getBoundTextureIdentifier(), GLCompat.getLegacyBlendMode(), GLCompat.isDepthTestEnabled());
      }
   }

   public static void drawWithGlobalProgram(MeshData buffer) {
      draw(buffer);
   }
}
