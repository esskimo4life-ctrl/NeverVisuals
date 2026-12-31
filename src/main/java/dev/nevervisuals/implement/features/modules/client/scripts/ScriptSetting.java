package dev.nevervisuals.implement.features.modules.client.scripts;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;
import java.util.Locale;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.lib.OneArgFunction;
import org.luaj.vm2.lib.TwoArgFunction;
import org.luaj.vm2.lib.ZeroArgFunction;

/**
 * Dynamic setting registered by a Lua script (slider / toggle / color / mode).
 */
public final class ScriptSetting {
   public enum Type {
      SLIDER, TOGGLE, COLOR, MODE
   }

   public final Type type;
   public final String name;
   public double numValue;
   public final double min;
   public final double max;
   public final double step;
   public final String suffix;
   public boolean boolValue;
   public int colorValue;
   public final List<String> modes;
   public String modeValue;

   private ScriptSetting(
      Type type, String name, double numValue, double min, double max, double step,
      String suffix, boolean boolValue, int colorValue, List<String> modes, String modeValue
   ) {
      this.type = type;
      this.name = name != null && !name.isBlank() ? name : "Setting";
      this.numValue = numValue;
      this.min = min;
      this.max = max;
      this.step = step;
      this.suffix = suffix != null ? suffix : "";
      this.boolValue = boolValue;
      this.colorValue = colorValue;
      this.modes = modes != null ? modes : List.of();
      this.modeValue = modeValue != null ? modeValue : "";
   }

   public static ScriptSetting slider(String name, double def, double min, double max, double step, String suffix) {
      double lo = Math.min(min, max);
      double hi = Math.max(min, max);
      double clamped = Math.max(lo, Math.min(hi, def));
      double st = step > 0.0 ? step : (hi - lo > 10.0 ? 1.0 : 0.1);
      return new ScriptSetting(Type.SLIDER, name, clamped, lo, hi, st, suffix, false, 0, List.of(), "");
   }

   public static ScriptSetting toggle(String name, boolean def) {
      return new ScriptSetting(Type.TOGGLE, name, 0, 0, 1, 1, "", def, 0, List.of(), "");
   }

   public static ScriptSetting color(String name, int argb) {
      return new ScriptSetting(Type.COLOR, name, 0, 0, 0, 0, "", false, argb, List.of(), "");
   }

   public static ScriptSetting mode(String name, List<String> options, String def) {
      List<String> safe = options == null || options.isEmpty() ? List.of("Default") : List.copyOf(options);
      String selected = def != null && safe.contains(def) ? def : safe.get(0);
      return new ScriptSetting(Type.MODE, name, 0, 0, 0, 0, "", false, 0, safe, selected);
   }

   public void setNumClamped(double v) {
      double clamped = Math.max(this.min, Math.min(this.max, v));
      if (this.step > 0.0) {
         clamped = Math.round(clamped / this.step) * this.step;
         clamped = Math.max(this.min, Math.min(this.max, clamped));
      }
      this.numValue = clamped;
   }

   public void cycleMode() {
      if (this.modes.isEmpty()) return;
      int idx = this.modes.indexOf(this.modeValue);
      this.modeValue = this.modes.get((idx + 1) % this.modes.size());
   }

   public String formatValue() {
      return switch (this.type) {
         case SLIDER -> {
            String fmt = this.step >= 1.0 ? "%.0f" : (this.step >= 0.1 ? "%.1f" : "%.2f");
            yield String.format(Locale.ROOT, fmt, this.numValue) + this.suffix;
         }
         case TOGGLE -> this.boolValue ? "ВКЛ" : "ВЫКЛ";
         case COLOR -> String.format(Locale.ROOT, "#%06X", this.colorValue & 0xFFFFFF);
         case MODE -> this.modeValue;
      };
   }

   public JsonElement toJson() {
      return switch (this.type) {
         case SLIDER -> new JsonPrimitive(this.numValue);
         case TOGGLE -> new JsonPrimitive(this.boolValue);
         case COLOR -> new JsonPrimitive(this.colorValue);
         case MODE -> new JsonPrimitive(this.modeValue);
      };
   }

   public void applyJson(JsonElement el) {
      if (el == null || !el.isJsonPrimitive()) return;
      try {
         switch (this.type) {
            case SLIDER -> this.setNumClamped(el.getAsDouble());
            case TOGGLE -> this.boolValue = el.getAsBoolean();
            case COLOR -> this.colorValue = el.getAsInt();
            case MODE -> {
               String s = el.getAsString();
               if (this.modes.contains(s)) this.modeValue = s;
            }
         }
      } catch (Exception ignored) {
      }
   }

   public LuaValue toLuaValue() {
      return switch (this.type) {
         case SLIDER -> LuaValue.valueOf(this.numValue);
         case TOGGLE -> LuaValue.valueOf(this.boolValue);
         case COLOR -> LuaValue.valueOf(this.colorValue);
         case MODE -> LuaValue.valueOf(this.modeValue);
      };
   }

   public void setFromLua(LuaValue val) {
      switch (this.type) {
         case SLIDER -> this.setNumClamped(val.todouble());
         case TOGGLE -> this.boolValue = val.toboolean();
         case COLOR -> this.colorValue = val.toint();
         case MODE -> {
            String s = val.tojstring();
            if (this.modes.contains(s)) this.modeValue = s;
         }
      }
   }

   public LuaTable toLua() {
      LuaTable t = new LuaTable();
      t.set("name", LuaValue.valueOf(this.name));
      t.set("get", new ZeroArgFunction() {
         @Override
         public LuaValue call() {
            return ScriptSetting.this.toLuaValue();
         }
      });
      t.set("set", new TwoArgFunction() {
         @Override
         public LuaValue call(LuaValue self, LuaValue v) {
            ScriptSetting.this.setFromLua(v);
            return LuaValue.NIL;
         }
      });
      LuaTable meta = new LuaTable();
      meta.set(LuaValue.CALL, new OneArgFunction() {
         @Override
         public LuaValue call(LuaValue self) {
            return ScriptSetting.this.toLuaValue();
         }
      });
      t.setmetatable(meta);
      return t;
   }
}
