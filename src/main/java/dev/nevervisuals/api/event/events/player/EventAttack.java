package dev.nevervisuals.api.event.events.player;

import lombok.Generated;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import dev.nevervisuals.api.event.events.callables.EventCancellable;

public class EventAttack extends EventCancellable {
   private final Entity target;
   private final boolean pre;
   private final Vec3 hitPos;

   public EventAttack(Entity target, boolean pre, Vec3 hitPos) {
      this.target = target;
      this.pre = pre;
      this.hitPos = hitPos;
   }

   @Generated
   public Entity getTarget() {
      return this.target;
   }

   @Generated
   public boolean isPre() {
      return this.pre;
   }

   @Generated
   public Vec3 getHitPos() {
      return this.hitPos;
   }
}
