package dev.nevervisuals.implement.features.modules.client.scripts.ai;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.nevervisuals.implement.features.modules.client.scripts.ScriptManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Background multi-provider AI agent that writes Lua scripts, hot-loads them into Minecraft,
 * detects compile/runtime errors, and automatically fixes them (up to 3 retries).
 */
public final class AiChatAgent {
   public record ChatEntry(boolean user, String text, String scriptFile, boolean error) {}

   private static final Pattern CODE_FENCE = Pattern.compile("```(?:lua|Lua)?\\s*\\R([\\s\\S]*?)```");
   private static final Pattern FILE_TAG = Pattern.compile("--\\s*@file:\\s*([a-zA-Z0-9_.-]+)");
   private static final Pattern THINK_TAG = Pattern.compile("(?s)<think>.*?</think>");
   private static final Gson GSON = new Gson();
   private static final AiChatAgent INSTANCE = new AiChatAgent();

   private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
   private final HttpClient localHttp = HttpClient.newBuilder()
      .version(HttpClient.Version.HTTP_1_1)
      .connectTimeout(Duration.ofSeconds(15))
      .build();
   private final Map<AiProvider, List<ChatEntry>> histories = new EnumMap<>(AiProvider.class);

   private volatile boolean busy = false;
   private volatile String statusLabel = "";
   private volatile String lastCreatedScriptFile = null;

   public static AiChatAgent getInstance() {
      return INSTANCE;
   }

   private AiChatAgent() {
      for (AiProvider p : AiProvider.values()) {
         this.histories.put(p, new CopyOnWriteArrayList<>());
      }
   }

   public List<ChatEntry> getHistory(AiProvider p) {
      return this.histories.computeIfAbsent(p, k -> new CopyOnWriteArrayList<>());
   }

   public void clearHistory(AiProvider p) {
      getHistory(p).clear();
   }

   public boolean isBusy() {
      return this.busy;
   }

   public String getStatusLabel() {
      return this.statusLabel;
   }

   public String getLastCreatedScriptFile() {
      return this.lastCreatedScriptFile;
   }

   public void sendPrompt(AiProvider provider, String promptText, String editingScriptFile) {
      if (this.busy || promptText == null || promptText.isBlank()) return;
      AiAuthManager auth = AiAuthManager.getInstance();
      if (!auth.isAuthenticated(provider)) {
         getHistory(provider).add(new ChatEntry(false, "Сначала войди в " + provider.label + " или вставь API-ключ.", null, true));
         return;
      }

      String trimmed = promptText.trim();
      getHistory(provider).add(new ChatEntry(true, trimmed, null, false));
      this.busy = true;
      this.statusLabel = "Пишет код (" + provider.label + ")...";

      Thread t = new Thread(() -> runAgentLoop(provider, trimmed, editingScriptFile), "NV-AI-Agent");
      t.setDaemon(true);
      t.start();
   }

   private void runAgentLoop(AiProvider provider, String userPrompt, String editingScriptFile) {
      try {
         AiAuthManager auth = AiAuthManager.getInstance();
         String apiKey = auth.getApiKey(provider);
         String model = auth.getSelectedModelId(provider);
         String endpoint = provider == AiProvider.LOCAL ? auth.getLocalEndpoint() : provider.defaultEndpoint;

         String systemPrompt = buildSystemPrompt(editingScriptFile);
         List<JsonObject> msgs = new ArrayList<>();

         // Keep recent turns for context
         List<ChatEntry> hist = getHistory(provider);
         int start = Math.max(0, hist.size() - 6);
         for (int i = start; i < hist.size(); i++) {
            ChatEntry e = hist.get(i);
            if (e.error) continue;
            JsonObject m = new JsonObject();
            m.addProperty("role", e.user ? "user" : "assistant");
            m.addProperty("content", e.text);
            msgs.add(m);
         }
         if (msgs.isEmpty() || !msgs.get(msgs.size() - 1).get("content").getAsString().equals(userPrompt)) {
            JsonObject u = new JsonObject();
            u.addProperty("role", "user");
            u.addProperty("content", userPrompt);
            msgs.add(u);
         }

         String lastFileName = editingScriptFile != null && !editingScriptFile.isBlank() ? editingScriptFile : "ai_script.lua";
         for (int attempt = 0; attempt < 3; attempt++) {
            this.statusLabel = attempt == 0
               ? "Пишет код (" + auth.getSelectedModelLabel(provider) + ")..."
               : "Исправляет ошибку (" + attempt + "/2)...";

            String reply = callProvider(provider, endpoint, apiKey, model, systemPrompt, msgs);
            reply = THINK_TAG.matcher(reply).replaceAll("").trim();

            String code = extractLuaCode(reply);
            if (code == null || code.isBlank()) {
               getHistory(provider).add(new ChatEntry(false, reply.isBlank() ? "Пустой ответ от модели." : reply, null, false));
               return;
            }

            Matcher fm = FILE_TAG.matcher(code);
            if (fm.find()) {
               lastFileName = ScriptManager.sanitizeFileName(fm.group(1));
            } else if (editingScriptFile == null || editingScriptFile.isBlank()) {
               lastFileName = guessFileName(userPrompt);
            }

            this.statusLabel = "Запускает " + lastFileName + " в игре...";
            ScriptManager.LoadResult res = ScriptManager.getInstance().loadOrReloadOnClientThread(lastFileName, code, true);

            // Brief wait to catch immediate first-frame runtime errors
            try {
               Thread.sleep(220L);
            } catch (InterruptedException ignored) {
            }

            String err = !res.ok() ? res.error() : (res.script() != null ? res.script().lastError : null);
            if (err == null || err.isBlank()) {
               this.lastCreatedScriptFile = lastFileName;
               String modName = res.script() != null ? res.script().name : lastFileName;
               String note = stripCodeBlocks(reply);
               String summary = (note.isBlank() ? "" : note + "\n") + "Готово! Скрипт «" + modName + "» (" + lastFileName + ") загружен и включён.";
               getHistory(provider).add(new ChatEntry(false, summary.trim(), lastFileName, false));
               return;
            }

            // Feed error back to AI for self-fix
            JsonObject am = new JsonObject();
            am.addProperty("role", "assistant");
            am.addProperty("content", reply);
            msgs.add(am);
            JsonObject fix = new JsonObject();
            fix.addProperty("role", "user");
            fix.addProperty("content", "В скрипте " + lastFileName + " возникла ошибка при запуске:\n" + err
               + "\nИсправь код и верни полную рабочую версию в блоке ```lua ... ```.");
            msgs.add(fix);

            if (attempt == 2) {
               getHistory(provider).add(new ChatEntry(false, "Не удалось автоматически исправить ошибку в " + lastFileName + ": " + err, lastFileName, true));
            }
         }
      } catch (Exception e) {
         String msg = friendlyErrorMessage(provider, e);
         getHistory(provider).add(new ChatEntry(false, msg, null, true));
      } finally {
         this.busy = false;
         this.statusLabel = "";
      }
   }

   private static String friendlyErrorMessage(AiProvider provider, Throwable e) {
      Throwable cur = e;
      while (cur.getCause() != null && cur.getCause() != cur) {
         cur = cur.getCause();
      }
      if (cur instanceof java.net.ConnectException) {
         if (provider == AiProvider.LOCAL) {
            return "Не удалось подключиться к локальному серверу (" + AiAuthManager.getInstance().getLocalEndpoint()
               + "). Убедись, что Ollama / LM Studio / llama.cpp запущен и слушает этот порт.";
         }
         return "Нет соединения с " + provider.label + ".";
      }
      if (cur instanceof java.net.http.HttpTimeoutException) {
         return "Таймаут ответа от " + provider.label + " (модель слишком долго думает).";
      }
      String m = cur.getMessage();
      if (m == null || m.isBlank()) {
         m = cur.getClass().getSimpleName();
      }
      return "Ошибка " + provider.label + ": " + m;
   }

   private String callProvider(
      AiProvider provider, String endpoint, String apiKey, String model, String systemPrompt, List<JsonObject> msgs
   ) throws Exception {
      boolean isLocal = provider == AiProvider.LOCAL;
      boolean isOllamaNative = isLocal && endpoint.endsWith("/api/chat");
      boolean isOpenAiReasoning = provider == AiProvider.OPENAI
         && (model.startsWith("gpt-5") || model.startsWith("o1") || model.startsWith("o3") || model.startsWith("o4"));

      JsonObject body = new JsonObject();
      body.addProperty("model", model);
      if (!isOpenAiReasoning) {
         body.addProperty("temperature", 0.35);
      }

      HttpRequest.Builder rb = HttpRequest.newBuilder(URI.create(endpoint))
         .header("Content-Type", "application/json")
         .timeout(Duration.ofSeconds(isLocal ? 180 : 90));

      if (provider.anthropicFormat) {
         body.addProperty("max_tokens", 4096);
         body.addProperty("system", systemPrompt);
         JsonArray arr = new JsonArray();
         for (JsonObject m : msgs) arr.add(m);
         body.add("messages", arr);
         rb.header("x-api-key", apiKey);
         rb.header("anthropic-version", "2023-06-01");
      } else {
         JsonArray arr = new JsonArray();
         JsonObject sys = new JsonObject();
         sys.addProperty("role", "system");
         sys.addProperty("content", systemPrompt);
         arr.add(sys);
         for (JsonObject m : msgs) arr.add(m);
         body.add("messages", arr);
         if (isOllamaNative) {
            body.addProperty("stream", false);
         } else if (isOpenAiReasoning) {
            body.addProperty("max_completion_tokens", 4096);
         } else {
            body.addProperty("max_tokens", 4096);
         }
         if (apiKey != null && !apiKey.isBlank()) {
            rb.header("Authorization", "Bearer " + apiKey);
         }
         if (provider == AiProvider.OPENROUTER) {
            rb.header("HTTP-Referer", "https://github.com/esskimo4life-ctrl/NeverVisuals");
            rb.header("X-Title", "NeverVisuals Scripts Studio");
         }
      }

      rb.POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(body), StandardCharsets.UTF_8));
      HttpClient client = isLocal ? this.localHttp : this.http;
      HttpResponse<String> resp = client.send(rb.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
      if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
         throw new RuntimeException("HTTP " + resp.statusCode() + ": " + shorten(resp.body(), 220));
      }

      JsonObject json = JsonParser.parseString(resp.body()).getAsJsonObject();
      if (json.has("error") && !json.get("error").isJsonNull()) {
         var errEl = json.get("error");
         String errTxt = errEl.isJsonObject() && errEl.getAsJsonObject().has("message")
            ? errEl.getAsJsonObject().get("message").getAsString()
            : errEl.toString();
         throw new RuntimeException(shorten(errTxt, 220));
      }
      if (provider.anthropicFormat) {
         JsonArray content = json.getAsJsonArray("content");
         if (content != null && !content.isEmpty()) {
            return content.get(0).getAsJsonObject().get("text").getAsString();
         }
         return "";
      }
      // Native Ollama /api/chat format
      if (json.has("message") && json.get("message").isJsonObject()) {
         JsonObject msg = json.getAsJsonObject("message");
         if (msg.has("content") && !msg.get("content").isJsonNull()) {
            return msg.get("content").getAsString();
         }
      }
      // Standard OpenAI chat/completions format
      JsonArray choices = json.getAsJsonArray("choices");
      if (choices != null && !choices.isEmpty()) {
         JsonObject msg = choices.get(0).getAsJsonObject().getAsJsonObject("message");
         if (msg != null) {
            if (msg.has("content") && !msg.get("content").isJsonNull()) {
               String c = msg.get("content").getAsString();
               if (!c.isBlank()) return c;
            }
            // Fallback for reasoning models that put code or exhausted tokens in reasoning_content
            String rKey = msg.has("reasoning_content") ? "reasoning_content" : (msg.has("reasoning") ? "reasoning" : null);
            if (rKey != null && !msg.get(rKey).isJsonNull()) {
               String rc = msg.get(rKey).getAsString();
               if (CODE_FENCE.matcher(rc).find()) return rc;
               if (!rc.isBlank()) return "Модель израсходовала лимит токенов на размышления. Попробуй другую модель или упрости запрос.";
            }
         }
      }
      return "";
   }

   private static String buildSystemPrompt(String editingScriptFile) {
      StringBuilder sb = new StringBuilder();
      sb.append("Ты — встроенный ИИ-разработчик визуальных Lua-скриптов для Minecraft-клиента NeverVisuals 1.21.11.\n");
      sb.append("Отвечай кратко на русском. Когда просят создать или изменить скрипт, всегда возвращай ПОЛНЫЙ готовый код в одном блоке ```lua ... ```.\n");
      sb.append("Первая строка внутри блока кода должна быть: -- @file: short_latin_name.lua\n\n");
      sb.append(ScriptManager.API_DOCS);
      if (editingScriptFile != null && !editingScriptFile.isBlank()) {
         var existing = ScriptManager.getInstance().findScript(editingScriptFile);
         if (existing != null) {
            sb.append("\n\nТекущий код редактируемого скрипта (").append(existing.fileName).append("):\n```lua\n")
               .append(existing.sourceCode).append("\n```\n");
         }
      }
      return sb.toString();
   }

   private static String extractLuaCode(String reply) {
      Matcher m = CODE_FENCE.matcher(reply);
      if (m.find()) {
         return m.group(1).trim();
      }
      return null;
   }

   private static String stripCodeBlocks(String reply) {
      return CODE_FENCE.matcher(reply).replaceAll("").trim();
   }

   private static String guessFileName(String prompt) {
      String low = prompt.toLowerCase();
      if (low.contains("комбо") || low.contains("combo")) return "combo_custom.lua";
      if (low.contains("ореол") || low.contains("кольц") || low.contains("halo") || low.contains("ring")) return "target_ring.lua";
      if (low.contains("след") || low.contains("шлейф") || low.contains("trail")) return "trail_custom.lua";
      if (low.contains("сердеч") || low.contains("heart") || low.contains("хп")) return "hearts_custom.lua";
      if (low.contains("волн") || low.contains("wave") || low.contains("прыж")) return "wave_custom.lua";
      if (low.contains("луч") || low.contains("beam") || low.contains("друг")) return "beam_custom.lua";
      return "ai_script_" + (System.currentTimeMillis() % 1000) + ".lua";
   }

   private static String shorten(String s, int max) {
      if (s == null) return "";
      String clean = s.replace("\n", " ").replace("\r", " ").trim();
      return clean.length() > max ? clean.substring(0, max) + "..." : clean;
   }
}
