package dev.nevervisuals.base.util.render.cosmetics;

import dev.nevervisuals.implement.features.modules.cosmetics.Halo;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure 3D cubic / square voxel Halo geometry for all 4 Halo styles (Halo, Nimb, Crown, Starlight).
 * Both world rendering (HaloMesh.emit) and NeverStudioScreen (buildStudioBoxes) share identical voxel geometry.
 *
 * NOTE: In MC head space -Y is UP and +Y is DOWN. buildStudioBoxes flips Y to standard OpenGL Y-UP.
 */
public final class HaloMesh {
   private static final Geo.Region PLAIN = Geo.Region.tile(0, 1, 2, 2);
   private static final Geo.Region GLOW_DOT = Geo.Region.tile(0, 1, 2, 2);

   private HaloMesh() {
   }

   private static int argb(int rgb, float a) {
      return (Math.max(0, Math.min(255, Math.round(a * 255.0F))) << 24) | (rgb & 0x00FFFFFF);
   }

   private static int mul(int rgb, float k) {
      int r = Math.min(255, Math.round(((rgb >> 16) & 0xFF) * k));
      int g = Math.min(255, Math.round(((rgb >> 8) & 0xFF) * k));
      int b = Math.min(255, Math.round((rgb & 0xFF) * k));
      return 0xFF000000 | (r << 16) | (g << 8) | b;
   }

   private static void add(List<HatMesh.VoxelBox> out, float x1, float y1, float z1, float x2, float y2, float z2, int color, boolean emissive) {
      float ax = Math.min(x1, x2), bx = Math.max(x1, x2);
      float ay = Math.min(y1, y2), by = Math.max(y1, y2);
      float az = Math.min(z1, z2), bz = Math.max(z1, z2);
      out.add(new HatMesh.VoxelBox(ax, ay, az, bx, by, bz, color, emissive));
   }

   /**
    * Adds a hollow 3D square voxel frame centered at (0, cy, 0) spanning [-outer..+outer] in X & Z.
    */
   private static void addSquareFrame(
      List<HatMesh.VoxelBox> out,
      float outer,
      float barWidth,
      float yMin,
      float yMax,
      int color,
      boolean emissive
   ) {
      float inner = Math.max(0.01F, outer - barWidth);
      // North (-Z) & South (+Z) full-width bars
      add(out, -outer, yMin, -outer, outer, yMax, -inner, color, emissive);
      add(out, -outer, yMin, inner, outer, yMax, outer, color, emissive);
      // West (-X) & East (+X) connecting bars
      add(out, -outer, yMin, -inner, -inner, yMax, inner, color, emissive);
      add(out, inner, yMin, -inner, outer, yMax, inner, color, emissive);
   }

   public static void emit(Geo g, boolean glow, CosmeticStyleData data, float time, int seed) {
      float s = data.size();
      int c1 = data.tint(0.0F);
      int c2 = mul(c1, 1.25F);
      String style = data.style() == null ? "halo" : data.style().trim().toLowerCase(Locale.ROOT);
      Halo mod = Halo.getInstance();
      float rotSpeed = mod != null ? mod.rotateSpeed.getValue() : 1.0F;
      if ("nimb".equals(style) && mod != null) {
         c1 = mod.getNimbColor1();
         c2 = mod.getNimbColor2();
      }
      float bob = (float)Math.sin(time * 2.0F + seed) * 0.02F;

      List<HatMesh.VoxelBox> boxes = buildVoxelBoxes(style, c1, c2, s, time);
      g.push();
      if ("crown".equals(style)) {
         g.translate(0.0F, -0.49F, 0.0F);
      } else if ("nimb".equals(style)) {
         g.translate(0.0F, -0.74F + bob, 0.0F);
         g.rotY(time * 0.9F * rotSpeed);
      } else if ("starlight".equals(style)) {
         g.translate(0.0F, -0.66F + bob, 0.0F);
         g.rotY(time * 0.75F * rotSpeed);
         g.rotX((float)Math.sin(time * 0.8F) * 0.06F);
      } else {
         g.translate(0.0F, -0.66F * Math.max(1.0F, s * 0.9F) + bob, 0.0F);
         g.rotY(time * 0.7F * rotSpeed);
         g.rotX(0.14F + (float)Math.sin(time * 1.2F) * 0.04F);
         g.rotZ((float)Math.sin(time * 0.9F) * 0.04F);
      }

      for (HatMesh.VoxelBox b : boxes) {
         if (b.emissive() != glow) {
            continue;
         }
         g.box(b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2(), b.emissive() ? GLOW_DOT : PLAIN, b.argb(), b.emissive());
      }
      g.pop();
   }

   /**
    * Returns 3D cubic/square Halo voxel boxes in standard Y-UP coordinates for NeverStudioScreen.
    */
   public static List<HatMesh.VoxelBox> buildStudioBoxes(String style, int c1, int c2, float size, float time) {
      List<HatMesh.VoxelBox> raw = buildVoxelBoxes(style == null ? "halo" : style.trim().toLowerCase(Locale.ROOT), c1, c2, size, time);
      List<HatMesh.VoxelBox> yUp = new ArrayList<>(raw.size());
      for (HatMesh.VoxelBox b : raw) {
         yUp.add(new HatMesh.VoxelBox(b.x1(), -b.y2(), -b.z2(), b.x2(), -b.y1(), -b.z1(), b.argb(), b.emissive()));
      }
      return yUp;
   }

   private static List<HatMesh.VoxelBox> buildVoxelBoxes(String style, int c1, int c2, float s, float time) {
      List<HatMesh.VoxelBox> out = new ArrayList<>();
      int col1 = c1 | 0xFF000000;
      int col2 = c2 | 0xFF000000;
      switch (style) {
         case "crown" -> buildCubicCrown(out, col1, s, time);
         case "starlight" -> buildSquareStarlight(out, col1, s, time);
         case "nimb" -> buildSquareNimb(out, col1, col2, s, time);
         default -> buildSquareHalo(out, col1, s, time);
      }
      return out;
   }

   private static void buildSquareHalo(List<HatMesh.VoxelBox> out, int col, float s, float time) {
      float outer = 0.27F * s;
      float thick = 0.062F * s;
      float hHalf = 0.028F * s;
      float pulse = 0.78F + 0.22F * (float)Math.sin(time * 2.6F);

      // Solid 3D hollow square voxel frame
      addSquareFrame(out, outer, thick, -hHalf, hHalf, col, false);
      // Crisp stepped inner bright rim
      addSquareFrame(out, outer - thick * 0.15F, thick * 0.38F, -hHalf * 1.18F, hHalf * 1.18F, mul(col, 1.28F), false);

      // Raised chunky corner voxel blocks
      float cs = thick * 0.62F;
      float cp = outer - thick * 0.5F;
      for (int sx = -1; sx <= 1; sx += 2) {
         for (int sz = -1; sz <= 1; sz += 2) {
            float cx = sx * cp;
            float cz = sz * cp;
            add(out, cx - cs, -hHalf * 1.45F, cz - cs, cx + cs, hHalf * 1.45F, cz + cs, mul(col, 1.25F), false);
         }
      }

      // Subtle translucent square glow shell + 4 corner sparkle voxels
      addSquareFrame(out, outer + 0.03F * s, thick + 0.055F * s, -hHalf * 1.35F, hHalf * 1.35F, argb(col, 0.38F * pulse), true);
      for (int i = 0; i < 4; i++) {
         float sx = (i & 1) == 0 ? -1.0F : 1.0F;
         float sz = (i & 2) == 0 ? -1.0F : 1.0F;
         float tw = 0.55F + 0.45F * (float)Math.sin(time * 4.2F + i * 1.57F);
         float ox = sx * (outer + 0.02F * s);
         float oz = sz * (outer + 0.02F * s);
         float oy = (float)Math.sin(time * 3.0F + i) * 0.02F;
         float szBox = (0.022F + 0.015F * tw) * s;
         add(out, ox - szBox, oy - szBox, oz - szBox, ox + szBox, oy + szBox, oz + szBox, argb(0xFFFFFFFF, 0.85F * tw), true);
      }
   }

   private static void buildSquareNimb(List<HatMesh.VoxelBox> out, int c1, int c2, float s, float time) {
      float outer = Math.max(0.22F, Math.min(1.25F, 0.40F * s));
      float thick = 0.058F;
      float hHalf = 0.028F;
      float pulse = 0.80F + 0.20F * (float)Math.sin(time * 3.0F);

      // Outer crisp 3D square frame in c1
      addSquareFrame(out, outer, thick, -hHalf, hHalf, c1, false);
      // Stepped inner 3D square trim in c2
      addSquareFrame(out, Math.max(0.10F, outer - thick * 0.72F), 0.028F, -hHalf * 1.35F, hHalf * 1.35F, c2, false);

      // Corner anchor cubes
      float cs = 0.042F;
      float cp = outer - thick * 0.5F;
      for (int sx = -1; sx <= 1; sx += 2) {
         for (int sz = -1; sz <= 1; sz += 2) {
            add(out, sx * cp - cs, -hHalf * 1.5F, sz * cp - cs, sx * cp + cs, hHalf * 1.5F, sz * cp + cs, c2, false);
         }
      }

      // Soft translucent glow square aura
      addSquareFrame(out, outer + 0.032F, thick + 0.06F, -hHalf * 1.25F, hHalf * 1.25F, argb(c1, 0.36F * pulse), true);
      addSquareFrame(out, Math.max(0.10F, outer - thick * 0.45F), 0.048F, -hHalf * 1.4F, hHalf * 1.4F, argb(c2, 0.32F * pulse), true);
   }

   private static void buildCubicCrown(List<HatMesh.VoxelBox> out, int gemColor, float s, float time) {
      int gold = 0xFFF2C94C;
      int goldDark = 0xFFD1A028;
      float outer = 0.285F * s;
      float thick = 0.055F * s;
      float bandH = 0.115F * s;
      float pulse = 0.75F + 0.25F * (float)Math.sin(time * 3.0F);

      // 3D hollow square base crown band
      addSquareFrame(out, outer, thick, -bandH, 0.0F, goldDark, false);
      addSquareFrame(out, outer + 0.005F * s, thick * 0.9F, -bandH * 0.95F, -bandH * 0.58F, gold, false);

      // 8 blocky spires (4 corners + 4 midpoints)
      float[] pts = {-outer + thick * 0.5F, 0.0F, outer - thick * 0.5F};
      float sw = 0.042F * s;
      for (float px : pts) {
         for (float pz : pts) {
            if (px == 0.0F && pz == 0.0F) continue;
            boolean mid = (px == 0.0F || pz == 0.0F);
            float sh = (mid ? 0.23F : 0.19F) * s;
            add(out, px - sw, -sh, pz - sw, px + sw, -bandH, pz + sw, gold, false);
            // Glowing voxel tip gem
            float gs = 0.028F * s;
            add(out, px - gs, -sh - gs * 1.5F, pz - gs, px + gs, -sh, pz + gs, argb(gemColor, 0.92F * pulse), true);
         }
      }

      // Square side band gems
      float g = 0.036F * s;
      add(out, -g, -bandH * 0.78F, -outer - 0.018F * s, g, -bandH * 0.25F, -outer + 0.01F * s, gemColor, false);
      add(out, -g, -bandH * 0.78F, outer - 0.01F * s, g, -bandH * 0.25F, outer + 0.018F * s, gemColor, false);
      add(out, -outer - 0.018F * s, -bandH * 0.78F, -g, -outer + 0.01F * s, -bandH * 0.25F, g, gemColor, false);
      add(out, outer - 0.01F * s, -bandH * 0.78F, -g, outer + 0.018F * s, -bandH * 0.25F, g, gemColor, false);
   }

   private static void buildSquareStarlight(List<HatMesh.VoxelBox> out, int col, float s, float time) {
      float outer = 0.34F * s;
      float thick = 0.044F * s;
      float hHalf = 0.022F * s;
      float pulse = 0.75F + 0.25F * (float)Math.sin(time * 2.8F);

      // Thin crisp 3D square guide frame
      addSquareFrame(out, outer, thick, -hHalf, hHalf, mul(col, 1.05F), false);
      addSquareFrame(out, outer + 0.02F * s, thick + 0.035F * s, -hHalf * 1.25F, hHalf * 1.25F, argb(col, 0.30F * pulse), true);

      // 4 hovering chunky voxel star cubes at corners + 4 midpoints
      float[] coords = {-outer, 0.0F, outer};
      int idx = 0;
      for (float px : coords) {
         for (float pz : coords) {
            if (px == 0.0F && pz == 0.0F) continue;
            float bobY = (float)Math.sin(time * 2.2F + idx * 0.9F) * 0.032F;
            float cs = (px == 0.0F || pz == 0.0F) ? 0.032F * s : 0.046F * s;
            add(out, px - cs, bobY - cs, pz - cs, px + cs, bobY + cs, pz + cs, mul(col, 1.3F), false);
            float gs = cs * 1.35F;
            add(out, px - gs, bobY - gs, pz - gs, px + gs, bobY + gs, pz + gs, argb(col, 0.55F * pulse), true);
            idx++;
         }
      }
   }
}
