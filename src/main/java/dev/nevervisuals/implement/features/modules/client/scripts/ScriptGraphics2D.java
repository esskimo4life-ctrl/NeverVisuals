package dev.nevervisuals.implement.features.modules.client.scripts;

import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import org.joml.Vector4i;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;
import org.luaj.vm2.lib.VarArgFunction;

/**
 * Sandboxed 2D drawing context passed as `g` to Lua widget:draw and render2d callbacks.
 */
public final class ScriptGraphics2D implements QuickImports {
   private Object matrix;
   private float originX;
   private float originY;
   private final LuaTable table;

   public ScriptGraphics2D() {
      this.table = buildLuaTable();
   }

   public LuaTable bind(Object matrix, float originX, float originY) {
      this.matrix = matrix;
      this.originX = originX;
      this.originY = originY;
      return this.table;
   }

   private static int toArgb(LuaValue v, int fallback) {
      if (v == null || v.isnil()) return fallback;
      if (v.isstring()) return ScriptInstance.parseHexColor(v.tojstring(), fallback);
      long raw = v.tolong();
      return (int) raw;
   }

   private LuaTable buildLuaTable() {
      LuaTable t = new LuaTable();

      t.set("rect", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            if (matrix == null) return LuaValue.NIL;
            float x = originX + (float) args.checkdouble(2);
            float y = originY + (float) args.checkdouble(3);
            float w = (float) args.checkdouble(4);
            float h = (float) args.checkdouble(5);
            int col = toArgb(args.arg(6), 0xFFFFFFFF);
            float r = (float) args.optdouble(7, 0.0);
            if (w <= 0.0F || h <= 0.0F) return LuaValue.NIL;
            ShapeProperties.ShapePropertiesBuilder b = ShapeProperties.create(matrix, x, y, w, h).color(col);
            if (r > 0.0F) b.round(r);
            rectangle.render(b.build());
            return LuaValue.NIL;
         }
      });

      t.set("rect_outline", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            if (matrix == null) return LuaValue.NIL;
            float x = originX + (float) args.checkdouble(2);
            float y = originY + (float) args.checkdouble(3);
            float w = (float) args.checkdouble(4);
            float h = (float) args.checkdouble(5);
            int col = toArgb(args.arg(6), 0xFFFFFFFF);
            float r = (float) args.optdouble(7, 0.0);
            float thick = (float) args.optdouble(8, 1.0);
            if (w <= 0.0F || h <= 0.0F) return LuaValue.NIL;
            rectangle.render(
               ShapeProperties.create(matrix, x, y, w, h)
                  .round(r)
                  .thickness(thick)
                  .outlineColor(col)
                  .color(0x00000000)
                  .build()
            );
            return LuaValue.NIL;
         }
      });

      t.set("gradient_rect", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            if (matrix == null) return LuaValue.NIL;
            float x = originX + (float) args.checkdouble(2);
            float y = originY + (float) args.checkdouble(3);
            float w = (float) args.checkdouble(4);
            float h = (float) args.checkdouble(5);
            int c1 = toArgb(args.arg(6), 0xFFFFFFFF);
            int c2 = toArgb(args.arg(7), c1);
            int c3 = toArgb(args.arg(8), c2);
            int c4 = toArgb(args.arg(9), c1);
            float r = (float) args.optdouble(10, 0.0);
            if (w <= 0.0F || h <= 0.0F) return LuaValue.NIL;
            rectangle.render(
               ShapeProperties.create(matrix, x, y, w, h)
                  .round(r)
                  .color(new Vector4i(c1, c2, c3, c4))
                  .build()
            );
            return LuaValue.NIL;
         }
      });

      t.set("glow", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            if (matrix == null) return LuaValue.NIL;
            float x = originX + (float) args.checkdouble(2);
            float y = originY + (float) args.checkdouble(3);
            float w = (float) args.checkdouble(4);
            float h = (float) args.checkdouble(5);
            int col = toArgb(args.arg(6), ColorUtil.getClientColor());
            float r = (float) args.optdouble(7, Math.min(w, h) * 0.5F);
            float soft = (float) Math.max(0.5, Math.min(32.0, args.optdouble(8, 8.0)));
            rectangle.render(
               ShapeProperties.create(matrix, x - soft * 0.5F, y - soft * 0.5F, w + soft, h + soft)
                  .round(r + soft * 0.5F)
                  .softness(soft)
                  .color(col)
                  .build()
            );
            return LuaValue.NIL;
         }
      });

      t.set("circle", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            if (matrix == null) return LuaValue.NIL;
            float cx = originX + (float) args.checkdouble(2);
            float cy = originY + (float) args.checkdouble(3);
            float r = (float) args.checkdouble(4);
            int col = toArgb(args.arg(5), 0xFFFFFFFF);
            if (r <= 0.0F) return LuaValue.NIL;
            rectangle.render(
               ShapeProperties.create(matrix, cx - r, cy - r, r * 2.0F, r * 2.0F)
                  .round(r)
                  .softness(0.5F)
                  .color(col)
                  .build()
            );
            return LuaValue.NIL;
         }
      });

      t.set("line", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            if (matrix == null) return LuaValue.NIL;
            float x1 = originX + (float) args.checkdouble(2);
            float y1 = originY + (float) args.checkdouble(3);
            float x2 = originX + (float) args.checkdouble(4);
            float y2 = originY + (float) args.checkdouble(5);
            int col = toArgb(args.arg(6), 0xFFFFFFFF);
            float thick = (float) Math.max(0.5, args.optdouble(7, 1.5));
            float dx = x2 - x1;
            float dy = y2 - y1;
            float len = (float) Math.hypot(dx, dy);
            if (len < 0.25F) return LuaValue.NIL;
            if (Math.abs(dy) < 0.5F) {
               rectangle.render(ShapeProperties.create(matrix, Math.min(x1, x2), y1 - thick * 0.5F, len, thick).color(col).build());
            } else if (Math.abs(dx) < 0.5F) {
               rectangle.render(ShapeProperties.create(matrix, x1 - thick * 0.5F, Math.min(y1, y2), thick, len).color(col).build());
            } else {
               int steps = Math.max(2, Math.min(48, (int) (len / Math.max(1.5F, thick))));
               for (int i = 0; i <= steps; i++) {
                  float f = i / (float) steps;
                  float px = x1 + dx * f - thick * 0.5F;
                  float py = y1 + dy * f - thick * 0.5F;
                  rectangle.render(ShapeProperties.create(matrix, px, py, thick, thick).round(thick * 0.5F).color(col).build());
               }
            }
            return LuaValue.NIL;
         }
      });

      t.set("text", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            if (matrix == null) return LuaValue.NIL;
            String str = args.arg(2).tojstring();
            float x = originX + (float) args.checkdouble(3);
            float y = originY + (float) args.checkdouble(4);
            int col = toArgb(args.arg(5), 0xFFFFFFFF);
            int size = Math.max(6, Math.min(48, args.optint(6, 12)));
            boolean bold = args.optboolean(7, true);
            FontRenderer font = Fonts.getSize(size, bold ? Fonts.Type.INTER_BOLD : Fonts.Type.INTER_DEFAULT);
            font.drawString(matrix, str, x, y, col);
            return LuaValue.NIL;
         }
      });

      t.set("text_center", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            if (matrix == null) return LuaValue.NIL;
            String str = args.arg(2).tojstring();
            float cx = originX + (float) args.checkdouble(3);
            float y = originY + (float) args.checkdouble(4);
            int col = toArgb(args.arg(5), 0xFFFFFFFF);
            int size = Math.max(6, Math.min(48, args.optint(6, 12)));
            boolean bold = args.optboolean(7, true);
            FontRenderer font = Fonts.getSize(size, bold ? Fonts.Type.INTER_BOLD : Fonts.Type.INTER_DEFAULT);
            float w = font.getStringWidth(str);
            font.drawString(matrix, str, cx - w * 0.5F, y, col);
            return LuaValue.NIL;
         }
      });

      t.set("text_width", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            String str = args.arg(2).tojstring();
            int size = Math.max(6, Math.min(48, args.optint(3, 12)));
            boolean bold = args.optboolean(4, true);
            FontRenderer font = Fonts.getSize(size, bold ? Fonts.Type.INTER_BOLD : Fonts.Type.INTER_DEFAULT);
            return LuaValue.valueOf(font.getStringWidth(str));
         }
      });

      t.set("progress_bar", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            if (matrix == null) return LuaValue.NIL;
            float x = originX + (float) args.checkdouble(2);
            float y = originY + (float) args.checkdouble(3);
            float w = (float) args.checkdouble(4);
            float h = (float) args.checkdouble(5);
            float prog = (float) Math.max(0.0, Math.min(1.0, args.checkdouble(6)));
            int bg = toArgb(args.arg(7), 0x55000000);
            int fg = toArgb(args.arg(8), ColorUtil.getClientColor());
            float r = (float) args.optdouble(9, h * 0.5F);
            rectangle.render(ShapeProperties.create(matrix, x, y, w, h).round(r).color(bg).build());
            if (prog > 0.005F) {
               rectangle.render(ShapeProperties.create(matrix, x, y, Math.max(r * 1.2F, w * prog), h).round(r).color(fg).build());
            }
            return LuaValue.NIL;
         }
      });

      t.set("heart", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            if (matrix == null) return LuaValue.NIL;
            float x = originX + (float) args.checkdouble(2);
            float y = originY + (float) args.checkdouble(3);
            float s = (float) Math.max(4.0, args.checkdouble(4));
            int fillCol = toArgb(args.arg(5), 0xFFFF4D8D);
            int emptyCol = toArgb(args.arg(6), 0xFF282430);
            float frac = (float) Math.max(0.0, Math.min(1.0, args.optdouble(7, 1.0)));
            drawHeartShape(x, y, s, emptyCol, 1.0F);
            if (frac > 0.01F) {
               drawHeartShape(x, y, s, fillCol, frac);
            }
            return LuaValue.NIL;
         }
      });

      t.set("flame", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            if (matrix == null) return LuaValue.NIL;
            float cx = originX + (float) args.checkdouble(2);
            float cy = originY + (float) args.checkdouble(3);
            float radius = (float) Math.max(4.0, args.checkdouble(4));
            float intensity = (float) Math.max(0.0, Math.min(2.0, args.optdouble(5, 1.0)));
            int c1 = toArgb(args.arg(6), 0xFFFF5E1A);
            int c2 = toArgb(args.arg(7), 0xFFFFD447);
            if (intensity <= 0.01F) return LuaValue.NIL;
            double now = System.currentTimeMillis() * 0.008;
            int plumes = 5;
            for (int i = 0; i < plumes; i++) {
               float phase = (float) (now + i * 1.45);
               float spread = (i - (plumes - 1) * 0.5F) / (plumes * 0.5F);
               float wobble = (float) Math.sin(phase) * radius * 0.14F;
               float rise = ((float) (Math.sin(phase * 1.3) * 0.5 + 0.5)) * radius * 0.55F * intensity;
               float pr = radius * (0.42F - Math.abs(spread) * 0.1F) * Math.min(1.3F, 0.7F + intensity * 0.35F);
               float px = cx + spread * radius * 0.58F + wobble;
               float py = cy - rise * 0.65F;
               int outerCol = UiPalette.withAlpha(c1, Math.min(0.65F, 0.34F * intensity));
               rectangle.render(
                  ShapeProperties.create(matrix, px - pr, py - pr * 1.25F, pr * 2.0F, pr * 2.5F)
                     .round(pr)
                     .softness(pr * 0.9F)
                     .color(outerCol)
                     .build()
               );
               float cr = pr * 0.55F;
               int coreCol = UiPalette.withAlpha(c2, Math.min(0.85F, 0.45F * intensity));
               rectangle.render(
                  ShapeProperties.create(matrix, px - cr, py - cr * 1.15F, cr * 2.0F, cr * 2.0F)
                     .round(cr)
                     .softness(cr * 0.7F)
                     .color(coreCol)
                     .build()
               );
            }
            return LuaValue.NIL;
         }
      });

      t.set("theme_color", new VarArgFunction() {
         @Override
         public Varargs invoke(Varargs args) {
            int base = ColorUtil.getClientColor();
            if (args.narg() >= 2 && !args.arg(2).isnil()) {
               float alpha = (float) Math.max(0.0, Math.min(1.0, args.checkdouble(2)));
               return LuaValue.valueOf(UiPalette.withAlpha(base, alpha));
            }
            return LuaValue.valueOf(base);
         }
      });

      return t;
   }

   /**
    * Draws a crisp heart using a 7x6 pixel-art grid with subtle rounding so custom hearts look clean on both PC & Android.
    */
   private static final int[] HEART_ROWS = {
      0b0110110,
      0b1111111,
      0b1111111,
      0b0111110,
      0b0011100,
      0b0001000
   };

   private void drawHeartShape(float x, float y, float size, int color, float frac) {
      float cell = size / 7.0F;
      float startY = y + (size - cell * 6.0F) * 0.5F;
      int maxCols = frac >= 0.99F ? 7 : Math.max(1, Math.round(7.0F * frac));
      for (int row = 0; row < HEART_ROWS.length; row++) {
         int bits = HEART_ROWS[row];
         for (int col = 0; col < maxCols; col++) {
            if (((bits >> (6 - col)) & 1) != 0) {
               rectangle.render(
                  ShapeProperties.create(this.matrix, x + col * cell, startY + row * cell, cell + 0.18F, cell + 0.18F)
                     .round(cell * 0.18F)
                     .color(color)
                     .build()
               );
            }
         }
      }
   }
}
