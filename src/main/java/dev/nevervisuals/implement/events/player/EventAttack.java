package dev.nevervisuals.implement.events.player;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

@Deprecated
public class EventAttack extends dev.nevervisuals.api.event.events.player.EventAttack {
   public EventAttack(Entity target, boolean pre, Vec3 hitPos) {
      super(target, pre, hitPos);
   }
}
