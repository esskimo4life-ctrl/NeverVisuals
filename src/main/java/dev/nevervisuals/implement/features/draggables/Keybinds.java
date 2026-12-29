package dev.nevervisuals.implement.features.draggables;

import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.feature.module.ModuleProvider;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.other.StringUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Unified 1:1 obsidian Hot Keys HUD widget.
 */
public final class Keybinds extends AbstractDraggable {
   private record Entry(String label, String key) {}
   private final ArrayList<Entry> active = new ArrayList<>();

   public Keybinds() {
      super("Keybinds", 426, 72, 124, 42, true);
   }

   @Override
   public boolean visible() {
      return !active.isEmpty() || PlayerIntersectionUtil.isChatOrMenu(mc.screen);
   }

   @Override
   public void tick() {
      active.clear();
      var self = ModuleProvider.getInstance().get("keybinds");
      for (var module : ModuleProvider.getInstance().getModules()) {
         if (module != self && module.isEnabled() && module.isCanBind() && module.getKey() > 0)
            active.add(new Entry(module.getVisibleName(), StringUtil.getBindName(module.getKey())));
      }
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      var matrix = context.pose();
      FontRenderer font = Fonts.getSize(12, Fonts.Type.INTER_DEFAULT);
      FontRenderer keyFont = Fonts.getSize(10, Fonts.Type.INTER_BOLD);

      List<Entry> rows = active;
      if (rows.isEmpty() && PlayerIntersectionUtil.isChatOrMenu(mc.screen)) {
         rows = List.of(new Entry("Module Name", "KEY"));
      }

      float headerH = HudStyleRenderer.getFramedHeaderHeight();
      float rowH = 16.0F;
      float width = 124.0F;
      for (var row : rows) {
         float pillW = Math.max(24.0F, keyFont.getStringWidth(row.key) + 10.0F);
         width = Math.max(width, 16.0F + font.getStringWidth(row.label) + 12.0F + pillW + 8.0F);
      }
      float height = rows.isEmpty() ? headerH + 4.0F : headerH + 4.0F + rowH * rows.size() + 3.0F;
      setWidth((int) Math.ceil(width));
      setHeight((int) Math.ceil(height));

      HudStyleRenderer.drawList(matrix, getX(), getY(), width, height, "Hot Keys", UiIcons.HUD_KEYBINDS);
      float y = getY() + headerH + 3.5F;
      for (var row : rows) {
         font.drawLeftInRow(matrix, row.label, getX() + 8.5F, y, rowH, HudStyleRenderer.getTextColor());
         float pillW = Math.max(24.0F, keyFont.getStringWidth(row.key) + 10.0F);
         float pillH = 12.5F;
         float px = getX() + width - 8.0F - pillW;
         float py = y + (rowH - pillH) * 0.5F;
         HudStyleRenderer.drawSubCard(matrix, px, py, pillW, pillH, 4.0F);
         keyFont.drawCenteredInRow(matrix, row.key, px, py, pillW, pillH, 0xFFE2E5EC);
         y += rowH;
      }
   }
}
