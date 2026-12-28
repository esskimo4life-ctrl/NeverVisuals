package dev.nevervisuals.implement.features.modules.client.holyworld;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.nevervisuals.implement.features.modules.client.ServerHelperUtil;
import dev.nevervisuals.implement.features.modules.hud.HolyWorldEvents;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Asynchronous client for the public HolyWorld Lite REST API (events, votings, servers)
 * plus a local chat-based AutoMine reset countdown tracker for the current Lite server.
 */
public final class HolyWorldApiManager {
   private static final String API_BASE = "https://api.holyworld.me";
   private static final long POLL_INTERVAL_MS = 15_000L;
   private static final long SERVERS_TTL_MS = 300_000L;
   private static final long MANUAL_COOLDOWN_MS = 3_000L;
   private static final Pattern NUMBER_PATTERN = Pattern.compile("(\\d+)");
   private static final Pattern HASH_NUMBER_PATTERN = Pattern.compile("#\\s*(\\d+)");
   private static final Pattern TRAILING_NUMBER_PATTERN = Pattern.compile("_(\\d+)$");
   private static final Pattern DURATION_MIN = Pattern.compile("(\\d{1,3})\\s*(?:мин|min|м)\\p{L}*");
   private static final Pattern DURATION_SEC = Pattern.compile("(\\d{1,4})\\s*(?:сек|sec|с)\\p{L}*");

   private static final HolyWorldApiManager INSTANCE = new HolyWorldApiManager();

   public static HolyWorldApiManager getInstance() {
      return INSTANCE;
   }

   public enum Rarity {
      LEGENDARY(0xFFFFC145, "Легендарный", 0),
      EPIC(0xFFC084FC, "Эпический", 1),
      RARE(0xFF38BDF8, "Редкий", 2),
      NORMAL(0xFFB8BCC8, "Обычный", 3);

      public final int color;
      public final String label;
      public final int order;

      Rarity(int color, String label, int order) {
         this.color = color;
         this.label = label;
         this.order = order;
      }
   }

   public record LiteEvent(
      String instanceId,
      String serverId,
      String serverName,
      String shortServer,
      String anarchyMode,
      boolean is121,
      int serverNum,
      String id,
      String displayName,
      String rareLabel,
      Rarity rarity,
      boolean isMine,
      long firstSeenMs
   ) {
   }

   public record VoteCandidate(String name, String rareLabel, Rarity rarity, int votes) {
   }

   public record LiteVoting(
      String instanceId,
      String serverId,
      String serverName,
      String shortServer,
      String anarchyMode,
      boolean is121,
      int serverNum,
      List<VoteCandidate> candidates
   ) {
   }

   public record AutoMineState(String dimension, String rarity, long updatedAtMs, long nextResetMs) {
   }

   public record Snapshot(
      List<LiteEvent> events,
      List<LiteVoting> votings,
      long lastUpdateMs,
      boolean loading,
      String error
   ) {
      public static final Snapshot EMPTY = new Snapshot(List.of(), List.of(), 0L, false, null);
   }

   private final HttpClient http = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(5))
      .build();

   private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
      Thread t = new Thread(r, "NeverVisuals-HolyWorldAPI");
      t.setDaemon(true);
      return t;
   });

   private final AtomicReference<Snapshot> snapshot = new AtomicReference<>(Snapshot.EMPTY);
   private final AtomicReference<AutoMineState> autoMine = new AtomicReference<>(null);
   private volatile Map<String, String> serverNames = Map.of();
   private volatile long serversLoadedMs = 0L;
   private volatile long lastPollStartMs = 0L;
   private volatile long lastActivePingMs = 0L;
   private volatile boolean fetching = false;
   private volatile boolean schedulerStarted = false;
   private volatile boolean seenInitialized = false;
   private final Set<String> seenEventIds = new HashSet<>();
   private final Map<String, Long> eventFirstSeenMs = new HashMap<>();

   private HolyWorldApiManager() {
   }

   public Snapshot getSnapshot() {
      return this.snapshot.get();
   }

   public AutoMineState getAutoMineState() {
      AutoMineState st = this.autoMine.get();
      if (st != null && System.currentTimeMillis() > st.nextResetMs() + 15_000L) {
         this.autoMine.set(null);
         return null;
      }
      return st;
   }

   public void ensurePolling(boolean active) {
      if (!active) {
         return;
      }
      long now = System.currentTimeMillis();
      this.lastActivePingMs = now;
      if (!this.schedulerStarted) {
         synchronized (this) {
            if (!this.schedulerStarted) {
               this.schedulerStarted = true;
               this.executor.scheduleAtFixedRate(this::scheduledTick, 0L, POLL_INTERVAL_MS, TimeUnit.MILLISECONDS);
               return;
            }
         }
      }
      if (!this.fetching && now - this.lastPollStartMs > POLL_INTERVAL_MS) {
         this.executor.execute(this::fetchAll);
      }
   }

   public void refreshNow() {
      long now = System.currentTimeMillis();
      this.lastActivePingMs = now;
      if (this.fetching || now - this.lastPollStartMs < MANUAL_COOLDOWN_MS) {
         return;
      }
      this.executor.execute(this::fetchAll);
   }

   private void scheduledTick() {
      long now = System.currentTimeMillis();
      HolyWorldEvents mod = HolyWorldEvents.getInstance();
      boolean modOn = mod != null && mod.isEnabled();
      if (!modOn && now - this.lastActivePingMs > 30_000L) {
         return;
      }
      this.fetchAll();
   }

   private void fetchAll() {
      if (this.fetching) {
         return;
      }
      this.fetching = true;
      long now = System.currentTimeMillis();
      this.lastPollStartMs = now;
      Snapshot prev = this.snapshot.get();
      this.snapshot.set(new Snapshot(prev.events(), prev.votings(), prev.lastUpdateMs(), true, prev.error()));

      try {
         if (this.serverNames.isEmpty() || now - this.serversLoadedMs > SERVERS_TTL_MS) {
            String srvJson = getJson(API_BASE + "/v1/servers");
            Map<String, String> parsedServers = parseServers(srvJson);
            if (!parsedServers.isEmpty()) {
               this.serverNames = parsedServers;
               this.serversLoadedMs = now;
            }
         }

         String eventsJson = getJson(API_BASE + "/v1/events");
         String votingsJson = getJson(API_BASE + "/v1/votings");

         List<LiteEvent> events = parseEvents(eventsJson, this.serverNames, this.eventFirstSeenMs);
         List<LiteVoting> votings = parseVotings(votingsJson, this.serverNames);

         this.handleAlerts(events);
         this.snapshot.set(new Snapshot(List.copyOf(events), List.copyOf(votings), System.currentTimeMillis(), false, null));
      } catch (Exception ex) {
         String msg = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
         if (msg.length() > 48) {
            msg = msg.substring(0, 48) + "...";
         }
         this.snapshot.set(new Snapshot(prev.events(), prev.votings(), prev.lastUpdateMs(), false, msg));
      } finally {
         this.fetching = false;
      }
   }

   private String getJson(String url) throws Exception {
      HttpRequest req = HttpRequest.newBuilder()
         .uri(URI.create(url))
         .timeout(Duration.ofSeconds(6))
         .header("User-Agent", "NeverVisuals/1.1.32")
         .header("Accept", "application/json")
         .GET()
         .build();
      HttpResponse<String> resp = this.http.send(req, HttpResponse.BodyHandlers.ofString());
      if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
         throw new RuntimeException("HTTP " + resp.statusCode());
      }
      return resp.body();
   }

   private void handleAlerts(List<LiteEvent> events) {
      if (!this.seenInitialized) {
         for (LiteEvent e : events) {
            if (e.instanceId() != null && !e.instanceId().isEmpty()) {
               this.seenEventIds.add(e.instanceId());
            }
         }
         this.seenInitialized = true;
         return;
      }

      HolyWorldEvents mod = HolyWorldEvents.getInstance();
      boolean shouldNotify = mod != null && mod.isEnabled() && mod.notifyEvents.isValue();
      String anarchyFilter = mod != null ? mod.anarchyFilter.getSelected() : "All";

      Set<String> currentIds = new HashSet<>();
      int notified = 0;
      for (LiteEvent e : events) {
         if (e.instanceId() == null || e.instanceId().isEmpty()) {
            continue;
         }
         currentIds.add(e.instanceId());
         if (!this.seenEventIds.contains(e.instanceId()) && shouldNotify && notified < 2) {
            boolean matchesMode = matchesAnarchy(e.anarchyMode(), e.is121(), anarchyFilter);
            boolean important = e.isMine() || e.rarity() == Rarity.LEGENDARY || e.rarity() == Rarity.EPIC;
            if (matchesMode && important) {
               String label = e.isMine() ? "Шахта" : e.displayName();
               String extra = e.rarity() != Rarity.NORMAL && !e.isMine() ? " (" + e.rareLabel() + ")" : "";
               ServerHelperUtil.notifyShort(label + extra + " · " + e.shortServer());
               notified++;
            }
         }
      }
      this.seenEventIds.clear();
      this.seenEventIds.addAll(currentIds);
      this.eventFirstSeenMs.keySet().retainAll(currentIds);
   }

   public void onChatMessage(String raw) {
      if (raw == null || raw.isEmpty()) {
         return;
      }
      String clean = stripFormatting(raw).toLowerCase(Locale.ROOT);
      boolean mentionsAutoMine = clean.contains("автошахт")
         || (clean.contains("шахт") && (clean.contains("обновил") || clean.contains("обновление") || clean.contains("перегенерир") || clean.contains("обновятся")));
      if (!mentionsAutoMine) {
         return;
      }
      // Avoid confusing Death Mine event announcements with spawn AutoMine
      if (clean.contains("смертельн")) {
         return;
      }

      String dim = "Автошахта";
      if (clean.contains("нижн") || clean.contains("незер") || clean.contains("аду")) {
         dim = "Незер";
      } else if (clean.contains("энд") || clean.contains("край")) {
         dim = "Энд";
      } else if (clean.contains("верхн") || clean.contains("обычн") && clean.contains("мир")) {
         dim = "Верх. мир";
      }

      String rar = "Обычная";
      if (clean.contains("легендар")) {
         rar = "Легенд.";
      } else if (clean.contains("эпическ") || clean.contains("эпик")) {
         rar = "Эпик";
      }

      long seconds = 0L;
      Matcher mMin = DURATION_MIN.matcher(clean);
      if (mMin.find()) {
         seconds += Long.parseLong(mMin.group(1)) * 60L;
      }
      Matcher mSec = DURATION_SEC.matcher(clean);
      if (mSec.find()) {
         seconds += Long.parseLong(mSec.group(1));
      }
      if (seconds <= 0L || seconds > 3600L) {
         seconds = 600L; // Default 10-minute reset interval
      }
      long now = System.currentTimeMillis();
      this.autoMine.set(new AutoMineState(dim, rar, now, now + seconds * 1000L));
   }

   private static Map<String, String> parseServers(String json) {
      Map<String, String> map = new HashMap<>();
      JsonElement root = JsonParser.parseString(json);
      if (!root.isJsonObject()) {
         return map;
      }
      for (Map.Entry<String, JsonElement> e : root.getAsJsonObject().entrySet()) {
         if (e.getValue().isJsonPrimitive()) {
            map.put(e.getKey(), stripFormatting(e.getValue().getAsString()));
         }
      }
      return map;
   }

   private static List<LiteEvent> parseEvents(String json, Map<String, String> servers, Map<String, Long> firstSeenMap) {
      List<LiteEvent> list = new ArrayList<>();
      JsonElement root = JsonParser.parseString(json);
      if (!root.isJsonObject()) {
         return list;
      }
      long now = System.currentTimeMillis();
      for (Map.Entry<String, JsonElement> e : root.getAsJsonObject().entrySet()) {
         String serverId = e.getKey();
         if (!e.getValue().isJsonArray()) {
            continue;
         }
         String serverName = resolveServerName(serverId, servers);
         String anarchyMode = detectAnarchyMode(serverName, serverId);
         boolean is121 = isNew121Server(serverName, serverId);
         int num = extractServerNumber(serverName, serverId);
         String shortSrv = makeShortServer(anarchyMode, is121, num, serverName);

         for (JsonElement item : e.getValue().getAsJsonArray()) {
            if (!item.isJsonObject()) {
               continue;
            }
            JsonObject obj = item.getAsJsonObject();
            String instId = getStr(obj, "instanceId", "");
            String evId = getStr(obj, "id", "");
            JsonObject meta = obj.has("metadata") && obj.get("metadata").isJsonObject() ? obj.getAsJsonObject("metadata") : null;
            String displayName = meta != null ? stripFormatting(getStr(meta, "displayName", evId)) : evId;
            String rareRaw = meta != null ? getStr(meta, "rare", "default") : "default";
            Rarity rarity = classifyRarity(rareRaw);
            String rareLabel = formatRareLabel(rareRaw, rarity);
            boolean isMine = "MINE".equalsIgnoreCase(evId) || displayName.toLowerCase(Locale.ROOT).contains("шахт");
            long seenMs = instId.isEmpty() ? now : firstSeenMap.computeIfAbsent(instId, k -> now);
            list.add(new LiteEvent(instId, serverId, serverName, shortSrv, anarchyMode, is121, num, evId, displayName, rareLabel, rarity, isMine, seenMs));
         }
      }
      list.sort(
         Comparator.<LiteEvent>comparingInt(ev -> ev.isMine() ? 0 : 1)
            .thenComparingInt(ev -> ev.rarity().order)
            .thenComparingInt(LiteEvent::serverNum)
            .thenComparing(LiteEvent::displayName)
      );
      return list;
   }

   private static List<LiteVoting> parseVotings(String json, Map<String, String> servers) {
      List<LiteVoting> list = new ArrayList<>();
      JsonElement root = JsonParser.parseString(json);
      if (!root.isJsonObject()) {
         return list;
      }
      for (Map.Entry<String, JsonElement> e : root.getAsJsonObject().entrySet()) {
         String serverId = e.getKey();
         if (!e.getValue().isJsonArray()) {
            continue;
         }
         String serverName = resolveServerName(serverId, servers);
         String anarchyMode = detectAnarchyMode(serverName, serverId);
         boolean is121 = isNew121Server(serverName, serverId);
         int num = extractServerNumber(serverName, serverId);
         String shortSrv = makeShortServer(anarchyMode, is121, num, serverName);

         for (JsonElement item : e.getValue().getAsJsonArray()) {
            if (!item.isJsonObject()) {
               continue;
            }
            JsonObject obj = item.getAsJsonObject();
            String instId = getStr(obj, "instanceId", "");
            List<VoteCandidate> cands = new ArrayList<>();
            if (obj.has("candidates") && obj.get("candidates").isJsonArray()) {
               JsonArray arr = obj.getAsJsonArray("candidates");
               for (JsonElement ce : arr) {
                  if (!ce.isJsonObject()) {
                     continue;
                  }
                  JsonObject co = ce.getAsJsonObject();
                  String cname = stripFormatting(getStr(co, "name", "?"));
                  int votes = co.has("votes") && co.get("votes").isJsonPrimitive() ? co.get("votes").getAsInt() : 0;
                  JsonObject cmeta = co.has("metadata") && co.get("metadata").isJsonObject() ? co.getAsJsonObject("metadata") : null;
                  String rareRaw = cmeta != null ? getStr(cmeta, "rare", "default") : "default";
                  Rarity r = classifyRarity(rareRaw);
                  cands.add(new VoteCandidate(cname, formatRareLabel(rareRaw, r), r, votes));
               }
            }
            cands.sort(Comparator.comparingInt(VoteCandidate::votes).reversed());
            if (!cands.isEmpty()) {
               list.add(new LiteVoting(instId, serverId, serverName, shortSrv, anarchyMode, is121, num, List.copyOf(cands)));
            }
         }
      }
      list.sort(Comparator.comparingInt(LiteVoting::serverNum));
      return list;
   }

   private static String resolveServerName(String serverId, Map<String, String> servers) {
      String found = servers.get(serverId);
      if (found != null && !found.isEmpty()) {
         return found;
      }
      int num = extractServerNumber("", serverId);
      if (serverId.toUpperCase(Locale.ROOT).contains("LITE") && num > 0) {
         return "Лайт #" + num;
      }
      return serverId;
   }

   private static boolean isNew121Server(String displayName, String serverId) {
      return (serverId != null && serverId.toUpperCase(Locale.ROOT).contains("NEW"))
         || (displayName != null && displayName.contains("1.21"));
   }

   private static String detectAnarchyMode(String displayName, String serverId) {
      String low = displayName.toLowerCase(Locale.ROOT);
      if (low.contains("клан")) {
         return "Clan";
      }
      if (low.contains("соло")) {
         return "Solo";
      }
      if (low.contains("дуо")) {
         return "Duo";
      }
      if (low.contains("трио")) {
         return "Trio";
      }
      String idLow = serverId.toLowerCase(Locale.ROOT);
      if (idLow.contains("clan")) {
         return "Clan";
      }
      if (idLow.contains("solo")) {
         return "Solo";
      }
      if (idLow.contains("duo")) {
         return "Duo";
      }
      if (idLow.contains("trio")) {
         return "Trio";
      }
      return "Other";
   }

   private static int extractServerNumber(String displayName, String serverId) {
      // Match "#6" first so "ДуоЛайт 1.21 #6" extracts 6 instead of 1 from "1.21"
      if (displayName != null) {
         Matcher mh = HASH_NUMBER_PATTERN.matcher(displayName);
         if (mh.find()) {
            try {
               return Integer.parseInt(mh.group(1));
            } catch (NumberFormatException ignored) {
            }
         }
      }
      if (serverId != null) {
         Matcher mt = TRAILING_NUMBER_PATTERN.matcher(serverId);
         if (mt.find()) {
            try {
               return Integer.parseInt(mt.group(1));
            } catch (NumberFormatException ignored) {
            }
         }
      }
      if (displayName != null) {
         Matcher m = NUMBER_PATTERN.matcher(displayName);
         if (m.find()) {
            try {
               return Integer.parseInt(m.group(1));
            } catch (NumberFormatException ignored) {
            }
         }
      }
      return 999;
   }

   private static String makeShortServer(String mode, boolean is121, int num, String full) {
      if (num > 0 && num < 999) {
         String ver = is121 ? " 1.21" : "";
         return switch (mode) {
            case "Solo" -> "Соло" + ver + " #" + num;
            case "Duo" -> "Дуо" + ver + " #" + num;
            case "Trio" -> "Трио" + ver + " #" + num;
            case "Clan" -> "Клан" + ver + " #" + num;
            default -> "Лайт" + ver + " #" + num;
         };
      }
      return full.length() > 16 ? full.substring(0, 16) : full;
   }

   public static Rarity classifyRarity(String raw) {
      if (raw == null || raw.isEmpty()) {
         return Rarity.NORMAL;
      }
      String low = raw.toLowerCase(Locale.ROOT);
      if (low.contains("legend") || low.contains("легенд") || low.contains("explosive") || low.contains("roskoshni")) {
         return Rarity.LEGENDARY;
      }
      if (low.contains("epic") || low.contains("эпич") || low.contains("эпик") || low.contains("zajit")) {
         return Rarity.EPIC;
      }
      if (low.contains("rare") || low.contains("редк") || low.contains("peaceful")) {
         return Rarity.RARE;
      }
      return Rarity.NORMAL;
   }

   public static String formatRareLabel(String raw, Rarity fallback) {
      if (raw == null || raw.isEmpty()) {
         return fallback.label;
      }
      String low = raw.toLowerCase(Locale.ROOT);
      if (low.contains("explosive")) {
         return "Взрывной";
      }
      if (low.contains("peaceful")) {
         return "Мирный";
      }
      if (low.contains("roskoshni")) {
         return "Роскошный";
      }
      if (low.contains("zajit")) {
         return "Зажиточный";
      }
      if (low.contains("legend") || low.contains("легенд")) {
         return "Легендарный";
      }
      if (low.contains("epic") || low.contains("эпич") || low.contains("эпик")) {
         return "Эпический";
      }
      if (low.contains("rare") || low.contains("редк")) {
         return "Редкий";
      }
      return "Обычный";
   }

   private static String getStr(JsonObject obj, String key, String fallback) {
      if (obj.has(key) && obj.get(key).isJsonPrimitive()) {
         return obj.get(key).getAsString();
      }
      return fallback;
   }

   public static String stripFormatting(String s) {
      if (s == null) {
         return "";
      }
      return s.replaceAll("[§&][0-9a-fA-Fk-oK-OrR]", "").trim();
   }

   public static boolean matchesAnarchy(String mode, String filter) {
      return matchesAnarchy(mode, false, filter);
   }

   public static boolean matchesAnarchy(String mode, boolean is121, String filter) {
      if (filter == null || "All".equalsIgnoreCase(filter)) {
         return true;
      }
      if ("1.21".equalsIgnoreCase(filter)) {
         return is121;
      }
      return filter.equalsIgnoreCase(mode);
   }

   public static String formatElapsed(long firstSeenMs) {
      long sec = Math.max(0L, (System.currentTimeMillis() - firstSeenMs) / 1000L);
      long mins = sec / 60L;
      long rem = sec % 60L;
      if (mins > 0L) {
         return mins + "м " + rem + "с";
      }
      return rem + "с";
   }

   public static boolean matchesEventFilter(LiteEvent ev, String filter) {
      if (filter == null || "All".equalsIgnoreCase(filter)) {
         return true;
      }
      if ("Mines".equalsIgnoreCase(filter)) {
         return ev.isMine();
      }
      if ("Rare+".equalsIgnoreCase(filter)) {
         return ev.isMine() || ev.rarity() == Rarity.LEGENDARY || ev.rarity() == Rarity.EPIC || ev.rarity() == Rarity.RARE;
      }
      return false;
   }

   public static String formatCountdown(long targetMs) {
      long left = Math.max(0L, (targetMs - System.currentTimeMillis() + 999L) / 1000L);
      long mins = left / 60L;
      long secs = left % 60L;
      return String.format(Locale.ROOT, "%d:%02d", mins, secs);
   }
}
