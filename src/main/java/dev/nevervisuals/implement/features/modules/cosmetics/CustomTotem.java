package dev.nevervisuals.implement.features.modules.cosmetics;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

/**
 * Replaces the flat 2D Totem of Undying in hand with a chunky 3D miniature figurine.
 */
public class CustomTotem extends Module {
   public final SelectSetting style = new SelectSetting("setting.customtotem.style.name", "setting.customtotem.style.desc")
      .value("Демонёнок", "Мой скин", "Ангелок", "Котик", "Дракончик")
      .selected("Демонёнок");

   public final ValueSetting scale = new ValueSetting("setting.customtotem.scale.name", "setting.customtotem.scale.desc")
      .setValue(1.0F)
      .range(0.5F, 1.6F);

   public final BooleanSetting bobbing = new BooleanSetting("setting.customtotem.bobbing.name", "setting.customtotem.bobbing.desc")
      .setValue(true);

   public final ValueSetting spinSpeed = new ValueSetting("setting.customtotem.spin.name", "setting.customtotem.spin.desc")
      .setValue(0.35F)
      .range(0.0F, 3.0F);

   public final BooleanSetting showThirdPerson = new BooleanSetting("setting.customtotem.thirdperson.name", "setting.customtotem.thirdperson.desc")
      .setValue(true);

   public final BooleanSetting popEffect = new BooleanSetting("setting.customtotem.popeffect.name", "setting.customtotem.popeffect.desc")
      .setValue(true);

   public static CustomTotem getInstance() {
      return Instance.get(CustomTotem.class);
   }

   public CustomTotem() {
      super("module.customtotem.name", ModuleCategory.COSMETICS);
      this.setup(this.style, this.scale, this.bobbing, this.spinSpeed, this.showThirdPerson, this.popEffect);
   }
}
