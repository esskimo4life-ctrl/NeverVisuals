package dev.nevervisuals.api.event.events;

import lombok.Generated;

public abstract class EventStoppable implements Event {
   private boolean stopped;

   protected EventStoppable() {
   }

   public void stop() {
      this.stopped = true;
   }

   @Generated
   public boolean isStopped() {
      return this.stopped;
   }
}
