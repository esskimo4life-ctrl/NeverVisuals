package dev.nevervisuals.implement.features.modules.effects;

import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.event.events.world.PlayerLeaveWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.Render3DUtil;

public class LineGlyphes extends Module {
   public final ValueSetting count = new ValueSetting("setting.lineglyphes.count.name", "setting.lineglyphes.count.desc")
      .setValue(8.0F)
      .range(1.0F, 32.0F);
   public final ValueSetting radius = new ValueSetting("setting.lineglyphes.radius.name", "setting.lineglyphes.radius.desc")
      .setValue(16.0F)
      .range(4.0F, 48.0F);
   public final ValueSetting speed = new ValueSetting("setting.lineglyphes.speed.name", "setting.lineglyphes.speed.desc")
      .setValue(0.25F)
      .range(0.05F, 1.0F);
   public final ValueSetting climb = new ValueSetting("setting.lineglyphes.climb.name", "setting.lineglyphes.climb.desc")
      .setValue(0.35F)
      .range(0.0F, 1.5F);
   public final ValueSetting length = new ValueSetting("setting.lineglyphes.length.name", "setting.lineglyphes.length.desc")
      .setValue(40.0F)
      .range(6.0F, 120.0F);
   public final SelectSetting colorMode = new SelectSetting("setting.lineglyphes.colormode.name", "setting.lineglyphes.colormode.desc")
      .value("Client", "Custom")
      .selected("Client");
   public final ColorSetting color = new ColorSetting("setting.lineglyphes.color.name", "setting.lineglyphes.color.desc")
      .setColor(0xFFB07FFF)
      .visible(() -> this.colorMode.isSelected("Custom"));
   public final ValueSetting wiggle = new ValueSetting("setting.lineglyphes.wiggle.name", "setting.lineglyphes.wiggle.desc")
      .setValue(0.5F)
      .range(0.0F, 2.0F);
   public final ValueSetting wiggleSpeed = new ValueSetting("setting.lineglyphes.wigglespeed.name", "setting.lineglyphes.wigglespeed.desc")
      .setValue(0.35F)
      .range(0.05F, 1.5F);
   public final ValueSetting lifetime = new ValueSetting("setting.lineglyphes.lifetime.name", "setting.lineglyphes.lifetime.desc")
      .setValue(6000.0F)
      .range(800.0F, 20000.0F);
   public final ValueSetting width = new ValueSetting("setting.lineglyphes.width.name", "setting.lineglyphes.width.desc")
      .setValue(3.0F)
      .range(1.0F, 8.0F);

   private final List<Snake> snakes = new ArrayList<>();
   private final Random random = new Random();

   public static LineGlyphes getInstance() {
      return Instance.get(LineGlyphes.class);
   }

   public LineGlyphes() {
      super("module.lineglyphes.name", ModuleCategory.EFFECTS);
      this.setup(this.count, this.radius, this.speed, this.climb, this.length, this.colorMode, this.color, this.wiggle, this.wiggleSpeed, this.lifetime, this.width);
   }

   @Override
   public void deactivate() {
      this.snakes.clear();
      super.deactivate();
   }

   @EventHandler
   public void onWorldLeave(PlayerLeaveWorldEvent e) {
      this.snakes.clear();
   }

   @EventHandler
   public void onTick(TickEvent e) {
      if (!this.isEnabled() || mc.level == null || mc.player == null) {
         this.snakes.clear();
         return;
      }

      long now = System.currentTimeMillis();
      double stepSize = this.speed.getValue();
      double climbRate = this.climb.getValue();
      double turnRate = this.wiggle.getValue() * 0.35;
      double wigglePhaseStep = this.wiggleSpeed.getValue();
      int maxPoints = this.length.getInt();
      double keepDistSqr = Math.pow(this.radius.getValue() * 2.0, 2.0);
      Vec3 eye = mc.player.getEyePosition();

      Iterator<Snake> it = this.snakes.iterator();
      while (it.hasNext()) {
         Snake snake = it.next();
         if (!snake.finished(now) && snake.head().distanceToSqr(eye) <= keepDistSqr) {
            snake.advance(stepSize, climbRate, turnRate, wigglePhaseStep, maxPoints);
         } else {
            it.remove();
         }
      }

      int wanted = this.count.getInt();
      for (int attempt = 0; attempt < 4 && this.snakes.size() < wanted; attempt++) {
         this.snakes.add(this.createSnake(now));
      }
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent e) {
      if (!this.isEnabled() || mc.level == null || mc.player == null || this.snakes.isEmpty()) {
         return;
      }

      Pose entry = e.getStack().last();
      long now = System.currentTimeMillis();
      int baseColor = this.colorMode.isSelected("Custom") ? this.color.getColor() : ColorUtil.getClientColor();
      int secondary = ColorUtil.getClientColorFade(180);
      float lineW = this.width.getValue();

      for (Snake snake : this.snakes) {
         if (snake.points.size() < 2) {
            continue;
         }
         float progress = snake.progress(now);
         float alpha = progress <= 0.75F ? 1.0F : 1.0F - smoothstep((progress - 0.75F) / 0.25F);
         if (alpha <= 0.01F) {
            continue;
         }

         int n = snake.points.size();
         for (int i = 0; i < n - 1; i++) {
            float p0 = (float)i / (n - 1);
            float p1 = (float)(i + 1) / (n - 1);
            int c0 = ColorUtil.multAlpha(ColorUtil.overCol(baseColor, secondary, p0), alpha * Math.clamp(p0 * 2.2F, 0.0F, 1.0F));
            int c1 = ColorUtil.multAlpha(ColorUtil.overCol(baseColor, secondary, p1), alpha * Math.clamp(p1 * 2.2F, 0.0F, 1.0F));
            Vec3 a = snake.points.get(i);
            Vec3 b = snake.points.get(i + 1);
            Render3DUtil.drawLine(entry, a, b, ColorUtil.multAlpha(c0, 0.28F), ColorUtil.multAlpha(c1, 0.28F), lineW * 2.2F, true);
            Render3DUtil.drawLine(entry, a, b, c0, c1, lineW, true);
         }
      }
   }

   private Snake createSnake(long now) {
      double spawnRadius = this.radius.getValue();
      double angle = this.random.nextDouble() * (Math.PI * 2.0);
      double distance = spawnRadius * (0.3 + 0.7 * this.random.nextDouble());
      Vec3 start = mc.player.position().add(Math.cos(angle) * distance, -1.0 + this.random.nextDouble() * 2.0, Math.sin(angle) * distance);
      return new Snake(
         start,
         this.random.nextDouble() * (Math.PI * 2.0),
         this.random.nextDouble() * (Math.PI * 2.0),
         this.random.nextBoolean() ? 1.0 : -1.0,
         now,
         this.lifetime.getValue()
      );
   }

   private static float smoothstep(float value) {
      float clamped = Math.clamp(value, 0.0F, 1.0F);
      return clamped * clamped * (3.0F - 2.0F * clamped);
   }

   private static final class Snake {
      private final List<Vec3> points = new ArrayList<>();
      private final long createdAt;
      private final float lifetimeMs;
      private final double turnDirection;
      private double heading;
      private double phase;

      private Snake(Vec3 start, double heading, double phase, double turnDirection, long createdAt, float lifetimeMs) {
         this.points.add(start);
         this.heading = heading;
         this.phase = phase;
         this.turnDirection = turnDirection;
         this.createdAt = createdAt;
         this.lifetimeMs = lifetimeMs;
      }

      private Vec3 head() {
         return this.points.getLast();
      }

      private void advance(double stepSize, double climbRate, double turnRate, double phaseStep, int maxPoints) {
         this.phase += phaseStep;
         this.heading += Math.sin(this.phase) * turnRate * this.turnDirection;
         double rise = climbRate * stepSize * (0.55 + 0.45 * Math.sin(this.phase * 0.5));
         Vec3 head = this.head();
         this.points.add(new Vec3(head.x + Math.cos(this.heading) * stepSize, head.y + rise, head.z + Math.sin(this.heading) * stepSize));
         while (this.points.size() > Math.max(2, maxPoints)) {
            this.points.removeFirst();
         }
      }

      private float progress(long now) {
         return Math.clamp((float)(now - this.createdAt) / this.lifetimeMs, 0.0F, 1.0F);
      }

      private boolean finished(long now) {
         return (float)(now - this.createdAt) >= this.lifetimeMs;
      }
   }
}
