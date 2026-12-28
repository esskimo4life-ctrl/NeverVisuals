package dev.nevervisuals.implement.menu.styled;

import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.core.Main;
import dev.nevervisuals.implement.features.modules.client.ServerHelperUtil;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager.AutoMineState;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager.LiteEvent;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager.LiteVoting;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager.Snapshot;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager.VoteCandidate;
import dev.nevervisuals.implement.features.modules.hud.HolyWorldEvents;
import java.util.ArrayList;
import java.util.List;

/**
 * Interactive HolyWorld Lite Events, Death Mines & Votings tab inside BentoDockClickGui.
 */
public final class HolyWorldTabRenderer implements QuickImports {
   private static final String[] FILTERS = new String[]{"All", "Mines", "Rare+", "Votings"};
   private static final String[] FILTER_LABELS = new String[]{"Все", "Шахты", "Редкие+", "Голоса"};
   private static final String[] ANARCHIES = new String[]{"All", "1.21", "Solo", "Duo", "Trio", "Clan"};
   private static final String[] ANARCHY_LABELS = new String[]{"Все", "1.21", "Соло", "Дуо", "Трио", "Клан"};

   private static final int HIT_FILTER = 1;
   private static final int HIT_ANARCHY = 2;
   private static final int HIT_REFRESH = 3;
   private static final int HIT_TOGGLE_HUD = 4;
   private static final int HIT_COPY = 5;

   private record Hit(float x, float y, float w, float h, int kind, String payload) {
      boolean contains(double mx, double my) {
         return mx >= this.x && mx <= this.x + this.w && my >= this.y && my <= this.y + this.h;
      }
   }

   private final List<Hit> hits = new ArrayList<>();
   private String filter = "All";
   private String anarchy = "All";

   public void resetHits() {
      this.hits.clear();
   }

   public float render(Object matrix, float x, float y, float w, UiPalette p, double mx, double my) {
      HolyWorldApiManager api = HolyWorldApiManager.getInstance();
      api.ensurePolling(true);
      Snapshot snap = api.getSnapshot();

      FontRenderer pillFont = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
      FontRenderer titleFont = Fonts.getSize(12, Fonts.Type.INTER_BOLD);
      FontRenderer bodyFont = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);
      FontRenderer smallFont = Fonts.getSize(10, Fonts.Type.INTER_BOLD);

      float curY = y;

      // 1. Filter bar (category segmented pills + anarchy pills + refresh button)
      float px = x;
      float pillH = 18.0F;
      for (int i = 0; i < FILTERS.length; i++) {
         String id = FILTERS[i];
         String label = FILTER_LABELS[i];
         float pw = pillFont.getStringWidth(label) + 14.0F;
         boolean active = id.equals(this.filter);
         boolean hov = mx >= px && mx <= px + pw && my >= curY && my <= curY + pillH;
         rectangle.render(
            ShapeProperties.create(matrix, px, curY, pw, pillH)
               .round(6.0F)
               .thickness(0.65F)
               .outlineColor(active ? p.accent : (hov ? 0x38FFFFFF : p.ctrlBorder))
               .color(active ? p.accent : (hov ? UiPalette.lerp(p.ctrlBg, 0xFFFFFFFF, 0.08F) : p.ctrlBg))
               .build()
         );
         pillFont.drawCenteredInRow(matrix, label, px, curY, pw, pillH, active ? UiPalette.contrastText(p.accent) : p.textSecondary);
         this.hits.add(new Hit(px, curY, pw, pillH, HIT_FILTER, id));
         px += pw + 4.0F;
      }

      // Refresh button on right
      String refLabel = snap.loading() ? "..." : "Обновить";
      float refW = pillFont.getStringWidth(refLabel) + 16.0F;
      float refX = x + w - refW;
      boolean refHov = mx >= refX && mx <= refX + refW && my >= curY && my <= curY + pillH;
      p.drawControl(matrix, refX, curY, refW, pillH, 6.0F, refHov || snap.loading());
      pillFont.drawCenteredInRow(matrix, refLabel, refX, curY, refW, pillH, refHov || snap.loading() ? p.accent : p.textPrimary);
      this.hits.add(new Hit(refX, curY, refW, pillH, HIT_REFRESH, null));
      curY += pillH + 5.0F;

      // Second row: Anarchy pills + quick HUD toggle
      float ax = x;
      for (int i = 0; i < ANARCHIES.length; i++) {
         String id = ANARCHIES[i];
         String label = ANARCHY_LABELS[i];
         float pw = pillFont.getStringWidth(label) + 14.0F;
         boolean active = id.equals(this.anarchy);
         boolean hov = mx >= ax && mx <= ax + pw && my >= curY && my <= curY + 16.0F;
         rectangle.render(
            ShapeProperties.create(matrix, ax, curY, pw, 16.0F)
               .round(5.5F)
               .thickness(0.6F)
               .outlineColor(active ? UiPalette.withAlpha(p.accent, 0.85F) : p.ctrlBorder)
               .color(active ? UiPalette.withAlpha(p.accent, 0.24F) : (hov ? UiPalette.lerp(p.ctrlBg, 0xFFFFFFFF, 0.06F) : p.ctrlBg))
               .build()
         );
         pillFont.drawCenteredInRow(matrix, label, ax, curY, pw, 16.0F, active ? p.accent : p.textSecondary);
         this.hits.add(new Hit(ax, curY, pw, 16.0F, HIT_ANARCHY, id));
         ax += pw + 4.0F;
      }

      HolyWorldEvents hudMod = HolyWorldEvents.getInstance();
      boolean hudOn = hudMod != null && hudMod.isEnabled();
      String hudTxt = hudOn ? "HUD: ВКЛ" : "HUD: ВЫКЛ";
      float hudW = pillFont.getStringWidth(hudTxt) + 14.0F;
      float hudX = x + w - hudW;
      rectangle.render(
         ShapeProperties.create(matrix, hudX, curY, hudW, 16.0F)
            .round(5.5F)
            .thickness(0.6F)
            .outlineColor(hudOn ? p.accent : p.ctrlBorder)
            .color(hudOn ? UiPalette.withAlpha(p.accent, 0.24F) : p.ctrlBg)
            .build()
      );
      pillFont.drawCenteredInRow(matrix, hudTxt, hudX, curY, hudW, 16.0F, hudOn ? p.accent : p.textMuted);
      this.hits.add(new Hit(hudX, curY, hudW, 16.0F, HIT_TOGGLE_HUD, null));
      curY += 22.0F;

      // 2. Summary & Local AutoMine status card
      int minesCount = 0;
      for (LiteEvent ev : snap.events()) {
         if (ev.isMine()) {
            minesCount++;
         }
      }
      p.drawCard(matrix, x, curY, w, 28.0F, false, false);
      String stats;
      if (snap.error() != null && snap.events().isEmpty()) {
         stats = "Ошибка API: " + snap.error();
      } else if (snap.loading() && snap.events().isEmpty()) {
         stats = "Загрузка данных api.holyworld.me...";
      } else {
         stats = "Ивентов: " + snap.events().size() + "   ·   Шахт: " + minesCount + "   ·   Голосов: " + snap.votings().size();
      }
      bodyFont.drawLeftInRow(matrix, stats, x + 10.0F, curY, 28.0F, snap.error() != null ? 0xFFFF8888 : p.textSecondary);

      AutoMineState autoMine = api.getAutoMineState();
      String mineStr = autoMine != null
         ? "Автошахта (" + autoMine.rarity() + "): " + HolyWorldApiManager.formatCountdown(autoMine.nextResetMs())
         : "Автошахта: ждём чат лайта";
      float mw = smallFont.getStringWidth(mineStr);
      smallFont.drawLeftInRow(matrix, mineStr, x + w - 10.0F - mw, curY, 28.0F, autoMine != null ? p.accent : p.textMuted);
      curY += 35.0F;

      // 3. Content grid (2 columns)
      int cols = 2;
      float gap = 6.0F;
      float cardW = (w - gap) / cols;

      if ("Votings".equals(this.filter)) {
         List<LiteVoting> votings = new ArrayList<>();
         for (LiteVoting v : snap.votings()) {
            if (HolyWorldApiManager.matchesAnarchy(v.anarchyMode(), v.is121(), this.anarchy)) {
               votings.add(v);
            }
         }
         if (votings.isEmpty()) {
            p.drawCard(matrix, x, curY, w, 34.0F, false, false);
            bodyFont.drawCenteredInRow(matrix, "Сейчас нет активных голосований", x, curY, w, 34.0F, p.textMuted);
            return curY + 42.0F - y;
         }
         float[] colY = new float[]{curY, curY};
         for (int i = 0; i < votings.size(); i++) {
            LiteVoting v = votings.get(i);
            int col = i % cols;
            float cx = x + col * (cardW + gap);
            float cy = colY[col];
            int show = Math.min(4, v.candidates().size());
            float ch = 26.0F + show * 14.0F;
            boolean hov = mx >= cx && mx <= cx + cardW && my >= cy && my <= cy + ch;
            p.drawCard(matrix, cx, cy, cardW, ch, false, hov);

            titleFont.drawLeftInRow(matrix, v.shortServer(), cx + 9.0F, cy + 2.0F, 18.0F, p.accent);
            smallFont.drawLeftInRow(matrix, "Голосование", cx + cardW - 9.0F - smallFont.getStringWidth("Голосование"), cy + 2.0F, 18.0F, p.textMuted);
            rectangle.render(ShapeProperties.create(matrix, cx + 8.0F, cy + 21.0F, cardW - 16.0F, 0.55F).color(p.divider).build());

            float ry = cy + 24.0F;
            for (int j = 0; j < show; j++) {
               VoteCandidate c = v.candidates().get(j);
               String vs = String.valueOf(c.votes());
               float vw = smallFont.getStringWidth(vs);
               rectangle.render(ShapeProperties.create(matrix, cx + 9.0F, ry + 4.5F, 4.0F, 4.0F).round(2.0F).color(c.rarity().color).build());
               bodyFont.drawStringWithScroll(matrix, c.name(), cx + 16.0F, ry + 2.0F, cardW - vw - 30.0F, j == 0 ? p.textPrimary : p.textSecondary);
               smallFont.drawLeftInRow(matrix, vs, cx + cardW - 9.0F - vw, ry, 13.0F, j == 0 ? p.accent : p.textMuted);
               ry += 14.0F;
            }
            this.hits.add(new Hit(cx, cy, cardW, ch, HIT_COPY, v.serverName()));
            colY[col] += ch + gap;
         }
         return Math.max(colY[0], colY[1]) - y + 6.0F;
      }

      List<LiteEvent> filtered = new ArrayList<>();
      for (LiteEvent ev : snap.events()) {
         if (HolyWorldApiManager.matchesAnarchy(ev.anarchyMode(), ev.is121(), this.anarchy)
            && HolyWorldApiManager.matchesEventFilter(ev, this.filter)) {
            filtered.add(ev);
         }
      }

      if (filtered.isEmpty()) {
         p.drawCard(matrix, x, curY, w, 34.0F, false, false);
         String empty = snap.loading() ? "Загружаем активные ивенты..." : "Нет событий по выбранному фильтру";
         bodyFont.drawCenteredInRow(matrix, empty, x, curY, w, 34.0F, p.textMuted);
         return curY + 42.0F - y;
      }

      float cardH = 38.0F;
      for (int i = 0; i < filtered.size(); i++) {
         LiteEvent ev = filtered.get(i);
         int col = i % cols;
         int row = i / cols;
         float cx = x + col * (cardW + gap);
         float cy = curY + row * (cardH + gap);
         boolean hov = mx >= cx && mx <= cx + cardW && my >= cy && my <= cy + cardH;
         p.drawCard(matrix, cx, cy, cardW, cardH, ev.isMine(), hov);

         int stripCol = ev.isMine() ? 0xFFFF5E6C : ev.rarity().color;
         rectangle.render(ShapeProperties.create(matrix, cx + 1.0F, cy + 7.0F, 2.5F, cardH - 14.0F).round(1.25F).color(stripCol).build());

         float srvW = smallFont.getStringWidth(ev.shortServer());
         titleFont.drawStringWithScroll(matrix, ev.displayName(), cx + 10.0F, cy + 7.0F, Math.max(40.0F, cardW - srvW - 24.0F), p.textPrimary);
         smallFont.drawLeftInRow(matrix, ev.shortServer(), cx + cardW - 9.0F - srvW, cy + 4.0F, 16.0F, p.accent);

         String badge = ev.isMine() ? "Смертельная шахта" : ev.rareLabel();
         float bw = smallFont.getStringWidth(badge) + 10.0F;
         rectangle.render(
            ShapeProperties.create(matrix, cx + 10.0F, cy + 21.0F, bw, 11.5F)
               .round(3.5F)
               .color(UiPalette.withAlpha(stripCol, 0.18F))
               .build()
         );
         smallFont.drawCenteredInRow(matrix, badge, cx + 10.0F, cy + 21.0F, bw, 11.5F, stripCol);

         String hint = HolyWorldApiManager.formatElapsed(ev.firstSeenMs()) + " · копир.";
         smallFont.drawLeftInRow(matrix, hint, cx + cardW - 9.0F - smallFont.getStringWidth(hint), cy + 21.0F, 11.5F, hov ? p.textSecondary : p.textMuted);
         this.hits.add(new Hit(cx, cy, cardW, cardH, HIT_COPY, ev.serverName()));
      }

      int rows = (filtered.size() + cols - 1) / cols;
      return curY + rows * (cardH + gap) - y + 6.0F;
   }

   public boolean mouseClicked(double mx, double my, int button) {
      if (button != 0) {
         return false;
      }
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (!h.contains(mx, my)) {
            continue;
         }
         switch (h.kind) {
            case HIT_FILTER -> {
               this.filter = h.payload;
               return true;
            }
            case HIT_ANARCHY -> {
               this.anarchy = h.payload;
               return true;
            }
            case HIT_REFRESH -> {
               HolyWorldApiManager.getInstance().refreshNow();
               return true;
            }
            case HIT_TOGGLE_HUD -> {
               HolyWorldEvents mod = HolyWorldEvents.getInstance();
               if (mod != null) {
                  mod.switchState();
               }
               return true;
            }
            case HIT_COPY -> {
               if (h.payload != null && !h.payload.isEmpty()) {
                  mc.keyboardHandler.setClipboard(h.payload);
                  ServerHelperUtil.notifyShort("Скопировано: " + h.payload);
               }
               return true;
            }
            default -> {
            }
         }
      }
      return false;
   }
}
