package dev.nevervisuals.implement.features.modules.client;

import lombok.Generated;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.file.impl.CurrentLanguageFile;
import dev.nevervisuals.api.system.localization.LocalizationManager;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.core.Main;

public class Language extends Module {
   private final SelectSetting languageSetting = new SelectSetting("setting.language.language.name", "setting.language.language.desc")
      .value("Русский", "English")
      .selected("Русский");

   public static Language getInstance() {
      return Instance.get(Language.class);
   }

   public Language() {
      super("module.language.name", ModuleCategory.CLIENT, false);
      this.setup(this.languageSetting);
      this.loadLanguageFromFile();
      this.languageSetting.onChange(value -> {
         this.updateLanguage();
         this.saveLanguageToFile();
      });
      this.updateLanguage();
   }

   private void loadLanguageFromFile() {
      try {
         CurrentLanguageFile languageFile = this.getCurrentLanguageFile();
         if (languageFile != null && languageFile.hasCurrentLanguage()) {
            String langCode = languageFile.getCurrentLanguage();

            String displayName = switch (langCode) {
               case "ru_ru" -> "Русский";
               default -> "English";
            };
            this.languageSetting.setSelected(displayName);
         }
      } catch (Exception e) {
         LoggerUtil.error("Failed to load language from file: " + e.getMessage());
      }
   }

   private void saveLanguageToFile() {
      try {
         CurrentLanguageFile languageFile = this.getCurrentLanguageFile();
         if (languageFile != null) {
            String selected = this.languageSetting.getSelected();

            String langCode = switch (selected) {
               case "Русский" -> "ru_ru";
               default -> "en_us";
            };
            languageFile.setCurrentLanguage(langCode);
         }
      } catch (Exception e) {
         LoggerUtil.error("Failed to save language to file: " + e.getMessage());
      }
   }

   private CurrentLanguageFile getCurrentLanguageFile() {
      try {
         return Main.getInstance()
            .getFileRepository()
            .getClientFiles()
            .stream()
            .filter(file -> file instanceof CurrentLanguageFile)
            .map(file -> (CurrentLanguageFile)file)
            .findFirst()
            .orElse(null);
      } catch (Exception e) {
         return null;
      }
   }

   private void updateLanguage() {
      String selected = this.languageSetting.getSelected();

      String langCode = switch (selected) {
         case "Русский" -> "ru_ru";
         default -> "en_us";
      };
      LocalizationManager.getInstance().setLanguage(langCode);
   }

   @Generated
   public SelectSetting getLanguageSetting() {
      return this.languageSetting;
   }
}
