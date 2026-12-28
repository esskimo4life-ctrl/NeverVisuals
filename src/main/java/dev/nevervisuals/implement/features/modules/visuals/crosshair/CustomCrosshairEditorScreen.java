package dev.nevervisuals.implement.features.modules.visuals.crosshair;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Interactive 21x21 custom pixel crosshair editor (ported from LexoraVisuals).
 */
public class CustomCrosshairEditorScreen extends Screen {
   private final Screen parent;
   private int gridX;
   private int gridY;
   private int cellSize = 10;
   private boolean painting = false;
   private boolean paintValue = true;

   public CustomCrosshairEditorScreen(Screen parent) {
      super(Component.literal("Custom Crosshair Editor"));
      this.parent = parent;
      CustomCrosshairData.load();
   }

   @Override
   protected void init() {
      int n = CustomCrosshairData.GRID_SIZE;
      this.cellSize = Math.max(7, Math.min(13, (this.height - 110) / n));
      int total = n * this.cellSize;
      this.gridX = (this.width - total) / 2;
      this.gridY = (this.height - total) / 2 - 10;

      int btnY = this.gridY + total + 12;
      int bx = this.width / 2 - 155;
      this.addRenderableWidget(Button.builder(Component.literal("Classic"), b -> CustomCrosshairData.loadDefault()).bounds(bx, btnY, 58, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Dot"), b -> CustomCrosshairData.loadDot()).bounds(bx + 62, btnY, 48, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Corners"), b -> CustomCrosshairData.loadCorners()).bounds(bx + 114, btnY, 58, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Clear"), b -> CustomCrosshairData.clear()).bounds(bx + 176, btnY, 50, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Save"), b -> {
         CustomCrosshairData.save();
         this.onClose();
      }).bounds(bx + 230, btnY, 80, 20).build());
   }

   @Override
   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      g.fill(0, 0, this.width, this.height, 0xBB0A0B10);
      int n = CustomCrosshairData.GRID_SIZE;
      int total = n * this.cellSize;
      g.drawCenteredString(this.font, "Редактор прицела 21×21 (ЛКМ — рисовать, ПКМ — стереть)", this.width / 2, this.gridY - 20, 0xFFF4F4F7);
      g.fill(this.gridX - 3, this.gridY - 3, this.gridX + total + 3, this.gridY + total + 3, 0xEE141620);

      for (int y = 0; y < n; y++) {
         for (int x = 0; x < n; x++) {
            int cx = this.gridX + x * this.cellSize;
            int cy = this.gridY + y * this.cellSize;
            boolean center = (x == n / 2 && y == n / 2);
            int bg = center ? 0xFF283048 : (((x + y) & 1) == 0 ? 0xFF1A1D28 : 0xFF151822);
            g.fill(cx, cy, cx + this.cellSize - 1, cy + this.cellSize - 1, bg);
            if (CustomCrosshairData.MATRIX[y][x]) {
               g.fill(cx + 1, cy + 1, cx + this.cellSize - 2, cy + this.cellSize - 2, 0xFF38BDF8);
            }
         }
      }

      // Live 1:1 preview box to the right
      int px = this.gridX + total + 18;
      int py = this.gridY + total / 2 - 22;
      if (px + 44 < this.width) {
         g.fill(px, py, px + 44, py + 44, 0xCC11131A);
         g.drawCenteredString(this.font, "Preview", px + 22, py - 12, 0xFFA0A8C0);
         int ox = px + 11;
         int oy = py + 11;
         for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
               if (CustomCrosshairData.MATRIX[y][x]) {
                  g.fill(ox + x, oy + y, ox + x + 1, oy + y + 1, 0xFFFFFFFF);
               }
            }
         }
      }

      super.render(g, mouseX, mouseY, partialTick);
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
      if (this.minecraft != null) {
         this.minecraft.setScreen(this.parent);
      }
   }
}
