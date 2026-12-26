package dev.nevervisuals.implement.features.modules.visuals;

import net.minecraft.util.Mth;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;

public class HitColor extends Module {
   public static final int VANILLA_HURT_ARGB = 0xB2FF0000;

   public final SelectSetting colorMode = new SelectSetting("setting.hitcolor.colormode.name", "setting.hitcolor.colormode.desc")
      .value("Sync", "Custom")
      .selected("Sync");

   public final ColorSetting color = new ColorSetting("setting.hitcolor.color.name", "setting.hitcolor.color.desc")
      .setColor(0xFFFF4D8D)
      .visible(() -> this.colorMode.isSelected("Custom"));

   public final ValueSetting intensity = new ValueSetting("setting.hitcolor.intensity.name", "setting.hitcolor.intensity.desc")
      .setValue(45.0F)
      .range(0.0F, 100.0F);

   public HitColor() {
      super("module.hitcolor.name", ModuleCategory.VISUALS);
      this.setup(this.colorMode, this.color, this.intensity);
   }

   public static HitColor getInstance() {
      return Instance.get(HitColor.class);
   }

   public static int resolveOverlayArgb() {
      HitColor mod = getInstance();
      if (mod == null || !mod.isEnabled()) {
         return VANILLA_HURT_ARGB;
      }
      int rgb = (mod.colorMode.isSelected("Custom") ? mod.color.getColor() : ColorUtil.getClientColor()) & 0xFFFFFF;
      float strength = Mth.clamp(mod.intensity.getValue() / 100.0F, 0.0F, 1.0F);
      // OverlayTexture alpha is inverted: lower alpha = stronger tint over the entity texture.
      int alpha = Math.round((1.0F - strength) * 255.0F) & 0xFF;
      return (alpha << 24) | rgb;
   }
}
