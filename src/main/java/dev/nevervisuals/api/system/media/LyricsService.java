package dev.nevervisuals.api.system.media;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LyricsService {
   private static final LyricsService.Lyrics NONE = new LyricsService.Lyrics(List.of(), "none");
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6L)).build();
   private static final Pattern TIME = Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]");
   private static final Pattern WORD_TIME = Pattern.compile("<(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?>");
   private static final Pattern OFFSET = Pattern.compile("\\[offset:\\s*([+-]?\\d+)]", Pattern.CASE_INSENSITIVE);
   private static final Pattern NOISE = Pattern.compile(
      "\\s*[(\\[]\\s*(official|lyric|lyrics|audio|video|music video|mv|hd|hq|4k|visualizer|clip|клип|премьера|remaster(ed)?|explicit|prod\\.?|feat\\.?|ft\\.?)[^)\\]]*[)\\]]",
      Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
   );

   private static final Map<String, CompletableFuture<LyricsService.Lyrics>> CACHE = Collections.synchronizedMap(
      new LinkedHashMap<String, CompletableFuture<LyricsService.Lyrics>>(64, 0.75F, true) {
         @Override
         protected boolean removeEldestEntry(Entry<String, CompletableFuture<LyricsService.Lyrics>> eldest) {
            return this.size() > 64;
         }
      }
   );

   private LyricsService() {
   }

   public static void fetchAsync(String artist, String title, long durationMs, Consumer<LyricsService.Lyrics> callback) {
      String key = (artist == null ? "" : artist) + "|" + (title == null ? "" : title);
      CompletableFuture<LyricsService.Lyrics> future = CACHE.computeIfAbsent(
         key,
         k -> CompletableFuture.supplyAsync(() -> load(artist == null ? "" : artist, title == null ? "" : title, durationMs))
      );
      LyricsService.Lyrics now = future.getNow(null);
      if (now != null) {
         if (callback != null) {
            callback.accept(now.lines().isEmpty() ? null : now);
         }
         return;
      }
      if (callback != null) {
         future.thenAccept(lyrics -> callback.accept(lyrics != null && !lyrics.lines().isEmpty() ? lyrics : null));
      }
   }

   public static LyricsService.Lyrics getCached(String artist, String title) {
      String key = (artist == null ? "" : artist) + "|" + (title == null ? "" : title);
      CompletableFuture<LyricsService.Lyrics> future = CACHE.get(key);
      if (future == null) {
         return null;
      }
      LyricsService.Lyrics lyrics = future.getNow(null);
      return lyrics != null && !lyrics.lines().isEmpty() ? lyrics : null;
   }

   private static LyricsService.Lyrics load(String artist, String title, long durationMs) {
      if (title.isBlank()) {
         return NONE;
      }
      List<String[]> candidates = new ArrayList<>();
      candidates.add(new String[]{cleanArtist(artist), cleanTitle(title)});

      for (String dash : new String[]{" - ", " — ", " – "}) {
         int i = title.indexOf(dash);
         if (i > 0) {
            candidates.add(new String[]{cleanArtist(title.substring(0, i)), cleanTitle(title.substring(i + dash.length()))});
            break;
         }
      }

      for (String[] c : candidates) {
         try {
            LyricsService.Lyrics l = lrclib(c[0], c[1], durationMs);
            if (!l.lines().isEmpty()) {
               return l;
            }
         } catch (Exception ignored) {
         }
      }
      return NONE;
   }

   private static LyricsService.Lyrics lrclib(String artist, String title, long durationMs) throws Exception {
      if (title.isEmpty()) {
         return NONE;
      }
      StringBuilder url = new StringBuilder("https://lrclib.net/api/search?track_name=").append(URLEncoder.encode(title, StandardCharsets.UTF_8));
      if (!artist.isEmpty()) {
         url.append("&artist_name=").append(URLEncoder.encode(artist, StandardCharsets.UTF_8));
      }

      HttpResponse<String> r = HTTP.send(
         HttpRequest.newBuilder(URI.create(url.toString()))
            .timeout(Duration.ofSeconds(10L))
            .header("User-Agent", "NeverVisuals client")
            .GET()
            .build(),
         BodyHandlers.ofString(StandardCharsets.UTF_8)
      );
      if (r.statusCode() != 200) {
         return NONE;
      }

      JsonElement root = JsonParser.parseString(r.body());
      if (!root.isJsonArray()) {
         return NONE;
      }

      String best = null;
      long bestDiff = Long.MAX_VALUE;
      String wantTitle = normalize(title);

      for (JsonElement e : root.getAsJsonArray()) {
         if (!e.isJsonObject()) {
            continue;
         }
         JsonObject o = e.getAsJsonObject();
         if (o.has("syncedLyrics") && !o.get("syncedLyrics").isJsonNull()) {
            String name = o.has("trackName") && !o.get("trackName").isJsonNull() ? normalize(o.get("trackName").getAsString()) : "";
            if (name.contains(wantTitle) || wantTitle.contains(name)) {
               long diff = durationMs > 0L && o.has("duration") && !o.get("duration").isJsonNull()
                  ? Math.abs(Math.round(o.get("duration").getAsDouble() * 1000.0) - durationMs)
                  : 0L;
               if (diff <= 8000L && diff < bestDiff) {
                  bestDiff = diff;
                  best = o.get("syncedLyrics").getAsString();
               }
            }
         }
      }

      return best == null ? NONE : parse(best, "LRCLIB");
   }

   static LyricsService.Lyrics parse(String lrc, String source) {
      long offset = 0L;
      Matcher off = OFFSET.matcher(lrc);
      if (off.find()) {
         try {
            offset = Long.parseLong(off.group(1));
         } catch (NumberFormatException ignored) {
         }
      }

      List<LyricsService.Line> lines = new ArrayList<>();
      for (String raw : lrc.split("\\r?\\n")) {
         Matcher m = TIME.matcher(raw);
         List<Long> times = new ArrayList<>();
         int end = 0;
         while (m.find() && m.start() == end) {
            long min = Long.parseLong(m.group(1));
            long sec = Long.parseLong(m.group(2));
            long frac = 0L;
            if (m.group(3) != null) {
               String f = m.group(3);
               frac = f.length() == 1 ? Long.parseLong(f) * 100L : (f.length() == 2 ? Long.parseLong(f) * 10L : Long.parseLong(f));
            }
            times.add(min * 60000L + sec * 1000L + frac - offset);
            end = m.end();
         }

         if (!times.isEmpty()) {
            String text = raw.substring(end).trim();
            long[] words = null;
            if (text.indexOf('<') >= 0 && WORD_TIME.matcher(text).find()) {
               List<String> parts = new ArrayList<>();
               List<Long> starts = new ArrayList<>();
               Matcher w = WORD_TIME.matcher(text);
               int last = -1;
               long lastTime = 0L;
               while (w.find()) {
                  if (last >= 0) {
                     String word = text.substring(last, w.start()).trim();
                     if (!word.isEmpty()) {
                        for (String piece : word.split("\\s+")) {
                           parts.add(piece);
                           starts.add(lastTime);
                        }
                     }
                  }
                  lastTime = stamp(w.group(1), w.group(2), w.group(3)) - offset;
                  last = w.end();
               }

               if (last >= 0 && last < text.length()) {
                  String word = text.substring(last).trim();
                  if (!word.isEmpty()) {
                     for (String piece : word.split("\\s+")) {
                        parts.add(piece);
                        starts.add(lastTime);
                     }
                  }
               }

               text = String.join(" ", parts);
               words = new long[starts.size()];
               for (int k = 0; k < words.length; k++) {
                  words[k] = Math.max(0L, starts.get(k));
               }
            }

            for (long t : times) {
               lines.add(new LyricsService.Line(Math.max(0L, t), text, words));
            }
         }
      }

      lines.sort((a, b) -> Long.compare(a.timeMs(), b.timeMs()));
      boolean anyText = false;
      for (LyricsService.Line l : lines) {
         if (!l.text().isEmpty()) {
            anyText = true;
            break;
         }
      }
      return anyText ? new LyricsService.Lyrics(List.copyOf(lines), source) : NONE;
   }

   private static long stamp(String min, String sec, String fraction) {
      long frac = 0L;
      if (fraction != null) {
         frac = fraction.length() == 1 ? Long.parseLong(fraction) * 100L : (fraction.length() == 2 ? Long.parseLong(fraction) * 10L : Long.parseLong(fraction));
      }
      return Long.parseLong(min) * 60000L + Long.parseLong(sec) * 1000L + frac;
   }

   static String cleanTitle(String title) {
      String t = NOISE.matcher(title).replaceAll("");
      t = t.replaceAll("(?i)\\s+(feat\\.?|ft\\.?)\\s+.*$", "");
      t = t.replaceAll("(?i)\\s+-\\s+(remaster(ed)?|\\d{4} remaster).*$", "");
      return t.trim();
   }

   static String cleanArtist(String artist) {
      String a = artist.replaceAll("(?i)\\s+-\\s+topic$", "").replaceAll("(?i)vevo$", "");
      for (String sep : new String[]{",", " & ", " feat", " ft.", " x ", " и "}) {
         int i = a.toLowerCase(Locale.ROOT).indexOf(sep.toLowerCase(Locale.ROOT));
         if (i > 0) {
            a = a.substring(0, i);
         }
      }
      return a.trim();
   }

   static String normalize(String s) {
      String n = Normalizer.normalize(cleanTitle(s), Form.NFD).replaceAll("\\p{M}", "");
      return n.toLowerCase(Locale.ROOT).replace('ё', 'е').replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
   }

   public record Line(long timeMs, String text, long[] wordStarts) {
      public Line(long timeMs, String text) {
         this(timeMs, text, null);
      }
   }

   public record Lyrics(List<LyricsService.Line> lines, String source) {
      public int indexAt(long positionMs) {
         int lo = 0;
         int hi = this.lines.size() - 1;
         int found = -1;
         while (lo <= hi) {
            int mid = lo + hi >>> 1;
            if (this.lines.get(mid).timeMs() <= positionMs) {
               found = mid;
               lo = mid + 1;
            } else {
               hi = mid - 1;
            }
         }
         return found;
      }
   }
}
