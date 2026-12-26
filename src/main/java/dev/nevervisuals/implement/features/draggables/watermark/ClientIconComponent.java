package dev.nevervisuals.implement.features.draggables.watermark;

import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.resources.Identifier;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.pipeline.HudRenderPipeline;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.base.util.render.compat.GuiTextureRenderer;
import dev.nevervisuals.implement.features.modules.hud.Watermark;

public class ClientIconComponent implements WatermarkComponent, QuickImports {
   private static final Identifier NEVER_LOGO = Identifier.parse("textures/never_logo_flat.png");

   @Override
   public float render(Object matrix, float x, float y, float height, FontRenderer font) {
      float imgScale = height - 5.5F;
      float offset = (height - imgScale) / 2.0F;
      if (Watermark.getInstance().getShowBackground().isValue()) {
         HudStyleRenderer.drawPanel(matrix, x, y, height, height, 4.0F);
      }

      int tint = ColorUtil.getClientColor();
      HudRenderPipeline.getInstance().recordVanilla(
         () -> GuiTextureRenderer.draw(matrix, NEVER_LOGO, x + offset, y + offset, imgScale, imgScale, tint, 0.0F, FilterMode.LINEAR),
         HudRenderPipeline.VanillaLayer.AFTER_FONT
      );
      return height;
   }

   @Override
   public float getWidth(FontRenderer font, float height) {
      return height;
   }

   @Override
   public String getName() {
      return "Icon";
   }
}
