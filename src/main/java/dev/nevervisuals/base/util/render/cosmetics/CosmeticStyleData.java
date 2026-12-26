package dev.nevervisuals.base.util.render.cosmetics;

import java.awt.Color;

public record CosmeticStyleData(String style, int color, boolean rainbow, float size, boolean baby) {
   public CosmeticStyleData(String style, int color, boolean rainbow, float size) {
      this(style, color, rainbow, size, true);
   }

   public boolean is(String name) {
      return this.style != null && this.style.equalsIgnoreCase(name);
   }

   public int tint(float offset) {
      if (!this.rainbow) {
         return this.color | 0xFF000000;
      } else {
         double t = System.nanoTime() / 1.0E9;
         float[] hsb = Color.RGBtoHSB(this.color >> 16 & 0xFF, this.color >> 8 & 0xFF, this.color & 0xFF, null);
         float h = (float)((t * 0.12 + offset) % 1.0);
         return 0xFF000000 | Color.HSBtoRGB(h, Math.max(0.45F, Math.min(0.85F, hsb[1])), Math.max(0.8F, hsb[2])) & 16777215;
      }
   }
}
