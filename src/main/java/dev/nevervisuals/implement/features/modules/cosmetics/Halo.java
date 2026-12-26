package dev.nevervisuals.implement.features.modules.cosmetics;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.cosmetics.CosmeticStyleData;

public class Halo extends Module {
   public final SelectSetting style = new SelectSetting("setting.halo.style.name", "setting.halo.style.desc")
      .value("Halo", "Crown", "Starlight")
      .selected("Halo");
   public final ValueSetting radius = new ValueSetting("setting.halo.radius.name", "setting.halo.radius.desc")
      .setValue(1.0F)
      .range(0.6F, 1.5F);
   public final ValueSetting height = new ValueSetting("setting.halo.height.name", "setting.halo.height.desc")
      .setValue(0.22F)
      .range(0.05F, 0.5F);
   public final ValueSetting rotateSpeed = new ValueSetting("setting.halo.speed.name", "setting.halo.speed.desc")
      .setValue(1.0F)
      .range(-3.0F, 3.0F);
   public final BooleanSetting glow = new BooleanSetting("Glow", "Enable halo glow layer").setValue(true);
   public final BooleanSetting rainbow = new BooleanSetting("Rainbow", "Cycle halo color").setValue(false);
   public final BooleanSetting showOnFriends = new BooleanSetting("setting.halo.friends.name", "setting.halo.friends.desc").setValue(true);
   public final ColorSetting color = new ColorSetting("setting.halo.color.name", "setting.halo.color.desc").value(0xFFFDE047);

   public static Halo getInstance() {
      return Instance.get(Halo.class);
   }

   public Halo() {
      super("module.halo.name", ModuleCategory.COSMETICS);
      this.setup(this.style, this.radius, this.height, this.rotateSpeed, this.glow, this.rainbow, this.showOnFriends, this.color);
   }

   public CosmeticStyleData toCosmeticData() {
      return new CosmeticStyleData(this.style.getSelected(), this.color.getColor(), this.rainbow.isValue(), this.radius.getValue());
   }
}
