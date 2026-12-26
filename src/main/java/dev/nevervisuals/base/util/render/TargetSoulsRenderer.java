package dev.nevervisuals.base.util.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import dev.nevervisuals.api.feature.module.ITargetRenderModule;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.implement.features.modules.effects.render.ParticleBatchRenderer;

/**
 * 120Hz damped-spring Lissajous Souls TargetESP with Catmull-Rom spline trails.
 */
public final class TargetSoulsRenderer implements QuickImports {
   private static final Identifier ICON_BLOOM = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/never_bloom.png");
   private static final double STEP_DT = 1.0 / 120.0;
   private static final int RING_CAP = 96;
   private static final double GOLDEN_ANGLE = 2.399963229728653;

   private static final Map<Integer, EntitySoulsState> STATES = new HashMap<>();
   private static final PoseStack SCRATCH = new PoseStack();

   private TargetSoulsRenderer() {
   }

   public static void clear() {
      STATES.clear();
   }

   private static final Identifier CHEVRON = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/chevron.png");
   private static final Identifier RIM = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/jump_ring.png");

   private static Identifier sprite(String name) {
      return Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/" + name + ".png");
   }

   private static final Identifier[] FLIGHT = {sprite("flight0"), sprite("flight1"), sprite("flight2"), sprite("flight3"), sprite("flight4")};
   private static final Identifier[] CARDS = {sprite("diamond"), sprite("spade")};

   public static void orbit(LivingEntity target, float animation, float red, ITargetRenderModule module, String style) {
      boolean arrows = "Chevrons".equals(style);
      boolean birds = "Birds".equals(style);
      boolean cards = "Cards".equals(style);
      if (animation <= 0.01F) return;
      Camera camera = mc.gameRenderer.getMainCamera();
      Vec3 center = MathUtil.interpolate(target).subtract(camera.position());
      int[] colors = module.getCustomColors();
      int count = Mth.clamp(module.getSoulsCount(), 1, 8);
      double time = System.nanoTime() * 1E-9 * module.getSoulsSpeed();
      double radius = target.getBbWidth() * 0.68 + 0.32;
      int samples = birds || cards ? 1 : arrows ? 3 : 14;
      for (int i = 0; i < count; ++i) {
         double phase = i * Math.PI * 2 / count;
         int tint = colors == null || colors.length == 0 ? ColorUtil.fade(45 * i) : colors[i % colors.length];
         if (red > 0) tint = ColorUtil.gradientToRed(tint, red);
         for (int k = 0; k < samples; ++k) {
            double t = time - k * module.getSoulsTrail() * (arrows ? 0.085 : 0.016);
            double a = phase + t * 3.3;
            double lift = arrows ? 0.19 * Math.sin(t * 3 + phase) : 0.32 * Math.sin(a * 2 + phase);
            float fade = 1 - (float)k / samples;
            float size = module.getSoulsSize() * animation * (arrows ? 0.30F : 0.22F) * (0.48F + 0.52F * fade);
            SCRATCH.setIdentity();
            SCRATCH.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
            SCRATCH.mulPose(Axis.YP.rotationDegrees(camera.yRot() + 180));
            SCRATCH.translate(center.x + radius * Math.cos(a), center.y + target.getBbHeight() * (0.53 + lift),
               center.z + radius * Math.sin(a));
            SCRATCH.mulPose(Axis.YP.rotationDegrees(-camera.yRot()));
            SCRATCH.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
            if (birds || cards) {
               double beat = t * 9 + phase;
               float tilt = (float)(cards ? 28 * Math.sin(a) : 12 * Math.cos(beat));
               SCRATCH.mulPose(Axis.ZP.rotationDegrees(tilt));
               if (cards) SCRATCH.scale((float)(0.35 + 0.65 * Math.abs(Math.cos(a))), 1, 1);
               Identifier texture = cards ? CARDS[i % 2] : FLIGHT[(int)Math.round(2 + 2 * Math.sin(beat))];
               int color = cards ? 0xFFFFFFFF : ColorUtil.overCol(tint, 0xFFFFFFFF, 0.72F);
               if (cards && red > 0) color = ColorUtil.gradientToRed(color, red);
               ParticleBatchRenderer.queueGhost(SCRATCH.last().pose(), texture, size * (birds ? 2.3F : 1.9F),
                  ColorUtil.multAlpha(color, animation), "Alpha");
               continue;
            }
            SCRATCH.mulPose(Axis.ZP.rotationDegrees(arrows ? (i % 2 == 0 ? 180 : 0) : (float)(35 * Math.sin(a))));
            if (!arrows) SCRATCH.scale(1.22F, 0.73F, 1);
            float alpha = animation * fade * fade;
            ParticleBatchRenderer.queueGhost(SCRATCH.last().pose(), ICON_BLOOM, size * 1.8F,
               ColorUtil.multAlpha(tint, alpha * (arrows ? 0.54F : 0.16F)), "Plasma");
            ParticleBatchRenderer.queueGhost(SCRATCH.last().pose(), arrows ? CHEVRON : RIM, size,
               ColorUtil.multAlpha(ColorUtil.overCol(tint, 0xFFFFFFFF, fade * 0.85F), alpha), "Smoke");
         }
      }
   }

   public static void render(LivingEntity target, float animation, float red, ITargetRenderModule module) {
      if (target == null || animation <= 0.01F) {
         return;
      }

      Camera camera = mc.gameRenderer.getMainCamera();
      Vec3 camPos = camera.position();
      Vec3 interpPos = MathUtil.interpolate(target);
      double centerX = interpPos.x;
      double centerY = interpPos.y + target.getBbHeight() * 0.52;
      double centerZ = interpPos.z;

      int count = Math.max(1, Math.min(8, module.getSoulsCount()));
      float sizeScale = module.getSoulsSize();
      float speedScale = module.getSoulsSpeed();
      float trailScale = module.getSoulsTrail();

      EntitySoulsState state = STATES.computeIfAbsent(target.getId(), id -> new EntitySoulsState(centerX, centerY, centerZ));
      state.lastSeenMs = System.currentTimeMillis();
      state.ensureCount(count, centerX, centerY, centerZ);

      long nowNs = System.nanoTime();
      double frameDt = state.lastNs == 0L ? STEP_DT : Math.min(0.08, (nowNs - state.lastNs) / 1.0E9);
      state.lastNs = nowNs;
      state.accumulator += frameDt;
      state.clock += frameDt * speedScale;

      if (target.hurtTime > state.lastHurtTime && target.hurtTime >= 8) {
         state.triggerHitImpulse(centerX, centerY, centerZ);
      }
      state.lastHurtTime = target.hurtTime;

      boolean dying = target.isDeadOrDying() || !target.isAlive();
      double bbW = Math.max(0.55, target.getBbWidth());
      double bbH = Math.max(0.9, target.getBbHeight());
      double orbitR = (bbW * 0.65 + 0.38) * sizeScale;
      double orbitH = bbH * 0.36;

      int maxSteps = 10;
      int steps = 0;
      while (state.accumulator >= STEP_DT && steps < maxSteps) {
         state.accumulator -= STEP_DT;
         steps++;
         state.simClock += STEP_DT * speedScale;
         for (int i = 0; i < count; i++) {
            Spirit s = state.spirits[i];
            double phase = i * GOLDEN_ANGLE;
            double ax = centerX + Math.cos(state.simClock * 2.4 + phase) * orbitR;
            double ay = centerY + Math.sin(state.simClock * 1.7 + phase * 1.7) * orbitH;
            double az = centerZ + Math.sin(state.simClock * 2.71 + phase) * orbitR;
            if (dying) {
               ay += 3.2 * (1.0 - animation);
            }
            s.step(ax, ay, az, dying ? 2.2 : 1.6, 0.88, STEP_DT);
         }
      }

      if (steps == 0) {
         for (int i = 0; i < count; i++) {
            state.spirits[i].pushSample(state.spirits[i].x, state.spirits[i].y, state.spirits[i].z);
         }
      }

      int samples = Mth.clamp(Math.round(48.0F * trailScale), 18, 90);
      int[] customColors = module.getCustomColors();

      for (int i = 0; i < count; i++) {
         Spirit s = state.spirits[i];
         if (s.ringCount < 4) {
            continue;
         }
         int baseCol = customColors != null && customColors.length > 0
            ? customColors[i % customColors.length]
            : ColorUtil.fade(i * 45);
         if (red > 0.0F) {
            baseCol = ColorUtil.gradientToRed(baseCol, red);
         }

         for (int k = 0; k < samples; k++) {
            float u = (float)k / Math.max(1, samples - 1);
            double histIdx = u * Math.min(s.ringCount - 2, RING_CAP - 3);
            Vec3 pos = s.sampleCatmullRom(histIdx);
            double fade = (1.0F - u);
            float headMul = 0.25F + 0.75F * (float)(fade * fade);
            float bodyScale = 0.22F * sizeScale * headMul * animation;

            SCRATCH.setIdentity();
            SCRATCH.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
            SCRATCH.mulPose(Axis.YP.rotationDegrees(camera.yRot() + 180.0F));
            SCRATCH.translate(pos.x - camPos.x, pos.y - camPos.y, pos.z - camPos.z);
            SCRATCH.mulPose(Axis.YP.rotationDegrees(-camera.yRot()));
            SCRATCH.mulPose(Axis.XP.rotationDegrees(camera.xRot()));

            int haloCol = ColorUtil.multAlpha(baseCol, (float)(0.20 * fade * fade * animation));
            ParticleBatchRenderer.queueGhost(SCRATCH.last().pose(), ICON_BLOOM, bodyScale * 2.4F, haloCol, "Plasma");

            int bodyCol = ColorUtil.multAlpha(baseCol, (float)(0.62 * fade * animation));
            ParticleBatchRenderer.queueGhost(SCRATCH.last().pose(), ICON_BLOOM, bodyScale * 1.15F, bodyCol, "Smoke");

            float whiteMix = Math.min(1.0F, 0.28F + 0.5F * (float)(fade * fade * fade) + 0.4F * s.flash);
            int hotCol = ColorUtil.overCol(baseCol, 0xFFFFFFFF, whiteMix);
            hotCol = ColorUtil.multAlpha(hotCol, (float)(fade * fade * animation * (0.55 + 0.45 * s.flash)));
            ParticleBatchRenderer.queueGhost(SCRATCH.last().pose(), ICON_BLOOM, bodyScale * 0.65F, hotCol, "Plasma");
         }
      }

      if (STATES.size() > 32) {
         long cutoff = System.currentTimeMillis() - 5000L;
         Iterator<Map.Entry<Integer, EntitySoulsState>> it = STATES.entrySet().iterator();
         while (it.hasNext()) {
            if (it.next().getValue().lastSeenMs < cutoff) {
               it.remove();
            }
         }
      }
   }

   private static final class EntitySoulsState {
      final Spirit[] spirits = new Spirit[8];
      int activeCount;
      long lastNs;
      long lastSeenMs;
      double accumulator;
      double clock;
      double simClock;
      int lastHurtTime;

      EntitySoulsState(double x, double y, double z) {
         for (int i = 0; i < this.spirits.length; i++) {
            this.spirits[i] = new Spirit(x, y, z, i);
         }
      }

      void ensureCount(int count, double x, double y, double z) {
         if (count > this.activeCount) {
            for (int i = this.activeCount; i < count; i++) {
               this.spirits[i].reset(x, y, z);
            }
         }
         this.activeCount = count;
      }

      void triggerHitImpulse(double cx, double cy, double cz) {
         Spirit closest = null;
         double best = Double.MAX_VALUE;
         for (int i = 0; i < this.activeCount; i++) {
            Spirit s = this.spirits[i];
            double d = (s.x - cx) * (s.x - cx) + (s.y - cy) * (s.y - cy) + (s.z - cz) * (s.z - cz);
            if (d < best) {
               best = d;
               closest = s;
            }
         }
         if (closest != null) {
            closest.flash = 1.0F;
            double dx = cx - closest.x;
            double dy = cy - closest.y;
            double dz = cz - closest.z;
            double len = Math.max(0.001, Math.sqrt(dx * dx + dy * dy + dz * dz));
            closest.vx += dx / len * 6.5;
            closest.vy += dy / len * 6.5;
            closest.vz += dz / len * 6.5;
         }
      }
   }

   private static final class Spirit {
      double x, y, z;
      double vx, vy, vz;
      float flash;
      final double[] rx = new double[RING_CAP];
      final double[] ry = new double[RING_CAP];
      final double[] rz = new double[RING_CAP];
      int ringHead;
      int ringCount;

      Spirit(double x, double y, double z, int idx) {
         this.reset(x + Math.cos(idx) * 0.6, y, z + Math.sin(idx) * 0.6);
      }

      void reset(double x, double y, double z) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.vx = this.vy = this.vz = 0.0;
         this.ringHead = 0;
         this.ringCount = 0;
         this.pushSample(x, y, z);
      }

      void step(double tx, double ty, double tz, double freqHz, double zeta, double dt) {
         double omega = Math.PI * 2.0 * freqHz;
         double k = omega * omega;
         double c = 2.0 * zeta * omega;
         double ax = (tx - this.x) * k - this.vx * c;
         double ay = (ty - this.y) * k - this.vy * c;
         double az = (tz - this.z) * k - this.vz * c;
         this.vx += ax * dt;
         this.vy += ay * dt;
         this.vz += az * dt;
         this.x += this.vx * dt;
         this.y += this.vy * dt;
         this.z += this.vz * dt;
         this.flash = Math.max(0.0F, this.flash - (float)(6.5 * dt));
         this.pushSample(this.x, this.y, this.z);
      }

      void pushSample(double x, double y, double z) {
         this.rx[this.ringHead] = x;
         this.ry[this.ringHead] = y;
         this.rz[this.ringHead] = z;
         this.ringHead = (this.ringHead + 1) % RING_CAP;
         if (this.ringCount < RING_CAP) {
            this.ringCount++;
         }
      }

      private int slotAt(int backSteps) {
         int clamped = Math.max(0, Math.min(this.ringCount - 1, backSteps));
         return (this.ringHead - 1 - clamped + RING_CAP * 2) % RING_CAP;
      }

      Vec3 sampleCatmullRom(double backPos) {
         int i1 = (int)Math.floor(backPos);
         double t = backPos - i1;
         int p0 = this.slotAt(Math.max(0, i1 - 1));
         int p1 = this.slotAt(i1);
         int p2 = this.slotAt(i1 + 1);
         int p3 = this.slotAt(i1 + 2);
         return new Vec3(
            catmull(this.rx[p0], this.rx[p1], this.rx[p2], this.rx[p3], t),
            catmull(this.ry[p0], this.ry[p1], this.ry[p2], this.ry[p3], t),
            catmull(this.rz[p0], this.rz[p1], this.rz[p2], this.rz[p3], t)
         );
      }

      private static double catmull(double p0, double p1, double p2, double p3, double t) {
         double t2 = t * t;
         double t3 = t2 * t;
         return 0.5 * ((2.0 * p1) + (-p0 + p2) * t + (2.0 * p0 - 5.0 * p1 + 4.0 * p2 - p3) * t2 + (-p0 + 3.0 * p1 - 3.0 * p2 + p3) * t3);
      }
   }
}
