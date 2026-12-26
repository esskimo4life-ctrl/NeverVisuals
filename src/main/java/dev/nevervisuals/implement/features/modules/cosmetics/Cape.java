package dev.nevervisuals.implement.features.modules.cosmetics;

import lombok.Generated;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.cosmetics.CosmeticStyleData;

public class Cape extends Module {
   public final SelectSetting style = new SelectSetting("setting.cape.style.name", "setting.cape.style.desc")
      .value(
         "AppIcon",
         "Glass",
         "MinimalPattern",
         "Vandal",
         "Fire",
         "Galaxy",
         "Gradient",
         "Royal",
         "ASCII",
         "Barcode",
         "Motto",
         "Boykisser"
      )
      .selected("AppIcon");
   public final BooleanSetting clothPhysics = new BooleanSetting("setting.cape.cloth.name", "setting.cape.cloth.desc").setValue(true);
   public final BooleanSetting glow = new BooleanSetting("Glow", "Enable emissive cape glow").setValue(true);
   public final BooleanSetting rainbow = new BooleanSetting("Rainbow", "Cycle gradient tint").setValue(false);
   public final ValueSetting size = new ValueSetting("Size", "Cape size").setValue(1.0F).range(0.6F, 1.5F);
   public final ColorSetting primaryColor = new ColorSetting("setting.cape.color1.name", "setting.cape.color1.desc").value(0xFF6366F1);
   public final ColorSetting secondaryColor = new ColorSetting("setting.cape.color2.name", "setting.cape.color2.desc").value(0xFFEC4899);
   public final BooleanSetting showOnFriends = new BooleanSetting("setting.cape.friends.name", "setting.cape.friends.desc").setValue(true);

   public static Cape getInstance() {
      return Instance.get(Cape.class);
   }

   public Cape() {
      super("module.cape.name", ModuleCategory.COSMETICS);
      this.setup(this.style, this.clothPhysics, this.glow, this.rainbow, this.size, this.primaryColor, this.secondaryColor, this.showOnFriends);
   }

   public CosmeticStyleData toCosmeticData() {
      return new CosmeticStyleData(this.style.getSelected(), this.primaryColor.getColor(), this.rainbow.isValue(), this.size.getValue());
   }

   @Generated
   public SelectSetting getStyle() {
      return this.style;
   }
}
