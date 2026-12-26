package dev.nevervisuals.implement.features.modules.client;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.base.util.other.Instance;

public class BetterMinecraft extends Module {
   public final BooleanSetting smoothFov = new BooleanSetting("setting.bettermc.smoothfov.name", "setting.bettermc.smoothfov.desc").setValue(true);
   public final BooleanSetting cleanHud = new BooleanSetting("setting.bettermc.cleanhud.name", "setting.bettermc.cleanhud.desc").setValue(true);
   public final BooleanSetting fastChat = new BooleanSetting("setting.bettermc.fastchat.name", "setting.bettermc.fastchat.desc").setValue(true);

   public static BetterMinecraft getInstance() {
      return Instance.get(BetterMinecraft.class);
   }

   public BetterMinecraft() {
      super("module.betterminecraft.name", ModuleCategory.CLIENT);
      this.setup(this.smoothFov, this.cleanHud, this.fastChat);
   }
}
