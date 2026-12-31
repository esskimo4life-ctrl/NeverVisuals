package dev.nevervisuals.implement.features.modules.client.scripts.mcp;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.implement.features.modules.client.scripts.ScriptInstance;
import dev.nevervisuals.implement.features.modules.client.scripts.ScriptManager;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Lightweight built-in MCP (Streamable HTTP JSON-RPC 2.0) server on 127.0.0.1
 * allowing Claude Code, Antigravity, Codex, Cursor, VS Code, or LM Studio
 * to write, hot-reload, inspect, and auto-fix Lua scripts directly inside NeverVisuals.
 */
public final class ScriptMcpServer {
   private static final Gson GSON = new Gson();
   private static final ScriptMcpServer INSTANCE = new ScriptMcpServer();

   private volatile HttpServer server;
   private volatile int port = 25590;
   private volatile boolean running = false;
   private volatile String connectedClient = "";
   private volatile long lastRequestMs = 0L;

   public static ScriptMcpServer getInstance() {
      return INSTANCE;
   }

   private ScriptMcpServer() {}

   public boolean isRunning() {
      return this.running;
   }

   public int getPort() {
      return this.port;
   }

   public String getUrl() {
      return "http://127.0.0.1:" + this.port + "/mcp";
   }

   public String getConnectedClient() {
      return this.connectedClient;
   }

   public boolean isClientRecentlyActive() {
      return !this.connectedClient.isEmpty() && (System.currentTimeMillis() - this.lastRequestMs) < 300_000L;
   }

   public synchronized boolean start() {
      if (this.running) return true;
      for (int p = 25590; p <= 25599; p++) {
         try {
            HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", p), 0);
            srv.createContext("/mcp", this::handleMcp);
            srv.setExecutor(null);
            srv.start();
            this.server = srv;
            this.port = p;
            this.running = true;
            LoggerUtil.info("[ScriptsMCP] Listening on " + getUrl());
            return true;
         } catch (Exception ignored) {
         }
      }
      LoggerUtil.error("[ScriptsMCP] Could not bind any port in 25590-25599");
      return false;
   }

   public synchronized void stop() {
      HttpServer s = this.server;
      this.server = null;
      this.running = false;
      this.connectedClient = "";
      if (s != null) {
         try {
            s.stop(0);
         } catch (Exception ignored) {
         }
      }
   }

   public String getConnectionCommand(String client) {
      String url = getUrl();
      return switch (client) {
         case "Claude Code" -> "claude mcp add --transport http nevervisuals " + url;
         case "Codex" -> "codex mcp add nevervisuals --url " + url;
         case "Antigravity" -> "{\"mcpServers\":{\"nevervisuals\":{\"serverUrl\":\"" + url + "\"}}}";
         case "Cursor" -> "{\"mcpServers\":{\"nevervisuals\":{\"url\":\"" + url + "\"}}}";
         case "VS Code" -> "{\"servers\":{\"nevervisuals\":{\"type\":\"http\",\"url\":\"" + url + "\"}}}";
         case "LM Studio" -> "{\"mcpServers\":{\"nevervisuals\":{\"url\":\"" + url + "\"}}}";
         default -> url;
      };
   }

   private void handleMcp(HttpExchange ex) {
      try {
         ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
         ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Accept, Mcp-Session-Id");
         ex.getResponseHeaders().set("Access-Control-Allow-Methods", "POST, GET, OPTIONS");
         if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
            ex.sendResponseHeaders(204, -1);
            return;
         }
         if ("GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 200, "{\"name\":\"NeverVisuals-Scripts\",\"status\":\"ok\"}");
            return;
         }

         String body;
         try (InputStream is = ex.getRequestBody()) {
            body = new String(is.readAllBytes(), StandardCharsets.UTF_8);
         }
         JsonObject req = JsonParser.parseString(body).getAsJsonObject();
         String method = req.has("method") ? req.get("method").getAsString() : "";
         JsonElement id = req.get("id");
         JsonObject params = req.has("params") && req.get("params").isJsonObject() ? req.getAsJsonObject("params") : new JsonObject();
         this.lastRequestMs = System.currentTimeMillis();

         if (method.startsWith("notifications/")) {
            ex.sendResponseHeaders(202, -1);
            return;
         }

         JsonObject result = switch (method) {
            case "initialize" -> handleInitialize(params);
            case "ping" -> new JsonObject();
            case "tools/list" -> buildToolsList();
            case "tools/call" -> handleToolCall(params);
            default -> null;
         };

         JsonObject resp = new JsonObject();
         resp.addProperty("jsonrpc", "2.0");
         if (id != null) resp.add("id", id);
         if (result != null) {
            resp.add("result", result);
         } else {
            JsonObject err = new JsonObject();
            err.addProperty("code", -32601);
            err.addProperty("message", "Method not found: " + method);
            resp.add("error", err);
         }
         sendJson(ex, 200, GSON.toJson(resp));
      } catch (Exception e) {
         try {
            sendJson(ex, 400, "{\"jsonrpc\":\"2.0\",\"error\":{\"code\":-32700,\"message\":\"" + e.getMessage() + "\"}}");
         } catch (Exception ignored) {
         }
      }
   }

   private JsonObject handleInitialize(JsonObject params) {
      if (params.has("clientInfo") && params.get("clientInfo").isJsonObject()) {
         JsonObject ci = params.getAsJsonObject("clientInfo");
         if (ci.has("name")) this.connectedClient = ci.get("name").getAsString();
      }
      if (this.connectedClient.isEmpty()) this.connectedClient = "MCP AI";

      JsonObject res = new JsonObject();
      res.addProperty("protocolVersion", "2024-11-05");
      JsonObject caps = new JsonObject();
      caps.add("tools", new JsonObject());
      res.add("capabilities", caps);
      JsonObject info = new JsonObject();
      info.addProperty("name", "NeverVisuals-Scripts");
      info.addProperty("version", "1.1.42");
      res.add("serverInfo", info);
      return res;
   }

   private JsonObject buildToolsList() {
      JsonArray tools = new JsonArray();
      tools.add(toolDef("get_api_docs", "Read the NeverVisuals Lua 5.2 scripting API reference", new JsonObject(), List.of()));
      tools.add(toolDef("list_scripts", "List all installed Lua scripts and their enabled/error state", new JsonObject(), List.of()));
      tools.add(toolDef("read_script", "Read the source code of a Lua script", propStr("name", "Script filename or id"), List.of("name")));
      JsonObject writeProps = new JsonObject();
      writeProps.add("name", schemaStr("Script filename (e.g. combo_shake.lua)"));
      writeProps.add("code", schemaStr("Complete Lua 5.2 source code"));
      tools.add(toolDef("write_script", "Save, hot-reload, and enable a Lua script in Minecraft; returns any compile/runtime error", writeProps, List.of("name", "code")));
      JsonObject toggleProps = new JsonObject();
      toggleProps.add("name", schemaStr("Script filename or id"));
      toggleProps.add("enabled", schemaBool("Enable or disable"));
      tools.add(toolDef("toggle_script", "Enable or disable an installed script", toggleProps, List.of("name", "enabled")));
      tools.add(toolDef("delete_script", "Delete a Lua script file", propStr("name", "Script filename or id"), List.of("name")));
      tools.add(toolDef("read_console", "Read recent Lua console logs and errors", new JsonObject(), List.of()));
      tools.add(toolDef("get_game_state", "Check player position, HP, target, and attack/jump counters", new JsonObject(), List.of()));

      JsonObject out = new JsonObject();
      out.add("tools", tools);
      return out;
   }

   private JsonObject handleToolCall(JsonObject params) {
      String tool = params.has("name") ? params.get("name").getAsString() : "";
      JsonObject args = params.has("arguments") && params.get("arguments").isJsonObject() ? params.getAsJsonObject("arguments") : new JsonObject();
      ScriptManager sm = ScriptManager.getInstance();

      boolean isError = false;
      String text;
      switch (tool) {
         case "get_api_docs" -> text = ScriptManager.API_DOCS;
         case "list_scripts" -> {
            StringBuilder sb = new StringBuilder();
            for (ScriptInstance s : sm.getScripts()) {
               sb.append(s.fileName).append(" | name=").append(s.name)
                  .append(" | enabled=").append(s.enabled)
                  .append(" | error=").append(s.lastError == null ? "none" : s.lastError)
                  .append('\n');
            }
            text = sb.isEmpty() ? "(no scripts installed)" : sb.toString();
         }
         case "read_script" -> {
            ScriptInstance s = sm.findScript(getStr(args, "name"));
            if (s == null) { isError = true; text = "Script not found."; }
            else text = s.sourceCode;
         }
         case "write_script" -> {
            String name = getStr(args, "name");
            String code = getStr(args, "code");
            ScriptManager.LoadResult res = sm.loadOrReloadOnClientThread(name, code, true);
            try { Thread.sleep(160L); } catch (InterruptedException ignored) {}
            String err = !res.ok() ? res.error() : (res.script() != null ? res.script().lastError : null);
            if (err != null && !err.isBlank()) {
               isError = true;
               text = "ERROR: " + err;
            } else {
               text = "OK: Loaded and enabled " + (res.script() != null ? res.script().fileName : name);
            }
         }
         case "toggle_script" -> {
            ScriptInstance s = sm.findScript(getStr(args, "name"));
            if (s == null) { isError = true; text = "Script not found."; }
            else {
               boolean en = args.has("enabled") && args.get("enabled").getAsBoolean();
               sm.setEnabled(s, en);
               text = s.fileName + " enabled=" + s.enabled;
            }
         }
         case "delete_script" -> {
            ScriptInstance s = sm.findScript(getStr(args, "name"));
            if (s == null) { isError = true; text = "Script not found."; }
            else {
               sm.deleteScript(s);
               text = "Deleted " + s.fileName;
            }
         }
         case "read_console" -> {
            List<String> logs = sm.getRecentLogs(60);
            text = logs.isEmpty() ? "(console empty)" : String.join("\n", logs);
         }
         case "get_game_state" -> text = sm.getGameStateSummary();
         default -> { isError = true; text = "Unknown tool: " + tool; }
      }

      JsonObject content = new JsonObject();
      content.addProperty("type", "text");
      content.addProperty("text", text);
      JsonArray arr = new JsonArray();
      arr.add(content);
      JsonObject out = new JsonObject();
      out.add("content", arr);
      out.addProperty("isError", isError);
      return out;
   }

   private static String getStr(JsonObject obj, String key) {
      return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsString() : "";
   }

   private static JsonObject schemaStr(String desc) {
      JsonObject o = new JsonObject();
      o.addProperty("type", "string");
      o.addProperty("description", desc);
      return o;
   }

   private static JsonObject schemaBool(String desc) {
      JsonObject o = new JsonObject();
      o.addProperty("type", "boolean");
      o.addProperty("description", desc);
      return o;
   }

   private static JsonObject propStr(String key, String desc) {
      JsonObject o = new JsonObject();
      o.add(key, schemaStr(desc));
      return o;
   }

   private static JsonObject toolDef(String name, String desc, JsonObject props, List<String> required) {
      JsonObject t = new JsonObject();
      t.addProperty("name", name);
      t.addProperty("description", desc);
      JsonObject schema = new JsonObject();
      schema.addProperty("type", "object");
      schema.add("properties", props);
      if (!required.isEmpty()) {
         JsonArray r = new JsonArray();
         for (String s : required) r.add(s);
         schema.add("required", r);
      }
      t.add("inputSchema", schema);
      return t;
   }

   private static void sendJson(HttpExchange ex, int status, String json) throws Exception {
      byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
      ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
      ex.sendResponseHeaders(status, bytes.length);
      try (OutputStream os = ex.getResponseBody()) {
         os.write(bytes);
      }
   }
}
