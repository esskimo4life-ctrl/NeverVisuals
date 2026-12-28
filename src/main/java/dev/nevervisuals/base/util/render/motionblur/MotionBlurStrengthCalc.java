package dev.nevervisuals.base.util.render.motionblur;

public final class MotionBlurStrengthCalc {
   private MotionBlurStrengthCalc() {
   }

   public static Result calculate(float strength, float currentFps, int targetRate, boolean scaleByFps, int baseSamples) {
      return calculate(strength, currentFps, targetRate, scaleByFps, false, baseSamples, "High");
   }

   public static Result calculate(
      float strength,
      float currentFps,
      int targetRate,
      boolean scaleByFps,
      boolean rrc,
      int baseSamples,
      String quality
   ) {
      float qualityMult = switch (quality == null ? "High" : quality) {
         case "Low" -> 0.5F;
         case "Medium" -> 0.75F;
         case "Ultra" -> 1.5F;
         default -> 1.0F;
      };
      int adjustedSamples = Math.max(4, Math.min(96, Math.round(baseSamples * qualityMult)));
      float effectiveStrength = strength;

      if (rrc) {
         MonitorInfoProvider.updateDisplayInfo();
         int hz = MonitorInfoProvider.getRefreshRate();
         if (hz > 0 && currentFps > 1.0F) {
            float ratio = Math.max(0.35F, Math.min(2.5F, currentFps / hz));
            effectiveStrength = strength * ratio;
         }
      } else if (scaleByFps) {
         float mult = targetRate > 0 && currentFps > 0.0F ? Math.max(1.0F, currentFps / targetRate) : 1.0F;
         effectiveStrength = strength * mult;
         if (mult > 1.0F) {
            adjustedSamples = Math.min(96, Math.round(adjustedSamples * mult));
         }
      }
      return new Result(Math.max(0.01F, Math.min(4.0F, effectiveStrength)), adjustedSamples);
   }

   public record Result(float strength, int sampleAmount) {
   }
}
