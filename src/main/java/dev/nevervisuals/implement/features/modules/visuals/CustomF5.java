package dev.nevervisuals.implement.features.modules.visuals;

import net.minecraft.util.Mth;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class CustomF5 extends Module {
   private final ValueSetting distance = new ValueSetting("setting.customf5.distance.name", "setting.customf5.distance.desc")
      .setValue(4.5F)
      .range(2.0F, 12.0F);
   private final BooleanSetting smoothInterpolate = new BooleanSetting("setting.customf5.smooth.name", "setting.customf5.smooth.desc").setValue(true);
   private final ValueSetting speed = new ValueSetting("setting.customf5.speed.name", "setting.customf5.speed.desc")
      .setValue(10.0F)
      .range(1.0F, 25.0F)
      .visible(this.smoothInterpolate::isValue);
   private final BooleanSetting noClip = new BooleanSetting("setting.customf5.noclip.name", "setting.customf5.noclip.desc").setValue(false);

   private float currentDistance = 4.0F;
   private boolean wasFirstPerson = true;
   private long lastFrameNs = 0L;

   public static CustomF5 getInstance() {
      return Instance.get(CustomF5.class);
   }

   public CustomF5() {
      super("module.customf5.name", ModuleCategory.VISUALS);
      this.setup(this.distance, this.smoothInterpolate, this.speed, this.noClip);
   }

   public float getCameraDistance() {
      boolean isFirstPerson = mc.options.getCameraType().isFirstPerson();
      float target = this.distance.getValue();
      long now = System.nanoTime();
      float dt = this.lastFrameNs == 0L ? 0.016F : Math.min(0.05F, (now - this.lastFrameNs) / 1_000_000_000.0F);
      this.lastFrameNs = now;

      if (isFirstPerson) {
         this.wasFirstPerson = true;
         this.currentDistance = 0.25F;
         return target;
      }

      if (this.wasFirstPerson) {
         this.wasFirstPerson = false;
         this.currentDistance = 0.5F;
      }

      if (this.smoothInterpolate.isValue()) {
         float alpha = 1.0F - (float)Math.exp(-this.speed.getValue() * dt);
         this.currentDistance = Mth.lerp(alpha, this.currentDistance, target);
         return this.currentDistance;
      }
      return target;
   }

   public boolean isNoClip() {
      return this.noClip.isValue();
   }
}
