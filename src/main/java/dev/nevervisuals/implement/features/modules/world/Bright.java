package dev.nevervisuals.implement.features.modules.world;

import lombok.Generated;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class Bright extends Module {
   private ValueSetting brightSetting = new ValueSetting("setting.worldtweaks.bright.name", "setting.worldtweaks.bright.desc").setValue(1.0F).range(0.0F, 1.0F);

   public static Bright getInstance() {
      return Instance.get(Bright.class);
   }

   public Bright() {
      super("module.bright.name", ModuleCategory.WORLD);
      this.setup(this.brightSetting);
   }

   @Generated
   public ValueSetting getBrightSetting() {
      return this.brightSetting;
   }
}
