package dev.nevervisuals.implement.features.modules.visuals;

import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.keyboard.HotBarScrollEvent;
import dev.nevervisuals.api.event.events.keyboard.MouseRotationEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BindSetting;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class Zoom extends Module {
   private final BindSetting zoomKey = new BindSetting("setting.zoom.key.name", "setting.zoom.key.desc").setKey(GLFW.GLFW_KEY_C);
   private final ValueSetting zoomFactor = new ValueSetting("setting.zoom.factor.name", "setting.zoom.factor.desc")
      .setValue(0.25F)
      .range(0.08F, 0.65F);
   private final BooleanSetting smooth = new BooleanSetting("setting.zoom.smooth.name", "setting.zoom.smooth.desc").setValue(true);
   private final BooleanSetting scrollAdjust = new BooleanSetting("setting.zoom.scroll.name", "setting.zoom.scroll.desc").setValue(true);
   private final BooleanSetting scaleSensitivity = new BooleanSetting("setting.zoom.sensitivity.name", "setting.zoom.sensitivity.desc").setValue(true);

   private float currentMultiplier = 1.0F;
   private float scrollOffset = 0.0F;
   private long lastFrameNs = 0L;

   public static Zoom getInstance() {
      return Instance.get(Zoom.class);
   }

   public Zoom() {
      super("module.zoom.name", ModuleCategory.VISUALS);
      this.setup(this.zoomKey, this.zoomFactor, this.smooth, this.scrollAdjust, this.scaleSensitivity);
   }

   public boolean isZooming() {
      if (!this.isEnabled() || mc.screen != null) {
         return false;
      }
      int key = this.zoomKey.getKey();
      if (key <= 0) {
         return false;
      }
      return GLFW.glfwGetKey(mc.getWindow().handle(), key) == GLFW.GLFW_PRESS;
   }

   public float getFovMultiplier() {
      boolean zooming = this.isZooming();
      if (!zooming) {
         this.scrollOffset = 0.0F;
      }
      float target = zooming ? Mth.clamp(this.zoomFactor.getValue() + this.scrollOffset, 0.06F, 0.8F) : 1.0F;
      long now = System.nanoTime();
      float dt = this.lastFrameNs == 0L ? 0.016F : Math.min(0.05F, (now - this.lastFrameNs) / 1_000_000_000.0F);
      this.lastFrameNs = now;

      if (this.smooth.isValue()) {
         float alpha = 1.0F - (float)Math.exp(-16.0F * dt);
         this.currentMultiplier = Mth.lerp(alpha, this.currentMultiplier, target);
      } else {
         this.currentMultiplier = target;
      }
      return this.currentMultiplier;
   }

   @EventHandler
   public void onScroll(HotBarScrollEvent event) {
      if (this.isZooming() && this.scrollAdjust.isValue()) {
         this.scrollOffset = Mth.clamp(this.scrollOffset - (float)event.getVertical() * 0.04F, -0.2F, 0.35F);
         event.cancel();
      }
   }

   @EventHandler
   public void onMouseRotate(MouseRotationEvent event) {
      if (this.isZooming() && this.scaleSensitivity.isValue()) {
         float mult = Mth.clamp(this.currentMultiplier, 0.1F, 1.0F);
         event.setCursorDeltaX(event.getCursorDeltaX() * mult);
         event.setCursorDeltaY(event.getCursorDeltaY() * mult);
      }
   }
}
