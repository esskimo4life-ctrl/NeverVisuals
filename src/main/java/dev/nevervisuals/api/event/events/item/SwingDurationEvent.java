package dev.nevervisuals.api.event.events.item;

import lombok.Generated;
import dev.nevervisuals.api.event.events.callables.EventCancellable;

public class SwingDurationEvent extends EventCancellable {
   private float animation;

   @Generated
   public float getAnimation() {
      return this.animation;
   }

   @Generated
   public void setAnimation(float animation) {
      this.animation = animation;
   }
}
