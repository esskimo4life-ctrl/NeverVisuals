package dev.nevervisuals.implement.features.modules.effects.killeffects;

public record EffectConfig(
   KillEffectMode mode,
   int primaryColorRgb,
   int starColorRgb,
   boolean starBurst,
   boolean sounds,
   float volume,
   boolean shahedGray
) {
   public static final int DEFAULT_STAR_COLOR = 0xFFDB80;

   public int primaryColor() {
      return this.primaryColorRgb & 0xFFFFFF;
   }

   public int accentColor() {
      return this.starColorRgb & 0xFFFFFF;
   }
}
