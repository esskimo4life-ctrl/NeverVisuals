package dev.nevervisuals.implement.features.modules.client;

import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class AutoReconnect extends Module {
   private final ValueSetting delaySeconds = new ValueSetting("setting.autoreconnect.delay.name", "setting.autoreconnect.delay.desc")
      .setValue(5.0F)
      .range(1, 30);

   private ServerData lastServer;
   private long disconnectedAtMs = 0L;
   private boolean reconnecting = false;

   public static AutoReconnect getInstance() {
      return Instance.get(AutoReconnect.class);
   }

   public AutoReconnect() {
      super("module.autoreconnect.name", ModuleCategory.CLIENT);
      this.setup(this.delaySeconds);
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled()) {
         this.disconnectedAtMs = 0L;
         this.reconnecting = false;
         return;
      }

      ServerData current = mc.getCurrentServer();
      if (current != null && mc.level != null) {
         this.lastServer = current;
         this.disconnectedAtMs = 0L;
         this.reconnecting = false;
         return;
      }

      if (mc.screen instanceof DisconnectedScreen && this.lastServer != null && !this.reconnecting) {
         long now = System.currentTimeMillis();
         if (this.disconnectedAtMs == 0L) {
            this.disconnectedAtMs = now;
         }
         if (now - this.disconnectedAtMs >= Math.round(this.delaySeconds.getValue() * 1000.0F)) {
            this.reconnecting = true;
            this.disconnectedAtMs = 0L;
            ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(this.lastServer.ip), this.lastServer, false, null);
         }
      } else if (!(mc.screen instanceof DisconnectedScreen)) {
         this.disconnectedAtMs = 0L;
      }
   }
}
