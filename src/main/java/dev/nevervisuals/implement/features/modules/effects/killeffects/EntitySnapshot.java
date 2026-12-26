package dev.nevervisuals.implement.features.modules.effects.killeffects;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;

public record EntitySnapshot(LivingEntityRenderState state) {
   public static EntitySnapshot capture(EntityRenderDispatcher dispatcher, LivingEntity entity) {
      if (dispatcher == null || entity == null) {
         return null;
      }
      EntityRenderState raw = dispatcher.extractEntity(entity, 1.0F);
      if (!(raw instanceof LivingEntityRenderState living)) {
         return null;
      }
      living.shadowRadius = 0.0F;
      living.shadowPieces.clear();
      living.leashStates = null;
      living.isInvisible = false;
      living.isInvisibleToPlayer = false;
      living.outlineColor = 0;
      if (living.lightCoords == 0) {
         living.lightCoords = 0x00F000F0;
      }
      return new EntitySnapshot(living);
   }
}
