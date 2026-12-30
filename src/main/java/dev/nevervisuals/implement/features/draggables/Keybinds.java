package dev.nevervisuals.implement.features.draggables;

import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.feature.module.Module;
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
import net.minecraft.resources.Identifier;

/**
 * 1:1 borderless Keybinds HUD: floating header pill + clean icon/name/muted-key rows.
 */
public final class Keybinds extends AbstractDraggable {
   private record Entry(String label, String key, Identifier icon) {}
   private final ArrayList<Entry> active = new ArrayList<>();

   public Keybinds() {
      super("Keybinds", 426, 72, 122, 42, true);
   }

   @Override
   public boolean visible() {
      return !active.isEmpty() || PlayerIntersectionUtil.isChatOrMenu(mc.screen);
   }

   @Override
   public void tick() {
      active.clear();
      var self = ModuleProvider.getInstance().get("keybinds");
      for (Module module : ModuleProvider.getInstance().getModules()) {
         if (module != self && module.isEnabled() && module.isCanBind() && module.getKey() > 0) {
            Identifier icon = UiIcons.forCategoryMenu(module.getCategory());
            active.add(new Entry(module.getVisibleName(), StringUtil.getBindName(module.getKey()), icon));
         }
      }
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      var matrix = context.pose();
      FontRenderer font = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);
      FontRenderer keyFont = Fonts.getSize(10, Fonts.Type.SF_BOLD);

      List<Entry> rows = active;
      if (rows.isEmpty() && PlayerIntersectionUtil.isChatOrMenu(mc.screen)) {
         rows = List.of(
            new Entry("TargetRender", "M", UiIcons.MENU_CAT_VISUALS),
            new Entry("FreeLook", "R", UiIcons.MENU_CAT_VISUALS)
         );
      }

      float headerH = HudStyleRenderer.getFramedHeaderHeight();
      float rowH = 15.5F;
      float width = 120.0F;
      for (var row : rows) {
         float kw = keyFont.getStringWidth(row.key);
         width = Math.max(width, 22.0F + font.getStringWidth(row.label) + 14.0F + kw + 9.0F);
      }
      float height = rows.isEmpty() ? headerH + 6.0F : headerH + 4.0F + rowH * rows.size() + 3.0F;
      setWidth((int) Math.ceil(width));
      setHeight((int) Math.ceil(height));

      HudStyleRenderer.drawList(matrix, getX(), getY(), width, height, "Keybinds", UiIcons.HUD_KEYBINDS);
      float y = getY() + headerH + 3.5F;
      int accent = HudStyleRenderer.getAccentColor();
      int textCol = HudStyleRenderer.getTextColor();
      int muted = HudStyleRenderer.getSubTextColor();
      for (var row : rows) {
         if (row.icon != null) {
            HudStyleRenderer.drawIcon(matrix, row.icon, getX() + 8.0F, y + (rowH - 8.5F) * 0.5F, 8.5F, 8.5F, accent);
         }
         font.drawLeftInRow(matrix, row.label, getX() + 20.5F, y, rowH, textCol);
         float kw = keyFont.getStringWidth(row.key);
         keyFont.drawLeftInRow(matrix, row.key, getX() + width - 9.0F - kw, y, rowH, muted);
         y += rowH;
      }
   }
}
