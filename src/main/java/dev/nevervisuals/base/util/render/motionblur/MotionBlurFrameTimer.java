package dev.nevervisuals.base.util.render.motionblur;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;

public final class MotionBlurFrameTimer {
   private long lastNano;
   private float currentFPS = 60.0F;

   public void beginFrame() {
      long now = System.nanoTime();
      if (this.lastNano != 0L) {
         float dt = (now - this.lastNano) / 1.0E9F;
         if (dt > 0.0F && dt < 1.0F) {
            this.currentFPS = 1.0F / dt;
         }
      }
      this.lastNano = now;
   }

   public float getFPS() {
      return this.currentFPS;
   }

   public int getRefreshRate() {
      Window window = Minecraft.getInstance().getWindow();
      if (window != null) {
         int hz = window.getRefreshRate();
         if (hz > 0) {
            return hz;
         }
      }
      return 60;
   }
}
