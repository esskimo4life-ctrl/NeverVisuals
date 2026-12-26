package dev.nevervisuals.implement.features.modules.effects.killeffects;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class ShahedDebrisTerrain implements ShahedDebris.Terrain {
   private final Vec3 origin;
   private final Function<BlockPos, List<AABB>> readBoxes;
   private final int minY;
   private final int maxY;
   private final Map<Long, List<AABB>> shapes = new HashMap<>();

   ShahedDebrisTerrain(ClientLevel world, Vec3 origin) {
      this(origin, world.getMinY(), world.getMaxY(), pos -> world.getBlockState(pos).getCollisionShape(world, pos).toAabbs());
   }

   ShahedDebrisTerrain(Vec3 origin, Function<BlockPos, List<AABB>> readBoxes) {
      this(origin, Integer.MIN_VALUE, Integer.MAX_VALUE, readBoxes);
   }

   ShahedDebrisTerrain(Vec3 origin, int minY, int maxY, Function<BlockPos, List<AABB>> readBoxes) {
      this.origin = origin;
      this.minY = minY;
      this.maxY = maxY;
      this.readBoxes = readBoxes;
   }

   @Override
   public double floor(double x, double z, double prevTop, double curBottom) {
      if (prevTop <= curBottom) {
         return Double.NEGATIVE_INFINITY;
      }
      double wx = x + this.origin.x;
      double wz = z + this.origin.z;
      int bx = Mth.floor(wx);
      int bz = Mth.floor(wz);
      double fx = wx - bx;
      double fz = wz - bz;
      double top = prevTop + this.origin.y;
      double bottom = curBottom + this.origin.y;
      double best = Double.NEGATIVE_INFINITY;
      int yLow = Math.max(this.minY, Mth.floor(bottom) - 1);
      int yHigh = Math.min(this.maxY, Mth.floor(top));
      for (int by = yHigh; by >= yLow; by--) {
         long key = BlockPos.asLong(bx, by, bz);
         List<AABB> boxes = this.shapes.get(key);
         if (boxes == null) {
            boxes = this.readBoxes.apply(new BlockPos(bx, by, bz));
            this.shapes.put(key, boxes);
         }
         for (AABB box : boxes) {
            double boxTop = by + box.maxY;
            if (boxTop >= bottom && boxTop <= top && boxTop > best && fx >= box.minX && fx <= box.maxX && fz >= box.minZ && fz <= box.maxZ) {
               best = boxTop;
            }
         }
      }
      return best - this.origin.y;
   }
}
