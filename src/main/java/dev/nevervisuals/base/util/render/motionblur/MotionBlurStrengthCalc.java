package dev.nevervisuals.base.util.render.motionblur;

public final class MotionBlurStrengthCalc {
   private MotionBlurStrengthCalc() {
   }

   public static Result calculate(float strength, float currentFps, int targetRate, boolean scaleByFps, int baseSamples) {
      if (!scaleByFps) {
         return new Result(strength, baseSamples);
      }
      float mult = targetRate > 0 && currentFps > 0.0F ? Math.max(1.0F, currentFps / targetRate) : 1.0F;
      float effectiveStrength = strength * mult;
      int effectiveSamples = mult > 1.0F ? Math.min(96, Math.round(baseSamples * mult)) : baseSamples;
      return new Result(effectiveStrength, effectiveSamples);
   }

   public record Result(float strength, int sampleAmount) {
   }
}
