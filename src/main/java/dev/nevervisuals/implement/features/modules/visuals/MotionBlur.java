package dev.nevervisuals.implement.features.modules.visuals;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.api.event.events.world.PlayerLeaveWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.motionblur.MotionBlurEngine;

public class MotionBlur extends Module {
   public final SelectSetting mode = new SelectSetting("setting.motionblur.mode.name", "setting.motionblur.mode.desc")
      .value("Velocity", "Hybrid", "Frame Blending", "Accumulation")
      .selected("Velocity");
   public final ValueSetting strength = new ValueSetting("setting.motionblur.strength.name", "setting.motionblur.strength.desc")
      .setValue(0.5F)
      .range(0.05F, 4.0F);
   public final BooleanSetting rrc = new BooleanSetting("setting.motionblur.rrc.name", "setting.motionblur.rrc.desc")
      .setValue(true);
   public final SelectSetting quality = new SelectSetting("setting.motionblur.quality.name", "setting.motionblur.quality.desc")
      .value("Low", "Medium", "High", "Ultra")
      .selected("High");
   public final ValueSetting samples = new ValueSetting("setting.motionblur.samples.name", "setting.motionblur.samples.desc")
      .setValue(16.0F)
      .range(4.0F, 48.0F)
      .visible(() -> this.mode.isSelected("Velocity") || this.mode.isSelected("Hybrid"));
   public final BooleanSetting weighted = new BooleanSetting("setting.motionblur.weighted.name", "setting.motionblur.weighted.desc")
      .setValue(true)
      .visible(() -> this.mode.isSelected("Velocity") || this.mode.isSelected("Hybrid"));
   public final BooleanSetting useDepth = new BooleanSetting("setting.motionblur.usedepth.name", "setting.motionblur.usedepth.desc")
      .setValue(true)
      .visible(() -> this.mode.isSelected("Velocity") || this.mode.isSelected("Hybrid"));
   public final BooleanSetting fpsScale = new BooleanSetting("setting.motionblur.fpsscale.name", "setting.motionblur.fpsscale.desc")
      .setValue(true);
   public final ValueSetting frameBlendSamples = new ValueSetting("setting.motionblur.blendsamples.name", "setting.motionblur.blendsamples.desc")
      .setValue(8.0F)
      .range(2.0F, 24.0F)
      .visible(() -> this.mode.isSelected("Hybrid") || this.mode.isSelected("Frame Blending"));
   public final SelectSetting accumMode = new SelectSetting("setting.motionblur.accummode.name", "setting.motionblur.accummode.desc")
      .value("Mix", "Max")
      .selected("Mix")
      .visible(() -> this.mode.isSelected("Accumulation"));
   public final BooleanSetting disableInMenus = new BooleanSetting("setting.motionblur.disablemenus.name", "setting.motionblur.disablemenus.desc")
      .setValue(true);

   public static MotionBlur getInstance() {
      return Instance.get(MotionBlur.class);
   }

   public MotionBlur() {
      super("module.motionblur.name", ModuleCategory.VISUALS);
      this.setup(
         this.mode,
         this.strength,
         this.rrc,
         this.quality,
         this.samples,
         this.weighted,
         this.useDepth,
         this.fpsScale,
         this.frameBlendSamples,
         this.accumMode,
         this.disableInMenus
      );
   }

   @Override
   public void deactivate() {
      super.deactivate();
      MotionBlurEngine.invalidate();
   }

   @EventHandler
   public void onWorldJoin(PlayerJoinWorldEvent event) {
      MotionBlurEngine.invalidate();
   }

   @EventHandler
   public void onWorldLeave(PlayerLeaveWorldEvent event) {
      MotionBlurEngine.invalidate();
   }
}
