package dev.nevervisuals.implement.features.modules.client.scripts;

import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.lib.OneArgFunction;
import org.luaj.vm2.lib.TwoArgFunction;
import org.luaj.vm2.lib.ThreeArgFunction;
import org.luaj.vm2.lib.ZeroArgFunction;

/**
 * Critically / under-damped spring physics helper exposed to Lua scripts.
 */
public final class ScriptSpring {
   public double value;
   public double target;
   public double velocity;
   public double stiffness;
   public double damping;

   public ScriptSpring(double initial, double stiffness, double damping) {
      this.value = initial;
      this.target = initial;
      this.velocity = 0.0;
      this.stiffness = Math.max(0.05, stiffness);
      this.damping = Math.max(0.05, damping);
   }

   public void update(double dt) {
      double clampedDt = Math.max(0.0, Math.min(0.05, dt));
      if (clampedDt <= 0.0) {
         return;
      }
      // Sub-step to keep stiff springs numerically stable on low FPS devices.
      int steps = clampedDt > 0.016 ? 3 : 1;
      double stepDt = clampedDt / steps;
      double k = this.stiffness * 60.0;
      double d = this.damping * 14.0;
      for (int i = 0; i < steps; i++) {
         double accel = (this.target - this.value) * k - this.velocity * d;
         this.velocity += accel * stepDt;
         this.value += this.velocity * stepDt;
      }
      if (Math.abs(this.target - this.value) < 1.0E-4 && Math.abs(this.velocity) < 1.0E-4) {
         this.value = this.target;
         this.velocity = 0.0;
      }
   }

   public void push(double impulse) {
      this.velocity += impulse;
   }

   public void set(double v) {
      this.value = v;
      this.target = v;
      this.velocity = 0.0;
   }

   public void setTarget(double t) {
      this.target = t;
   }

   public double get() {
      return this.value;
   }

   public LuaTable toLua() {
      LuaTable methods = new LuaTable();
      methods.set("get", new ZeroArgFunction() {
         @Override
         public LuaValue call() {
            return LuaValue.valueOf(ScriptSpring.this.value);
         }
      });
      methods.set("set", new TwoArgFunction() {
         @Override
         public LuaValue call(LuaValue self, LuaValue v) {
            ScriptSpring.this.set(v.checkdouble());
            return self;
         }
      });
      methods.set("target", new TwoArgFunction() {
         @Override
         public LuaValue call(LuaValue self, LuaValue t) {
            ScriptSpring.this.setTarget(t.checkdouble());
            return self;
         }
      });
      methods.set("push", new TwoArgFunction() {
         @Override
         public LuaValue call(LuaValue self, LuaValue imp) {
            ScriptSpring.this.push(imp.checkdouble());
            return self;
         }
      });
      methods.set("update", new TwoArgFunction() {
         @Override
         public LuaValue call(LuaValue self, LuaValue dt) {
            ScriptSpring.this.update(dt.checkdouble());
            return LuaValue.valueOf(ScriptSpring.this.value);
         }
      });

      LuaTable proxy = new LuaTable();
      LuaTable meta = new LuaTable();
      meta.set(LuaValue.INDEX, new TwoArgFunction() {
         @Override
         public LuaValue call(LuaValue t, LuaValue key) {
            if (key.isstring()) {
               String k = key.tojstring();
               switch (k) {
                  case "value": return LuaValue.valueOf(ScriptSpring.this.value);
                  case "goal":
                  case "target_value": return LuaValue.valueOf(ScriptSpring.this.target);
                  case "velocity": return LuaValue.valueOf(ScriptSpring.this.velocity);
                  case "stiffness": return LuaValue.valueOf(ScriptSpring.this.stiffness);
                  case "damping": return LuaValue.valueOf(ScriptSpring.this.damping);
                  default: break;
               }
            }
            return methods.get(key);
         }
      });
      meta.set(LuaValue.NEWINDEX, new ThreeArgFunction() {
         @Override
         public LuaValue call(LuaValue t, LuaValue key, LuaValue val) {
            if (key.isstring()) {
               String k = key.tojstring();
               switch (k) {
                  case "value": ScriptSpring.this.value = val.checkdouble(); return LuaValue.NIL;
                  case "target": ScriptSpring.this.target = val.checkdouble(); return LuaValue.NIL;
                  case "velocity": ScriptSpring.this.velocity = val.checkdouble(); return LuaValue.NIL;
                  case "stiffness": ScriptSpring.this.stiffness = Math.max(0.05, val.checkdouble()); return LuaValue.NIL;
                  case "damping": ScriptSpring.this.damping = Math.max(0.05, val.checkdouble()); return LuaValue.NIL;
                  default: break;
               }
            }
            return LuaValue.NIL;
         }
      });
      meta.set(LuaValue.CALL, new OneArgFunction() {
         @Override
         public LuaValue call(LuaValue self) {
            return LuaValue.valueOf(ScriptSpring.this.value);
         }
      });
      proxy.setmetatable(meta);
      return proxy;
   }
}
