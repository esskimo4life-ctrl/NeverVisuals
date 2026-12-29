package dev.nevervisuals.implement.features.draggables;

import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager.AutoMineState;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager.LiteEvent;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager.LiteVoting;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager.Snapshot;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Unified 1:1 obsidian Events HUD showing live HolyWorld Lite events, death mines, votings and AutoMine timer.
 */
public final class HolyWorldEvents extends AbstractDraggable {
   private record Row(String left, String sub, String right, int dotColor) {
   }

   private final List<Row> rows = new ArrayList<>();

   public HolyWorldEvents() {
      super("HolyWorldEvents", 10, 78, 166, 56, true);
   }

   @Override
   public boolean visible() {
      return !this.rows.isEmpty() || PlayerIntersectionUtil.isChatOrMenu(mc.screen);
   }

   @Override
   public void tick() {
      this.rows.clear();
      var mod = dev.nevervisuals.implement.features.modules.hud.HolyWorldEvents.getInstance();
      if (mod == null || !mod.isEnabled()) {
         return;
      }

      HolyWorldApiManager api = HolyWorldApiManager.getInstance();
      api.ensurePolling(true);
      Snapshot snap = api.getSnapshot();
      String filter = mod.filterMode.getSelected();
      String anarchy = mod.anarchyFilter.getSelected();
      int limit = Math.max(1, mod.maxRows.getInt());

      if (mod.showAutoMine.isValue()) {
         AutoMineState mine = api.getAutoMineState();
         if (mine != null) {
            this.rows.add(new Row(mine.dimension(), mine.rarity(), HolyWorldApiManager.formatCountdown(mine.nextResetMs()), HudStyleRenderer.getAccentColor()));
         }
      }

      if (!"Votings".equalsIgnoreCase(filter)) {
         for (LiteEvent ev : snap.events()) {
            if (this.rows.size() >= limit) {
               break;
            }
            if (!HolyWorldApiManager.matchesAnarchy(ev.anarchyMode(), ev.is121(), anarchy)) {
               continue;
            }
            if (!HolyWorldApiManager.matchesEventFilter(ev, filter)) {
               continue;
            }
            String sub = (!ev.isMine() && ev.rarity() != HolyWorldApiManager.Rarity.NORMAL) ? ev.rareLabel() : "";
            int color = ev.isMine() ? 0xFFFF5E6C : ev.rarity().color;
            this.rows.add(new Row(ev.displayName(), sub, ev.shortServer(), color));
         }
      }

      if (mod.showVotings.isValue() || "Votings".equalsIgnoreCase(filter)) {
         for (LiteVoting v : snap.votings()) {
            if (this.rows.size() >= limit) {
               break;
            }
            if (!HolyWorldApiManager.matchesAnarchy(v.anarchyMode(), v.is121(), anarchy) || v.candidates().isEmpty()) {
               continue;
            }
            var top = v.candidates().getFirst();
            this.rows.add(new Row("Голос: " + top.name(), "(" + top.votes() + ")", v.shortServer(), 0xFFA78BFA));
         }
      }
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      var matrix = context.pose();
      FontRenderer font = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);
      FontRenderer badgeFont = Fonts.getSize(10, Fonts.Type.SF_BOLD);

      List<Row> drawRows = this.rows;
      if (drawRows.isEmpty() && PlayerIntersectionUtil.isChatOrMenu(mc.screen)) {
         Snapshot snap = HolyWorldApiManager.getInstance().getSnapshot();
         if (snap.loading()) {
            drawRows = List.of(new Row("Загрузка API...", "", "...", HudStyleRenderer.getAccentColor()));
         } else {
            drawRows = List.of(
               new Row("Смертельная шахта", "15:00", "Дуо #22", 0xFFFF5E6C),
               new Row("Ценный груз", "16:45", "Трио #14", 0xFFFFC145),
               new Row("Шахта", "17:30", "Соло #5", HudStyleRenderer.getAccentColor())
            );
         }
      }

      float headerH = HudStyleRenderer.getFramedHeaderHeight();
      float rowH = 16.5F;
      float width = 162.0F;
      for (Row r : drawRows) {
         float lw = font.getStringWidth(r.left());
         float sw = r.sub().isEmpty() ? 0.0F : font.getStringWidth(" " + r.sub());
         float rw = r.right().isEmpty() ? 0.0F : Math.max(28.0F, badgeFont.getStringWidth(r.right()) + 10.0F);
         width = Math.max(width, 22.0F + lw + sw + (rw > 0.0F ? rw + 14.0F : 8.0F));
      }
      width = Math.min(264.0F, width);
      float height = drawRows.isEmpty() ? headerH + 4.0F : headerH + 4.0F + rowH * drawRows.size() + 3.0F;
      this.setWidth((int) Math.ceil(width));
      this.setHeight((int) Math.ceil(height));

      HudStyleRenderer.drawList(matrix, this.getX(), this.getY(), width, height, "Events", UiIcons.MENU_STAR);
      float y = this.getY() + headerH + 3.5F;
      int textCol = HudStyleRenderer.getTextColor();
      int subCol = HudStyleRenderer.getSubTextColor();
      int accentCol = HudStyleRenderer.getAccentColor();

      for (int i = 0; i < drawRows.size(); i++) {
         Row r = drawRows.get(i);
         float dotY = y + (rowH - 5.0F) * 0.5F;
         rectangle.render(
            ShapeProperties.create(matrix, this.getX() + 7.5F, dotY - 1.0F, 7.0F, 7.0F)
               .round(3.5F)
               .color(UiPalette.withAlpha(r.dotColor(), 0.24F))
               .build()
         );
         rectangle.render(
            ShapeProperties.create(matrix, this.getX() + 8.5F, dotY, 5.0F, 5.0F)
               .round(2.5F)
               .color(r.dotColor())
               .build()
         );
         float pillW = r.right().isEmpty() ? 0.0F : Math.max(28.0F, badgeFont.getStringWidth(r.right()) + 10.0F);
         float maxLeft = Math.max(30.0F, width - 22.0F - (pillW > 0.0F ? pillW + 10.0F : 4.0F));
         float lw = font.getStringWidth(r.left());
         font.drawStringWithScroll(matrix, r.left(), this.getX() + 18.0F, y + 4.2F, Math.min(maxLeft, lw + 2.0F), textCol);
         if (!r.sub().isEmpty() && lw + 8.0F < maxLeft) {
            font.drawLeftInRow(matrix, " " + r.sub(), this.getX() + 18.0F + lw, y, rowH, subCol);
         }
         if (pillW > 0.0F) {
            float pillH = 12.5F;
            float px = this.getX() + width - 7.5F - pillW;
            float py = y + (rowH - pillH) * 0.5F;
            boolean isFirst = (i == 0);
            HudStyleRenderer.drawBadge(matrix, px, py, pillW, pillH, 4.0F, isFirst);
            badgeFont.drawCenteredInRow(matrix, r.right(), px, py, pillW, pillH, isFirst ? UiPalette.contrastText(accentCol) : 0xFFEAE8F2);
         }
         y += rowH;
      }
   }
}
