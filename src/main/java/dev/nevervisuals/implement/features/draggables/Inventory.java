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
import dev.nevervisuals.implement.menu.styled.UiIcons;

/**
 * Multi-style Inventory HUD with rounded slots and used/27 badge.
 */
public class Inventory extends AbstractDraggable {
   private static final float SLOT = 18.0F;
   private final List<ItemStack> stacks = new ArrayList<>(36);
   private int usedCount = 0;
   private boolean cachedShowHeader = true;

   public Inventory() {
      super("Inventory", 390, 10, 172, 79, true);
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
         {
            for (int i = 0; i < 9; i++) this.stacks.add(mc.player.getInventory().getItem(i));
         }
         this.cachedShowHeader = dev.nevervisuals.implement.features.modules.hud.Inventory.getInstance().getShowHeader().isValue();
      }
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      Matrix3x2fStack matrix = context.pose();
      boolean showHeader = this.cachedShowHeader;
      float headerH = showHeader ? HudStyleRenderer.getFramedHeaderHeight() + 3.0F : 5.0F;
      float w = 172.0F;
      int rows = dev.nevervisuals.base.util.render.ModernHudStyle.active() ? 3 : 4;
      float h = headerH + rows * SLOT + 8;
      this.setWidth(Math.round(w));
      this.setHeight(Math.round(h));

      float x = this.getX();
      float y = this.getY();
      if (showHeader) {
         HudStyleRenderer.drawFramedPanel(matrix, x, y, w, h, "Inventory", this.usedCount + "/27", UiIcons.HUD_INVENTORY);
      } else {
         HudStyleRenderer.drawPanel(matrix, x, y, w, h, HudStyleRenderer.getDefaultRound());
      }

      for (int row = 0; row < rows; row++) {
         for (int col = 0; col < 9; col++) {
            float sx = x + 5.0F + col * SLOT;
            float sy = y + headerH + row * SLOT + (row == 3 ? 3 : 0);
            {
               int idx = row * 9 + col;
               int fill = idx < stacks.size() && !stacks.get(idx).isEmpty() ? 0x30FFFFFF : 0x42050A16;
               rectangle.render(ShapeProperties.create(matrix, sx + 0.5F, sy + 0.5F, 17, 17).round(2).color(fill).build());
            }
         }
      }

      HudRenderPipeline.getInstance().recordVanilla(() -> {
         for (int row = 0; row < rows; row++) {
            for (int col = 0; col < 9; col++) {
               int idx = row * 9 + col;
               if (idx < this.stacks.size()) {
                  ItemStack st = this.stacks.get(idx);
                  if (!st.isEmpty()) {
                     int ix = Math.round(x + 6.0F + col * SLOT);
                     int iy = Math.round(y + headerH + 1.0F + row * SLOT + (row == 3 ? 3 : 0));
                     context.renderItem(st, ix, iy);
                     context.renderItemDecorations(mc.font, st, ix, iy);
                  }
               }
            }
         }
      }, HudRenderPipeline.VanillaLayer.AFTER_BLUR);
   }
}
