package dev.nevervisuals.implement.features.modules.hud;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class Notifications extends Module {
   private final ValueSetting draggableScale = new ValueSetting("setting.notifications.draggablescale.name", "setting.notifications.draggablescale.desc")
      .setValue(0.85F)
      .range(0.5F, 1.8F);

   public static Notifications getInstance() {
      return Instance.get(Notifications.class);
   }

   public Notifications() {
      super("module.notifications.name", ModuleCategory.HUD);
      this.setup(this.draggableScale);
   }
}
