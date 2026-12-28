package dev.nevervisuals.base.util.render.cosmetics;

public final class HaloMesh {
   private static final Geo.Region GOLD = Geo.Region.tile(0, 0, 2, 2);
   private static final Geo.Region GEM = Geo.Region.tile(1, 0, 2, 2);
   private static final Geo.Region WHITE = Geo.Region.tile(0, 1, 2, 2);
   private static final Geo.Region GLOW_BAND = new Geo.Region(0.0F, 0.0F, 1.0F, 0.5F);
   private static final Geo.Region GLOW_DOT = Geo.Region.tile(0, 1, 2, 2);
   private static final Geo.Region GLOW_STAR = Geo.Region.tile(1, 1, 2, 2);

   private HaloMesh() {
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
      float bob = (float)Math.sin(time * 2.0F + seed) * 0.018F;
      if (data.is("crown")) {
         crown(g, glow, tint, s, time);
      } else if (data.is("starlight")) {
         starlight(g, glow, tint, s, time, bob);
      } else if (data.is("lexora nimb")) {
         lexoraNimb(g, glow, tint, s, time, seed);
      } else {
         halo(g, glow, tint, s, time, bob);
      }
   }

   private static void lexoraNimb(Geo g, boolean glow, int tint, float s, float time, int seed) {
      float floatAnim = (float)Math.sin(time * 2.5F + seed) * 0.04F;
      float radius = Math.max(0.2F, Math.min(1.5F, 0.45F * s));
      var mod = dev.nevervisuals.implement.features.modules.cosmetics.Halo.getInstance();
      int c1 = mod != null ? mod.getNimbColor1() : tint;
      int c2 = mod != null ? mod.getNimbColor2() : mul(tint, 0.7F);
      float rotSpeed = mod != null ? mod.rotateSpeed.getValue() : 1.0F;
      g.push();
      g.translate(0.0F, -0.75F - floatAnim, 0.0F);
      g.rotY(time * 0.9F * rotSpeed);
      if (!glow) {
         g.torus(radius, 0.024F, 40, 10, GOLD, c1, true);
         g.torus(radius, 0.011F, 40, 6, WHITE, mul(c2, 1.15F), true);
      } else {
         float pulse = 0.78F + 0.22F * (float)Math.sin(time * 3.0F);
         g.annulus(Math.max(0.08F, radius - 0.09F), radius + 0.09F, 40, GLOW_BAND, argb(c1, 0.48F * pulse), true);
         g.annulus(Math.max(0.10F, radius - 0.04F), radius + 0.04F, 40, GLOW_BAND, argb(c2, 0.42F * pulse), true);
      }
      g.pop();
   }

   private static void halo(Geo g, boolean glow, int tint, float s, float time, float bob) {
      g.push();
      g.translate(0.0F, -0.66F * Math.max(1.0F, s * 0.9F) + bob, 0.04F);
      g.rotX(0.22F + (float)Math.sin(time * 1.3F) * 0.04F);
      g.rotZ((float)Math.sin(time * 0.9F) * 0.04F);
      g.scale(s, s, s);
      if (!glow) {
         g.torus(0.2F, 0.019F, 48, 10, GOLD, mul(tint, 1.05F), true);
         g.torus(0.2F, 0.0085F, 48, 6, WHITE, mul(tint, 1.35F), true);
      } else {
         float pulse = 0.75F + 0.25F * (float)Math.sin(time * 2.6F);
         g.annulus(0.12F, 0.3F, 48, GLOW_BAND, argb(tint, 0.55F * pulse), true);
         g.annulus(0.17F, 0.24F, 48, GLOW_BAND, argb(16777215, 0.35F * pulse), true);

         for (int i = 0; i < 5; i++) {
            float a = time * 1.1F + i * (float) (Math.PI * 2.0 / 5.0);
            float tw = 0.5F + 0.5F * (float)Math.sin(time * 5.0F + i * 1.7F);
            g.push();
            g.translate((float)Math.cos(a) * 0.2F, 0.0F, (float)Math.sin(a) * 0.2F);
            g.rotY(-a + time * 2.0F);
            float sz = 0.05F + 0.04F * tw;
            g.card(sz, sz, GLOW_STAR, argb(16777215, 0.9F * tw), true);
            g.rotY((float) (Math.PI / 2));
            g.card(sz, sz, GLOW_STAR, argb(16777215, 0.9F * tw), true);
            g.pop();
         }
      }

      g.pop();
   }

   private static void crown(Geo g, boolean glow, int gemColor, float s, float time) {
      int gold = -11413;
      g.push();
      g.translate(0.0F, -0.47F, 0.0F);
      g.scale(s, s, s);
      float r = 0.33F;
      int sides = 8;
      float bandTop = -0.11F;
      if (!glow) {
         for (int i = 0; i < sides; i++) {
            float a0 = (float)((Math.PI * 2) * i / sides + (Math.PI / 8));
            float a1 = (float)((Math.PI * 2) * (i + 1) / sides + (Math.PI / 8));
            float x0 = (float)Math.cos(a0) * r;
            float z0 = (float)Math.sin(a0) * r;
            float x1 = (float)Math.cos(a1) * r;
            float z1 = (float)Math.sin(a1) * r;
            float nx = (float)Math.cos((a0 + a1) / 2.0F);
            float nz = (float)Math.sin((a0 + a1) / 2.0F);
            g.quad(
               x0,
               0.0F,
               z0,
               GOLD.u(0.0F),
               GOLD.v(1.0F),
               nx,
               0.0F,
               nz,
               x0,
               bandTop,
               z0,
               GOLD.u(0.0F),
               GOLD.v(0.0F),
               nx,
               0.0F,
               nz,
               x1,
               bandTop,
               z1,
               GOLD.u(1.0F),
               GOLD.v(0.0F),
               nx,
               0.0F,
               nz,
               x1,
               0.0F,
               z1,
               GOLD.u(1.0F),
               GOLD.v(1.0F),
               nx,
               0.0F,
               nz,
               gold,
               false
            );
            float ir = 0.92F;
            g.quad(
               x0 * ir,
               0.0F,
               z0 * ir,
               GOLD.u(0.0F),
               GOLD.v(1.0F),
               -nx,
               0.0F,
               -nz,
               x1 * ir,
               0.0F,
               z1 * ir,
               GOLD.u(1.0F),
               GOLD.v(1.0F),
               -nx,
               0.0F,
               -nz,
               x1 * ir,
               bandTop,
               z1 * ir,
               GOLD.u(1.0F),
               GOLD.v(0.0F),
               -nx,
               0.0F,
               -nz,
               x0 * ir,
               bandTop,
               z0 * ir,
               GOLD.u(0.0F),
               GOLD.v(0.0F),
               -nx,
               0.0F,
               -nz,
               mul(gold, 0.7F),
               false
            );
            g.quad(
               x0,
               bandTop,
               z0,
               GOLD.u(0.0F),
               GOLD.v(0.5F),
               0.0F,
               -1.0F,
               0.0F,
               x0 * ir,
               bandTop,
               z0 * ir,
               GOLD.u(0.0F),
               GOLD.v(0.6F),
               0.0F,
               -1.0F,
               0.0F,
               x1 * ir,
               bandTop,
               z1 * ir,
               GOLD.u(1.0F),
               GOLD.v(0.6F),
               0.0F,
               -1.0F,
               0.0F,
               x1,
               bandTop,
               z1,
               GOLD.u(1.0F),
               GOLD.v(0.5F),
               0.0F,
               -1.0F,
               0.0F,
               gold,
               false
            );
            g.push();
            g.translate(x0 * 0.98F, bandTop, z0 * 0.98F);
            g.cone(0.034F, i % 2 == 0 ? 0.15F : 0.1F, 6, GOLD, gold, false);
            g.translate(0.0F, i % 2 == 0 ? -0.165F : -0.112F, 0.0F);
            g.ellipsoid(0.02F, 0.02F, 0.02F, 8, 6, GEM, mul(gemColor, 1.1F), true, 0.0F);
            g.pop();
            g.push();
            g.translate((x0 + x1) / 2.0F * 1.01F, bandTop / 2.0F, (z0 + z1) / 2.0F * 1.01F);
            g.ellipsoid(0.016F, 0.024F, 0.016F, 8, 6, GEM, i % 2 == 0 ? mul(gemColor, 1.0F) : -1050881, true, 0.0F);
            g.pop();
         }
      } else {
         for (int i = 0; i < sides; i++) {
            float a0 = (float)((Math.PI * 2) * i / sides + (Math.PI / 8));
            float tw = (float)Math.pow(Math.max(0.0, Math.sin(time * 3.0F + i * 2.3F)), 6.0);
            if (!(tw < 0.03F)) {
               g.push();
               g.translate((float)Math.cos(a0) * r, bandTop - (i % 2 == 0 ? 0.165F : 0.112F), (float)Math.sin(a0) * r);
               g.rotY(time);
               float sz = 0.07F * tw;
               g.card(sz, sz, GLOW_STAR, argb(16777215, tw), true);
               g.rotY((float) (Math.PI / 2));
               g.card(sz, sz, GLOW_STAR, argb(16777215, tw), true);
               g.pop();
            }
         }
      }

      g.pop();
   }

   private static void starlight(Geo g, boolean glow, int tint, float s, float time, float bob) {
      g.push();
      g.translate(0.0F, -0.62F + bob, 0.0F);
      g.rotX((float)Math.sin(time * 0.7F) * 0.08F);
      g.scale(s, s, s);
      int count = 6;

      for (int i = 0; i < count; i++) {
         float a = time * 0.8F + i * (float)((Math.PI * 2) / count);
         float y = (float)Math.sin(time * 1.6F + i) * 0.03F;
         g.push();
         g.translate((float)Math.cos(a) * 0.36F, y, (float)Math.sin(a) * 0.36F);
         g.rotY(-a);
         g.rotZ(time * 2.0F + i);
         if (!glow) {
            g.ellipsoid(0.018F, 0.042F, 0.018F, 6, 4, GEM, mul(tint, 1.25F), true, 0.0F);
         } else {
            g.card(0.13F, 0.13F, GLOW_DOT, argb(tint, 0.65F), true);
            g.rotY((float) (Math.PI / 2));
            g.card(0.13F, 0.13F, GLOW_DOT, argb(tint, 0.65F), true);
         }

         g.pop();
      }

      if (glow) {
         g.annulus(0.33F, 0.39F, 48, GLOW_BAND, argb(tint, 0.28F), true);
      }

      g.pop();
   }
}
