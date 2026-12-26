package dev.nevervisuals.implement.menu.styled;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.Mth;

/**
 * Frame-rate independent exponential smoothing and easing curves for Never Visuals UI animations.
 */
public final class UiAnim {
   private float value;
   private float target;
   private final float speed;
   private long lastNanos;

   public UiAnim(float initial, float speed) {
      this.value = initial;
      this.target = initial;
      this.speed = speed;
      this.lastNanos = System.nanoTime();
   }

   public float get() {
      return this.value;
   }

   public void snap(float v) {
      this.value = v;
      this.target = v;
      this.lastNanos = System.nanoTime();
   }

   public void setTarget(float target) {
      this.target = target;
   }

   public float update(float target) {
      this.target = target;
      long now = System.nanoTime();
      float dt = this.lastNanos == 0L ? 0.016666668F : Mth.clamp((float)(now - this.lastNanos) / 1.0E9F, 0.001F, 0.05F);
      this.lastNanos = now;
      float alpha = 1.0F - (float)Math.exp(-dt * this.speed);
      this.value += (this.target - this.value) * alpha;
      if (Math.abs(this.target - this.value) < 0.0005F) {
         this.value = this.target;
      }
      return this.value;
   }

   public static float approach(float cur, float target, float dt, float speed) {
      float alpha = 1.0F - (float)Math.exp(-dt * speed);
      float next = cur + (target - cur) * alpha;
      return Math.abs(target - next) < 0.005F ? target : next;
   }

   public static float clamp01(float x) {
      return x <= 0.0F ? 0.0F : (x >= 1.0F ? 1.0F : x);
   }

   public static float outCubic(float t) {
      t = clamp01(t);
      float inv = 1.0F - t;
      return 1.0F - inv * inv * inv;
   }

   public static float inOutCubic(float t) {
      t = clamp01(t);
      return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float)Math.pow(-2.0 * t + 2.0, 3.0) / 2.0F;
   }

   public static float outBack(float t) {
      t = clamp01(t);
      float c1 = 1.70158F;
      float c3 = c1 + 1.0F;
      float x = t - 1.0F;
      return 1.0F + c3 * x * x * x + c1 * x * x;
   }

   public static final class Registry {
      private final Map<String, UiAnim> map = new HashMap<>();

      public float get(String key, float target, float speed) {
         return this.map.computeIfAbsent(key, k -> new UiAnim(target, speed)).update(target);
      }

      public float peekOrInit(String key, float initial, float speed) {
         return this.map.computeIfAbsent(key, k -> new UiAnim(initial, speed)).get();
      }

      public void snap(String key, float val, float speed) {
         this.map.computeIfAbsent(key, k -> new UiAnim(val, speed)).snap(val);
      }
   }
}
