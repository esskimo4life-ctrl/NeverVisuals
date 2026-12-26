package dev.nevervisuals.implement.features.modules.visuals;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BindSetting;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.features.modules.visuals.stylehub.StyleHubScreen;

public final class StyleHub extends Module {
   public final ButtonSetting openMenuBtn = new ButtonSetting("setting.stylehub.menu.name", "setting.stylehub.menu.desc")
      .setButtonName("Открыть")
      .onClick(StyleHubScreen::openFromClickGui);

   public final BindSetting menuBind = new BindSetting("setting.stylehub.bind.name", "setting.stylehub.bind.desc")
      .setKey(-1);

   public final SelectSetting swordTarget = new SelectSetting("setting.stylehub.swordtarget.name", "setting.stylehub.swordtarget.desc")
      .value("Оба меча", "Незеритовый", "Алмазный")
      .selected("Оба меча");

   public final BooleanSetting enableTalismans = new BooleanSetting("setting.stylehub.talismans.name", "setting.stylehub.talismans.desc")
      .setValue(true);

   public final BooleanSetting enableInventory = new BooleanSetting("setting.stylehub.inventory.name", "setting.stylehub.inventory.desc")
      .setValue(true);

   public final BooleanSetting hideVanillaSkyObjects = new BooleanSetting("Скрывать солнце и луну", "Скрывать ванильное солнце, луну и звёзды при активном небе StyleHub")
      .setValue(true);

   public StyleHub() {
      super("module.stylehub.name", ModuleCategory.VISUALS);
      this.setup(this.openMenuBtn, this.menuBind, this.swordTarget, this.enableTalismans, this.enableInventory, this.hideVanillaSkyObjects);
   }

   public static StyleHub getInstance() {
      return Instance.get(StyleHub.class);
   }

   public static boolean isActive() {
      StyleHub mod = getInstance();
      return mod != null && mod.isEnabled();
   }

   @EventHandler
   public void onKey(KeyEvent event) {
      if (this.menuBind.getKey() > 0 && mc.screen == null && event.isKeyDown(this.menuBind.getKey())) {
         StyleHubScreen.openStandalone();
      }
   }
}
