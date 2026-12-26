package dev.nevervisuals.implement.features.modules.cosmetics;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.cosmetics.CosmeticStyleData;

public class Wings extends Module {
   public final SelectSetting style = new SelectSetting("setting.wings.style.name", "setting.wings.style.desc")
      .value("Angel", "Phoenix", "Void", "Frost", "Demon")
      .selected("Angel");
   public final ValueSetting size = new ValueSetting("setting.wings.size.name", "setting.wings.size.desc")
      .setValue(1.0F)
      .range(0.5F, 1.8F);
   public final ValueSetting flapSpeed = new ValueSetting("setting.wings.speed.name", "setting.wings.speed.desc")
      .setValue(1.2F)
      .range(0.3F, 3.0F);
   public final BooleanSetting glow = new BooleanSetting("Glow", "Enable emissive wing glow").setValue(true);
   public final BooleanSetting rainbow = new BooleanSetting("Rainbow", "Cycle wing color").setValue(false);
   public final ColorSetting color = new ColorSetting("setting.wings.color.name", "setting.wings.color.desc").value(0xFF93C5FD);
   public final BooleanSetting showOnFriends = new BooleanSetting("setting.wings.friends.name", "setting.wings.friends.desc").setValue(true);

   public static Wings getInstance() {
      return Instance.get(Wings.class);
   }

   public Wings() {
      super("module.wings.name", ModuleCategory.COSMETICS);
      this.setup(this.style, this.size, this.flapSpeed, this.glow, this.rainbow, this.color, this.showOnFriends);
   }

   public CosmeticStyleData toCosmeticData() {
      return new CosmeticStyleData(this.style.getSelected(), this.color.getColor(), this.rainbow.isValue(), this.size.getValue());
   }
}
