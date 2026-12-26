package dev.nevervisuals.implement.features.modules.visuals;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BindSetting;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import net.minecraft.client.CameraType;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/**
 * 3rd-person orbit FreeLook + Smooth Camera rotation damping (strictly camera orbit/smoothing, NOT FreeCam).
 */
public class FreeLook extends Module {
   public final BindSetting orbitKey = new BindSetting("setting.freelook.key.name", "setting.freelook.key.desc")
      .setKey(GLFW.GLFW_KEY_LEFT_ALT);
   public final BooleanSetting holdMode = new BooleanSetting("setting.freelook.hold.name", "setting.freelook.hold.desc")
      .setValue(true);
   public final BooleanSetting autoThirdPerson = new BooleanSetting("setting.freelook.autothirdperson.name", "setting.freelook.autothirdperson.desc")
      .setValue(true);
   public final BooleanSetting invertY = new BooleanSetting("setting.freelook.inverty.name", "setting.freelook.inverty.desc")
      .setValue(false);
   public final ValueSetting sensitivity = new ValueSetting("setting.freelook.sensitivity.name", "setting.freelook.sensitivity.desc")
      .setValue(1.0F)
      .range(0.2F, 2.5F);
   public final BooleanSetting smoothCamera = new BooleanSetting("setting.freelook.smooth.name", "setting.freelook.smooth.desc")
      .setValue(true);
   public final BooleanSetting alwaysSmooth = new BooleanSetting("setting.freelook.alwayssmooth.name", "setting.freelook.alwayssmooth.desc")
      .setValue(true)
      .visible(this.smoothCamera::isValue);
   public final ValueSetting smoothSpeed = new ValueSetting("setting.freelook.smoothspeed.name", "setting.freelook.smoothspeed.desc")
      .setValue(14.0F)
      .range(4.0F, 30.0F)
      .visible(this.smoothCamera::isValue);

   private boolean orbiting = false;
   private float targetYaw;
   private float targetPitch;
   private float smoothYaw;
   private float smoothPitch;
   private boolean smoothInitialized = false;
   private long lastFrameNanos = 0L;
   private float frameAlpha = 1.0F;
   private CameraType previousCameraType;

   public static FreeLook getInstance() {
      return Instance.get(FreeLook.class);
   }

   public FreeLook() {
      super("module.freelook.name", ModuleCategory.VISUALS);
      this.setup(this.orbitKey, this.holdMode, this.autoThirdPerson, this.invertY, this.sensitivity, this.smoothCamera, this.alwaysSmooth, this.smoothSpeed);
   }

   @Override
   public void deactivate() {
      super.deactivate();
      this.endOrbit();
      this.smoothInitialized = false;
      this.lastFrameNanos = 0L;
   }

   @EventHandler
   public void onWorldJoin(PlayerJoinWorldEvent event) {
      this.endOrbit();
      this.smoothInitialized = false;
   }

   @EventHandler
   public void onKey(KeyEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.screen != null) {
         return;
      }
      int key = this.orbitKey.getKey();
      if (key <= 0 || event.key() != key) {
         return;
      }
      if (this.holdMode.isValue()) {
         if (event.action() == GLFW.GLFW_PRESS && !this.orbiting) {
            this.beginOrbit();
         } else if (event.action() == GLFW.GLFW_RELEASE && this.orbiting) {
            this.endOrbit();
         }
      } else if (event.action() == GLFW.GLFW_PRESS) {
         if (this.orbiting) {
            this.endOrbit();
         } else {
            this.beginOrbit();
         }
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.player == null) {
         this.endOrbit();
         return;
      }
      if (this.orbiting && this.holdMode.isValue() && mc.screen != null) {
         this.endOrbit();
      }
   }

   private void beginOrbit() {
      if (mc.player == null) {
         return;
      }
      this.orbiting = true;
      this.targetYaw = mc.player.getYRot();
      this.targetPitch = mc.player.getXRot();
      if (!this.smoothInitialized) {
         this.smoothYaw = this.targetYaw;
         this.smoothPitch = this.targetPitch;
         this.smoothInitialized = true;
      }
      if (this.autoThirdPerson.isValue() && mc.options != null) {
         this.previousCameraType = mc.options.getCameraType();
         if (this.previousCameraType.isFirstPerson()) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
         }
      }
   }

   private void endOrbit() {
      if (this.orbiting && this.autoThirdPerson.isValue() && this.previousCameraType != null && mc.options != null) {
         mc.options.setCameraType(this.previousCameraType);
      }
      this.orbiting = false;
      this.previousCameraType = null;
   }

   public boolean isOrbiting() {
      return this.isEnabled() && this.orbiting;
   }

   public boolean handleMouseDelta(double cursorDeltaX, double cursorDeltaY) {
      if (!this.isOrbiting()) {
         return false;
      }
      float mult = 0.15F * this.sensitivity.getValue();
      this.targetYaw += (float) cursorDeltaX * mult;
      float dy = (float) cursorDeltaY * mult * (this.invertY.isValue() ? -1.0F : 1.0F);
      this.targetPitch = Mth.clamp(this.targetPitch + dy, -90.0F, 90.0F);
      return true;
   }

   public void prepareFrameStep() {
      long now = System.nanoTime();
      float dt = this.lastFrameNanos == 0L ? 0.016F : Math.clamp((now - this.lastFrameNanos) * 1.0E-9F, 0.001F, 0.05F);
      this.lastFrameNanos = now;
      this.frameAlpha = 1.0F - (float) Math.exp(-this.smoothSpeed.getValue() * dt);
   }

   public float resolveCameraYaw(float vanillaYaw) {
      if (!this.isEnabled()) {
         this.smoothInitialized = false;
         return vanillaYaw;
      }
      boolean applySmooth = this.smoothCamera.isValue() && (this.orbiting || this.alwaysSmooth.isValue());
      float goalYaw = this.orbiting ? this.targetYaw : vanillaYaw;
      if (!applySmooth) {
         this.smoothYaw = goalYaw;
         return goalYaw;
      }
      this.prepareFrameStep();
      if (!this.smoothInitialized) {
         this.smoothYaw = goalYaw;
         this.smoothPitch = this.orbiting ? this.targetPitch : (mc.player != null ? mc.player.getXRot() : 0.0F);
         this.smoothInitialized = true;
         return goalYaw;
      }
      this.smoothYaw = Mth.rotLerp(this.frameAlpha, this.smoothYaw, goalYaw);
      return this.smoothYaw;
   }

   public float resolveCameraPitch(float vanillaPitch) {
      if (!this.isEnabled()) {
         return vanillaPitch;
      }
      boolean applySmooth = this.smoothCamera.isValue() && (this.orbiting || this.alwaysSmooth.isValue());
      float goalPitch = this.orbiting ? this.targetPitch : vanillaPitch;
      if (!applySmooth) {
         this.smoothPitch = goalPitch;
         return goalPitch;
      }
      this.smoothPitch = Mth.lerp(this.frameAlpha, this.smoothPitch, goalPitch);
      return Mth.clamp(this.smoothPitch, -90.0F, 90.0F);
   }
}
