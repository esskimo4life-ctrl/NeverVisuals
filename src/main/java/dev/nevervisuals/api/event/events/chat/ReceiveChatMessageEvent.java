package dev.nevervisuals.api.event.events.chat;

import lombok.Generated;
import net.minecraft.network.chat.Component;
import dev.nevervisuals.api.event.events.callables.EventCancellable;

public class ReceiveChatMessageEvent extends EventCancellable {
   private final Component message;
   private final boolean announcement;

   public boolean isAnnouncement() { return announcement; }

   public ReceiveChatMessageEvent(Component message) {
      this(message, false);
   }

   public ReceiveChatMessageEvent(Component message, boolean announcement) {
      this.announcement = announcement;
      this.message = message;
   }

   @Generated
   public Component getMessage() {
      return this.message;
   }
}
