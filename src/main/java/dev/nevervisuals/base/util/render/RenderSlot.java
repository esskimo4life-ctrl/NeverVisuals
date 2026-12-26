package dev.nevervisuals.base.util.render;

import lombok.Generated;
import net.minecraft.world.entity.LivingEntity;
import dev.nevervisuals.api.system.animation.Animation;
import dev.nevervisuals.api.system.animation.Direction;
import dev.nevervisuals.api.system.animation.implement.DecelerateAnimation;

public class RenderSlot {
   private LivingEntity entity;
   private final Animation animation;
   private long lastActiveTime;
   private long deathTimestamp;

   public RenderSlot(LivingEntity entity, int animationMs) {
      this.entity = entity;
      this.animation = new DecelerateAnimation().setMs(animationMs).setValue(1.0);
   }

   public void setDirection(Direction direction) {
      this.animation.setDirection(direction);
   }

   public float getAnimationDelta() {
      return this.animation.getOutput().floatValue();
   }

   public boolean isFinishedBackwards() {
      return this.animation.isFinished(Direction.BACKWARDS);
   }

   public boolean isActive() {
      return this.animation.isDirection(Direction.FORWARDS);
   }

   @Generated
   public LivingEntity getEntity() {
      return this.entity;
   }

   @Generated
   public Animation getAnimation() {
      return this.animation;
   }

   @Generated
   public long getLastActiveTime() {
      return this.lastActiveTime;
   }

   @Generated
   public long getDeathTimestamp() {
      return this.deathTimestamp;
   }

   @Generated
   public void setEntity(LivingEntity entity) {
      this.entity = entity;
   }

   @Generated
   public void setLastActiveTime(long lastActiveTime) {
      this.lastActiveTime = lastActiveTime;
   }

   @Generated
   public void setDeathTimestamp(long deathTimestamp) {
      this.deathTimestamp = deathTimestamp;
   }
}
