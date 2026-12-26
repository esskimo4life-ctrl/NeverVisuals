package dev.nevervisuals.implement.features.modules.hud;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;

public final class BetterNear extends Module {
   public final ValueSetting radius = new ValueSetting("setting.betternear.radius.name", "setting.betternear.radius.desc")
      .setValue(64F).range(5F, 256F);
   public final ValueSetting maxPlayers = new ValueSetting("setting.betternear.maxplayers.name", "setting.betternear.maxplayers.desc")
      .setValue(6F).range(3F, 12F);

   public BetterNear() {
      super("module.betternear.name", ModuleCategory.HUD);
      setup(radius, maxPlayers, new ValueSetting("setting.betternear.draggablescale.name", "setting.betternear.draggablescale.desc")
         .setValue(1.0F).range(0.5F, 1.8F));
   }
}
