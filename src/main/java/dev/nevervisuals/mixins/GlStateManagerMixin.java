package dev.nevervisuals.mixins;

import com.mojang.blaze3d.opengl.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import dev.nevervisuals.base.util.render.compat.GLCompat;

@Mixin(GlStateManager.class)
public class GlStateManagerMixin {
   @ModifyVariable(method = "_colorMask(ZZZZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
   private static boolean never$mask0(boolean mask) {
      return mask && !GLCompat.isColorMaskForcedOff();
   }

   @ModifyVariable(method = "_colorMask(ZZZZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 1)
   private static boolean never$mask1(boolean mask) {
      return mask && !GLCompat.isColorMaskForcedOff();
   }

   @ModifyVariable(method = "_colorMask(ZZZZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 2)
   private static boolean never$mask2(boolean mask) {
      return mask && !GLCompat.isColorMaskForcedOff();
   }

   @ModifyVariable(method = "_colorMask(ZZZZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 3)
   private static boolean never$mask3(boolean mask) {
      return mask && !GLCompat.isColorMaskForcedOff();
   }

}
