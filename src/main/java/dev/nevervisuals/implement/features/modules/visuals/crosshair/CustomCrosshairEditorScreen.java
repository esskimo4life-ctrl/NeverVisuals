package dev.nevervisuals.implement.features.modules.visuals.crosshair;

import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.implement.menu.styled.NeverStyledScreen;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * Theme-synced interactive 21x21 custom pixel crosshair editor.
 */
public class CustomCrosshairEditorScreen extends NeverStyledScreen {
   private float gridX;
   private float gridY;
   private float cellSize = 10.0F;
   private boolean painting = false;
   private boolean paintValue = true;

   public CustomCrosshairEditorScreen(Screen parent) {
      super(parent, "Custom Crosshair Editor");
      CustomCrosshairData.load();
   }

   @Override
   protected void renderStyled(GuiGraphics g, UiPalette p, int mouseX, int mouseY, float partialTick) {
      this.computeWindow(380.0F, 314.0F);
      Object m = g.pose();
      this.drawWindowShell(m, p, "Редактор прицела", "Сетка 21×21 · ЛКМ — рисовать, ПКМ — стереть", UiIcons.OUTLINE_LAYERS);

      int n = CustomCrosshairData.GRID_SIZE;
      this.cellSize = 10.0F;
      float total = n * this.cellSize;
      this.gridX = this.winX + 20.0F;
      this.gridY = this.winY + 50.0F;

      // Grid container card
      p.drawCard(m, this.gridX - 6.0F, this.gridY - 6.0F, total + 12.0F, total + 12.0F, false, false);
      for (int y = 0; y < n; y++) {
         for (int x = 0; x < n; x++) {
            float cx = this.gridX + x * this.cellSize;
            float cy = this.gridY + y * this.cellSize;
            boolean center = (x == n / 2 && y == n / 2);
            boolean crossGuide = (x == n / 2 || y == n / 2);
            int bg = center
               ? UiPalette.withAlpha(p.accent, 0.30F)
               : (crossGuide ? 0x26FFFFFF : (((x + y) & 1) == 0 ? 0x16FFFFFF : 0x0CFFFFFF));
            rectangle.render(ShapeProperties.create(m, cx, cy, this.cellSize - 1.0F, this.cellSize - 1.0F).round(1.0F).color(bg).build());
            if (CustomCrosshairData.MATRIX[y][x]) {
               rectangle.render(
                  ShapeProperties.create(m, cx + 0.5F, cy + 0.5F, this.cellSize - 2.0F, this.cellSize - 2.0F)
                     .round(1.5F)
                     .color(p.accent)
                     .build()
               );
            }
         }
      }

      // Live 1:1 & 2:1 preview card on right
      float pvX = this.gridX + total + 20.0F;
      float pvW = (this.winX + this.winW - 14.0F) - pvX;
      float pvY = this.gridY - 6.0F;
      p.drawCard(m, pvX, pvY, pvW, total + 12.0F, false, false);
      Fonts.getSize(10, Fonts.Type.INTER_BOLD).drawCenteredInRow(m, "Предпросмотр", pvX, pvY + 6.0F, pvW, 14.0F, p.textSecondary);

      // 1x box
      float b1S = 44.0F;
      float b1X = pvX + (pvW - b1S) * 0.5F;
      float b1Y = pvY + 34.0F;
      rectangle.render(ShapeProperties.create(m, b1X, b1Y, b1S, b1S).round(7.0F).thickness(0.6F).outlineColor(p.ctrlBorder).color(0x88080A0F).build());
      float ox1 = b1X + (b1S - n) * 0.5F;
      float oy1 = b1Y + (b1S - n) * 0.5F;
      for (int y = 0; y < n; y++) {
         for (int x = 0; x < n; x++) {
            if (CustomCrosshairData.MATRIX[y][x]) {
               rectangle.render(ShapeProperties.create(m, ox1 + x, oy1 + y, 1.0F, 1.0F).color(0xFFFFFFFF).build());
            }
         }
      }
      Fonts.getSize(9, Fonts.Type.INTER_DEFAULT).drawCenteredInRow(m, "1× масштаб", pvX, b1Y + b1S + 4.0F, pvW, 12.0F, p.textMuted);

      // 2x box
      float b2S = 62.0F;
      float b2X = pvX + (pvW - b2S) * 0.5F;
      float b2Y = b1Y + b1S + 26.0F;
      rectangle.render(ShapeProperties.create(m, b2X, b2Y, b2S, b2S).round(7.0F).thickness(0.6F).outlineColor(p.ctrlBorder).color(0x88080A0F).build());
      float ox2 = b2X + (b2S - n * 2.0F) * 0.5F;
      float oy2 = b2Y + (b2S - n * 2.0F) * 0.5F;
      for (int y = 0; y < n; y++) {
         for (int x = 0; x < n; x++) {
            if (CustomCrosshairData.MATRIX[y][x]) {
               rectangle.render(ShapeProperties.create(m, ox2 + x * 2.0F, oy2 + y * 2.0F, 2.0F, 2.0F).color(p.accent).build());
            }
         }
      }
      Fonts.getSize(9, Fonts.Type.INTER_DEFAULT).drawCenteredInRow(m, "2× масштаб", pvX, b2Y + b2S + 4.0F, pvW, 12.0F, p.textMuted);

      // Bottom buttons row
      float btnY = this.winY + this.winH - 30.0F;
      float bx = this.winX + 14.0F;
      float gap = 5.0F;
      float innerW = this.winW - 28.0F;
      float bw = (innerW - gap * 4.0F) / 5.0F;
      this.drawPillButton(m, p, bx, btnY, bw, 20.0F, "Classic", false, false, CustomCrosshairData::loadDefault);
      this.drawPillButton(m, p, bx + (bw + gap), btnY, bw, 20.0F, "Dot", false, false, CustomCrosshairData::loadDot);
      this.drawPillButton(m, p, bx + (bw + gap) * 2.0F, btnY, bw, 20.0F, "Corners", false, false, CustomCrosshairData::loadCorners);
      this.drawPillButton(m, p, bx + (bw + gap) * 3.0F, btnY, bw, 20.0F, "Очистить", false, true, CustomCrosshairData::clear);
      this.drawPillButton(m, p, bx + (bw + gap) * 4.0F, btnY, bw, 20.0F, "Сохранить", true, false, () -> {
         CustomCrosshairData.save();
         this.onClose();
      });
   }

   private boolean applyPaint(double mx, double my, boolean value) {
      int n = CustomCrosshairData.GRID_SIZE;
      int gx = (int)((mx - this.gridX) / this.cellSize);
      int gy = (int)((my - this.gridY) / this.cellSize);
      if (gx >= 0 && gx < n && gy >= 0 && gy < n) {
         CustomCrosshairData.MATRIX[gy][gx] = value;
         return true;
      }
      return false;
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      if (event.button() == 0 || event.button() == 1) {
         this.paintValue = event.button() == 0;
         if (this.applyPaint(event.x(), event.y(), this.paintValue)) {
            this.painting = true;
            return true;
         }
      }
      return super.mouseClicked(event, doubleClick);
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
      if (this.painting) {
         this.applyPaint(event.x(), event.y(), this.paintValue);
         return true;
      }
      return super.mouseDragged(event, dx, dy);
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent event) {
      this.painting = false;
      return super.mouseReleased(event);
   }

   @Override
   public void onClose() {
      CustomCrosshairData.save();
      super.onClose();
   }
}
