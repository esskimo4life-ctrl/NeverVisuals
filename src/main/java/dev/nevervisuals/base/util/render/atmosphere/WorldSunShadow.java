package dev.nevervisuals.base.util.render.atmosphere;

import dev.nevervisuals.base.util.render.compat.GlStateSync;
import java.lang.ref.WeakReference;
import java.nio.FloatBuffer;
import java.util.Arrays;
import java.util.function.Predicate;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;

/**
 * Local light-space GL_R32F depth map for the east/west sun (GLES 3.2 compatible).
 */
final class WorldSunShadow implements AutoCloseable {
   static final int SIZE = 64;
   static final int HEIGHT = 48;
   static final int SAMPLES = 4;
   static final int ROWS = (HEIGHT + SIZE / 2) * SAMPLES;
   private static final int CHUNKS = SIZE / 16;
   private static final int REFRESH_TICKS = 10;
   private static final Predicate<BlockState> CASTER = state ->
      state.isSolidRender() || (!state.isAir() && state.is(BlockTags.LEAVES));

   private final float[] depth = new float[SIZE * ROWS];
   private final FloatBuffer upload = BufferUtils.createFloatBuffer(SIZE * ROWS);
   private WeakReference<ClientLevel> world = new WeakReference<>(null);
   private Region current;
   private Region pending;
   private int nextChunk;
   private int texture;
   private long lastUpdate;

   int texture() {
      return this.texture;
   }

   record Region(int x, int y, int z, int direction, float slope, float phase) {
   }

   Region update(ClientLevel level, BlockPos camera, float[] sun) {
      if (Math.abs(sun[2]) > 0.0001F || Math.abs(sun[0]) < 0.001F) {
         return null;
      }
      float slope = sun[1] / Math.abs(sun[0]);
      if (!(slope > 0.0F && slope < 0.5F)) {
         return null;
      }
      if (this.world.get() != level) {
         this.world = new WeakReference<>(level);
         this.current = null;
         this.pending = null;
      }

      int x = (camera.getX() & ~15) - SIZE / 2;
      int y = (camera.getY() & ~15) - 16;
      int z = (camera.getZ() & ~15) - SIZE / 2;
      int direction = sun[0] > 0.0F ? 1 : -1;
      long tick = level.getGameTime();
      if (this.pending == null
         && (this.current == null
            || this.current.x != x
            || this.current.y != y
            || this.current.z != z
            || this.current.direction != direction
            || this.current.slope != slope
            || tick < this.lastUpdate
            || tick - this.lastUpdate >= REFRESH_TICKS)) {
         double rowOffset = (double)slope * (direction > 0 ? x + SIZE : -x) * SAMPLES;
         float phase = (float)((Math.floor(rowOffset) - rowOffset) / SAMPLES);
         this.pending = new Region(x, y, z, direction, slope, phase);
         Arrays.fill(this.depth, 1.0F);
         this.nextChunk = 0;
      }

      if (this.pending != null) {
         if (this.pending.direction != direction
            || this.pending.slope != slope
            || Math.abs(this.pending.x - x) >= SIZE / 2
            || Math.abs(this.pending.y - y) >= HEIGHT / 2
            || Math.abs(this.pending.z - z) >= SIZE / 2) {
            this.pending = null;
         } else {
            this.readChunk(level, this.nextChunk % CHUNKS, this.nextChunk / CHUNKS);
            if (++this.nextChunk == CHUNKS * CHUNKS) {
               this.upload();
               this.current = this.pending;
               this.pending = null;
               this.lastUpdate = tick;
            }
         }
      }

      if (this.current == null || this.current.direction != direction || this.current.slope != slope) {
         return null;
      }
      return this.current;
   }

   private void readChunk(ClientLevel level, int cx, int cz) {
      LevelChunk chunk = level.getChunkSource().getChunk((this.pending.x >> 4) + cx, (this.pending.z >> 4) + cz, ChunkStatus.FULL, false);
      if (chunk == null) {
         return;
      }
      int low = Math.max(chunk.getMinY(), this.pending.y);
      int high = Math.min(chunk.getMaxY() + 1, this.pending.y + HEIGHT);
      for (int baseY = low; baseY < high; baseY += 16) {
         LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(baseY));
         if (section.hasOnlyAir() || !section.maybeHas(CASTER)) {
            continue;
         }
         for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
               int start = -1;
               for (int x = 0; x <= 16; x++) {
                  if (x < 16 && CASTER.test(section.getBlockState(x, y, z))) {
                     if (start < 0) {
                        start = x;
                     }
                  } else if (start >= 0) {
                     int from = cx * 16 + start;
                     int to = cx * 16 + x;
                     if (this.pending.direction < 0) {
                        int oldFrom = from;
                        from = SIZE - to;
                        to = SIZE - oldFrom;
                     }
                     this.cast(from, to, baseY + y - this.pending.y, cz * 16 + z);
                     start = -1;
                  }
               }
            }
         }
      }
   }

   private void cast(int from, int to, int y, int z) {
      float slope = this.pending.slope;
      float bottom = y + slope * (SIZE - to) + this.pending.phase;
      float top = y + 1 + slope * (SIZE - from) + this.pending.phase;
      int first = Math.max(0, (int)Math.ceil(bottom * SAMPLES - 0.5F));
      int end = Math.min(ROWS, (int)Math.ceil(top * SAMPLES - 0.5F));
      for (int v = first; v < end; v++) {
         float projectedY = (v + 0.5F) / SAMPLES - this.pending.phase;
         float nearest = Math.min(to, SIZE + (y + 1 - projectedY) / slope);
         int index = v * SIZE + z;
         this.depth[index] = Math.min(this.depth[index], 1.0F - nearest / SIZE);
      }
   }

   private void upload() {
      this.upload.clear();
      this.upload.put(this.depth).flip();
      int boundTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
      int unpackBuffer = GL11.glGetInteger(0x88EF);
      int rowLength = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
      int skipRows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
      int skipPixels = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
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
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_R32F, SIZE, ROWS, 0, GL11.GL_RED, GL11.GL_FLOAT, this.upload);
         } else {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, this.texture);
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, SIZE, ROWS, GL11.GL_RED, GL11.GL_FLOAT, this.upload);
         }
      } finally {
         GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, rowLength);
         GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, skipRows);
         GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, skipPixels);
         GL15.glBindBuffer(0x88EC, unpackBuffer);
         GL11.glBindTexture(GL11.GL_TEXTURE_2D, boundTexture);
         GlStateSync.invalidateTextureCache();
      }
   }

   @Override
   public void close() {
      if (this.texture != 0) {
         GL11.glDeleteTextures(this.texture);
      }
      this.texture = 0;
      this.world.clear();
      this.current = null;
      this.pending = null;
   }
}
