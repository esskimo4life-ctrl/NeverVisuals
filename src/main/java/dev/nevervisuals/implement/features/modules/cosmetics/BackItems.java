package dev.nevervisuals.implement.features.modules.cosmetics;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

/**
 * Displays the player's holstered weapon and/or shield strapped cleanly across their back.
 */
public class BackItems extends Module {
   public final SelectSetting weaponMode = new SelectSetting("setting.backitems.weapon.name", "setting.backitems.weapon.desc")
      .value("Авто", "Меч", "Топор", "Булава", "Трезубец", "Лук", "Арбалет", "Выкл")
      .selected("Авто");

   public final BooleanSetting showShield = new BooleanSetting("setting.backitems.shield.name", "setting.backitems.shield.desc")
      .setValue(true);

   public final SelectSetting orientation = new SelectSetting("setting.backitems.orientation.name", "setting.backitems.orientation.desc")
      .value("Справа налево", "Слева направо", "Вертикально")
      .selected("Справа налево");

   public final ValueSetting scale = new ValueSetting("setting.backitems.scale.name", "setting.backitems.scale.desc")
      .setValue(0.95F)
      .range(0.6F, 1.4F);

   public final ValueSetting offsetZ = new ValueSetting("setting.backitems.offsetz.name", "setting.backitems.offsetz.desc")
      .setValue(0.0F)
      .range(-0.08F, 0.12F);

   public final BooleanSetting showOnFriends = new BooleanSetting("setting.backitems.friends.name", "setting.backitems.friends.desc")
      .setValue(true);

   public final BooleanSetting showOnOthers = new BooleanSetting("setting.backitems.others.name", "setting.backitems.others.desc")
      .setValue(false);

   public static BackItems getInstance() {
      return Instance.get(BackItems.class);
   }

   public BackItems() {
      super("module.backitems.name", ModuleCategory.COSMETICS);
      this.setup(this.weaponMode, this.showShield, this.orientation, this.scale, this.offsetZ, this.showOnFriends, this.showOnOthers);
   }
}
