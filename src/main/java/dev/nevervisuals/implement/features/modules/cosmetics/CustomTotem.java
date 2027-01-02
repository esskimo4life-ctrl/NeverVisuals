package dev.nevervisuals.implement.features.modules.cosmetics;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

/**
 * Replaces the flat 2D Totem of Undying in hand with a steady, high-detail static 3D figurine.
 * Zero bobbing, zero continuous spinning, respects StyleHub talismans and custom item models.
 */
public class CustomTotem extends Module {
   public final SelectSetting style = new SelectSetting("setting.customtotem.style.name", "setting.customtotem.style.desc")
      .value("Мой скин", "Золотой тотем", "Орбита Never", "Кристалл", "Котик")
      .selected("Мой скин");

   public final ValueSetting scale = new ValueSetting("setting.customtotem.scale.name", "setting.customtotem.scale.desc")
      .setValue(0.95F)
      .range(0.5F, 1.5F);

   public final BooleanSetting showThirdPerson = new BooleanSetting("setting.customtotem.thirdperson.name", "setting.customtotem.thirdperson.desc")
      .setValue(true);

   public static CustomTotem getInstance() {
      return Instance.get(CustomTotem.class);
   }

   public CustomTotem() {
      super("module.customtotem.name", ModuleCategory.COSMETICS);
      this.setup(this.style, this.scale, this.showThirdPerson);
   }
}
