package dev.nevervisuals.implement.features.modules.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.api.event.events.world.PlayerLeaveWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.Render3DUtil;
import dev.nevervisuals.implement.features.modules.client.Optimizations;

/**
 * Sky shooting star streaks with glowing star cores.
 */
public class ShootingStars extends Module {
   private static final Identifier BLOOM = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/bloom.png");
   private static final Identifier STAR = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/star.png");
   private static final int MAX_STARS = 36;

   private final ValueSetting frequency = new ValueSetting("setting.shootingstars.frequency.name", "setting.shootingstars.frequency.desc")
      .setValue(1.5F)
      .range(0.3F, 4.0F);
   private final ValueSetting tailLength = new ValueSetting("setting.shootingstars.taillength.name", "setting.shootingstars.taillength.desc")
      .setValue(9.0F)
      .range(3.0F, 18.0F);
   private final ValueSetting size = new ValueSetting("setting.shootingstars.size.name", "setting.shootingstars.size.desc")
      .setValue(1.4F)
      .range(0.6F, 3.0F);
   private final ValueSetting brightness = new ValueSetting("setting.shootingstars.brightness.name", "setting.shootingstars.brightness.desc")
      .setValue(1.2F)
      .range(0.4F, 2.0F);
   private final BooleanSetting nightOnly = new BooleanSetting("setting.shootingstars.nightonly.name", "setting.shootingstars.nightonly.desc")
      .setValue(false);
   private final SelectSetting colorMode = new SelectSetting("setting.shootingstars.colormode.name", "setting.shootingstars.colormode.desc")
      .value("Starlight", "Sync", "Custom")
      .selected("Starlight");
   private final ColorSetting starColor = new ColorSetting("setting.shootingstars.color.name", "setting.shootingstars.color.desc")
      .setColor(0xFFA8D8FF)
      .visible(() -> this.colorMode.isSelected("Custom"));

   private final List<Star> stars = new ArrayList<>();
   private final Random random = new Random();
   private long lastFrameNs = -1L;
   private float spawnAccumulator;

   public static ShootingStars getInstance() {
      return Instance.get(ShootingStars.class);
   }

   public ShootingStars() {
      super("module.shootingstars.name", ModuleCategory.EFFECTS);
      this.setup(this.frequency, this.tailLength, this.size, this.brightness, this.nightOnly, this.colorMode, this.starColor);
   }

   @Override
   public void activate() {
      super.activate();
      this.stars.clear();
      this.lastFrameNs = -1L;
      this.spawnAccumulator = 0.0F;
   }

   @Override
   public void deactivate() {
      this.stars.clear();
      this.lastFrameNs = -1L;
      super.deactivate();
   }

   @EventHandler
   public void onWorldJoin(PlayerJoinWorldEvent event) {
      this.stars.clear();
      this.lastFrameNs = -1L;
   }

   @EventHandler
   public void onWorldLeave(PlayerLeaveWorldEvent event) {
      this.stars.clear();
      this.lastFrameNs = -1L;
   }

   private boolean isBlockedByTime() {
      if (!this.nightOnly.isValue() || mc.level == null) {
         return false;
      }
      long tod = mc.level.getDayTime() % 24000L;
      return tod < 12500L || tod > 23500L;
   }

   public void submitWorld(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos) {
      if (!this.isEnabled() || mc.level == null || mc.player == null || this.isBlockedByTime()) {
         return;
      }

      long nowNs = System.nanoTime();
      float dt = this.lastFrameNs > 0L ? Math.min(0.1F, (nowNs - this.lastFrameNs) / 1.0E9F) : 0.016F;
      this.lastFrameNs = nowNs;

      int cap = Math.min(MAX_STARS, Math.max(6, Optimizations.scaleParticleCount(MAX_STARS)));
      if (this.stars.isEmpty()) {
         for (int i = 0; i < Math.min(3, cap); i++) {
            this.spawnStar(camPos);
         }
      }

      this.spawnAccumulator += dt * this.frequency.getValue() * 2.4F;
      while (this.spawnAccumulator >= 1.0F) {
         this.spawnAccumulator -= 1.0F;
         if (this.stars.size() < cap) {
            this.spawnStar(camPos);
         }
      }

      if (this.stars.isEmpty()) {
         return;
      }

      Quaternionf camRot = mc.gameRenderer.getMainCamera().rotation();
      Vector3f camRight = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camRot);
      Vector3f camUp = new Vector3f(0.0F, 1.0F, 0.0F).rotate(camRot);
      float baseWidthScale = 0.26F * this.size.getValue();
      float tailScale = this.tailLength.getValue();
      float bright = this.brightness.getValue();

      List<float[]> quads = new ArrayList<>(this.stars.size() * 2);
      Iterator<Star> it = this.stars.iterator();
      while (it.hasNext()) {
         Star s = it.next();
         s.age += dt;
         if (s.age >= s.maxAge) {
            it.remove();
            continue;
         }
         s.x += s.vx * dt;
         s.y += s.vy * dt;
         s.z += s.vz * dt;
         float drag = (float)Math.pow(0.985, dt * 20.0);
         s.vx *= drag;
         s.vy *= drag;
         s.vz *= drag;
         s.pulsePhase += s.pulseSpeed * dt * 20.0F;

         float life = s.age / s.maxAge;
         float alpha = Mth.clamp(smoothstep(0.0F, 0.10F, life) * (1.0F - smoothstep(0.72F, 1.0F, life)) * bright, 0.0F, 1.0F);
         if (alpha <= 0.005F) {
            continue;
         }

         float relX = (float)(s.x - camPos.x);
         float relY = (float)(s.y - camPos.y);
         float relZ = (float)(s.z - camPos.z);

         float projR = s.dx * camRight.x + s.dy * camRight.y + s.dz * camRight.z;
         float projU = s.dx * camUp.x + s.dy * camUp.y + s.dz * camUp.z;
         float pLen = (float)Math.sqrt(projR * projR + projU * projU);
         if (pLen < 1.0E-4F) {
            projR = 1.0F;
            projU = 0.0F;
         } else {
            projR /= pLen;
            projU /= pLen;
         }

         float axX = camRight.x * projR + camUp.x * projU;
         float axY = camRight.y * projR + camUp.y * projU;
         float axZ = camRight.z * projR + camUp.z * projU;
         float pxX = camRight.x * -projU + camUp.x * projR;
         float pxY = camRight.y * -projU + camUp.y * projR;
         float pxZ = camRight.z * -projU + camUp.z * projR;

         float pulse = 0.86F + 0.14F * Mth.sin(s.pulsePhase);
         float headW = s.widthMul * baseWidthScale * pulse;
         float outerW = headW * 2.2F;
         float tailW = headW * 0.18F;
         float tLen = s.lenMul * tailScale * (0.86F + pulse * 0.24F);

         // Outer colored halo quad
         quads.add(new float[]{
            relX - axX * tLen * 1.15F - pxX * tailW, relY - axY * tLen * 1.15F - pxY * tailW, relZ - axZ * tLen * 1.15F - pxZ * tailW,
            relX + axX * outerW - pxX * outerW, relY + axY * outerW - pxY * outerW, relZ + axZ * outerW - pxZ * outerW,
            relX + axX * outerW + pxX * outerW, relY + axY * outerW + pxY * outerW, relZ + axZ * outerW + pxZ * outerW,
            relX - axX * tLen * 1.15F + pxX * tailW, relY - axY * tLen * 1.15F + pxY * tailW, relZ - axZ * tLen * 1.15F + pxZ * tailW,
            s.r, s.g, s.b, alpha * 0.55F
         });

         // Bright white-hot inner core quad
         quads.add(new float[]{
            relX - axX * tLen - pxX * (tailW * 0.6F), relY - axY * tLen - pxY * (tailW * 0.6F), relZ - axZ * tLen - pxZ * (tailW * 0.6F),
            relX + axX * headW - pxX * headW, relY + axY * headW - pxY * headW, relZ + axZ * headW - pxZ * headW,
            relX + axX * headW + pxX * headW, relY + axY * headW + pxY * headW, relZ + axZ * headW + pxZ * headW,
            relX - axX * tLen + pxX * (tailW * 0.6F), relY - axY * tLen + pxY * (tailW * 0.6F), relZ - axZ * tLen + pxZ * (tailW * 0.6F),
            Math.min(1.0F, s.r + 0.35F), Math.min(1.0F, s.g + 0.35F), Math.min(1.0F, s.b + 0.35F), alpha
         });
      }

      if (quads.isEmpty()) {
         return;
      }

      final float[][] snapshot = quads.toArray(new float[0][]);
      poseStack.pushPose();
      poseStack.setIdentity();
      collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, consumer) -> {
         Matrix4f mat = pose.pose();
         for (float[] q : snapshot) {
            float r = q[12];
            float g = q[13];
            float b = q[14];
            float a = q[15];
            consumer.addVertex(mat, q[0], q[1], q[2]).setColor(r, g, b, 0.0F);
            consumer.addVertex(mat, q[3], q[4], q[5]).setColor(r, g, b, a);
            consumer.addVertex(mat, q[6], q[7], q[8]).setColor(r, g, b, a);
            consumer.addVertex(mat, q[9], q[10], q[11]).setColor(r, g, b, 0.0F);
         }
      });
      poseStack.popPose();
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent event) {
      if (!this.isEnabled() || this.stars.isEmpty() || mc.level == null || this.isBlockedByTime()) {
         return;
      }
      float bright = this.brightness.getValue();
      float szMul = this.size.getValue();
      float tailSpan = this.tailLength.getValue();

      for (Star s : this.stars) {
         float life = s.age / s.maxAge;
         float alpha = Mth.clamp(smoothstep(0.0F, 0.10F, life) * (1.0F - smoothstep(0.72F, 1.0F, life)) * bright, 0.0F, 1.0F);
         if (alpha <= 0.015F) {
            continue;
         }

         double len = tailSpan * s.lenMul;
         Vec3 headPos = new Vec3(s.x, s.y, s.z);
         for (int step = 0; step < 4; step++) {
            float f0 = step / 4.0F;
            float f1 = (step + 1) / 4.0F;
            Vec3 p0 = new Vec3(s.x - s.dx * len * f0, s.y - s.dy * len * f0, s.z - s.dz * len * f0);
            Vec3 p1 = new Vec3(s.x - s.dx * len * f1, s.y - s.dy * len * f1, s.z - s.dz * len * f1);
            int c0 = ColorUtil.getColor(s.r, s.g, s.b, Mth.clamp(alpha * (1.0F - f0) * 0.95F, 0.0F, 1.0F));
            int c1 = ColorUtil.getColor(s.r, s.g, s.b, Mth.clamp(alpha * (1.0F - f1) * 0.95F, 0.0F, 1.0F));
            float w = (4.0F - 3.0F * f0) * szMul;
            Render3DUtil.drawLine(event.getStack().last(), p0, p1, c0, c1, w, true);
         }

         int colAlpha = ColorUtil.getColor(s.r, s.g, s.b, Mth.clamp(alpha * 0.80F, 0.0F, 1.0F));
         int addAlpha = ColorUtil.getColor(s.r, s.g, s.b, Mth.clamp(alpha * 0.75F, 0.0F, 1.0F));
         int coreAlpha = ColorUtil.getColor(1.0F, 1.0F, 1.0F, Mth.clamp(alpha * 0.95F, 0.0F, 1.0F));

         Render3DUtil.drawBillboard(BLOOM, headPos, 1.9F * szMul, colAlpha, true);
         Render3DUtil.drawBillboardAdditive(BLOOM, headPos, 2.4F * szMul, addAlpha, true);
         Render3DUtil.drawBillboardAdditive(STAR, headPos, 1.6F * szMul, coreAlpha, true);
      }
   }

   private void spawnStar(Vec3 camPos) {
      double forwardYawRad = mc.player != null
         ? Math.toRadians(mc.player.getYRot() + 90.0F)
         : this.random.nextDouble() * Math.PI * 2.0;
      double angle = this.random.nextFloat() < 0.70F
         ? forwardYawRad + (this.random.nextDouble() - 0.5) * Math.toRadians(170.0)
         : this.random.nextDouble() * Math.PI * 2.0;

      double dist = 24.0 + this.random.nextDouble() * 26.0;
      double sx = camPos.x + Math.cos(angle) * dist;
      double sy = camPos.y + 16.0 + this.random.nextDouble() * 18.0;
      double sz = camPos.z + Math.sin(angle) * dist;

      double flyAngle = angle + Math.PI * 0.5 + (this.random.nextDouble() - 0.5) * 1.2;
      double spd = 16.0 + this.random.nextDouble() * 12.0;
      double vx = Math.cos(flyAngle) * spd;
      double vy = -(4.5 + this.random.nextDouble() * 6.5);
      double vz = Math.sin(flyAngle) * spd;
      float invL = 1.0F / (float)Math.sqrt(vx * vx + vy * vy + vz * vz);

      int col;
      if (this.colorMode.isSelected("Sync")) {
         col = this.random.nextBoolean() ? ColorUtil.getClientColor() : ColorUtil.getClientColorFade(160);
      } else if (this.colorMode.isSelected("Custom")) {
         col = this.starColor.getColor();
      } else {
         col = this.random.nextFloat() < 0.5F ? 0xFFB8E2FF : 0xFFFFDDA8;
      }

      Star s = new Star();
      s.x = sx;
      s.y = sy;
      s.z = sz;
      s.vx = (float)vx;
      s.vy = (float)vy;
      s.vz = (float)vz;
      s.dx = (float)vx * invL;
      s.dy = (float)vy * invL;
      s.dz = (float)vz * invL;
      s.widthMul = 0.85F + this.random.nextFloat() * 0.55F;
      s.lenMul = 0.80F + this.random.nextFloat() * 0.55F;
      s.pulseSpeed = 0.2F + this.random.nextFloat() * 0.18F;
      s.maxAge = 1.8F + this.random.nextFloat() * 1.4F;
      s.r = ((col >> 16) & 0xFF) / 255.0F;
      s.g = ((col >> 8) & 0xFF) / 255.0F;
      s.b = (col & 0xFF) / 255.0F;
      this.stars.add(s);
   }

   private static float smoothstep(float e0, float e1, float x) {
      float t = Mth.clamp((x - e0) / (e1 - e0), 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   private static final class Star {
      double x;
      double y;
      double z;
      float vx;
      float vy;
      float vz;
      float dx;
      float dy;
      float dz;
      float widthMul;
      float lenMul;
      float pulsePhase;
      float pulseSpeed;
      float age;
      float maxAge;
      float r;
      float g;
      float b;
   }
}
