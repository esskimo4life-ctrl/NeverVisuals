package dev.nevervisuals.implement.features.modules.world;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class Rtx extends Module {
   public final BooleanSetting rays = new BooleanSetting("setting.rtx.rays.name", "setting.rtx.rays.desc").setValue(true);
   public final BooleanSetting reflections = new BooleanSetting("setting.rtx.reflections.name", "setting.rtx.reflections.desc").setValue(true);
   public final ValueSetting saturation = new ValueSetting("setting.rtx.saturation.name", "setting.rtx.saturation.desc")
      .setValue(0.0F)
      .range(-0.8F, 1.0F);

   public final BooleanSetting moonRays = new BooleanSetting("setting.rtx.moonrays.name", "setting.rtx.moonrays.desc")
      .setValue(true)
      .visible(this.rays::isValue);
   public final ColorSetting rayColor = new ColorSetting("setting.rtx.raycolor.name", "setting.rtx.raycolor.desc")
      .setColor(0xFFFFF0CC)
      .visible(this.rays::isValue);
   public final ValueSetting rayTint = new ValueSetting("setting.rtx.raytint.name", "setting.rtx.raytint.desc")
      .setValue(0.35F)
      .range(0.0F, 1.0F)
      .visible(this.rays::isValue);
   public final ValueSetting rayStrength = new ValueSetting("setting.rtx.raystrength.name", "setting.rtx.raystrength.desc")
      .setValue(1.0F)
      .range(0.0F, 3.0F)
      .visible(this.rays::isValue);
   public final ValueSetting rayDensity = new ValueSetting("setting.rtx.raydensity.name", "setting.rtx.raydensity.desc")
      .setValue(0.85F)
      .range(0.2F, 1.6F)
      .visible(this.rays::isValue);
   public final ValueSetting rayDecay = new ValueSetting("setting.rtx.raydecay.name", "setting.rtx.raydecay.desc")
      .setValue(0.96F)
      .range(0.85F, 0.995F)
      .visible(this.rays::isValue);
   public final ValueSetting raySpread = new ValueSetting("setting.rtx.rayspread.name", "setting.rtx.rayspread.desc")
      .setValue(0.6F)
      .range(0.2F, 2.0F)
      .visible(this.rays::isValue);
   public final ValueSetting raySamples = new ValueSetting("setting.rtx.raysamples.name", "setting.rtx.raysamples.desc")
      .setValue(40.0F)
      .range(12.0F, 64.0F)
      .visible(this.rays::isValue);
   public final ValueSetting rayEmissive = new ValueSetting("setting.rtx.rayemissive.name", "setting.rtx.rayemissive.desc")
      .setValue(0.3F)
      .range(0.0F, 1.0F)
      .visible(this.rays::isValue);

   public final SelectSetting wetSource = new SelectSetting("setting.rtx.wetsource.name", "setting.rtx.wetsource.desc")
      .value("Auto", "Manual")
      .selected("Manual")
      .visible(this.reflections::isValue);
   public final ValueSetting wetness = new ValueSetting("setting.rtx.wetness.name", "setting.rtx.wetness.desc")
      .setValue(0.75F)
      .range(0.0F, 1.0F)
      .visible(() -> this.reflections.isValue() && this.wetSource.isSelected("Manual"));
   public final ValueSetting puddles = new ValueSetting("setting.rtx.puddles.name", "setting.rtx.puddles.desc")
      .setValue(0.55F)
      .range(0.0F, 1.0F)
      .visible(this.reflections::isValue);
   public final ValueSetting puddleScale = new ValueSetting("setting.rtx.puddlescale.name", "setting.rtx.puddlescale.desc")
      .setValue(3.5F)
      .range(1.0F, 12.0F)
      .visible(this.reflections::isValue);
   public final ValueSetting reflectStrength = new ValueSetting("setting.rtx.reflectstrength.name", "setting.rtx.reflectstrength.desc")
      .setValue(1.0F)
      .range(0.0F, 2.0F)
      .visible(this.reflections::isValue);
   public final ValueSetting fresnel = new ValueSetting("setting.rtx.fresnel.name", "setting.rtx.fresnel.desc")
      .setValue(1.0F)
      .range(0.0F, 1.0F)
      .visible(this.reflections::isValue);
   public final ValueSetting sharpness = new ValueSetting("setting.rtx.sharpness.name", "setting.rtx.sharpness.desc")
      .setValue(0.7F)
      .range(0.0F, 1.0F)
      .visible(this.reflections::isValue);
   public final ValueSetting darkening = new ValueSetting("setting.rtx.darkening.name", "setting.rtx.darkening.desc")
      .setValue(0.35F)
      .range(0.0F, 0.8F)
      .visible(this.reflections::isValue);
   public final ValueSetting surfaceAngle = new ValueSetting("setting.rtx.surfaceangle.name", "setting.rtx.surfaceangle.desc")
      .setValue(0.86F)
      .range(0.5F, 0.98F)
      .visible(this.reflections::isValue);
   public final BooleanSetting reflectRipples = new BooleanSetting("setting.rtx.ripples.name", "setting.rtx.ripples.desc")
      .setValue(true)
      .visible(this.reflections::isValue);
   public final ValueSetting rippleAmount = new ValueSetting("setting.rtx.rippleamount.name", "setting.rtx.rippleamount.desc")
      .setValue(0.6F)
      .range(0.0F, 2.0F)
      .visible(() -> this.reflections.isValue() && this.reflectRipples.isValue());
   public final ValueSetting waveAmount = new ValueSetting("setting.rtx.waveamount.name", "setting.rtx.waveamount.desc")
      .setValue(0.35F)
      .range(0.0F, 2.0F)
      .visible(this.reflections::isValue);
   public final ValueSetting reflectDistance = new ValueSetting("setting.rtx.reflectdist.name", "setting.rtx.reflectdist.desc")
      .setValue(28.0F)
      .range(6.0F, 96.0F)
      .visible(this.reflections::isValue);
   public final ValueSetting reflectSteps = new ValueSetting("setting.rtx.reflectsteps.name", "setting.rtx.reflectsteps.desc")
      .setValue(32.0F)
      .range(8.0F, 64.0F)
      .visible(this.reflections::isValue);
   public final ValueSetting reflectThickness = new ValueSetting("setting.rtx.reflectthick.name", "setting.rtx.reflectthick.desc")
      .setValue(0.7F)
      .range(0.1F, 4.0F)
      .visible(this.reflections::isValue);

   public static Rtx getInstance() {
      return Instance.get(Rtx.class);
   }

   public Rtx() {
      super("module.rtx.name", ModuleCategory.WORLD);
      GroupSetting rayGroup = new GroupSetting("group.rtx.rays.name", "group.rtx.rays.desc", false)
         .settings(this.moonRays, this.rayColor, this.rayTint, this.rayStrength, this.rayDensity, this.rayDecay, this.raySpread, this.raySamples, this.rayEmissive);
      GroupSetting reflectGroup = new GroupSetting("group.rtx.reflections.name", "group.rtx.reflections.desc", false)
         .settings(
            this.wetSource,
            this.wetness,
            this.puddles,
            this.puddleScale,
            this.reflectStrength,
            this.fresnel,
            this.sharpness,
            this.darkening,
            this.surfaceAngle,
            this.reflectRipples,
            this.rippleAmount,
            this.waveAmount,
            this.reflectDistance,
            this.reflectSteps,
            this.reflectThickness
         );
      this.setup(this.rays, this.reflections, this.saturation, rayGroup, reflectGroup);
   }

   public boolean usesRays() {
      return this.rays.isValue();
   }

   public boolean usesReflections() {
      return this.reflections.isValue();
   }

   public boolean usesManualWetness() {
      return this.wetSource.isSelected("Manual");
   }

   public boolean usesSaturation() {
      return Math.abs(this.saturation.getValue()) > 0.005F;
   }
}
