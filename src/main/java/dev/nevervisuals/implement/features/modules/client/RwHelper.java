package dev.nevervisuals.implement.features.modules.client;

import java.util.Locale;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.Items;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.chat.ReceiveChatMessageEvent;
import dev.nevervisuals.api.event.events.container.SetScreenEvent;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BindSetting;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.features.modules.client.ServerHelperUtil.QuickUseState;

public class RwHelper extends Module {
   private final BooleanSetting closePromoMenu = new BooleanSetting("setting.rwhelper.closepromo.name", "setting.rwhelper.closepromo.desc").setValue(false);
   private final BooleanSetting chatFilter = new BooleanSetting("setting.rwhelper.chatfilter.name", "setting.rwhelper.chatfilter.desc").setValue(false);
   private final BindSetting bindTrap = new BindSetting("setting.rwhelper.bindtrap.name", "setting.rwhelper.bindtrap.desc");
   private final BindSetting bindAntiFly = new BindSetting("setting.rwhelper.bindantifly.name", "setting.rwhelper.bindantifly.desc");

   private final QuickUseState quickUseState = new QuickUseState();

   public static RwHelper getInstance() {
      return Instance.get(RwHelper.class);
   }

   public RwHelper() {
      super("module.rwhelper.name", ModuleCategory.CLIENT);
      this.icon(dev.nevervisuals.implement.menu.styled.UiIcons.SERVER_REALLYWORLD);
      this.setup(this.closePromoMenu, this.chatFilter, this.bindTrap, this.bindAntiFly);
   }

   @EventHandler
   public void onSetScreen(SetScreenEvent event) {
      if (!this.isEnabled() || !this.closePromoMenu.isValue() || !(event.getScreen() instanceof AbstractContainerScreen<?> container)) {
         return;
      }
      String title = container.getTitle().getString().toLowerCase(Locale.ROOT);
      if (title.contains("акция") || title.contains("бонус") || title.contains("донат") || title.contains("подписк")) {
         event.setScreen(null);
      }
   }

   @EventHandler
   public void onChatReceive(ReceiveChatMessageEvent event) {
      if (!this.isEnabled() || !this.chatFilter.isValue() || event.getMessage() == null) {
         return;
      }
      String text = event.getMessage().getString().toLowerCase(Locale.ROOT);
      if (text.contains("vk.com/") || text.contains("t.me/") || text.contains("донат на сайте") || text.contains("промокод")) {
         event.cancel();
      }
   }

   @EventHandler
   public void onKey(KeyEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.level == null) {
         return;
      }
      if (this.bindTrap.getKey() != -1 && event.isKeyDown(this.bindTrap.getKey())) {
         ServerHelperUtil.triggerQuickUse(mc.player, s -> s.is(Items.NETHERITE_SCRAP), "Трапка", this.quickUseState);
      } else if (this.bindAntiFly.getKey() != -1 && event.isKeyDown(this.bindAntiFly.getKey())) {
         ServerHelperUtil.triggerQuickUse(mc.player, s -> s.is(Items.FIREWORK_STAR) || s.is(Items.FIRE_CHARGE), "Смерч / Анти-полёт", this.quickUseState);
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.player == null) {
         return;
      }
      ServerHelperUtil.tickQuickRestore(mc.player, this.quickUseState);
   }
}
