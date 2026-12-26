package dev.nevervisuals.implement.features.draggables;

import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;

/**
 * Unified modern NowPlaying HUD (identical layout across Static & Liquid Glass).
 */
public class NowPlaying extends AbstractDraggable {
   public NowPlaying() {
      super("NowPlaying", 12, 160, 142, 30, true);
   }

   @Override
   public boolean visible() {
      dev.nevervisuals.implement.features.modules.hud.NowPlaying mod = dev.nevervisuals.implement.features.modules.hud.NowPlaying.getInstance();
      if (mod == null || !mod.isEnabled()) {
         return false;
      }
      return mod.isPlaying() || PlayerIntersectionUtil.isChatOrMenu(mc.screen);
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      dev.nevervisuals.implement.features.modules.hud.NowPlaying mod = dev.nevervisuals.implement.features.modules.hud.NowPlaying.getInstance();
      if (mod == null) {
         return;
      }
      String title = mod.isPlaying() ? mod.getTitle() : "Нет активного трека";
      String artist = mod.isPlaying() ? mod.getArtist() : "SMTC / Media";
      if (title.length() > 22) {
         title = title.substring(0, 21) + "…";
      }
      if (artist.length() > 24) {
         artist = artist.substring(0, 23) + "…";
      }

      FontRenderer titleFont = Fonts.getSize(12, Fonts.Type.INTER_BOLD);
      FontRenderer subFont = Fonts.getSize(10, Fonts.Type.INTER_DEFAULT);
      float textW = Math.max(titleFont.getStringWidth(title), subFont.getStringWidth(artist));
      float w = Math.max(122.0F, textW + 40.0F);
      float h = 30.0F;
      this.setWidth(Math.round(w));
      this.setHeight(Math.round(h));

      float x = this.getX();
      float y = this.getY();
      Matrix3x2fStack matrix = context.pose();

      HudStyleRenderer.drawPanel(matrix, x, y, w, h, HudStyleRenderer.getDefaultRound());
      HudStyleRenderer.drawSubCard(matrix, x + 5.0F, y + 5.0F, 20.0F, 20.0F, 6.0F);

      long t = System.currentTimeMillis() / 110L;
      int accent = HudStyleRenderer.getAccentColor();
      for (int i = 0; i < 3; i++) {
         float bh = mod.isPlaying() ? 4.0F + (float)Math.abs(Math.sin((t + i * 2.0) * 0.65)) * 9.0F : 4.5F;
         rectangle.render(ShapeProperties.create(matrix, x + 8.5F + i * 4.5F, y + 21.0F - bh, 2.8F, bh).round(1.4F).color(accent).build());
      }

      titleFont.drawLeftInRow(matrix, title, x + 30.0F, y + 4.0F, 11.5F, HudStyleRenderer.getTextColor());
      subFont.drawLeftInRow(matrix, artist.isEmpty() ? "Playing" : artist, x + 30.0F, y + 16.0F, 10.0F, HudStyleRenderer.getSubTextColor());
   }
}
