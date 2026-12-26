package dev.nevervisuals.implement.features.draggables;

import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.feature.module.ModuleProvider;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.other.StringUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import java.util.ArrayList;
import net.minecraft.client.gui.GuiGraphics;

public final class Keybinds extends AbstractDraggable {
   private record Entry(String label, String key) {}
   private final ArrayList<Entry> active = new ArrayList<>();

   public Keybinds() {
      super("Keybinds", 426, 72, 110, 42, true);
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
      var font = Fonts.getSize(14, Fonts.Type.INTER_DEFAULT);
      float width = 110;
      for (var row : active) width = Math.max(width, 34 + font.getStringWidth(row.label) + font.getStringWidth(row.key));
      setWidth((int)Math.ceil(width));
      setHeight(active.isEmpty() ? 19 : 27 + 15 * active.size());
      HudStyleRenderer.drawList(matrix, getX(), getY(), width, getHeight(), "Keybinds", UiIcons.HUD_KEYBINDS);
      float y = getY() + 23;
      for (var row : active) {
         HudStyleRenderer.drawIcon(matrix, UiIcons.HUD_KEYBINDS, getX() + 7, y + 4, 7, 7, HudStyleRenderer.getAccentColor());
         font.drawLeftInRow(matrix, row.label, getX() + 20, y, 15, HudStyleRenderer.getTextColor());
         font.drawLeftInRow(matrix, row.key, getX() + width - 7 - font.getStringWidth(row.key), y, 15, 0xFFB7ADB2);
         y += 15;
      }
   }
}
