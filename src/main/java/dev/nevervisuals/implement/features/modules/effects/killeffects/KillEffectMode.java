package dev.nevervisuals.implement.features.modules.effects.killeffects;

import java.util.Locale;

public enum KillEffectMode {
   LIGHTNING(2200, 0xA8D8FF),
   SPIRIT(14600, 0xFFDA72),
   BUS(6500, 0x89845D),
   BURN(3200, 0xFF7B24),
   FREEZE(3000, 0x9EE8FF),
   BALLOON(3500, 0xFFCC44),
   SINGULARITY(3400, 0xA772FF),
   PIANO(3400, 0x242428),
   SHAHED(10900, 0xF3AC46),
   METEOR(3600, 0xFF5A22),
   TORNADO(3800, 0x7DE2FF),
   SAKURA(13900, 0xFFA8D6),
   SLASH(2600, 0xFF2855),
   SHATTER(3200, 0x8FE8FF);

   public final long durationNanos;
   public final int defaultColorRgb;

   KillEffectMode(int durationMillis, int defaultColorRgb) {
      this.durationNanos = durationMillis * 1_000_000L;
      this.defaultColorRgb = defaultColorRgb;
   }

   public static KillEffectMode fromSettingName(String name) {
      if (name == null || name.isBlank()) {
         return SHAHED;
      }
      String norm = name.trim().toLowerCase(Locale.ROOT);
      return switch (norm) {
         case "lightning" -> LIGHTNING;
         case "spirit", "souls" -> SPIRIT;
         case "бусик", "bus" -> BUS;
         case "burn" -> BURN;
         case "freeze" -> FREEZE;
         case "balloon" -> BALLOON;
         case "singularity" -> SINGULARITY;
         case "piano" -> PIANO;
         case "shahed" -> SHAHED;
         case "meteor" -> METEOR;
         case "tornado" -> TORNADO;
         case "sakura" -> SAKURA;
         case "slash" -> SLASH;
         case "shatter" -> SHATTER;
         default -> SHAHED;
      };
   }
}
