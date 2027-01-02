package dev.nevervisuals.implement.features.modules.client.scripts;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.nevervisuals.api.event.events.entity.EntityDamageEvent;
import dev.nevervisuals.api.event.events.entity.EntityDeathEvent;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.event.events.player.EventAttack;
import dev.nevervisuals.api.event.events.player.JumpEvent;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.repository.friend.FriendUtils;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.lib.ZeroArgFunction;

/**
 * Central manager for sandboxed Lua scripts, state persistence, event dispatch,
 * global console buffer, and API reference docs shared by MCP & AI Chat.
 */
public final class ScriptManager {
   public record LoadResult(boolean ok, String error, ScriptInstance script) {}

   public static final String API_DOCS = """
      NeverVisuals Lua 5.2 Scripting API (sandboxed, no io/os/require/debug):
      
      1. Module declaration:
         local m = module({ name = "Название", description = "Описание", author = "AI" })
         local speed = m:slider("Скорость", 1.5, 0.1, 5.0, 0.1, "x")   -- call speed() to read
         local enabled = m:toggle("Огонь", true)                         -- call enabled() to read
         local col = m:color("Цвет", "#A855F7")                          -- call col() to read ARGB int
         local mode = m:mode("Стиль", {"Неон", "Огонь"}, "Неон")         -- call mode() to read string
      
      2. Springs & helpers:
         local s = spring(0, 3.0, 0.7) -- initial, stiffness, damping; updated automatically every frame!
         s:push(12)  s:target(1)  s:set(0)  s:get()  s()  s.value  s.target
         clock() -- seconds since start
         clamp(x, lo, hi)  lerp(a, b, t)  hsv(h01, s01, v01, a01)  rgba(r, g, b, a01)  hex("#RRGGBB")
         theme_color([alpha01])  notify("текст")  chat("текст")  print(...)
      
      3. Events (m:on(name, fn)):
         "enable", "disable", "tick"
         "attack"(targetName, isCrit)
         "damage"(isSelf, entityId)
         "death"(entityName, isPlayer)
         "jump"()
         "land"(fallDistance)
         "render2d"(g, dt, screenW, screenH)
         "render3d"(r3d, dt, partialTick)
      
      4. HUD Widget:
         m:widget({ name = "Имя", width = 140, height = 70, anchor = "center", x = 0, y = -110,
           draw = function(g, w, h, dt) ... end
         })
         anchors: "center","top","bottom","left","right","top_left","top_right","bottom_left","bottom_right"
      
      5. 2D graphics (g, local coords inside widget):
         g:rect(x, y, w, h, color, [radius])
         g:rect_outline(x, y, w, h, color, [radius], [thickness])
         g:gradient_rect(x, y, w, h, c1, c2, c3, c4, [radius])
         g:glow(x, y, w, h, color, [radius], [softness])
         g:circle(cx, cy, r, color)
         g:line(x1, y1, x2, y2, color, [thickness])
         g:text(str, x, y, color, [size], [bold])
         g:text_center(str, cx, y, color, [size], [bold])
         g:text_width(str, [size], [bold])
         g:progress_bar(x, y, w, h, progress01, bgCol, fgCol, [radius])
         g:heart(x, y, size, fillCol, emptyCol, [fraction01])
         g:flame(cx, cy, radius, intensity, [outerCol], [coreCol])
         g:theme_color([alpha01])
      
      6. 3D world-space graphics (r3d):
         r3d:line(x1, y1, z1, x2, y2, z2, color, [width], [depth])
         r3d:box(minX, minY, minZ, maxX, maxY, maxZ, color, [width], [fill], [depth])
         r3d:quad(x1,y1,z1, x2,y2,z2, x3,y3,z3, x4,y4,z4, color, [depth])
         r3d:ring(cx, cy, cz, radius, [segments], [color], [width], [depth])
         r3d:ring_tilted(cx, cy, cz, radius, pitchDeg, yawDeg, [segments], [color], [width], [depth])
         r3d:beam(x, y, z, height, radius, colorBottom, colorTop, [depth])
         r3d:spark(x, y, z, size, color, [depth])
         r3d:star(x, y, z, size, color, [depth])
      
      7. Read-only world state:
         player.exists() player.name() player.x() player.y() player.z()
         player.hp() player.max_hp() player.armor() player.speed() player.on_ground() player.sprinting()
         target.exists() target.name() target.x() target.y() target.z() target.hp() target.max_hp() target.height()
         world.time() world.friends() -> array of { name, x, y, z }
      
      IMPORTANT: Always write complete, self-contained Lua 5.2 code (no `goto`, no external libs).
      Start your code block with: -- @file: short_latin_name.lua
      """;

   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final ScriptManager INSTANCE = new ScriptManager();

   private final long startNanos = System.nanoTime();
   private long lastFrameNanos = System.nanoTime();
   private final ScriptGraphics2D gfx2d = new ScriptGraphics2D();
   private final ScriptGraphics3D gfx3d = new ScriptGraphics3D();
   private final List<ScriptInstance> scripts = new CopyOnWriteArrayList<>();
   private final Deque<String> globalLogs = new ArrayDeque<>();

   private LuaTable playerApi;
   private LuaTable targetApi;
   private LuaTable worldApi;

   private LivingEntity lastTarget;
   private long lastTargetMs;
   private boolean prevOnGround = true;
   private double maxFallDist = 0.0;
   private long attackCount = 0;
   private long jumpCount = 0;
   private boolean initialized = false;

   public static ScriptManager getInstance() {
      return INSTANCE;
   }

   private ScriptManager() {}

   public double getClockSeconds() {
      return (System.nanoTime() - this.startNanos) * 1.0E-9;
   }

   public File scriptsDir() {
      Minecraft mc = Minecraft.getInstance();
      File base = mc != null && mc.gameDirectory != null ? mc.gameDirectory : new File(".");
      File dir = new File(new File(base, "NeverVisuals"), "scripts");
      if (!dir.exists()) {
         dir.mkdirs();
      }
      return dir;
   }

   private File stateFile() {
      return new File(scriptsDir(), "state.json");
   }

   public List<ScriptInstance> getScripts() {
      return this.scripts;
   }

   public ScriptInstance findScript(String idOrFile) {
      if (idOrFile == null) return null;
      String needle = idOrFile.trim();
      for (ScriptInstance s : this.scripts) {
         if (s.id.equalsIgnoreCase(needle) || s.fileName.equalsIgnoreCase(needle) || s.name.equalsIgnoreCase(needle)) {
            return s;
         }
      }
      return null;
   }

   public synchronized void init() {
      if (this.initialized) return;
      this.initialized = true;
      buildReadOnlyApis();
      scriptsDir();
      reloadAll();
   }

   public void appendGlobalLog(String line) {
      synchronized (this.globalLogs) {
         this.globalLogs.addLast(line);
         while (this.globalLogs.size() > 200) {
            this.globalLogs.removeFirst();
         }
      }
   }

   public List<String> getRecentLogs(int limit) {
      synchronized (this.globalLogs) {
         List<String> all = new ArrayList<>(this.globalLogs);
         if (all.size() <= limit) return all;
         return all.subList(all.size() - limit, all.size());
      }
   }

   public void reloadAll() {
      JsonObject state = loadStateJson();
      this.scripts.clear();
      File dir = scriptsDir();
      File[] files = dir.listFiles((d, name) -> name.toLowerCase(Locale.ROOT).endsWith(".lua"));
      if (files == null || files.length == 0) {
         ScriptBridgeModule.syncAll();
         return;
      }
      java.util.Arrays.sort(files, Comparator.comparing(File::getName));
      for (File f : files) {
         try {
            String code = Files.readString(f.toPath(), StandardCharsets.UTF_8);
            String id = stripExtension(f.getName());
            JsonObject saved = state.has(id) && state.get(id).isJsonObject() ? state.getAsJsonObject(id) : null;
            JsonObject savedSettings = saved != null && saved.has("settings") && saved.get("settings").isJsonObject()
               ? saved.getAsJsonObject("settings") : null;
            ScriptInstance inst = new ScriptInstance(id, f.getName(), code);
            inst.compile(savedSettings);
            if (saved != null) {
               if (saved.has("bind")) inst.bindKey = saved.get("bind").getAsInt();
               if (saved.has("enabled") && saved.get("enabled").getAsBoolean() && inst.lastError == null) {
                  inst.enabled = true;
                  inst.fireEvent("enable");
               }
            }
            this.scripts.add(inst);
         } catch (Exception e) {
            LoggerUtil.error("[Scripts] Failed loading " + f.getName(), e);
         }
      }
      ScriptBridgeModule.syncAll();
   }

   public LoadResult loadOrReloadScript(String rawFileName, String code, boolean enableAfter) {
      String fileName = sanitizeFileName(rawFileName);
      String id = stripExtension(fileName);
      try {
         File f = new File(scriptsDir(), fileName);
         Files.writeString(f.toPath(), code != null ? code : "", StandardCharsets.UTF_8);
      } catch (Exception e) {
         return new LoadResult(false, "Ошибка записи файла: " + e.getMessage(), null);
      }

      JsonObject state = loadStateJson();
      JsonObject saved = state.has(id) && state.get(id).isJsonObject() ? state.getAsJsonObject(id) : null;
      JsonObject savedSettings = saved != null && saved.has("settings") && saved.get("settings").isJsonObject()
         ? saved.getAsJsonObject("settings") : null;

      ScriptInstance existing = findScript(fileName);
      if (existing != null && existing.enabled) {
         existing.fireEvent("disable");
      }

      ScriptInstance inst = new ScriptInstance(id, fileName, code);
      if (existing != null) {
         inst.bindKey = existing.bindKey;
         inst.expanded = existing.expanded;
      } else if (saved != null && saved.has("bind")) {
         inst.bindKey = saved.get("bind").getAsInt();
      }

      String err = inst.compile(savedSettings);
      if (existing != null) {
         int idx = this.scripts.indexOf(existing);
         if (idx >= 0) this.scripts.set(idx, inst);
         else this.scripts.add(inst);
      } else {
         this.scripts.add(inst);
      }

      if (err == null && (enableAfter || (existing != null && existing.enabled))) {
         inst.enabled = true;
         inst.fireEvent("enable");
      }
      saveStateJson();
      ScriptBridgeModule.syncAll();
      return new LoadResult(err == null && inst.lastError == null, inst.lastError, inst);
   }

   public LoadResult loadOrReloadOnClientThread(String fileName, String code, boolean enableAfter) {
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.isSameThread()) {
         return loadOrReloadScript(fileName, code, enableAfter);
      }
      CompletableFuture<LoadResult> fut = new CompletableFuture<>();
      mc.execute(() -> {
         try {
            fut.complete(loadOrReloadScript(fileName, code, enableAfter));
         } catch (Throwable t) {
            fut.complete(new LoadResult(false, t.getMessage(), null));
         }
      });
      try {
         return fut.get(6, TimeUnit.SECONDS);
      } catch (Exception e) {
         return new LoadResult(false, "Таймаут перезагрузки скрипта", null);
      }
   }

   public void installPreset(ScriptPresets.Preset preset, boolean enable) {
      if (preset == null) return;
      loadOrReloadScript(preset.fileName(), preset.code(), enable);
   }

   public void setEnabled(ScriptInstance s, boolean enabled) {
      if (s == null || s.enabled == enabled) return;
      if (enabled) {
         s.consecutiveErrors = 0;
         s.enabled = true;
         s.fireEvent("enable");
      } else {
         s.fireEvent("disable");
         s.enabled = false;
      }
      saveStateJson();
      ScriptBridgeModule.syncAll();
   }

   public boolean deleteScript(ScriptInstance s) {
      if (s == null) return false;
      if (s.enabled) {
         s.fireEvent("disable");
         s.enabled = false;
      }
      this.scripts.remove(s);
      File f = new File(scriptsDir(), s.fileName);
      boolean deleted = !f.exists() || f.delete();
      saveStateJson();
      ScriptBridgeModule.syncAll();
      return deleted;
   }

   public void saveStateJson() {
      try {
         JsonObject root = new JsonObject();
         for (ScriptInstance s : this.scripts) {
            JsonObject obj = new JsonObject();
            obj.addProperty("enabled", s.enabled);
            obj.addProperty("bind", s.bindKey);
            obj.add("settings", s.serializeSettings());
            root.add(s.id, obj);
         }
         Files.writeString(stateFile().toPath(), GSON.toJson(root), StandardCharsets.UTF_8);
      } catch (Exception e) {
         LoggerUtil.error("[Scripts] Failed saving state.json", e);
      }
   }

   private JsonObject loadStateJson() {
      File f = stateFile();
      if (!f.exists()) return new JsonObject();
      try {
         String raw = Files.readString(f.toPath(), StandardCharsets.UTF_8);
         return JsonParser.parseString(raw).getAsJsonObject();
      } catch (Exception e) {
         return new JsonObject();
      }
   }

   // ---- Event Dispatch ----

   public void onTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.player != null) {
         boolean onGround = mc.player.onGround();
         if (!onGround) {
            this.maxFallDist = Math.max(this.maxFallDist, mc.player.fallDistance);
         } else if (!this.prevOnGround) {
            double fall = this.maxFallDist;
            this.maxFallDist = 0.0;
            for (ScriptInstance s : this.scripts) {
               if (s.enabled) s.fireEvent("land", LuaValue.valueOf(fall));
            }
         }
         this.prevOnGround = onGround;

         if (this.lastTarget != null && (!this.lastTarget.isAlive() || System.currentTimeMillis() - this.lastTargetMs > 6500L)) {
            this.lastTarget = null;
         }
      }
      if (ScriptBridgeModule.pushAllSettingsToScripts()) {
         saveStateJson();
      }
      for (ScriptInstance s : this.scripts) {
         if (s.enabled) s.fireEvent("tick");
      }
   }

   public void onAttack(EventAttack event) {
      Minecraft mc = Minecraft.getInstance();
      Entity t = event.getTarget();
      if (t instanceof LivingEntity le) {
         this.lastTarget = le;
         this.lastTargetMs = System.currentTimeMillis();
      }
      boolean isCrit = mc != null && mc.player != null
         && mc.player.fallDistance > 0.0F
         && !mc.player.onGround()
         && !mc.player.hasEffect(MobEffects.BLINDNESS)
         && !mc.player.isInWater();
      this.attackCount++;
      String tName = t != null ? t.getName().getString() : "";
      for (ScriptInstance s : this.scripts) {
         if (s.enabled) s.fireEvent("attack", LuaValue.valueOf(tName), LuaValue.valueOf(isCrit));
      }
   }

   public void onDamage(EntityDamageEvent event) {
      Minecraft mc = Minecraft.getInstance();
      boolean isSelf = mc != null && mc.player != null && event.entityId() == mc.player.getId();
      for (ScriptInstance s : this.scripts) {
         if (s.enabled) s.fireEvent("damage", LuaValue.valueOf(isSelf), LuaValue.valueOf(event.entityId()));
      }
   }

   public void onDeath(EntityDeathEvent event) {
      LivingEntity le = event.entity();
      String name = le != null ? le.getName().getString() : "";
      boolean isPlayer = le instanceof Player;
      for (ScriptInstance s : this.scripts) {
         if (s.enabled) s.fireEvent("death", LuaValue.valueOf(name), LuaValue.valueOf(isPlayer));
      }
   }

   public void onJump(JumpEvent event) {
      this.jumpCount++;
      for (ScriptInstance s : this.scripts) {
         if (s.enabled) s.fireEvent("jump");
      }
   }

   public void onKey(KeyEvent event) {
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.screen != null) return;
      for (ScriptInstance s : this.scripts) {
         if (s.bindKey > 0 && event.isKeyDown(s.bindKey)) {
            setEnabled(s, !s.enabled);
         }
      }
   }

   public void onDraw2D(DrawEvent event) {
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.player == null || mc.options.hideGui) return;
      long now = System.nanoTime();
      double dt = Math.max(0.001, Math.min(0.05, (now - this.lastFrameNanos) * 1.0E-9));
      this.lastFrameNanos = now;

      float sw = mc.getWindow().getGuiScaledWidth();
      float sh = mc.getWindow().getGuiScaledHeight();
      Object matrix = event.getDrawContext().pose();

      for (ScriptInstance s : this.scripts) {
         if (!s.enabled) continue;
         s.updateSprings(dt);
         s.drawWidgets(this.gfx2d, matrix, sw, sh, dt);
         LuaTable g = this.gfx2d.bind(matrix, 0.0F, 0.0F);
         s.fireEvent("render2d", g, LuaValue.valueOf(dt), LuaValue.valueOf(sw), LuaValue.valueOf(sh));
      }
   }

   public void onWorldRender(WorldRenderEvent event) {
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.level == null || mc.player == null) return;
      double dt = Math.max(0.001, Math.min(0.05, event.getPartialTicks() * 0.05));
      for (ScriptInstance s : this.scripts) {
         if (!s.enabled) continue;
         s.fireEvent("render3d", this.gfx3d.table(), LuaValue.valueOf(dt), LuaValue.valueOf(event.getPartialTicks()));
      }
   }

   public String getGameStateSummary() {
      Minecraft mc = Minecraft.getInstance();
      StringBuilder sb = new StringBuilder();
      sb.append("scripts_loaded=").append(this.scripts.size()).append('\n');
      sb.append("scripts_enabled=").append(this.scripts.stream().filter(s -> s.enabled).count()).append('\n');
      sb.append("attacks_total=").append(this.attackCount).append('\n');
      sb.append("jumps_total=").append(this.jumpCount).append('\n');
      if (mc != null && mc.player != null) {
         sb.append("player=").append(mc.player.getName().getString())
            .append(" hp=").append(String.format(Locale.ROOT, "%.1f/%.1f", mc.player.getHealth(), mc.player.getMaxHealth()))
            .append(" pos=").append(String.format(Locale.ROOT, "%.1f,%.1f,%.1f", mc.player.getX(), mc.player.getY(), mc.player.getZ()))
            .append('\n');
      } else {
         sb.append("in_world=false\n");
      }
      LivingEntity t = resolveTarget();
      if (t != null) {
         sb.append("target=").append(t.getName().getString())
            .append(" hp=").append(String.format(Locale.ROOT, "%.1f", t.getHealth())).append('\n');
      }
      return sb.toString();
   }

   // ---- Read-only Lua world tables ----

   LuaTable playerTable() {
      if (this.playerApi == null) buildReadOnlyApis();
      return this.playerApi;
   }

   LuaTable targetTable() {
      if (this.targetApi == null) buildReadOnlyApis();
      return this.targetApi;
   }

   LuaTable worldTable() {
      if (this.worldApi == null) buildReadOnlyApis();
      return this.worldApi;
   }

   private LivingEntity resolveTarget() {
      if (this.lastTarget != null && this.lastTarget.isAlive()) {
         return this.lastTarget;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.crosshairPickEntity instanceof LivingEntity le && le.isAlive()) {
         return le;
      }
      return null;
   }

   private void buildReadOnlyApis() {
      this.playerApi = new LuaTable();
      this.playerApi.set("exists", new ZeroArgFunction() {
         @Override public LuaValue call() {
            Minecraft mc = Minecraft.getInstance();
            return LuaValue.valueOf(mc != null && mc.player != null);
         }
      });
      this.playerApi.set("name", new ZeroArgFunction() {
         @Override public LuaValue call() {
            Minecraft mc = Minecraft.getInstance();
            return LuaValue.valueOf(mc != null && mc.player != null ? mc.player.getName().getString() : "");
         }
      });
      this.playerApi.set("x", new ZeroArgFunction() {
         @Override public LuaValue call() {
            Minecraft mc = Minecraft.getInstance();
            return LuaValue.valueOf(mc != null && mc.player != null ? mc.player.getX() : 0.0);
         }
      });
      this.playerApi.set("y", new ZeroArgFunction() {
         @Override public LuaValue call() {
            Minecraft mc = Minecraft.getInstance();
            return LuaValue.valueOf(mc != null && mc.player != null ? mc.player.getY() : 0.0);
         }
      });
      this.playerApi.set("z", new ZeroArgFunction() {
         @Override public LuaValue call() {
            Minecraft mc = Minecraft.getInstance();
            return LuaValue.valueOf(mc != null && mc.player != null ? mc.player.getZ() : 0.0);
         }
      });
      this.playerApi.set("hp", new ZeroArgFunction() {
         @Override public LuaValue call() {
            Minecraft mc = Minecraft.getInstance();
            return LuaValue.valueOf(mc != null && mc.player != null ? mc.player.getHealth() : 0.0);
         }
      });
      this.playerApi.set("max_hp", new ZeroArgFunction() {
         @Override public LuaValue call() {
            Minecraft mc = Minecraft.getInstance();
            return LuaValue.valueOf(mc != null && mc.player != null ? mc.player.getMaxHealth() : 20.0);
         }
      });
      this.playerApi.set("armor", new ZeroArgFunction() {
         @Override public LuaValue call() {
            Minecraft mc = Minecraft.getInstance();
            return LuaValue.valueOf(mc != null && mc.player != null ? mc.player.getArmorValue() : 0);
         }
      });
      this.playerApi.set("speed", new ZeroArgFunction() {
         @Override public LuaValue call() {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.player == null) return LuaValue.valueOf(0.0);
            double dx = mc.player.getX() - mc.player.xo;
            double dz = mc.player.getZ() - mc.player.zo;
            return LuaValue.valueOf(Math.hypot(dx, dz) * 20.0);
         }
      });
      this.playerApi.set("on_ground", new ZeroArgFunction() {
         @Override public LuaValue call() {
            Minecraft mc = Minecraft.getInstance();
            return LuaValue.valueOf(mc != null && mc.player != null && mc.player.onGround());
         }
      });
      this.playerApi.set("sprinting", new ZeroArgFunction() {
         @Override public LuaValue call() {
            Minecraft mc = Minecraft.getInstance();
            return LuaValue.valueOf(mc != null && mc.player != null && mc.player.isSprinting());
         }
      });

      this.targetApi = new LuaTable();
      this.targetApi.set("exists", new ZeroArgFunction() {
         @Override public LuaValue call() { return LuaValue.valueOf(resolveTarget() != null); }
      });
      this.targetApi.set("name", new ZeroArgFunction() {
         @Override public LuaValue call() {
            LivingEntity t = resolveTarget();
            return LuaValue.valueOf(t != null ? t.getName().getString() : "");
         }
      });
      this.targetApi.set("x", new ZeroArgFunction() {
         @Override public LuaValue call() {
            LivingEntity t = resolveTarget();
            return LuaValue.valueOf(t != null ? t.getX() : 0.0);
         }
      });
      this.targetApi.set("y", new ZeroArgFunction() {
         @Override public LuaValue call() {
            LivingEntity t = resolveTarget();
            return LuaValue.valueOf(t != null ? t.getY() : 0.0);
         }
      });
      this.targetApi.set("z", new ZeroArgFunction() {
         @Override public LuaValue call() {
            LivingEntity t = resolveTarget();
            return LuaValue.valueOf(t != null ? t.getZ() : 0.0);
         }
      });
      this.targetApi.set("hp", new ZeroArgFunction() {
         @Override public LuaValue call() {
            LivingEntity t = resolveTarget();
            return LuaValue.valueOf(t != null ? t.getHealth() : 0.0);
         }
      });
      this.targetApi.set("max_hp", new ZeroArgFunction() {
         @Override public LuaValue call() {
            LivingEntity t = resolveTarget();
            return LuaValue.valueOf(t != null ? t.getMaxHealth() : 20.0);
         }
      });
      this.targetApi.set("height", new ZeroArgFunction() {
         @Override public LuaValue call() {
            LivingEntity t = resolveTarget();
            return LuaValue.valueOf(t != null ? t.getBbHeight() : 1.8);
         }
      });

      this.worldApi = new LuaTable();
      this.worldApi.set("time", new ZeroArgFunction() {
         @Override public LuaValue call() {
            Minecraft mc = Minecraft.getInstance();
            return LuaValue.valueOf(mc != null && mc.level != null ? mc.level.getDayTime() : 0);
         }
      });
      this.worldApi.set("friends", new ZeroArgFunction() {
         @Override public LuaValue call() {
            LuaTable arr = new LuaTable();
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.level == null || mc.player == null) return arr;
            int idx = 1;
            for (Player p : mc.level.players()) {
               if (p == mc.player || !p.isAlive() || !FriendUtils.isFriend(p)) continue;
               LuaTable row = new LuaTable();
               row.set("name", LuaValue.valueOf(p.getName().getString()));
               row.set("x", LuaValue.valueOf(p.getX()));
               row.set("y", LuaValue.valueOf(p.getY()));
               row.set("z", LuaValue.valueOf(p.getZ()));
               arr.set(idx++, row);
            }
            return arr;
         }
      });
   }

   public static String sanitizeFileName(String raw) {
      String s = raw == null ? "script.lua" : raw.trim().toLowerCase(Locale.ROOT);
      s = s.replaceAll("[^a-z0-9_.-]", "_");
      if (s.isBlank() || s.equals(".lua")) s = "custom_script.lua";
      if (!s.endsWith(".lua")) s = s + ".lua";
      return s;
   }

   private static String stripExtension(String fileName) {
      int dot = fileName.lastIndexOf('.');
      return dot > 0 ? fileName.substring(0, dot) : fileName;
   }
}
