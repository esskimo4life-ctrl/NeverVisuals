package dev.nevervisuals.implement.features.modules.effects.killeffects;

import java.util.Locale;

public enum KillEffectMode {
   LIGHTNING(2200, 0xA8D8FF),
   SPIRIT(2800, 0xE6F2FF),
   BUS(6500, 0x89845D),
   BURN(3800, 0xFF7B24),
   FREEZE(3000, 0x9EE8FF),
   BALLOON(3500, 0xFFCC44),
   SINGULARITY(4600, 0xA772FF),
   PIANO(3400, 0x242428),
   SHAHED(10900, 0xF3AC46),
   METEOR(3600, 0xFF5A22),
   TORNADO(3800, 0x7DE2FF),
   SAKURA(13900, 0xFFA8D6),
   SLASH(2600, 0xFF2855),
   SHATTER(3200, 0x8FE8FF),
   GRAVE(5200, 0x9B8CFF),
   TRAIN(4800, 0xD93829),
   TOILET(5000, 0x38BDF8),
   // Additional kill effects
   BLOOD_NOVA(2800, 0xDC1C28),
   BLOOD_SPLATTER(2600, 0xB8141E),
   COSMIC_SINGULARITY(3600, 0x8A5CF6),
   DIVINE_BEAM(3200, 0xFFE27A),
   DIVINE_WRATH(3000, 0xFFCE4A),
   SOUL_ASCENSION(3400, 0x7AE4FF),
   COFFIN(5000, 0xD4AF37),
   ICE_PRISON(4200, 0x7CE8FF),
   END_PORTAL(4400, 0xA855F7),
   UFO(5200, 0x4ADE80),
   ANVIL_DROP(3600, 0x94A3B8);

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
         case "grave", "могила" -> GRAVE;
         case "train", "поезд" -> TRAIN;
         case "toilet", "унитаз" -> TOILET;
         case "blood nova" -> BLOOD_NOVA;
         case "blood splatter" -> BLOOD_SPLATTER;
         case "cosmic singularity" -> COSMIC_SINGULARITY;
         case "divine beam" -> DIVINE_BEAM;
         case "divine wrath" -> DIVINE_WRATH;
         case "soul ascension" -> SOUL_ASCENSION;
         case "coffin", "гроб" -> COFFIN;
         case "ice prison", "ледяная глыба" -> ICE_PRISON;
         case "end portal", "портал" -> END_PORTAL;
         case "ufo", "нло" -> UFO;
         case "anvil drop", "наковальня" -> ANVIL_DROP;
         default -> SHAHED;
      };
   }
}
