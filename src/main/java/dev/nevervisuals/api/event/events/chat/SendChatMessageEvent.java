package dev.nevervisuals.api.event.events.chat;

import lombok.Generated;
import dev.nevervisuals.api.event.events.callables.EventCancellable;

public class SendChatMessageEvent extends EventCancellable {
   private String message;

   public SendChatMessageEvent(String message) {
      this.message = message;
   }

   @Generated
   public String getMessage() {
      return this.message;
   }

   @Generated
   public void setMessage(String message) {
      this.message = message;
   }
}
