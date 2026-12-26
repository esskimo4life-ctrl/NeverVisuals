package dev.nevervisuals.base.util.render.world;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import dev.nevervisuals.implement.features.modules.world.Rtx;

public final class WetnessState {
   public static final WetnessState INSTANCE = new WetnessState();
   private static final float MAX_FRAME_DELTA = 0.1F;
   private static final float WET_RATE = 0.45F;
   private static final float DRY_RATE = 0.035F;
   private static final float PHASE_WRAP = 1000.0F;
   private static final float DRIFT_WRAP = 65536.0F;
   private long lastNanos;
   private ClientLevel lastLevel;
   private float wetness;
   private float rainAmount;
   private float ripplePhase;
   private float drift;

   private WetnessState() {
   }

   public void update(Rtx feature) {
      float delta = this.stepClock();

      float target;
      if (feature.usesManualWetness()) {
         target = feature.wetness.getValue();
         this.rainAmount = target;
      } else {
         float weather = weatherIntensity(Minecraft.getInstance().level);
         this.rainAmount = weather;
         target = weather;
      }

      this.rampWetness(target, delta, WET_RATE);
   }

   public void updateStorm(float intensity) {
      float delta = this.stepClock();
      float target = Mth.clamp(intensity, 0.0F, 1.0F);
      this.rainAmount = target;
      this.rampWetness(target, delta, 0.65F);
   }

   private float stepClock() {
      ClientLevel level = Minecraft.getInstance().level;
      if (level != this.lastLevel) {
         this.lastLevel = level;
         this.reset();
      }

      long now = System.nanoTime();
      float delta = this.lastNanos == 0L ? 0.0F : (float)(now - this.lastNanos) / 1.0E9F;
      this.lastNanos = now;
      delta = Mth.clamp(delta, 0.0F, MAX_FRAME_DELTA);
      this.ripplePhase = (this.ripplePhase + delta) % PHASE_WRAP;
      this.drift = (this.drift + delta * 0.35F) % DRIFT_WRAP;
      return delta;
   }

   private void rampWetness(float target, float delta, float wetRate) {
      float rate = target > this.wetness ? wetRate : DRY_RATE;
      float step = delta * rate;
      this.wetness = Math.abs(target - this.wetness) <= step ? target : this.wetness + Math.signum(target - this.wetness) * step;
   }

   public float wetness() {
      return this.wetness;
   }

   public float rainAmount() {
      return this.rainAmount;
   }

   public float ripplePhase() {
      return this.ripplePhase;
   }

   public float drift() {
      return this.drift;
   }

   public void reset() {
      this.lastNanos = 0L;
      this.wetness = 0.0F;
      this.rainAmount = 0.0F;
      this.ripplePhase = 0.0F;
      this.drift = 0.0F;
   }

   private static float weatherIntensity(ClientLevel level) {
      return level == null ? 0.0F : Mth.clamp(level.getRainLevel(1.0F), 0.0F, 1.0F);
   }
}
