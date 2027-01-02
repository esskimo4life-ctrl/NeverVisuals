package dev.nevervisuals.implement.features.modules.client.scripts.ai;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.implement.features.modules.client.scripts.ScriptManager;
import java.io.File;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.util.Util;

/**
 * Manages per-provider AI credentials, selected models, local endpoint settings,
 * and one-click OpenRouter PKCE OAuth login (PC + Android/FCL friendly).
 */
public final class AiAuthManager {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final AiAuthManager INSTANCE = new AiAuthManager();

   private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(12)).build();
   private final HttpClient localHttp = HttpClient.newBuilder()
      .version(HttpClient.Version.HTTP_1_1)
      .connectTimeout(Duration.ofSeconds(6))
      .build();
   private final Map<AiProvider, String> apiKeys = new EnumMap<>(AiProvider.class);
   private final Map<AiProvider, String> selectedModels = new EnumMap<>(AiProvider.class);

   private AiProvider activeProvider = AiProvider.OPENROUTER;
   private String localEndpoint = "http://127.0.0.1:11434/v1/chat/completions";
   private String localModel = "local-model";
   private volatile java.util.List<String> discoveredLocalModels = java.util.List.of();
   private volatile String localDiscoveryStatus = "";
   private boolean loaded = false;

   // OpenRouter PKCE OAuth state
   private volatile HttpServer oauthServer;
   private volatile String pendingAuthUrl;
   private volatile String pendingVerifier;
   private volatile String oauthStatus = "";
   private volatile boolean oauthInProgress = false;

   public static AiAuthManager getInstance() {
      return INSTANCE;
   }

   private AiAuthManager() {}

   private File configFile() {
      return new File(ScriptManager.getInstance().scriptsDir(), "ai_config.json");
   }

   public synchronized void ensureLoaded() {
      if (this.loaded) return;
      this.loaded = true;
      for (AiProvider p : AiProvider.values()) {
         this.selectedModels.put(p, p.defaultModel().id());
      }
      File f = configFile();
      if (!f.exists()) return;
      try {
         JsonObject root = JsonParser.parseString(Files.readString(f.toPath(), StandardCharsets.UTF_8)).getAsJsonObject();
         if (root.has("activeProvider")) {
            try {
               this.activeProvider = AiProvider.valueOf(root.get("activeProvider").getAsString());
            } catch (Exception ignored) {
            }
         }
         if (root.has("localEndpoint")) this.localEndpoint = root.get("localEndpoint").getAsString();
         if (root.has("localModel")) this.localModel = root.get("localModel").getAsString();
         if (root.has("keys") && root.get("keys").isJsonObject()) {
            JsonObject keys = root.getAsJsonObject("keys");
            for (AiProvider p : AiProvider.values()) {
               if (keys.has(p.name()) && !keys.get(p.name()).isJsonNull()) {
                  String k = keys.get(p.name()).getAsString().trim();
                  if (!k.isEmpty()) this.apiKeys.put(p, k);
               }
            }
         }
         if (root.has("models") && root.get("models").isJsonObject()) {
            JsonObject models = root.getAsJsonObject("models");
            for (AiProvider p : AiProvider.values()) {
               if (models.has(p.name()) && !models.get(p.name()).isJsonNull()) {
                  this.selectedModels.put(p, models.get(p.name()).getAsString().trim());
               }
            }
         }
      } catch (Exception e) {
         LoggerUtil.error("[ScriptsAI] Failed reading ai_config.json", e);
      }
   }

   public synchronized void save() {
      try {
         JsonObject root = new JsonObject();
         root.addProperty("activeProvider", this.activeProvider.name());
         root.addProperty("localEndpoint", this.localEndpoint);
         root.addProperty("localModel", this.localModel);
         JsonObject keys = new JsonObject();
         for (Map.Entry<AiProvider, String> e : this.apiKeys.entrySet()) {
            if (e.getValue() != null && !e.getValue().isBlank()) {
               keys.addProperty(e.getKey().name(), e.getValue().trim());
            }
         }
         root.add("keys", keys);
         JsonObject models = new JsonObject();
         for (Map.Entry<AiProvider, String> e : this.selectedModels.entrySet()) {
            models.addProperty(e.getKey().name(), e.getValue());
         }
         root.add("models", models);
         Files.writeString(configFile().toPath(), GSON.toJson(root), StandardCharsets.UTF_8);
      } catch (Exception e) {
         LoggerUtil.error("[ScriptsAI] Failed saving ai_config.json", e);
      }
   }

   public AiProvider getActiveProvider() {
      ensureLoaded();
      return this.activeProvider;
   }

   public void setActiveProvider(AiProvider p) {
      ensureLoaded();
      if (p != null) {
         this.activeProvider = p;
         save();
      }
   }

   public String getApiKey(AiProvider p) {
      ensureLoaded();
      return this.apiKeys.getOrDefault(p, "");
   }

   public boolean isAuthenticated(AiProvider p) {
      if (p == AiProvider.LOCAL) return true;
      String k = getApiKey(p);
      return k != null && !k.isBlank();
   }

   public void setApiKey(AiProvider p, String key) {
      ensureLoaded();
      if (key == null || key.isBlank()) {
         this.apiKeys.remove(p);
      } else {
         this.apiKeys.put(p, key.trim());
      }
      save();
   }

   public void logout(AiProvider p) {
      ensureLoaded();
      this.apiKeys.remove(p);
      if (p == AiProvider.OPENROUTER) {
         this.oauthStatus = "";
      }
      save();
   }

   public String getSelectedModelId(AiProvider p) {
      ensureLoaded();
      if (p == AiProvider.LOCAL) {
         return this.localModel.isBlank() ? "local-model" : this.localModel;
      }
      return this.selectedModels.getOrDefault(p, p.defaultModel().id());
   }

   public String getSelectedModelLabel(AiProvider p) {
      if (p == AiProvider.LOCAL) {
         return this.localModel.isBlank() ? "LM Studio / Ollama" : this.localModel;
      }
      return p.findModel(getSelectedModelId(p)).label();
   }

   public void cycleModel(AiProvider p) {
      ensureLoaded();
      if (p == AiProvider.LOCAL) {
         java.util.List<String> list = this.discoveredLocalModels;
         if (list.isEmpty()) return;
         int idx = list.indexOf(this.localModel);
         this.localModel = list.get((idx + 1) % list.size());
         save();
         return;
      }
      if (p.models.size() <= 1) return;
      String cur = getSelectedModelId(p);
      int idx = 0;
      for (int i = 0; i < p.models.size(); i++) {
         if (p.models.get(i).id().equals(cur)) {
            idx = i;
            break;
         }
      }
      this.selectedModels.put(p, p.models.get((idx + 1) % p.models.size()).id());
      save();
   }

   public String getLocalEndpoint() {
      ensureLoaded();
      return this.localEndpoint;
   }

   public void setLocalEndpoint(String url) {
      ensureLoaded();
      String s = url != null ? url.trim() : "";
      if (s.isEmpty()) {
         this.localEndpoint = "http://127.0.0.1:11434/v1/chat/completions";
         save();
         return;
      }
      if (!s.startsWith("http://") && !s.startsWith("https://")) {
         s = "http://" + s;
      }
      while (s.endsWith("/")) {
         s = s.substring(0, s.length() - 1);
      }
      if (s.endsWith("/chat/completions") || s.endsWith("/api/chat")) {
         // Already a full chat endpoint
      } else if (s.endsWith("/v1")) {
         s = s + "/chat/completions";
      } else {
         s = s + "/v1/chat/completions";
      }
      this.localEndpoint = s;
      save();
   }

   public void applyLocalPreset(String preset) {
      ensureLoaded();
      String ep = switch (preset == null ? "" : preset.toLowerCase(java.util.Locale.ROOT)) {
         case "lmstudio" -> "http://127.0.0.1:1234/v1/chat/completions";
         case "llamacpp" -> "http://127.0.0.1:8080/v1/chat/completions";
         case "jan" -> "http://127.0.0.1:1337/v1/chat/completions";
         default -> "http://127.0.0.1:11434/v1/chat/completions"; // ollama
      };
      this.localEndpoint = ep;
      save();
   }

   public java.util.List<String> getDiscoveredLocalModels() {
      return this.discoveredLocalModels;
   }

   public String getLocalDiscoveryStatus() {
      return this.localDiscoveryStatus;
   }

   private static String extractBaseOrigin(String endpoint) {
      try {
         URI u = URI.create(endpoint);
         int port = u.getPort();
         return u.getScheme() + "://" + u.getHost() + (port > 0 ? ":" + port : "");
      } catch (Exception e) {
         return "http://127.0.0.1:11434";
      }
   }

   public void discoverLocalModelsAsync() {
      ensureLoaded();
      final String base = extractBaseOrigin(this.localEndpoint);
      this.localDiscoveryStatus = "Поиск моделей...";
      Thread t = new Thread(() -> {
         java.util.List<String> found = new java.util.ArrayList<>();
         String lastErr = null;
         // 1) OpenAI-compatible /v1/models (LM Studio, llama.cpp, Jan, Ollama >=0.1.24)
         try {
            HttpRequest.Builder rb = HttpRequest.newBuilder(URI.create(base + "/v1/models"))
               .timeout(Duration.ofSeconds(6))
               .GET();
            String key = getApiKey(AiProvider.LOCAL);
            if (!key.isBlank()) rb.header("Authorization", "Bearer " + key);
            HttpResponse<String> resp = this.localHttp.send(rb.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
               JsonObject json = JsonParser.parseString(resp.body()).getAsJsonObject();
               if (json.has("data") && json.get("data").isJsonArray()) {
                  for (var el : json.getAsJsonArray("data")) {
                     if (el.isJsonObject() && el.getAsJsonObject().has("id")) {
                        String id = el.getAsJsonObject().get("id").getAsString().trim();
                        if (!id.isEmpty() && !found.contains(id)) found.add(id);
                     }
                  }
               }
            }
         } catch (Exception e) {
            lastErr = e.getClass().getSimpleName();
         }
         // 2) Fallback: native Ollama /api/tags
         if (found.isEmpty()) {
            try {
               HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/api/tags"))
                  .timeout(Duration.ofSeconds(6))
                  .GET()
                  .build();
               HttpResponse<String> resp = this.localHttp.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
               if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                  JsonObject json = JsonParser.parseString(resp.body()).getAsJsonObject();
                  if (json.has("models") && json.get("models").isJsonArray()) {
                     for (var el : json.getAsJsonArray("models")) {
                        if (el.isJsonObject() && el.getAsJsonObject().has("name")) {
                           String name = el.getAsJsonObject().get("name").getAsString().trim();
                           if (!name.isEmpty() && !found.contains(name)) found.add(name);
                        }
                     }
                  }
               }
            } catch (Exception e) {
               lastErr = e.getClass().getSimpleName();
            }
         }
         if (!found.isEmpty()) {
            this.discoveredLocalModels = java.util.List.copyOf(found);
            if (this.localModel == null || this.localModel.isBlank() || "local-model".equals(this.localModel) || !found.contains(this.localModel)) {
               this.localModel = found.get(0);
               save();
            }
            this.localDiscoveryStatus = "Найдено моделей: " + found.size();
         } else {
            this.discoveredLocalModels = java.util.List.of();
            this.localDiscoveryStatus = "Нет связи с " + base + (lastErr != null ? " (" + lastErr + ")" : "");
         }
      }, "NV-LocalAI-Discover");
      t.setDaemon(true);
      t.start();
   }

   public String getLocalModel() {
      ensureLoaded();
      return this.localModel;
   }

   public void setLocalModel(String model) {
      ensureLoaded();
      if (model != null && !model.isBlank()) {
         this.localModel = model.trim();
         save();
      }
   }

   // ---- OpenRouter PKCE OAuth Flow ----

   public boolean isOAuthInProgress() {
      return this.oauthInProgress;
   }

   public String getOAuthStatus() {
      return this.oauthStatus;
   }

   public String getPendingAuthUrl() {
      return this.pendingAuthUrl;
   }

   public synchronized void startOpenRouterOAuth() {
      stopOAuthServer();
      try {
         byte[] raw = new byte[32];
         new SecureRandom().nextBytes(raw);
         String verifier = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
         byte[] hash = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
         String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(hash);

         HttpServer server;
         int port;
         try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            port = server.getAddress().getPort();
         } catch (Exception e) {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 25591), 0);
            port = 25591;
         }

         String callbackUrl = "http://127.0.0.1:" + port + "/callback";
         String authUrl = "https://openrouter.ai/auth?callback_url="
            + URLEncoder.encode(callbackUrl, StandardCharsets.UTF_8)
            + "&code_challenge=" + challenge
            + "&code_challenge_method=S256";

         this.pendingVerifier = verifier;
         this.pendingAuthUrl = authUrl;
         this.oauthInProgress = true;
         this.oauthStatus = "Ожидание входа в браузере...";

         server.createContext("/callback", this::handleOAuthCallback);
         server.setExecutor(null);
         server.start();
         this.oauthServer = server;

         // Safe browser open (works on PC; catches headless exceptions cleanly on Android/FCL)
         openUrlSafe(authUrl);
      } catch (Exception e) {
         this.oauthInProgress = false;
         this.oauthStatus = "Ошибка OAuth: " + e.getMessage();
         LoggerUtil.error("[ScriptsAI] OAuth start failed", e);
      }
   }

   private void handleOAuthCallback(HttpExchange exchange) {
      try {
         String query = exchange.getRequestURI().getRawQuery();
         String code = extractQueryParam(query, "code");
         if (code == null || code.isBlank()) {
            sendHtml(exchange, 400, "Ошибка входа", "Код авторизации не найден. Попробуйте снова в NeverVisuals.");
            this.oauthStatus = "Ошибка: код не получен";
            this.oauthInProgress = false;
            return;
         }

         JsonObject body = new JsonObject();
         body.addProperty("code", code);
         body.addProperty("code_verifier", this.pendingVerifier);
         body.addProperty("code_challenge_method", "S256");

         HttpRequest req = HttpRequest.newBuilder(URI.create("https://openrouter.ai/api/v1/auth/keys"))
            .header("Content-Type", "application/json")
            .timeout(Duration.ofSeconds(20))
            .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(body), StandardCharsets.UTF_8))
            .build();

         HttpResponse<String> resp = this.http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
         if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
            JsonObject json = JsonParser.parseString(resp.body()).getAsJsonObject();
            String key = json.has("key") ? json.get("key").getAsString() : "";
            if (!key.isBlank()) {
               setApiKey(AiProvider.OPENROUTER, key);
               this.oauthStatus = "Вход выполнен!";
               this.oauthInProgress = false;
               this.pendingAuthUrl = null;
               sendHtml(exchange, 200, "Вход выполнен!", "Аккаунт OpenRouter подключён к NeverVisuals. Можете вернуться в Minecraft.");
               new Thread(this::stopOAuthServer, "NV-OAuth-Stop").start();
               return;
            }
         }
         this.oauthStatus = "Ошибка обмена ключа (" + resp.statusCode() + ")";
         this.oauthInProgress = false;
         sendHtml(exchange, 500, "Ошибка авторизации", "OpenRouter вернул код " + resp.statusCode() + ". Попробуйте снова.");
      } catch (Exception e) {
         this.oauthStatus = "Ошибка: " + e.getMessage();
         this.oauthInProgress = false;
         try {
            sendHtml(exchange, 500, "Ошибка", "Не удалось завершить вход: " + e.getMessage());
         } catch (Exception ignored) {
         }
      }
   }

   public synchronized void stopOAuthServer() {
      HttpServer s = this.oauthServer;
      this.oauthServer = null;
      if (s != null) {
         try {
            s.stop(0);
         } catch (Exception ignored) {
         }
      }
      this.oauthInProgress = false;
   }

   public static void openUrlSafe(String url) {
      if (url == null || url.isBlank()) return;
      try {
         Util.getPlatform().openUri(url);
      } catch (Throwable ignored) {
         // On Android/FCL headless runtimes, UI also shows a 1-tap Copy Link button.
      }
   }

   private static String extractQueryParam(String query, String key) {
      if (query == null || query.isEmpty()) return null;
      for (String pair : query.split("&")) {
         int eq = pair.indexOf('=');
         if (eq > 0 && pair.substring(0, eq).equals(key)) {
            return URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
         }
      }
      return null;
   }

   private static void sendHtml(HttpExchange ex, int status, String title, String msg) throws Exception {
      String html = "<!doctype html><html lang='ru'><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'>"
         + "<title>" + title + "</title>"
         + "<style>body{margin:0;height:100vh;display:flex;align-items:center;justify-content:center;background:#0d0c14;color:#f4f3f8;font-family:system-ui,sans-serif}"
         + ".card{max-width:420px;padding:32px;border-radius:16px;background:#161522;border:1px solid #2e2b42;text-align:center}"
         + "h1{margin:0 0 12px;color:#a855f7;font-size:22px}p{margin:0;color:#b8b5c8;line-height:1.5}</style></head>"
         + "<body><div class='card'><h1>" + title + "</h1><p>" + msg + "</p></div></body></html>";
      byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
      ex.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
      ex.sendResponseHeaders(status, bytes.length);
      try (OutputStream os = ex.getResponseBody()) {
         os.write(bytes);
      }
   }
}
