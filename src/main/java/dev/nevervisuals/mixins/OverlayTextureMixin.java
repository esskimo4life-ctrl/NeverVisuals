package dev.nevervisuals.mixins;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import dev.nevervisuals.api.accessor.IHitColorOverlay;
import dev.nevervisuals.implement.features.modules.visuals.HitColor;

@Mixin(OverlayTexture.class)
public abstract class OverlayTextureMixin implements IHitColorOverlay {
   @Shadow
   @Final
   private DynamicTexture texture;

   @Unique
   private int never$lastArgb = HitColor.VANILLA_HURT_ARGB;

   @Override
   public void never$syncHitColor() {
      int desired = HitColor.resolveOverlayArgb();
      if (desired == this.never$lastArgb) {
         return;
      }
      NativeImage pixels = this.texture.getPixels();
      if (pixels == null) {
         return;
      }
      // NativeImage uses ABGR byte order in memory; Minecraft's setPixel accepts ARGB.
      for (int y = 0; y < 8; y++) {
         for (int x = 0; x < 16; x++) {
            pixels.setPixel(x, y, desired);
         }
      }
      this.texture.upload();
      this.never$lastArgb = desired;
   }
}
