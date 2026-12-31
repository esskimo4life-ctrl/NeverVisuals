package dev.nevervisuals.mixins;

import dev.nevervisuals.base.util.render.EnchantGlintEngine;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderTypes.class)
public abstract class RenderTypesMixin {
   @Inject(method = "armorEntityGlint", at = @At("HEAD"), cancellable = true)
   private static void never$customArmorGlint(CallbackInfoReturnable<RenderType> cir) {
      if (EnchantGlintEngine.isActiveForArmor()) {
         cir.setReturnValue(EnchantGlintEngine.armorEntityGlint());
      }
   }

   @Inject(method = "glint", at = @At("HEAD"), cancellable = true)
   private static void never$customGlint(CallbackInfoReturnable<RenderType> cir) {
      if (EnchantGlintEngine.isActiveForItems()) {
         cir.setReturnValue(EnchantGlintEngine.glint());
      }
   }

   @Inject(method = "glintTranslucent", at = @At("HEAD"), cancellable = true)
   private static void never$customGlintTranslucent(CallbackInfoReturnable<RenderType> cir) {
      if (EnchantGlintEngine.isActiveForItems()) {
         cir.setReturnValue(EnchantGlintEngine.glintTranslucent());
      }
   }

   @Inject(method = "entityGlint", at = @At("HEAD"), cancellable = true)
   private static void never$customEntityGlint(CallbackInfoReturnable<RenderType> cir) {
      if (EnchantGlintEngine.isActiveForItems()) {
         cir.setReturnValue(EnchantGlintEngine.entityGlint());
      }
   }
}
