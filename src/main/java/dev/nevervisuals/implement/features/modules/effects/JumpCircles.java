package dev.nevervisuals.implement.features.modules.effects;

import java.util.ArrayList;
import java.util.List;
import lombok.Generated;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.JumpEvent;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.MultiColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.animation.Interpolations;
import dev.nevervisuals.base.util.animation.ThreeStageAnimation;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.other.StopWatch;
import dev.nevervisuals.base.util.render.JumpCircleRenderer;

public class JumpCircles extends Module {
   private final List<JumpCircles.Circle> circles = new ArrayList<>();
   public final SelectSetting colorMode = new SelectSetting("setting.jumpcircles.colormode.name", "setting.jumpcircles.colormode.desc")
      .value("Sync", "Custom")
      .selected("Sync");
   public final SelectSetting customColorsCount = new SelectSetting("setting.jumpcircles.colorcount.name", "setting.jumpcircles.colorcount.desc")
      .value("Solo", "Duo", "Triple", "Quartet")
      .selected("Solo")
      .visible(() -> this.colorMode.isSelected("Custom"));
   public final MultiColorSetting customColors = new MultiColorSetting("setting.jumpcircles.gradientcolors.name", "setting.jumpcircles.gradientcolors.desc")
      .colors("Color 1", "Color 2", "Color 3", "Color 4")
      .defaultColors(-1499549, -13273872, -6596170, -409301)
      .visible(() -> this.colorMode.isSelected("Custom"));
   public final SelectSetting colorAnimation = new SelectSetting("setting.jumpcircles.coloranimation.name", "setting.jumpcircles.coloranimation.desc")
      .value("Wave", "Vertexes")
      .selected("Wave")
      .visible(() -> this.colorMode.isSelected("Custom"));
   private final SelectSetting circleTexture = new SelectSetting("setting.jumpcircles.circlestyle.name", "setting.jumpcircles.circlestyle.desc")
      .value("Ring", "Magic", "Wave", "Soft", "Spectrum", "Portal", "Default", "Bold", "Never")
      .selected("Ring");
   public final BooleanSetting bloomGlow = new BooleanSetting("Bloom Glow", "Additive soft halo under jump circle").setValue(true);
   public final SelectSetting appearAnimationType = new SelectSetting(
         "setting.jumpcircles.appearanimationtype.name", "setting.jumpcircles.appearanimationtype.desc"
      )
      .value("Fade", "Scale", "Both")
      .selected("Both");
   public final SelectSetting disappearAnimationType = new SelectSetting(
         "setting.jumpcircles.disappearanimationtype.name", "setting.jumpcircles.disappearanimationtype.desc"
      )
      .value("Fade", "Scale", "Both")
      .selected("Both");
   public final ValueSetting appearDuration = new ValueSetting("setting.jumpcircles.appearduration.name", "setting.jumpcircles.appearduration.desc")
      .setValue(1.0F)
      .range(0.1F, 3.0F);
   public final ValueSetting existDuration = new ValueSetting("setting.jumpcircles.existduration.name", "setting.jumpcircles.existduration.desc")
      .setValue(1.5F)
      .range(-3.0F, 3.0F);
   public final ValueSetting disappearDuration = new ValueSetting("setting.jumpcircles.disappearduration.name", "setting.jumpcircles.disappearduration.desc")
      .setValue(1.0F)
      .range(0.1F, 3.0F);
   public final SelectSetting appearInterpolation = new SelectSetting(
         "setting.jumpcircles.appearinterpolation.name", "setting.jumpcircles.appearinterpolation.desc"
      )
      .value(Interpolations.getAllNames())
      .selected("Bounce");
   public final SelectSetting disappearInterpolation = new SelectSetting(
         "setting.jumpcircles.disappearinterpolation.name", "setting.jumpcircles.disappearinterpolation.desc"
      )
      .value(Interpolations.getAllNames())
      .selected("Smooth");
   public final ValueSetting rotateSpeed = new ValueSetting("setting.jumpcircles.rotatespeed.name", "setting.jumpcircles.rotatespeed.desc")
      .setValue(2.0F)
      .range(0.5F, 5.0F);
   public final ValueSetting circleScale = new ValueSetting("setting.jumpcircles.circlescale.name", "setting.jumpcircles.circlescale.desc")
      .setValue(1.0F)
      .range(0.5F, 3.0F);
   public final ValueSetting bright = new ValueSetting("setting.jumpcircles.bright.name", "setting.jumpcircles.bright.desc").setValue(1.0F).range(1, 5);

   public static JumpCircles getInstance() {
      return Instance.get(JumpCircles.class);
   }

   public JumpCircles() {
      super("module.jumpcircles.name", ModuleCategory.EFFECTS);
      GroupSetting colorGroup = new GroupSetting("group.jumpcircles.colors.name", "group.jumpcircles.colors.desc", false)
         .settings(this.colorMode, this.customColorsCount, this.customColors, this.colorAnimation);
      GroupSetting appearanceGroup = new GroupSetting("group.jumpcircles.appearance.name", "group.jumpcircles.appearance.desc", false)
         .settings(this.circleTexture, this.bloomGlow, this.appearAnimationType, this.disappearAnimationType);
      GroupSetting durationGroup = new GroupSetting("group.jumpcircles.duration.name", "group.jumpcircles.duration.desc", false)
         .settings(this.appearDuration, this.existDuration, this.disappearDuration);
      GroupSetting animationGroup = new GroupSetting("group.jumpcircles.animation.name", "group.jumpcircles.animation.desc", false)
         .settings(this.appearInterpolation, this.disappearInterpolation, this.rotateSpeed, this.circleScale, this.bright);
      this.setup(colorGroup, appearanceGroup, durationGroup, animationGroup);
   }

   @Override
   public void deactivate() {
      this.circles.clear();
   }

   @EventHandler
   public void onJump(JumpEvent event) {
      Player player = event.getPlayer();
      if (player != null) {
         Vec3 pos = new Vec3(player.getX(), player.getY(), player.getZ());
         int circleCount = (int)this.bright.getValue();
         float sharedRotationAngle = (float)(QuickImports.random().nextDouble() * 360.0);
         float sharedAngularVelocity = (float)(QuickImports.random().nextDouble() * 2.0 + 1.0);

         for (int i = 0; i < circleCount; i++) {
            this.circles.add(new JumpCircles.Circle(pos, new StopWatch(), player, sharedRotationAngle, sharedAngularVelocity));
         }
      }
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent e) {
      if (mc.level != null && mc.player != null) {
         this.circles.removeIf(circlex -> {
            double elapsedSeconds = circlex.timer.elapsedTime() / 1000.0;
            double totalDuration = this.getTotalAnimationDuration();
            return elapsedSeconds > totalDuration;
         });
         if (!this.circles.isEmpty()) {
            for (JumpCircles.Circle circle : this.circles) {
               circle.updateRotation(this);
               circle.updateAnimation(this);
               JumpCircleRenderer.renderCircle(circle.pos, circle.timer, circle.rotationAngle, this, circle.animation);
            }
         }
      }
   }

   public int[] getCustomColors() {
      if (!this.colorMode.isSelected("Custom")) {
         return null;
      }

      return switch (this.customColorsCount.getSelected()) {
         case "Solo" -> new int[]{this.customColors.getColor1().getColor()};
         case "Duo" -> new int[]{this.customColors.getColor1().getColor(), this.customColors.getColor2().getColor()};
         case "Triple" -> new int[]{
            this.customColors.getColor1().getColor(), this.customColors.getColor2().getColor(), this.customColors.getColor3().getColor()
         };
         case "Quartet" -> this.customColors.getColorValues();
         default -> null;
      };
   }

   public double getTotalAnimationDuration() {
      return this.appearDuration.getValue() + this.existDuration.getValue() + this.disappearDuration.getValue();
   }

   public ThreeStageAnimation createAnimation() {
      return new ThreeStageAnimation(
         this.appearDuration.getValue(),
         this.existDuration.getValue(),
         this.disappearDuration.getValue(),
         Interpolations.getByName(this.appearInterpolation.getSelected()),
         Interpolations.getByName(this.disappearInterpolation.getSelected())
      );
   }

   public String getCircleStyleName() {
      return this.circleTexture.getSelected();
   }

   public Identifier getCircleTexture() {
      return switch (this.circleTexture.getSelected()) {
         case "Ring" -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/jump_ring.png");
         case "Magic" -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/jump_magic.png");
         case "Wave" -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/jump_wave.png");
         case "Soft" -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/glow.png");
         case "Spectrum" -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/jump_frequency.png");
         case "Default" -> Identifier.parse("textures/circles/circle.png");
         case "Bold" -> Identifier.parse("textures/circles/circle_bold.png");
         case "Portal" -> Identifier.parse("textures/circles/portal.png");
         case "Never" -> Identifier.parse("textures/never_logo_flat.png");
         default -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/jump_ring.png");
      };
   }

   @Generated
   public List<JumpCircles.Circle> getCircles() {
      return this.circles;
   }

   @Generated
   public SelectSetting getColorMode() {
      return this.colorMode;
   }

   @Generated
   public SelectSetting getCustomColorsCount() {
      return this.customColorsCount;
   }

   @Generated
   public SelectSetting getColorAnimation() {
      return this.colorAnimation;
   }

   @Generated
   public SelectSetting getAppearAnimationType() {
      return this.appearAnimationType;
   }

   @Generated
   public SelectSetting getDisappearAnimationType() {
      return this.disappearAnimationType;
   }

   @Generated
   public ValueSetting getAppearDuration() {
      return this.appearDuration;
   }

   @Generated
   public ValueSetting getExistDuration() {
      return this.existDuration;
   }

   @Generated
   public ValueSetting getDisappearDuration() {
      return this.disappearDuration;
   }

   @Generated
   public SelectSetting getAppearInterpolation() {
      return this.appearInterpolation;
   }

   @Generated
   public SelectSetting getDisappearInterpolation() {
      return this.disappearInterpolation;
   }

   @Generated
   public ValueSetting getRotateSpeed() {
      return this.rotateSpeed;
   }

   @Generated
   public ValueSetting getCircleScale() {
      return this.circleScale;
   }

   @Generated
   public ValueSetting getBright() {
      return this.bright;
   }

   private static class Circle {
      final Vec3 pos;
      final StopWatch timer;
      final Player player;
      float rotationAngle;
      final float angularVelocity;
      long lastUpdateTime;
      ThreeStageAnimation animation;

      Circle(Vec3 pos, StopWatch timer, Player player, float initialRotation, float angularVelocity) {
         this.pos = pos;
         this.timer = timer;
         this.player = player;
         this.rotationAngle = initialRotation;
         this.angularVelocity = angularVelocity;
         this.lastUpdateTime = System.currentTimeMillis();
      }

      void updateAnimation(JumpCircles module) {
         if (this.animation == null) {
            this.animation = module.createAnimation();
         }
      }

      void updateRotation(JumpCircles module) {
         long currentTime = System.currentTimeMillis();
         float deltaTime = (float)(currentTime - this.lastUpdateTime) / 1000.0F;
         this.lastUpdateTime = currentTime;
         deltaTime = Math.min(deltaTime, 0.1F);
         double elapsedSeconds = this.timer.elapsedTime() / 1000.0;
         if (this.animation != null) {
            ThreeStageAnimation.AnimationStage stage = this.animation.getStage(elapsedSeconds);
            float frameTime = 0.016666668F;
            float normalizedDelta = deltaTime / frameTime;
            switch (stage) {
               case APPEAR:
                  this.rotationAngle = this.rotationAngle - this.angularVelocity * normalizedDelta * module.rotateSpeed.getValue();
                  break;
               case EXIST:
                  this.rotationAngle = this.rotationAngle - this.angularVelocity * normalizedDelta * module.rotateSpeed.getValue();
                  break;
               case DISAPPEAR:
                  double disappearProgress = (elapsedSeconds - this.animation.getAppearDuration() - this.animation.getExistDuration())
                     / this.animation.getDisappearDuration();
                  float fadeFactor = (float)(1.0 - disappearProgress);
                  this.rotationAngle = this.rotationAngle - this.angularVelocity * normalizedDelta * fadeFactor * module.rotateSpeed.getValue();
               case FINISHED:
            }
         }
      }
   }
}
