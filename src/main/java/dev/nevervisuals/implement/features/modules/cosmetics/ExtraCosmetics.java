package dev.nevervisuals.implement.features.modules.cosmetics;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.cosmetics.CosmeticStyleData;

public class ExtraCosmetics extends Module {
   public final SelectSetting style = new SelectSetting("setting.extracosmetics.style.name", "setting.extracosmetics.style.desc")
      .value(
         "Devil Horns",
         "Cat Ears",
         "Fox Ears",
         "Bunny Ears",
         "Headphones",
         "Top Hat",
         "Witch Hat",
         "Santa Hat",
         "Cowboy Hat",
         "China Hat"
      )
      .selected("Devil Horns");
   public final ColorSetting color = new ColorSetting("setting.extracosmetics.color.name", "setting.extracosmetics.color.desc").value(0xFFF472B6);
   public final ValueSetting size = new ValueSetting("setting.extracosmetics.size.name", "setting.extracosmetics.size.desc")
      .setValue(1.0F)
      .range(0.6F, 1.6F);
   public final BooleanSetting glow = new BooleanSetting("Glow", "Enable emissive cosmetic glow").setValue(true);
   public final BooleanSetting rainbow = new BooleanSetting("Rainbow", "Cycle cosmetic color").setValue(false);
   public final BooleanSetting showOnFriends = new BooleanSetting("Show On Friends", "Render on friends").setValue(true);

   public static ExtraCosmetics getInstance() {
      return Instance.get(ExtraCosmetics.class);
   }

   public ExtraCosmetics() {
      super("module.extracosmetics.name", ModuleCategory.COSMETICS);
      this.setup(this.style, this.color, this.size, this.glow, this.rainbow, this.showOnFriends);
   }

   public CosmeticStyleData toCosmeticData() {
      return new CosmeticStyleData(this.style.getSelected(), this.color.getColor(), this.rainbow.isValue(), this.size.getValue());
   }
}
