package dev.nevervisuals.base.util.render.atmosphere;

import java.util.Arrays;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Samples live heightmaps so roofs and newly placed blocks stop precipitation.
 */
final class WeatherSurface {
   private static final int CHUNKS = 8;
   private final LevelChunk[] chunks = new LevelChunk[CHUNKS * CHUNKS];
   private ClientLevel world;
   private int minX;
   private int minZ;
   private long lastTick;

   void update(ClientLevel level, BlockPos camera) {
      int x = (camera.getX() >> 4) - CHUNKS / 2;
      int z = (camera.getZ() >> 4) - CHUNKS / 2;
      long tick = level.getGameTime();
      if (this.world == level && x == this.minX && z == this.minZ && this.lastTick == tick) {
         return;
      }
      for (int dz = 0; dz < CHUNKS; dz++) {
         for (int dx = 0; dx < CHUNKS; dx++) {
            this.chunks[dz * CHUNKS + dx] = level.getChunkSource().getChunk(x + dx, z + dz, ChunkStatus.FULL, false);
         }
      }
      this.minX = x;
      this.minZ = z;
      this.world = level;
      this.lastTick = tick;
   }

   int top(double x, double z) {
      int bx = Mth.floor(x);
      int bz = Mth.floor(z);
      int cx = (bx >> 4) - this.minX;
      int cz = (bz >> 4) - this.minZ;
      if (cx < 0 || cx >= CHUNKS || cz < 0 || cz >= CHUNKS) {
         return Integer.MAX_VALUE;
      }
      LevelChunk chunk = this.chunks[cz * CHUNKS + cx];
      return chunk == null ? Integer.MAX_VALUE : chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, bx & 15, bz & 15) + 1;
   }

   void clear() {
      this.world = null;
      Arrays.fill(this.chunks, null);
   }
}
