package dev.nevervisuals.implement.features.modules.visuals;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;

/**
 * Ported LexoraVisuals Hand Shaders module (GLES 3.2 / MobileGlues safe post-hand mask composite).
 */
public class HandShaders extends Module {
   public final SelectSetting mode = new SelectSetting("setting.handshaders.mode.name", "setting.handshaders.mode.desc")
      .value("Nebula", "Stars", "Web", "Plasma", "Fire", "Smoke", "Snow", "Stripes", "Solid")
      .selected("Nebula");
   public final ValueSetting glow = new ValueSetting("setting.handshaders.glow.name", "setting.handshaders.glow.desc")
      .setValue(65.0F).range(0.0F, 100.0F);
   public final ValueSetting speed = new ValueSetting("setting.handshaders.speed.name", "setting.handshaders.speed.desc")
      .setValue(1.0F).range(0.1F, 3.0F);
   public final BooleanSetting shaderOnly = new BooleanSetting("setting.handshaders.only.name", "setting.handshaders.only.desc")
      .setValue(false);
   public final SelectSetting colorMode = new SelectSetting("setting.handshaders.colormode.name", "setting.handshaders.colormode.desc")
      .value("Theme", "Custom")
      .selected("Theme");
   public final ColorSetting customColor = new ColorSetting("setting.handshaders.color.name", "setting.handshaders.color.desc")
      .value(0xFF7C5CFF)
      .visible(() -> this.colorMode.isSelected("Custom"));

   public static HandShaders getInstance() {
      return Instance.get(HandShaders.class);
   }

   public HandShaders() {
      super("module.handshaders.name", ModuleCategory.VISUALS);
      this.setup(this.mode, this.glow, this.speed, this.shaderOnly, this.colorMode, this.customColor);
   }

   public int getEffectiveColor() {
      return this.colorMode.isSelected("Custom") ? this.customColor.getColor() : ColorUtil.getClientColor();
   }
}
