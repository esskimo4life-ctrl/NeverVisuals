package dev.nevervisuals.implement.features.modules.client.scripts;

import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.render.Render3DUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;
import org.luaj.vm2.lib.VarArgFunction;

/**
 * Sandboxed 3D world-space drawing context passed as `r3d` to Lua render3d callbacks.
 */
public final class ScriptGraphics3D {
   private static final Identifier TEX_BLOOM = Identifier.parse("textures/particles/bloom/bloom_soft.png");
   private static final Identifier TEX_STAR = Identifier.parse("textures/particles/star.png");

   private final LuaTable table;

   public ScriptGraphics3D() {
      this.table = buildLuaTable();
   }

   public LuaTable table() {
      return this.table;
   }

   private static int toArgb(LuaValue v, int fallback) {
      if (v == null || v.isnil()) return fallback;
      if (v.isstring()) return ScriptInstance.parseHexColor(v.tojstring(), fallback);
      return (int) v.tolong();
   }

   private LuaTable buildLuaTable() {
      LuaTable t = new LuaTable();

      t.set("line", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            double x1 = args.checkdouble(2);
            double y1 = args.checkdouble(3);
            double z1 = args.checkdouble(4);
            double x2 = args.checkdouble(5);
            double y2 = args.checkdouble(6);
            double z2 = args.checkdouble(7);
            int col = toArgb(args.arg(8), ColorUtil.getClientColor());
            float width = (float) Math.max(0.5, Math.min(8.0, args.optdouble(9, 2.0)));
            boolean depth = args.optboolean(10, true);
            Render3DUtil.drawLine(null, new Vec3(x1, y1, z1), new Vec3(x2, y2, z2), col, col, width, depth);
            return LuaValue.NIL;
         }
      });

      t.set("box", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            double x1 = args.checkdouble(2);
            double y1 = args.checkdouble(3);
            double z1 = args.checkdouble(4);
            double x2 = args.checkdouble(5);
            double y2 = args.checkdouble(6);
            double z2 = args.checkdouble(7);
            int col = toArgb(args.arg(8), ColorUtil.getClientColor());
            float width = (float) Math.max(0.5, Math.min(8.0, args.optdouble(9, 1.5)));
            boolean fill = args.optboolean(10, false);
            boolean depth = args.optboolean(11, true);
            Render3DUtil.drawBox(
               new AABB(Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2), Math.max(x1, x2), Math.max(y1, y2), Math.max(z1, z2)),
               col, width, true, fill, depth
            );
            return LuaValue.NIL;
         }
      });

      t.set("quad", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            Vec3 v1 = new Vec3(args.checkdouble(2), args.checkdouble(3), args.checkdouble(4));
            Vec3 v2 = new Vec3(args.checkdouble(5), args.checkdouble(6), args.checkdouble(7));
            Vec3 v3 = new Vec3(args.checkdouble(8), args.checkdouble(9), args.checkdouble(10));
            Vec3 v4 = new Vec3(args.checkdouble(11), args.checkdouble(12), args.checkdouble(13));
            int col = toArgb(args.arg(14), ColorUtil.getClientColor());
            boolean depth = args.optboolean(15, true);
            Render3DUtil.drawQuad(null, v1, v2, v3, v4, col, depth);
            return LuaValue.NIL;
         }
      });

      t.set("ring", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            double cx = args.checkdouble(2);
            double cy = args.checkdouble(3);
            double cz = args.checkdouble(4);
            double r = args.checkdouble(5);
            int seg = Math.max(8, Math.min(96, args.optint(6, 36)));
            int col = toArgb(args.arg(7), ColorUtil.getClientColor());
            float width = (float) Math.max(0.5, Math.min(8.0, args.optdouble(8, 2.0)));
            boolean depth = args.optboolean(9, true);
            drawTiltedRing(cx, cy, cz, r, 0.0, 0.0, seg, col, width, depth);
            return LuaValue.NIL;
         }
      });

      t.set("ring_tilted", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            double cx = args.checkdouble(2);
            double cy = args.checkdouble(3);
            double cz = args.checkdouble(4);
            double r = args.checkdouble(5);
            double pitchDeg = args.checkdouble(6);
            double yawDeg = args.checkdouble(7);
            int seg = Math.max(8, Math.min(96, args.optint(8, 36)));
            int col = toArgb(args.arg(9), ColorUtil.getClientColor());
            float width = (float) Math.max(0.5, Math.min(8.0, args.optdouble(10, 2.0)));
            boolean depth = args.optboolean(11, true);
            drawTiltedRing(cx, cy, cz, r, pitchDeg, yawDeg, seg, col, width, depth);
            return LuaValue.NIL;
         }
      });

      t.set("beam", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            double x = args.checkdouble(2);
            double y = args.checkdouble(3);
            double z = args.checkdouble(4);
            double h = args.checkdouble(5);
            double r = Math.max(0.03, args.checkdouble(6));
            int cBot = toArgb(args.arg(7), ColorUtil.getClientColor());
            int cTop = toArgb(args.arg(8), (cBot & 0x00FFFFFF) | 0x18000000);
            boolean depth = args.optboolean(9, true);
            int sides = 8;
            for (int i = 0; i < sides; i++) {
               double a1 = (Math.PI * 2.0 * i) / sides;
               double a2 = (Math.PI * 2.0 * (i + 1)) / sides;
               double x1 = x + Math.cos(a1) * r;
               double z1 = z + Math.sin(a1) * r;
               double x2 = x + Math.cos(a2) * r;
               double z2 = z + Math.sin(a2) * r;
               int midCol = lerpArgb(cBot, cTop, 0.35F);
               Render3DUtil.drawQuad(
                  null,
                  new Vec3(x1, y, z1),
                  new Vec3(x2, y, z2),
                  new Vec3(x2, y + h, z2),
                  new Vec3(x1, y + h, z1),
                  midCol,
                  depth
               );
            }
            Render3DUtil.drawLine(null, new Vec3(x, y, z), new Vec3(x, y + h, z), cBot, cTop, 2.2F, depth);
            return LuaValue.NIL;
         }
      });

      t.set("spark", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            double x = args.checkdouble(2);
            double y = args.checkdouble(3);
            double z = args.checkdouble(4);
            float size = (float) Math.max(0.02, Math.min(6.0, args.optdouble(5, 0.3)));
            int col = toArgb(args.arg(6), ColorUtil.getClientColor());
            boolean depth = args.optboolean(7, true);
            Render3DUtil.drawBillboardAdditive(TEX_BLOOM, new Vec3(x, y, z), size, col, depth);
            return LuaValue.NIL;
         }
      });

      t.set("star", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            double x = args.checkdouble(2);
            double y = args.checkdouble(3);
            double z = args.checkdouble(4);
            float size = (float) Math.max(0.02, Math.min(6.0, args.optdouble(5, 0.32)));
            int col = toArgb(args.arg(6), ColorUtil.getClientColor());
            boolean depth = args.optboolean(7, true);
            Render3DUtil.drawBillboardAdditive(TEX_STAR, new Vec3(x, y, z), size, col, depth);
            return LuaValue.NIL;
         }
      });

      return t;
   }

   private static void drawTiltedRing(
      double cx, double cy, double cz, double r, double pitchDeg, double yawDeg, int seg, int col, float width, boolean depth
   ) {
      double pr = Math.toRadians(pitchDeg);
      double yr = Math.toRadians(yawDeg);
      double cosP = Math.cos(pr), sinP = Math.sin(pr);
      double cosY = Math.cos(yr), sinY = Math.sin(yr);
      Vec3 prev = null;
      Vec3 first = null;
      for (int i = 0; i <= seg; i++) {
         double a = (Math.PI * 2.0 * i) / seg;
         double lx = Math.cos(a) * r;
         double lz = Math.sin(a) * r;
         // Pitch around X axis
         double y1 = -lz * sinP;
         double z1 = lz * cosP;
         // Yaw around Y axis
         double rx = lx * cosY + z1 * sinY;
         double rz = -lx * sinY + z1 * cosY;
         Vec3 cur = new Vec3(cx + rx, cy + y1, cz + rz);
         if (prev != null) {
            Render3DUtil.drawLine(null, prev, cur, col, col, width, depth);
         } else {
            first = cur;
         }
         prev = cur;
      }
      if (prev != null && first != null && !prev.equals(first)) {
         Render3DUtil.drawLine(null, prev, first, col, col, width, depth);
      }
   }

   private static int lerpArgb(int a, int b, float t) {
      float it = 1.0F - t;
      int aa = Math.round(((a >>> 24) & 0xFF) * it + ((b >>> 24) & 0xFF) * t);
      int ar = Math.round(((a >> 16) & 0xFF) * it + ((b >> 16) & 0xFF) * t);
      int ag = Math.round(((a >> 8) & 0xFF) * it + ((b >> 8) & 0xFF) * t);
      int ab = Math.round((a & 0xFF) * it + (b & 0xFF) * t);
      return (aa << 24) | (ar << 16) | (ag << 8) | ab;
   }
}
