package dev.nevervisuals.implement.features.modules.client;

import net.minecraft.client.gui.screens.DeathScreen;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class AutoRespawn extends Module {
   private final ValueSetting delaySeconds = new ValueSetting("setting.autorespawn.delay.name", "setting.autorespawn.delay.desc")
      .setValue(0.5F)
      .range(0.0F, 5.0F);

   private long deathScreenSinceMs = 0L;

   public static AutoRespawn getInstance() {
      return Instance.get(AutoRespawn.class);
   }

   public AutoRespawn() {
      super("module.autorespawn.name", ModuleCategory.CLIENT);
      this.setup(this.delaySeconds);
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.player == null) {
         this.deathScreenSinceMs = 0L;
         return;
      }
      if (mc.screen instanceof DeathScreen) {
         long now = System.currentTimeMillis();
         if (this.deathScreenSinceMs == 0L) {
            this.deathScreenSinceMs = now;
         }
         if (now - this.deathScreenSinceMs >= Math.round(this.delaySeconds.getValue() * 1000.0F)) {
            mc.player.respawn();
            mc.setScreen(null);
            this.deathScreenSinceMs = 0L;
         }
      } else {
         this.deathScreenSinceMs = 0L;
      }
   }
}
