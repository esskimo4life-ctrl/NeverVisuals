package dev.nevervisuals.implement.features.draggables.playerinfo;

import net.minecraft.core.BlockPos;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.MathUtil;

public class XYZComponent implements PlayerInfoComponent, QuickImports {
   private BlockPos lastPos = BlockPos.ZERO;
   private float smoothedWidth = 0.0F;
   private String cachedText = "0, 0, 0";

   @Override
   public void tick() {
      if (mc.player != null) {
         BlockPos pos = mc.player.blockPosition();
         if (!pos.equals(this.lastPos)) {
            this.lastPos = pos;
            this.cachedText = pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
         }
      }
   }

   @Override
   public float render(Object matrix, float x, float y, float height, FontRenderer font) {
      float iconSize = 8.0F;
      float iconOffset = this.shouldShowIcons() ? iconSize + 2.0F : 0.0F;
      float yIconOffset = 4.0F;
      float xIconOffset = -1.0F;
      if (this.shouldShowIcons()) {
         image.setIcon(61461).render(ShapeProperties.create(matrix, x + xIconOffset, y + yIconOffset, iconSize, iconSize).color(this.getIconColor()).build());
      }

      font.drawString(matrix, this.cachedText, x + iconOffset, y + 6.5F, ColorUtil.getText());
      return iconOffset + font.getStringWidth(this.cachedText);
   }

   @Override
   public float getWidth(FontRenderer font, float height) {
      float iconSize = 8.0F;
      float iconOffset = this.shouldShowIcons() ? iconSize + 2.0F : 0.0F;
      return iconOffset + font.getStringWidth(this.cachedText);
   }

   @Override
   public float getSmoothedWidth(FontRenderer font, float height) {
      float targetWidth = this.getWidth(font, height);
      this.smoothedWidth = MathUtil.interpolate(this.smoothedWidth, targetWidth);
      return this.smoothedWidth;
   }

   @Override
   public String getName() {
      return "XYZ";
   }
}
