package dev.nevervisuals.api.event.events.keyboard;

import com.mojang.blaze3d.platform.InputConstants.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import dev.nevervisuals.api.event.events.Event;

public record KeyEvent(Screen screen, Type type, int key, int action) implements Event {
   public boolean isKeyDown(int key) {
      return this.isKeyDown(key, Minecraft.getInstance().screen == null);
   }

   public boolean isKeyDown(int key, boolean noScreen) {
      return this.key == key && this.action == 1 && noScreen;
   }

   public boolean isKeyReleased(int key) {
      return this.isKeyReleased(key, Minecraft.getInstance().screen == null);
   }

   public boolean isKeyReleased(int key, boolean noScreen) {
      return this.key == key && this.action == 0 && noScreen;
   }
}
