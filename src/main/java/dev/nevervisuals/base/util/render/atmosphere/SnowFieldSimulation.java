package dev.nevervisuals.base.util.render.atmosphere;

import dev.nevervisuals.base.util.render.compat.GlStateSync;
import dev.nevervisuals.implement.features.modules.world.Atmosphere;
import java.lang.ref.WeakReference;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.SplittableRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL15;

/**
 * Real-time world-aligned 3D snow accumulation heightfield, snow physics, and player/entity footprint simulation.
 */
public final class SnowFieldSimulation implements AutoCloseable {
   public static final int GRID_BLOCKS = 64;
   public static final int SUB = 4; // 0.25m resolution
   public static final int TEX_SIZE = GRID_BLOCKS * SUB; // 256x256
   private static final int CELL_COUNT = TEX_SIZE * TEX_SIZE;
   private static final int BLOCK_COUNT = GRID_BLOCKS * GRID_BLOCKS;
   private static final int MAX_CLUMPS = 256;
   private static final float NO_SURFACE = -4096.0F;

   public static final class Clump {
      public double x, y, z;
      public double vx, vy, vz;
      public float size;
      public float age;
      public float maxAge;
      public boolean active;
   }

   private static final class WalkerState {
      double lastX, lastY, lastZ;
      double strideDist;
      boolean nextLeft;
      boolean wasOnGround;
      double lastVy;
      long lastSeenNs;
   }

   private final float[] snowDepth = new float[CELL_COUNT];
   private final float[] tempSnow = new float[CELL_COUNT];
   private final float[] footprintDepth = new float[CELL_COUNT];
   private final float[] rimBump = new float[CELL_COUNT];

   private final float[] surfaceY = new float[BLOCK_COUNT];
   private final boolean[] canHoldSnow = new boolean[BLOCK_COUNT];
   private final byte[] neighborStep = new byte[BLOCK_COUNT]; // count of taller neighbors for wind-drift pockets

   private final Clump[] clumps = new Clump[MAX_CLUMPS];
   private int nextClumpIdx;
   private final Map<Integer, WalkerState> walkers = new HashMap<>();
   private final SplittableRandom random = new SplittableRandom();
   private final BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
   private final ByteBuffer rgbaUpload = BufferUtils.createByteBuffer(CELL_COUNT * 4);

   private WeakReference<ClientLevel> lastWorld = new WeakReference<>(null);
   private int originX;
   private int originZ;
   private boolean initialized;
   private boolean dirtySurface = true;
   private long lastSurfaceTick = -100L;
   private long lastStepNs;
   private int texture;
   private boolean active;

   SnowFieldSimulation() {
      for (int i = 0; i < MAX_CLUMPS; i++) {
         this.clumps[i] = new Clump();
      }
   }

   public int texture() {
      return this.texture;
   }

   public int originX() {
      return this.originX;
   }

   public int originZ() {
      return this.originZ;
   }

   public boolean isActive() {
      return this.active;
   }

   public Clump[] clumps() {
      return this.clumps;
   }

   public float blockSurfaceY(int wx, int wz) {
      int lx = wx - this.originX;
      int lz = wz - this.originZ;
      if (lx < 0 || lx >= GRID_BLOCKS || lz < 0 || lz >= GRID_BLOCKS) {
         return NO_SURFACE;
      }
      return this.surfaceY[lz * GRID_BLOCKS + lx];
   }

   public boolean blockCanHoldSnow(int wx, int wz) {
      int lx = wx - this.originX;
      int lz = wz - this.originZ;
      if (lx < 0 || lx >= GRID_BLOCKS || lz < 0 || lz >= GRID_BLOCKS) {
         return false;
      }
      return this.canHoldSnow[lz * GRID_BLOCKS + lx];
   }

   /**
    * Samples bilinear snow physical height in meters at world (wx, wz).
    */
   public float sampleWorldHeightMeters(double wx, double wz, float maxThicknessMeters) {
      double u = (wx - this.originX) * SUB - 0.5;
      double v = (wz - this.originZ) * SUB - 0.5;
      int x0 = Mth.clamp((int) Math.floor(u), 0, TEX_SIZE - 1);
      int z0 = Mth.clamp((int) Math.floor(v), 0, TEX_SIZE - 1);
      int x1 = Math.min(x0 + 1, TEX_SIZE - 1);
      int z1 = Math.min(z0 + 1, TEX_SIZE - 1);
      double fx = Math.clamp(u - x0, 0.0, 1.0);
      double fz = Math.clamp(v - z0, 0.0, 1.0);

      double h00 = cellHeightMeters(z0 * TEX_SIZE + x0, maxThicknessMeters);
      double h10 = cellHeightMeters(z0 * TEX_SIZE + x1, maxThicknessMeters);
      double h01 = cellHeightMeters(z1 * TEX_SIZE + x0, maxThicknessMeters);
      double h11 = cellHeightMeters(z1 * TEX_SIZE + x1, maxThicknessMeters);

      double hx0 = h00 + (h10 - h00) * fx;
      double hx1 = h01 + (h11 - h01) * fx;
      return (float) (hx0 + (hx1 - hx0) * fz);
   }

   public float sampleFootprint(double wx, double wz) {
      int cx = Mth.clamp((int) Math.floor((wx - this.originX) * SUB), 0, TEX_SIZE - 1);
      int cz = Mth.clamp((int) Math.floor((wz - this.originZ) * SUB), 0, TEX_SIZE - 1);
      return this.footprintDepth[cz * TEX_SIZE + cx];
   }

   private double cellHeightMeters(int idx, float maxThicknessMeters) {
      float sd = this.snowDepth[idx];
      if (sd <= 0.002F) {
         return 0.0;
      }
      float fp = this.footprintDepth[idx];
      float rim = this.rimBump[idx];
      return sd * maxThicknessMeters * (1.0 - 0.80 * fp) + rim * 0.068;
   }

   public void onSnowflakeLanded(double wx, double wz) {
      if (!this.active) {
         return;
      }
      int cx = (int) Math.floor((wx - this.originX) * SUB);
      int cz = (int) Math.floor((wz - this.originZ) * SUB);
      if (cx < 0 || cx >= TEX_SIZE || cz < 0 || cz >= TEX_SIZE) {
         return;
      }
      int bx = cx / SUB;
      int bz = cz / SUB;
      if (!this.canHoldSnow[bz * GRID_BLOCKS + bx]) {
         return;
      }
      int idx = cz * TEX_SIZE + cx;
      this.snowDepth[idx] = Math.min(1.0F, this.snowDepth[idx] + 0.018F);
      this.footprintDepth[idx] = Math.max(0.0F, this.footprintDepth[idx] - 0.025F);
   }

   void update(Minecraft mc, ClientLevel world, BlockPos cameraBlock, Atmosphere mod) {
      if (mod == null || !mod.isEnabled() || mod.currentMode() != Atmosphere.Mode.SNOW || world == null) {
         this.active = false;
         return;
      }
      float cover = mod.snowCover.getValue() / 100.0F;
      float depthSetting = mod.snowDepth.getValue() / 100.0F;
      if (cover <= 0.01F || depthSetting <= 0.01F) {
         this.active = false;
         return;
      }
      this.active = true;

      int newOriginX = (cameraBlock.getX() & ~15) - GRID_BLOCKS / 2;
      int newOriginZ = (cameraBlock.getZ() & ~15) - GRID_BLOCKS / 2;
      long nowNs = System.nanoTime();

      if (this.lastWorld.get() != world || !this.initialized) {
         this.resetGrid();
         this.lastWorld = new WeakReference<>(world);
         this.originX = newOriginX;
         this.originZ = newOriginZ;
         this.initialized = true;
         this.dirtySurface = true;
         this.lastStepNs = nowNs;
      } else if (newOriginX != this.originX || newOriginZ != this.originZ) {
         this.shiftGrid(newOriginX - this.originX, newOriginZ - this.originZ);
         this.originX = newOriginX;
         this.originZ = newOriginZ;
         this.dirtySurface = true;
      }

      long tick = world.getGameTime();
      if (this.dirtySurface || tick < this.lastSurfaceTick || tick - this.lastSurfaceTick >= 6L) {
         this.scanSurface(world);
         this.lastSurfaceTick = tick;
         this.dirtySurface = false;
      }

      float dt = mc.isPaused() ? 0.0F : Math.clamp((nowNs - this.lastStepNs) * 1.0E-9F, 0.001F, 0.05F);
      this.lastStepNs = nowNs;

      if (dt > 0.0F) {
         float snowAmount = mod.particles.getValue() / 100.0F;
         boolean physicsOn = mod.snowPhysics.isValue();
         boolean footprintsOn = mod.snowFootprints.isValue();
         this.stepAccumulationAndRelaxation(dt, cover, snowAmount, physicsOn);
         if (footprintsOn) {
            this.stepWalkers(mc, world, nowNs, physicsOn);
         } else {
            this.walkers.clear();
         }
         if (physicsOn) {
            this.stepClumps(dt);
         } else {
            for (Clump c : this.clumps) {
               c.active = false;
            }
         }
      }

      this.uploadTexture();
   }

   private void resetGrid() {
      java.util.Arrays.fill(this.snowDepth, 0.0F);
      java.util.Arrays.fill(this.footprintDepth, 0.0F);
      java.util.Arrays.fill(this.rimBump, 0.0F);
      java.util.Arrays.fill(this.surfaceY, NO_SURFACE);
      java.util.Arrays.fill(this.canHoldSnow, false);
      this.walkers.clear();
      for (Clump c : this.clumps) {
         c.active = false;
      }
   }

   private void shiftGrid(int dxBlocks, int dzBlocks) {
      int dxCells = dxBlocks * SUB;
      int dzCells = dzBlocks * SUB;
      if (Math.abs(dxCells) >= TEX_SIZE || Math.abs(dzCells) >= TEX_SIZE) {
         this.resetGrid();
         return;
      }
      float[] newSnow = new float[CELL_COUNT];
      float[] newFoot = new float[CELL_COUNT];
      float[] newRim = new float[CELL_COUNT];

      for (int z = 0; z < TEX_SIZE; z++) {
         int srcZ = z + dzCells;
         if (srcZ < 0 || srcZ >= TEX_SIZE) {
            continue;
         }
         for (int x = 0; x < TEX_SIZE; x++) {
            int srcX = x + dxCells;
            if (srcX < 0 || srcX >= TEX_SIZE) {
               continue;
            }
            int dst = z * TEX_SIZE + x;
            int src = srcZ * TEX_SIZE + srcX;
            newSnow[dst] = this.snowDepth[src];
            newFoot[dst] = this.footprintDepth[src];
            newRim[dst] = this.rimBump[src];
         }
      }
      System.arraycopy(newSnow, 0, this.snowDepth, 0, CELL_COUNT);
      System.arraycopy(newFoot, 0, this.footprintDepth, 0, CELL_COUNT);
      System.arraycopy(newRim, 0, this.rimBump, 0, CELL_COUNT);
   }

   private void scanSurface(ClientLevel world) {
      for (int dz = 0; dz < GRID_BLOCKS; dz += 16) {
         for (int dx = 0; dx < GRID_BLOCKS; dx += 16) {
            LevelChunk chunk = world.getChunkSource().getChunk((this.originX + dx) >> 4, (this.originZ + dz) >> 4, ChunkStatus.FULL, false);
            for (int lz = 0; lz < 16; lz++) {
               for (int lx = 0; lx < 16; lx++) {
                  int idx = (dz + lz) * GRID_BLOCKS + (dx + lx);
                  float y = NO_SURFACE;
                  boolean holds = false;
                  if (chunk != null) {
                     int wx = this.originX + dx + lx;
                     int wz = this.originZ + dz + lz;
                     int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, lx, lz);
                     this.mutablePos.set(wx, top, wz);
                     BlockState state = chunk.getBlockState(this.mutablePos);
                     if (state.isAir() && top > chunk.getMinY()) {
                        top -= 1;
                        this.mutablePos.set(wx, top, wz);
                        state = chunk.getBlockState(this.mutablePos);
                     }
                     if (!state.isAir() && state.getFluidState().isEmpty()) {
                        if (state.isSolidRender()) {
                           y = top + 1.0F;
                           holds = true;
                        } else {
                           VoxelShape shape = state.getCollisionShape(world, this.mutablePos);
                           if (!shape.isEmpty()) {
                              double maxY = shape.max(Direction.Axis.Y);
                              y = top + (float) maxY;
                              holds = state.isFaceSturdy(world, this.mutablePos, Direction.UP);
                           }
                        }
                        if (holds) {
                           this.mutablePos.set(wx, Mth.floor(y) + 1, wz);
                           if (world.getBrightness(LightLayer.SKY, this.mutablePos) < 4) {
                              holds = false;
                           }
                        }
                     }
                  }
                  this.surfaceY[idx] = y;
                  this.canHoldSnow[idx] = holds;
               }
            }
         }
      }

      // Compute wind-sheltered drift pockets next to taller walls/trees
      for (int bz = 0; bz < GRID_BLOCKS; bz++) {
         for (int bx = 0; bx < GRID_BLOCKS; bx++) {
            int idx = bz * GRID_BLOCKS + bx;
            float cy = this.surfaceY[idx];
            if (!this.canHoldSnow[idx] || cy <= NO_SURFACE + 1.0F) {
               this.neighborStep[idx] = 0;
               continue;
            }
            byte taller = 0;
            if (bx > 0 && this.surfaceY[idx - 1] > cy + 0.45F) taller++;
            if (bx < GRID_BLOCKS - 1 && this.surfaceY[idx + 1] > cy + 0.45F) taller++;
            if (bz > 0 && this.surfaceY[idx - GRID_BLOCKS] > cy + 0.45F) taller++;
            if (bz < GRID_BLOCKS - 1 && this.surfaceY[idx + GRID_BLOCKS] > cy + 0.45F) taller++;
            this.neighborStep[idx] = taller;
         }
      }
   }

   private void stepAccumulationAndRelaxation(float dt, float cover, float snowAmount, boolean physicsOn) {
      float accumRate = dt * (0.040F + 0.085F * snowAmount) * cover;
      float refillRate = dt * (0.012F + 0.036F * snowAmount);
      float rimDecay = dt * (0.015F + 0.032F * snowAmount);

      for (int cz = 0; cz < TEX_SIZE; cz++) {
         int bz = cz / SUB;
         double wz = this.originZ + (cz + 0.5) / SUB;
         for (int cx = 0; cx < TEX_SIZE; cx++) {
            int bx = cx / SUB;
            int bIdx = bz * GRID_BLOCKS + bx;
            int cIdx = cz * TEX_SIZE + cx;

            if (!this.canHoldSnow[bIdx]) {
               this.snowDepth[cIdx] = 0.0F;
               this.footprintDepth[cIdx] = 0.0F;
               this.rimBump[cIdx] = 0.0F;
               continue;
            }

            double wx = this.originX + (cx + 0.5) / SUB;
            float driftWave = (float) (0.5 + 0.5 * Math.sin(wx * 0.24 + wz * 0.17) * Math.cos(wx * 0.13 - wz * 0.29));
            float pocketBoost = this.neighborStep[bIdx] * 0.09F;
            float target = Mth.clamp(cover * (0.52F + 0.36F * driftWave + pocketBoost), 0.15F, 1.0F);

            float cur = this.snowDepth[cIdx];
            if (cur <= 0.001F) {
               // Seed freshly revealed exposed surfaces with immediate initial accumulation so 3D snow builds smoothly right away
               cur = target * 0.32F;
            } else if (cur < target) {
               cur = Math.min(target, cur + accumRate * (0.65F + 0.65F * driftWave));
            } else {
               cur = Math.max(target, cur - dt * 0.04F);
            }
            this.snowDepth[cIdx] = cur;

            if (this.footprintDepth[cIdx] > 0.0F) {
               this.footprintDepth[cIdx] = Math.max(0.0F, this.footprintDepth[cIdx] - refillRate);
            }
            if (this.rimBump[cIdx] > 0.0F) {
               this.rimBump[cIdx] = Math.max(0.0F, this.rimBump[cIdx] - rimDecay);
            }
         }
      }

      if (physicsOn) {
         // Angle-of-repose relaxation pass so sharp ridges gently slump into soft snow contours
         float k = Math.min(0.18F, dt * 3.2F);
         System.arraycopy(this.snowDepth, 0, this.tempSnow, 0, CELL_COUNT);
         for (int cz = 1; cz < TEX_SIZE - 1; cz++) {
            int row = cz * TEX_SIZE;
            int bRow = (cz / SUB) * GRID_BLOCKS;
            for (int cx = 1; cx < TEX_SIZE - 1; cx++) {
               if (!this.canHoldSnow[bRow + (cx / SUB)]) {
                  continue;
               }
               int i = row + cx;
               float avg = 0.25F * (this.tempSnow[i - 1] + this.tempSnow[i + 1] + this.tempSnow[i - TEX_SIZE] + this.tempSnow[i + TEX_SIZE]);
               this.snowDepth[i] = this.tempSnow[i] + (avg - this.tempSnow[i]) * k;
            }
         }
      }
   }

   private void stepWalkers(Minecraft mc, ClientLevel world, long nowNs, boolean spawnClumps) {
      Vec3 cam = mc.gameRenderer.getMainCamera().position();
      for (Entity entity : world.entitiesForRendering()) {
         if (!(entity instanceof LivingEntity living) || !living.isAlive() || living.isInvisible()) {
            continue;
         }
         boolean isPlayer = living instanceof Player;
         if (!isPlayer && living.position().distanceToSqr(cam) > 22.0 * 22.0) {
            continue;
         }
         int id = living.getId();
         WalkerState st = this.walkers.get(id);
         double ex = living.getX();
         double ey = living.getY();
         double ez = living.getZ();
         boolean onGround = living.onGround();
         double vy = ey - (st != null ? st.lastY : ey);

         if (st == null) {
            st = new WalkerState();
            st.lastX = ex;
            st.lastY = ey;
            st.lastZ = ez;
            st.wasOnGround = onGround;
            st.lastVy = vy;
            st.lastSeenNs = nowNs;
            this.walkers.put(id, st);
            continue;
         }

         double dx = ex - st.lastX;
         double dz = ez - st.lastZ;
         double horizDist = Math.hypot(dx, dz);
         double yaw = horizDist > 0.01 ? Math.atan2(dx, dz) : Math.toRadians(-living.getYRot());

         // Jump / landing crater!
         if (!st.wasOnGround && onGround && st.lastVy < -0.06) {
            float impact = Mth.clamp((float) (-st.lastVy * 4.5), 0.70F, 1.0F);
            this.stampLandingCrater(ex, ey, ez, impact);
            if (spawnClumps) {
               this.spawnPowderBurst(ex, ey + 0.06, ez, 20, 1.9 + impact * 1.8, 0.0, 0.0);
            }
         } else if (onGround && horizDist > 0.01 && horizDist < 4.0) {
            st.strideDist += horizDist;
            double strideLen = living.isSprinting() ? 0.50 : 0.56;
            if (st.strideDist >= strideLen) {
               st.strideDist = 0.0;
               st.nextLeft = !st.nextLeft;
               double lat = st.nextLeft ? -0.16 : 0.16;
               double fx = ex + Math.cos(yaw) * lat;
               double fz = ez - Math.sin(yaw) * lat;
               float depth = living.isShiftKeyDown() ? 0.52F : (living.isSprinting() ? 1.0F : 0.85F);
               this.stampBootPrint(fx, ey, fz, yaw, depth);
               if (spawnClumps && !living.isShiftKeyDown()) {
                  int cnt = living.isSprinting() ? 7 : 3;
                  this.spawnPowderBurst(fx, ey + 0.05, fz, cnt, living.isSprinting() ? 1.8 : 0.9, -dx * 2.5, -dz * 2.5);
               }
            }
         }

         st.lastX = ex;
         st.lastY = ey;
         st.lastZ = ez;
         st.wasOnGround = onGround;
         st.lastVy = vy;
         st.lastSeenNs = nowNs;
      }

      Iterator<Map.Entry<Integer, WalkerState>> it = this.walkers.entrySet().iterator();
      while (it.hasNext()) {
         if (nowNs - it.next().getValue().lastSeenNs > 2_000_000_000L) {
            it.remove();
         }
      }
   }

   private void stampBootPrint(double wx, double ey, double wz, double yaw, float intensity) {
      int bx = Mth.floor(wx) - this.originX;
      int bz = Mth.floor(wz) - this.originZ;
      if (bx < 0 || bx >= GRID_BLOCKS || bz < 0 || bz >= GRID_BLOCKS) {
         return;
      }
      int bIdx = bz * GRID_BLOCKS + bx;
      if (!this.canHoldSnow[bIdx] || Math.abs(ey - this.surfaceY[bIdx]) > 1.25F) {
         return;
      }

      double sinY = Math.sin(yaw);
      double cosY = Math.cos(yaw);
      int cx0 = (int) Math.floor((wx - this.originX) * SUB);
      int cz0 = (int) Math.floor((wz - this.originZ) * SUB);

      for (int dz = -2; dz <= 2; dz++) {
         int cz = cz0 + dz;
         if (cz < 0 || cz >= TEX_SIZE) {
            continue;
         }
         for (int dx = -2; dx <= 2; dx++) {
            int cx = cx0 + dx;
            if (cx < 0 || cx >= TEX_SIZE) {
               continue;
            }
            double px = (this.originX + (cx + 0.5) / SUB) - wx;
            double pz = (this.originZ + (cz + 0.5) / SUB) - wz;
            // Rotate into boot frame (u = sideways, v = forward along boot)
            double u = px * cosY - pz * sinY;
            double v = px * sinY + pz * cosY;
            double r = Math.hypot(u / 0.135, v / 0.215);
            int idx = cz * TEX_SIZE + cx;
            if (r <= 1.0) {
               float stamp = (float) ((1.0 - r * r) * intensity);
               this.footprintDepth[idx] = Math.min(1.0F, Math.max(this.footprintDepth[idx], stamp));
               this.rimBump[idx] = Math.max(0.0F, this.rimBump[idx] - stamp * 0.4F);
            } else if (r <= 1.75) {
               double ring = 1.0 - Math.abs(r - 1.32) / 0.45;
               if (ring > 0.0) {
                  this.rimBump[idx] = Math.min(1.0F, this.rimBump[idx] + (float) (ring * 0.34 * intensity));
               }
            }
         }
      }
   }

   private void stampLandingCrater(double wx, double ey, double wz, float intensity) {
      int bx = Mth.floor(wx) - this.originX;
      int bz = Mth.floor(wz) - this.originZ;
      if (bx < 0 || bx >= GRID_BLOCKS || bz < 0 || bz >= GRID_BLOCKS) {
         return;
      }
      int bIdx = bz * GRID_BLOCKS + bx;
      if (!this.canHoldSnow[bIdx] || Math.abs(ey - this.surfaceY[bIdx]) > 1.5F) {
         return;
      }

      int cx0 = (int) Math.floor((wx - this.originX) * SUB);
      int cz0 = (int) Math.floor((wz - this.originZ) * SUB);
      for (int dz = -3; dz <= 3; dz++) {
         int cz = cz0 + dz;
         if (cz < 0 || cz >= TEX_SIZE) {
            continue;
         }
         for (int dx = -3; dx <= 3; dx++) {
            int cx = cx0 + dx;
            if (cx < 0 || cx >= TEX_SIZE) {
               continue;
            }
            double px = (this.originX + (cx + 0.5) / SUB) - wx;
            double pz = (this.originZ + (cz + 0.5) / SUB) - wz;
            double r = Math.hypot(px, pz) / 0.42;
            int idx = cz * TEX_SIZE + cx;
            if (r <= 1.0) {
               float stamp = (float) ((1.0 - r * r) * intensity);
               this.footprintDepth[idx] = Math.min(1.0F, Math.max(this.footprintDepth[idx], stamp));
            } else if (r <= 1.65) {
               double ring = 1.0 - Math.abs(r - 1.28) / 0.38;
               if (ring > 0.0) {
                  this.rimBump[idx] = Math.min(1.0F, this.rimBump[idx] + (float) (ring * 0.52 * intensity));
               }
            }
         }
      }
   }

   private void spawnPowderBurst(double wx, double wy, double wz, int count, double speed, double kickVx, double kickVz) {
      for (int i = 0; i < count; i++) {
         Clump c = this.clumps[this.nextClumpIdx];
         this.nextClumpIdx = (this.nextClumpIdx + 1) % MAX_CLUMPS;
         double ang = this.random.nextDouble() * Math.PI * 2.0;
         double spd = (0.4 + 0.6 * this.random.nextDouble()) * speed;
         c.x = wx + (this.random.nextDouble() - 0.5) * 0.18;
         c.y = wy + this.random.nextDouble() * 0.08;
         c.z = wz + (this.random.nextDouble() - 0.5) * 0.18;
         c.vx = Math.cos(ang) * spd + kickVx * 0.35;
         c.vy = 1.1 + this.random.nextDouble() * speed * 1.1;
         c.vz = Math.sin(ang) * spd + kickVz * 0.35;
         c.size = 0.032F + this.random.nextFloat() * 0.042F;
         c.age = 0.0F;
         c.maxAge = 0.45F + this.random.nextFloat() * 0.45F;
         c.active = true;
      }
   }

   private void stepClumps(float dt) {
      for (Clump c : this.clumps) {
         if (!c.active) {
            continue;
         }
         c.age += dt;
         if (c.age >= c.maxAge) {
            c.active = false;
            continue;
         }
         c.vy -= 10.5 * dt;
         c.vx *= (1.0 - 1.6 * dt);
         c.vz *= (1.0 - 1.6 * dt);
         c.x += c.vx * dt;
         c.y += c.vy * dt;
         c.z += c.vz * dt;
         float floor = this.blockSurfaceY(Mth.floor(c.x), Mth.floor(c.z));
         if (floor > NO_SURFACE + 1.0F && c.y < floor + 0.04) {
            c.y = floor + 0.04;
            c.vy = Math.abs(c.vy) * 0.25;
            c.vx *= 0.6;
            c.vz *= 0.6;
         }
      }
   }

   private void uploadTexture() {
      this.rgbaUpload.clear();
      for (int cz = 0; cz < TEX_SIZE; cz++) {
         int bz = cz / SUB;
         for (int cx = 0; cx < TEX_SIZE; cx++) {
            int bx = cx / SUB;
            int idx = cz * TEX_SIZE + cx;
            boolean exposed = this.canHoldSnow[bz * GRID_BLOCKS + bx];
            this.rgbaUpload.put((byte) Math.clamp(Math.round(this.snowDepth[idx] * 255.0F), 0, 255));
            this.rgbaUpload.put((byte) Math.clamp(Math.round(this.footprintDepth[idx] * 255.0F), 0, 255));
            this.rgbaUpload.put((byte) Math.clamp(Math.round(this.rimBump[idx] * 255.0F), 0, 255));
            this.rgbaUpload.put((byte) (exposed ? 255 : 0));
         }
      }
      this.rgbaUpload.flip();

      int oldTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
      int unpack = GL11.glGetInteger(0x88EF);
      int row = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
      int rows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
      int cols = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
      GL15.glBindBuffer(0x88EC, 0);
      GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
      GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
      GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
      try {
         if (this.texture == 0) {
            this.texture = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, this.texture);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, TEX_SIZE, TEX_SIZE, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, this.rgbaUpload);
         } else {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, this.texture);
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, TEX_SIZE, TEX_SIZE, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, this.rgbaUpload);
         }
      } finally {
         GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, row);
         GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, rows);
         GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, cols);
         GL15.glBindBuffer(0x88EC, unpack);
         GL11.glBindTexture(GL11.GL_TEXTURE_2D, oldTexture);
         GlStateSync.invalidateTextureCache();
      }
   }

   void reset() {
      this.initialized = false;
      this.active = false;
      this.resetGrid();
      this.lastWorld.clear();
   }

   @Override
   public void close() {
      this.reset();
      if (this.texture != 0) {
         GL11.glDeleteTextures(this.texture);
      }
      this.texture = 0;
   }
}
