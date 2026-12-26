package dev.nevervisuals.implement.features.modules.hud;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;

public final class Keybinds extends Module {
   public Keybinds() {
      super("module.keybinds.name", ModuleCategory.HUD);
      setup(new ValueSetting("setting.keybinds.draggablescale.name", "setting.keybinds.draggablescale.desc")
         .setValue(1.0F).range(0.5F, 1.8F));
   }
}
