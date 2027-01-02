package dev.nevervisuals.implement.features.modules.cosmetics.emotion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Full keyframe emote animation player (supports Emotecraft & Bedrock formats)
 * with waist-pivot quaternion hierarchy, smooth blending, easing curves,
 * shortest-arc angle interpolation, and floor-penetration clamping.
 */
public final class EmoteAnimation {
   private static final float WAIST_Y = 12.0F;

   public static final class Keyframe {
      public final float time;
      public final float x;
      public final float y;
      public final float z;
      public final String easing;

      public Keyframe(float time, float x, float y, float z, String easing) {
         this.time = time;
         this.x = x;
         this.y = y;
         this.z = z;
         this.easing = easing != null ? easing : "LINEAR";
      }
   }

   public record ScalarKeyframe(float time, float val, String easing) {}

   public static final class BoneAnimation {
      public List<Keyframe> rotationKeyframes = new ArrayList<>();
      public List<Keyframe> positionKeyframes = new ArrayList<>();
      public List<Keyframe> bendKeyframes = new ArrayList<>();
      public List<ScalarKeyframe> rotXKeyframes = new ArrayList<>();
      public List<ScalarKeyframe> rotYKeyframes = new ArrayList<>();
      public List<ScalarKeyframe> rotZKeyframes = new ArrayList<>();
      public List<ScalarKeyframe> posXKeyframes = new ArrayList<>();
      public List<ScalarKeyframe> posYKeyframes = new ArrayList<>();
      public List<ScalarKeyframe> posZKeyframes = new ArrayList<>();
   }

   private static final class BoneTransform {
      float rotX, rotY, rotZ;
      float posX, posY, posZ;
      float bend;
   }

   public record BonePose(float x, float y, float z, float xRot, float yRot, float zRot) {}
   public record StudioPose(BonePose body, BonePose head, BonePose rightArm, BonePose leftArm, BonePose rightLeg, BonePose leftLeg) {}

   public final String id;
   public float length;
   public boolean isLoop;
   public boolean isEmotecraft;
   public boolean usesPixelCoords;
   public boolean v3SeparateTorso;
   public boolean isMovement;
   public boolean isDance;
   public float returnTime;
   public final Map<String, BoneAnimation> bones = new HashMap<>();

   public EmoteAnimation(String id) {
      this.id = id;
   }

   /**
    * Evaluates the EXACT same 6-bone waist-pivot quaternion hierarchy & floor-clamping
    * as apply(PlayerModel, ...) so Studio plays real 1:1 3D emotes with zero fake waving.
    */
   public StudioPose sampleForStudio(float rawTimeSec) {
      float timeInSeconds = rawTimeSec;
      if (this.length > 0.0F) {
         if (this.isLoop) {
            if (timeInSeconds >= this.length) {
               float duration = this.length - this.returnTime;
               timeInSeconds = duration > 0.0F
                  ? this.returnTime + (timeInSeconds - this.returnTime) % duration
                  : timeInSeconds % this.length;
            }
         } else {
            // Loop non-looping emotes cleanly in Studio with a brief pause at the end
            float cycle = this.length + 0.55F;
            timeInSeconds = Math.min(this.length, timeInSeconds % cycle);
         }
      }

      BoneTransform bodyT = this.getTransform(this.bones.get("body"), timeInSeconds);
      BoneTransform torsoV3T = this.v3SeparateTorso ? this.getTransform(this.bones.get("torso_v3"), timeInSeconds) : null;
      BoneTransform headT = this.getTransform(this.bones.get("head"), timeInSeconds);
      BoneTransform rArmT = this.getTransform(this.bones.get("right_arm"), timeInSeconds);
      BoneTransform lArmT = this.getTransform(this.bones.get("left_arm"), timeInSeconds);
      BoneTransform rLegT = this.getTransform(this.bones.get("right_leg"), timeInSeconds);
      BoneTransform lLegT = this.getTransform(this.bones.get("left_leg"), timeInSeconds);

      // Subtle pitch approximation for rigid limbs with elbow/knee bend (keeps straight boxes readable)
      rArmT.rotX += rArmT.bend * 0.30F;
      lArmT.rotX += lArmT.bend * 0.30F;
      rLegT.rotX += rLegT.bend * 0.30F;
      lLegT.rotX += lLegT.bend * 0.30F;

      Quaternionf bodyRot = new Quaternionf().rotateZ(bodyT.rotZ).rotateY(bodyT.rotY).rotateX(bodyT.rotX);
      Vector3f waistOffset = new Vector3f(0.0F, -WAIST_Y, 0.0F);
      bodyRot.transform(waistOffset);
      float bx = bodyT.posX + waistOffset.x;
      float by = WAIST_Y + bodyT.posY + waistOffset.y;
      float bz = bodyT.posZ + waistOffset.z;

      BonePose bodyP = torsoV3T != null
         ? computeChildPose(bodyRot, bodyT, torsoV3T, new Vector3f(0.0F, -WAIST_Y, 0.0F))
         : new BonePose(bx, by, bz, bodyT.rotX, bodyT.rotY, bodyT.rotZ);
      BonePose headP = computeChildPose(bodyRot, bodyT, headT, new Vector3f(0.0F, -WAIST_Y, 0.0F));
      BonePose rArmP = computeChildPose(bodyRot, bodyT, rArmT, new Vector3f(-5.0F, -10.0F, 0.0F));
      BonePose lArmP = computeChildPose(bodyRot, bodyT, lArmT, new Vector3f(5.0F, -10.0F, 0.0F));
      BonePose rLegP = this.isEmotecraft
         ? computeChildPose(bodyRot, bodyT, rLegT, new Vector3f(-1.9F, 0.0F, 0.1F))
         : new BonePose(-1.9F + bodyT.posX + rLegT.posX, WAIST_Y + bodyT.posY + rLegT.posY, 0.1F + bodyT.posZ + rLegT.posZ, rLegT.rotX, rLegT.rotY, rLegT.rotZ);
      BonePose lLegP = this.isEmotecraft
         ? computeChildPose(bodyRot, bodyT, lLegT, new Vector3f(1.9F, 0.0F, -0.1F))
         : new BonePose(1.9F + bodyT.posX + lLegT.posX, WAIST_Y + bodyT.posY + lLegT.posY, -0.1F + bodyT.posZ + lLegT.posZ, lLegT.rotX, lLegT.rotY, lLegT.rotZ);

      float maxFloorY = 24.0F;
      maxFloorY = Math.max(maxFloorY, posePointY(rLegP, 0.0F, 12.0F, 0.0F));
      maxFloorY = Math.max(maxFloorY, posePointY(lLegP, 0.0F, 12.0F, 0.0F));
      maxFloorY = Math.max(maxFloorY, posePointY(bodyP, 0.0F, 12.0F, 0.0F));
      maxFloorY = Math.max(maxFloorY, posePointY(headP, 0.0F, -8.0F, 0.0F));
      maxFloorY = Math.max(maxFloorY, posePointY(rArmP, 0.0F, 10.0F, 0.0F));
      maxFloorY = Math.max(maxFloorY, posePointY(lArmP, 0.0F, 10.0F, 0.0F));
      float pen = maxFloorY - 24.0F;
      if (pen > 0.05F) {
         bodyP = shiftY(bodyP, -pen);
         headP = shiftY(headP, -pen);
         rArmP = shiftY(rArmP, -pen);
         lArmP = shiftY(lArmP, -pen);
         rLegP = shiftY(rLegP, -pen);
         lLegP = shiftY(lLegP, -pen);
      }
      return new StudioPose(bodyP, headP, rArmP, lArmP, rLegP, lLegP);
   }

   private static BonePose shiftY(BonePose p, float dy) {
      return new BonePose(p.x, p.y + dy, p.z, p.xRot, p.yRot, p.zRot);
   }

   private static float posePointY(BonePose p, float lx, float ly, float lz) {
      Quaternionf q = new Quaternionf().rotateZ(p.zRot).rotateY(p.yRot).rotateX(p.xRot);
      Vector3f v = new Vector3f(lx, ly, lz);
      q.transform(v);
      return p.y + v.y;
   }

   private static BonePose computeChildPose(Quaternionf bodyRot, BoneTransform bodyT, BoneTransform childT, Vector3f offsetFromWaist) {
      Vector3f localOffset = new Vector3f(offsetFromWaist.x + childT.posX, offsetFromWaist.y + childT.posY, offsetFromWaist.z + childT.posZ);
      bodyRot.transform(localOffset);
      float x = bodyT.posX + localOffset.x;
      float y = WAIST_Y + bodyT.posY + localOffset.y;
      float z = bodyT.posZ + localOffset.z;
      Quaternionf childRot = new Quaternionf().rotateZ(childT.rotZ).rotateY(childT.rotY).rotateX(childT.rotX);
      Quaternionf worldRot = new Quaternionf(bodyRot).mul(childRot);
      Vector3f euler = new Vector3f();
      worldRot.getEulerAnglesZYX(euler);
      return new BonePose(x, y, z, euler.x, euler.y, euler.z);
   }

   public void apply(PlayerModel model, float timeInSeconds, float weight) {
      if (model == null || weight <= 0.001F) {
         return;
      }
      if (this.isLoop && this.length > 0.0F) {
         if (timeInSeconds >= this.length) {
            float duration = this.length - this.returnTime;
            if (duration > 0.0F) {
               timeInSeconds = this.returnTime + (timeInSeconds - this.returnTime) % duration;
            } else {
               timeInSeconds %= this.length;
            }
         }
      } else if (!this.isLoop && this.length > 0.0F && timeInSeconds > this.length) {
         timeInSeconds = this.length;
      }

      float w = Math.max(0.0F, Math.min(1.0F, weight));

      BoneTransform bodyT = this.getTransform(this.bones.get("body"), timeInSeconds);
      BoneTransform torsoV3T = this.v3SeparateTorso ? this.getTransform(this.bones.get("torso_v3"), timeInSeconds) : null;
      BoneTransform headT = this.getTransform(this.bones.get("head"), timeInSeconds);
      BoneTransform rArmT = this.getTransform(this.bones.get("right_arm"), timeInSeconds);
      BoneTransform lArmT = this.getTransform(this.bones.get("left_arm"), timeInSeconds);
      BoneTransform rLegT = this.getTransform(this.bones.get("right_leg"), timeInSeconds);
      BoneTransform lLegT = this.getTransform(this.bones.get("left_leg"), timeInSeconds);

      rArmT.rotX += rArmT.bend * 0.30F;
      lArmT.rotX += lArmT.bend * 0.30F;
      rLegT.rotX += rLegT.bend * 0.30F;
      lLegT.rotX += lLegT.bend * 0.30F;

      Quaternionf bodyRot = new Quaternionf().rotateZ(bodyT.rotZ).rotateY(bodyT.rotY).rotateX(bodyT.rotX);
      Vector3f waistOffset = new Vector3f(0.0F, -WAIST_Y, 0.0F);
      bodyRot.transform(waistOffset);
      float targetBodyX = bodyT.posX + waistOffset.x;
      float targetBodyY = WAIST_Y + bodyT.posY + waistOffset.y;
      float targetBodyZ = bodyT.posZ + waistOffset.z;

      if (torsoV3T != null) {
         applyChild(model.body, bodyRot, bodyT, torsoV3T, new Vector3f(0.0F, -WAIST_Y, 0.0F), w);
      } else {
         blendPart(model.body, bodyT.rotX, bodyT.rotY, bodyT.rotZ, targetBodyX, targetBodyY, targetBodyZ, w);
      }
      applyChild(model.head, bodyRot, bodyT, headT, new Vector3f(0.0F, -WAIST_Y, 0.0F), w);
      applyChild(model.rightArm, bodyRot, bodyT, rArmT, new Vector3f(-5.0F, -10.0F, 0.0F), w);
      applyChild(model.leftArm, bodyRot, bodyT, lArmT, new Vector3f(5.0F, -10.0F, 0.0F), w);

      if (this.isEmotecraft) {
         applyChild(model.rightLeg, bodyRot, bodyT, rLegT, new Vector3f(-1.9F, 0.0F, 0.1F), w);
         applyChild(model.leftLeg, bodyRot, bodyT, lLegT, new Vector3f(1.9F, 0.0F, -0.1F), w);
      } else {
         blendPart(
            model.rightLeg, rLegT.rotX, rLegT.rotY, rLegT.rotZ,
            -1.9F + bodyT.posX + rLegT.posX, WAIST_Y + bodyT.posY + rLegT.posY, 0.1F + bodyT.posZ + rLegT.posZ, w
         );
         blendPart(
            model.leftLeg, lLegT.rotX, lLegT.rotY, lLegT.rotZ,
            1.9F + bodyT.posX + lLegT.posX, WAIST_Y + bodyT.posY + lLegT.posY, -0.1F + bodyT.posZ + lLegT.posZ, w
         );
      }

      // Clamp floor penetration to match actual rendered straight-limb length (bend = 0)
      float maxFloorY = 24.0F;
      maxFloorY = Math.max(maxFloorY, legFootY(model.rightLeg, 0.0F, 0.0F, 0.0F));
      maxFloorY = Math.max(maxFloorY, legFootY(model.rightLeg, 0.0F, 2.0F, 0.0F));
      maxFloorY = Math.max(maxFloorY, legFootY(model.rightLeg, 0.0F, -2.0F, 0.0F));
      maxFloorY = Math.max(maxFloorY, partPointY(model.rightLeg, 0.0F, 6.0F, 0.0F));
      maxFloorY = Math.max(maxFloorY, model.rightLeg.y);
      maxFloorY = Math.max(maxFloorY, legFootY(model.leftLeg, 0.0F, 0.0F, 0.0F));
      maxFloorY = Math.max(maxFloorY, legFootY(model.leftLeg, 0.0F, 2.0F, 0.0F));
      maxFloorY = Math.max(maxFloorY, legFootY(model.leftLeg, 0.0F, -2.0F, 0.0F));
      maxFloorY = Math.max(maxFloorY, partPointY(model.leftLeg, 0.0F, 6.0F, 0.0F));
      maxFloorY = Math.max(maxFloorY, model.leftLeg.y);
      maxFloorY = Math.max(maxFloorY, partPointY(model.body, 0.0F, 12.0F, 0.0F));
      maxFloorY = Math.max(maxFloorY, partPointY(model.body, 0.0F, 12.0F, 2.0F));
      maxFloorY = Math.max(maxFloorY, partPointY(model.body, 0.0F, 12.0F, -2.0F));
      maxFloorY = Math.max(maxFloorY, partPointY(model.body, 0.0F, 0.0F, 2.0F));
      maxFloorY = Math.max(maxFloorY, partPointY(model.body, 0.0F, 0.0F, -2.0F));
      maxFloorY = Math.max(maxFloorY, model.body.y);
      maxFloorY = Math.max(maxFloorY, partPointY(model.head, 0.0F, -8.0F, 0.0F));
      maxFloorY = Math.max(maxFloorY, partPointY(model.head, 0.0F, -4.0F, 4.0F));
      maxFloorY = Math.max(maxFloorY, partPointY(model.head, 0.0F, -4.0F, -4.0F));
      maxFloorY = Math.max(maxFloorY, partPointY(model.rightArm, 0.0F, 10.0F, 0.0F));
      maxFloorY = Math.max(maxFloorY, partPointY(model.leftArm, 0.0F, 10.0F, 0.0F));

      float penetration = maxFloorY - 24.0F;
      if (penetration > 0.05F) {
         model.body.y -= penetration;
         model.head.y -= penetration;
         model.rightArm.y -= penetration;
         model.leftArm.y -= penetration;
         model.rightLeg.y -= penetration;
         model.leftLeg.y -= penetration;
      }
   }

   private static float legFootY(ModelPart leg, float localX, float localZ, float bend) {
      float lowerY = 6.0F * (float)Math.cos(bend) - localZ * (float)Math.sin(bend);
      float lowerZ = 6.0F * (float)Math.sin(bend) + localZ * (float)Math.cos(bend);
      float totalY = 6.0F + lowerY;
      Quaternionf rot = new Quaternionf().rotateZ(leg.zRot).rotateY(leg.yRot).rotateX(leg.xRot);
      Vector3f p = new Vector3f(localX, totalY, lowerZ);
      rot.transform(p);
      return leg.y + p.y;
   }

   private static float partPointY(ModelPart part, float localX, float localY, float localZ) {
      Quaternionf rot = new Quaternionf().rotateZ(part.zRot).rotateY(part.yRot).rotateX(part.xRot);
      Vector3f p = new Vector3f(localX, localY, localZ);
      rot.transform(p);
      return part.y + p.y;
   }

   private static void applyChild(
      ModelPart part,
      Quaternionf bodyRot,
      BoneTransform bodyT,
      BoneTransform childT,
      Vector3f offsetFromWaist,
      float weight
   ) {
      Vector3f localOffset = new Vector3f(
         offsetFromWaist.x + childT.posX,
         offsetFromWaist.y + childT.posY,
         offsetFromWaist.z + childT.posZ
      );
      bodyRot.transform(localOffset);
      float targetX = bodyT.posX + localOffset.x;
      float targetY = WAIST_Y + bodyT.posY + localOffset.y;
      float targetZ = bodyT.posZ + localOffset.z;

      Quaternionf childRot = new Quaternionf().rotateZ(childT.rotZ).rotateY(childT.rotY).rotateX(childT.rotX);
      Quaternionf worldChildRot = new Quaternionf(bodyRot).mul(childRot);
      Vector3f euler = new Vector3f();
      worldChildRot.getEulerAnglesZYX(euler);
      blendPart(part, euler.x, euler.y, euler.z, targetX, targetY, targetZ, weight);
   }

   private static void blendPart(ModelPart part, float pitch, float yaw, float roll, float x, float y, float z, float weight) {
      if (part == null) return;
      if (weight >= 0.999F) {
         part.xRot = pitch;
         part.yRot = yaw;
         part.zRot = roll;
         part.x = x;
         part.y = y;
         part.z = z;
      } else {
         part.xRot = lerpAngleRadians(part.xRot, pitch, weight);
         part.yRot = lerpAngleRadians(part.yRot, yaw, weight);
         part.zRot = lerpAngleRadians(part.zRot, roll, weight);
         part.x = lerp(part.x, x, weight);
         part.y = lerp(part.y, y, weight);
         part.z = lerp(part.z, z, weight);
      }
   }

   private static float interpolateScalar(List<ScalarKeyframe> kfs, float time) {
      if (kfs.isEmpty()) return 0.0F;
      if (time <= kfs.get(0).time) return kfs.get(0).val;
      ScalarKeyframe last = kfs.get(kfs.size() - 1);
      if (time >= last.time) return last.val;
      for (int i = 0; i < kfs.size() - 1; i++) {
         ScalarKeyframe prev = kfs.get(i);
         ScalarKeyframe next = kfs.get(i + 1);
         if (time >= prev.time && time < next.time) {
            float d = next.time > prev.time ? (time - prev.time) / (next.time - prev.time) : 0.0F;
            float ed = applyEasing(next.easing, d);
            return lerp(prev.val, next.val, ed);
         }
      }
      return last.val;
   }

   private BoneTransform getTransform(BoneAnimation anim, float time) {
      BoneTransform t = new BoneTransform();
      if (anim == null) return t;
      if (!anim.rotXKeyframes.isEmpty()) {
         t.rotX = (float)Math.toRadians(interpolateScalar(anim.rotXKeyframes, time));
         t.rotY = (float)Math.toRadians(interpolateScalar(anim.rotYKeyframes, time));
         t.rotZ = (float)Math.toRadians(interpolateScalar(anim.rotZKeyframes, time));
      } else if (!anim.rotationKeyframes.isEmpty()) {
         float[] r = interpolate(anim.rotationKeyframes, time, true);
         t.rotX = (float)Math.toRadians(r[0]);
         t.rotY = (float)Math.toRadians(r[1]);
         t.rotZ = (float)Math.toRadians(r[2]);
      }
      if (!anim.posXKeyframes.isEmpty()) {
         t.posX = interpolateScalar(anim.posXKeyframes, time);
         t.posY = interpolateScalar(anim.posYKeyframes, time);
         t.posZ = interpolateScalar(anim.posZKeyframes, time);
      } else if (!anim.positionKeyframes.isEmpty()) {
         float[] p = interpolate(anim.positionKeyframes, time, false);
         t.posX = p[0];
         t.posY = p[1];
         t.posZ = p[2];
      }
      if (!anim.bendKeyframes.isEmpty()) {
         float[] b = interpolate(anim.bendKeyframes, time, false);
         t.bend = b[0];
      }
      return t;
   }

   private static float[] interpolate(List<Keyframe> kfs, float time, boolean angle) {
      if (kfs.isEmpty()) return new float[]{0, 0, 0};
      if (time <= kfs.get(0).time) {
         Keyframe k = kfs.get(0);
         return new float[]{k.x, k.y, k.z};
      }
      Keyframe last = kfs.get(kfs.size() - 1);
      if (time >= last.time) {
         return new float[]{last.x, last.y, last.z};
      }
      Keyframe prev = kfs.get(0);
      Keyframe next = last;
      for (int i = 0; i < kfs.size() - 1; i++) {
         if (time >= kfs.get(i).time && time < kfs.get(i + 1).time) {
            prev = kfs.get(i);
            next = kfs.get(i + 1);
            break;
         }
      }
      float d = next.time > prev.time ? (time - prev.time) / (next.time - prev.time) : 0.0F;
      float ed = applyEasing(next.easing, d);
      return new float[]{
         lerp(prev.x, next.x, ed),
         lerp(prev.y, next.y, ed),
         lerp(prev.z, next.z, ed)
      };
   }

   public static float applyEasing(String easing, float t) {
      if (easing == null || easing.isEmpty()) return t;
      String e = easing.toUpperCase(Locale.ROOT);
      if (e.contains("CONSTANT")) return 0.0F;
      if (e.contains("EASEINOUTQUAD")) {
         return t < 0.5F ? 2.0F * t * t : 1.0F - (float)Math.pow(-2.0F * t + 2.0F, 2.0) * 0.5F;
      }
      if (e.contains("EASEINQUAD")) return t * t;
      if (e.contains("EASEOUTQUAD")) return 1.0F - (1.0F - t) * (1.0F - t);
      if (e.contains("EASEINOUTSINE") || e.contains("EASEINOUTSINT")) {
         return -((float)(Math.cos(Math.PI * t) - 1.0)) * 0.5F;
      }
      if (e.contains("EASEINSINE")) return 1.0F - (float)Math.cos((t * Math.PI) * 0.5);
      if (e.contains("EASEOUTSINE")) return (float)Math.sin((t * Math.PI) * 0.5);
      if (e.contains("EASEINOUTCUBIC")) {
         return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float)Math.pow(-2.0F * t + 2.0F, 3.0) * 0.5F;
      }
      if (e.contains("EASEINCUBIC")) return t * t * t;
      if (e.contains("EASEOUTCUBIC")) return 1.0F - (float)Math.pow(1.0F - t, 3.0);
      if (e.contains("EASEINOUTQUART")) {
         return t < 0.5F ? 8.0F * t * t * t * t : 1.0F - (float)Math.pow(-2.0F * t + 2.0F, 4.0) * 0.5F;
      }
      if (e.contains("EASEINQUART")) return t * t * t * t;
      if (e.contains("EASEOUTQUART")) return 1.0F - (float)Math.pow(1.0F - t, 4.0);
      if (e.contains("EASEINOUTBACK")) {
         float c1 = 1.70158F;
         float c2 = c1 * 1.525F;
         return t < 0.5F
            ? ((float)Math.pow(2.0F * t, 2.0) * ((c2 + 1.0F) * 2.0F * t - c2)) * 0.5F
            : ((float)Math.pow(2.0F * t - 2.0F, 2.0) * ((c2 + 1.0F) * (t * 2.0F - 2.0F) + c2) + 2.0F) * 0.5F;
      }
      if (e.contains("EASEINBACK")) {
         float c1 = 1.70158F;
         return (c1 + 1.0F) * t * t * t - c1 * t * t;
      }
      if (e.contains("EASEOUTBACK")) {
         float c1 = 1.70158F;
         float u = t - 1.0F;
         return 1.0F + (c1 + 1.0F) * u * u * u + c1 * u * u;
      }
      if (e.contains("EASEINOUTCIRC")) {
         return t < 0.5F
            ? (1.0F - (float)Math.sqrt(Math.max(0.0, 1.0 - Math.pow(2.0F * t, 2.0)))) * 0.5F
            : ((float)Math.sqrt(Math.max(0.0, 1.0 - Math.pow(-2.0F * t + 2.0F, 2.0))) + 1.0F) * 0.5F;
      }
      if (e.contains("EASEINCIRC")) {
         return 1.0F - (float)Math.sqrt(Math.max(0.0, 1.0 - t * t));
      }
      if (e.contains("EASEOUTCIRC")) {
         float u = t - 1.0F;
         return (float)Math.sqrt(Math.max(0.0, 1.0 - u * u));
      }
      return t;
   }

   public static float lerpAngleDegrees(float start, float end, float delta) {
      float diff = ((end - start) % 360.0F + 540.0F) % 360.0F - 180.0F;
      return start + diff * delta;
   }

   public static float lerpAngleRadians(float start, float end, float delta) {
      float twoPi = (float)(Math.PI * 2.0);
      float diff = ((end - start) % twoPi + (float)(Math.PI * 3.0)) % twoPi - (float)Math.PI;
      return start + diff * delta;
   }

   private static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }
}
