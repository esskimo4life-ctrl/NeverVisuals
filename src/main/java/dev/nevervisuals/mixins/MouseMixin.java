package dev.nevervisuals.mixins;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.platform.InputConstants.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.event.events.keyboard.HotBarScrollEvent;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.event.events.keyboard.MouseRotationEvent;
import dev.nevervisuals.implement.features.modules.client.KeyBind;
import dev.nevervisuals.implement.features.modules.visuals.FreeLook;
import dev.nevervisuals.implement.menu.MenuScreen;

@Mixin(MouseHandler.class)
public class MouseMixin {
   @Final
   @Shadow
   private Minecraft minecraft;

   @Inject(method = "onButton", at = @At("HEAD"))
   public void onMouseButtonHook(long window, MouseButtonInfo input, int action, CallbackInfo ci) {
      int button = input.button();
      if (button != -1 && window == this.minecraft.getWindow().handle()) {
         KeyBind keyBind = KeyBind.getInstance();
         if (action == 1 && keyBind != null && button == keyBind.getMenuKey() && this.minecraft.screen == null) {
            MenuScreen.INSTANCE.openGui();
         }

         EventManager.callEvent(new KeyEvent(this.minecraft.screen, Type.MOUSE, button, action));
      }
   }

   @Inject(
      method = "onScroll",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getInventory()Lnet/minecraft/world/entity/player/Inventory;"),
      cancellable = true
   )
   public void onMouseScrollHook(long window, double horizontal, double vertical, CallbackInfo ci) {
      HotBarScrollEvent event = new HotBarScrollEvent(horizontal, vertical);
      EventManager.callEvent(event);
      if (event.isCancelled()) {
         ci.cancel();
      }
   }

   @WrapWithCondition(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"), require = 1, allow = 1)
   private boolean modifyMouseRotationInput(LocalPlayer instance, double cursorDeltaX, double cursorDeltaY) {
      MouseRotationEvent event = new MouseRotationEvent((float)cursorDeltaX, (float)cursorDeltaY);
      EventManager.callEvent(event);
      if (event.isCancelled()) {
         return false;
      }

      FreeLook freeLook = FreeLook.getInstance();
      if (freeLook != null && freeLook.handleMouseDelta(event.getCursorDeltaX(), event.getCursorDeltaY())) {
         return false;
      }

      instance.turn(event.getCursorDeltaX(), event.getCursorDeltaY());
      return false;
   }
}
