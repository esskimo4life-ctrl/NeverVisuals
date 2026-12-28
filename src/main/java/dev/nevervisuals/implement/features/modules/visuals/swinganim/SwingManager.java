package dev.nevervisuals.implement.features.modules.visuals.swinganim;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Ported from LexoraVisuals SwingManager (Bezier-eased dual-phase swing animation controller).
 */
public class SwingManager {
   private static final SwingManager INSTANCE = new SwingManager();
   private final List<SwingPreset> builtInPresets = new ArrayList<>();
   private final SwingPresetManager presetManager = new SwingPresetManager();
   public float bezierStartX = 0.4F, bezierStartY = 0.8F;
   public float bezierEndX = 0.2F, bezierEndY = 0.2F;
   private boolean swingBack = true;
   private float speed = 1.0F;
   private final SwingPhase startPhase = new SwingPhase();
   private final SwingPhase endPhase = new SwingPhase();
   private String currentPresetName = "Стандарт";

   public static SwingManager getInstance() { return INSTANCE; }

   public SwingManager() {
      this.initializePresets();
      this.presetManager.scanPresetDirectory();
      SwingPresetFile auto = this.presetManager.getPreset("autosave");
      if (auto != null && auto.getFile().exists()) {
         auto.load(this);
      } else {
         this.applyBuiltInPreset(this.builtInPresets.get(0));
      }
   }

   private void initializePresets() {
      this.builtInPresets.add(new SwingPreset("standard", "Стандарт", 0.4F, 0.8F, 0.2F, 0.2F, true, 1.0F,
         new SwingTransformations(0, 0, 0, 0, 0, 0, 0, 0, 0),
         new SwingTransformations(0, 0, 0, 0, 0, 0, -35, 0, 0)));
      this.builtInPresets.add(new SwingPreset("block_hit", "Под наклоном", 0.5F, 1.0F, 0.5F, 0.0F, true, 2.0F,
         new SwingTransformations(0, -0.05F, -0.7F, 1.05F, -0.7F, -1.1F, -120, -135, -60),
         new SwingTransformations(0, -0.05F, -0.7F, 1.05F, -0.7F, -1.1F, -120, -180, -60)));
      this.builtInPresets.add(new SwingPreset("bonk", "Боньк", 0.40F, 0.54F, 0.0F, -0.24F, true, 2.0F,
         new SwingTransformations(0, -0.4F, -0.65F, 0, 0, 0, 0, 0, 0),
         new SwingTransformations(0, -0.4F, -0.65F, 0, 0, 0, -45, 0, 0)));
      this.builtInPresets.add(new SwingPreset("rotate_360", "Вращение 360", 0.43F, 0.61F, 0.05F, -0.27F, false, 2.0F,
         new SwingTransformations(0, -0.4F, -0.65F, 0, 0, 0, 0, 0, 0),
         new SwingTransformations(0, -0.4F, -0.65F, 0, 0, 0, -360, 0, 0)));
      this.builtInPresets.add(new SwingPreset("from_me", "От себя", 0.42F, 0.87F, 0.39F, -0.46F, true, 2.0F,
         new SwingTransformations(0, 0, -1.1F, 0.2F, 0, -0.1F, -135, 45, 60),
         new SwingTransformations(0, 0, -1.1F, 0.2F, 0, -0.3F, -180, 45, 60)));
   }

   public void applyBuiltInPreset(SwingPreset preset) {
      if (preset == null) return;
      this.bezierStartX = preset.bStartX(); this.bezierStartY = preset.bStartY();
      this.bezierEndX = preset.bEndX(); this.bezierEndY = preset.bEndY();
      this.swingBack = preset.swingBack();
      this.speed = preset.speed();
      this.startPhase.setFrom(preset.from());
      this.endPhase.setFrom(preset.to());
      this.currentPresetName = preset.displayName();
      this.presetManager.setCurrent(null);
   }

   public void applyByName(String displayName) {
      for (SwingPreset p : this.builtInPresets) {
         if (p.displayName().equalsIgnoreCase(displayName) || p.name().equalsIgnoreCase(displayName)) {
            this.applyBuiltInPreset(p);
            new SwingPresetFile("autosave").save(this);
            return;
         }
      }
      SwingPresetFile file = this.presetManager.getPreset(displayName);
      if (file != null) {
         file.load(this);
      }
   }

   public SwingTransformations transformations(float swingProgress) {
      float progress = easeBezier(swingProgress, bezierStartX, 1.0F - bezierStartY, bezierEndX, 1.0F - bezierEndY);
      if (this.swingBack) {
         progress = Mth.sin(Mth.sqrt(Mth.clamp(progress, 0.0F, 1.0F)) * (float)Math.PI);
      }
      return new SwingTransformations(
         lerp(startPhase.anchorX, endPhase.anchorX, progress),
         lerp(startPhase.anchorY, endPhase.anchorY, progress),
         lerp(startPhase.anchorZ, endPhase.anchorZ, progress),
         lerp(startPhase.moveX, endPhase.moveX, progress),
         lerp(startPhase.moveY, endPhase.moveY, progress),
         lerp(startPhase.moveZ, endPhase.moveZ, progress),
         lerp(startPhase.rotateX, endPhase.rotateX, progress),
         lerp(startPhase.rotateY, endPhase.rotateY, progress),
         lerp(startPhase.rotateZ, endPhase.rotateZ, progress)
      );
   }

   public void applyToPose(PoseStack matrices, float swingProgress, HumanoidArm arm) {
      float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
      SwingTransformations tr = this.transformations(Mth.clamp(swingProgress, 0.0F, 1.0F));
      matrices.translate(tr.moveX() * side, tr.moveY(), tr.moveZ());
      matrices.translate(tr.anchorX() * side, tr.anchorY(), tr.anchorZ());
      matrices.mulPose(Axis.XP.rotationDegrees(tr.rotateX()));
      matrices.mulPose(Axis.YP.rotationDegrees(tr.rotateY() * side));
      matrices.mulPose(Axis.ZP.rotationDegrees(tr.rotateZ() * side));
      matrices.translate(-tr.anchorX() * side, -tr.anchorY(), -tr.anchorZ());
   }

   public String generateRandomAnimation() {
      Random rnd = new Random();
      int style = rnd.nextInt(5);
      SwingPreset p = this.builtInPresets.get(style);
      this.applyBuiltInPreset(p);
      this.endPhase.rotateX += (rnd.nextFloat() - 0.5F) * 40.0F;
      this.endPhase.rotateY += (rnd.nextFloat() - 0.5F) * 30.0F;
      this.speed = Math.round((1.0F + rnd.nextFloat() * 1.4F) * 10.0F) / 10.0F;
      this.currentPresetName = "Random " + p.displayName();
      new SwingPresetFile("autosave").save(this);
      return this.currentPresetName;
   }

   public static float easeBezier(float t, float x1, float y1, float x2, float y2) {
      t = Mth.clamp(t, 0.0F, 1.0F);
      float u = t;
      for (int i = 0; i < 6; i++) {
         float bx = cubic(u, x1, x2) - t;
         float dx = cubicDeriv(u, x1, x2);
         if (Math.abs(dx) < 1.0E-5F) break;
         u = Mth.clamp(u - bx / dx, 0.0F, 1.0F);
      }
      return cubic(u, y1, y2);
   }

   private static float cubic(float t, float p1, float p2) {
      float inv = 1.0F - t;
      return 3.0F * inv * inv * t * p1 + 3.0F * inv * t * t * p2 + t * t * t;
   }

   private static float cubicDeriv(float t, float p1, float p2) {
      float inv = 1.0F - t;
      return 3.0F * inv * inv * p1 + 6.0F * inv * t * (p2 - p1) + 3.0F * t * t * (1.0F - p2);
   }

   private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

   public List<SwingPreset> getBuiltInPresets() { return this.builtInPresets; }
   public SwingPresetManager getPresetManager() { return this.presetManager; }
   public boolean isSwingBack() { return this.swingBack; }
   public void setSwingBack(boolean swingBack) { this.swingBack = swingBack; }
   public float getSpeed() { return this.speed; }
   public void setSpeed(float speed) { this.speed = Mth.clamp(speed, 0.5F, 5.0F); }
   public SwingPhase getStartPhase() { return this.startPhase; }
   public SwingPhase getEndPhase() { return this.endPhase; }
   public String getCurrentPresetName() { return this.currentPresetName; }
   public void setCurrentPresetName(String n) { this.currentPresetName = n; }
}
