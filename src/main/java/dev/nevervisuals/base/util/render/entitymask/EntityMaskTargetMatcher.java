package dev.nevervisuals.base.util.render.entitymask;

import java.util.List;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;

public final class EntityMaskTargetMatcher {
   private EntityMaskTargetMatcher() {
   }


   public static Entity matchingTarget(EntityRenderState state, List<Entity> targets) {
      if (state instanceof AvatarRenderState avatarState) {
         for (Entity entity : targets) {
            if (entity.getId() == avatarState.id) {
               return entity;
            }
         }
      }

      Entity best = null;
      double bestDistanceSq = Double.MAX_VALUE;
      for (Entity entity : targets) {
         if (entity.getType() == state.entityType) {
            double dx = entity.getX() - state.x;
            double dy = entity.getY() - state.y;
            double dz = entity.getZ() - state.z;
            double distanceSq = dx * dx + dy * dy + dz * dz;
            if (distanceSq < bestDistanceSq) {
               best = entity;
               bestDistanceSq = distanceSq;
            }
         }
      }
      return bestDistanceSq <= 9.0 ? best : null;
   }
}
