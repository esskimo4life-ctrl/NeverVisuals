package dev.nevervisuals.implement.features.modules.visuals;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.MultiSelectSetting;
import dev.nevervisuals.base.util.other.Instance;

public class NoRender extends Module {
   private final MultiSelectSetting elements = new MultiSelectSetting("setting.norender.elements.name", "setting.norender.elements.desc")
      .value("HurtCam", "ViewBob", "Fire", "Pumpkin", "WaterOverlay", "TotemOverlay", "Portal", "Vignette", "BossBar")
      .selected("HurtCam", "Pumpkin", "Portal");

   public static NoRender getInstance() {
      return Instance.get(NoRender.class);
   }

   public NoRender() {
      super("module.norender.name", ModuleCategory.VISUALS);
      this.setup(this.elements);
   }

   public boolean shouldCancel(String key) {
      return this.isEnabled() && this.elements.isSelected(key);
   }
}
