package dev.nevervisuals.implement.features.modules.effects;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.Render3DUtil;

public class ThunderShatter extends Module {
   private static final Identifier BLOOM = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/bloom.png");
   private static final double GRAVITY = 9.3;
   private static final int MAX_BURSTS = 4;

   private final SelectSetting colorMode = new SelectSetting("setting.thundershatter.colormode.name", "setting.thundershatter.colormode.desc")
      .value("Sync", "Gold", "Custom")
      .selected("Gold");
   private final ColorSetting customColor = new ColorSetting("setting.thundershatter.customcolor.name", "setting.thundershatter.customcolor.desc")
      .setColor(0xFF60A5FA)
      .visible(() -> this.colorMode.isSelected("Custom"));
   private final ValueSetting shardCount = new ValueSetting("setting.thundershatter.shards.name", "setting.thundershatter.shards.desc")
      .setValue(16.0F)
      .range(6.0F, 32.0F);
   private final ValueSetting duration = new ValueSetting("setting.thundershatter.duration.name", "setting.thundershatter.duration.desc")
      .setValue(1600.0F)
      .range(900.0F, 2800.0F);
   private final ValueSetting force = new ValueSetting("setting.thundershatter.force.name", "setting.thundershatter.force.desc")
      .setValue(1.0F)
      .range(0.5F, 1.8F);
   private final BooleanSetting flash = new BooleanSetting("setting.thundershatter.flash.name", "setting.thundershatter.flash.desc")
      .setValue(true);
   private final BooleanSetting shockwaves = new BooleanSetting("setting.thundershatter.shockwaves.name", "setting.thundershatter.shockwaves.desc")
      .setValue(true);
   private final BooleanSetting trails = new BooleanSetting("setting.thundershatter.trails.name", "setting.thundershatter.trails.desc")
      .setValue(true);
   private final BooleanSetting sparks = new BooleanSetting("setting.thundershatter.sparks.name", "setting.thundershatter.sparks.desc")
      .setValue(true);

   private final List<ThunderShatter.Burst> bursts = new ArrayList<>();

   public static ThunderShatter getInstance() {
      return Instance.get(ThunderShatter.class);
   }

   public ThunderShatter() {
      super("module.thundershatter.name", ModuleCategory.EFFECTS);
      this.setup(this.colorMode, this.customColor, this.shardCount, this.duration, this.force, this.flash, this.shockwaves, this.trails, this.sparks);
   }

   @Override
   public void deactivate() {
      super.deactivate();
      this.bursts.clear();
   }

   @EventHandler
   public void onWorldJoin(PlayerJoinWorldEvent event) {
      this.bursts.clear();
   }

   public void onTotemPop(Entity entity) {
      if (!this.isEnabled() || mc.level == null || mc.player == null || !(entity instanceof Player player)) {
         return;
      }
      if (player.distanceToSqr(mc.player) > 4096.0) {
         return;
      }

      long nowNanos = System.nanoTime();
      Random rng = new Random(nowNanos ^ player.getUUID().getLeastSignificantBits());
      Vec3 center = player.position().add(0.0, player.getBbHeight() * 0.53, 0.0);
      int count = this.shardCount.getInt();
      List<ThunderShatter.Shard> shards = new ArrayList<>(count);
      double power = this.force.getValue();

      for (int i = 0; i < count; i++) {
         double ang = (i + rng.nextDouble() * 0.38) * Math.PI * 2.0 / count;
         Vec3 dir = new Vec3(Math.cos(ang), 0.0, Math.sin(ang));
         Vec3 vel = dir.scale((0.7 + rng.nextDouble() * 0.65) * power)
            .add(0.0, (0.35 + rng.nextDouble() * 0.78) * power, 0.0);
         shards.add(
            new ThunderShatter.Shard(
               center.add(dir.scale(0.1 + rng.nextDouble() * 0.11)),
               vel,
               ang,
               0.055 + rng.nextDouble() * 0.04,
               3.0 + rng.nextDouble() * 5.0
            )
         );
      }

      while (this.bursts.size() >= MAX_BURSTS) {
         this.bursts.remove(0);
      }
      this.bursts.add(new ThunderShatter.Burst(player, center, nowNanos, shards, rng));
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent event) {
      if (!this.isEnabled() || this.bursts.isEmpty() || mc.level == null || mc.player == null) {
         return;
      }

      long nowNanos = System.nanoTime();
      double durNanos = this.duration.getValue() * 1_000_000.0;
      int accent = this.colorMode.isSelected("Custom")
         ? this.customColor.getColor()
         : (this.colorMode.isSelected("Sync") ? ColorUtil.getClientColor() : 0xFFFFD36B);
      float partial = Mth.clamp(event.getPartialTicks(), 0.0F, 1.0F);

      for (int i = this.bursts.size() - 1; i >= 0; i--) {
         ThunderShatter.Burst burst = this.bursts.get(i);
         double progress = (nowNanos - burst.started) / durNanos;
         if (progress >= 1.0) {
            this.bursts.remove(i);
            continue;
         }
         if (burst.center.distanceToSqr(mc.player.position()) > 4900.0) {
            continue;
         }

         double dt = Math.max(0.0, Math.min(0.05, (nowNanos - burst.lastFrame) / 1.0E9));
         burst.lastFrame = nowNanos;
         this.advance(burst, dt, nowNanos);
         this.drawBurst(burst, progress, nowNanos, accent);
         if (this.shockwaves.isValue()) {
            this.drawBodyLightning(burst, (nowNanos - burst.started) / 1.0E9, partial, accent);
         }
      }
   }

   private void drawBurst(ThunderShatter.Burst burst, double progress, long nowNanos, int accent) {
      double power = this.force.getValue();
      float arcFade = (float)Math.max(0.0, 1.0 - smooth(progress / 0.46));

      if (this.flash.isValue() && progress < 0.20) {
         double sine = Math.sin(Math.PI * progress / 0.20);
         float flashAlpha = (float)(sine * 0.90);
         double reach = (0.20 + easeOut(progress / 0.20) * 0.90) * power;
         Render3DUtil.drawBillboardAdditive(BLOOM, burst.center, (float)(reach * 2.2), ColorUtil.multAlpha(accent, flashAlpha * 0.72F), true);
         Render3DUtil.drawBillboardAdditive(BLOOM, burst.center, (float)(reach * 1.1), ColorUtil.multAlpha(0xFFFFFFFF, flashAlpha), true);

         for (int i = 0; i < 8; i++) {
            double ang = i / 8.0 * Math.PI * 2.0 + 0.13;
            Vec3 end = burst.center.add(Math.cos(ang) * reach, Math.sin(ang * 2.0) * reach * 0.3, Math.sin(ang) * reach);
            int col = (i % 3 == 0) ? 0xFFFFFAE5 : accent;
            drawBolt(burst.center, end, 0.11, burst.seed + i * 11.7, flashAlpha, col);
         }

         for (int i = 0; i < 5; i++) {
            double ang = i * Math.PI * 2.0 / 5.0;
            Vec3 side = new Vec3(Math.cos(ang) * reach * 0.45, 0.0, Math.sin(ang) * reach * 0.45);
            Vec3 apex = burst.center.add(0.0, reach * 0.48, 0.0);
            Vec3 rim = burst.center.add(side);
            Vec3 base = burst.center.add(side.scale(0.5)).add(0.0, -reach * 0.25, 0.0);
            Render3DUtil.drawTriangle(null, apex, rim, base, ColorUtil.multAlpha(0xFFFFFAE5, (float)(0.22 * sine)), true);
         }
      }

      if (progress < 0.43) {
         for (int i = 0; i < burst.shards.size(); i++) {
            ThunderShatter.Shard shard = burst.shards.get(i);
            if (shard.landedAt == 0L) {
               if ((i & 1) == 0) {
                  drawBolt(burst.center, shard.position, 0.072, shard.seed * 31.0 + burst.seed, arcFade * 0.68F, accent);
               }
               if (i % 3 == 0 && i + 1 < burst.shards.size()) {
                  ThunderShatter.Shard next = burst.shards.get(i + 1);
                  if (next.landedAt == 0L) {
                     drawBolt(shard.position, next.position, 0.052, shard.seed * 17.0, arcFade * 0.48F, 0xFFFFFAE5);
                  }
               }
            }
         }
      }

      for (ThunderShatter.Shard shard : burst.shards) {
         double landedSec = shard.landedAt == 0L ? 0.0 : (nowNanos - shard.landedAt) / 1.0E9;
         double alphaD = shard.landedAt == 0L
            ? smooth(progress / 0.08) * (1.0 - smooth((progress - 0.62) / 0.38))
            : 1.0 - smooth(landedSec / 0.26);
         if (alphaD <= 0.005) {
            continue;
         }

         float alpha = (float)alphaD;
         Vec3 forward = shard.landedAt == 0L && shard.velocity.lengthSqr() > 0.01
            ? shard.velocity.normalize()
            : new Vec3(Math.cos(shard.angle), 0.15, Math.sin(shard.angle)).normalize();
         Vec3 side = new Vec3(-Math.sin(shard.angle), 0.0, Math.cos(shard.angle));
         Vec3 tip = shard.position.add(forward.scale(shard.size * 2.1));
         Vec3 left = shard.position.add(side.scale(shard.size * 0.24));
         Vec3 right = shard.position.subtract(side.scale(shard.size * 0.24));

         int glassFill = ColorUtil.multAlpha(ColorUtil.overCol(accent, 0xFFFFFFFF, 0.35F), alpha * 0.72F);
         int glassEdge = ColorUtil.multAlpha(0xFFFFFFFF, alpha * 0.90F);
         Render3DUtil.drawTriangle(null, tip, left, right, glassFill, true);
         Render3DUtil.drawLine(null, tip, left, glassEdge, glassEdge, 1.3F, true);
         Render3DUtil.drawLine(null, tip, right, glassEdge, glassEdge, 1.3F, true);
         Render3DUtil.drawLine(null, left, right, glassEdge, glassEdge, 1.1F, true);

         if (this.trails.isValue() && shard.landedAt == 0L) {
            drawBolt(shard.position, shard.position.subtract(forward.scale(shard.size * 1.5)), 0.024, shard.seed * 23.3, alpha * 0.55F, accent);
         }

         if (this.sparks.isValue() && shard.landedAt != 0L && landedSec < 0.18) {
            float sparkAlpha = (float)((1.0 - smooth(landedSec / 0.18)) * 0.80);
            for (int j = 0; j < 3; j++) {
               double sang = shard.angle + j * Math.PI * 2.0 / 3.0;
               Vec3 end = shard.position.add(Math.cos(sang) * 0.18, 0.025 + j * 0.018, Math.sin(sang) * 0.18);
               drawBolt(shard.position.add(0.0, 0.018, 0.0), end, 0.044, shard.seed * 40.0 + j * 9.0, sparkAlpha, j == 0 ? 0xFFFFFAE5 : accent);
            }
         }
      }

      if (this.sparks.isValue()) {
         for (ThunderShatter.Dust dust : burst.dust) {
            double lifeFrac = (nowNanos - dust.started) / (dust.life * 1.0E9);
            double fade = 1.0 - smooth(lifeFrac);
            float sz = (float)(0.05 + 0.08 * (1.0 - lifeFrac));
            Render3DUtil.drawBillboardAdditive(BLOOM, dust.position, sz, ColorUtil.multAlpha(accent, (float)(0.70 * fade)), true);
         }
      }
   }

   private void drawBodyLightning(ThunderShatter.Burst burst, double elapsedSec, float partial, int accent) {
      if (elapsedSec < 0.0 || elapsedSec >= 1.0 || burst.owner.isRemoved() || !burst.owner.isAlive() || burst.owner.level() != mc.level) {
         return;
      }
      if (burst.owner == mc.player && mc.options.getCameraType().isFirstPerson()) {
         return;
      }

      double fade = smooth(elapsedSec / 0.085) * (1.0 - smooth((elapsedSec - 0.72) / 0.28));
      if (fade < 0.005) {
         return;
      }

      Vec3 pos = burst.owner.getPosition(partial);
      double yaw = Math.toRadians(burst.owner.getYRot());
      double h = Math.max(0.52, burst.owner.getBbHeight());
      double w = Math.max(0.25, burst.owner.getBbWidth() * 0.57 + 0.065);
      double spin = elapsedSec * Math.PI * 3.75 + yaw;

      for (int helix = 0; helix < 3; helix++) {
         double offset = helix * Math.PI * 2.0 / 3.0;
         Vec3 prev = null;
         for (int step = 0; step <= 23; step++) {
            double t = step / 23.0;
            double ang = spin + offset + t * Math.PI * 3.25 + 0.095 * Math.sin(elapsedSec * 26.0 + t * 13.0 + helix);
            double rad = w + 0.028 * Math.sin(t * 24.0 - elapsedSec * 19.0 + helix * 2.0);
            double py = 0.16 + (h - 0.3) * t + 0.027 * Math.sin(ang * 2.0 + elapsedSec * 13.0);
            Vec3 cur = pos.add(Math.cos(ang) * rad, py, Math.sin(ang) * rad);
            if (prev != null) {
               double segFade = smooth(t / 0.13) * (1.0 - smooth((t - 0.86) / 0.14));
               float alpha = (float)(fade * segFade * (helix == 0 ? 0.95 : 0.73));
               int col = (helix == 1 && step % 4 == 0) ? 0xFFFFFAE5 : accent;
               drawBolt(prev, cur, helix == 0 ? 0.05 : 0.04, burst.seed + helix * 43.7 + step * 1.79, alpha, col);
               if (step > 3 && step < 20 && (step + helix * 3) % 7 == 0) {
                  Vec3 twig = cur.add(Math.cos(ang) * 0.115, 0.09 + 0.035 * Math.sin(elapsedSec * 20.0 + step), Math.sin(ang) * 0.115);
                  drawBolt(cur, twig, 0.03, burst.seed + 207.0 + step * 12.0 + helix, alpha * 0.52F, 0xFFFFFAE5);
               }
            }
            prev = cur;
         }
      }
   }

   private static void drawBolt(Vec3 start, Vec3 end, double jitter, double seed, float alpha, int color) {
      if (alpha <= 0.01F) {
         return;
      }
      int segments = 4;
      Vec3 diff = end.subtract(start);
      double len = diff.length();
      if (len < 1.0E-4) {
         return;
      }
      Vec3 dir = diff.scale(1.0 / len);
      Vec3 perpA = Math.abs(dir.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(-dir.z, 0.0, dir.x).normalize();
      Vec3 perpB = dir.cross(perpA);

      int outer = ColorUtil.multAlpha(color, alpha * 0.85F);
      int core = ColorUtil.multAlpha(0xFFFFFFFF, alpha * 0.95F);
      Vec3 prev = start;
      for (int i = 1; i <= segments; i++) {
         double t = (double)i / segments;
         Vec3 base = start.lerp(end, t);
         if (i < segments) {
            double jA = Math.sin(seed * 3.17 + i * 7.31) * jitter;
            double jB = Math.cos(seed * 2.41 + i * 5.93) * jitter;
            base = base.add(perpA.scale(jA)).add(perpB.scale(jB));
         }
         Render3DUtil.drawLine(null, prev, base, outer, outer, 2.8F * alpha + 0.8F, true);
         Render3DUtil.drawLine(null, prev, base, core, core, 1.2F * alpha + 0.4F, true);
         prev = base;
      }
   }

   private void advance(ThunderShatter.Burst burst, double dt, long nowNanos) {
      for (ThunderShatter.Shard shard : burst.shards) {
         if (shard.landedAt == 0L) {
            Vec3 vel = shard.velocity.add(0.0, -GRAVITY * dt, 0.0);
            Vec3 next = shard.position.add(vel.scale(dt));
            if (vel.y < 0.0) {
               BlockHitResult hit = mc.level.clip(new ClipContext(shard.position, next.add(0.0, -0.025, 0.0), Block.COLLIDER, Fluid.NONE, mc.player));
               if (hit.getType() == Type.BLOCK && hit.getDirection() == Direction.UP) {
                  shard.position = hit.getLocation().add(0.0, 0.014, 0.0);
                  shard.velocity = Vec3.ZERO;
                  shard.landedAt = nowNanos;
                  if (this.sparks.isValue() && burst.dust.size() < 100) {
                     for (int i = 0; i < 3; i++) {
                        double ang = shard.angle + (i - 1) * 1.5 + burst.random.nextDouble() * 0.5;
                        Vec3 dv = new Vec3(Math.cos(ang) * 0.35, 0.22 + burst.random.nextDouble() * 0.4, Math.sin(ang) * 0.35);
                        burst.dust.add(new ThunderShatter.Dust(shard.position, dv, nowNanos, 0.34 + burst.random.nextDouble() * 0.24));
                     }
                  }
                  continue;
               }
            }
            shard.position = next;
            shard.velocity = vel.scale(0.997);
            shard.angle += shard.spin * dt;
         }
      }

      for (ThunderShatter.Dust dust : burst.dust) {
         if (nowNanos - dust.started <= dust.life * 1.0E9) {
            Vec3 dv = dust.velocity.add(0.0, -6.7 * dt, 0.0);
            Vec3 next = dust.position.add(dv.scale(dt));
            if (dv.y < 0.0) {
               BlockHitResult hit = mc.level.clip(new ClipContext(dust.position, next.add(0.0, -0.015, 0.0), Block.COLLIDER, Fluid.NONE, mc.player));
               if (hit.getType() == Type.BLOCK && hit.getDirection() == Direction.UP) {
                  next = hit.getLocation().add(0.0, 0.009, 0.0);
                  dv = new Vec3(dv.x * 0.58, -dv.y * 0.13, dv.z * 0.58);
               }
            }
            dust.position = next;
            dust.velocity = dv;
         }
      }
      burst.dust.removeIf(d -> (nowNanos - d.started) > d.life * 1.0E9);
   }

   private static double smooth(double value) {
      value = Math.max(0.0, Math.min(1.0, value));
      return value * value * (3.0 - 2.0 * value);
   }

   private static double easeOut(double progress) {
      progress = Math.max(0.0, Math.min(1.0, progress));
      return 1.0 - Math.pow(1.0 - progress, 3.0);
   }

   private static final class Burst {
      final Player owner;
      final Vec3 center;
      final long started;
      long lastFrame;
      final List<ThunderShatter.Shard> shards;
      final List<ThunderShatter.Dust> dust = new ArrayList<>();
      final Random random;
      final double seed;

      Burst(Player owner, Vec3 center, long started, List<ThunderShatter.Shard> shards, Random random) {
         this.owner = owner;
         this.center = center;
         this.started = started;
         this.lastFrame = started;
         this.shards = shards;
         this.random = random;
         this.seed = random.nextDouble() * 1000.0;
      }
   }

   private static final class Dust {
      Vec3 position;
      Vec3 velocity;
      final long started;
      final double life;

      Dust(Vec3 position, Vec3 velocity, long started, double life) {
         this.position = position;
         this.velocity = velocity;
         this.started = started;
         this.life = life;
      }
   }

   private static final class Shard {
      Vec3 position;
      Vec3 velocity;
      double angle;
      final double size;
      final double spin;
      final float seed;
      long landedAt;

      Shard(Vec3 position, Vec3 velocity, double angle, double size, double spin) {
         this.position = position;
         this.velocity = velocity;
         this.angle = angle;
         this.size = size;
         this.spin = spin;
         this.seed = (float)(angle * 1.319 + size * 23.47);
      }
   }
}
