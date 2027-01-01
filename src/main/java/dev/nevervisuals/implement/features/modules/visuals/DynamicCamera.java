package dev.nevervisuals.implement.features.modules.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.render.CameraRollEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Smooth cinematic camera physics:
 * - Smooth eye-height sneak transition
 * - Lateral strafe tilt + subtle turn inertia roll
 * - Damped landing dip spring when hitting the ground
 * - Subtle FOV polish while sprinting or elytra flying
 */
public class DynamicCamera extends Module {
   public final BooleanSetting smoothSneak = new BooleanSetting("Плавный присед", "Мягкое опускание и подъём камеры при Shift")
      .setValue(true);

   public final ValueSetting sneakSpeed = new ValueSetting("Скорость приседа", "Скорость сглаживания высоты глаз")
      .setValue(14.0F)
      .range(6.0F, 28.0F)
      .visible(this.smoothSneak::isValue);

   public final BooleanSetting strafeTilt = new BooleanSetting("Наклон при стрейфе", "Кинематографичный крен камеры вбок при движении")
      .setValue(true);

   public final ValueSetting tiltAngle = new ValueSetting("Угол наклона", "Максимальный угол наклона камеры в градусах")
      .setValue(2.2F)
      .range(0.5F, 6.0F)
      .visible(this.strafeTilt::isValue);

   public final BooleanSetting landingDip = new BooleanSetting("Инерция приземления", "Мягкое пружинное приседание камеры после падения")
      .setValue(true);

   public final ValueSetting landingStrength = new ValueSetting("Сила приземления", "Глубина покачивания при приземлении")
      .setValue(1.0F)
      .range(0.3F, 2.0F)
      .visible(this.landingDip::isValue);

   public final BooleanSetting sprintFovPolish = new BooleanSetting("Динамический FOV", "Лёгкое сглаженное расширение обзора при спринте")
      .setValue(true);

   private float currentRoll = 0.0F;
   private float lastYaw = Float.NaN;
   private long lastRollNs = 0L;

   private float smoothEyeOffset = Float.NaN;
   private float landDip = 0.0F;
   private float landVel = 0.0F;
   private boolean wasOnGround = true;
   private double lastFallVelY = 0.0;
   private long lastViewNs = 0L;

   private float currentFovMult = 1.0F;
   private long lastFovNs = 0L;

   public static DynamicCamera getInstance() {
      return Instance.get(DynamicCamera.class);
   }

   public DynamicCamera() {
      super("DynamicCamera", ModuleCategory.VISUALS);
      this.setup(
         this.smoothSneak,
         this.sneakSpeed,
         this.strafeTilt,
         this.tiltAngle,
         this.landingDip,
         this.landingStrength,
         this.sprintFovPolish
      );
   }

   @Override
   public void deactivate() {
      this.currentRoll = 0.0F;
      this.lastYaw = Float.NaN;
      this.smoothEyeOffset = Float.NaN;
      this.landDip = 0.0F;
      this.landVel = 0.0F;
      this.currentFovMult = 1.0F;
      super.deactivate();
   }

   @EventHandler
   public void onCameraRoll(CameraRollEvent event) {
      if (!this.isEnabled() || !this.strafeTilt.isValue() || mc.player == null || mc.gameRenderer.getMainCamera().isDetached()) {
         this.currentRoll = 0.0F;
         return;
      }

      long now = System.nanoTime();
      float dt = this.lastRollNs == 0L ? 0.016F : Mth.clamp((now - this.lastRollNs) / 1_000_000_000.0F, 0.001F, 0.05F);
      this.lastRollNs = now;

      float yaw = event.getYaw();
      float yawRad = yaw * (float)(Math.PI / 180.0);
      Vec3 vel = mc.player.getDeltaMovement();
      double rightX = -Math.cos(yawRad);
      double rightZ = -Math.sin(yawRad);
      double strafe = vel.x * rightX + vel.z * rightZ;

      float maxAngle = this.tiltAngle.getValue();
      float targetRoll = Mth.clamp((float)(strafe * 9.5 * maxAngle), -maxAngle, maxAngle);

      if (!Float.isNaN(this.lastYaw)) {
         float dyaw = Mth.wrapDegrees(yaw - this.lastYaw);
         float turnTilt = Mth.clamp(dyaw * 0.08F, -maxAngle * 0.55F, maxAngle * 0.55F);
         targetRoll = Mth.clamp(targetRoll + turnTilt, -maxAngle * 1.25F, maxAngle * 1.25F);
      }
      this.lastYaw = yaw;

      float k = 1.0F - (float)Math.exp(-10.5F * dt);
      this.currentRoll = Mth.lerp(k, this.currentRoll, targetRoll);
      if (Math.abs(this.currentRoll) > 0.003F) {
         event.setRoll(event.getRoll() + this.currentRoll);
      }
   }

   public void applyViewPhysics(PoseStack poseStack, float partialTick) {
      if (!this.isEnabled() || mc.player == null || mc.gameRenderer.getMainCamera().isDetached()) {
         return;
      }

      long now = System.nanoTime();
      float dt = this.lastViewNs == 0L ? 0.016F : Mth.clamp((now - this.lastViewNs) / 1_000_000_000.0F, 0.001F, 0.05F);
      this.lastViewNs = now;

      float totalOffsetY = 0.0F;

      if (this.smoothSneak.isValue()) {
         float actualEye = mc.player.getEyeHeight();
         if (Float.isNaN(this.smoothEyeOffset)) {
            this.smoothEyeOffset = actualEye;
         } else {
            float k = 1.0F - (float)Math.exp(-this.sneakSpeed.getValue() * dt);
            this.smoothEyeOffset = Mth.lerp(k, this.smoothEyeOffset, actualEye);
         }
         float diff = Mth.clamp(actualEye - this.smoothEyeOffset, -0.45F, 0.45F);
         totalOffsetY += diff;
      } else {
         this.smoothEyeOffset = Float.NaN;
      }

      if (this.landingDip.isValue()) {
         boolean onGround = mc.player.onGround();
         double vy = mc.player.getDeltaMovement().y;
         if (!onGround && vy < this.lastFallVelY) {
            this.lastFallVelY = vy;
         }
         if (!this.wasOnGround && onGround && this.lastFallVelY < -0.22) {
            float impact = Mth.clamp((float)(-this.lastFallVelY - 0.18) * 1.45F, 0.0F, 2.2F);
            this.landVel -= impact * this.landingStrength.getValue() * 0.95F;
            this.lastFallVelY = 0.0;
         } else if (onGround) {
            this.lastFallVelY = 0.0;
         }
         this.wasOnGround = onGround;

         // Damped spring returning to 0
         float stiffness = 95.0F;
         float damping = 12.5F;
         float acc = -stiffness * this.landDip - damping * this.landVel;
         this.landVel += acc * dt;
         this.landDip = Mth.clamp(this.landDip + this.landVel * dt, -0.22F, 0.08F);
         totalOffsetY += this.landDip;
      } else {
         this.landDip = 0.0F;
         this.landVel = 0.0F;
      }

      if (Math.abs(totalOffsetY) > 0.0005F) {
         poseStack.translate(0.0F, totalOffsetY, 0.0F);
      }
   }

   public float getFovMultiplier() {
      if (!this.isEnabled() || !this.sprintFovPolish.isValue() || mc.player == null) {
         this.currentFovMult = 1.0F;
         return 1.0F;
      }
      long now = System.nanoTime();
      float dt = this.lastFovNs == 0L ? 0.016F : Mth.clamp((now - this.lastFovNs) / 1_000_000_000.0F, 0.001F, 0.05F);
      this.lastFovNs = now;

      float target = 1.0F;
      if (mc.player.isFallFlying()) {
         target = 1.038F;
      } else if (mc.player.isSprinting()) {
         target = 1.026F;
      }
      float k = 1.0F - (float)Math.exp(-8.5F * dt);
      this.currentFovMult = Mth.lerp(k, this.currentFovMult, target);
      return this.currentFovMult;
   }
}
