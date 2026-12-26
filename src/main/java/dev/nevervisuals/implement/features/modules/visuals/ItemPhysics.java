package dev.nevervisuals.implement.features.modules.visuals;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class ItemPhysics extends Module {
   public final SelectSetting mode = new SelectSetting("setting.itemphysics.mode.name", "setting.itemphysics.mode.desc")
      .value("Flat", "Spin", "Never", "Never 2")
      .selected("Flat");
   public final ValueSetting spinSpeed = new ValueSetting("setting.itemphysics.spin.name", "setting.itemphysics.spin.desc")
      .setValue(1.0F)
      .range(0.0F, 3.0F);
   public final ValueSetting scale = new ValueSetting("setting.itemphysics.scale.name", "setting.itemphysics.scale.desc")
      .setValue(1.0F)
      .range(0.6F, 1.6F);

   public static ItemPhysics getInstance() {
      return Instance.get(ItemPhysics.class);
   }

   public ItemPhysics() {
      super("module.itemphysics.name", ModuleCategory.VISUALS);
      this.setup(this.mode, this.spinSpeed, this.scale);
   }
}
