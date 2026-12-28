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
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Draggable HUD list showing live HolyWorld Lite events, death mines, votings and AutoMine timer.
 */
public final class HolyWorldEvents extends AbstractDraggable {
   private record Row(String left, String right, int dotColor) {
   }

   private final List<Row> rows = new ArrayList<>();

   public HolyWorldEvents() {
      super("HolyWorldEvents", 10, 78, 152, 48, true);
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
            String left = mine.dimension() + " · " + mine.rarity();
            this.rows.add(new Row(left, HolyWorldApiManager.formatCountdown(mine.nextResetMs()), HudStyleRenderer.getAccentColor()));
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
            String label = ev.displayName();
            if (!ev.isMine() && ev.rarity() != HolyWorldApiManager.Rarity.NORMAL) {
               label += " · " + ev.rareLabel();
            }
            int color = ev.isMine() ? 0xFFFF5E6C : ev.rarity().color;
            this.rows.add(new Row(label, ev.shortServer(), color));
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
            this.rows.add(new Row("Голос: " + top.name() + " (" + top.votes() + ")", v.shortServer(), 0xFFA78BFA));
         }
      }
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      var matrix = context.pose();
      FontRenderer font = Fonts.getSize(13, Fonts.Type.INTER_DEFAULT);
      FontRenderer rightFont = Fonts.getSize(12, Fonts.Type.INTER_BOLD);

      List<Row> drawRows = this.rows;
      if (drawRows.isEmpty() && PlayerIntersectionUtil.isChatOrMenu(mc.screen)) {
         Snapshot snap = HolyWorldApiManager.getInstance().getSnapshot();
         if (snap.loading()) {
            drawRows = List.of(new Row("Загрузка API...", "", HudStyleRenderer.getAccentColor()));
         } else {
            drawRows = List.of(
               new Row("Смертельная шахта", "Дуо #22", 0xFFFF5E6C),
               new Row("Ценный груз · Взрывной", "Трио #14", 0xFFFFC145)
            );
         }
      }

      float width = 148.0F;
      for (Row r : drawRows) {
         float lw = font.getStringWidth(r.left());
         float rw = rightFont.getStringWidth(r.right());
         width = Math.max(width, 28.0F + lw + (rw > 0.0F ? rw + 12.0F : 0.0F));
      }
      width = Math.min(260.0F, width);
      float rowH = 14.5F;
      this.setWidth((int) Math.ceil(width));
      this.setHeight(drawRows.isEmpty() ? 19 : Math.round(25.0F + rowH * drawRows.size()));

      HudStyleRenderer.drawList(matrix, this.getX(), this.getY(), width, this.getHeight(), "HolyWorld Lite", UiIcons.SERVER_HOLYWORLD);
      float y = this.getY() + 22.0F;
      int textCol = HudStyleRenderer.getTextColor();
      int accentCol = HudStyleRenderer.getAccentColor();
      for (Row r : drawRows) {
         rectangle.render(
            ShapeProperties.create(matrix, this.getX() + 7.5F, y + (rowH - 5.0F) * 0.5F, 5.0F, 5.0F)
               .round(2.5F)
               .color(r.dotColor())
               .build()
         );
         float rw = rightFont.getStringWidth(r.right());
         float maxLeft = Math.max(30.0F, width - 24.0F - (rw > 0.0F ? rw + 8.0F : 0.0F));
         font.drawStringWithScroll(matrix, r.left(), this.getX() + 16.0F, y + 3.5F, maxLeft, textCol);
         if (!r.right().isEmpty()) {
            rightFont.drawLeftInRow(matrix, r.right(), this.getX() + width - 7.0F - rw, y, rowH, accentCol);
         }
         y += rowH;
      }
   }
}
