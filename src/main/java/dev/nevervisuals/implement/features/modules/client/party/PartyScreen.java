package dev.nevervisuals.implement.features.modules.client.party;

import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.implement.features.modules.client.Party;
import dev.nevervisuals.implement.menu.styled.NeverStyledScreen;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * Theme-synced local Party Manager screen.
 */
public class PartyScreen extends NeverStyledScreen {
   private final Party party;
   private final TextField nameField;
   private final TextField nickField = new TextField("", "Ник игрока...", 24);
   private float scroll = 0.0F;
   private float maxScroll = 0.0F;

   public PartyScreen(Screen parent, Party party) {
      super(parent, "Party System");
      this.party = party;
      this.nameField = new TextField(party.getPartyName(), "Название пати...", 24);
   }

   @Override
   protected void renderStyled(GuiGraphics g, UiPalette p, int mouseX, int mouseY, float partialTick) {
      this.computeWindow(430.0F, 310.0F);
      Object m = g.pose();
      List<String> members = new ArrayList<>(this.party.getMembers());
      this.drawWindowShell(m, p, "Party System", "Локальная группа · Участников: " + members.size(), UiIcons.HUD_USER);

      float pad = 10.0F;
      float ix = this.winX + pad;
      float innerW = this.winW - pad * 2.0F;
      float y = this.winY + 46.0F;

      // Party name row
      float btnW = 104.0F;
      this.drawTextField(m, p, this.nameField, ix, y, innerW - btnW - 6.0F, 20.0F);
      this.drawPillButton(m, p, ix + innerW - btnW, y, btnW, 20.0F, "Создать / Имя", true, false, () -> {
         this.party.createParty(this.nameField.value);
         this.party.saveConfig();
      });
      y += 26.0F;

      // Add member row
      this.drawTextField(m, p, this.nickField, ix, y, innerW - btnW - 6.0F, 20.0F);
      this.drawPillButton(m, p, ix + innerW - btnW, y, btnW, 20.0F, "Добавить", false, false, () -> {
         if (this.party.addMember(this.nickField.value)) {
            this.nickField.value = "";
            this.party.saveConfig();
         }
      });
      y += 26.0F;

      // Action bar
      float gap = 5.0F;
      float aw = (innerW - gap * 3.0F) / 4.0F;
      this.drawPillButton(m, p, ix, y, aw, 20.0F, "Пинг тут", false, false, () -> {
         PartyWaypointManager.addPingAtLook("Ping", this.party.getMarkerColor(), this.party.getWaypointDuration());
         this.onClose();
      });
      this.drawPillButton(m, p, ix + (aw + gap), y, aw, 20.0F, "HELP!", false, true, () -> {
         PartyWaypointManager.addHelpCallout("HELP", this.party.getWaypointDuration());
         this.onClose();
      });
      this.drawPillButton(m, p, ix + (aw + gap) * 2.0F, y, aw, 20.0F, "Сброс меток", false, false, PartyWaypointManager::clearAll);
      this.drawPillButton(m, p, ix + (aw + gap) * 3.0F, y, aw, 20.0F, "Распустить", false, true, () -> {
         this.party.disbandParty();
         this.party.saveConfig();
      });
      y += 28.0F;

      // Member list card
      float nearH = 44.0F;
      float listH = (this.winY + this.winH - nearH - 12.0F) - y;
      p.drawCard(m, ix, y, innerW, listH, false, false);
      FontRenderer rowF = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      FontRenderer mutedF = Fonts.getSize(10, Fonts.Type.INTER_DEFAULT);

      if (members.isEmpty()) {
         mutedF.drawCenteredInRow(m, "Список участников пуст — добавьте друзей выше или снизу", ix, y, innerW, listH, p.textMuted);
      } else {
         float rowH = 22.0F;
         this.maxScroll = Math.max(0.0F, members.size() * (rowH + 3.0F) - (listH - 10.0F));
         this.scroll = Mth.clamp(this.scroll, 0.0F, this.maxScroll);
         this.pushScissor(m, ix + 4.0F, y + 4.0F, innerW - 8.0F, listH - 8.0F);
         for (int i = 0; i < members.size(); i++) {
            String mem = members.get(i);
            float ry = y + 6.0F + i * (rowH + 3.0F) - this.scroll;
            rectangle.render(ShapeProperties.create(m, ix + 6.0F, ry, innerW - 12.0F, rowH).round(5.5F).color(p.ctrlBg).build());
            rectangle.render(ShapeProperties.create(m, ix + 13.0F, ry + 8.5F, 5.0F, 5.0F).round(2.5F).color(p.accent).build());
            rowF.drawLeftInRow(m, mem, ix + 24.0F, ry, rowH, p.textPrimary);
            this.drawPillButton(m, p, ix + innerW - 30.0F, ry + 2.5F, 20.0F, 17.0F, "×", false, true, () -> {
               this.party.removeMember(mem);
               this.party.saveConfig();
            });
         }
         this.popScissor();
      }

      // Quick-add nearby players strip
      float qy = this.winY + this.winH - nearH - 6.0F;
      mutedF.drawString(m, "Быстро добавить рядом:", ix, qy, p.textMuted);
      float qx = ix;
      int added = 0;
      if (this.minecraft != null && this.minecraft.level != null && this.minecraft.player != null) {
         for (Player pl : this.minecraft.level.players()) {
            if (pl == this.minecraft.player || added >= 4) continue;
            String nm = pl.getName().getString();
            if (this.party.isPartyMember(nm)) continue;
            float cw = Math.min(96.0F, Fonts.getSize(10, Fonts.Type.INTER_BOLD).getStringWidth("+ " + nm) + 14.0F);
            if (qx + cw > ix + innerW) break;
            this.drawPillButton(m, p, qx, qy + 13.0F, cw, 19.0F, "+ " + nm, false, false, () -> {
               this.party.addMember(nm);
               this.party.saveConfig();
            });
            qx += cw + 5.0F;
            added++;
         }
      }
      if (added == 0) {
         mutedF.drawLeftInRow(m, "Нет игроков рядом", ix, qy + 13.0F, 19.0F, p.textMuted);
      }
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double hx, double vy) {
      this.scroll = Mth.clamp(this.scroll - (float)vy * 22.0F, 0.0F, this.maxScroll);
      return true;
   }
}
