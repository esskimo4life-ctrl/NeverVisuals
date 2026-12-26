package dev.nevervisuals.api.system.discord;

import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.implement.features.modules.client.DiscordRpc;
import dev.nevervisuals.implement.features.modules.client.StreamerMode;
import java.io.IOException;
import java.util.Objects;
import lombok.Generated;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.resources.Identifier;

public class DiscordManager {
   private static final long POLL_INTERVAL_MS = 2000L;
   private static final long RECONNECT_COOLDOWN_MS = 10_000L;
   private static final long FORCE_REFRESH_MS = 30_000L;

   private final DiscordIpcClient ipc = new DiscordIpcClient();
   private final DiscordManager.DiscordDaemonThread discordDaemonThread = new DiscordManager.DiscordDaemonThread();
   private volatile boolean running = true;
   private DiscordManager.DiscordInfo info = new DiscordManager.DiscordInfo("Unknown", "", "");
   private Identifier avatarId;
   private long startTimestamp = System.currentTimeMillis() / 1000L;

   public void init() {
      LoggerUtil.info("[Discord] Initializing Discord RPC...");
      if (DiscordIpcClient.isMobileEnvironment()) {
         LoggerUtil.info("[Discord] Mobile/Android environment detected; local Discord IPC skipped cleanly");
         this.running = false;
         return;
      }

      String osName = System.getProperty("os.name");
      LoggerUtil.info("[Discord] Starting cross-platform IPC daemon (OS: " + osName + ")");
      this.discordDaemonThread.setDaemon(true);
      this.discordDaemonThread.start();
   }

   public void stopRPC() {
      this.running = false;
      this.ipc.close();
   }

   public void load() throws IOException {
   }

   private static final String LEGACY_APP_ID = "1363751101794619463";

   private static String resolveEffectiveAppId(DiscordRpc module) {
      if (module != null && module.appId != null) {
         String raw = module.appId.getText();
         if (raw != null) {
            String trimmed = raw.trim();
            if (!trimmed.isEmpty() && !LEGACY_APP_ID.equals(trimmed) && isDigitsOnly(trimmed)) {
               return trimmed;
            }
         }
      }
      return DiscordRpc.DEFAULT_APP_ID;
   }

   private static boolean isDigitsOnly(String s) {
      for (int i = 0; i < s.length(); i++) {
         if (!Character.isDigit(s.charAt(i))) {
            return false;
         }
      }
      return true;
   }

   private PresenceSnapshot buildSnapshot(DiscordRpc module) {
      Minecraft mc = Minecraft.getInstance();
      StreamerMode streamer = StreamerMode.getInstance();
      boolean streamerOn = streamer != null && streamer.isEnabled();

      boolean showServer = module == null || module.showServer.isValue();
      boolean showNickname = module != null && module.showNickname.isValue();
      boolean showTimer = module == null || module.showTimer.isValue();

      String baseDetails = "Never Visuals 1.21.11";
      if (module != null && module.customDetails != null && module.customDetails.getText() != null && !module.customDetails.getText().isBlank()) {
         baseDetails = module.customDetails.getText().trim();
      }
      String details = baseDetails;
      if (showNickname && !streamerOn && mc != null && mc.getUser() != null) {
         String nick = mc.getUser().getName();
         if (nick != null && !nick.isBlank()) {
            details = baseDetails + " \u2022 " + nick;
         }
      }

      String state = "In Main Menu";
      if (mc != null && mc.level != null) {
         if (mc.isLocalServer()) {
            state = "Singleplayer";
         } else {
            ServerData server = mc.getCurrentServer();
            if (server != null && server.ip != null && !server.ip.isBlank()) {
               state = showServer && !streamerOn ? "Playing on " + stripDefaultPort(server.ip.trim()) : "Playing Multiplayer";
            } else {
               state = "Playing Minecraft";
            }
         }
      }

      String largeImage = "logo";
      if (module != null && module.largeImage != null && module.largeImage.getText() != null && !module.largeImage.getText().isBlank()) {
         largeImage = module.largeImage.getText().trim();
      }

      long start = showTimer ? this.startTimestamp : 0L;
      return new PresenceSnapshot(details, state, start, largeImage, "Never Visuals 1.21.11");
   }

   private static String stripDefaultPort(String ip) {
      if (ip.endsWith(":25565")) {
         return ip.substring(0, ip.length() - 6);
      }
      return ip;
   }

   @Generated
   public void setRunning(boolean running) {
      this.running = running;
   }

   @Generated
   public void setInfo(DiscordManager.DiscordInfo info) {
      this.info = info;
   }

   @Generated
   public void setAvatarId(Identifier avatarId) {
      this.avatarId = avatarId;
   }

   @Generated
   public void setStartTimestamp(long startTimestamp) {
      this.startTimestamp = startTimestamp;
   }

   @Generated
   public DiscordManager.DiscordDaemonThread getDiscordDaemonThread() {
      return this.discordDaemonThread;
   }

   @Generated
   public boolean isRunning() {
      return this.running;
   }

   @Generated
   public DiscordManager.DiscordInfo getInfo() {
      return this.info;
   }

   @Generated
   public Identifier getAvatarId() {
      return this.avatarId;
   }

   @Generated
   public long getStartTimestamp() {
      return this.startTimestamp;
   }

   private record PresenceSnapshot(String details, String state, long startEpochSec, String largeImage, String largeText) {
   }

   private class DiscordDaemonThread extends Thread {
      private String activeAppId;
      private PresenceSnapshot lastSent;
      private long lastSendMs;
      private long lastConnectAttemptMs;
      private boolean loggedDisconnect;
      private boolean loggedIpcError;

      @Override
      public void run() {
         this.setName("Discord-RPC");
         LoggerUtil.info("[Discord] Daemon thread started");

         while (DiscordManager.this.running) {
            try {
               this.tick();
            } catch (Throwable t) {
               if (!this.loggedDisconnect) {
                  LoggerUtil.info("[Discord] RPC loop error: " + t.getMessage());
                  this.loggedDisconnect = true;
               }
            }

            try {
               Thread.sleep(POLL_INTERVAL_MS);
            } catch (InterruptedException ignored) {
               if (!DiscordManager.this.running) {
                  break;
               }
            }
         }

         DiscordManager.this.ipc.close();
         LoggerUtil.info("[Discord] Daemon thread stopped cleanly");
      }

      private void tick() {
         DiscordRpc module = DiscordRpc.getInstance();
         if (module != null && !module.isEnabled()) {
            if (DiscordManager.this.ipc.isConnected()) {
               try {
                  DiscordManager.this.ipc.clearActivity();
               } catch (IOException ignored) {
               }
               DiscordManager.this.ipc.close();
            }
            this.lastSent = null;
            this.activeAppId = null;
            return;
         }

         String targetAppId = resolveEffectiveAppId(module);
         if (DiscordManager.this.ipc.isConnected() && !Objects.equals(this.activeAppId, targetAppId)) {
            DiscordManager.this.ipc.close();
            this.activeAppId = null;
            this.lastSent = null;
            this.lastConnectAttemptMs = 0L;
         }

         long now = System.currentTimeMillis();
         if (!DiscordManager.this.ipc.isConnected()) {
            if (now - this.lastConnectAttemptMs < RECONNECT_COOLDOWN_MS) {
               return;
            }
            this.lastConnectAttemptMs = now;
            try {
               DiscordIpcClient.HandshakeUser user = DiscordManager.this.ipc.connect(targetAppId);
               this.activeAppId = targetAppId;
               this.lastSent = null;
               this.loggedDisconnect = false;
               this.loggedIpcError = false;
               DiscordManager.this.setInfo(new DiscordManager.DiscordInfo(user.username(), user.avatarHash(), user.userId()));
               LoggerUtil.info("[Discord] RPC Connected! User: " + user.username() + " (App ID: " + targetAppId + ")");
            } catch (IOException e) {
               if (!this.loggedDisconnect) {
                  LoggerUtil.info("[Discord] Desktop Discord not detected (" + e.getMessage() + "), will retry silently");
                  this.loggedDisconnect = true;
               }
               return;
            }
         }

         PresenceSnapshot snapshot = DiscordManager.this.buildSnapshot(module);
         if (!snapshot.equals(this.lastSent) || now - this.lastSendMs >= FORCE_REFRESH_MS) {
            try {
               DiscordManager.this.ipc.setActivity(
                  snapshot.details(),
                  snapshot.state(),
                  snapshot.startEpochSec(),
                  snapshot.largeImage(),
                  snapshot.largeText(),
                  null,
                  null
               );
               this.lastSent = snapshot;
               this.lastSendMs = now;
               String err = DiscordManager.this.ipc.getLastError();
               if (err != null && !this.loggedIpcError) {
                  LoggerUtil.warn("[Discord] SET_ACTIVITY returned error: " + err);
                  this.loggedIpcError = true;
               } else if (err == null) {
                  this.loggedIpcError = false;
               }
            } catch (IOException e) {
               DiscordManager.this.ipc.close();
               this.lastSent = null;
               this.activeAppId = null;
               if (!this.loggedDisconnect) {
                  LoggerUtil.info("[Discord] RPC connection lost (" + e.getMessage() + ")");
                  this.loggedDisconnect = true;
               }
            }
         }
      }
   }

   public record DiscordInfo(String userName, String avatarUrl, String userId) {
   }
}
