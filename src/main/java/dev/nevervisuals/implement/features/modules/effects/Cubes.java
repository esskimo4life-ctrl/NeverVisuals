package dev.nevervisuals.implement.features.modules.effects;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.Render3DUtil;
import dev.nevervisuals.implement.features.modules.client.Optimizations;

public class Cubes extends Module {
   private static final Identifier BLOOM = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/bloom.png");
   private static final long FADE_MS = 500L;
   private static final int[][] EDGES = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
   private static final int[][] DIAGONALS = {{0, 6}, {1, 7}, {3, 5}, {2, 4}};
   private static final float[][] CORNERS = {
      {-0.5F, -0.5F, -0.5F},
      {0.5F, -0.5F, -0.5F},
      {0.5F, -0.5F, 0.5F},
      {-0.5F, -0.5F, 0.5F},
      {-0.5F, 0.5F, -0.5F},
      {0.5F, 0.5F, -0.5F},
      {0.5F, 0.5F, 0.5F},
      {-0.5F, 0.5F, 0.5F}
   };

   private final ValueSetting amount = new ValueSetting("setting.cubes.amount.name", "setting.cubes.amount.desc")
      .setValue(45.0F)
      .range(1.0F, 100.0F);
   private final ValueSetting size = new ValueSetting("setting.cubes.size.name", "setting.cubes.size.desc")
      .setValue(1.0F)
      .range(0.25F, 3.0F);
   private final ValueSetting lineWidth = new ValueSetting("setting.cubes.linewidth.name", "setting.cubes.linewidth.desc")
      .setValue(1.8F)
      .range(1.0F, 4.0F);
   private final SelectSetting colorMode = new SelectSetting("setting.cubes.colormode.name", "setting.cubes.colormode.desc")
      .value("Sync", "Custom")
      .selected("Sync");
   private final ColorSetting customColor = new ColorSetting("setting.cubes.customcolor.name", "setting.cubes.customcolor.desc")
      .setColor(0xFFFFFFFF)
      .visible(() -> this.colorMode.isSelected("Custom"));

   private final List<Cubes.CubeParticle> particles = new ArrayList<>(100);
   private Object lastLevel;

   public static Cubes getInstance() {
      return Instance.get(Cubes.class);
   }

   public Cubes() {
      super("module.cubes.name", ModuleCategory.EFFECTS);
      this.setup(this.amount, this.size, this.lineWidth, this.colorMode, this.customColor);
   }

   @Override
   public void deactivate() {
      super.deactivate();
      this.reset();
   }

   private void reset() {
      this.particles.clear();
      this.lastLevel = null;
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.level == null) {
         this.reset();
         return;
      }

      if (mc.level != this.lastLevel) {
         this.particles.clear();
         this.lastLevel = mc.level;
      }

      long nowNanos = System.nanoTime();
      this.particles.removeIf(p -> p.expired(nowNanos));

      int targetCount = Math.min(100, this.amount.getInt());
      Optimizations opt = Optimizations.getInstance();
      if (opt != null && opt.isParticleLimitEnabled()) {
         targetCount = Math.min(targetCount, Math.max(8, opt.getMaxParticles() / 3));
      }

      while (this.particles.size() > targetCount) {
         this.particles.remove(0);
      }

      for (Cubes.CubeParticle p : this.particles) {
         p.tick();
      }

      if (this.particles.size() < targetCount) {
         ThreadLocalRandom rng = ThreadLocalRandom.current();
         Vec3 pos = mc.player.position().add(rng.nextDouble(-20.0, 20.0), rng.nextDouble(0.0, 5.5), rng.nextDouble(-20.0, 20.0));
         Vec3 vel = new Vec3(rng.nextDouble(-1.0, 1.0) * 0.04, rng.nextDouble(0.0, 2.0) * 0.04, rng.nextDouble(-1.0, 1.0) * 0.04);
         Vec3 spin = new Vec3(rng.nextDouble(-1.0, 1.0) * 0.04, rng.nextDouble(-1.0, 1.0) * 0.04, rng.nextDouble(-1.0, 1.0) * 0.04);
         long lifeMs = rng.nextLong(1500L, 4501L);
         float sz = (float)rng.nextDouble(0.14, 0.34);
         this.particles.add(new Cubes.CubeParticle(pos, vel, spin, sz, lifeMs, nowNanos));
      }
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent event) {
      if (!this.isEnabled() || mc.level == null || mc.player == null || mc.level != this.lastLevel || this.particles.isEmpty()) {
         return;
      }

      float partial = Mth.clamp(event.getPartialTicks(), 0.0F, 1.0F);
      long nowNanos = System.nanoTime();
      int baseColor = this.colorMode.isSelected("Custom") ? this.customColor.getColor() : ColorUtil.getClientColor();
      float sizeMult = this.size.getValue();
      float lw = this.lineWidth.getValue();
      Vec3[] cornersWorld = new Vec3[8];

      for (Cubes.CubeParticle p : this.particles) {
         float alpha = p.alpha(nowNanos);
         if (alpha <= 0.01F) {
            continue;
         }

         Vec3 center = p.previous.lerp(p.position, partial);
         Vec3 rot = p.previousRotation.lerp(p.rotation, partial);
         float cubeScale = p.size * sizeMult;
         Quaternionf q = new Quaternionf().rotationXYZ((float)rot.x, (float)rot.y, (float)rot.z);

         for (int i = 0; i < 8; i++) {
            float[] c = CORNERS[i];
            Vector3f v = new Vector3f(c[0], c[1], c[2]).rotate(q).mul(cubeScale);
            cornersWorld[i] = center.add(v.x, v.y, v.z);
         }

         Render3DUtil.drawBillboardAdditive(BLOOM, center, cubeScale * 2.1F, ColorUtil.multAlpha(baseColor, alpha * 0.36F), true);

         int diagCol = ColorUtil.multAlpha(baseColor, alpha * 0.35F);
         int edgeCol = ColorUtil.multAlpha(baseColor, alpha * 0.85F);
         for (int[] d : DIAGONALS) {
            Render3DUtil.drawLine(null, cornersWorld[d[0]], cornersWorld[d[1]], diagCol, diagCol, Math.max(1.0F, lw * 0.65F), true);
         }
         for (int[] e : EDGES) {
            Render3DUtil.drawLine(null, cornersWorld[e[0]], cornersWorld[e[1]], edgeCol, edgeCol, lw, true);
         }
      }
   }

   private static final class CubeParticle {
      Vec3 previous;
      Vec3 position;
      Vec3 velocity;
      Vec3 previousRotation = Vec3.ZERO;
      Vec3 rotation = Vec3.ZERO;
      Vec3 spin;
      final float size;
      final long lifetimeMs;
      final long birthNanos;

      CubeParticle(Vec3 pos, Vec3 vel, Vec3 spin, float size, long lifetimeMs, long birthNanos) {
         this.previous = pos;
         this.position = pos;
         this.velocity = vel;
         this.spin = spin;
         this.size = size;
         this.lifetimeMs = lifetimeMs;
         this.birthNanos = birthNanos;
      }

      void tick() {
         this.previous = this.position;
         this.previousRotation = this.rotation;
         this.position = this.position.add(this.velocity);
         this.rotation = this.rotation.add(this.spin);
         this.velocity = this.velocity.scale(0.98);
         this.spin = this.spin.scale(0.98);
      }

      boolean expired(long nowNanos) {
         return this.elapsedMs(nowNanos) >= this.lifetimeMs;
      }

      float alpha(long nowNanos) {
         long elapsed = this.elapsedMs(nowNanos);
         if (elapsed >= this.lifetimeMs) {
            return 0.0F;
         }
         float in = (float)elapsed / FADE_MS;
         float out = (float)(this.lifetimeMs - elapsed) / FADE_MS;
         return Math.min(1.0F, Math.min(in, out));
      }

      private long elapsedMs(long nowNanos) {
         return Math.max(0L, (nowNanos - this.birthNanos) / 1_000_000L);
      }
   }
}
