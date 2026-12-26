package dev.nevervisuals.mixins;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.event.events.container.SetScreenEvent;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.core.Main;
import dev.nevervisuals.implement.menu.pause.NeverPauseScreen;
import dev.nevervisuals.implement.menu.title.NeverTitleScreen;

@Mixin(net.minecraft.client.Minecraft.class)
public abstract class GuiMixin implements QuickImports {
   @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
   public void setScreenHook(Screen screen, CallbackInfo ci) {
      if (screen instanceof TitleScreen && !(screen instanceof NeverTitleScreen)) {
         mc.setScreen(new NeverTitleScreen());
         ci.cancel();
         return;
      }
      if (screen instanceof PauseScreen pause && !(screen instanceof NeverPauseScreen) && pause.showsPauseMenu()) {
         mc.setScreen(new NeverPauseScreen());
         ci.cancel();
         return;
      }

      SetScreenEvent event = new SetScreenEvent(screen);
      EventManager.callEvent(event);

      Main main = Main.getInstance();
      if (main != null && main.getDraggableRepository() != null) {
         for (AbstractDraggable draggable : main.getDraggableRepository().draggable()) {
            draggable.setScreen(event);
         }
      }

      Screen eventScreen = event.getScreen();
      if (screen != eventScreen) {
         mc.setScreen(eventScreen);
         ci.cancel();
      }
   }
}
