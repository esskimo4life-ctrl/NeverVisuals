package dev.nevervisuals.api.system.media;

import java.util.ArrayList;
import java.util.List;

public final class Karaoke {
   private static LyricsService.Lyrics cachedLyrics;
   private static int cachedIndex = -1;
   private static List<Karaoke.Word> cachedWords = List.of();

   private Karaoke() {
   }

   public static List<Karaoke.Word> words(LyricsService.Lyrics lyrics, int index) {
      if (lyrics == cachedLyrics && index == cachedIndex) {
         return cachedWords;
      }
      cachedLyrics = lyrics;
      cachedIndex = index;
      cachedWords = build(lyrics, index);
      return cachedWords;
   }

   private static List<Karaoke.Word> build(LyricsService.Lyrics lyrics, int index) {
      if (lyrics == null || index < 0 || index >= lyrics.lines().size()) {
         return List.of();
      }
      LyricsService.Line line = lyrics.lines().get(index);
      String[] parts = line.text().trim().split("\\s+");
      if (line.text().isBlank() || parts.length == 0) {
         return List.of();
      }

      long start = line.timeMs();
      long next = index + 1 < lyrics.lines().size() ? lyrics.lines().get(index + 1).timeMs() : start + 5000L;
      long available = Math.max(300L, next - start);
      List<Karaoke.Word> words = new ArrayList<>(parts.length);
      long[] stamps = line.wordStarts();
      if (stamps != null && stamps.length == parts.length) {
         for (int i = 0; i < parts.length; i++) {
            long end = i + 1 < parts.length ? stamps[i + 1] : Math.min(next, stamps[i] + Math.max(250L, (next - stamps[i]) * 3L / 4L));
            words.add(new Karaoke.Word(parts[i], stamps[i], Math.max(stamps[i] + 1L, end)));
         }
         return words;
      }

      float[] weight = new float[parts.length];
      float total = 0.0F;
      int syllables = 0;
      for (int i = 0; i < parts.length; i++) {
         int s = syllables(parts[i]);
         syllables += s;
         weight[i] = s + 0.35F + (endsPhrase(parts[i]) ? 0.6F : 0.0F);
         total += weight[i];
      }

      long sung = Math.min((long)(available * 0.92), Math.max(450L, syllables * 520L));
      long cursor = start;
      for (int i = 0; i < parts.length; i++) {
         long length = Math.max(60L, (long)((float)sung * weight[i] / Math.max(1.0E-4F, total)));
         words.add(new Karaoke.Word(parts[i], cursor, cursor + length));
         cursor += length;
      }
      return words;
   }

   static int syllables(String word) {
      int count = 0;
      boolean inVowel = false;
      for (int i = 0; i < word.length(); i++) {
         boolean vowel = "aeiouyаеёиоуыэюяAEIOUYАЕЁИОУЫЭЮЯ".indexOf(word.charAt(i)) >= 0;
         if (vowel && !inVowel) {
            count++;
         }
         inVowel = vowel;
      }
      return Math.max(1, count);
   }

   private static boolean endsPhrase(String word) {
      char c = word.charAt(word.length() - 1);
      return c == ',' || c == '.' || c == '!' || c == '?' || c == ';' || c == ':' || c == 8230;
   }

   public static int current(List<Karaoke.Word> words, long positionMs) {
      int found = -1;
      int i = 0;
      while (i < words.size() && words.get(i).start() <= positionMs) {
         found = i++;
      }
      return found;
   }

   public record Word(String text, long start, long end) {
      public float progress(long positionMs) {
         if (positionMs <= this.start) {
            return 0.0F;
         }
         return positionMs >= this.end ? 1.0F : (float)(positionMs - this.start) / (float)Math.max(1L, this.end - this.start);
      }
   }
}
