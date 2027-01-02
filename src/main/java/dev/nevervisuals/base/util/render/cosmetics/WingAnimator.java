package dev.nevervisuals.base.util.render.cosmetics;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

public final class WingAnimator {
   private static final Map<Integer, WingAnimator.State> STATES = new ConcurrentHashMap<>();

   private WingAnimator() {
   }

   public static State peek(int id) {
      return STATES.get(id);
   }

   static void storeSamples(int id, double[] points, int count) {
      WingAnimator.State state = STATES.get(id);
      if (state != null) {
         state.setSamples(points, count);
      }
   }

   public static void clear() {
      STATES.clear();
   }

   public static void prune() {
      long now = System.nanoTime();
      Iterator<WingAnimator.State> it = STATES.values().iterator();

      while (it.hasNext()) {
         if (now - it.next().touched > 5000000000L) {
            it.remove();
         }
      }
   }

   private static float approach(float current, float target, float rate, float dt) {
      return current + (target - current) * (1.0F - (float)Math.exp(-rate * dt));
   }

   public static WingAnimator.Pose update(Player player, AvatarRenderState render) {
      WingAnimator.State s = STATES.computeIfAbsent(player.getId(), WingAnimator.State::new);
      long now = System.nanoTime();
      float dt = s.lastNanos == 0L ? 0.0F : Math.min(0.1F, (float)(now - s.lastNanos) / 1.0E9F);
      boolean advance = dt > 5.0E-4F;
      s.touched = now;
      if (advance || s.lastNanos == 0L) {
         s.lastNanos = now;
      }

      double vy = player.getY() - player.yo;
      double vx = player.getX() - player.xo;
      double vz = player.getZ() - player.zo;
      float horizontal = (float)Math.sqrt(vx * vx + vz * vz);
      boolean onGround = player.onGround();
      boolean flying = player.getAbilities().flying
         || !onGround && Math.abs(vy) < 0.02 && !player.isFallFlying() && !player.isInWater() && player != Minecraft.getInstance().player;
      boolean crouch = render.isCrouching;
      boolean swim = render.isVisuallySwimming || player.isInWater();
      boolean elytra = render.isFallFlying;
      float time = (float)(now / 1.0E9 % 3600.0);
      float tSpread;
      float tLift;
      float tSweep;
      float tElbow;
      float tWrist;
      float tTilt;
      float tAmp;
      float tFreq;
      float tFlutter;
      if (elytra) {
         tSpread = 1.0F;
         tLift = 6.0F;
         tSweep = 42.0F;
         tElbow = 2.0F;
         tWrist = 6.0F;
         tTilt = 70.0F;
         tAmp = 0.06F;
         tFreq = 2.8F;
         tFlutter = 1.0F;
      } else if (swim) {
         tSpread = 0.05F;
         tLift = 34.0F;
         tSweep = 12.0F;
         tElbow = 12.0F;
         tWrist = 138.0F;
         tTilt = 30.0F;
         tAmp = 0.0F;
         tFreq = 1.0F;
         tFlutter = 0.25F;
      } else if (!onGround) {
         if (flying) {
            tSpread = 1.0F;
            tLift = 18.0F;
            tSweep = 22.0F + Math.min(18.0F, horizontal * 30.0F);
            tElbow = 4.0F;
            tWrist = 4.0F;
            tTilt = 16.0F + Math.min(25.0F, horizontal * 40.0F);
            tAmp = 0.78F;
            tFreq = 1.45F + Math.min(0.9F, horizontal * 1.5F);
            tFlutter = 0.6F;
         } else if (vy > 0.04) {
            tSpread = 1.0F;
            tLift = 22.0F;
            tSweep = 20.0F;
            tElbow = 0.0F;
            tWrist = 2.0F;
            tTilt = 14.0F;
            tAmp = 1.0F;
            tFreq = 2.4F;
            tFlutter = 0.5F;
         } else {
            float fall = (float)Math.min(1.0, -vy / 0.8);
            tSpread = 1.0F;
            tLift = 12.0F - fall * 14.0F;
            tSweep = 26.0F + fall * 16.0F;
            tElbow = 0.0F;
            tWrist = -4.0F;
            tTilt = 18.0F + fall * 26.0F;
            tAmp = 0.12F + 0.1F * (1.0F - fall);
            tFreq = 3.0F;
            tFlutter = 0.6F + fall;
         }
      } else if (crouch) {
         tSpread = 0.0F;
         tLift = 40.0F;
         tSweep = 14.0F;
         tElbow = 12.0F;
         tWrist = 140.0F;
         tTilt = 16.0F;
         tAmp = 0.0F;
         tFreq = 1.0F;
         tFlutter = 0.0F;
      } else {
         float walk = Math.min(1.0F, horizontal / 0.28F);
         tSpread = 0.62F - walk * 0.14F;
         tLift = 20.0F + walk * 8.0F;
         tSweep = 16.0F + walk * 10.0F;
         tElbow = 12.0F;
         tWrist = 32.0F + walk * 24.0F;
         tTilt = 16.0F + walk * 10.0F;
         tAmp = 0.14F + walk * 0.08F;
         tFreq = 0.65F + walk * 0.35F;
         tFlutter = 0.16F + walk * 0.30F;
         float cycle = (time * 0.08F + s.seed * 7.0F) % 1.0F;
         float stretch = smooth(0.9F, 0.94F, cycle) * (1.0F - smooth(0.975F, 1.0F, cycle)) * (1.0F - walk);
         tSpread += stretch * 0.36F;
         tLift -= stretch * 10.0F;
         tWrist -= stretch * 28.0F;
         tElbow -= stretch * 8.0F;
         tAmp = Math.max(tAmp, stretch * 0.28F);
         tFreq = Math.max(tFreq, 0.95F);
      }

      var wingsMod = dev.nevervisuals.implement.features.modules.cosmetics.Wings.getInstance();
      if (wingsMod != null) {
         tFreq *= wingsMod.flapSpeed.getValue();
      }

      if (advance) {
         float r = 7.0F;
         s.spread = approach(s.spread, tSpread, r, dt);
         s.lift = approach(s.lift, tLift, r, dt);
         s.sweep = approach(s.sweep, tSweep, r, dt);
         s.elbow = approach(s.elbow, tElbow, r, dt);
         s.wrist = approach(s.wrist, tWrist, r, dt);
         s.tilt = approach(s.tilt, tTilt, r, dt);
         s.flapAmp = approach(s.flapAmp, tAmp, 5.0F, dt);
         s.flapFreq = approach(s.flapFreq, tFreq, 4.0F, dt);
         s.flutter = approach(s.flutter, tFlutter, 4.0F, dt);
         s.activity = approach(s.activity, Math.min(1.0F, tAmp + (onGround ? 0.0F : 0.4F)), 4.0F, dt);
         s.flapPhase = (s.flapPhase + s.flapFreq * dt) % 1.0F;
      }

      float breath = (float)Math.sin(time * 1.9F + s.seed * 6.28F);
      return new WingAnimator.Pose(
         s.spread,
         s.lift + breath * 2.5F * (1.0F - s.flapAmp),
         s.sweep,
         s.elbow,
         s.wrist + breath * 3.0F * (1.0F - s.spread),
         s.tilt,
         s.flapPhase,
         s.flapAmp,
         s.flutter,
         time,
         s.seed
      );
   }

   private static float smooth(float a, float b, float x) {
      float t = Math.max(0.0F, Math.min(1.0F, (x - a) / (b - a)));
      return t * t * (3.0F - 2.0F * t);
   }

   public record Pose(
      float spread, float lift, float sweep, float elbow, float wrist, float tilt, float flapPhase, float flapAmp, float flutter, float time, float seed
   ) {
   }

   public static final class State {
      float spread = 0.35F;
      float lift = 25.0F;
      float sweep = 18.0F;
      float elbow = 20.0F;
      float wrist = 70.0F;
      float tilt = 22.0F;
      float flapAmp;
      float flapFreq = 1.0F;
      float flapPhase;
      float flutter;
      float activity;
      long lastNanos;
      long touched;
      double lastY = Double.NaN;
      int airTicks;
      final float seed;
      private final double[] samples = new double[48];
      private volatile int sampleCount;
      private volatile long samplesAt;

      State(int id) {
         this.seed = id * 0.618034F % 1.0F;
      }

      public float activity() {
         return this.activity;
      }

      public boolean hasSamples() {
         return this.sampleCount > 0 && System.currentTimeMillis() - this.samplesAt < 400L;
      }

      public double[] randomSample(ThreadLocalRandom rnd) {
         int i = rnd.nextInt(Math.max(1, this.sampleCount));
         double jitter = 0.06;
         return new double[]{
            this.samples[i * 3] + (rnd.nextDouble() - 0.5) * jitter,
            this.samples[i * 3 + 1] + (rnd.nextDouble() - 0.5) * jitter,
            this.samples[i * 3 + 2] + (rnd.nextDouble() - 0.5) * jitter
         };
      }

      void setSamples(double[] points, int count) {
         int n = Math.min(count, this.samples.length / 3);
         System.arraycopy(points, 0, this.samples, 0, n * 3);
         this.sampleCount = n;
         this.samplesAt = System.currentTimeMillis();
      }
   }
}
