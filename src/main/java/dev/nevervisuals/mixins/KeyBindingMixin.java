package dev.nevervisuals.mixins;

import com.mojang.blaze3d.platform.InputConstants.Key;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyMapping.class)
public class KeyBindingMixin {
   @Shadow
   private Key key;

   @Inject(method = "getTranslatedKeyMessage", at = @At("HEAD"), cancellable = true)
   private void onGetBoundKeyLocalizedText(CallbackInfoReturnable<Component> cir) {
      cir.setReturnValue(this.key.getDisplayName());
   }
}
