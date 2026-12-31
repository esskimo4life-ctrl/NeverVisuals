package dev.nevervisuals.implement.features.modules.visuals;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

/**
 * Custom enchantment glint color, rainbow cycle, brightness, speed, and scale for items & armor.
 */
public class EnchantGlint extends Module {
   public final SelectSetting colorMode = new SelectSetting("setting.enchantglint.mode.name", "setting.enchantglint.mode.desc")
      .value("Sync", "Custom", "Rainbow", "Disabled")
      .selected("Sync");

   public final ColorSetting customColor = new ColorSetting("setting.enchantglint.color.name", "setting.enchantglint.color.desc")
      .value(0xFF8B5CF6)
      .visible(() -> this.colorMode.isSelected("Custom"));

   public final ValueSetting brightness = new ValueSetting("setting.enchantglint.brightness.name", "setting.enchantglint.brightness.desc")
      .setValue(1.15F)
      .range(0.2F, 2.0F)
      .visible(() -> !this.colorMode.isSelected("Disabled"));

   public final ValueSetting speed = new ValueSetting("setting.enchantglint.speed.name", "setting.enchantglint.speed.desc")
      .setValue(1.0F)
      .range(0.0F, 4.0F)
      .visible(() -> !this.colorMode.isSelected("Disabled"));

   public final ValueSetting scale = new ValueSetting("setting.enchantglint.scale.name", "setting.enchantglint.scale.desc")
      .setValue(1.0F)
      .range(0.5F, 2.5F)
      .visible(() -> !this.colorMode.isSelected("Disabled"));

   public final BooleanSetting applyItems = new BooleanSetting("setting.enchantglint.items.name", "setting.enchantglint.items.desc")
      .setValue(true);

   public final BooleanSetting applyArmor = new BooleanSetting("setting.enchantglint.armor.name", "setting.enchantglint.armor.desc")
      .setValue(true);

   public static EnchantGlint getInstance() {
      return Instance.get(EnchantGlint.class);
   }

   public EnchantGlint() {
      super("module.enchantglint.name", ModuleCategory.VISUALS);
      this.setup(this.colorMode, this.customColor, this.brightness, this.speed, this.scale, this.applyItems, this.applyArmor);
   }
}
