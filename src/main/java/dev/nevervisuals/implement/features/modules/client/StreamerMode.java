package dev.nevervisuals.implement.features.modules.client;

import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.render.TextFactoryEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.TextSetting;
import dev.nevervisuals.base.util.other.Instance;

public class StreamerMode extends Module {
   private final TextSetting customAlias = new TextSetting("setting.streamermode.alias.name", "setting.streamermode.alias.desc")
      .setText("Streamer")
      .setMax(16);
   private final BooleanSetting hideOthers = new BooleanSetting("setting.streamermode.others.name", "setting.streamermode.others.desc").setValue(false);
   private final BooleanSetting hideServerIp = new BooleanSetting("setting.streamermode.serverip.name", "setting.streamermode.serverip.desc").setValue(true);

   public static StreamerMode getInstance() {
      return Instance.get(StreamerMode.class);
   }

   public StreamerMode() {
      super("module.streamermode.name", ModuleCategory.CLIENT);
      this.setup(this.customAlias, this.hideOthers, this.hideServerIp);
   }

   @EventHandler
   public void onTextFactory(TextFactoryEvent event) {
      if (!this.isEnabled()) {
         return;
      }
      String alias = this.customAlias.getText();
      if (alias == null || alias.isEmpty()) {
         alias = "Streamer";
      }
      if (mc.getUser() != null) {
         String self = mc.getUser().getName();
         if (self != null && !self.isEmpty()) {
            event.replaceText(self, alias);
         }
      }
      if (this.hideServerIp.isValue()) {
         ServerData server = mc.getCurrentServer();
         if (server != null && server.ip != null && !server.ip.isEmpty()) {
            String fullIp = server.ip;
            event.replaceText(fullIp, "hidden.server");
            int colon = fullIp.indexOf(':');
            if (colon > 0) {
               event.replaceText(fullIp.substring(0, colon), "hidden.server");
            }
         }
      }
      if (this.hideOthers.isValue() && mc.getConnection() != null && mc.getUser() != null) {
         String self = mc.getUser().getName();
         for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
            String name = info.getProfile().name();
            if (name != null && !name.isEmpty() && !name.equals(self)) {
               event.replaceText(name, "Player");
            }
         }
      }
   }
}
