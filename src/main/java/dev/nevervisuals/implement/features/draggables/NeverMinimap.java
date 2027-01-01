package dev.nevervisuals.implement.features.draggables;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.textures.FilterMode;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.repository.friend.FriendUtils;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.base.util.render.compat.GuiTextureRenderer;
import dev.nevervisuals.implement.features.modules.hud.NeverMinimap.Waypoint;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Tactical obsidian minimap HUD widget with live 96x96 DynamicTexture terrain,
 * height-based relief shading, chunk grid, rotating North indicator, radar markers
 * (auto-disabled on FunTime & HolyWorld), waypoints & death marker.
 */
public final class NeverMinimap extends AbstractDraggable {
   private static final int MAP_TEX_SIZE = 96;

   private NativeImage image;
   private DynamicTexture dynamicTexture;
   private Identifier textureId;
   private int tickCounter = 0;
   private double lastSampleX = Double.NaN;
   private double lastSampleZ = Double.NaN;
   private float lastSampleYaw = Float.NaN;
   private float lastZoom = Float.NaN;
   private boolean lastRotate = true;
   private String lastDim = "";

   public NeverMinimap() {
      super("NeverMinimap", 10, 10, 104, 122, true);
   }

   @Override
   public boolean visible() {
      var mod = dev.nevervisuals.implement.features.modules.hud.NeverMinimap.getInstance();
      return mod != null && mod.isEnabled() && ((mc.player != null && mc.level != null) || PlayerIntersectionUtil.isChatOrMenu(mc.screen));
   }

   private void ensureTexture() {
      if (this.textureId != null) {
         return;
      }
      this.image = new NativeImage(MAP_TEX_SIZE, MAP_TEX_SIZE, false);
      for (int y = 0; y < MAP_TEX_SIZE; y++) {
         for (int x = 0; x < MAP_TEX_SIZE; x++) {
            this.image.setPixel(x, y, 0xFF0E1018);
         }
      }
      this.dynamicTexture = new DynamicTexture(() -> "nevervisuals_minimap_terrain", this.image);
      this.textureId = Identifier.fromNamespaceAndPath("nevervisuals", "hud/minimap_terrain");
      mc.getTextureManager().register(this.textureId, this.dynamicTexture);
   }

   @Override
   public void tick() {
      var mod = dev.nevervisuals.implement.features.modules.hud.NeverMinimap.getInstance();
      if (mod == null || !mod.isEnabled() || mc.player == null || mc.level == null) {
         return;
      }
      this.tickCounter++;
      if ((this.tickCounter % 2) != 0) {
         return;
      }

      double px = mc.player.getX();
      double pz = mc.player.getZ();
      boolean rotate = mod.rotateWithPlayer.isValue();
      float yaw = rotate ? mc.player.getYRot() : 180.0F;
      float zoom = Mth.clamp(mod.zoom.getValue(), 0.5F, 2.5F);
      String dim = mod.currentDimension();

      boolean moved = Double.isNaN(this.lastSampleX)
         || Math.abs(px - this.lastSampleX) > 0.35
         || Math.abs(pz - this.lastSampleZ) > 0.35
         || Math.abs(Mth.wrapDegrees(yaw - this.lastSampleYaw)) > 1.2F
         || Math.abs(zoom - this.lastZoom) > 0.01F
         || rotate != this.lastRotate
         || !dim.equals(this.lastDim);

      if (!moved && (this.tickCounter % 16) != 0) {
         return;
      }

      this.lastSampleX = px;
      this.lastSampleZ = pz;
      this.lastSampleYaw = yaw;
      this.lastZoom = zoom;
      this.lastRotate = rotate;
      this.lastDim = dim;

      this.ensureTexture();
      this.bakeTerrain(px, pz, yaw, zoom, rotate);
   }

   private void bakeTerrain(double px, double pz, float yaw, float zoom, boolean rotate) {
      float blocksPerPixel = 1.0F / zoom;
      float half = MAP_TEX_SIZE * 0.5F;

      // Forward unit vector on XZ matching Minecraft yaw: 0=+Z (South), 90=-X (West), 180=-Z (North), -90=+X (East)
      double rad = rotate ? Math.toRadians(yaw) : Math.PI;
      double fwdX = -Math.sin(rad);
      double fwdZ = Math.cos(rad);
      // Right unit vector = fwd rotated -90 deg (on screen: viewer's right)
      double rightX = -fwdZ;
      double rightZ = fwdX;

      boolean hasCeiling = mc.level.dimensionType().hasCeiling();
      int[] prevRowHeight = new int[MAP_TEX_SIZE];
      BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();

      for (int ty = 0; ty < MAP_TEX_SIZE; ty++) {
         double screenForward = (half - ty - 0.5) * blocksPerPixel;
         int prevColHeight = Integer.MIN_VALUE;

         for (int tx = 0; tx < MAP_TEX_SIZE; tx++) {
            double screenRight = (tx + 0.5 - half) * blocksPerPixel;
            double wx = px + rightX * screenRight + fwdX * screenForward;
            double wz = pz + rightZ * screenRight + fwdZ * screenForward;
            int bx = Mth.floor(wx);
            int bz = Mth.floor(wz);

            int cx = bx >> 4;
            int cz = bz >> 4;
            LevelChunk chunk = mc.level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);

            int argb;
            if (chunk == null) {
               // Subtle obsidian grid for unloaded chunks
               boolean grid = ((tx & 7) == 0 || (ty & 7) == 0);
               argb = grid ? 0xFF141724 : 0xFF0C0E16;
               prevColHeight = Integer.MIN_VALUE;
               prevRowHeight[tx] = Integer.MIN_VALUE;
            } else if (hasCeiling) {
               // Nether ceiling-safe stylized dark slate
               boolean grid = ((bx & 15) == 0 || (bz & 15) == 0);
               boolean subGrid = ((bx & 7) == 0 || (bz & 7) == 0);
               argb = grid ? 0xFF3A1D29 : (subGrid ? 0xFF26141E : 0xFF1D1018);
            } else {
               int lx = bx & 15;
               int lz = bz & 15;
               // Strictly surface-only heightmap (never exposes underground caves)
               int topY = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx, lz) - 1;
               int minY = mc.level.getMinY();
               int col = 0;
               int sampleY = topY;
               for (int step = 0; step < 3 && sampleY >= minY; step++) {
                  BlockState st = chunk.getBlockState(mpos.set(bx, sampleY, bz));
                  col = st.getMapColor(mc.level, mpos).col;
                  if (col != 0) {
                     break;
                  }
                  sampleY--;
               }
               if (col == 0) {
                  col = 0x1A202E;
               }

               int r = (col >> 16) & 0xFF;
               int g = (col >> 8) & 0xFF;
               int b = col & 0xFF;

               // Crisp topographic relief shading
               int refY = prevColHeight != Integer.MIN_VALUE ? prevColHeight : (prevRowHeight[tx] != Integer.MIN_VALUE ? prevRowHeight[tx] : sampleY);
               int diff = Mth.clamp(sampleY - refY, -4, 4);
               float shade = 1.0F + diff * 0.085F;

               // Subtle chunk boundary grid for tactical navigation
               if ((bx & 15) == 0 || (bz & 15) == 0) {
                  shade *= 0.88F;
               }

               // Gentle vignette toward edges
               float vx = (tx + 0.5F - half) / half;
               float vy = (ty + 0.5F - half) / half;
               float vd = (float)Math.sqrt(vx * vx + vy * vy);
               float vig = 1.0F - Mth.clamp((vd - 0.68F) * 0.85F, 0.0F, 0.34F);
               shade *= vig;

               r = Mth.clamp(Math.round(r * shade), 0, 255);
               g = Mth.clamp(Math.round(g * shade), 0, 255);
               b = Mth.clamp(Math.round(b * shade), 0, 255);
               argb = 0xFF000000 | (r << 16) | (g << 8) | b;

               prevColHeight = sampleY;
               prevRowHeight[tx] = sampleY;
            }
            this.image.setPixel(tx, ty, argb);
         }
      }
      this.dynamicTexture.upload();
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      var mod = dev.nevervisuals.implement.features.modules.hud.NeverMinimap.getInstance();
      if (mod == null) {
         return;
      }

      var matrix = context.pose();
      float size = Mth.clamp(mod.mapSize.getValue(), 64.0F, 148.0F);
      boolean circle = mod.shape.isSelected("Круглая");
      float radius = circle ? size * 0.5F : 9.0F;
      float pad = 3.0F;
      String badge = mod.getComplianceBadge();
      boolean showFooter = mod.showCoords.isValue() || badge != null;
      float footerH = showFooter ? 16.0F : 0.0F;
      float totalW = size + pad * 2.0F;
      float totalH = size + pad * 2.0F + (showFooter ? footerH + 3.0F : 0.0F);

      this.setWidth((int)Math.ceil(totalW));
      this.setHeight((int)Math.ceil(totalH));

      float x = this.getX() + pad;
      float y = this.getY() + pad;
      float cx = x + size * 0.5F;
      float cy = y + size * 0.5F;
      int accent = HudStyleRenderer.getAccentColor();

      // Soft obsidian outer frame + accent ring
      rectangle.render(
         ShapeProperties.create(matrix, x - 2.5F, y - 2.5F, size + 5.0F, size + 5.0F)
            .round(circle ? (size + 5.0F) * 0.5F : radius + 2.0F)
            .softness(0.6F)
            .color(0xCC0A0B12)
            .build()
      );
      rectangle.render(
         ShapeProperties.create(matrix, x - 1.2F, y - 1.2F, size + 2.4F, size + 2.4F)
            .round(circle ? (size + 2.4F) * 0.5F : radius + 1.0F)
            .color(UiPalette.withAlpha(badge != null ? 0xFF34D399 : accent, 0.58F))
            .build()
      );

      // Terrain texture (or obsidian preview placeholder if in title/menu)
      if (this.textureId != null && mc.level != null) {
         GuiTextureRenderer.draw(matrix, this.textureId, x, y, size, size, 0.0F, 0.0F, 1.0F, 1.0F, 0xFFFFFFFF, radius, FilterMode.LINEAR);
      } else {
         rectangle.render(
            ShapeProperties.create(matrix, x, y, size, size)
               .round(radius)
               .color(0xFF10131F)
               .build()
         );
      }

      // Inner subtle tactical crosshair lines
      rectangle.render(ShapeProperties.create(matrix, cx - 0.35F, y + 6.0F, 0.7F, size - 12.0F).color(0x18FFFFFF).build());
      rectangle.render(ShapeProperties.create(matrix, x + 6.0F, cy - 0.35F, size - 12.0F, 0.7F).color(0x18FFFFFF).build());

      if (mc.player != null && mc.level != null) {
         double px = mc.player.getX();
         double pz = mc.player.getZ();
         boolean rotate = mod.rotateWithPlayer.isValue();
         float yaw = rotate ? mc.player.getYRot() : 180.0F;
         float zoom = Mth.clamp(mod.zoom.getValue(), 0.5F, 2.5F);
         float blocksPerDisplayPx = (MAP_TEX_SIZE / size) / zoom;
         float maxR = size * 0.5F - 5.5F;

         double rad = rotate ? Math.toRadians(yaw) : Math.PI;
         double fwdX = -Math.sin(rad);
         double fwdZ = Math.cos(rad);
         double rightX = -fwdZ;
         double rightZ = fwdX;

         // Radar markers (STRICTLY disabled on FunTime / HolyWorld when HW/FT Safe is enabled!)
         if (mod.isRadarAllowed()) {
            boolean wantPlayers = mod.showPlayers.isValue();
            boolean wantFriends = mod.showFriends.isValue();
            boolean wantMobs = mod.showMobs.isValue();
            if (wantPlayers || wantFriends || wantMobs) {
               for (Entity e : mc.level.entitiesForRendering()) {
                  if (e == mc.player || !e.isAlive()) {
                     continue;
                  }
                  int dotCol;
                  float dotSize;
                  if (e instanceof Player p) {
                     boolean isFriend = FriendUtils.isFriend(p);
                     if (isFriend && wantFriends) {
                        dotCol = accent;
                        dotSize = 4.6F;
                     } else if (!isFriend && wantPlayers) {
                        dotCol = 0xFFFF5E6C;
                        dotSize = 4.0F;
                     } else {
                        continue;
                     }
                  } else if (wantMobs && e instanceof LivingEntity) {
                     dotCol = 0xFFFBBF24;
                     dotSize = 3.2F;
                  } else {
                     continue;
                  }

                  float[] pt = projectPoint(e.getX() - px, e.getZ() - pz, rightX, rightZ, fwdX, fwdZ, blocksPerDisplayPx, maxR, circle, false);
                  if (pt == null) {
                     continue;
                  }
                  float dx = cx + pt[0];
                  float dy = cy + pt[1];
                  rectangle.render(
                     ShapeProperties.create(matrix, dx - dotSize * 0.5F - 0.8F, dy - dotSize * 0.5F - 0.8F, dotSize + 1.6F, dotSize + 1.6F)
                        .round((dotSize + 1.6F) * 0.5F)
                        .color(0xCC090B12)
                        .build()
                  );
                  rectangle.render(
                     ShapeProperties.create(matrix, dx - dotSize * 0.5F, dy - dotSize * 0.5F, dotSize, dotSize)
                        .round(dotSize * 0.5F)
                        .color(dotCol)
                        .build()
                  );
               }
            }
         }

         // Waypoints (always allowed)
         List<Waypoint> wps = mod.getCurrentWaypoints();
         for (Waypoint wp : wps) {
            float[] pt = projectPoint(wp.x - px, wp.z - pz, rightX, rightZ, fwdX, fwdZ, blocksPerDisplayPx, maxR, circle, true);
            if (pt == null) {
               continue;
            }
            float wx = cx + pt[0];
            float wy = cy + pt[1];
            rectangle.render(ShapeProperties.create(matrix, wx - 3.3F, wy - 3.3F, 6.6F, 6.6F).round(2.0F).color(0xDD0A0B12).build());
            rectangle.render(ShapeProperties.create(matrix, wx - 2.2F, wy - 2.2F, 4.4F, 4.4F).round(1.3F).color(wp.color).build());
         }

         // Death marker (always allowed)
         if (mod.showDeathPoint.isValue() && mod.hasDeathInCurrentDim()) {
            float[] pt = projectPoint(
               mod.getDeathX() - px, mod.getDeathZ() - pz, rightX, rightZ, fwdX, fwdZ, blocksPerDisplayPx, maxR, circle, true
            );
            if (pt != null) {
               float dx = cx + pt[0];
               float dy = cy + pt[1];
               rectangle.render(ShapeProperties.create(matrix, dx - 4.5F, dy - 4.5F, 9.0F, 9.0F).round(4.5F).color(0xDD1A080C).build());
               FontRenderer xFont = Fonts.getSize(10, Fonts.Type.SF_BOLD);
               xFont.drawCenteredInRow(matrix, "X", dx - 4.5F, dy - 4.5F, 9.0F, 9.0F, 0xFFFF4D6D);
            }
         }

         // Rotating North ("N") badge along the outer rim
         double nScreenR = rightX * 0.0 + rightZ * (-1.0);
         double nScreenF = fwdX * 0.0 + fwdZ * (-1.0);
         float rimR = circle ? (size * 0.5F - 0.5F) : (size * 0.5F - 1.5F);
         float nLen = (float)Math.max(1.0E-4, Math.sqrt(nScreenR * nScreenR + nScreenF * nScreenF));
         float nx = cx + (float)(nScreenR / nLen) * rimR;
         float ny = cy - (float)(nScreenF / nLen) * rimR;
         rectangle.render(ShapeProperties.create(matrix, nx - 5.2F, ny - 5.2F, 10.4F, 10.4F).round(5.2F).color(0xEE0B0D16).build());
         rectangle.render(ShapeProperties.create(matrix, nx - 4.4F, ny - 4.4F, 8.8F, 8.8F).round(4.4F).color(UiPalette.withAlpha(accent, 0.30F)).build());
         FontRenderer nFont = Fonts.getSize(9, Fonts.Type.SF_BOLD);
         nFont.drawCenteredInRow(matrix, "N", nx - 5.0F, ny - 5.0F, 10.0F, 10.0F, 0xFFFFFFFF);
      }

      // Center player marker (crisp obsidian halo + bright chevron)
      rectangle.render(ShapeProperties.create(matrix, cx - 3.6F, cy - 3.6F, 7.2F, 7.2F).round(3.6F).color(0xDD0A0B12).build());
      rectangle.render(ShapeProperties.create(matrix, cx - 2.3F, cy - 2.3F, 4.6F, 4.6F).round(2.3F).color(0xFFFFFFFF).build());
      rectangle.render(ShapeProperties.create(matrix, cx - 1.1F, cy - 1.1F, 2.2F, 2.2F).round(1.1F).color(accent).build());

      // Compact obsidian footer pill (coordinates + emerald FT Safe / HW Safe badge)
      if (showFooter) {
         float fy = y + size + 4.5F;
         FontRenderer cFont = Fonts.getSize(9, Fonts.Type.INTER_DEFAULT);
         FontRenderer bFont = Fonts.getSize(8, Fonts.Type.SF_BOLD);
         String coords = "";
         if (mod.showCoords.isValue()) {
            if (mc.player != null) {
               coords = Mth.floor(mc.player.getX()) + " " + Mth.floor(mc.player.getY()) + " " + Mth.floor(mc.player.getZ());
            } else {
               coords = "0 64 0";
            }
         }
         float bw = badge != null ? (bFont.getStringWidth(badge) + 8.0F) : 0.0F;
         float cw = !coords.isEmpty() ? cFont.getStringWidth(coords) : 0.0F;
         float neededW = Math.max(size, (bw > 0.0F ? bw + 6.0F : 0.0F) + (cw > 0.0F ? cw + 10.0F : 0.0F));
         float fx = cx - neededW * 0.5F;

         rectangle.render(ShapeProperties.create(matrix, fx, fy, neededW, footerH).round(5.0F).color(0xD90A0B12).build());

         if (badge != null) {
            float bx = fx + neededW - bw - 2.5F;
            float by = fy + (footerH - 11.0F) * 0.5F;
            rectangle.render(ShapeProperties.create(matrix, bx, by, bw, 11.0F).round(3.5F).color(0xFF10B981).build());
            bFont.drawCenteredInRow(matrix, badge, bx, by, bw, 11.0F, 0xFF04261B);
         }

         if (!coords.isEmpty()) {
            if (badge != null) {
               cFont.drawLeftInRow(matrix, coords, fx + 4.5F, fy, footerH, 0xFFE6E8F0);
            } else {
               cFont.drawCenteredInRow(matrix, coords, fx, fy, neededW, footerH, 0xFFE6E8F0);
            }
         }
      }
   }

   private static float[] projectPoint(
      double dx,
      double dz,
      double rightX,
      double rightZ,
      double fwdX,
      double fwdZ,
      float blocksPerPx,
      float maxR,
      boolean circle,
      boolean clampToRim
   ) {
      float sx = (float)((dx * rightX + dz * rightZ) / blocksPerPx);
      float sy = (float)(-(dx * fwdX + dz * fwdZ) / blocksPerPx);
      if (circle) {
         float dist = (float)Math.sqrt(sx * sx + sy * sy);
         if (dist > maxR) {
            if (!clampToRim) {
               return null;
            }
            float k = maxR / dist;
            sx *= k;
            sy *= k;
         }
      } else {
         if (Math.abs(sx) > maxR || Math.abs(sy) > maxR) {
            if (!clampToRim) {
               return null;
            }
            float k = maxR / Math.max(Math.abs(sx), Math.abs(sy));
            sx *= k;
            sy *= k;
         }
      }
      return new float[]{sx, sy};
   }
}
