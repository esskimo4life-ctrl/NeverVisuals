package dev.nevervisuals.implement.features.modules.client.scripts;

import com.google.gson.JsonObject;
import dev.nevervisuals.api.notification.NotificationService;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.luaj.vm2.Globals;
import org.luaj.vm2.LoadState;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaFunction;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;
import org.luaj.vm2.compiler.LuaC;
import org.luaj.vm2.lib.Bit32Lib;
import org.luaj.vm2.lib.DebugLib;
import org.luaj.vm2.lib.OneArgFunction;
import org.luaj.vm2.lib.StringLib;
import org.luaj.vm2.lib.TableLib;
import org.luaj.vm2.lib.TwoArgFunction;
import org.luaj.vm2.lib.VarArgFunction;
import org.luaj.vm2.lib.ZeroArgFunction;
import org.luaj.vm2.lib.jse.JseBaseLib;
import org.luaj.vm2.lib.jse.JseMathLib;

/**
 * One loaded Lua script with isolated sandboxed Globals, instruction limit guard,
 * dynamic settings, widgets, springs, event listeners, and console ring buffer.
 */
public final class ScriptInstance {
   private static final int INSTRUCTION_LIMIT = 250_000;
   private static final int MAX_LOGS = 60;
   private static final int MAX_CONSECUTIVE_ERRORS = 4;

   public final String id;
   public final String fileName;
   public String sourceCode;
   public String name;
   public String description = "";
   public String author = "Custom";
   public boolean enabled = false;
   public boolean expanded = false;
   public int bindKey = -1;
   public String lastError = null;
   public int consecutiveErrors = 0;

   public final List<ScriptSetting> settings = new ArrayList<>();
   public final List<ScriptWidget> widgets = new ArrayList<>();
   public final List<ScriptSpring> springs = new ArrayList<>();
   public final Map<String, List<LuaFunction>> listeners = new HashMap<>();
   public final Deque<String> logs = new ArrayDeque<>();

   private GuardedDebugLib guard;
   private Globals globals;
   private boolean compiled = false;

   private static final class GuardedDebugLib extends DebugLib {
      private final int limit;
      private int count;

      GuardedDebugLib(int limit) {
         this.limit = limit;
      }

      void reset() {
         this.count = 0;
      }

      @Override
      public void onInstruction(int pc, Varargs v, int top) {
         if (++this.count > this.limit) {
            throw new LuaError("Превышен лимит инструкций (защита от зависания)");
         }
         super.onInstruction(pc, v, top);
      }
   }

   public ScriptInstance(String id, String fileName, String sourceCode) {
      this.id = id;
      this.fileName = fileName;
      this.sourceCode = sourceCode != null ? sourceCode : "";
      this.name = id;
   }

   public void log(String msg) {
      if (msg == null) return;
      String line = "[" + this.id + "] " + msg;
      synchronized (this.logs) {
         this.logs.addLast(msg);
         while (this.logs.size() > MAX_LOGS) {
            this.logs.removeFirst();
         }
      }
      ScriptManager.getInstance().appendGlobalLog(line);
   }

   public String compile(JsonObject savedSettings) {
      this.settings.clear();
      this.widgets.clear();
      this.springs.clear();
      this.listeners.clear();
      this.lastError = null;
      this.consecutiveErrors = 0;
      this.compiled = false;

      try {
         Globals g = new Globals();
         g.load(new JseBaseLib());
         g.load(new Bit32Lib());
         g.load(new TableLib());
         g.load(new StringLib());
         g.load(new JseMathLib());
         this.guard = new GuardedDebugLib(INSTRUCTION_LIMIT);
         g.load(this.guard);
         LoadState.install(g);
         LuaC.install(g);

         // Remove filesystem / reflection / debug escapes
         g.set("dofile", LuaValue.NIL);
         g.set("loadfile", LuaValue.NIL);
         g.set("require", LuaValue.NIL);
         g.set("debug", LuaValue.NIL);
         g.set("os", LuaValue.NIL);
         g.set("io", LuaValue.NIL);
         g.set("package", LuaValue.NIL);
         g.set("luajava", LuaValue.NIL);

         installSandboxApi(g, savedSettings);
         this.globals = g;

         this.guard.reset();
         LuaValue chunk = g.load(this.sourceCode, this.fileName);
         chunk.call();
         this.compiled = true;
         return null;
      } catch (Throwable t) {
         this.lastError = cleanError(t);
         this.log("ERROR: " + this.lastError);
         return this.lastError;
      }
   }

   public void fireEvent(String eventName, LuaValue... args) {
      if (!this.compiled || !this.enabled || this.globals == null) return;
      List<LuaFunction> fns = this.listeners.get(eventName);
      if (fns == null || fns.isEmpty()) return;
      for (int i = 0; i < fns.size(); i++) {
         invokeSafe(fns.get(i), eventName, args);
         if (!this.enabled) break;
      }
   }

   public void updateSprings(double dt) {
      if (!this.enabled) return;
      for (int i = 0; i < this.springs.size(); i++) {
         this.springs.get(i).update(dt);
      }
   }

   public void drawWidgets(ScriptGraphics2D gfx, Object matrix, float screenW, float screenH, double dt) {
      if (!this.compiled || !this.enabled || this.widgets.isEmpty()) return;
      for (int i = 0; i < this.widgets.size(); i++) {
         ScriptWidget w = this.widgets.get(i);
         if (w.drawFn == null) continue;
         float ox = w.resolveX(screenW);
         float oy = w.resolveY(screenH);
         LuaTable g = gfx.bind(matrix, ox, oy);
         invokeSafe(w.drawFn, "widget:" + w.name, g, LuaValue.valueOf(w.width), LuaValue.valueOf(w.height), LuaValue.valueOf(dt));
         if (!this.enabled) break;
      }
   }

   private void invokeSafe(LuaFunction fn, String ctx, LuaValue... args) {
      try {
         this.guard.reset();
         switch (args.length) {
            case 0 -> fn.call();
            case 1 -> fn.call(args[0]);
            case 2 -> fn.call(args[0], args[1]);
            case 3 -> fn.call(args[0], args[1], args[2]);
            default -> fn.invoke(LuaValue.varargsOf(args));
         }
         this.consecutiveErrors = 0;
      } catch (Throwable t) {
         this.lastError = ctx + ": " + cleanError(t);
         this.log("ERROR " + this.lastError);
         this.consecutiveErrors++;
         if (this.consecutiveErrors >= MAX_CONSECUTIVE_ERRORS) {
            this.enabled = false;
            this.log("Скрипт отключён из-за повторяющихся ошибок.");
         }
      }
   }

   private void installSandboxApi(Globals g, JsonObject savedSettings) {
      // print(...)
      g.set("print", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            StringBuilder sb = new StringBuilder();
            for (int i = 1; i <= args.narg(); i++) {
               if (i > 1) sb.append(' ');
               sb.append(args.arg(i).tojstring());
            }
            ScriptInstance.this.log(sb.toString());
            return LuaValue.NIL;
         }
      });

      // module(def)
      g.set("module", new OneArgFunction() {
         @Override
         public LuaValue call(LuaValue defVal) {
            if (defVal.istable()) {
               LuaTable def = defVal.checktable();
               LuaValue n = def.get("name");
               LuaValue d = def.get("description");
               LuaValue a = def.get("author");
               if (n.isstring() && !n.tojstring().isBlank()) ScriptInstance.this.name = n.tojstring();
               if (d.isstring()) ScriptInstance.this.description = d.tojstring();
               if (a.isstring()) ScriptInstance.this.author = a.tojstring();
            } else if (defVal.isstring() && !defVal.tojstring().isBlank()) {
               ScriptInstance.this.name = defVal.tojstring();
            }
            return buildModuleHandle(savedSettings);
         }
      });

      // spring(initial, stiffness, damping)
      g.set("spring", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            double init = args.optdouble(1, 0.0);
            double stiff = args.optdouble(2, 2.0);
            double damp = args.optdouble(3, 0.7);
            ScriptSpring s = new ScriptSpring(init, stiff, damp);
            ScriptInstance.this.springs.add(s);
            return s.toLua();
         }
      });

      // Time & math helpers
      g.set("clock", new ZeroArgFunction() {
         @Override
         public LuaValue call() {
            return LuaValue.valueOf(ScriptManager.getInstance().getClockSeconds());
         }
      });
      g.set("clamp", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            double x = args.checkdouble(1);
            double lo = args.checkdouble(2);
            double hi = args.checkdouble(3);
            return LuaValue.valueOf(Math.max(lo, Math.min(hi, x)));
         }
      });
      g.set("lerp", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            LuaValue a = args.arg(1);
            LuaValue b = args.arg(2);
            double t = Math.max(0.0, Math.min(1.0, args.checkdouble(3)));
            if (a.isinttype() && b.isinttype() && (Math.abs(a.tolong()) > 0xFFFF || Math.abs(b.tolong()) > 0xFFFF)) {
               int ca = (int) a.tolong();
               int cb = (int) b.tolong();
               return LuaValue.valueOf(UiPalette.lerp(ca, cb, (float) t));
            }
            return LuaValue.valueOf(a.checkdouble() + (b.checkdouble() - a.checkdouble()) * t);
         }
      });
      g.set("hsv", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            float h = (float) args.checkdouble(1);
            float s = (float) Math.max(0.0, Math.min(1.0, args.optdouble(2, 1.0)));
            float v = (float) Math.max(0.0, Math.min(1.0, args.optdouble(3, 1.0)));
            float a = (float) Math.max(0.0, Math.min(1.0, args.optdouble(4, 1.0)));
            int rgb = hsvToRgb(h, s, v);
            return LuaValue.valueOf((Math.round(a * 255.0F) << 24) | rgb);
         }
      });
      g.set("rgba", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            int r = clampByte(args.checkint(1));
            int gr = clampByte(args.checkint(2));
            int b = clampByte(args.checkint(3));
            double aVal = args.optdouble(4, 1.0);
            int a = aVal <= 1.0 ? clampByte((int) Math.round(aVal * 255.0)) : clampByte((int) Math.round(aVal));
            return LuaValue.valueOf((a << 24) | (r << 16) | (gr << 8) | b);
         }
      });
      g.set("hex", new OneArgFunction() {
         @Override
         public LuaValue call(LuaValue v) {
            return LuaValue.valueOf(parseHexColor(v.tojstring(), 0xFFFFFFFF));
         }
      });
      g.set("theme_color", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            int base = ColorUtil.getClientColor();
            if (args.narg() >= 1 && !args.arg(1).isnil()) {
               float a = (float) Math.max(0.0, Math.min(1.0, args.checkdouble(1)));
               return LuaValue.valueOf(UiPalette.withAlpha(base, a));
            }
            return LuaValue.valueOf(base);
         }
      });
      g.set("notify", new OneArgFunction() {
         @Override
         public LuaValue call(LuaValue msg) {
            NotificationService svc = NotificationService.getInstance();
            if (svc != null) {
               svc.show(msg.tojstring(), 2500L);
            }
            return LuaValue.NIL;
         }
      });
      g.set("chat", new OneArgFunction() {
         @Override
         public LuaValue call(LuaValue msg) {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.player != null) {
               mc.player.displayClientMessage(Component.literal(msg.tojstring()), false);
            }
            return LuaValue.NIL;
         }
      });

      g.set("player", ScriptManager.getInstance().playerTable());
      g.set("target", ScriptManager.getInstance().targetTable());
      g.set("world", ScriptManager.getInstance().worldTable());
   }

   private LuaTable buildModuleHandle(JsonObject savedSettings) {
      LuaTable mod = new LuaTable();

      mod.set("slider", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            String sName = args.checkjstring(2);
            double def = args.optdouble(3, 1.0);
            double min = args.optdouble(4, 0.0);
            double max = args.optdouble(5, 10.0);
            double step = args.optdouble(6, 0.1);
            String suffix = args.optjstring(7, "");
            ScriptSetting s = ScriptSetting.slider(sName, def, min, max, step, suffix);
            if (savedSettings != null && savedSettings.has(sName)) {
               s.applyJson(savedSettings.get(sName));
            }
            ScriptInstance.this.settings.add(s);
            return s.toLua();
         }
      });

      mod.set("toggle", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            String sName = args.checkjstring(2);
            boolean def = args.optboolean(3, true);
            ScriptSetting s = ScriptSetting.toggle(sName, def);
            if (savedSettings != null && savedSettings.has(sName)) {
               s.applyJson(savedSettings.get(sName));
            }
            ScriptInstance.this.settings.add(s);
            return s.toLua();
         }
      });

      mod.set("color", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            String sName = args.checkjstring(2);
            LuaValue colVal = args.arg(3);
            int argb = colVal.isstring() ? parseHexColor(colVal.tojstring(), ColorUtil.getClientColor())
               : (colVal.isnil() ? ColorUtil.getClientColor() : (int) colVal.tolong());
            ScriptSetting s = ScriptSetting.color(sName, argb);
            if (savedSettings != null && savedSettings.has(sName)) {
               s.applyJson(savedSettings.get(sName));
            }
            ScriptInstance.this.settings.add(s);
            return s.toLua();
         }
      });

      mod.set("mode", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            String sName = args.checkjstring(2);
            List<String> opts = new ArrayList<>();
            if (args.istable(3)) {
               LuaTable t = args.checktable(3);
               for (int i = 1; i <= t.length(); i++) {
                  opts.add(t.get(i).tojstring());
               }
            }
            String def = args.optjstring(4, opts.isEmpty() ? "Default" : opts.get(0));
            ScriptSetting s = ScriptSetting.mode(sName, opts, def);
            if (savedSettings != null && savedSettings.has(sName)) {
               s.applyJson(savedSettings.get(sName));
            }
            ScriptInstance.this.settings.add(s);
            return s.toLua();
         }
      });

      mod.set("on", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            String ev = args.checkjstring(2).toLowerCase(Locale.ROOT);
            if (args.isfunction(3)) {
               ScriptInstance.this.listeners.computeIfAbsent(ev, k -> new ArrayList<>()).add(args.checkfunction(3));
            }
            return LuaValue.NIL;
         }
      });

      mod.set("widget", new TwoArgFunction() {
         @Override
         public LuaValue call(LuaValue self, LuaValue cfgVal) {
            if (!cfgVal.istable()) return LuaValue.NIL;
            LuaTable cfg = cfgVal.checktable();
            String wName = cfg.get("name").optjstring(ScriptInstance.this.name);
            float w = (float) cfg.get("width").optdouble(120.0);
            float h = (float) cfg.get("height").optdouble(60.0);
            String anchor = cfg.get("anchor").optjstring("center");
            float x = (float) cfg.get("x").optdouble(0.0);
            float y = (float) cfg.get("y").optdouble(0.0);
            LuaValue drawVal = cfg.get("draw");
            if (drawVal.isfunction()) {
               ScriptInstance.this.widgets.add(new ScriptWidget(wName, w, h, anchor, x, y, drawVal.checkfunction()));
            }
            return LuaValue.NIL;
         }
      });

      return mod;
   }

   public JsonObject serializeSettings() {
      JsonObject obj = new JsonObject();
      for (ScriptSetting s : this.settings) {
         obj.add(s.name, s.toJson());
      }
      return obj;
   }

   private static int hsvToRgb(float h, float s, float v) {
      float hue = (h - (float) Math.floor(h)) * 6.0F;
      int i = (int) Math.floor(hue);
      float f = hue - i;
      float p = v * (1.0F - s);
      float q = v * (1.0F - s * f);
      float t = v * (1.0F - s * (1.0F - f));
      float r, g, b;
      switch (i % 6) {
         case 0 -> { r = v; g = t; b = p; }
         case 1 -> { r = q; g = v; b = p; }
         case 2 -> { r = p; g = v; b = t; }
         case 3 -> { r = p; g = q; b = v; }
         case 4 -> { r = t; g = p; b = v; }
         default -> { r = v; g = p; b = q; }
      }
      return (clampByte(Math.round(r * 255.0F)) << 16)
         | (clampByte(Math.round(g * 255.0F)) << 8)
         | clampByte(Math.round(b * 255.0F));
   }

   private static int clampByte(int v) {
      return Math.max(0, Math.min(255, v));
   }

   public static int parseHexColor(String str, int fallback) {
      if (str == null) return fallback;
      String s = str.trim();
      if (s.startsWith("#")) s = s.substring(1);
      else if (s.startsWith("0x") || s.startsWith("0X")) s = s.substring(2);
      try {
         long val = Long.parseLong(s, 16);
         if (s.length() <= 6) {
            return 0xFF000000 | (int) (val & 0xFFFFFF);
         }
         return (int) val;
      } catch (Exception e) {
         return fallback;
      }
   }

   private static String cleanError(Throwable t) {
      String msg = t.getMessage();
      if (msg == null || msg.isBlank()) {
         return t.getClass().getSimpleName();
      }
      return msg.replace("\r", " ").replace("\n", " ").trim();
   }
}
