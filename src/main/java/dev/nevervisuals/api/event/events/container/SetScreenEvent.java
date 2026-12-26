package dev.nevervisuals.api.event.events.container;

import lombok.Generated;
import net.minecraft.client.gui.screens.Screen;
import dev.nevervisuals.api.event.events.Event;

public class SetScreenEvent implements Event {
   public Screen screen;

   @Generated
   public Screen getScreen() {
      return this.screen;
   }

   @Generated
   public void setScreen(Screen screen) {
      this.screen = screen;
   }

   @Generated
   public SetScreenEvent(Screen screen) {
      this.screen = screen;
   }
}
