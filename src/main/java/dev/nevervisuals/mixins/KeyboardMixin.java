package dev.nevervisuals.mixins;

import com.mojang.blaze3d.platform.InputConstants.Type;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.implement.features.modules.client.KeyBind;
import dev.nevervisuals.implement.menu.MenuScreen;

@Mixin(KeyboardHandler.class)
public class KeyboardMixin {
   @Final
   @Shadow
   private Minecraft minecraft;

   @Inject(method = "keyPress", at = @At("HEAD"))
   private void onKey(long window, int action, KeyEvent input, CallbackInfo ci) {
      int key = input.key();
      if (key != -1 && window == this.minecraft.getWindow().handle()) {
         KeyBind keyBind = KeyBind.getInstance();
         if (action == 1 && keyBind != null && key == keyBind.getMenuKey() && this.minecraft.screen == null) {
            MenuScreen.INSTANCE.openGui();
         }

         EventManager.callEvent(new dev.nevervisuals.api.event.events.keyboard.KeyEvent(this.minecraft.screen, Type.KEYSYM, key, action));
      }
   }
}
