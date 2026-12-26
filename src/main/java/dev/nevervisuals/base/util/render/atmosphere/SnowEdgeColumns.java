package dev.nevervisuals.base.util.render.atmosphere;

import dev.nevervisuals.base.util.render.compat.GlStateSync;
import java.lang.ref.WeakReference;
import java.nio.FloatBuffer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;

/**
 * Small world-aligned GL_R32F map of snow-bearing roof surfaces for rim accumulation.
 */
final class SnowEdgeColumns implements AutoCloseable {
   static final int SIZE = 64;
   private static final float NO_SURFACE = -4096.0F;
   private final FloatBuffer pixels = BufferUtils.createFloatBuffer(SIZE * SIZE);
   private final BlockPos.MutableBlockPos block = new BlockPos.MutableBlockPos();
   private WeakReference<ClientLevel> lastWorld = new WeakReference<>(null);
   private long lastTick;
   private int x;
   private int z;
   private int texture;

   int texture() {
      return this.texture;
   }

   int x() {
      return this.x;
   }

   int z() {
      return this.z;
   }

   void update(ClientLevel world, BlockPos camera) {
      int originX = (camera.getX() & ~15) - SIZE / 2;
      int originZ = (camera.getZ() & ~15) - SIZE / 2;
      long tick = world.getGameTime();
      if (this.texture != 0
         && this.lastWorld.get() == world
         && originX == this.x
         && originZ == this.z
         && tick >= this.lastTick
         && tick - this.lastTick < 6L) {
         return;
      }
      this.pixels.clear();
      for (int dz = 0; dz < SIZE; dz += 16) {
         for (int dx = 0; dx < SIZE; dx += 16) {
            LevelChunk chunk = world.getChunkSource().getChunk((originX + dx) >> 4, (originZ + dz) >> 4, ChunkStatus.FULL, false);
            for (int lz = 0; lz < 16; lz++) {
               for (int lx = 0; lx < 16; lx++) {
                  float y = NO_SURFACE;
                  if (chunk != null) {
                     int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, lx, lz);
                     this.block.set(originX + dx + lx, top, originZ + dz + lz);
                     BlockState state = chunk.getBlockState(this.block);
                     if (state.isAir() && top > chunk.getMinY()) {
                        top -= 1;
                        this.block.set(originX + dx + lx, top, originZ + dz + lz);
                        state = chunk.getBlockState(this.block);
                     }
                     if (state.getFluidState().isEmpty()) {
                        if (state.isSolidRender()) {
                           y = top + 1.0F;
                        } else {
                           VoxelShape shape = state.getCollisionShape(world, this.block);
                           if (!shape.isEmpty()) {
                              y = top + (float)shape.max(Direction.Axis.Y);
                           }
                        }
                     }
                  }
                  this.pixels.put((dz + lz) * SIZE + dx + lx, y);
               }
            }
         }
      }
      this.upload();
      if (this.lastWorld.get() != world) {
         this.lastWorld = new WeakReference<>(world);
      }
      this.x = originX;
      this.z = originZ;
      this.lastTick = tick;
   }

   private void upload() {
      int oldTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
      int unpack = GL11.glGetInteger(0x88EF);
      int row = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
      int rows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
      int columns = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
      GL15.glBindBuffer(0x88EC, 0);
      GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
      GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
      GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
      try {
         if (this.texture == 0) {
            this.texture = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, this.texture);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_R32F, SIZE, SIZE, 0, GL11.GL_RED, GL11.GL_FLOAT, this.pixels);
         } else {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, this.texture);
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, SIZE, SIZE, GL11.GL_RED, GL11.GL_FLOAT, this.pixels);
         }
      } finally {
         GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, row);
         GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, rows);
         GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, columns);
         GL15.glBindBuffer(0x88EC, unpack);
         GL11.glBindTexture(GL11.GL_TEXTURE_2D, oldTexture);
         GlStateSync.invalidateTextureCache();
      }
   }

   @Override
   public void close() {
      if (this.texture != 0) {
         GL11.glDeleteTextures(this.texture);
      }
      this.texture = 0;
      this.lastWorld.clear();
   }
}
