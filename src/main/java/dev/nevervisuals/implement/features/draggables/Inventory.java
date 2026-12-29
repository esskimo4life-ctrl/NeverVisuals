package dev.nevervisuals.implement.features.draggables;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.pipeline.HudRenderPipeline;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.base.util.render.ModernHudStyle;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import dev.nevervisuals.implement.menu.styled.UiPalette;

/**
 * Unified 1:1 obsidian 9x3 Inventory HUD with sleek rounded dark slots.
 */
public class Inventory extends AbstractDraggable {
   private static final int COLS = 9;
   private static final int ROWS = 3;
   private static final float SLOT = 16.5F;
   private static final float GAP = 2.0F;

   private final List<ItemStack> stacks = new ArrayList<>(27);
   private int usedCount = 0;
   private boolean cachedShowHeader = false;

   public Inventory() {
      super("Inventory", 390, 10, 174, 64, true);
   }

   @Override
   public boolean visible() {
      return this.usedCount > 0 || PlayerIntersectionUtil.isChatOrMenu(mc.screen);
   }

   @Override
   public void tick() {
      this.stacks.clear();
      this.usedCount = 0;
      if (mc.player != null) {
         for (int i = 9; i < 36; i++) {
            ItemStack st = mc.player.getInventory().getItem(i);
            this.stacks.add(st);
            if (!st.isEmpty()) {
               this.usedCount++;
            }
         }
         this.cachedShowHeader = dev.nevervisuals.implement.features.modules.hud.Inventory.getInstance().getShowHeader().isValue();
      }
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      Matrix3x2fStack matrix = context.pose();
      boolean showHeader = this.cachedShowHeader;
      boolean editing = PlayerIntersectionUtil.isChatOrMenu(mc.screen);
      float pad = 5.0F;
      float headerH = showHeader ? HudStyleRenderer.getFramedHeaderHeight() : 0.0F;
      float gridW = COLS * SLOT + (COLS - 1) * GAP;
      float gridH = ROWS * SLOT + (ROWS - 1) * GAP;
      float w = gridW + pad * 2.0F;
      float h = headerH + gridH + pad * 2.0F;
      this.setWidth(Math.round(w));
      this.setHeight(Math.round(h));

      float x = this.getX();
      float y = this.getY();
      if (showHeader) {
         HudStyleRenderer.drawFramedPanel(matrix, x, y, w, h, "Inventory", this.usedCount + "/27", UiIcons.HUD_INVENTORY);
      } else {
         HudStyleRenderer.drawPanel(matrix, x, y, w, h, 7.5F);
      }

      float gridY = y + headerH + pad;
      for (int row = 0; row < ROWS; row++) {
         for (int col = 0; col < COLS; col++) {
            float sx = x + pad + col * (SLOT + GAP);
            float sy = gridY + row * (SLOT + GAP);
            int idx = row * COLS + col;
            boolean occupied = idx < this.stacks.size() && !this.stacks.get(idx).isEmpty();
            rectangle.render(
               ShapeProperties.create(matrix, sx, sy, SLOT, SLOT)
                  .round(3.5F)
                  .thickness(0.55F)
                  .outlineColor(occupied ? UiPalette.lerp(ModernHudStyle.getSlotBorderColor(), HudStyleRenderer.getAccentColor(), 0.22F) : ModernHudStyle.getSlotBorderColor())
                  .color(occupied ? UiPalette.lerp(ModernHudStyle.getSlotColor(), 0xFFFFFFFF, 0.05F) : ModernHudStyle.getSlotColor())
                  .build()
            );
         }
      }

      if (!showHeader && editing) {
         HudStyleRenderer.drawDragHandle(matrix, x + w - 10.0F, y + h * 0.5F);
      }

      HudRenderPipeline.getInstance().recordVanilla(() -> {
         for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
               int idx = row * COLS + col;
               if (idx < this.stacks.size()) {
                  ItemStack st = this.stacks.get(idx);
                  if (!st.isEmpty()) {
                     float sx = x + pad + col * (SLOT + GAP);
                     float sy = gridY + row * (SLOT + GAP);
                     context.pose().pushMatrix();
                     context.pose().translate(sx + 1.0F, sy + 1.0F);
                     context.pose().scale(0.90F, 0.90F);
                     context.renderItem(st, 0, 0);
                     context.renderItemDecorations(mc.font, st, 0, 0);
                     context.pose().popMatrix();
                  }
               }
            }
         }
      }, HudRenderPipeline.VanillaLayer.AFTER_BLUR);
   }
}
