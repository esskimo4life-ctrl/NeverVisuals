package dev.nevervisuals.api.feature.module;

import dev.nevervisuals.api.system.localization.LocalizationManager;

public class ModuleDescription {
   public static String getDescription(String moduleName) {
      LocalizationManager localizationManager = LocalizationManager.getInstance();
      String descKey = moduleName;
      if (moduleName != null && moduleName.endsWith(".name")) {
         descKey = moduleName.substring(0, moduleName.length() - 5) + ".desc";
      } else if (moduleName != null && !moduleName.isEmpty() && !moduleName.contains(".")) {
         String fallbackKey = "module." + moduleName.toLowerCase(java.util.Locale.ROOT) + ".desc";
         String fallbackDesc = localizationManager.get(fallbackKey);
         if (!fallbackDesc.equals(fallbackKey)) {
            return fallbackDesc;
         }
      }

      String localizedDescription = localizationManager.get(descKey);
      return !localizedDescription.equals(descKey) ? localizedDescription : "";
   }

   public static String getDescription(Module module) {
      String localizationKey = module.getVisibleNameKey();
      String description = getDescription(localizationKey);
      if (description.isEmpty()) {
         description = getDescription(module.getName());
      }

      return description;
   }

   public static void setDescription(String moduleName, String description) {
   }

   public static boolean hasDescription(String moduleName) {
      String description = getDescription(moduleName);
      return !description.isEmpty();
   }
}
