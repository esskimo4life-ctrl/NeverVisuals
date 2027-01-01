package dev.nevervisuals.implement.features.modules.effects.killeffects;

import java.util.Locale;

public enum KillEffectMode {
   LIGHTNING(2200, 0xA8D8FF),
   SPIRIT(3800, 0x7AE4FF),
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
   SLASH(3000, 0xFF2855),
   SHATTER(3200, 0x8FE8FF),
   GRAVE(5200, 0x9B8CFF),
   TRAIN(4800, 0xD93829),
   TOILET(5000, 0x38BDF8),
   BLOOD_NOVA(3400, 0xDC1C28),
   DIVINE_WRATH(4200, 0xFFCE4A),
   COFFIN(5000, 0xD4AF37),
   END_PORTAL(4800, 0x10B981),
   UFO(5200, 0x4ADE80),
   ANVIL_DROP(3800, 0x94A3B8),
   ORBITAL_STRIKE(4800, 0x38BDF8),
   DARK_GRASP(4400, 0x06B6D4),
   DRAGON_SWOOP(4600, 0xC084FC);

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
         case "spirit", "souls", "soul ascension" -> SPIRIT;
         case "бусик", "bus" -> BUS;
         case "burn" -> BURN;
         case "freeze" -> FREEZE;
         case "balloon" -> BALLOON;
         case "singularity", "cosmic singularity" -> SINGULARITY;
         case "piano" -> PIANO;
         case "shahed" -> SHAHED;
         case "meteor" -> METEOR;
         case "tornado" -> TORNADO;
         case "sakura" -> SAKURA;
         case "slash", "katana slash", "katana judgment" -> SLASH;
         case "shatter" -> SHATTER;
         case "grave", "могила" -> GRAVE;
         case "train", "поезд" -> TRAIN;
         case "toilet", "унитаз" -> TOILET;
         case "blood nova", "blood splatter" -> BLOOD_NOVA;
         case "divine wrath", "divine beam" -> DIVINE_WRATH;
         case "coffin", "гроб" -> COFFIN;
         case "end portal", "портал" -> END_PORTAL;
         case "ufo", "нло" -> UFO;
         case "anvil drop", "наковальня" -> ANVIL_DROP;
         case "orbital strike", "орбитальный удар" -> ORBITAL_STRIKE;
         case "dark grasp", "руки из бездны", "warden hands" -> DARK_GRASP;
         case "dragon swoop", "дракон", "ender dragon" -> DRAGON_SWOOP;
         default -> SHAHED;
      };
   }
}
