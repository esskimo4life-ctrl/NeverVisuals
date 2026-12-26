package dev.nevervisuals.implement.features.modules.effects.killeffects;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

record ShahedSurface(Vec3 origin, BlockPos block) {
   private static final double SEARCH_DEPTH = 12.0;

   static ShahedSurface find(ClientLevel world, Entity entity, Vec3 pos, boolean exact) {
      Vec3 start = exact ? pos.add(0.0, 0.02, 0.0) : pos;
      Vec3 end = pos.subtract(0.0, exact ? 0.1 : SEARCH_DEPTH, 0.0);
      BlockHitResult hit = world.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
      if (hit.getType() != HitResult.Type.BLOCK) {
         return new ShahedSurface(pos, null);
      }
      Vec3 surfaceOrigin = exact ? pos : new Vec3(pos.x, hit.getLocation().y, pos.z);
      return new ShahedSurface(surfaceOrigin, hit.getBlockPos());
   }
}
