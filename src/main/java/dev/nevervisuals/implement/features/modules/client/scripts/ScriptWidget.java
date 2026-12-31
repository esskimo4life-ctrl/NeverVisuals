package dev.nevervisuals.implement.features.modules.client.scripts;

import java.util.Locale;
import org.luaj.vm2.LuaFunction;

/**
 * HUD widget declared by a Lua script via m:widget({ ... }).
 */
public final class ScriptWidget {
   public final String name;
   public float width;
   public float height;
   public final String anchor;
   public float offsetX;
   public float offsetY;
   public float dragX;
   public float dragY;
   public final LuaFunction drawFn;

   public ScriptWidget(String name, float width, float height, String anchor, float offsetX, float offsetY, LuaFunction drawFn) {
      this.name = name != null && !name.isBlank() ? name : "Widget";
      this.width = Math.max(8.0F, width);
      this.height = Math.max(8.0F, height);
      this.anchor = anchor != null ? anchor.toLowerCase(Locale.ROOT) : "center";
      this.offsetX = offsetX;
      this.offsetY = offsetY;
      this.drawFn = drawFn;
   }

   public float resolveX(float screenW) {
      float base = switch (this.anchor) {
         case "top_left", "bottom_left", "left" -> 0.0F;
         case "top_right", "bottom_right", "right" -> screenW - this.width;
         default -> (screenW - this.width) * 0.5F;
      };
      return base + this.offsetX + this.dragX;
   }

   public float resolveY(float screenH) {
      float base = switch (this.anchor) {
         case "top_left", "top_right", "top" -> 0.0F;
         case "bottom_left", "bottom_right", "bottom" -> screenH - this.height;
         default -> (screenH - this.height) * 0.5F;
      };
      return base + this.offsetY + this.dragY;
   }
}
