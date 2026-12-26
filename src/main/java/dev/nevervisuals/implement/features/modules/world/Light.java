package dev.nevervisuals.implement.features.modules.world;

import lombok.Generated;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.base.util.other.Instance;

public class Light extends Module {
   private final BooleanSetting useCustomLightColor = new BooleanSetting(
         "setting.worldtweaks.customlightcolor.name", "setting.worldtweaks.customlightcolor.desc"
      )
      .setValue(false);
   private final ColorSetting lightColor = new ColorSetting("setting.worldtweaks.lightcolor.name", "setting.worldtweaks.lightcolor.desc")
      .setColor(-2525353)
      .visible(this.useCustomLightColor::isValue);

   public static Light getInstance() {
      return Instance.get(Light.class);
   }

   public Light() {
      super("module.light.name", ModuleCategory.WORLD);
      GroupSetting lightGroup = new GroupSetting("group.worldtweaks.light.name", "group.worldtweaks.light.desc", false)
         .settings(this.useCustomLightColor, this.lightColor);
      this.setup(lightGroup);
   }

   @Generated
   public BooleanSetting getUseCustomLightColor() {
      return this.useCustomLightColor;
   }

   @Generated
   public ColorSetting getLightColor() {
      return this.lightColor;
   }
}
