package dev.nevervisuals.api.system.animation.implement;

import dev.nevervisuals.api.system.animation.Animation;

public class LinearAnimation extends Animation {
   @Override
   public double calculation(double value) {
      return value / this.ms;
   }
}
