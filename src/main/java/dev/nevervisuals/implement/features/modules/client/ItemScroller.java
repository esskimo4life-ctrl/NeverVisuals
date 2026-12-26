package dev.nevervisuals.implement.features.modules.client;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class ItemScroller extends Module {
   public final ValueSetting delay = new ValueSetting("setting.itemscroller.delay.name", "setting.itemscroller.delay.desc")
      .setValue(8.0F)
      .range(0.0F, 10.0F);

   public static ItemScroller getInstance() {
      return Instance.get(ItemScroller.class);
   }

   public ItemScroller() {
      super("module.itemscroller.name", ModuleCategory.CLIENT);
      this.setup(this.delay);
   }
}
