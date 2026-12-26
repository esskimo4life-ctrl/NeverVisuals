package dev.nevervisuals.implement.features.draggables.watermark;

import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.base.util.color.ColorUtil;

public class ClientNameComponent implements WatermarkComponent {
   private static final String CLIENT_NAME = "NEVER VISUALS";

   @Override
   public float render(Object matrix, float x, float y, float height, FontRenderer font) {
      int baseColor = ColorUtil.getClientColor();
      font.drawWaveGradientString(matrix, CLIENT_NAME, x, y + 6.5F, ColorUtil.darker(baseColor), ColorUtil.lighter(baseColor));
      return font.getStringWidth(CLIENT_NAME);
   }

   @Override
   public float getWidth(FontRenderer font, float height) {
      return font.getStringWidth(CLIENT_NAME);
   }

   @Override
   public String getName() {
      return "Client Name";
   }
}
