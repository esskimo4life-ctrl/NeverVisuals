package dev.nevervisuals.implement.events.container;

import net.minecraft.client.gui.screens.Screen;

@Deprecated
public class CloseScreenEvent extends dev.nevervisuals.api.event.events.container.CloseScreenEvent {
   public CloseScreenEvent(Screen screen) {
      super(screen);
   }
}
