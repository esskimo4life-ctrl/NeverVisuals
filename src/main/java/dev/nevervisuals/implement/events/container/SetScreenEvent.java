package dev.nevervisuals.implement.events.container;

import net.minecraft.client.gui.screens.Screen;

@Deprecated
public class SetScreenEvent extends dev.nevervisuals.api.event.events.container.SetScreenEvent {
   public SetScreenEvent(Screen screen) {
      super(screen);
   }
}
