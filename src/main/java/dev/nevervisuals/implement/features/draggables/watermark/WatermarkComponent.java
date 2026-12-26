package dev.nevervisuals.implement.features.draggables.watermark;

import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.base.util.color.ColorUtil;

public interface WatermarkComponent {
   default boolean shouldShowIcons() {
      return true;
   }

   default int getIconColor() {
      return ColorUtil.getClientColor();
   }

   float render(Object var1, float var2, float var3, float var4, FontRenderer var5);

   float getWidth(FontRenderer var1, float var2);

   default float getSmoothedWidth(FontRenderer font, float height) {
      return this.getWidth(font, height);
   }

   default void tick() {
   }

   String getName();
}
