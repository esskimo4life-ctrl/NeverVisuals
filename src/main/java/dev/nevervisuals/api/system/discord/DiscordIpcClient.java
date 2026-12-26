package dev.nevervisuals.api.system.discord;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Pure-Java Discord Rich Presence IPC client supporting Windows named pipes and Linux/macOS Unix sockets.
 */
public final class DiscordIpcClient {
   private static final int OP_HANDSHAKE = 0;
   private static final int OP_FRAME = 1;
   private static final int OP_CLOSE = 2;
   private static final int OP_PING = 3;
   private static final int OP_PONG = 4;
   private static final int MAX_FRAME_BYTES = 1_048_576;

   private Transport transport;
   private String lastError;

   public record HandshakeUser(String username, String userId, String avatarHash) {
   }

   public static boolean isMobileEnvironment() {
      String vmVendor = propLower("java.vm.vendor");
      String vendor = propLower("java.vendor");
      String runtime = propLower("java.runtime.name");
      return vmVendor.contains("android")
         || vendor.contains("android")
         || runtime.contains("android")
         || System.getenv("ANDROID_ROOT") != null
         || System.getenv("ANDROID_DATA") != null;
   }

   private static String propLower(String key) {
      String v = System.getProperty(key);
      return v == null ? "" : v.toLowerCase(Locale.ROOT);
   }

   public synchronized boolean isConnected() {
      return this.transport != null && this.transport.isOpen();
   }

   public synchronized String getLastError() {
      return this.lastError;
   }

   public synchronized HandshakeUser connect(String appId) throws IOException {
      this.close();
      this.lastError = null;
      if (isMobileEnvironment()) {
         throw new IOException("Discord local IPC is unavailable on Android/mobile");
      }

      Transport opened = openFirstTransport();
      if (opened == null) {
         throw new IOException("Discord desktop client IPC socket not found");
      }

      boolean handshaken = false;
      try {
         this.transport = opened;
         JsonObject handshake = new JsonObject();
         handshake.addProperty("v", 1);
         handshake.addProperty("client_id", appId);
         this.writePacket(OP_HANDSHAKE, handshake.toString());

         Packet reply = this.readNextNonPingPacket();
         if (reply.opcode == OP_CLOSE) {
            throw new IOException("Discord closed connection during handshake: " + reply.payload);
         }

         HandshakeUser user = parseHandshakeUser(reply.payload);
         handshaken = true;
         return user;
      } finally {
         if (!handshaken) {
            this.close();
         }
      }
   }

   public synchronized void setActivity(
      String details,
      String state,
      long startEpochSec,
      String largeImage,
      String largeText,
      String smallImage,
      String smallText
   ) throws IOException {
      if (!this.isConnected()) {
         throw new IOException("Discord IPC is not connected");
      }

      JsonObject activity = new JsonObject();
      if (notBlank(details)) {
         activity.addProperty("details", truncate(details.trim(), 128));
      }
      if (notBlank(state)) {
         activity.addProperty("state", truncate(state.trim(), 128));
      }
      if (startEpochSec > 0L) {
         JsonObject timestamps = new JsonObject();
         timestamps.addProperty("start", startEpochSec);
         activity.add("timestamps", timestamps);
      }

      JsonObject assets = new JsonObject();
      boolean hasAssets = false;
      if (notBlank(largeImage)) {
         assets.addProperty("large_image", truncate(largeImage.trim(), 256));
         hasAssets = true;
      }
      if (notBlank(largeText)) {
         assets.addProperty("large_text", truncate(largeText.trim(), 128));
         hasAssets = true;
      }
      if (notBlank(smallImage)) {
         assets.addProperty("small_image", truncate(smallImage.trim(), 256));
         hasAssets = true;
      }
      if (notBlank(smallText)) {
         assets.addProperty("small_text", truncate(smallText.trim(), 128));
         hasAssets = true;
      }
      if (hasAssets) {
         activity.add("assets", assets);
      }

      JsonObject args = new JsonObject();
      args.addProperty("pid", ProcessHandle.current().pid());
      args.add("activity", activity);

      JsonObject packet = new JsonObject();
      packet.addProperty("cmd", "SET_ACTIVITY");
      packet.add("args", args);
      packet.addProperty("nonce", UUID.randomUUID().toString());

      this.writePacket(OP_FRAME, packet.toString());
      this.drainResponseAndCheck();
   }

   public synchronized void clearActivity() throws IOException {
      if (!this.isConnected()) {
         return;
      }

      JsonObject args = new JsonObject();
      args.addProperty("pid", ProcessHandle.current().pid());

      JsonObject packet = new JsonObject();
      packet.addProperty("cmd", "SET_ACTIVITY");
      packet.add("args", args);
      packet.addProperty("nonce", UUID.randomUUID().toString());

      this.writePacket(OP_FRAME, packet.toString());
      this.drainResponseAndCheck();
   }

   public synchronized void close() {
      if (this.transport != null) {
         try {
            if (this.transport.isOpen()) {
               this.writePacket(OP_CLOSE, "{}");
            }
         } catch (IOException ignored) {
         }
         try {
            this.transport.close();
         } catch (IOException ignored) {
         }
         this.transport = null;
      }
   }

   private void drainResponseAndCheck() throws IOException {
      Packet reply = this.readNextNonPingPacket();
      if (reply.opcode == OP_CLOSE) {
         this.close();
         throw new IOException("Discord closed IPC connection");
      }
      if (notBlank(reply.payload)) {
         try {
            JsonObject json = JsonParser.parseString(reply.payload).getAsJsonObject();
            if (json.has("evt") && !json.get("evt").isJsonNull() && "ERROR".equalsIgnoreCase(json.get("evt").getAsString())) {
               String msg = reply.payload;
               if (json.has("data") && json.get("data").isJsonObject()) {
                  JsonObject data = json.getAsJsonObject("data");
                  if (data.has("message") && !data.get("message").isJsonNull()) {
                     msg = data.get("message").getAsString();
                  }
               }
               this.lastError = msg;
            } else {
               this.lastError = null;
            }
         } catch (RuntimeException ignored) {
         }
      }
   }

   private Packet readNextNonPingPacket() throws IOException {
      while (true) {
         Packet packet = this.readPacket();
         if (packet.opcode == OP_PING) {
            this.writePacket(OP_PONG, packet.payload);
            continue;
         }
         return packet;
      }
   }

   private void writePacket(int opcode, String json) throws IOException {
      if (this.transport == null || !this.transport.isOpen()) {
         throw new IOException("Transport not open");
      }
      byte[] payload = json.getBytes(StandardCharsets.UTF_8);
      ByteBuffer buffer = ByteBuffer.allocate(8 + payload.length).order(ByteOrder.LITTLE_ENDIAN);
      buffer.putInt(opcode);
      buffer.putInt(payload.length);
      buffer.put(payload);
      this.transport.writeFully(buffer.array());
   }

   private Packet readPacket() throws IOException {
      if (this.transport == null || !this.transport.isOpen()) {
         throw new IOException("Transport not open");
      }
      byte[] headerBytes = this.transport.readFully(8);
      ByteBuffer header = ByteBuffer.wrap(headerBytes).order(ByteOrder.LITTLE_ENDIAN);
      int opcode = header.getInt();
      int length = header.getInt();
      if (length < 0 || length > MAX_FRAME_BYTES) {
         throw new IOException("Invalid Discord IPC frame length: " + length);
      }
      byte[] body = length == 0 ? new byte[0] : this.transport.readFully(length);
      return new Packet(opcode, new String(body, StandardCharsets.UTF_8));
   }

   private static HandshakeUser parseHandshakeUser(String payload) {
      String username = "Unknown";
      String userId = "";
      String avatar = "";
      if (notBlank(payload)) {
         try {
            JsonObject root = JsonParser.parseString(payload).getAsJsonObject();
            JsonObject data = root.has("data") && root.get("data").isJsonObject() ? root.getAsJsonObject("data") : null;
            JsonObject user = data != null && data.has("user") && data.get("user").isJsonObject() ? data.getAsJsonObject("user") : null;
            if (user != null) {
               username = optString(user, "username", username);
               userId = optString(user, "id", "");
               avatar = optString(user, "avatar", "");
            }
         } catch (RuntimeException ignored) {
         }
      }
      return new HandshakeUser(username, userId, avatar);
   }

   private static String optString(JsonObject obj, String key, String fallback) {
      if (obj != null && obj.has(key)) {
         JsonElement el = obj.get(key);
         if (el != null && !el.isJsonNull()) {
            return el.getAsString();
         }
      }
      return fallback;
   }

   private static boolean notBlank(String s) {
      return s != null && !s.isBlank();
   }

   private static String truncate(String s, int maxLen) {
      return s.length() <= maxLen ? s : s.substring(0, maxLen);
   }

   private static Transport openFirstTransport() {
      String os = propLower("os.name");
      if (os.contains("win")) {
         for (int i = 0; i < 10; i++) {
            String pipePath = "\\\\.\\pipe\\discord-ipc-" + i;
            try {
               RandomAccessFile raf = new RandomAccessFile(pipePath, "rw");
               return new NamedPipeTransport(raf);
            } catch (IOException ignored) {
            }
         }
         return null;
      }

      for (Path socketPath : collectUnixSocketCandidates()) {
         if (!Files.exists(socketPath)) {
            continue;
         }
         try {
            SocketChannel channel = SocketChannel.open(StandardProtocolFamily.UNIX);
            if (channel.connect(UnixDomainSocketAddress.of(socketPath))) {
               return new UnixSocketTransport(channel);
            }
            channel.close();
         } catch (IOException ignored) {
         }
      }
      return null;
   }

   private static List<Path> collectUnixSocketCandidates() {
      Set<String> dirs = new LinkedHashSet<>();
      addCandidateDir(dirs, System.getenv("XDG_RUNTIME_DIR"));
      String xdg = System.getenv("XDG_RUNTIME_DIR");
      if (notBlank(xdg)) {
         addCandidateDir(dirs, xdg + File.separator + "app" + File.separator + "com.discordapp.Discord");
         addCandidateDir(dirs, xdg + File.separator + "snap.discord");
         addCandidateDir(dirs, xdg + File.separator + "app" + File.separator + "dev.vencord.Vesktop");
      }
      addCandidateDir(dirs, System.getenv("TMPDIR"));
      addCandidateDir(dirs, System.getenv("TMP"));
      addCandidateDir(dirs, System.getenv("TEMP"));
      addCandidateDir(dirs, "/tmp");

      List<Path> candidates = new ArrayList<>();
      for (String dir : dirs) {
         for (int i = 0; i < 10; i++) {
            candidates.add(Path.of(dir, "discord-ipc-" + i));
         }
      }
      return candidates;
   }

   private static void addCandidateDir(Set<String> dirs, String dir) {
      if (notBlank(dir)) {
         dirs.add(dir);
      }
   }

   private record Packet(int opcode, String payload) {
   }

   private interface Transport {
      boolean isOpen();

      void writeFully(byte[] data) throws IOException;

      byte[] readFully(int length) throws IOException;

      void close() throws IOException;
   }

   private static final class NamedPipeTransport implements Transport {
      private final RandomAccessFile pipe;
      private boolean open = true;

      private NamedPipeTransport(RandomAccessFile pipe) {
         this.pipe = pipe;
      }

      @Override
      public boolean isOpen() {
         return this.open;
      }

      @Override
      public void writeFully(byte[] data) throws IOException {
         this.pipe.write(data);
      }

      @Override
      public byte[] readFully(int length) throws IOException {
         byte[] buf = new byte[length];
         this.pipe.readFully(buf);
         return buf;
      }

      @Override
      public void close() throws IOException {
         this.open = false;
         this.pipe.close();
      }
   }

   private static final class UnixSocketTransport implements Transport {
      private final SocketChannel channel;

      private UnixSocketTransport(SocketChannel channel) {
         this.channel = channel;
      }

      @Override
      public boolean isOpen() {
         return this.channel.isOpen() && this.channel.isConnected();
      }

      @Override
      public void writeFully(byte[] data) throws IOException {
         ByteBuffer buf = ByteBuffer.wrap(data);
         while (buf.hasRemaining()) {
            this.channel.write(buf);
         }
      }

      @Override
      public byte[] readFully(int length) throws IOException {
         byte[] data = new byte[length];
         ByteBuffer buf = ByteBuffer.wrap(data);
         while (buf.hasRemaining()) {
            int read = this.channel.read(buf);
            if (read < 0) {
               throw new EOFException("Discord IPC socket closed unexpectedly");
            }
         }
         return data;
      }

      @Override
      public void close() throws IOException {
         this.channel.close();
      }
   }
}
