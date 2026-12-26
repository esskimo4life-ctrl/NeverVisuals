package dev.nevervisuals.implement.features.modules.client;

import java.io.File;
import lombok.Generated;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BindSetting;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.files.MenuBindFile;

public class KeyBind extends Module {
   private static final MenuBindFile menuBindFile = new MenuBindFile();
   public final BindSetting openMenuSetting = new BindSetting("setting.keybind.openmenu.name", "setting.keybind.openmenu.desc") {
      @Override
      public int getKey() {
         return KeyBind.menuBindFile.getMenuKey();
      }

      @Override
      public BindSetting setKey(int key) {
         super.setKey(key);
         KeyBind.menuBindFile.setMenuKey(key);

         try {
            File neverDir = new File("./NeverVisuals/files/");
            KeyBind.menuBindFile.saveToFile(neverDir);
         } catch (Exception e) {
            LoggerUtil.error("Failed save bind: " + e.getMessage());
         }

         return this;
      }
   };

   public static KeyBind getInstance() {
      return Instance.get(KeyBind.class);
   }

   public KeyBind() {
      super("module.keybind.name", ModuleCategory.CLIENT, false);
      this.openMenuSetting.setSaveToConfig(false);
      this.setup(this.openMenuSetting);
   }

   public int getMenuKey() {
      return menuBindFile.getMenuKey();
   }

   public static void reloadGlobalSettings() {
      try {
         File neverDir = new File("./NeverVisuals/files/");
         menuBindFile.loadFromFile(neverDir);
         LoggerUtil.info("Reloaded global menuBind setting from file");
      } catch (Exception e) {
         LoggerUtil.error("Failed to reload menuBind: " + e.getMessage());
      }
   }

   @Generated
   public BindSetting getOpenMenuSetting() {
      return this.openMenuSetting;
   }

   static {
      try {
         File neverDir = new File("./NeverVisuals/files/");
         menuBindFile.loadFromFile(neverDir);
         LoggerUtil.info("Loaded menuBind from file: " + menuBindFile.getMenuKey());
      } catch (Exception e) {
         LoggerUtil.error("Failed to load menuBind in static block: " + e.getMessage());
      }
   }
}
