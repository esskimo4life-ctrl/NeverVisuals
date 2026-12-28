package dev.nevervisuals.implement.features.modules.hud;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

/**
 * Lexora-inspired Dynamic Island pill at the top-center of the screen.
 */
public class DynamicIsland extends Module {
   public final BooleanSetting showTime = new BooleanSetting("setting.dynamicisland.time.name", "setting.dynamicisland.time.desc").setValue(true);
   public final BooleanSetting showFps = new BooleanSetting("setting.dynamicisland.fps.name", "setting.dynamicisland.fps.desc").setValue(true);
   public final BooleanSetting showPing = new BooleanSetting("setting.dynamicisland.ping.name", "setting.dynamicisland.ping.desc").setValue(true);
   public final BooleanSetting showPvpState = new BooleanSetting("setting.dynamicisland.pvp.name", "setting.dynamicisland.pvp.desc").setValue(true);
   public final BooleanSetting showNotifications = new BooleanSetting("setting.dynamicisland.notif.name", "setting.dynamicisland.notif.desc").setValue(true);
   public final ValueSetting draggableScale = new ValueSetting("setting.dynamicisland.draggablescale.name", "setting.dynamicisland.draggablescale.desc")
      .setValue(1.0F)
      .range(0.5F, 1.8F);

   public static DynamicIsland getInstance() {
      return Instance.get(DynamicIsland.class);
   }

   public DynamicIsland() {
      super("module.dynamicisland.name", ModuleCategory.HUD);
      this.setup(this.showTime, this.showFps, this.showPing, this.showPvpState, this.showNotifications, this.draggableScale);
   }
}
