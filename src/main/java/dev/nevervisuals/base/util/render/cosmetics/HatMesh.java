package dev.nevervisuals.base.util.render.cosmetics;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Chunky Minecraft cubic/voxel 3D hat models for all hat styles (including cubic Crown).
 * Both world rendering (HatMesh.emit) and NeverStudioScreen (buildStudioBoxes) share identical voxel geometry.
 *
 * NOTE: In player head space, -Y is UP and +Y is DOWN, head spans [-0.25..0.25] x [-0.5..0.0] x [-0.25..0.25].
 * Inside HatMesh.emit we translate(0, -0.5, 0), so y=0 is TOP of the head and negative y rises upward.
 */
public final class HatMesh {
   private static final Geo.Region PLAIN = Geo.Region.tile(1, 2, 4, 4);
   private static final Geo.Region DOT   = new Geo.Region(0.0F, 0.5F, 0.5F, 1.0F);
   private static final Geo.Region STAR  = new Geo.Region(0.5F, 0.5F, 1.0F, 1.0F);

   public static final String[] STYLES = new String[]{
      "China Hat", "Top Hat", "Witch Hat", "Santa Hat", "Cowboy Hat",
      "Cat Ears", "Fox Ears", "Bunny Ears", "Devil Horns", "Headphones", "Crown"
   };

   public record VoxelBox(float x1, float y1, float z1, float x2, float y2, float z2, int argb, boolean emissive) {
   }

   private HatMesh() {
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

   private static void add(List<VoxelBox> out, float x1, float y1, float z1, float x2, float y2, float z2, int color, boolean emissive) {
      float ax = Math.min(x1, x2), bx = Math.max(x1, x2);
      float ay = Math.min(y1, y2), by = Math.max(y1, y2);
      float az = Math.min(z1, z2), bz = Math.max(z1, z2);
      out.add(new VoxelBox(ax, ay, az, bx, by, bz, color, emissive));
   }

   public static void emit(Geo g, boolean glow, CosmeticStyleData data, float time, int seed) {
      float s = data.size();
      int tint = data.tint(0.0F);
      List<VoxelBox> boxes = buildVoxelBoxes(data.style(), tint, time, seed);
      g.push();
      g.translate(0.0F, -0.5F, 0.0F);
      g.scale(s, s, s);
      for (VoxelBox b : boxes) {
         if (b.emissive != glow) {
            continue;
         }
         g.box(b.x1, b.y1, b.z1, b.x2, b.y2, b.z2, b.emissive ? DOT : PLAIN, b.argb, b.emissive);
      }
      g.pop();
   }

   /**
    * Returns voxel boxes in standard Y-UP coordinates relative to top-of-head (0,0,0),
    * ideal for NeverStudioScreen's OpenGL Y-up camera!
    */
   public static List<VoxelBox> buildStudioBoxes(String style, int tint, float time) {
      List<VoxelBox> raw = buildVoxelBoxes(style, tint, time, 1);
      List<VoxelBox> yUp = new ArrayList<>(raw.size());
      for (VoxelBox b : raw) {
         // Flip Y so negative-Y (up in MC head space) becomes positive-Y (up in OpenGL)
         yUp.add(new VoxelBox(b.x1, -b.y2, b.z1, b.x2, -b.y1, b.z2, b.argb, b.emissive));
      }
      return yUp;
   }

   private static List<VoxelBox> buildVoxelBoxes(String style, int tint, float time, int seed) {
      List<VoxelBox> out = new ArrayList<>();
      String key = style == null ? "" : style.trim().toLowerCase(Locale.ROOT);
      int acc = tint | 0xFF000000;
      switch (key) {
         case "top hat" -> buildTopHat(out, acc);
         case "witch hat" -> buildWitchHat(out, acc, time);
         case "santa hat" -> buildSantaHat(out, time, seed);
         case "cowboy hat" -> buildCowboyHat(out, acc);
         case "cat ears" -> buildCatEars(out, acc, time, seed);
         case "fox ears" -> buildFoxEars(out, time, seed);
         case "bunny ears" -> buildBunnyEars(out, acc, time, seed);
         case "devil horns" -> buildDevilHorns(out, acc, time);
         case "headphones" -> buildHeadphones(out, acc, time);
         case "crown" -> buildCrown(out, acc);
         default -> buildChinaHat(out, acc, time);
      }
      return out;
   }

   private static void buildChinaHat(List<VoxelBox> out, int acc, float time) {
      float pulse = 0.80F + 0.20F * (float)Math.sin(time * 2.4F);
      // 4-tier stepped cubic conical straw/accent hat
      add(out, -0.56F, -0.05F, -0.56F, 0.56F, 0.02F, 0.56F, mul(acc, 0.72F), false);
      add(out, -0.44F, -0.12F, -0.44F, 0.44F, -0.05F, 0.44F, mul(acc, 0.88F), false);
      add(out, -0.30F, -0.19F, -0.30F, 0.30F, -0.12F, 0.30F, mul(acc, 1.00F), false);
      add(out, -0.16F, -0.26F, -0.16F, 0.16F, -0.19F, 0.16F, mul(acc, 1.12F), false);
      add(out, -0.06F, -0.33F, -0.06F, 0.06F, -0.26F, 0.06F, 0xFFFFF5FA, false);
      // Translucent glowing accent brim & top finial pixel
      add(out, -0.58F, -0.04F, -0.58F, 0.58F, 0.01F, 0.58F, argb(acc, 0.42F * pulse), true);
      add(out, -0.09F, -0.39F, -0.09F, 0.09F, -0.31F, 0.09F, argb(0xFFFFFFFF, 0.75F * pulse), true);
   }

   private static void buildTopHat(List<VoxelBox> out, int acc) {
      int felt = 0xFF1F1E26;
      int feltTop = 0xFF282732;
      int gold = 0xFFEBC349;
      // Thick cubic brim
      add(out, -0.38F, -0.05F, -0.38F, 0.38F, 0.02F, 0.38F, felt, false);
      // Tall cubic crown
      add(out, -0.24F, -0.46F, -0.24F, 0.24F, -0.05F, 0.24F, feltTop, false);
      // Accent ribbon band
      add(out, -0.255F, -0.14F, -0.255F, 0.255F, -0.05F, 0.255F, mul(acc, 0.95F), false);
      // 3D golden buckle frame on front (-Z is front in MC head coords)
      add(out, -0.085F, -0.15F, -0.28F, 0.085F, -0.04F, -0.25F, gold, false);
      add(out, -0.045F, -0.12F, -0.286F, 0.045F, -0.07F, -0.255F, felt, false);
   }

   private static void buildWitchHat(List<VoxelBox> out, int acc, float time) {
      int dark = 0xFF241B35;
      int mid = 0xFF33264D;
      int gold = 0xFFF2C94C;
      // Wide stepped cubic brim
      add(out, -0.46F, -0.05F, -0.46F, 0.46F, 0.02F, 0.46F, dark, false);
      add(out, -0.52F, -0.04F, -0.34F, 0.52F, 0.015F, 0.34F, dark, false);
      add(out, -0.34F, -0.04F, -0.52F, 0.34F, 0.015F, 0.52F, dark, false);
      // Accent band + buckle
      add(out, -0.27F, -0.15F, -0.27F, 0.27F, -0.05F, 0.27F, mul(acc, 0.95F), false);
      add(out, -0.08F, -0.15F, -0.295F, 0.08F, -0.05F, -0.265F, gold, false);
      // Crooked 4-tier cubic leaning spire
      add(out, -0.24F, -0.29F, -0.23F, 0.24F, -0.15F, 0.25F, mid, false);
      add(out, -0.18F, -0.44F, -0.14F, 0.18F, -0.29F, 0.26F, dark, false);
      add(out, -0.12F, -0.57F, -0.02F, 0.12F, -0.44F, 0.28F, mid, false);
      add(out, -0.06F, -0.66F, 0.12F, 0.08F, -0.57F, 0.34F, dark, false);
      // Orbiting voxel sparkles
      for (int i = 0; i < 3; i++) {
         float a = time * 1.1F + i * 2.094F;
         float sx = (float)Math.cos(a) * 0.26F;
         float sz = (float)Math.sin(a) * 0.26F + 0.08F;
         float sy = -0.50F - i * 0.08F;
         add(out, sx - 0.03F, sy - 0.03F, sz - 0.03F, sx + 0.03F, sy + 0.03F, sz + 0.03F, argb(acc, 0.85F), true);
      }
   }

   private static void buildSantaHat(List<VoxelBox> out, float time, int seed) {
      int red = 0xFFD62839;
      int redDark = 0xFFB01E2C;
      int white = 0xFFF4F6FA;
      float swing = (float)Math.sin(time * 2.2F + seed) * 0.025F;
      // Fluffy cubic white fur cuff wrapping the head
      add(out, -0.31F, -0.12F, -0.31F, 0.31F, 0.04F, 0.31F, white, false);
      // Stepped drooping crimson cubic body
      add(out, -0.25F, -0.26F, -0.24F, 0.25F, -0.12F, 0.24F, red, false);
      add(out, -0.19F, -0.39F, -0.16F, 0.21F, -0.26F, 0.20F, redDark, false);
      add(out, -0.04F, -0.45F, -0.08F, 0.26F, -0.34F, 0.16F, red, false);
      add(out, 0.18F, -0.38F, -0.04F, 0.34F + swing, -0.24F, 0.14F, redDark, false);
      // Chunky white cubic pom-pom
      add(out, 0.22F + swing, -0.27F, -0.04F, 0.38F + swing, -0.11F, 0.12F, white, false);
   }

   private static void buildCowboyHat(List<VoxelBox> out, int acc) {
      int leather = 0xFF7D4E2D;
      int dark = 0xFF5C361D;
      int gold = 0xFFF2C94C;
      // Flat center brim + upturned side wings
      add(out, -0.36F, -0.04F, -0.42F, 0.36F, 0.02F, 0.42F, leather, false);
      add(out, -0.48F, -0.11F, -0.34F, -0.34F, -0.02F, 0.34F, dark, false);
      add(out, 0.34F, -0.11F, -0.34F, 0.48F, -0.02F, 0.34F, dark, false);
      // Hatband
      add(out, -0.26F, -0.11F, -0.27F, 0.26F, -0.04F, 0.27F, mul(acc, 0.90F), false);
      // Crown with pinched top ridge
      add(out, -0.24F, -0.26F, -0.26F, 0.24F, -0.11F, 0.26F, leather, false);
      add(out, -0.23F, -0.33F, -0.23F, -0.08F, -0.26F, 0.22F, dark, false);
      add(out, 0.08F, -0.33F, -0.23F, 0.23F, -0.26F, 0.22F, dark, false);
      // Golden sheriff star voxel badge on front
      add(out, -0.06F, -0.14F, -0.30F, 0.06F, -0.04F, -0.26F, gold, false);
   }

   private static void buildCatEars(List<VoxelBox> out, int acc, float time, int seed) {
      int band = 0xFF23222C;
      int pink = 0xFFF29BB3;
      float tw = (float)Math.max(0.0, Math.sin(time * 1.4F + seed) - 0.92) * 0.08F;
      // Sleek cubic headband
      add(out, -0.27F, -0.05F, -0.06F, 0.27F, 0.02F, 0.06F, band, false);
      for (int s = -1; s <= 1; s += 2) {
         float bx = s * 0.17F;
         // 3-tier stepped blocky triangle ear
         add(out, bx - 0.095F, -0.13F, -0.05F, bx + 0.095F, -0.03F, 0.06F, acc, false);
         add(out, bx - 0.068F, -0.21F - tw, -0.045F, bx + 0.068F, -0.13F, 0.055F, acc, false);
         add(out, bx - 0.038F, -0.27F - tw, -0.04F, bx + 0.038F, -0.21F - tw, 0.05F, mul(acc, 0.85F), false);
         // Inner pink voxel face
         add(out, bx - 0.05F, -0.19F - tw, -0.065F, bx + 0.05F, -0.06F, -0.03F, pink, false);
      }
   }

   private static void buildFoxEars(List<VoxelBox> out, float time, int seed) {
      int orange = 0xFFE37828;
      int tip = 0xFF2E211C;
      int cream = 0xFFFFF0D8;
      add(out, -0.27F, -0.05F, -0.06F, 0.27F, 0.02F, 0.06F, tip, false);
      for (int s = -1; s <= 1; s += 2) {
         float bx = s * 0.175F;
         add(out, bx - 0.105F, -0.14F, -0.055F, bx + 0.105F, -0.03F, 0.065F, orange, false);
         add(out, bx - 0.08F, -0.24F, -0.05F, bx + 0.08F, -0.14F, 0.06F, orange, false);
         add(out, bx - 0.055F, -0.32F, -0.045F, bx + 0.055F, -0.24F, 0.05F, tip, false);
         add(out, bx - 0.028F, -0.38F, -0.04F, bx + 0.028F, -0.32F, 0.045F, tip, false);
         // Inner cream fur tuft
         add(out, bx - 0.055F, -0.21F, -0.072F, bx + 0.055F, -0.06F, -0.03F, cream, false);
      }
   }

   private static void buildBunnyEars(List<VoxelBox> out, int acc, float time, int seed) {
      int pink = 0xFFF5A9BC;
      float sway = (float)Math.sin(time * 1.9F + seed) * 0.02F;
      add(out, -0.27F, -0.05F, -0.06F, 0.27F, 0.02F, 0.06F, mul(acc, 0.85F), false);
      for (int s = -1; s <= 1; s += 2) {
         float bx = s * 0.135F;
         // Tall cubic bunny ear base
         add(out, bx - 0.068F, -0.26F, -0.04F, bx + 0.068F, -0.03F, 0.06F, acc, false);
         add(out, bx - 0.042F, -0.24F, -0.056F, bx + 0.042F, -0.06F, -0.025F, pink, false);
         if (s > 0) {
            // Playful bent right ear tip
            add(out, bx - 0.064F + sway, -0.38F, -0.04F, bx + 0.064F + sway, -0.26F, 0.06F, acc, false);
            add(out, bx - 0.062F + sway, -0.44F, -0.17F, bx + 0.062F + sway, -0.34F, 0.02F, acc, false);
            add(out, bx - 0.038F + sway, -0.355F, -0.178F, bx + 0.038F + sway, -0.335F, -0.02F, pink, false);
         } else {
            add(out, bx - 0.064F - sway, -0.46F, -0.04F, bx + 0.064F - sway, -0.26F, 0.06F, acc, false);
            add(out, bx - 0.040F - sway, -0.43F, -0.056F, bx + 0.040F - sway, -0.26F, -0.025F, pink, false);
         }
      }
   }

   private static void buildDevilHorns(List<VoxelBox> out, int acc, float time) {
      int base = 0xFF33161E;
      int mid = 0xFF5A1D2C;
      int tip = mul(acc, 1.0F);
      float pulse = 0.65F + 0.35F * (float)Math.sin(time * 2.3F);
      for (int s = -1; s <= 1; s += 2) {
         // 4-step curved blocky horn sweeping outward & up
         add(out, s * 0.14F, -0.08F, -0.16F, s * 0.26F, 0.02F, -0.04F, base, false);
         add(out, s * 0.20F, -0.16F, -0.13F, s * 0.31F, -0.06F, -0.02F, mid, false);
         add(out, s * 0.25F, -0.26F, -0.10F, s * 0.34F, -0.15F, 0.01F, mid, false);
         add(out, s * 0.27F, -0.35F, -0.05F, s * 0.34F, -0.25F, 0.04F, tip, false);
         // Small glowing accent cube on tip
         add(out, s * 0.265F, -0.365F, -0.055F, s * 0.345F, -0.31F, 0.045F, argb(acc, 0.85F * pulse), true);
      }
   }

   private static void buildHeadphones(List<VoxelBox> out, int acc, float time) {
      int dark = 0xFF1E1E28;
      int cushion = 0xFF2B2B38;
      float pulse = 0.72F + 0.28F * (float)Math.sin(time * 3.0F);
      // Segmented cubic arch headband over the head (y=0 top, y=+0.24 ears)
      add(out, -0.22F, -0.08F, -0.06F, 0.22F, -0.02F, 0.06F, dark, false);
      add(out, -0.29F, -0.05F, -0.055F, -0.21F, 0.18F, 0.055F, dark, false);
      add(out, 0.21F, -0.05F, -0.055F, 0.29F, 0.18F, 0.055F, dark, false);
      // Top accent pad
      add(out, -0.14F, -0.095F, -0.05F, 0.14F, -0.075F, 0.05F, acc, false);
      // Thick cubic earcups on both sides
      for (int s = -1; s <= 1; s += 2) {
         float xIn = s * 0.245F;
         float xMid = s * 0.295F;
         float xOut = s * 0.365F;
         add(out, xIn, 0.15F, -0.11F, xMid, 0.36F, 0.11F, cushion, false);
         add(out, xMid, 0.13F, -0.125F, xOut, 0.38F, 0.125F, dark, false);
         // Accent LED square ring on outer earcup face
         float xLed1 = s * 0.362F;
         float xLed2 = s * 0.380F;
         add(out, xLed1, 0.175F, -0.08F, xLed2, 0.335F, 0.08F, argb(acc, 0.90F * pulse), true);
      }
   }

   private static void buildCrown(List<VoxelBox> out, int acc) {
      int gold = 0xFFF2C94C;
      int goldDark = 0xFFD1A028;
      // Base cubic gold band wrapping head
      add(out, -0.28F, -0.12F, -0.28F, 0.28F, -0.02F, 0.28F, goldDark, false);
      add(out, -0.28F, -0.12F, -0.28F, 0.28F, -0.09F, 0.28F, gold, false);
      // 4 corner spires + 4 midpoint spires
      float[] pts = {-0.24F, 0.0F, 0.24F};
      for (float px : pts) {
         for (float pz : pts) {
            if (px == 0.0F && pz == 0.0F) continue;
            float h = (px == 0.0F || pz == 0.0F) ? 0.24F : 0.20F;
            add(out, px - 0.045F, -h, pz - 0.045F, px + 0.045F, -0.11F, pz + 0.045F, gold, false);
         }
      }
      // Accent voxel gems around band
      add(out, -0.045F, -0.10F, -0.30F, 0.045F, -0.04F, -0.275F, acc, false);
      add(out, -0.045F, -0.10F, 0.275F, 0.045F, -0.04F, 0.30F, acc, false);
      add(out, -0.30F, -0.10F, -0.045F, -0.275F, -0.04F, 0.045F, acc, false);
      add(out, 0.275F, -0.10F, -0.045F, 0.30F, -0.04F, 0.045F, acc, false);
   }
}
