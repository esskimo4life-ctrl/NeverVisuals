package dev.nevervisuals.implement.features.modules.client;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.TextSetting;
import dev.nevervisuals.base.util.other.Instance;

/**
 * Controls Discord Rich Presence status on desktop platforms.
 */
public class DiscordRpc extends Module {
   public static final String DEFAULT_APP_ID = "1582283642615627788";

   public final BooleanSetting showServer = new BooleanSetting("setting.discordrpc.showserver.name", "setting.discordrpc.showserver.desc")
      .setValue(true);
   public final BooleanSetting showNickname = new BooleanSetting("setting.discordrpc.shownickname.name", "setting.discordrpc.shownickname.desc")
      .setValue(false);
   public final BooleanSetting showTimer = new BooleanSetting("setting.discordrpc.showtimer.name", "setting.discordrpc.showtimer.desc")
      .setValue(true);
   public final TextSetting appId = new TextSetting("setting.discordrpc.appid.name", "setting.discordrpc.appid.desc")
      .setText(DEFAULT_APP_ID)
      .setMax(32);
   public final TextSetting largeImage = new TextSetting("setting.discordrpc.largeimage.name", "setting.discordrpc.largeimage.desc")
      .setText("logo")
      .setMax(256);
   public final TextSetting customDetails = new TextSetting("setting.discordrpc.details.name", "setting.discordrpc.details.desc")
      .setText("Never Visuals 1.21.11")
      .setMax(64);

   public static DiscordRpc getInstance() {
      return Instance.get(DiscordRpc.class);
   }

   public DiscordRpc() {
      super("module.discordrpc.name", ModuleCategory.CLIENT);
      this.setup(this.showServer, this.showNickname, this.showTimer, this.appId, this.largeImage, this.customDetails);
      this.setStateSilent(true);
   }
}
