package dev.nevervisuals.base.util.render;

import lombok.Generated;
import net.minecraft.util.ARGB;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;

public final class BindBadgeRenderer implements QuickImports {
   private static final int BIND_TEXT_COLOR = ARGB.color(255, 135, 136, 148);

   public static void draw(Object matrix, String name, float rightX, float centerY) {
      FontRenderer font = Fonts.getSize(12, Fonts.Type.INTER_BOLD);
      float stringWidth = font.getStringWidth(name);
      float badgeX = rightX - stringWidth - 15.0F;
      float badgeY = centerY - 4.5F;
      rectangle.render(
         ShapeProperties.create(matrix, badgeX, badgeY, stringWidth + 6.0F, 9.0)
            .round(2.0F)
            .thickness(2.0F)
            .outlineColor(ColorUtil.getOutline())
            .color(ColorUtil.getGuiRectColor(1.0F))
            .build()
      );
      font.drawString(matrix, name, badgeX + 3.0F, centerY - 1.0F, BIND_TEXT_COLOR);
   }

   public static float getBadgeWidth(String name) {
      return Fonts.getSize(12, Fonts.Type.INTER_BOLD).getStringWidth(name) + 6.0F;
   }

   public static float getBadgeX(String name, float rightX) {
      return rightX - Fonts.getSize(12, Fonts.Type.INTER_BOLD).getStringWidth(name) - 15.0F;
   }

   @Generated
   private BindBadgeRenderer() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
