package dev.nevervisuals.implement.features.draggables;

import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;

/**
 * Unified modern Keystrokes HUD (identical layout across Static & Liquid Glass).
 */
public class Keystrokes extends AbstractDraggable {
   public Keystrokes() {
      super("Keystrokes", 12, 80, 74, 72, true);
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      dev.nevervisuals.implement.features.modules.hud.Keystrokes mod = dev.nevervisuals.implement.features.modules.hud.Keystrokes.getInstance();
      if (mod == null) {
         return;
      }
      boolean showCps = mod.showCps.isValue();
      boolean showSpace = mod.showSpace.isValue();

      float keySize = 18.5F;
      float gap = 2.5F;
      float totalW = keySize * 3.0F + gap * 2.0F;
      float rowH = 16.5F;
      float totalH = rowH * 2.0F + gap + (showCps ? 16.0F + gap : 0.0F) + (showSpace ? 13.0F + gap : 0.0F);
      this.setWidth(Math.round(totalW));
      this.setHeight(Math.round(totalH));

      float x = this.getX();
      float y = this.getY();
      Matrix3x2fStack matrix = context.pose();

      boolean w = mc.options.keyUp.isDown();
      boolean a = mc.options.keyLeft.isDown();
      boolean s = mc.options.keyDown.isDown();
      boolean d = mc.options.keyRight.isDown();
      boolean space = mc.options.keyJump.isDown();
      boolean lmb = mc.options.keyAttack.isDown();
      boolean rmb = mc.options.keyUse.isDown();

      this.drawTile(matrix, x + keySize + gap, y, keySize, rowH, "W", w, false);
      float row2Y = y + rowH + gap;
      this.drawTile(matrix, x, row2Y, keySize, rowH, "A", a, false);
      this.drawTile(matrix, x + keySize + gap, row2Y, keySize, rowH, "S", s, false);
      this.drawTile(matrix, x + (keySize + gap) * 2.0F, row2Y, keySize, rowH, "D", d, false);

      float curY = row2Y + rowH + gap;
      if (showCps) {
         float halfW = (totalW - gap) / 2.0F;
         this.drawTile(matrix, x, curY, halfW, 16.0F, "LMB " + mod.getLeftCps(), lmb, false);
         this.drawTile(matrix, x + halfW + gap, curY, halfW, 16.0F, "RMB " + mod.getRightCps(), rmb, false);
         curY += 16.0F + gap;
      }
      if (showSpace) {
         this.drawTile(matrix, x, curY, totalW, 13.0F, "", space, true);
      }
   }

   private void drawTile(Matrix3x2fStack matrix, float x, float y, float w, float h, String label, boolean pressed, boolean spaceBar) {
      float round = 6.0F;
      if (pressed) {
         int acc = HudStyleRenderer.getAccentColor();
         rectangle.render(
            ShapeProperties.create(matrix, x, y, w, h)
               .round(round)
               .thickness(1.0F)
               .outlineColor(acc)
               .color(ColorUtil.multAlpha(acc, 0.72F))
               .build()
         );
      } else {
         HudStyleRenderer.drawPanel(matrix, x, y, w, h, round);
      }

      int textCol = pressed ? 0xFFFFFFFF : HudStyleRenderer.getSubTextColor();
      if (spaceBar) {
         float barW = Math.min(24.0F, w * 0.42F);
         float barH = 2.0F;
         rectangle.render(
            ShapeProperties.create(matrix, x + (w - barW) * 0.5F, y + (h - barH) * 0.5F, barW, barH)
               .round(1.0F)
               .color(textCol)
               .build()
         );
      } else {
         FontRenderer font = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
         font.drawCenteredInRow(matrix, label, x, y, w, h, textCol);
      }
   }
}
