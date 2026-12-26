package dev.nevervisuals.implement.features.modules.hud;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import lombok.Generated;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.TextSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.media.LyricsService;
import dev.nevervisuals.base.util.other.Instance;

public class NowPlaying extends Module {
   public final SelectSetting mode = new SelectSetting("setting.nowplaying.mode.name", "setting.nowplaying.mode.desc")
      .value("Auto", "SMTC", "Yandex")
      .selected("Auto");
   public final BooleanSetting worldLyrics = new BooleanSetting("setting.nowplaying.lyrics.name", "setting.nowplaying.lyrics.desc").setValue(false);
   public final TextSetting yandexToken = new TextSetting("setting.nowplaying.token.name", "setting.nowplaying.token.desc").setText("").setMax(128);
   public final ValueSetting draggableScale = new ValueSetting("setting.nowplaying.draggablescale.name", "setting.nowplaying.draggablescale.desc")
      .setValue(0.85F)
      .range(0.5F, 1.8F);

   private volatile String title = "";
   private volatile String artist = "";
   private volatile boolean playing = false;
   private volatile long positionMs = 0L;
   private volatile long durationMs = 0L;
   private volatile long positionUpdatedMs = 0L;
   private volatile long pausedSinceMs = 0L;
   private volatile String lastTrackKey = "";
   private volatile LyricsService.Lyrics currentLyrics = null;
   private volatile boolean externalPollingRequested = false;
   private Thread pollerThread;

   public static NowPlaying getInstance() {
      return Instance.get(NowPlaying.class);
   }

   public NowPlaying() {
      super("module.nowplaying.name", ModuleCategory.HUD);
      this.setup(this.mode, this.worldLyrics, this.yandexToken, this.draggableScale);
   }

   @Override
   public void activate() {
      super.activate();
      this.startPollerIfNeeded();
   }

   public void ensurePolling() {
      this.externalPollingRequested = true;
      this.startPollerIfNeeded();
   }

   private synchronized void startPollerIfNeeded() {
      if (this.pollerThread != null && this.pollerThread.isAlive()) {
         return;
      }
      this.pollerThread = new Thread(this::pollLoop, "NeverVisuals-MediaPoller");
      this.pollerThread.setDaemon(true);
      this.pollerThread.start();
   }

   private void pollLoop() {
      while (this.isEnabled() || this.externalPollingRequested) {
         this.externalPollingRequested = false;
         try {
            try { this.pollOnce(); } catch (RuntimeException ignored) { this.playing=false; }
            Thread.sleep(1000L);
         } catch (InterruptedException ignored) {
            break;
         } catch (Throwable ignored) {
         }
      }
      this.playing = false;
   }

   private void pollOnce() {
      String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
      if (os.contains("win")) {
         this.pollWindowsSmtc();
      } else {
         this.pollLinuxPlayerctl();
      }
   }

   private void updateTrackState(boolean isNowPlaying, String art, String ttl, long posMs, long durMs) {
      String cleanArtist = art != null ? art.trim() : "";
      String cleanTitle = ttl != null ? ttl.trim() : "";
      boolean active = isNowPlaying && !cleanTitle.isEmpty();

      if (!active && cleanTitle.isEmpty()) {
         this.playing = false;
         if (this.pausedSinceMs == 0L) {
            this.pausedSinceMs = System.currentTimeMillis();
         }
         return;
      }

      this.artist = cleanArtist;
      this.title = cleanTitle;
      this.playing = active;
      this.durationMs = Math.max(0L, durMs);
      if (active) {
         this.pausedSinceMs = 0L;
      } else if (this.pausedSinceMs == 0L) {
         this.pausedSinceMs = System.currentTimeMillis();
      }

      if (posMs >= 0L) {
         this.positionMs = posMs;
         this.positionUpdatedMs = System.currentTimeMillis();
      }

      String key = cleanArtist + "|" + cleanTitle;
      if (!key.equals(this.lastTrackKey) && !cleanTitle.isEmpty()) {
         this.lastTrackKey = key;
         this.currentLyrics = LyricsService.getCached(cleanArtist, cleanTitle);
         LyricsService.fetchAsync(cleanArtist, cleanTitle, this.durationMs, lyrics -> {
            if (key.equals(this.lastTrackKey)) {
               this.currentLyrics = lyrics;
            }
         });
      }
   }

   private void pollLinuxPlayerctl() {
      try {
         Process p = new ProcessBuilder(
            "playerctl", "metadata", "--format", "{{status}}\n{{artist}}\n{{title}}\n{{position}}\n{{mpris:length}}"
         ).start();
         if (!p.waitFor(1200, TimeUnit.MILLISECONDS)) {
            p.destroyForcibly();
            return;
         }
         if (p.exitValue() != 0) {
            this.playing = false;
            return;
         }
         try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String st = br.readLine();
            String art = br.readLine();
            String ttl = br.readLine();
            String posStr = br.readLine();
            String lenStr = br.readLine();
            boolean active = st != null && st.equalsIgnoreCase("Playing");
            long posUs = parseLongSafe(posStr, -1L);
            long lenUs = parseLongSafe(lenStr, 0L);
            this.updateTrackState(active, art, ttl, posUs >= 0L ? posUs / 1000L : -1L, lenUs > 0L ? lenUs / 1000L : 0L);
         }
      } catch (Exception ignored) {
         this.playing = false;
      }
   }

   private void pollWindowsSmtc() {
      try {
         String ps = "$m=[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]::RequestAsync().GetAwaiter().GetResult();"
            + "$s=$m.GetCurrentSession();if($s){$p=$s.TryGetMediaPropertiesAsync().GetAwaiter().GetResult();"
            + "$i=$s.GetPlaybackInfo();$t=$s.GetTimelineProperties();"
            + "Write-Output ($i.PlaybackStatus.ToString()+'|'+$p.Artist+'|'+$p.Title+'|'+[long]$t.Position.TotalMilliseconds+'|'+[long]$t.EndTime.TotalMilliseconds)}";
         Process p = new ProcessBuilder("powershell", "-NoProfile", "-Command", ps).start();
         if (!p.waitFor(1800, TimeUnit.MILLISECONDS)) {
            p.destroyForcibly();
            return;
         }
         try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String line = br.readLine();
            if (line != null && line.contains("|")) {
               String[] parts = line.split("\\|", -1);
               if (parts.length >= 3) {
                  boolean active = parts[0].equalsIgnoreCase("Playing");
                  String art = parts[1];
                  String ttl = parts[2];
                  long pos = parts.length >= 4 ? parseLongSafe(parts[3], -1L) : -1L;
                  long dur = parts.length >= 5 ? parseLongSafe(parts[4], 0L) : 0L;
                  this.updateTrackState(active, art, ttl, pos, dur);
                  return;
               }
            }
            this.playing = false;
         }
      } catch (Exception ignored) {
         this.playing = false;
      }
   }

   private static long parseLongSafe(String raw, long fallback) {
      if (raw == null || raw.isBlank()) {
         return fallback;
      }
      try {
         return (long)Double.parseDouble(raw.trim());
      } catch (NumberFormatException ignored) {
         return fallback;
      }
   }

   public String getTitle() {
      return this.title;
   }

   public String getArtist() {
      return this.artist;
   }

   public boolean isPlaying() {
      return this.playing;
   }

   public long getInterpolatedPositionMs() {
      long base = this.positionMs;
      if (this.playing && this.positionUpdatedMs > 0L) {
         return base + Math.max(0L, System.currentTimeMillis() - this.positionUpdatedMs);
      }
      return base;
   }

   public long pausedForMs() {
      if (this.playing) {
         return 0L;
      }
      return this.pausedSinceMs > 0L ? Math.max(0L, System.currentTimeMillis() - this.pausedSinceMs) : Long.MAX_VALUE;
   }

   public String getTrackKey() {
      return this.lastTrackKey;
   }

   public LyricsService.Lyrics getLyrics() {
      return this.currentLyrics;
   }

   @Generated
   public ValueSetting getDraggableScale() {
      return this.draggableScale;
   }
}
