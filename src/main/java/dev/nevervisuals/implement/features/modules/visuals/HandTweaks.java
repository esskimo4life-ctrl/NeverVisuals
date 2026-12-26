package dev.nevervisuals.implement.features.modules.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import lombok.Generated;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.CrossbowItem;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.item.HandAnimationEvent;
import dev.nevervisuals.api.event.events.item.HandOffsetEvent;
import dev.nevervisuals.api.event.events.item.HandScaleEvent;
import dev.nevervisuals.api.event.events.item.SwingDurationEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.compat.ModCompatibility;
import dev.nevervisuals.base.util.other.Instance;

public class HandTweaks extends Module {
   private final BooleanSetting enableSwing = new BooleanSetting("setting.handtweaks.enableswing.name", "setting.handtweaks.enableswing.desc")
      .setValue(false)
      .visible(() -> !ModCompatibility.isHoldMyItemsLoaded());
   private final SelectSetting swingType = new SelectSetting("setting.handtweaks.swingtype.name", "setting.handtweaks.swingtype.desc")
      .value(
         "Vanilla",
         "Swipe",
         "Down",
         "Smooth",
         "Power",
         "Feast",
         "Never",
         "Never 1",
         "Never 2",
         "Never 3",
         "Never 4",
         "Never 5",
         "Never 6",
         "Never 7",
         "GSmar",
         "Translate",
         "Jump Translate",
         "Smooth Block",
         "Smooth Old",
         "Big",
         "Fap",
         "Spin",
         "Snap",
         "Custom"
      )
      .selected("Vanilla")
      .visible(() -> this.enableSwing.isValue() && !ModCompatibility.isHoldMyItemsLoaded());
   private final ValueSetting swingSpeed = new ValueSetting("setting.handtweaks.swingspeed.name", "setting.handtweaks.swingspeed.desc")
      .setValue(1.0F)
      .range(0.5F, 2.0F)
      .visible(() -> this.enableSwing.isValue() || ModCompatibility.isHoldMyItemsLoaded());
   private final BooleanSetting spin360 = new BooleanSetting("setting.handtweaks.spin360.name", "setting.handtweaks.spin360.desc")
      .setValue(false)
      .visible(() -> this.enableSwing.isValue() && !ModCompatibility.isHoldMyItemsLoaded());
   private final ValueSetting spinSpeed = new ValueSetting("setting.handtweaks.spinspeed.name", "setting.handtweaks.spinspeed.desc")
      .setValue(2.0F)
      .range(0.5F, 5.0F)
      .visible(() -> this.enableSwing.isValue() && this.spin360.isValue() && !ModCompatibility.isHoldMyItemsLoaded());
   private final ValueSetting customTranslateX = new ValueSetting("setting.handtweaks.customtranslatex.name", "setting.handtweaks.customtranslatex.desc")
      .setValue(0.56F)
      .range(-2.0F, 2.0F)
      .visible(() -> this.enableSwing.isValue() && this.swingType.getSelected().equals("Custom"));
   private final ValueSetting customTranslateY = new ValueSetting("setting.handtweaks.customtranslatey.name", "setting.handtweaks.customtranslatey.desc")
      .setValue(-0.32F)
      .range(-2.0F, 2.0F)
      .visible(() -> this.enableSwing.isValue() && this.swingType.getSelected().equals("Custom"));
   private final ValueSetting customTranslateZ = new ValueSetting("setting.handtweaks.customtranslatez.name", "setting.handtweaks.customtranslatez.desc")
      .setValue(-0.72F)
      .range(-2.0F, 2.0F)
      .visible(() -> this.enableSwing.isValue() && this.swingType.getSelected().equals("Custom"));
   private final ValueSetting customRotateX = new ValueSetting("setting.handtweaks.customrotatex.name", "setting.handtweaks.customrotatex.desc")
      .setValue(0.0F)
      .range(-180.0F, 180.0F)
      .visible(() -> this.enableSwing.isValue() && this.swingType.getSelected().equals("Custom"));
   private final ValueSetting customRotateY = new ValueSetting("setting.handtweaks.customrotatey.name", "setting.handtweaks.customrotatey.desc")
      .setValue(0.0F)
      .range(-180.0F, 180.0F)
      .visible(() -> this.enableSwing.isValue() && this.swingType.getSelected().equals("Custom"));
   private final ValueSetting customRotateZ = new ValueSetting("setting.handtweaks.customrotatez.name", "setting.handtweaks.customrotatez.desc")
      .setValue(0.0F)
      .range(-180.0F, 180.0F)
      .visible(() -> this.enableSwing.isValue() && this.swingType.getSelected().equals("Custom"));
   private final ValueSetting customSwingRotateX = new ValueSetting("setting.handtweaks.customswingrotatex.name", "setting.handtweaks.customswingrotatex.desc")
      .setValue(-60.0F)
      .range(-180.0F, 180.0F)
      .visible(() -> this.enableSwing.isValue() && this.swingType.getSelected().equals("Custom"));
   private final ValueSetting customSwingRotateY = new ValueSetting("setting.handtweaks.customswingrotatey.name", "setting.handtweaks.customswingrotatey.desc")
      .setValue(0.0F)
      .range(-180.0F, 180.0F)
      .visible(() -> this.enableSwing.isValue() && this.swingType.getSelected().equals("Custom"));
   private final ValueSetting customSwingRotateZ = new ValueSetting("setting.handtweaks.customswingrotatez.name", "setting.handtweaks.customswingrotatez.desc")
      .setValue(0.0F)
      .range(-180.0F, 180.0F)
      .visible(() -> this.enableSwing.isValue() && this.swingType.getSelected().equals("Custom"));
   private final ValueSetting mainHandX = new ValueSetting("setting.handtweaks.mainhandx.name", "setting.handtweaks.mainhandx.desc")
      .setValue(0.0F)
      .range(-1.0F, 1.0F);
   private final ValueSetting mainHandY = new ValueSetting("setting.handtweaks.mainhandy.name", "setting.handtweaks.mainhandy.desc")
      .setValue(0.0F)
      .range(-1.0F, 1.0F);
   private final ValueSetting mainHandZ = new ValueSetting("setting.handtweaks.mainhandz.name", "setting.handtweaks.mainhandz.desc")
      .setValue(0.0F)
      .range(-2.5F, 2.5F);
   private final ValueSetting mainHandPitch = new ValueSetting("setting.handtweaks.mainhandpitch.name", "setting.handtweaks.mainhandpitch.desc")
      .setValue(0.0F)
      .range(-180.0F, 180.0F);
   private final ValueSetting mainHandYaw = new ValueSetting("setting.handtweaks.mainhandyaw.name", "setting.handtweaks.mainhandyaw.desc")
      .setValue(0.0F)
      .range(-180.0F, 180.0F);
   private final ValueSetting mainHandRoll = new ValueSetting("setting.handtweaks.mainhandroll.name", "setting.handtweaks.mainhandroll.desc")
      .setValue(0.0F)
      .range(-180.0F, 180.0F);
   private final ValueSetting mainHandScale = new ValueSetting("setting.handtweaks.mainhandscale.name", "setting.handtweaks.mainhandscale.desc")
      .setValue(1.0F)
      .range(0.1F, 2.0F);
   private final ValueSetting offHandX = new ValueSetting("setting.handtweaks.offhandx.name", "setting.handtweaks.offhandx.desc")
      .setValue(0.0F)
      .range(-1.0F, 1.0F);
   private final ValueSetting offHandY = new ValueSetting("setting.handtweaks.offhandy.name", "setting.handtweaks.offhandy.desc")
      .setValue(0.0F)
      .range(-1.0F, 1.0F);
   private final ValueSetting offHandZ = new ValueSetting("setting.handtweaks.offhandz.name", "setting.handtweaks.offhandz.desc")
      .setValue(0.0F)
      .range(-2.5F, 2.5F);
   private final ValueSetting offHandPitch = new ValueSetting("setting.handtweaks.offhandpitch.name", "setting.handtweaks.offhandpitch.desc")
      .setValue(0.0F)
      .range(-180.0F, 180.0F);
   private final ValueSetting offHandYaw = new ValueSetting("setting.handtweaks.offhandyaw.name", "setting.handtweaks.offhandyaw.desc")
      .setValue(0.0F)
      .range(-180.0F, 180.0F);
   private final ValueSetting offHandRoll = new ValueSetting("setting.handtweaks.offhandroll.name", "setting.handtweaks.offhandroll.desc")
      .setValue(0.0F)
      .range(-180.0F, 180.0F);
   private final ValueSetting offHandScale = new ValueSetting("setting.handtweaks.offhandscale.name", "setting.handtweaks.offhandscale.desc")
      .setValue(1.0F)
      .range(0.1F, 2.0F);

   public static HandTweaks getInstance() {
      return Instance.get(HandTweaks.class);
   }

   public HandTweaks() {
      super("module.handtweaks.name", ModuleCategory.VISUALS);
      GroupSetting swingGroup = new GroupSetting("group.handtweaks.swing.name", "group.handtweaks.swing.desc", false)
         .settings(this.enableSwing, this.swingType, this.swingSpeed, this.spin360, this.spinSpeed);
      GroupSetting customTranslateGroup = new GroupSetting("group.handtweaks.customtranslate.name", "group.handtweaks.customtranslate.desc", false)
         .settings(this.customTranslateX, this.customTranslateY, this.customTranslateZ)
         .visible(() -> this.enableSwing.isValue() && this.swingType.getSelected().equals("Custom"));
      GroupSetting customRotateGroup = new GroupSetting("group.handtweaks.customrotate.name", "group.handtweaks.customrotate.desc", false)
         .settings(this.customRotateX, this.customRotateY, this.customRotateZ)
         .visible(() -> this.enableSwing.isValue() && this.swingType.getSelected().equals("Custom"));
      GroupSetting customSwingRotateGroup = new GroupSetting("group.handtweaks.customswingrotat.name", "group.handtweaks.customswingrotat.desc", false)
         .settings(this.customSwingRotateX, this.customSwingRotateY, this.customSwingRotateZ)
         .visible(() -> this.enableSwing.isValue() && this.swingType.getSelected().equals("Custom"));
      GroupSetting mainPositionGroup = new GroupSetting("group.handtweaks.mainposition.name", "group.handtweaks.mainposition.desc", false)
         .settings(this.mainHandX, this.mainHandY, this.mainHandZ);
      GroupSetting mainRotationGroup = new GroupSetting("group.handtweaks.mainrotation.name", "group.handtweaks.mainrotation.desc", false)
         .settings(this.mainHandPitch, this.mainHandYaw, this.mainHandRoll);
      GroupSetting offPositionGroup = new GroupSetting("group.handtweaks.offposition.name", "group.handtweaks.offposition.desc", false)
         .settings(this.offHandX, this.offHandY, this.offHandZ);
      GroupSetting offRotationGroup = new GroupSetting("group.handtweaks.offrotation.name", "group.handtweaks.offrotation.desc", false)
         .settings(this.offHandPitch, this.offHandYaw, this.offHandRoll);
      if (ModCompatibility.isHoldMyItemsLoaded()) {
         this.setup(this.swingSpeed);
      } else {
         this.setup(
            swingGroup,
            customTranslateGroup,
            customRotateGroup,
            customSwingRotateGroup,
            mainPositionGroup,
            mainRotationGroup,
            this.mainHandScale,
            offPositionGroup,
            offRotationGroup,
            this.offHandScale
         );
      }
   }

   @EventHandler
   public void onSwingDuration(SwingDurationEvent event) {
      if (this.isEnabled() && this.enableSwing.isValue()) {
         event.setAnimation(this.swingSpeed.getValue());
         event.cancel();
      }
   }

   @EventHandler
   public void onHandScale(HandScaleEvent event) {
      if (this.isEnabled()) {
         InteractionHand hand = event.getHand();
         if (hand.equals(InteractionHand.MAIN_HAND)) {
            if (this.mainHandScale.getValue() != 1.0F) {
               event.setScale(this.mainHandScale.getValue());
            }
         } else if (this.offHandScale.getValue() != 1.0F) {
            event.setScale(this.offHandScale.getValue());
         }
      }
   }

   @EventHandler
   public void onHandAnimation(HandAnimationEvent event) {
      if (this.isEnabled() && this.enableSwing.isValue()) {
         if (event.getHand().equals(InteractionHand.MAIN_HAND) && !this.swingType.getSelected().equals("Vanilla")) {
            PoseStack matrix = event.getMatrices();
            float swingProgress = event.getSwingProgress();
            int i = mc.player.getMainArm().equals(HumanoidArm.RIGHT) ? 1 : -1;
            float sin1 = Mth.sin(swingProgress * swingProgress * (float) Math.PI);
            float sin2 = Mth.sin(Mth.sqrt(swingProgress) * (float) Math.PI);
            float sinSmooth = (float)(Math.sin(swingProgress * Math.PI) * 0.5);
            switch (this.swingType.getSelected()) {
               case "Swipe":
                  matrix.translate(0.56F * i, -0.32F, -0.72F);
                  matrix.mulPose(Axis.YP.rotationDegrees(60 * i));
                  matrix.mulPose(Axis.ZP.rotationDegrees(-60 * i));
                  matrix.mulPose(Axis.YP.rotationDegrees(sin2 * sin1 * -5.0F));
                  matrix.mulPose(Axis.XP.rotationDegrees(sin2 * sin1 * -120.0F));
                  matrix.mulPose(Axis.XP.rotationDegrees(-60.0F));
                  break;
               case "Down":
                  matrix.translate(i * 0.56F, -0.32F, -0.72F);
                  matrix.mulPose(Axis.YP.rotationDegrees(76 * i));
                  matrix.mulPose(Axis.YP.rotationDegrees(sin2 * -5.0F));
                  matrix.mulPose(Axis.XN.rotationDegrees(sin2 * -100.0F));
                  matrix.mulPose(Axis.XP.rotationDegrees(sin2 * -155.0F));
                  matrix.mulPose(Axis.XP.rotationDegrees(-100.0F));
                  break;
               case "Smooth":
                  matrix.translate(i * 0.56F, -0.42F, -0.72F);
                  matrix.mulPose(Axis.YP.rotationDegrees(i * (45.0F + sin1 * -20.0F)));
                  matrix.mulPose(Axis.ZP.rotationDegrees(i * sin2 * -20.0F));
                  matrix.mulPose(Axis.XP.rotationDegrees(sin2 * -80.0F));
                  matrix.mulPose(Axis.YP.rotationDegrees(i * -45.0F));
                  matrix.translate(0.0, -0.1, 0.0);
                  break;
               case "Power":
                  matrix.translate(i * 0.56F, -0.32F, -0.72F);
                  matrix.translate(-sinSmooth * sinSmooth * sin1 * i, 0.0F, 0.0F);
                  matrix.mulPose(Axis.YP.rotationDegrees(61 * i));
                  matrix.mulPose(Axis.ZP.rotationDegrees(sin2));
                  matrix.mulPose(Axis.YP.rotationDegrees(sin2 * sin1 * -5.0F));
                  matrix.mulPose(Axis.XP.rotationDegrees(sin2 * sin1 * -30.0F));
                  matrix.mulPose(Axis.XP.rotationDegrees(-60.0F));
                  matrix.mulPose(Axis.XP.rotationDegrees(sinSmooth * -60.0F));
                  break;
               case "Feast":
                  matrix.translate(i * 0.56F, -0.32F, -0.72F);
                  matrix.mulPose(Axis.YP.rotationDegrees(30 * i));
                  matrix.mulPose(Axis.YP.rotationDegrees(sin2 * 75.0F * i));
                  matrix.mulPose(Axis.XP.rotationDegrees(sin2 * -45.0F));
                  matrix.mulPose(Axis.YP.rotationDegrees(30 * i));
                  matrix.mulPose(Axis.XP.rotationDegrees(-80.0F));
                  matrix.mulPose(Axis.YP.rotationDegrees(35 * i));
                  break;
               case "Never":
                  matrix.translate(i * 0.56F, -0.34F, -0.72F);
                  matrix.mulPose(Axis.YP.rotationDegrees(45.0F * i));
                  matrix.mulPose(Axis.XP.rotationDegrees(-75.0F * sin2));
                  matrix.mulPose(Axis.ZP.rotationDegrees(-25.0F * i * sin1));
                  break;
               case "Never 6":
                  matrix.translate(i * 0.52F, -0.38F, -0.68F);
                  matrix.mulPose(Axis.YP.rotationDegrees(52.0F * i));
                  matrix.mulPose(Axis.XP.rotationDegrees(-55.0F - sin2 * 55.0F));
                  matrix.mulPose(Axis.YP.rotationDegrees(-20.0F * i * sinSmooth));
                  break;
               case "Never 7":
                  matrix.translate(i * 0.54F, -0.30F, -0.70F);
                  matrix.mulPose(Axis.YP.rotationDegrees(68.0F * i));
                  matrix.mulPose(Axis.ZP.rotationDegrees(-38.0F * i));
                  matrix.mulPose(Axis.XP.rotationDegrees(-92.0F * sin2));
                  break;
               case "Spin":
                  matrix.translate(i * 0.56F, -0.35F, -0.72F);
                  matrix.mulPose(Axis.ZP.rotationDegrees(swingProgress * 360.0F * i));
                  matrix.mulPose(Axis.XP.rotationDegrees(-45.0F * sin2));
                  break;
               case "Snap":
                  matrix.translate(i * 0.56F, -0.30F, -0.72F);
                  matrix.mulPose(Axis.XP.rotationDegrees(-110.0F * sin1));
                  matrix.mulPose(Axis.YP.rotationDegrees(25.0F * i * sin2));
                  break;
               case "Never 1":
                  matrix.translate(i * 0.72F, -0.5F, -1.0F);
                  matrix.mulPose(Axis.YP.rotationDegrees(90.0F * i));
                  matrix.mulPose(Axis.ZP.rotationDegrees(-70.0F * i));
                  matrix.mulPose(Axis.XP.rotationDegrees(-80.0F * Mth.sin(swingProgress * (float)Math.PI)));
                  break;
               case "Never 2":
                  matrix.translate(i * 0.72F, -0.5F, -1.0F);
                  matrix.mulPose(Axis.YP.rotationDegrees(90.0F * i));
                  matrix.mulPose(Axis.ZP.rotationDegrees(-65.0F * i));
                  matrix.mulPose(Axis.XP.rotationDegrees(-65.0F + 80.0F * Mth.sin(swingProgress * (float)Math.PI)));
                  break;
               case "Never 3":
                  matrix.translate(i * 0.72F, -0.5F, -1.0F);
                  matrix.mulPose(Axis.YP.rotationDegrees(-90.0F * i));
                  matrix.mulPose(Axis.ZP.rotationDegrees(60.0F * i));
                  matrix.mulPose(Axis.XP.rotationDegrees(30.0F));
                  matrix.mulPose(Axis.ZP.rotationDegrees(80.0F * i * Mth.sin(swingProgress * (float)Math.PI)));
                  break;
               case "Never 4":
                  matrix.translate(i * 0.72F, -0.5F, -1.0F);
                  matrix.mulPose(Axis.YP.rotationDegrees(90.0F * i));
                  matrix.mulPose(Axis.ZP.rotationDegrees(-75.0F * i));
                  matrix.mulPose(Axis.XP.rotationDegrees(-45.0F - 80.0F * Mth.sin(swingProgress * (float)Math.PI)));
                  matrix.mulPose(Axis.YP.rotationDegrees(40.0F * i * Mth.sin(swingProgress * (float)Math.PI)));
                  break;
               case "Never 5":
                  float spSw = Mth.sin(swingProgress * (float)Math.PI);
                  float spSq = spSw * spSw;
                  matrix.translate(i * 0.5F, -0.5F, -0.72F);
                  matrix.mulPose(Axis.YP.rotationDegrees(i * (45.0F - 20.0F * sin1)));
                  matrix.mulPose(Axis.ZP.rotationDegrees(-22.0F * i * spSq));
                  matrix.mulPose(Axis.XP.rotationDegrees(-85.0F * spSq));
                  matrix.mulPose(Axis.YP.rotationDegrees(-45.0F * i));
                  break;
               case "GSmar":
                  float thrust = Mth.sin(swingProgress * (float)Math.PI);
                  float gSnap = Mth.sin(swingProgress * 2.0F * (float)Math.PI) * thrust;
                  matrix.translate(i * 0.56F, -0.38F + 0.08F * gSnap, -0.72F - 0.16F * thrust);
                  matrix.mulPose(Axis.YP.rotationDegrees(45.0F * i));
                  matrix.mulPose(Axis.XP.rotationDegrees(-70.0F * thrust - 25.0F * gSnap));
                  break;
               case "Translate":
                  matrix.translate(i * 0.56F - 0.12F * i * sin2, -0.36F, -0.72F);
                  matrix.mulPose(Axis.YP.rotationDegrees(62.0F * i));
                  matrix.mulPose(Axis.ZP.rotationDegrees(-35.0F * i));
                  matrix.mulPose(Axis.XP.rotationDegrees(-65.0F * Mth.sin(swingProgress * (float)Math.PI)));
                  break;
               case "Jump Translate":
                  float jt = Mth.sin(swingProgress * (float)Math.PI);
                  matrix.translate(i * 0.56F, -0.32F - 0.14F * jt, -0.72F);
                  matrix.mulPose(Axis.YP.rotationDegrees(58.0F * i));
                  matrix.mulPose(Axis.XP.rotationDegrees(-85.0F * sin2));
                  matrix.mulPose(Axis.ZP.rotationDegrees(25.0F * i * jt));
                  break;
               case "Smooth Block":
                  matrix.translate(i * 0.54F, -0.40F, -0.72F);
                  matrix.mulPose(Axis.YP.rotationDegrees(66.0F * i));
                  matrix.mulPose(Axis.ZP.rotationDegrees(-50.0F * i));
                  matrix.mulPose(Axis.XP.rotationDegrees(-42.0F - 52.0F * sin2));
                  break;
               case "Smooth Old":
                  matrix.translate(i * 0.52F, -0.44F, -0.72F);
                  matrix.mulPose(Axis.YP.rotationDegrees(i * (40.0F - 18.0F * sin1)));
                  matrix.mulPose(Axis.XP.rotationDegrees(-58.0F - 45.0F * sin2));
                  break;
               case "Big":
                  matrix.translate(i * 0.60F, -0.28F, -0.76F);
                  matrix.mulPose(Axis.YP.rotationDegrees(72.0F * i));
                  matrix.mulPose(Axis.XP.rotationDegrees(-125.0F * sin2));
                  matrix.mulPose(Axis.ZP.rotationDegrees(-35.0F * i * sin1));
                  break;
               case "Fap":
                  matrix.translate(i * 0.50F, -0.32F + 0.12F * sin1, -0.70F);
                  matrix.mulPose(Axis.XP.rotationDegrees(-55.0F - 90.0F * sin2));
                  break;
               case "Custom":
                  matrix.translate(i * this.customTranslateX.getValue(), this.customTranslateY.getValue(), this.customTranslateZ.getValue());
                  if (this.customRotateX.getValue() != 0.0F) {
                     matrix.mulPose(Axis.XP.rotationDegrees(this.customRotateX.getValue()));
                  }

                  if (this.customRotateY.getValue() != 0.0F) {
                     matrix.mulPose(Axis.YP.rotationDegrees(this.customRotateY.getValue() * i));
                  }

                  if (this.customRotateZ.getValue() != 0.0F) {
                     matrix.mulPose(Axis.ZP.rotationDegrees(this.customRotateZ.getValue() * i));
                  }

                  if (this.customSwingRotateX.getValue() != 0.0F) {
                     matrix.mulPose(Axis.XP.rotationDegrees(sin2 * this.customSwingRotateX.getValue()));
                  }

                  if (this.customSwingRotateY.getValue() != 0.0F) {
                     matrix.mulPose(Axis.YP.rotationDegrees(sin2 * this.customSwingRotateY.getValue() * i));
                  }

                  if (this.customSwingRotateZ.getValue() != 0.0F) {
                     matrix.mulPose(Axis.ZP.rotationDegrees(sin2 * this.customSwingRotateZ.getValue() * i));
                  }
            }

            if (this.spin360.isValue()) {
               float spinAngle = (float)((System.currentTimeMillis() % 10000L) / 1000.0 * 180.0 * this.spinSpeed.getValue());
               matrix.mulPose(Axis.XP.rotationDegrees(spinAngle));
            }

            event.cancel();
         }
      }
   }

   @EventHandler
   public void onHandOffset(HandOffsetEvent event) {
      if (this.isEnabled()) {
         InteractionHand hand = event.getHand();
         if (!hand.equals(InteractionHand.MAIN_HAND) || !(event.getStack().getItem() instanceof CrossbowItem)) {
            PoseStack matrix = event.getMatrices();
            if (hand.equals(InteractionHand.MAIN_HAND)) {
               matrix.translate(this.mainHandX.getValue(), this.mainHandY.getValue(), this.mainHandZ.getValue());
               if (this.mainHandPitch.getValue() != 0.0F) {
                  matrix.mulPose(Axis.XP.rotationDegrees(this.mainHandPitch.getValue()));
               }

               if (this.mainHandYaw.getValue() != 0.0F) {
                  matrix.mulPose(Axis.YP.rotationDegrees(this.mainHandYaw.getValue()));
               }

               if (this.mainHandRoll.getValue() != 0.0F) {
                  matrix.mulPose(Axis.ZP.rotationDegrees(this.mainHandRoll.getValue()));
               }
            } else {
               matrix.translate(this.offHandX.getValue(), this.offHandY.getValue(), this.offHandZ.getValue());
               if (this.offHandPitch.getValue() != 0.0F) {
                  matrix.mulPose(Axis.XP.rotationDegrees(this.offHandPitch.getValue()));
               }

               if (this.offHandYaw.getValue() != 0.0F) {
                  matrix.mulPose(Axis.YP.rotationDegrees(this.offHandYaw.getValue()));
               }

               if (this.offHandRoll.getValue() != 0.0F) {
                  matrix.mulPose(Axis.ZP.rotationDegrees(this.offHandRoll.getValue()));
               }
            }
         }
      }
   }

   @Generated
   public BooleanSetting getEnableSwing() {
      return this.enableSwing;
   }

   @Generated
   public SelectSetting getSwingType() {
      return this.swingType;
   }

   @Generated
   public ValueSetting getSwingSpeed() {
      return this.swingSpeed;
   }

   @Generated
   public ValueSetting getCustomTranslateX() {
      return this.customTranslateX;
   }

   @Generated
   public ValueSetting getCustomTranslateY() {
      return this.customTranslateY;
   }

   @Generated
   public ValueSetting getCustomTranslateZ() {
      return this.customTranslateZ;
   }

   @Generated
   public ValueSetting getCustomRotateX() {
      return this.customRotateX;
   }

   @Generated
   public ValueSetting getCustomRotateY() {
      return this.customRotateY;
   }

   @Generated
   public ValueSetting getCustomRotateZ() {
      return this.customRotateZ;
   }

   @Generated
   public ValueSetting getCustomSwingRotateX() {
      return this.customSwingRotateX;
   }

   @Generated
   public ValueSetting getCustomSwingRotateY() {
      return this.customSwingRotateY;
   }

   @Generated
   public ValueSetting getCustomSwingRotateZ() {
      return this.customSwingRotateZ;
   }

   @Generated
   public ValueSetting getMainHandX() {
      return this.mainHandX;
   }

   @Generated
   public ValueSetting getMainHandY() {
      return this.mainHandY;
   }

   @Generated
   public ValueSetting getMainHandZ() {
      return this.mainHandZ;
   }

   @Generated
   public ValueSetting getMainHandPitch() {
      return this.mainHandPitch;
   }

   @Generated
   public ValueSetting getMainHandYaw() {
      return this.mainHandYaw;
   }

   @Generated
   public ValueSetting getMainHandRoll() {
      return this.mainHandRoll;
   }

   @Generated
   public ValueSetting getMainHandScale() {
      return this.mainHandScale;
   }

   @Generated
   public ValueSetting getOffHandX() {
      return this.offHandX;
   }

   @Generated
   public ValueSetting getOffHandY() {
      return this.offHandY;
   }

   @Generated
   public ValueSetting getOffHandZ() {
      return this.offHandZ;
   }

   @Generated
   public ValueSetting getOffHandPitch() {
      return this.offHandPitch;
   }

   @Generated
   public ValueSetting getOffHandYaw() {
      return this.offHandYaw;
   }

   @Generated
   public ValueSetting getOffHandRoll() {
      return this.offHandRoll;
   }

   @Generated
   public ValueSetting getOffHandScale() {
      return this.offHandScale;
   }
}
