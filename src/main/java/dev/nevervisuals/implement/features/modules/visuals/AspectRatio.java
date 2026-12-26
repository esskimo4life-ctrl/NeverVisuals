package dev.nevervisuals.implement.features.modules.visuals;

import lombok.Generated;
import org.joml.Matrix4f;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class AspectRatio extends Module {
   private final BooleanSetting usePreset = new BooleanSetting("setting.aspectratio.usepreset.name", "setting.aspectratio.usepreset.desc")
      .setValue(false);
   private final SelectSetting preset = new SelectSetting("setting.aspectratio.preset.name", "setting.aspectratio.preset.desc")
      .value("4:3", "5:4", "16:10", "16:9", "21:9", "1:1")
      .selected("4:3")
      .visible(this.usePreset::isValue);
   private final ValueSetting factor = new ValueSetting("setting.aspectratio.factor.name", "setting.aspectratio.factor.desc")
      .setValue(0.85F)
      .range(0.4F, 2.0F)
      .visible(() -> !this.usePreset.isValue());
   private final BooleanSetting affectHand = new BooleanSetting("setting.aspectratio.hand.name", "setting.aspectratio.hand.desc")
      .setValue(true);

   public static AspectRatio getInstance() {
      return Instance.get(AspectRatio.class);
   }

   public AspectRatio() {
      super("module.aspectratio.name", ModuleCategory.VISUALS);
      this.setup(this.usePreset, this.preset, this.factor, this.affectHand);
   }

   public float getRatio() {
      if (this.usePreset.isValue()) {
         return switch (this.preset.getSelected()) {
            case "4:3" -> 1.3333334F;
            case "5:4" -> 1.25F;
            case "16:10" -> 1.6F;
            case "21:9" -> 2.3333333F;
            case "1:1" -> 1.0F;
            default -> 1.7777778F; // 16:9
         };
      }
      return this.factor.getValue();
   }

   public float getRatio(float defaultRatio) {
      if (this.usePreset.isValue()) {
         return this.getRatio();
      }
      return defaultRatio * this.factor.getValue();
   }

   public static float resolveAspect(float defaultAspect, boolean forHand) {
      if (!Float.isFinite(defaultAspect) || defaultAspect <= 0.0F) {
         return 1.7777778F;
      }
      AspectRatio mod = getInstance();
      if (mod == null || !mod.isEnabled() || (forHand && !mod.affectHand.isValue())) {
         return defaultAspect;
      }
      float target = mod.getRatio(defaultAspect);
      if (!Float.isFinite(target) || target <= 0.0F) {
         return defaultAspect;
      }
      return Math.clamp(target, 0.35F, 4.5F);
   }

   public static void applyToMatrix(Matrix4f matrix, float defaultAspect, boolean forHand) {
      if (matrix == null || matrix.m11() == 0.0F) {
         return;
      }
      float target = resolveAspect(defaultAspect, forHand);
      if (Math.abs(target - defaultAspect) > 1.0E-4F) {
         matrix.m00(matrix.m11() / target);
      }
   }

   @Generated
   public BooleanSetting getUsePreset() {
      return this.usePreset;
   }

   @Generated
   public SelectSetting getPreset() {
      return this.preset;
   }

   @Generated
   public ValueSetting getFactor() {
      return this.factor;
   }

   @Generated
   public BooleanSetting getAffectHand() {
      return this.affectHand;
   }
}
