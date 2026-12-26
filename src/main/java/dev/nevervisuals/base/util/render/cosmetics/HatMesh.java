package dev.nevervisuals.base.util.render.cosmetics;

import java.util.Arrays;
import java.util.Locale;

public final class HatMesh {
   private static final Geo.Region FELT = Geo.Region.tile(0, 0, 4, 4);
   private static final Geo.Region VELVET = Geo.Region.tile(1, 0, 4, 4);
   private static final Geo.Region FUR = Geo.Region.tile(2, 0, 4, 4);
   private static final Geo.Region GOLD = Geo.Region.tile(3, 0, 4, 4);
   private static final Geo.Region LINING = Geo.Region.tile(0, 1, 4, 4);
   private static final Geo.Region FOX = Geo.Region.tile(1, 1, 4, 4);
   private static final Geo.Region HORN = Geo.Region.tile(2, 1, 4, 4);
   private static final Geo.Region WITCH = Geo.Region.tile(3, 1, 4, 4);
   private static final Geo.Region PLAIN = Geo.Region.tile(1, 2, 4, 4);
   private static final Geo.Region LEATHER = Geo.Region.tile(2, 2, 4, 4);
   private static final Geo.Region BAND = new Geo.Region(0.0F, 0.0F, 1.0F, 0.5F);
   private static final Geo.Region DOT = new Geo.Region(0.0F, 0.5F, 0.5F, 1.0F);
   private static final Geo.Region STAR = new Geo.Region(0.5F, 0.5F, 1.0F, 1.0F);
   public static final String[] STYLES = new String[]{
      "China Hat", "Top Hat", "Witch Hat", "Santa Hat", "Cowboy Hat", "Cat Ears", "Fox Ears", "Bunny Ears", "Devil Horns", "Headphones"
   };

   private HatMesh() {
   }

   private static int argb(int rgb, float a) {
      return (int)(Math.max(0.0F, Math.min(1.0F, a)) * 255.0F) << 24 | rgb & 16777215;
   }

   private static int mul(int rgb, float k) {
      int r = Math.min(255, (int)((rgb >> 16 & 0xFF) * k));
      int g = Math.min(255, (int)((rgb >> 8 & 0xFF) * k));
      int b = Math.min(255, (int)((rgb & 0xFF) * k));
      return 0xFF000000 | r << 16 | g << 8 | b;
   }

   public static void emit(Geo g, boolean glow, CosmeticStyleData data, float time, int seed) {
      float s = data.size();
      int tint = data.tint(0.0F);
      g.push();
      g.translate(0.0F, -0.5F, 0.0F);
      g.scale(s, s, s);
      String var7 = data.style().toLowerCase(Locale.ROOT);
      switch (var7) {
         case "top hat":
            topHat(g, glow, tint);
            break;
         case "witch hat":
            witchHat(g, glow, tint, time);
            break;
         case "santa hat":
            santaHat(g, glow, time, seed);
            break;
         case "cowboy hat":
            cowboyHat(g, glow, tint);
            break;
         case "cat ears":
            ears(g, glow, tint, false, time, seed);
            break;
         case "fox ears":
            ears(g, glow, tint, true, time, seed);
            break;
         case "bunny ears":
            bunnyEars(g, glow, tint, time, seed);
            break;
         case "devil horns":
            horns(g, glow, tint, time);
            break;
         case "headphones":
            headphones(g, glow, tint, time);
            break;
         default:
            chinaHat(g, glow, tint, time);
      }

      g.pop();
   }

   private static void chain(Geo g, float[][] pts, float[] radii, Geo.Region r, int color, boolean bright) {
      for (int i = 0; i + 1 < pts.length; i++) {
         g.tube(pts[i][0], pts[i][1], pts[i][2], pts[i + 1][0], pts[i + 1][1], pts[i + 1][2], radii[i], radii[i + 1], 14, r, color, bright);
      }
   }

   private static float[][] bent(int n, float h, float bendX, float bendZ, float droop) {
      float[][] pts = new float[n + 1][3];

      for (int i = 0; i <= n; i++) {
         float t = (float)i / n;
         float curve = t * t;
         pts[i][0] = bendX * curve;
         pts[i][1] = -h * t + droop * curve * curve;
         pts[i][2] = bendZ * curve;
      }

      return pts;
   }

   private static float[] taper(int n, float base, float tip, float power) {
      float[] r = new float[n + 1];

      for (int i = 0; i <= n; i++) {
         float t = (float)i / n;
         r[i] = base + (tip - base) * (float)Math.pow(t, power);
      }

      return r;
   }

   private static void chinaHat(Geo g, boolean glow, int tint, float time) {
      float radius = 0.66F;
      float height = 0.3F;
      g.push();
      g.translate(0.0F, -0.02F, 0.0F);
      if (!glow) {
         g.torus(radius, 0.012F, 64, 6, PLAIN, mul(tint, 1.2F), true);
      } else {
         g.push();
         g.rotY(time * 0.6F);
         int body = argb(tint, 0.42F);
         g.cone(radius, height, 64, DOT, body, true);
         g.pop();
         float pulse = 0.75F + 0.25F * (float)Math.sin(time * 2.4F);
         g.annulus(radius - 0.06F, radius + 0.05F, 64, BAND, argb(tint, 0.7F * pulse), true);
         g.push();
         g.translate(0.0F, -height - 0.012F, 0.0F);
         g.rotY(time);
         g.card(0.12F, 0.12F, STAR, argb(16777215, 0.8F * pulse), true);
         g.rotY((float) (Math.PI / 2));
         g.card(0.12F, 0.12F, STAR, argb(16777215, 0.8F * pulse), true);
         g.pop();
      }

      g.pop();
   }

   private static void topHat(Geo g, boolean glow, int tint) {
      if (!glow) {
         int felt = -1;
         g.push();
         g.translate(0.0F, 0.02F, 0.0F);
         g.annulus(0.2F, 0.4F, 48, FELT, felt, false);
         g.torus(0.4F, 0.014F, 48, 6, FELT, felt, false);
         g.tube(0.0F, 0.0F, 0.0F, 0.0F, -0.46F, 0.0F, 0.205F, 0.225F, 32, FELT, felt, false);
         g.tube(0.0F, -0.01F, 0.0F, 0.0F, -0.1F, 0.0F, 0.212F, 0.214F, 32, PLAIN, mul(tint, 0.9F), false);
         g.push();
         g.translate(0.0F, -0.055F, -0.215F);
         g.card(0.07F, 0.07F, GOLD, -1, false);
         g.pop();
         g.pop();
      }
   }

   private static void witchHat(Geo g, boolean glow, int tint, float time) {
      if (!glow) {
         g.annulus(0.18F, 0.56F, 56, WITCH, -1, false);
         g.torus(0.56F, 0.012F, 56, 6, WITCH, -1, false);
         int n = 7;
         float[][] pts = bent(n, 0.78F, 0.0F, 0.32F, 0.14F);
         chain(g, pts, taper(n, 0.24F, 0.006F, 0.9F), WITCH, -1, false);
         g.tube(0.0F, -0.005F, 0.0F, 0.0F, -0.085F, 0.0F, 0.236F, 0.226F, 32, PLAIN, mul(tint, 0.95F), false);
         g.push();
         g.translate(0.0F, -0.045F, -0.234F);
         g.card(0.08F, 0.065F, GOLD, -1, false);
         g.pop();
      } else {
         for (int i = 0; i < 3; i++) {
            float a = time * 0.8F + i * 2.1F;
            float tw = 0.5F + 0.5F * (float)Math.sin(time * 3.0F + i * 1.9F);
            g.push();
            g.translate((float)Math.cos(a) * 0.2F, -0.6F - 0.1F * i, 0.12F + (float)Math.sin(a) * 0.2F);
            g.rotY(time);
            g.card(0.07F * tw + 0.02F, 0.07F * tw + 0.02F, STAR, argb(tint, 0.85F * tw), true);
            g.pop();
         }
      }
   }

   private static void santaHat(Geo g, boolean glow, float time, int seed) {
      if (!glow) {
         float swing = (float)Math.sin(time * 2.2F + seed) * 0.03F;
         int n = 7;
         float[][] pts = bent(n, 0.5F, 0.18F + swing, 0.26F, 0.42F);
         chain(g, pts, taper(n, 0.25F, 0.03F, 0.8F), VELVET, -1, false);
         g.torus(0.27F, 0.065F, 40, 12, FUR, -1, false);
         float[] tip = pts[n];
         g.push();
         g.translate(tip[0], tip[1], tip[2]);
         g.ellipsoid(0.075F, 0.075F, 0.075F, 14, 10, FUR, -1, false, 0.0F);
         g.pop();
      }
   }

   private static void cowboyHat(Geo g, boolean glow, int tint) {
      if (!glow) {
         int leather = -1;
         g.annulus(0.2F, 0.36F, 48, LEATHER, leather, false);
         int seg = 48;

         for (int i = 0; i < seg; i++) {
            float a0 = (float)((Math.PI * 2) * i / seg);
            float a1 = (float)((Math.PI * 2) * (i + 1) / seg);
            float up0 = (float)Math.pow(Math.abs(Math.cos(a0)), 2.0) * 0.1F;
            float up1 = (float)Math.pow(Math.abs(Math.cos(a1)), 2.0) * 0.1F;
            float c0 = (float)Math.cos(a0);
            float s0 = (float)Math.sin(a0);
            float c1 = (float)Math.cos(a1);
            float s1 = (float)Math.sin(a1);
            float ri = 0.36F;
            float ro = 0.56F;

            for (int side = 0; side < 2; side++) {
               float ny = side == 0 ? -1.0F : 1.0F;
               g.quad(
                  c0 * ri,
                  0.0F,
                  s0 * ri,
                  LEATHER.u(0.0F),
                  LEATHER.v(0.0F),
                  0.0F,
                  ny,
                  0.0F,
                  c1 * ri,
                  0.0F,
                  s1 * ri,
                  LEATHER.u(1.0F),
                  LEATHER.v(0.0F),
                  0.0F,
                  ny,
                  0.0F,
                  c1 * ro,
                  -up1,
                  s1 * ro,
                  LEATHER.u(1.0F),
                  LEATHER.v(1.0F),
                  0.0F,
                  ny,
                  0.0F,
                  c0 * ro,
                  -up0,
                  s0 * ro,
                  LEATHER.u(0.0F),
                  LEATHER.v(1.0F),
                  0.0F,
                  ny,
                  0.0F,
                  leather,
                  false
               );
            }
         }

         g.tube(0.0F, 0.0F, 0.0F, 0.0F, -0.26F, 0.0F, 0.225F, 0.19F, 32, LEATHER, leather, false);
         g.push();
         g.translate(0.0F, -0.26F, 0.0F);
         g.ellipsoid(0.19F, 0.06F, 0.17F, 24, 8, LEATHER, mul(leather, 0.92F), false, 0.0F);
         g.pop();
         g.tube(0.0F, -0.01F, 0.0F, 0.0F, -0.06F, 0.0F, 0.229F, 0.226F, 32, PLAIN, mul(tint, 0.85F), false);
      }
   }

   private static void ears(Geo g, boolean glow, int tint, boolean fox, float time, int seed) {
      if (!glow) {
         float twitch = (float)Math.max(0.0, Math.sin(time * 1.3F + seed) - 0.92) * 4.0F;

         for (int side = -1; side <= 1; side += 2) {
            g.push();
            g.translate(side * 0.15F, 0.02F, 0.02F);
            g.rotZ(side * (fox ? 0.32F : 0.26F) + side * twitch * 0.15F);
            g.rotX(-0.12F);
            g.scale(1.0F, 1.0F, 0.42F);
            float h = fox ? 0.27F : 0.2F;
            float w = fox ? 0.11F : 0.095F;
            int outer = fox ? -1 : mul(tint, 1.0F);
            g.cone(w, h, 18, fox ? FOX : FUR, outer, false);
            g.translate(0.0F, -0.015F, -0.055F);
            g.scale(0.7F, 0.82F, 0.5F);
            g.cone(w, h, 14, fox ? FUR : LINING, -1, false);
            g.pop();
         }
      }
   }

   private static void bunnyEars(Geo g, boolean glow, int tint, float time, int seed) {
      if (!glow) {
         for (int side = -1; side <= 1; side += 2) {
            float sway = (float)Math.sin(time * 1.8F + seed + side) * 0.06F;
            g.push();
            g.translate(side * 0.1F, 0.0F, 0.04F);
            g.rotZ(side * 0.14F + sway);
            g.rotX(0.12F + (side > 0 ? 0.25F : 0.0F));
            g.translate(0.0F, -0.22F, 0.0F);
            g.ellipsoid(0.065F, 0.24F, 0.03F, 18, 12, FUR, mul(tint, 1.0F), false, 0.0F);
            g.translate(0.0F, 0.01F, -0.02F);
            g.ellipsoid(0.042F, 0.19F, 0.015F, 14, 10, LINING, -1, false, 0.0F);
            g.pop();
         }
      }
   }

   private static void horns(Geo g, boolean glow, int tint, float time) {
      int n = 6;

      for (int side = -1; side <= 1; side += 2) {
         float[][] pts = new float[n + 1][3];

         for (int i = 0; i <= n; i++) {
            float t = (float)i / n;
            pts[i][0] = side * (0.17F + 0.16F * t);
            pts[i][1] = -0.22F * (float)Math.sin(t * Math.PI * 0.65) - 0.04F * t;
            pts[i][2] = -0.08F + 0.24F * t * t;
         }

         if (!glow) {
            chain(g, pts, taper(n, 0.065F, 0.004F, 1.1F), HORN, -1, false);
         } else {
            float pulse = 0.55F + 0.45F * (float)Math.sin(time * 2.0F + side);
            float[] tip = pts[n];
            g.push();
            g.translate(tip[0], tip[1], tip[2]);
            g.rotY(time);
            g.card(0.1F, 0.1F, DOT, argb(tint, 0.55F * pulse), true);
            g.rotY((float) (Math.PI / 2));
            g.card(0.1F, 0.1F, DOT, argb(tint, 0.55F * pulse), true);
            g.pop();
         }
      }
   }

   private static void headphones(Geo g, boolean glow, int tint, float time) {
      int n = 10;
      float[][] arc = new float[n + 1][3];

      for (int i = 0; i <= n; i++) {
         double a = Math.PI * i / n;
         arc[i][0] = (float)Math.cos(a) * 0.29F;
         arc[i][1] = 0.24F - (float)Math.sin(a) * 0.3F;
         arc[i][2] = 0.0F;
      }

      if (!glow) {
         float[] r = new float[n + 1];
         Arrays.fill(r, 0.022F);
         chain(g, arc, r, FELT, -1, false);

         for (int side = -1; side <= 1; side += 2) {
            g.push();
            g.translate(side * 0.27F, 0.25F, 0.0F);
            g.rotZ((float) (Math.PI / 2));
            g.tube(0.0F, 0.0F, 0.0F, 0.0F, side * -0.07F, 0.0F, 0.11F, 0.1F, 28, PLAIN, mul(tint, 0.95F), false);
            g.tube(0.0F, side * 0.01F, 0.0F, 0.0F, side * 0.035F, 0.0F, 0.105F, 0.095F, 28, FELT, -1, false);
            g.pop();
         }
      } else {
         float pulse = 0.6F + 0.4F * (float)Math.sin(time * 3.0F);

         for (int side = -1; side <= 1; side += 2) {
            g.push();
            g.translate(side * 0.342F, 0.25F, 0.0F);
            g.rotZ((float) (Math.PI / 2));
            g.annulus(0.06F, 0.1F, 28, BAND, argb(tint, 0.8F * pulse), true);
            g.pop();
         }
      }
   }
}
