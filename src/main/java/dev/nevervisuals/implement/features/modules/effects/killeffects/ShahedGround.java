package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

record ShahedGround(List<Contact> contacts, List<Cell> cells) {
   static final ShahedGround EMPTY = new ShahedGround(List.of(), List.of());
   private static final double CRACK_RADIUS = 4.2;
   private static final int GRID = 4;

   static ShahedGround capture(ClientLevel level, ShahedSurface surface, double seed) {
      if (surface == null || surface.block() == null) {
         return EMPTY;
      }
      Vec3 origin = surface.origin();
      BlockPos center = surface.block();
      int range = (int) Math.ceil(4.7);
      int baseY = (int) Math.floor(origin.y - 0.01);
      List<Contact> contacts = new ArrayList<>();
      List<Cell> cells = new ArrayList<>();

      for (int x = center.getX() - range; x <= center.getX() + range; x++) {
         for (int z = center.getZ() - range; z <= center.getZ() + range; z++) {
            float dx = (float) (x + 0.5 - origin.x);
            float dz = (float) (z + 0.5 - origin.z);
            float dist = (float) Math.sqrt(dx * dx + dz * dz);
            int stage = Math.round(9.5F - 2.3F * dist + (cellNoise(x, z, 2) - 0.5F) * 3.0F);
            double crackLimit = CRACK_RADIUS + (cellNoise(x, z, 1) - 0.5F) * 1.2F;
            if (dist > Math.max(CRACK_RADIUS, crackLimit) || !level.hasChunkAt(new BlockPos(x, baseY, z))) {
               continue;
            }
            for (int y = baseY + 1; y >= baseY - 2; y--) {
               if (y < level.getMinY() || y > level.getMaxY()) {
                  continue;
               }
               BlockPos pos = new BlockPos(x, y, z);
               BlockState state = level.getBlockState(pos);
               if (!state.getFluidState().isEmpty()) {
                  break;
               }
               List<AABB> boxes = state.getCollisionShape(level, pos).toAabbs();
               if (boxes.isEmpty()) {
                  continue;
               }
               if (state.getRenderShape() != RenderShape.MODEL) {
                  break;
               }
               double maxY = boxes.stream().mapToDouble(b -> b.maxY).max().orElse(0.0);
               if (stage >= 0 && dist <= crackLimit) {
                  contacts.add(new Contact(pos, state, Math.min(stage, 9), dist, pos.getY() + maxY));
               }
               if (dist <= CRACK_RADIUS) {
                  addCells(cells, origin, pos, boxes, seed);
               }
               break;
            }
         }
      }
      contacts.sort(Comparator.comparingDouble(Contact::distance));
      return new ShahedGround(List.copyOf(contacts), List.copyOf(cells));
   }

   static float cellNoise(int x, int z, int salt) {
      long h = (long) x * 73856093L ^ (long) z * 19349663L ^ (long) salt * 83492791L;
      h ^= h >>> 13;
      h *= 1540483477L;
      h ^= h >>> 15;
      return (float) (h & 65535L) / 65535.0F;
   }

   private static void addCells(List<Cell> cells, Vec3 origin, BlockPos pos, List<AABB> boxes, double seed) {
      double ox = pos.getX() - origin.x;
      double oy = pos.getY() - origin.y;
      double oz = pos.getZ() - origin.z;
      for (int ix = 0; ix < GRID; ix++) {
         for (int iz = 0; iz < GRID; iz++) {
            double x0 = (double) ix / GRID;
            double x1 = (double) (ix + 1) / GRID;
            double z0 = (double) iz / GRID;
            double z1 = (double) (iz + 1) / GRID;
            double mx = (x0 + x1) * 0.5;
            double mz = (z0 + z1) * 0.5;
            AABB best = null;
            for (AABB b : boxes) {
               if (mx >= b.minX && mx < b.maxX && mz >= b.minZ && mz < b.maxZ) {
                  if (best == null || b.maxY > best.maxY) {
                     best = b;
                  }
               }
            }
            if (best == null) {
               continue;
            }
            double py = oy + best.maxY + 0.012;
            double px0 = ox + Math.max(x0, best.minX);
            double px1 = ox + Math.min(x1, best.maxX);
            double pz0 = oz + Math.max(z0, best.minZ);
            double pz1 = oz + Math.min(z1, best.maxZ);
            cells.add(new Cell(point(px0, py, pz0, seed), point(px0, py, pz1, seed), point(px1, py, pz1, seed), point(px1, py, pz0, seed)));
         }
      }
   }

   private static ShahedGroundPaint point(double x, double y, double z, double seed) {
      return ShahedGroundPaint.sample(new Vec3(x, y, z), ShahedVisual.LIGHT, seed);
   }

   static void render(List<Cell> cells, PoseStack.Pose pose, VertexConsumer vc, double tau, double ambient) {
      if (cells.isEmpty()) {
         return;
      }
      ShahedGroundPaint.Frame frame = new ShahedGroundPaint.Frame(tau);
      for (Cell cell : cells) {
         ShahedVisual.vertex(pose, vc, cell.a.position(), cell.a.color(frame, ambient));
         ShahedVisual.vertex(pose, vc, cell.b.position(), cell.b.color(frame, ambient));
         ShahedVisual.vertex(pose, vc, cell.c.position(), cell.c.color(frame, ambient));
         ShahedVisual.vertex(pose, vc, cell.d.position(), cell.d.color(frame, ambient));
      }
   }

   record Cell(ShahedGroundPaint a, ShahedGroundPaint b, ShahedGroundPaint c, ShahedGroundPaint d) {
   }

   record Contact(BlockPos block, BlockState state, int stage, double distance, double top) {
   }
}
