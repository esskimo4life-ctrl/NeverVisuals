package dev.nevervisuals.api.feature.module;

import java.util.List;
import net.minecraft.ChatFormatting;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.feature.module.exception.ModuleException;
import dev.nevervisuals.api.system.logger.implement.ConsoleLogger;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.QuickLogger;

public class ModuleSwitcher implements QuickLogger, QuickImports {
   private final List<Module> modules;

   public ModuleSwitcher(List<Module> modules, EventManager eventManager) {
      this.modules = modules;
      eventManager.register(this);
   }

   @EventHandler
   public void onKey(KeyEvent event) {
      for (Module module : this.modules) {
         if (event.key() == module.getKey() && mc.screen == null) {
            try {
               this.handleModuleState(module, event.action());
            } catch (Exception e) {
               this.handleException(module.getVisibleName(), e);
            }
         }
      }
   }

   private void handleModuleState(Module module, int action) {
      if (module.getType() == 1 && action == 1) {
         module.switchState();
      }
   }

   private void handleException(String moduleName, Exception e) {
      ConsoleLogger consoleLogger = new ConsoleLogger();
      if (e instanceof ModuleException) {
         this.logDirect("[" + moduleName + "] " + ChatFormatting.RED + e.getMessage());
      } else {
         consoleLogger.log("Error in module " + moduleName + ": " + e.getMessage());
      }
   }
}
