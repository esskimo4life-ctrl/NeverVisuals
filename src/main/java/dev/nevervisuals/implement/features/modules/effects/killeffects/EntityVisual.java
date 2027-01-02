package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

record EntityVisual(
   KillEffectMode mode,
   EntitySnapshot snapshot,
   Vec3 origin,
   float height,
   double yaw,
   double viewYaw,
   float initialBodyRot,
   float initialHeadYaw,
   float initialStride,
   long startedAtNanos
) {
   static EntityVisual capture(
      EntityRenderDispatcher dispatcher,
      LivingEntity entity,
      Vec3 origin, Vec3 viewer,
      KillEffectMode mode,
      long startedAtNanos
   ) {
      boolean supported = switch (mode) {
         case BUS, LIGHTNING, BURN, FREEZE, BALLOON, SINGULARITY, PIANO, METEOR, TORNADO, SAKURA, SLASH, SHATTER, GRAVE, TRAIN, TOILET,
              BLOOD_NOVA, DIVINE_WRATH, COFFIN, END_PORTAL, UFO, ANVIL_DROP, ORBITAL_STRIKE, DARK_GRASP, DRAGON_SWOOP -> true;
         default -> false; // SPIRIT uses GhostPlayerSprite instead
      };
      if (!supported) {
         return null;
      }
      EntitySnapshot snapshot = captureModel(dispatcher, entity);
      if (snapshot == null) {
         return null;
      }
      LivingEntityRenderState st = snapshot.state();
      return new EntityVisual(
         mode,
         snapshot,
         origin,
         entity.getBbHeight(),
         Math.toRadians(entity.getYRot()),
         Math.atan2(viewer.x - origin.x, viewer.z - origin.z),
         st.bodyRot,
         st.yRot,
         st.walkAnimationPos,
         startedAtNanos
      );
   }

   static EntitySnapshot captureModel(EntityRenderDispatcher dispatcher, LivingEntity entity) {
      if (entity.isInvisible()) {
         return null;
      }
      EntitySnapshot snapshot = EntitySnapshot.capture(dispatcher, entity);
      if (snapshot == null) {
         return null;
      }
      LivingEntityRenderState state = snapshot.state();
      state.deathTime = 0.0F;
      state.walkAnimationSpeed = 0.0F;
      state.hasRedOverlay = false;
      state.displayFireAnimation = false;
      state.nameTag = null;
      if (state.pose == Pose.DYING) {
         state.pose = Pose.STANDING;
      }
      return snapshot;
   }

   /**
    * Computes the fleeing victim's offset for SINGULARITY so the black hole plasma tether
    * stays locked to the victim's live position.
    */
   static Vec3 singularityVictimOffset(double t, double viewYaw, double height) {
      double escapeYaw = viewYaw + Math.PI * 0.5;
      double ex = Math.sin(escapeYaw);
      double ez = Math.cos(escapeYaw);
      if (t < 0.36) {
         double u = KillMeshHelper.smooth(0.05, 0.36, t);
         return new Vec3(ex * (1.42 * u), 0.0, ez * (1.42 * u));
      } else if (t < 0.50) {
         double u = KillMeshHelper.smooth(0.36, 0.50, t);
         double dist = 1.42 * (1.0 - 0.52 * u);
         return new Vec3(ex * dist, 0.0, ez * dist);
      } else {
         double u = Math.min(1.0, (t - 0.50) / 0.22);
         double startR = 1.42 * 0.48;
         double r = startR * (1.0 - u * u);
         double ang = escapeYaw + u * u * 11.5;
         double dy = height * 0.65 * KillMeshHelper.smooth(0.0, 0.78, u);
         return new Vec3(Math.sin(ang) * r, dy, Math.cos(ang) * r);
      }
   }

   void submit(EffectRenderContext ctx, Vec3 camera, long nowNanos) {
      long elapsed = nowNanos - this.startedAtNanos;
      if (elapsed < 0L || elapsed >= this.mode.durationNanos) {
         return;
      }
      double t = (double)elapsed / this.mode.durationNanos;
      double sec = elapsed * 1.0E-9;
      double dx = 0.0;
      double dy = 0.0;
      double dz = 0.0;
      double pitchDeg = 0.0;
      double rollDeg = 0.0;
      double yawSpinDeg = 0.0;
      double scaleX = 1.0;
      double scaleY = 1.0;
      double scaleZ = 1.0;
      double rotAxisYaw = this.yaw;

      // Reset dynamic state every frame for deterministic animation
      LivingEntityRenderState state = this.snapshot.state();
      state.bodyRot = this.initialBodyRot;
      state.yRot = this.initialHeadYaw;
      state.xRot = 0.0F;
      state.walkAnimationPos = this.initialStride;
      state.walkAnimationSpeed = 0.0F;
      state.displayFireAnimation = false;

      switch (this.mode) {
         case LIGHTNING -> {
            if (t >= 0.24) {
               return;
            }
            double spasm = Math.sin(sec * 128.0);
            double tremble = ShahedTiming.smooth(0.0, 0.08, t);
            dx = spasm * 0.055 * tremble;
            dz = Math.cos(sec * 108.0) * 0.055 * tremble;
            state.yRot = (float)(Math.sin(sec * 95.0) * 24.0 * tremble);
            state.xRot = (float)(-20.0 * tremble + Math.cos(sec * 82.0) * 14.0 * tremble);
            state.walkAnimationSpeed = (float)(0.85 * tremble);
            state.walkAnimationPos = this.initialStride + (float)(sec * 14.0);
            double dissolve = ShahedTiming.smooth(0.08, 0.24, t);
            scaleX = scaleZ = 1.0 - dissolve;
            scaleY = (1.0 + 0.16 * dissolve) * (1.0 - dissolve);
         }
         case BUS -> {
            if (sec >= 4.04) return;
            double boarding = Van.boarding(sec);
            double depth = -2.05 * boarding;
            dx = Math.sin(this.viewYaw) * depth;
            dz = Math.cos(this.viewYaw) * depth;
            dy = 0.54 * boarding + 0.13 * Math.sin(Math.PI * boarding);
            rollDeg = 10.0 * Math.sin(Math.PI * boarding);
            if (sec < 3.1) {
               state.walkAnimationSpeed = 1.05F * (float)ShahedTiming.smooth(0.6, 1.3, sec);
               state.walkAnimationPos = this.initialStride + (float)(sec * 7.5);
               state.yRot = (float)(Math.sin(sec * 4.8) * 42.0);
            }
            double s = (1.0 - ShahedTiming.smooth(3.78, 4.04, sec)) * Math.min(1.0, 1.8 / Math.max(0.1, this.height));
            scaleX = scaleY = scaleZ = s;
         }
         case BURN -> {
            state.displayFireAnimation = t < 0.86;
            if (t < 0.30) {
               // Panic stagger & flail while engulfed in flames
               double u = t / 0.30;
               double flailAng = sec * 6.5;
               dx = Math.sin(flailAng) * 0.22 * u;
               dz = Math.cos(flailAng * 0.85) * 0.18 * u;
               yawSpinDeg = Math.sin(sec * 5.2) * 34.0 * u;
               pitchDeg = Math.sin(sec * 9.0) * 12.0 * u;
               state.walkAnimationSpeed = 1.65F;
               state.walkAnimationPos = this.initialStride + (float)(sec * 16.0);
               state.yRot = (float)(Math.sin(sec * 11.5) * 52.0);
               state.xRot = (float)(-18.0 + Math.cos(sec * 10.0) * 22.0);
            } else if (t < 0.62) {
               // Drop to knees & collapse forward onto scorched earth
               double u = ShahedTiming.smooth(0.30, 0.62, t);
               double shake = (1.0 - u * 0.6) * 0.03;
               dx = Math.sin(sec * 38.0) * shake;
               dz = Math.cos(sec * 33.0) * shake;
               dy = -this.height * 0.34 * u;
               pitchDeg = 86.0 * u;
               state.walkAnimationSpeed = (float)(1.35 * (1.0 - u));
               state.walkAnimationPos = this.initialStride + (float)(sec * 12.0);
               state.xRot = (float)(20.0 * u);
            } else {
               // Charred collapse crumbling into glowing embers & ash
               double u = ShahedTiming.smooth(0.62, 0.94, t);
               dy = -this.height * 0.34 - this.height * 0.10 * u;
               pitchDeg = 86.0;
               double s = 1.0 - u;
               scaleX = s * 0.94;
               scaleY = s * 0.56;
               scaleZ = s * 0.94;
            }
         }
         case FREEZE -> {
            // Preserve exact frozen stance cleanly until monolith shatters
            scaleX = scaleY = scaleZ = t < 0.38 ? 1.0 : 0.0;
         }
         case BALLOON -> {
            double inflate = ShahedTiming.smooth(0.0, 0.12, t);
            double shrink = 1.0 - ShahedTiming.smooth(0.04, 0.13, t);
            dy = 0.25 * inflate;
            scaleX = scaleZ = shrink * (1.0 + 0.35 * inflate);
            scaleY = shrink * (1.0 - 0.18 * inflate);
         }
         case SINGULARITY -> {
            // Victim turns away from the black hole and desperately tries to escape!
            if (t >= 0.72) {
               return;
            }
            double escapeYaw = this.viewYaw + Math.PI * 0.5;
            double ex = Math.sin(escapeYaw);
            double ez = Math.cos(escapeYaw);
            rotAxisYaw = escapeYaw;
            Vec3 off = singularityVictimOffset(t, this.viewYaw, this.height);
            dx = off.x;
            dy = off.y;
            dz = off.z;
            state.bodyRot = (float)(-Math.toDegrees(escapeYaw));

            if (t < 0.36) {
               // Desperate full sprint away from the singularity, glancing back in panic!
               double u = ShahedTiming.smooth(0.04, 0.36, t);
               state.walkAnimationSpeed = 1.9F;
               state.walkAnimationPos = this.initialStride + (float)(sec * 18.0);
               state.yRot = (float)(-Math.sin(sec * 5.0) * 28.0 - 45.0 * u); // glance over shoulder!
               state.xRot = -8.0F;
               pitchDeg = 22.0 * u; // leaning forward in sprint
            } else if (t < 0.50) {
               // Gravity surges: feet lose traction & slide backward while legs still pump furiously!
               double u = ShahedTiming.smooth(0.36, 0.50, t);
               state.walkAnimationSpeed = 2.2F;
               state.walkAnimationPos = this.initialStride + (float)(sec * 22.0);
               state.yRot = (float)(-70.0 + Math.sin(sec * 12.0) * 20.0);
               pitchDeg = 22.0 - 52.0 * u; // pulled backward feet-first/back-first toward horizon!
               dy += 0.18 * u;
            } else {
               // Ripped off ground into tightening relativistic spiral & spaghettified!
               double u = Math.min(1.0, (t - 0.50) / 0.22);
               state.walkAnimationSpeed = 2.4F;
               state.walkAnimationPos = this.initialStride + (float)(sec * 28.0);
               double toCoreYaw = Math.atan2(-dx, -dz);
               rotAxisYaw = toCoreYaw;
               state.bodyRot = (float)(-Math.toDegrees(toCoreYaw));
               pitchDeg = -85.0 * Math.min(1.0, u * 1.4); // body pitched straight into event horizon
               rollDeg = u * u * 540.0;
               double thin = 1.0 - ShahedTiming.smooth(0.08, 0.96, u);
               scaleX = scaleZ = thin;
               scaleY = (1.0 + 2.15 * Math.sin(Math.PI * Math.min(1.0, u * 1.08))) * (1.0 - ShahedTiming.smooth(0.56, 0.98, u));
            }
         }
         case PIANO -> {
            if (t >= 0.28) {
               double fade = 1.0 - ShahedTiming.smooth(0.76, 1.0, t);
               scaleX = scaleZ = 1.72 * fade;
               scaleY = 0.07 * fade;
            } else {
               // Looks up in terror & stumbles slightly back trying to dodge!
               double u = t / 0.28;
               double back = 0.28 * u;
               dx = -Math.sin(this.yaw) * back;
               dz = -Math.cos(this.yaw) * back;
               state.xRot = -65.0F * (float)ShahedTiming.smooth(0.0, 0.14, t);
               state.walkAnimationSpeed = 1.1F * (float)u;
               state.walkAnimationPos = this.initialStride + (float)(sec * 10.0);
               pitchDeg = -14.0 * u;
            }
         }
         case METEOR -> {
            if (t < 0.38) {
               // Look up at falling asteroid & stumble back
               double u = t / 0.38;
               dx = -Math.sin(this.yaw) * 0.32 * u;
               dz = -Math.cos(this.yaw) * 0.32 * u;
               state.xRot = -60.0F;
               state.walkAnimationSpeed = 1.15F;
               state.walkAnimationPos = this.initialStride + (float)(sec * 10.5);
               pitchDeg = -12.0 * u;
            } else {
               double blast = ShahedTiming.smooth(0.38, 0.56, t);
               dy = -this.height * 0.35 * blast;
               pitchDeg = 72.0 * blast;
               scaleX = scaleZ = 1.0 - blast;
               scaleY = (1.0 - 0.55 * blast) * (1.0 - blast);
            }
         }
         case TORNADO -> {
            if (t < 0.20) {
               // Brace & struggle against furious wind before getting lifted
               double u = t / 0.20;
               state.walkAnimationSpeed = 1.5F;
               state.walkAnimationPos = this.initialStride + (float)(sec * 14.0);
               pitchDeg = 20.0 * u;
               dx = Math.sin(sec * 24.0) * 0.04 * u;
               dz = Math.cos(sec * 20.0) * 0.04 * u;
            } else {
               double u = Math.min(1.0, (t - 0.20) / 0.65);
               double lift = ShahedTiming.smooth(0.0, 0.90, u);
               dy = 4.6 * lift;
               double orbitR = (0.35 + 0.85 * lift) * (1.0 - ShahedTiming.smooth(0.68, 1.0, u));
               double orbitAng = sec * 11.5 + this.yaw;
               dx = Math.cos(orbitAng) * orbitR;
               dz = Math.sin(orbitAng) * orbitR;
               yawSpinDeg = 1620.0 * u;
               pitchDeg = 22.0 * Math.sin(u * Math.PI);
               rollDeg = Math.cos(sec * 9.0) * 16.0 * lift;
               state.walkAnimationSpeed = 2.0F;
               state.walkAnimationPos = this.initialStride + (float)(sec * 20.0);
               double s = 1.0 - ShahedTiming.smooth(0.60, 0.95, u);
               scaleX = scaleY = scaleZ = s;
            }
         }
         case SAKURA -> {
            double fade = 1.0 - ShahedTiming.smooth(0.015, 0.12, t);
            dy = 0.75 * ShahedTiming.smooth(0.0, 0.12, t);
            yawSpinDeg = 95.0 * t;
            scaleX = scaleY = scaleZ = fade;
         }
         case SLASH -> {
            if (t < 0.36) {
               double tremor = t > 0.08 ? Math.sin(sec * 110.0) * 0.025 : 0.0;
               dx = tremor;
            } else {
               double cutFade = 1.0 - ShahedTiming.smooth(0.42, 0.78, t);
               dx = Math.cos(this.yaw) * 0.34 * ShahedTiming.smooth(0.36, 0.65, t);
               dy = -0.28 * ShahedTiming.smooth(0.36, 0.78, t);
               pitchDeg = -32.0 * ShahedTiming.smooth(0.36, 0.78, t);
               scaleX = scaleY = scaleZ = cutFade;
            }
         }
         case SHATTER -> {
            scaleX = scaleY = scaleZ = t < 0.22 ? 1.0 : 0.0;
         }
         case GRAVE -> {
            // Slump & sink into the rising cracked burial earth
            if (t >= 0.20) {
               return;
            }
            double u = ShahedTiming.smooth(0.0, 0.19, t);
            dy = -this.height * 0.85 * u;
            pitchDeg = 28.0 * u;
            scaleX = scaleZ = 1.0 - u * 0.28;
            scaleY = 1.0 - u * 0.45;
         }
         case TRAIN -> {
            // Track crosses along trackYaw = viewYaw -> direction (cos(viewYaw), 0, -sin(viewYaw))
            double txDir = Math.cos(this.viewYaw);
            double tzDir = -Math.sin(this.viewYaw);
            rotAxisYaw = this.viewYaw + Math.PI * 0.5;
            state.bodyRot = (float)(-Math.toDegrees(rotAxisYaw));

            if (t < 0.24) {
               // Stumble & fall flat across the rails!
               double fall = ShahedTiming.smooth(0.04, 0.24, t);
               state.walkAnimationSpeed = (float)(0.95 * (1.0 - fall * 0.7));
               state.walkAnimationPos = this.initialStride + (float)(sec * 9.0);
               state.yRot = -55.0F; // glance toward oncoming train
               pitchDeg = 90.0 * fall;
               dy = -this.height * 0.38 * fall;
            } else if (t < TrainScene.IMPACT_T) {
               // Lying flat on the rails wriggling in panic watching headlights rush in
               pitchDeg = 90.0;
               dy = -this.height * 0.38 + Math.abs(Math.sin(sec * 24.0)) * 0.04;
               state.yRot = -72.0F + (float)(Math.sin(sec * 18.0) * 14.0);
               state.walkAnimationSpeed = 0.65F;
               state.walkAnimationPos = this.initialStride + (float)(sec * 12.0);
            } else {
               // Struck by locomotive! Violently launched & tumbling down the tracks
               double u = Math.min(1.0, (t - TrainScene.IMPACT_T) / 0.24);
               double launch = u * 11.5;
               dx = txDir * launch;
               dz = tzDir * launch;
               dy = Math.sin(u * Math.PI) * 1.45 - 0.12 * u;
               pitchDeg = 90.0 + u * 540.0;
               rollDeg = u * 420.0;
               double fade = 1.0 - ShahedTiming.smooth(0.55, 1.0, u);
               scaleX = scaleY = scaleZ = fade;
            }
         }
         case TOILET -> {
            // Sprint perpendicular to viewer toward toilet placed 2.1m ahead along runYaw
            double runYaw = this.viewYaw + Math.PI * 0.5;
            double rx = Math.sin(runYaw);
            double rz = Math.cos(runYaw);
            rotAxisYaw = runYaw;
            state.bodyRot = (float)(-Math.toDegrees(runYaw));

            if (t < 0.26) {
               // Frantic sprint toward the toilet!
               double u = t / 0.26;
               double dist = 1.45 * u;
               dx = rx * dist;
               dz = rz * dist;
               dy = Math.abs(Math.sin(sec * 16.0)) * 0.08;
               pitchDeg = 16.0;
               state.walkAnimationSpeed = 1.75F;
               state.walkAnimationPos = this.initialStride + (float)(sec * 19.0);
            } else if (t < ToiletScene.PLUNGE_T) {
               // Trip & dive head-first in a parabolic arc straight into the bowl!
               double u = (t - 0.26) / (ToiletScene.PLUNGE_T - 0.26);
               double dist = 1.45 + (ToiletScene.DIST_AHEAD - 1.45) * u;
               dx = rx * dist;
               dz = rz * dist;
               dy = Math.sin(u * Math.PI) * 0.85 + 0.55 * u;
               pitchDeg = 16.0 + 150.0 * u; // whip head-first upside-down!
               state.walkAnimationSpeed = 2.1F;
               state.walkAnimationPos = this.initialStride + (float)(sec * 24.0);
            } else if (t < ToiletScene.FLUSH_START_T) {
               // Stuck upside-down kicking legs in the bowl!
               dx = rx * ToiletScene.DIST_AHEAD;
               dz = rz * ToiletScene.DIST_AHEAD;
               dy = 0.55 + Math.sin(sec * 36.0) * 0.04;
               pitchDeg = 166.0;
               state.walkAnimationSpeed = 2.2F;
               state.walkAnimationPos = this.initialStride + (float)(sec * 28.0);
            } else if (t < ToiletScene.FLUSH_END_T) {
               // Flushed down the spinning drain!
               double u = (t - ToiletScene.FLUSH_START_T) / (ToiletScene.FLUSH_END_T - ToiletScene.FLUSH_START_T);
               dx = rx * ToiletScene.DIST_AHEAD;
               dz = rz * ToiletScene.DIST_AHEAD;
               dy = 0.55 - 0.65 * u;
               pitchDeg = 166.0;
               yawSpinDeg = 1800.0 * u * u;
               double shrink = 1.0 - ShahedTiming.smooth(0.15, 0.96, u);
               scaleX = scaleZ = shrink * (1.0 - 0.25 * u);
               scaleY = shrink;
               state.walkAnimationSpeed = 2.4F;
               state.walkAnimationPos = this.initialStride + (float)(sec * 30.0);
            } else {
               return;
            }
         }
         case BLOOD_NOVA -> {
            double u = ShahedTiming.smooth(0.0, 0.36, t);
            dy = Math.sin(u * Math.PI) * 0.55 - 0.15 * u;
            pitchDeg = 28.0 * u;
            scaleX = scaleY = scaleZ = 1.0 - ShahedTiming.smooth(0.28, 0.72, t);
         }
         case DIVINE_WRATH, ORBITAL_STRIKE -> {
            double impactAt = mode == KillEffectMode.DIVINE_WRATH ? 0.26 : 0.28;
            if (t < impactAt) {
               double p = t / impactAt;
               dy = p * 0.45;
               yawSpinDeg = p * 90.0;
            } else {
               double u = Math.min(1.0, (t - impactAt) / 0.25);
               scaleX = scaleY = scaleZ = 1.0 - u;
               dy = 0.45 * (1.0 - u);
            }
         }
         case COFFIN -> {
            double fade = 1.0 - ShahedTiming.smooth(0.05, 0.25, t);
            dy = 0.45 * ShahedTiming.smooth(0.0, 0.20, t);
            pitchDeg = 75.0 * ShahedTiming.smooth(0.0, 0.20, t);
            scaleX = scaleY = scaleZ = fade;
         }
         case END_PORTAL -> {
            double drag = ShahedTiming.smooth(0.20, 0.80, t);
            dy = 0.25 * Math.sin(drag * Math.PI * 0.5) - drag * 1.45;
            yawSpinDeg = drag * 320.0;
            pitchDeg = drag * 22.0;
            scaleX = scaleY = scaleZ = 1.0 - ShahedTiming.smooth(0.62, 0.86, t);
         }
         case UFO -> {
            if (t < 0.20) {
               dy = 0.0;
            } else if (t < 0.78) {
               double bt = (t - 0.20) / 0.58;
               dy = bt * 3.85;
               yawSpinDeg = bt * 480.0;
               double sh = 1.0 - ShahedTiming.smooth(0.72, 1.0, bt);
               scaleX = scaleY = scaleZ = sh;
            } else {
               return;
            }
         }
         case ANVIL_DROP -> {
            double impactAt = 0.30;
            if (t >= impactAt) {
               double u = Math.min(1.0, (t - impactAt) / 0.14);
               scaleY = Math.max(0.14, 1.0 - 0.86 * u);
               scaleX = scaleZ = 1.0 + 0.32 * u;
               double fade = 1.0 - ShahedTiming.smooth(0.68, 0.96, t);
               scaleX *= fade; scaleZ *= fade; scaleY *= fade;
            }
         }
         case DARK_GRASP -> {
            double rise = ShahedTiming.smooth(0.10, 0.36, t);
            double pull = ShahedTiming.smooth(0.52, 0.80, t);
            double clamp = ShahedTiming.smooth(0.32, 0.50, t);
            dy = rise * 0.48 - pull * 1.75;
            scaleX = scaleZ = 1.0 - clamp * 0.16;
            double fade = 1.0 - ShahedTiming.smooth(0.66, 0.84, t);
            scaleX *= fade; scaleY *= fade; scaleZ *= fade;
         }
         case DRAGON_SWOOP -> {
            double u = ShahedTiming.smooth(0.32, 0.78, t);
            double ex = Math.sin(this.viewYaw);
            double ez = Math.cos(this.viewYaw);
            dx = -ex * u * 3.2;
            dz = -ez * u * 3.2;
            dy = Math.sin(u * Math.PI) * 1.65;
            pitchDeg = u * 240.0;
            scaleX = scaleY = scaleZ = 1.0 - ShahedTiming.smooth(0.45, 0.95, t);
         }
         default -> {
         }
      }

      if (scaleX <= 0.001 || scaleY <= 0.001 || scaleZ <= 0.001) {
         return;
      }
      double pivotY = this.height * 0.5;
      PoseStack matrices = ctx.poseStack();
      matrices.pushPose();
      try {
         matrices.translate(
            this.origin.x - camera.x + dx,
            this.origin.y - camera.y + dy + pivotY,
            this.origin.z - camera.z + dz
         );
         Quaternionf q = new Quaternionf()
            .rotationY((float)(Math.toRadians(yawSpinDeg) - rotAxisYaw))
            .rotateX((float)Math.toRadians(pitchDeg))
            .rotateZ((float)Math.toRadians(rollDeg))
            .rotateY((float)rotAxisYaw);
         matrices.rotateAround(q, 0.0F, 0.0F, 0.0F);
         matrices.scale((float)scaleX, (float)scaleY, (float)scaleZ);
         matrices.translate(0.0, -pivotY, 0.0);
         ctx.submitEntity(this.snapshot);
      } finally {
         matrices.popPose();
      }
   }
}
