package dev.nevervisuals.api;

import dev.nevervisuals.api.addon.AddonConfig;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.feature.draggable.DraggableRepository;
import dev.nevervisuals.api.feature.module.ModuleProvider;
import dev.nevervisuals.api.feature.module.ModuleRepository;
import dev.nevervisuals.api.notification.NotificationService;
import dev.nevervisuals.api.system.localization.LocalizationManager;

public interface NeverAPI {
   EventManager getEventManager();

   ModuleRepository getModuleRepository();

   DraggableRepository getDraggableRepository();

   ModuleProvider getModuleProvider();

   default NotificationService getNotifications() {
      return NotificationService.getInstance();
   }

   default AddonConfig getAddonConfig(String addonId) {
      return new AddonConfig(addonId);
   }

   default LocalizationManager getLocalizationManager() {
      return LocalizationManager.getInstance();
   }
}
