package dev.nevervisuals.implement.features.modules.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.base.util.other.Instance;

public class ToggleSneak extends Module {
   private boolean sneaking = false;

   public static ToggleSneak getInstance() {
      return Instance.get(ToggleSneak.class);
   }

   public ToggleSneak() {
      super("module.togglesneak.name", ModuleCategory.CLIENT);
      this.setup();
   }

   @Override
   public void deactivate() {
      super.deactivate();
      this.sneaking = false;
      if (mc.options != null) {
         mc.options.keyShift.setDown(false);
      }
   }

   @EventHandler
   public void onKey(KeyEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.screen != null) {
         return;
      }
      InputConstants.Key bound = mc.options.keyShift.getDefaultKey();
      if (event.action() == 1 && mc.options.keyShift.matches(new net.minecraft.client.input.KeyEvent(event.key(), 0, 0))) {
         this.sneaking = !this.sneaking;
         mc.options.keyShift.setDown(this.sneaking);
      } else if (bound != null && event.action() == 1 && event.key() == bound.getValue() && mc.options.keyShift.isUnbound()) {
         this.sneaking = !this.sneaking;
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.player == null) {
         return;
      }
      if (mc.screen == null && this.sneaking) {
         mc.options.keyShift.setDown(true);
      }
   }
}
