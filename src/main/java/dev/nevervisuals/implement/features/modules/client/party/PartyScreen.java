package dev.nevervisuals.implement.features.modules.client.party;

import dev.nevervisuals.implement.features.modules.client.Party;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * Local Party management screen (create/disband, add/remove members, quick-add nearby players, waypoints & pings).
 */
public class PartyScreen extends Screen {
   private final Screen parent;
   private final Party party;
   private EditBox nickInput;
   private EditBox nameInput;
   private int scrollOffset = 0;

   public PartyScreen(Screen parent, Party party) {
      super(Component.literal("Party System (Local)"));
      this.parent = parent;
      this.party = party;
   }

   @Override
   protected void init() {
      int cx = this.width / 2;
      int top = 36;

      this.nameInput = new EditBox(this.font, cx - 150, top, 180, 20, Component.literal("Party Name"));
      this.nameInput.setValue(this.party.getPartyName());
      this.addRenderableWidget(this.nameInput);

      this.addRenderableWidget(Button.builder(Component.literal("Создать/Имя"), b -> {
         this.party.createParty(this.nameInput.getValue());
         this.party.saveConfig();
      }).bounds(cx + 36, top, 114, 20).build());

      this.nickInput = new EditBox(this.font, cx - 150, top + 28, 180, 20, Component.literal("Ник игрока"));
      this.addRenderableWidget(this.nickInput);

      this.addRenderableWidget(Button.builder(Component.literal("Добавить"), b -> {
         if (this.party.addMember(this.nickInput.getValue())) {
            this.nickInput.setValue("");
            this.party.saveConfig();
            this.rebuildWidgets();
         }
      }).bounds(cx + 36, top + 28, 114, 20).build());

      // Action bar
      int actY = top + 56;
      this.addRenderableWidget(Button.builder(Component.literal("Пинг тут"), b -> {
         PartyWaypointManager.addPingAtLook("Ping", this.party.getMarkerColor(), this.party.getWaypointDuration());
         this.onClose();
      }).bounds(cx - 150, actY, 72, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("HELP!"), b -> {
         PartyWaypointManager.addHelpCallout("HELP", this.party.getWaypointDuration());
         this.onClose();
      }).bounds(cx - 74, actY, 56, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Сброс меток"), b -> PartyWaypointManager.clearAll())
         .bounds(cx - 14, actY, 84, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Распустить"), b -> {
         this.party.disbandParty();
         this.party.saveConfig();
         this.rebuildWidgets();
      }).bounds(cx + 74, actY, 76, 20).build());

      // Member list remove buttons
      int listY = actY + 34;
      List<String> members = new ArrayList<>(this.party.getMembers());
      for (int i = 0; i < Math.min(8, members.size() - this.scrollOffset); i++) {
         String m = members.get(i + this.scrollOffset);
         int ry = listY + i * 22;
         this.addRenderableWidget(Button.builder(Component.literal("✕"), b -> {
            this.party.removeMember(m);
            this.party.saveConfig();
            this.rebuildWidgets();
         }).bounds(cx + 126, ry, 24, 18).build());
      }

      // Quick-add nearby players row
      if (this.minecraft != null && this.minecraft.level != null && this.minecraft.player != null) {
         int qx = cx - 150;
         int qy = this.height - 54;
         int added = 0;
         for (Player p : this.minecraft.level.players()) {
            if (p == this.minecraft.player || added >= 4) {
               continue;
            }
            String nm = p.getName().getString();
            if (this.party.isPartyMember(nm)) {
               continue;
            }
            this.addRenderableWidget(Button.builder(Component.literal("+ " + nm), b -> {
               this.party.addMember(nm);
               this.party.saveConfig();
               this.rebuildWidgets();
            }).bounds(qx, qy, 72, 18).build());
            qx += 76;
            added++;
         }
      }

      this.addRenderableWidget(Button.builder(Component.literal("Закрыть"), b -> this.onClose())
         .bounds(cx - 50, this.height - 28, 100, 20).build());
   }

   @Override
   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      g.fill(0, 0, this.width, this.height, 0xBB0A0B10);
      int cx = this.width / 2;
      g.drawCenteredString(this.font, "§bParty System §7(локальный режим — без внешнего сервера)", cx, 14, 0xFFF4F4F7);

      int listY = 126;
      List<String> members = this.party.getMembers();
      g.drawString(this.font, "Участники (" + members.size() + "):", cx - 150, listY - 11, 0xFFC0C8DC);
      if (members.isEmpty()) {
         g.drawString(this.font, "§7Список пуст. Добавьте друзей выше или кнопками снизу.", cx - 150, listY + 4, 0xFF9098B0);
      } else {
         for (int i = 0; i < Math.min(8, members.size() - this.scrollOffset); i++) {
            String m = members.get(i + this.scrollOffset);
            int ry = listY + i * 22;
            g.fill(cx - 150, ry, cx + 122, ry + 18, 0xAA161924);
            g.drawString(this.font, m, cx - 144, ry + 5, 0xFFF4F4F7);
         }
      }

      g.drawString(this.font, "§7Быстро добавить рядом:", cx - 150, this.height - 66, 0xFFA0A8C0);
      super.render(g, mouseX, mouseY, partialTick);
   }

   @Override
   public void onClose() {
      if (this.minecraft != null) {
         this.minecraft.setScreen(this.parent);
      }
   }
}
