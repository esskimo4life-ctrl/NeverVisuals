package dev.nevervisuals.implement.features.modules.world;

import lombok.Generated;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class Time extends Module {
   private ValueSetting timeSetting = new ValueSetting("setting.worldtweaks.time.name", "setting.worldtweaks.time.desc").setValue(12.0F).range(0, 24);

   public static Time getInstance() {
      return Instance.get(Time.class);
   }

   public Time() {
      super("module.time.name", ModuleCategory.WORLD);
      this.setup(this.timeSetting);
   }

   @Generated
   public ValueSetting getTimeSetting() {
      return this.timeSetting;
   }
}
