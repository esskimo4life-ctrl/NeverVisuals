package dev.nevervisuals.base.util.render.cosmetics;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * High-craft anatomical 3D curved wings for NeverVisuals (ZERO blocky cubes, ZERO neon!).
 * - Feathered styles (Ангел, Ворон, Орёл, Феникс): 36 overlapping curved 4-segment airfoil feathers per wing
 *   mapped cleanly onto a 2x2 painted 512x512 feather atlas (primary, secondary, covert, scapular).
 * - Дракон style: smooth 8-sided tapered curved horn-bone skeleton, thumb claw & scalloped 4x5 veined leather membranes.
 */
public final class NeverWingsMesh {
   private static final Vector3f LIGHT_DIR = new Vector3f(0.28F, -0.58F, 0.76F).normalize();

   private interface TexEmitter {
      void quad(
         float x0, float y0, float z0, float u0, float v0,
         float x1, float y1, float z1, float u1, float v1,
         float x2, float y2, float z2, float u2, float v2,
         float x3, float y3, float z3, float u3, float v3,
         int argb
      );
   }

   private NeverWingsMesh() {
   }

   public static void emitWorld(
      PoseStack.Pose pose,
      VertexConsumer vc,
      String styleName,
      WingAnimator.Pose anim,
      float size,
      boolean chestplate,
      int tintArgb,
      int light,
      int overlay
   ) {
      TexEmitter em = (x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, argb) -> {
         float nx = (y1 - y0) * (z2 - z0) - (z1 - z0) * (y2 - y0);
         float ny = (z1 - z0) * (x2 - x0) - (x1 - x0) * (z2 - z0);
         float nz = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0);
         float len = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
         if (len > 1.0E-6F) { nx /= len; ny /= len; nz /= len; } else { nx = 0.0F; ny = 0.0F; nz = 1.0F; }
         int col = shadeRgb(argb, nx, ny, nz);
         vc.addVertex(pose, x0, y0, z0).setColor(col).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
         vc.addVertex(pose, x1, y1, z1).setColor(col).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
         vc.addVertex(pose, x2, y2, z2).setColor(col).setUv(u2, v2).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
         vc.addVertex(pose, x3, y3, z3).setColor(col).setUv(u3, v3).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
      };
      build(em, "Дракон".equals(styleName), anim, size, chestplate, tintArgb);
   }

   public static void emitStudio(
      Matrix4f bodyMat,
      BufferBuilder vb,
      String styleName,
      WingAnimator.Pose anim,
      float size,
      int tintArgb
   ) {
      Matrix4f mat = new Matrix4f(bodyMat).scale(1.0F, -1.0F, -1.0F);
      Vector3f p0 = new Vector3f(), p1 = new Vector3f(), p2 = new Vector3f(), p3 = new Vector3f();
      TexEmitter em = (x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, argb) -> {
         float nx = (y1 - y0) * (z2 - z0) - (z1 - z0) * (y2 - y0);
         float ny = (z1 - z0) * (x2 - x0) - (x1 - x0) * (z2 - z0);
         float nz = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0);
         float len = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
         if (len > 1.0E-6F) { nx /= len; ny /= len; nz /= len; } else { nx = 0.0F; ny = 0.0F; nz = 1.0F; }
         int col = shadeRgb(argb, nx, ny, nz);
         mat.transformPosition(x0, y0, z0, p0);
         mat.transformPosition(x1, y1, z1, p1);
         mat.transformPosition(x2, y2, z2, p2);
         mat.transformPosition(x3, y3, z3, p3);
         vb.addVertex(p0.x, p0.y, p0.z).setUv(u0, v0).setColor(col);
         vb.addVertex(p1.x, p1.y, p1.z).setUv(u1, v1).setColor(col);
         vb.addVertex(p2.x, p2.y, p2.z).setUv(u2, v2).setColor(col);
         vb.addVertex(p3.x, p3.y, p3.z).setUv(u3, v3).setColor(col);
      };
      build(em, "Дракон".equals(styleName), anim, size, false, tintArgb);
   }

   private static void build(
      TexEmitter em,
      boolean dragon,
      WingAnimator.Pose anim,
      float size,
      boolean chestplate,
      int tintArgb
   ) {
      float s = Mth.clamp(size, 0.45F, 2.0F);
      float zRoot = chestplate ? 0.185F : 0.138F;
      float yRoot = 0.135F;

      float spread = Mth.clamp(anim.spread(), 0.05F, 1.0F);
      float flapWave = (float)Math.sin(anim.flapPhase() * Math.PI * 2.0) * anim.flapAmp();
      float breath = (float)Math.sin(anim.time() * 1.8F + anim.seed() * 6.283F) * 0.04F;
      float sweepRad = (float)Math.toRadians(anim.sweep() + 10.0F) + (1.0F - spread) * 0.30F + flapWave * 0.24F;
      float liftRad = (float)Math.toRadians(anim.lift() - 18.0F) - flapWave * 0.18F - breath;
      float foldRad = (float)Math.toRadians(anim.wrist() * 0.34F) * (1.0F - spread * 0.65F);

      int baseCol = tintArgb | 0xFF000000;

      for (int side = -1; side <= 1; side += 2) {
         // Anatomical shoulder -> elbow -> wrist -> wingtip chain anchored tightly to shoulder blades
         Vector3f S = new Vector3f(side * 0.058F * s, yRoot, zRoot);

         Vector3f d1 = rotVec(side * 0.26F * s, -0.17F * s, 0.10F * s, liftRad * 0.42F, side * -sweepRad * 0.55F, side * -0.10F);
         Vector3f E = new Vector3f(S).add(d1);

         Vector3f d2 = rotVec(side * 0.36F * s, -0.10F * s, 0.08F * s, liftRad * 0.25F, side * -(sweepRad + foldRad * 0.45F), side * (0.04F + flapWave * 0.16F));
         Vector3f W = new Vector3f(E).add(d2);

         Vector3f d3 = rotVec(side * 0.34F * s, 0.10F * s, 0.06F * s, liftRad * 0.10F, side * -(sweepRad + foldRad * 0.85F), side * (0.26F + flapWave * 0.24F));
         Vector3f T = new Vector3f(W).add(d3);

         if (dragon) {
            buildDragonWing(em, side, s, S, E, W, T, flapWave, baseCol);
         } else {
            buildFeatheredWing(em, side, s, S, E, W, T, flapWave, spread, baseCol);
         }
      }
   }

   // ═════════════════════════ REALISTIC FEATHERED WINGS (36 curved feathers / wing) ═════════════════════════
   private static void buildFeatheredWing(
      TexEmitter em, int side, float s,
      Vector3f S, Vector3f E, Vector3f W, Vector3f T,
      float flapWave, float spread, int baseCol
   ) {
      // Layer 1: 11 Primary flight feathers sweeping outward from wrist -> wingtip (cell 0,0)
      for (int i = 0; i < 11; i++) {
         float u = i / 10.0F;
         Vector3f root = bezier(W, new Vector3f(W).lerp(T, 0.55F).add(0, -0.02F * s, 0), T, u);
         // Splay primaries gracefully like a real soaring eagle / swan wing
         float len = (0.44F + 0.30F * (float)Math.sin(Math.pow(u, 0.72) * Math.PI * 0.86)) * s;
         float width = (0.145F - u * 0.032F) * s;
         float fx = side * (0.20F + u * 0.72F * (0.72F + 0.28F * spread));
         float fy = 0.88F - u * 0.68F;
         float fz = 0.16F + (1.0F - u) * 0.10F + flapWave * 0.10F * u;
         Vector3f dir = new Vector3f(fx, fy, fz).normalize();
         float curveDown = 0.085F * s + u * 0.045F * s;
         float curveBack = (0.04F + flapWave * 0.05F) * s;
         int col = scaleRgb(baseCol, 0.90F + (i % 3) * 0.045F);
         // Subtle Z layering so adjacent overlapping feathers never Z-fight
         root.z += i * 0.0022F * s;
         emitCurvedFeather(em, root, dir, len, width, curveDown, curveBack, side, 0, col);
      }

      // Layer 2: 11 Secondary flight feathers forming a continuous lush wing curtain (cell 1,0)
      for (int i = 0; i < 11; i++) {
         float u = i / 10.0F;
         Vector3f root = new Vector3f(E).lerp(W, u);
         root.z += 0.016F * s + i * 0.0018F * s;
         float len = (0.40F + 0.16F * (float)Math.sin(u * Math.PI * 0.9)) * s;
         float width = 0.155F * s;
         Vector3f dir = new Vector3f(side * (0.04F + u * 0.20F), 0.94F - u * 0.14F, 0.18F + flapWave * 0.06F).normalize();
         int col = scaleRgb(baseCol, 0.88F + ((i + 1) % 3) * 0.048F);
         emitCurvedFeather(em, root, dir, len, width, 0.065F * s, 0.032F * s, side, 1, col);
      }

      // Layer 3: 8 Upper Covert feathers overlapping roots cleanly (cell 0,1)
      for (int i = 0; i < 8; i++) {
         float u = i / 7.0F;
         Vector3f root = bezier(S, E, W, u * 0.92F + 0.04F);
         root.z += 0.032F * s + i * 0.0018F * s;
         root.y -= 0.015F * s;
         float len = (0.27F + 0.12F * (float)Math.sin(u * Math.PI)) * s;
         float width = 0.155F * s;
         Vector3f dir = new Vector3f(side * (0.08F + u * 0.34F), 0.92F - u * 0.22F, 0.16F).normalize();
         int col = scaleRgb(baseCol, 0.94F + (i % 2) * 0.04F);
         emitCurvedFeather(em, root, dir, len, width, 0.045F * s, 0.025F * s, side, 2, col);
      }

      // Layer 4: 6 Soft Shoulder Scapular plumes blending directly into the player's upper back (cell 1,1)
      for (int i = 0; i < 6; i++) {
         float u = i / 5.0F;
         Vector3f root = new Vector3f(S).lerp(E, u * 0.85F);
         root.z += 0.046F * s + i * 0.0016F * s;
         root.y -= 0.025F * s;
         float len = (0.19F + u * 0.10F) * s;
         float width = 0.145F * s;
         Vector3f dir = new Vector3f(side * (0.04F + u * 0.18F), 0.96F, 0.10F).normalize();
         int col = scaleRgb(baseCol, 0.92F + (i % 2) * 0.06F);
         emitCurvedFeather(em, root, dir, len, width, 0.030F * s, 0.018F * s, side, 3, col);
      }
   }

   /**
    * Renders one gracefully arched 4-segment curved feather strip mapped onto cell (0..3) of the 2x2 feather atlas.
    */
   private static void emitCurvedFeather(
      TexEmitter em, Vector3f root, Vector3f dir, float len, float width,
      float curveDown, float curveBack, int side, int cell, int col
   ) {
      float u0 = (cell & 1) * 0.5F;
      float v0 = ((cell >> 1) & 1) * 0.5F;
      float u1 = u0 + 0.5F;
      float v1 = v0 + 0.5F;
      // Flip primary feather horizontally on left wing so asymmetric leading edge always faces forward!
      float leftU = side > 0 ? u0 : u1;
      float rightU = side > 0 ? u1 : u0;

      // Local basis: sideAxis perpendicular to feather direction in XY/Z plane
      Vector3f ref = Math.abs(dir.z) < 0.88F ? new Vector3f(0, 0, 1) : new Vector3f(0, 1, 0);
      Vector3f sideVec = new Vector3f(dir).cross(ref).normalize();
      if (sideVec.x * side < 0.0F) {
         sideVec.negate();
      }
      Vector3f camber = new Vector3f(sideVec).cross(dir).normalize();

      int segs = 4;
      float hw = width * 0.5F;
      Vector3f prevL = null, prevR = null;
      float prevV = v1;

      for (int i = 0; i <= segs; i++) {
         float t = i / (float)segs;
         // Smooth organic droop & flap curvature along feather shaft
         float droop = curveDown * t * t;
         float arch = curveBack * (float)Math.sin(t * Math.PI * 0.85);
         Vector3f c = new Vector3f(root)
            .add(dir.x * len * t, dir.y * len * t + droop, dir.z * len * t + arch)
            .add(camber.x * arch * 0.35F, camber.y * arch * 0.35F, camber.z * arch * 0.35F);

         Vector3f curL = new Vector3f(c).sub(sideVec.x * hw, sideVec.y * hw, sideVec.z * hw);
         Vector3f curR = new Vector3f(c).add(sideVec.x * hw, sideVec.y * hw, sideVec.z * hw);
         // Image row 0 = tip (v0), row 1 = root (v1)
         float curV = Mth.lerp(t, v1, v0);

         if (prevL != null) {
            em.quad(
               prevL.x, prevL.y, prevL.z, leftU, prevV,
               prevR.x, prevR.y, prevR.z, rightU, prevV,
               curR.x, curR.y, curR.z, rightU, curV,
               curL.x, curL.y, curL.z, leftU, curV,
               col
            );
         }
         prevL = curL;
         prevR = curR;
         prevV = curV;
      }
   }

   // ═════════════════════════ ANATOMICAL DRAGON WING (curved tubes + 4x5 veined membranes) ═════════════════════════
   private static void buildDragonWing(
      TexEmitter em, int side, float s,
      Vector3f S, Vector3f E, Vector3f W, Vector3f T,
      float flapWave, int tintCol
   ) {
      int boneCol = scaleRgb(tintCol, 0.32F);
      // 4 arched radiating finger phalanges curving down & back
      Vector3f[] tips = new Vector3f[4];
      float[] lens = {0.72F, 0.66F, 0.56F, 0.44F};
      float[] fx = {0.76F, 0.44F, 0.16F, -0.08F};
      float[] fy = {0.42F, 0.72F, 0.88F, 0.84F};
      for (int i = 0; i < 4; i++) {
         Vector3f d = new Vector3f(side * fx[i], fy[i], 0.18F + i * 0.04F + flapWave * 0.12F).normalize();
         tips[i] = new Vector3f(W).add(d.x * lens[i] * s, d.y * lens[i] * s, d.z * lens[i] * s);
      }

      // Smooth 6-sided tapered horn-bone wing arm (zero blocky cubes!)
      emitBoneTube(em, S, E, 0.028F * s, 0.022F * s, boneCol);
      emitBoneTube(em, E, W, 0.022F * s, 0.019F * s, boneCol);
      emitBoneTube(em, W, T, 0.018F * s, 0.004F * s, boneCol);

      // Curved upper thumb claw horn rising at wrist joint
      Vector3f clawMid = new Vector3f(W).add(side * 0.03F * s, -0.09F * s, -0.01F * s);
      Vector3f clawTip = new Vector3f(W).add(side * 0.08F * s, -0.17F * s, -0.06F * s);
      emitBoneTube(em, W, clawMid, 0.014F * s, 0.009F * s, boneCol);
      emitBoneTube(em, clawMid, clawTip, 0.009F * s, 0.002F * s, scaleRgb(tintCol, 0.55F));

      // Slightly arched finger bones
      Vector3f[] mids = new Vector3f[4];
      for (int i = 0; i < 4; i++) {
         mids[i] = new Vector3f(W).lerp(tips[i], 0.48F).add(0.0F, -0.035F * s, 0.03F * s);
         emitBoneTube(em, W, mids[i], 0.015F * s, 0.010F * s, boneCol);
         emitBoneTube(em, mids[i], tips[i], 0.010F * s, 0.003F * s, boneCol);
      }

      // Subdivided curved scalloped leather membranes stretched between every pair of fingers
      for (int i = 0; i < 3; i++) {
         emitMembranePanel(em, W, mids[i], tips[i], mids[i + 1], tips[i + 1], 0.075F * s, tintCol);
      }
      // Inner membrane stretching from innermost finger back to player's lower torso flank
      Vector3f bodyAnchor = new Vector3f(S.x + side * 0.02F * s, S.y + 0.36F * s, S.z + 0.01F * s);
      Vector3f bodyMid = new Vector3f(W).lerp(bodyAnchor, 0.50F).add(0, -0.02F * s, 0.03F * s);
      emitMembranePanel(em, W, mids[3], tips[3], bodyMid, bodyAnchor, 0.085F * s, tintCol);
   }

   /**
    * Renders a smooth 4x4 curved scalloped membrane quad patch mapped across [0..1]x[0..1] of never_dragon.png.
    */
   private static void emitMembranePanel(
      TexEmitter em,
      Vector3f root,
      Vector3f leftMid, Vector3f leftTip,
      Vector3f rightMid, Vector3f rightTip,
      float scallopLift,
      int col
   ) {
      int segsU = 4;
      int segsV = 4;
      Vector3f[][] grid = new Vector3f[segsV + 1][segsU + 1];
      for (int iv = 0; iv <= segsV; iv++) {
         float v = iv / (float)segsV;
         Vector3f l = bezier(root, leftMid, leftTip, v);
         Vector3f r = bezier(root, rightMid, rightTip, v);
         for (int iu = 0; iu <= segsU; iu++) {
            float u = iu / (float)segsU;
            float arch = (float)Math.sin(u * Math.PI);
            Vector3f p = new Vector3f(l).lerp(r, u);
            // Realistic bat/dragon taut scalloped arch along trailing edge
            p.y -= scallopLift * arch * v * v;
            p.z += 0.022F * arch * v;
            grid[iv][iu] = p;
         }
      }
      for (int iv = 0; iv < segsV; iv++) {
         float v0 = iv / (float)segsV;
         float v1 = (iv + 1) / (float)segsV;
         for (int iu = 0; iu < segsU; iu++) {
            float u0 = iu / (float)segsU;
            float u1 = (iu + 1) / (float)segsU;
            Vector3f a = grid[iv][iu];
            Vector3f b = grid[iv][iu + 1];
            Vector3f c = grid[iv + 1][iu + 1];
            Vector3f d = grid[iv + 1][iu];
            em.quad(
               a.x, a.y, a.z, u0, v0,
               b.x, b.y, b.z, u1, v0,
               c.x, c.y, c.z, u1, v1,
               d.x, d.y, d.z, u0, v1,
               col
            );
         }
      }
   }

   private static void emitBoneTube(TexEmitter em, Vector3f p0, Vector3f p1, float r0, float r1, int col) {
      Vector3f dir = new Vector3f(p1).sub(p0);
      if (dir.lengthSquared() < 1.0E-6F) return;
      dir.normalize();
      Vector3f ref = Math.abs(dir.z) < 0.88F ? new Vector3f(0, 0, 1) : new Vector3f(0, 1, 0);
      Vector3f u = new Vector3f(dir).cross(ref).normalize();
      Vector3f v = new Vector3f(u).cross(dir).normalize();
      int sides = 6;
      Vector3f[] a = new Vector3f[sides];
      Vector3f[] b = new Vector3f[sides];
      for (int i = 0; i < sides; i++) {
         double ang = Math.PI * 2.0 * i / sides;
         float ca = (float)Math.cos(ang), sa = (float)Math.sin(ang);
         a[i] = new Vector3f(p0).add((u.x * ca + v.x * sa) * r0, (u.y * ca + v.y * sa) * r0, (u.z * ca + v.z * sa) * r0);
         b[i] = new Vector3f(p1).add((u.x * ca + v.x * sa) * r1, (u.y * ca + v.y * sa) * r1, (u.z * ca + v.z * sa) * r1);
      }
      for (int i = 0; i < sides; i++) {
         int n = (i + 1) % sides;
         em.quad(
            a[i].x, a[i].y, a[i].z, 0.08F, 0.05F,
            a[n].x, a[n].y, a[n].z, 0.14F, 0.05F,
            b[n].x, b[n].y, b[n].z, 0.14F, 0.12F,
            b[i].x, b[i].y, b[i].z, 0.08F, 0.12F,
            col
         );
      }
   }

   private static Vector3f bezier(Vector3f a, Vector3f b, Vector3f c, float t) {
      float inv = 1.0F - t;
      return new Vector3f(
         inv * inv * a.x + 2.0F * inv * t * b.x + t * t * c.x,
         inv * inv * a.y + 2.0F * inv * t * b.y + t * t * c.y,
         inv * inv * a.z + 2.0F * inv * t * b.z + t * t * c.z
      );
   }

   private static Vector3f rotVec(float x, float y, float z, float rx, float ry, float rz) {
      return new Vector3f(x, y, z).rotate(new Quaternionf().rotationYXZ(ry, rx, rz));
   }

   private static int shadeRgb(int argb, float nx, float ny, float nz) {
      float ndl = Math.abs(nx * LIGHT_DIR.x + ny * LIGHT_DIR.y + nz * LIGHT_DIR.z);
      float f = 0.72F + 0.28F * ndl;
      int a = (argb >>> 24) & 0xFF;
      int r = Math.min(255, Math.round(((argb >> 16) & 0xFF) * f));
      int g = Math.min(255, Math.round(((argb >> 8) & 0xFF) * f));
      int b = Math.min(255, Math.round((argb & 0xFF) * f));
      return (a << 24) | (r << 16) | (g << 8) | b;
   }

   private static int scaleRgb(int argb, float factor) {
      int a = (argb >>> 24) & 0xFF;
      int r = Math.clamp(Math.round(((argb >> 16) & 0xFF) * factor), 0, 255);
      int g = Math.clamp(Math.round(((argb >> 8) & 0xFF) * factor), 0, 255);
      int b = Math.clamp(Math.round((argb & 0xFF) * factor), 0, 255);
      return (a << 24) | (r << 16) | (g << 8) | b;
   }
}
