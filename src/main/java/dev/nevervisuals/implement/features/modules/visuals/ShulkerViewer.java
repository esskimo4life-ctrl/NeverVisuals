package dev.nevervisuals.implement.features.modules.visuals;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.HudStyleRenderer;

public class ShulkerViewer extends Module {
   public static ShulkerViewer getInstance() {
      return Instance.get(ShulkerViewer.class);
   }

   public ShulkerViewer() {
      super("module.shulkerviewer.name", ModuleCategory.VISUALS);
      this.setup();
   }

   public void renderPreview(GuiGraphics context, ItemStack stack, int mouseX, int mouseY) {
      if (!this.isEnabled() || stack == null || stack.isEmpty()) {
         return;
      }
      if (!(stack.getItem() instanceof BlockItem blockItem) || !(blockItem.getBlock() instanceof ShulkerBoxBlock)) {
         return;
      }

      ItemContainerContents contents = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
      NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
      contents.copyInto(items);

      int cols = 9;
      int rows = 3;
      int slotSize = 18;
      int pad = 6;
      int width = cols * slotSize + pad * 2;
      int height = rows * slotSize + pad * 2 + 12;

      int screenW = context.guiWidth();
      int screenH = context.guiHeight();
      int x = Math.min(screenW - width - 6, mouseX + 12);
      int y = Math.max(6, Math.min(screenH - height - 6, mouseY - height - 10));

      HudStyleRenderer.drawPanel(context.pose(), x, y, width, height, 6.0F);
      String title = stack.getHoverName().getString();
      if (title.length() > 24) {
         title = title.substring(0, 23) + "…";
      }
      context.drawString(mc.font, title, x + pad, y + 4, ColorUtil.getClientColor());

      int gridX = x + pad;
      int gridY = y + 14;
      for (int r = 0; r < rows; r++) {
         for (int c = 0; c < cols; c++) {
            int sx = gridX + c * slotSize;
            int sy = gridY + r * slotSize;
            context.fill(sx + 1, sy + 1, sx + slotSize - 1, sy + slotSize - 1, 0x3A000000);
            int idx = r * cols + c;
            if (idx < items.size()) {
               ItemStack item = items.get(idx);
               if (!item.isEmpty()) {
                  context.renderItem(item, sx + 1, sy + 1);
                  context.renderItemDecorations(mc.font, item, sx + 1, sy + 1);
               }
            }
         }
      }
   }
}
