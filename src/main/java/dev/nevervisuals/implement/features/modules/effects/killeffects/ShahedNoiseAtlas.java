package dev.nevervisuals.implement.features.modules.effects.killeffects;

import java.nio.ByteBuffer;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

final class ShahedNoiseAtlas {
   static final int TILE = 64;
   static final int TILE_WITH_BORDER = 66;
   static final int COLUMNS = 8;
   static final int SIZE = 528;
   private static CompletableFuture<ByteBuffer> future;

   private ShahedNoiseAtlas() {
   }

   static synchronized CompletableFuture<ByteBuffer> data() {
      if (future == null) {
         future = CompletableFuture.supplyAsync(ShahedNoiseAtlas::generate);
      }
      return future;
   }

   private static ByteBuffer generate() {
      byte[] raw = Voxels.DATA;
      ByteBuffer buf = ByteBuffer.allocateDirect(SIZE * SIZE * 2);
      for (int z = 0; z < TILE; z++) {
         int ox = (z % COLUMNS) * TILE_WITH_BORDER;
         int oy = (z / COLUMNS) * TILE_WITH_BORDER;
         for (int ty = 0; ty < TILE_WITH_BORDER; ty++) {
            int sy = Math.floorMod(ty - 1, TILE);
            for (int tx = 0; tx < TILE_WITH_BORDER; tx++) {
               int sx = Math.floorMod(tx - 1, TILE);
               int dst = ((oy + ty) * SIZE + ox + tx) * 2;
               int src = ((z * TILE + sy) * TILE + sx) * 2;
               buf.put(dst, raw[src]);
               buf.put(dst + 1, raw[src + 1]);
            }
         }
      }
      buf.position(0);
      return buf;
   }

   static double sample(double x, double y, double z, int channel) {
      double fx = (x - Math.floor(x)) * TILE - 0.5;
      double fy = (y - Math.floor(y)) * TILE - 0.5;
      double fz = (z - Math.floor(z)) * TILE - 0.5;
      int ix = (int) Math.floor(fx);
      int iy = (int) Math.floor(fy);
      int iz = (int) Math.floor(fz);
      double tx = fx - ix;
      double ty = fy - iy;
      double tz = fz - iz;
      byte[] raw = Voxels.DATA;
      double sum = 0.0;
      for (int c = 0; c < 8; c++) {
         int ox = c & 1;
         int oy = (c >> 1) & 1;
         int oz = c >> 2;
         int idx = ((((iz + oz) & 63) * TILE + ((iy + oy) & 63)) * TILE + ((ix + ox) & 63)) * 2 + channel;
         double v = (raw[idx] & 255) / 255.0;
         sum += v * (ox == 0 ? 1.0 - tx : tx) * (oy == 0 ? 1.0 - ty : ty) * (oz == 0 ? 1.0 - tz : tz);
      }
      return sum;
   }

   static byte[] generateVolume() {
      Random rng = new Random(1337L);
      int total = TILE * TILE * TILE;
      float[] perlin = new float[total];
      float[] worley = new float[total];

      float amp = 0.5F;
      for (int grid : new int[]{4, 8, 16, 32}) {
         addPerlin(perlin, grid, amp, rng);
         amp *= 0.5F;
      }
      addWorley(worley, 4, 0.625F, rng);
      addWorley(worley, 8, 0.25F, rng);
      addWorley(worley, 16, 0.125F, rng);

      float min = Float.POSITIVE_INFINITY;
      float max = Float.NEGATIVE_INFINITY;
      for (float v : perlin) {
         if (v < min) {
            min = v;
         }
         if (v > max) {
            max = v;
         }
      }
      float invSpan = max > min ? 1.0F / (max - min) : 1.0F;
      byte[] out = new byte[total * 2];
      for (int i = 0; i < total; i++) {
         int p = Math.round(Math.clamp((perlin[i] - min) * invSpan, 0.0F, 1.0F) * 255.0F);
         int w = Math.round(Math.clamp(worley[i], 0.0F, 1.0F) * 255.0F);
         out[2 * i] = (byte) p;
         out[2 * i + 1] = (byte) w;
      }
      return out;
   }

   private static void addPerlin(float[] out, int grid, float amp, Random rng) {
      int cells = grid * grid * grid;
      float[] grads = new float[cells * 3];
      for (int i = 0; i < cells; i++) {
         float gx;
         float gy;
         float gz;
         float lenSq;
         do {
            gx = rng.nextFloat() * 2.0F - 1.0F;
            gy = rng.nextFloat() * 2.0F - 1.0F;
            gz = rng.nextFloat() * 2.0F - 1.0F;
            lenSq = gx * gx + gy * gy + gz * gz;
         } while (lenSq < 0.001F || lenSq > 1.0F);
         float inv = (float) (1.0 / Math.sqrt(lenSq));
         grads[3 * i] = gx * inv;
         grads[3 * i + 1] = gy * inv;
         grads[3 * i + 2] = gz * inv;
      }
      float step = (float) TILE / grid;
      for (int z = 0; z < TILE; z++) {
         float pz = z / step;
         int iz = (int) pz;
         float fz = pz - iz;
         float wz = fade(fz);
         for (int y = 0; y < TILE; y++) {
            float py = y / step;
            int iy = (int) py;
            float fy = py - iy;
            float wy = fade(fy);
            for (int x = 0; x < TILE; x++) {
               float px = x / step;
               int ix = (int) px;
               float fx = px - ix;
               float wx = fade(fx);
               float sum = 0.0F;
               for (int oz = 0; oz < 2; oz++) {
                  int gzIdx = (iz + oz) % grid;
                  float dz = oz == 0 ? 1.0F - wz : wz;
                  for (int oy = 0; oy < 2; oy++) {
                     int gyIdx = (iy + oy) % grid;
                     float dy = oy == 0 ? 1.0F - wy : wy;
                     for (int ox = 0; ox < 2; ox++) {
                        int gxIdx = (ix + ox) % grid;
                        int gBase = ((gzIdx * grid + gyIdx) * grid + gxIdx) * 3;
                        float dot = grads[gBase] * (fx - ox) + grads[gBase + 1] * (fy - oy) + grads[gBase + 2] * (fz - oz);
                        float dx = ox == 0 ? 1.0F - wx : wx;
                        sum += dot * dx * dy * dz;
                     }
                  }
               }
               out[(z * TILE + y) * TILE + x] += sum * amp;
            }
         }
      }
   }

   private static void addWorley(float[] out, int grid, float amp, Random rng) {
      int cells = grid * grid * grid;
      float[] pts = new float[cells * 3];
      for (int i = 0; i < cells * 3; i++) {
         pts[i] = rng.nextFloat();
      }
      float step = (float) TILE / grid;
      for (int z = 0; z < TILE; z++) {
         float pz = (z + 0.5F) / step;
         int iz = (int) pz;
         float fz = pz - iz;
         for (int y = 0; y < TILE; y++) {
            float py = (y + 0.5F) / step;
            int iy = (int) py;
            float fy = py - iy;
            for (int x = 0; x < TILE; x++) {
               float px = (x + 0.5F) / step;
               int ix = (int) px;
               float fx = px - ix;
               float minDistSq = 4.0F;
               for (int oz = -1; oz <= 1; oz++) {
                  int cz = Math.floorMod(iz + oz, grid);
                  for (int oy = -1; oy <= 1; oy++) {
                     int cy = Math.floorMod(iy + oy, grid);
                     for (int ox = -1; ox <= 1; ox++) {
                        int cx = Math.floorMod(ix + ox, grid);
                        int pBase = ((cz * grid + cy) * grid + cx) * 3;
                        float dx = ox + pts[pBase] - fx;
                        float dy = oy + pts[pBase + 1] - fy;
                        float dz = oz + pts[pBase + 2] - fz;
                        float distSq = dx * dx + dy * dy + dz * dz;
                        if (distSq < minDistSq) {
                           minDistSq = distSq;
                        }
                     }
                  }
               }
               out[(z * TILE + y) * TILE + x] += (1.0F - Math.min(1.0F, (float) Math.sqrt(minDistSq))) * amp;
            }
         }
      }
   }

   private static float fade(float t) {
      return t * t * t * (t * (t * 6.0F - 15.0F) + 10.0F);
   }

   private static final class Voxels {
      static final byte[] DATA = generateVolume();

      private Voxels() {
      }
   }
}
