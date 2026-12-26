package dev.nevervisuals.implement.features.modules.client;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class Optimizations extends Module {
   private final BooleanSetting limitUnfocused = new BooleanSetting("setting.optimizations.unfocused.name", "setting.optimizations.unfocused.desc")
      .setValue(true);
   private final ValueSetting unfocusedFps = new ValueSetting("setting.optimizations.fps.name", "setting.optimizations.fps.desc")
      .setValue(20.0F)
      .range(10, 60)
      .visible(this.limitUnfocused::isValue);
   private final BooleanSetting entityDistanceCulling = new BooleanSetting("setting.optimizations.entitycull.name", "setting.optimizations.entitycull.desc")
      .setValue(true);
   private final ValueSetting maxEntityDistance = new ValueSetting("setting.optimizations.entitydist.name", "setting.optimizations.entitydist.desc")
      .setValue(48.0F)
      .range(16, 128)
      .visible(this.entityDistanceCulling::isValue);
   private final BooleanSetting fastBlur = new BooleanSetting("setting.optimizations.fastblur.name", "setting.optimizations.fastblur.desc")
      .setValue(true);
   private final BooleanSetting particleLimit = new BooleanSetting("setting.optimizations.particlelimit.name", "setting.optimizations.particlelimit.desc")
      .setValue(true);
   private final ValueSetting maxParticles = new ValueSetting("setting.optimizations.maxparticles.name", "setting.optimizations.maxparticles.desc")
      .setValue(250.0F)
      .range(50, 1000)
      .visible(this.particleLimit::isValue);
   private final BooleanSetting reduceWeather = new BooleanSetting("setting.optimizations.reduceweather.name", "setting.optimizations.reduceweather.desc")
      .setValue(false);
   private final BooleanSetting disableEntityShadows = new BooleanSetting("setting.optimizations.noshadows.name", "setting.optimizations.noshadows.desc")
      .setValue(false);

   private boolean throttled = false;

   public static Optimizations getInstance() {
      return Instance.get(Optimizations.class);
   }

   public Optimizations() {
      super("module.optimizations.name", ModuleCategory.CLIENT);
      this.setup(
         this.limitUnfocused,
         this.unfocusedFps,
         this.entityDistanceCulling,
         this.maxEntityDistance,
         this.fastBlur,
         this.particleLimit,
         this.maxParticles,
         this.reduceWeather,
         this.disableEntityShadows
      );
   }

   public boolean isUnfocusedLimitEnabled() {
      return this.isEnabled() && this.limitUnfocused.isValue();
   }

   public int getUnfocusedFps() {
      return Math.max(5, this.unfocusedFps.getInt());
   }

   public boolean isEntityCullingEnabled() {
      return this.isEnabled() && this.entityDistanceCulling.isValue();
   }

   public double getMaxEntityDistanceSq() {
      double d = this.maxEntityDistance.getValue();
      return d * d;
   }

   public boolean isFastBlur() {
      return this.isEnabled() && this.fastBlur.isValue();
   }

   public boolean isParticleLimitEnabled() {
      return this.isEnabled() && this.particleLimit.isValue();
   }

   public int getMaxParticles() {
      return Math.max(20, this.maxParticles.getInt());
   }

   public static int scaleParticleCount(int requested) {
      if (requested <= 0) {
         return 0;
      }
      Optimizations opt = getInstance();
      if (opt == null || !opt.isParticleLimitEnabled()) {
         return requested;
      }
      float factor = Math.min(1.0F, opt.getMaxParticles() / 250.0F);
      return Math.max(1, Math.min(opt.getMaxParticles(), Math.round(requested * factor)));
   }

   public boolean isReduceWeather() {
      return this.isEnabled() && this.reduceWeather.isValue();
   }

   public boolean isDisableEntityShadows() {
      return this.isEnabled() && this.disableEntityShadows.isValue();
   }

   @Override
   public void deactivate() {
      super.deactivate();
      this.restoreFps();
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isUnfocusedLimitEnabled() || mc.getFramerateLimitTracker() == null || mc.options == null) {
         this.restoreFps();
         return;
      }

      if (!mc.isWindowActive()) {
         mc.getFramerateLimitTracker().setFramerateLimit(this.getUnfocusedFps());
         this.throttled = true;
      } else if (this.throttled) {
         this.restoreFps();
      }
   }

   private void restoreFps() {
      if (this.throttled && mc.getFramerateLimitTracker() != null && mc.options != null) {
         mc.getFramerateLimitTracker().setFramerateLimit(mc.options.framerateLimit().get());
         this.throttled = false;
      }
   }
}
