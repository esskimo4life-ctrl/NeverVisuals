package dev.nevervisuals.base.util.render.world;

import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.pipeline.TextureTarget;

public final class WorldPostTarget {
   private final String label;
   private final TextureFormat format;
   private final boolean useDepth;
   private TextureTarget target;

   public WorldPostTarget(String label, TextureFormat format, boolean useDepth) {
      this.label = label;
      this.format = format;
      this.useDepth = useDepth;
   }

   public TextureTarget ensure(int width, int height) {
      int safeW = Math.max(1, width);
      int safeH = Math.max(1, height);
      if (this.target == null || this.target.width != safeW || this.target.height != safeH) {
         if (this.target != null) {
            this.target.destroyBuffers();
         }

         this.target = new TextureTarget(this.label, safeW, safeH, this.useDepth);
      }

      return this.target;
   }

   public TextureTarget get() {
      return this.target;
   }

   public void release() {
      if (this.target != null) {
         this.target.destroyBuffers();
         this.target = null;
      }
   }
}
