package dev.nevervisuals.api.event.events;

public interface Cancellable {
   boolean isCancelled();

   void cancel();
}
