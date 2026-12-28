package dev.nevervisuals.implement.features.modules.hud;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.chat.ReceiveChatMessageEvent;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager;
import dev.nevervisuals.implement.menu.MenuScreen;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import java.util.List;
import net.minecraft.resources.Identifier;

/**
 * HolyWorld Lite live events, death mines, votings and local AutoMine HUD module.
 */
public class HolyWorldEvents extends Module {
   public final SelectSetting filterMode = new SelectSetting("setting.holyworldevents.filter.name", "setting.holyworldevents.filter.desc")
      .value("All", "Mines", "Rare+", "Votings")
      .selected("All");

   public final SelectSetting anarchyFilter = new SelectSetting("setting.holyworldevents.anarchy.name", "setting.holyworldevents.anarchy.desc")
      .value("All", "1.21", "Solo", "Duo", "Trio", "Clan")
      .selected("All");

   public final BooleanSetting showVotings = new BooleanSetting("setting.holyworldevents.votings.name", "setting.holyworldevents.votings.desc")
      .setValue(true);

   public final BooleanSetting showAutoMine = new BooleanSetting("setting.holyworldevents.automine.name", "setting.holyworldevents.automine.desc")
      .setValue(true);

   public final ValueSetting maxRows = new ValueSetting("setting.holyworldevents.maxrows.name", "setting.holyworldevents.maxrows.desc")
      .setValue(6.0F)
      .range(2.0F, 12.0F)
      .setInteger(true);

   public final BooleanSetting notifyEvents = new BooleanSetting("setting.holyworldevents.notify.name", "setting.holyworldevents.notify.desc")
      .setValue(true);

   public final ValueSetting draggableScale = new ValueSetting("setting.holyworldevents.draggablescale.name", "setting.holyworldevents.draggablescale.desc")
      .setValue(1.0F)
      .range(0.5F, 1.8F);

   public static HolyWorldEvents getInstance() {
      return Instance.get(HolyWorldEvents.class);
   }

   public HolyWorldEvents() {
      super("module.holyworldevents.name", ModuleCategory.HUD);
      ButtonSetting openTab = new ButtonSetting("Открыть вкладку", "Открывает список ивентов и шахт HolyWorld Lite")
         .onClick(() -> MenuScreen.INSTANCE.openHolyWorldTab());
      this.setup(
         this.filterMode,
         this.anarchyFilter,
         this.showVotings,
         this.showAutoMine,
         this.maxRows,
         this.notifyEvents,
         openTab,
         this.draggableScale
      );
   }

   @Override
   public List<Identifier> getMenuIcons() {
      return List.of(UiIcons.SERVER_HOLYWORLD);
   }

   @Override
   public void activate() {
      HolyWorldApiManager.getInstance().ensurePolling(true);
      super.activate();
   }

   @EventHandler
   public void onTick(TickEvent e) {
      if (this.isEnabled()) {
         HolyWorldApiManager.getInstance().ensurePolling(true);
      }
   }

   @EventHandler
   public void onChat(ReceiveChatMessageEvent e) {
      if (e.getMessage() != null) {
         HolyWorldApiManager.getInstance().onChatMessage(e.getMessage().getString());
      }
   }
}
