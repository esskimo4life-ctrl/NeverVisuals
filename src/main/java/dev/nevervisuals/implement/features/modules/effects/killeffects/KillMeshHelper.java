package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Shared PBR lighting, 3D mesh builders (POSITION_COLOR + NEW_ENTITY), and terrain-colliding debris physics.
 */
public final class KillMeshHelper {
   static final int FULL_BRIGHT = 15728880;
   static final double TAU = Math.PI * 2.0;
   static final Vec3 SUN_DIR = new Vec3(0.35, 0.88, 0.30).normalize();

   record TerrainShard(
      double ox, double oy, double oz,
      double vx, double vy, double vz,
      double sx, double sy, double sz,
      double rx0, double ry0, double rz0,
      double vrx, double vry, double vrz,
      int rgb, double phase, boolean crystal
   ) {
   }

   record SimPose(double x, double y, double z, double rx, double ry, double rz, boolean settled) {
   }

   private KillMeshHelper() {
   }

   static SimPose simulateAt(
      TerrainShard s, double dt, double ox, double oy, double oz,
      ShahedDebrisTerrain terrain, double gravity, double bounce, double friction
   ) {
      double px = s.ox;
      double py = s.oy;
      double pz = s.oz;
      double vx = s.vx;
      double vy = s.vy;
      double vz = s.vz;
      double radius = Math.max(0.02, Math.max(s.sy, Math.min(s.sx, s.sz) * 0.7));
      int steps = Math.max(1,(int)Math.ceil(dt*40));
      double drag = gravity<3 ? 0.95 : 0.095;
      boolean settled = false;
      double spinAccum = 0.0;

      for (int i = 0; i < steps; i++) {
         double h=Math.min(.025,Math.max(0,dt-i*.025));
         double attenuation=1/(1+drag*h);
         vx*=attenuation;
         vz*=attenuation;
         vy*=attenuation;
         double prevBottom = py - radius;
         py -= .5 * gravity * h * h;
         px += vx * h;
         py += vy * h;
         vy -= gravity*h;
         pz += vz * h;
         double floorY = terrain != null ? terrain.floor(px, pz, prevBottom, py - radius) : Double.NEGATIVE_INFINITY;
         if (floorY == Double.NEGATIVE_INFINITY) {
            if (terrain==null || (i==0 && prevBottom<0)) floorY=0;
         }
         double targetBottom = floorY + radius;
         if (py <= targetBottom) {
            py = targetBottom;
            if (Math.abs(vy) < 0.45) {
               vy = 0.0;
               vx *= Math.pow(friction * 0.65, h * 20.0);
               vz *= Math.pow(friction * 0.65, h * 20.0);
               if (vx * vx + vz * vz < 0.04) {
                  settled = true;
               }
            } else {
               vy = -vy * bounce / (1 + .035*Math.abs(vy));
               vx *= friction;
               vz *= friction;
            }
         }
         if (settled) break;
         if (!settled) {
            double speedFactor = Math.clamp((Math.abs(vx) + Math.abs(vy) + Math.abs(vz)) * 0.35, 0.12, 1.0);
            spinAccum += h * speedFactor;
         }
      }

      return new SimPose(
         ox + px, oy + py, oz + pz,
         s.rx0 + s.vrx * spinAccum,
         s.ry0 + s.vry * spinAccum,
         s.rz0 + s.vrz * spinAccum,
         settled
      );
   }

   static int shadeRgb(
      int baseRgb, Vec3 normal, Vec3 viewDir, Vec3 sunDir,
      double specPower, double specStrength, double fresnelStrength, double ambient
   ) {
      if (normal.dot(viewDir) < 0.0) {
         normal = normal.scale(-1.0);
      }
      double ndl = Math.max(0.0, normal.dot(sunDir));
      double hemi = 0.56 + 0.44 * normal.y;
      double diff = (0.42 * hemi + 0.72 * ndl) * ambient;
      double ndh = Math.max(0.0, normal.dot(sunDir.add(viewDir).normalize()));
      double spec = specStrength > 0.0 ? Math.pow(ndh, specPower) * specStrength * ambient : 0.0;
      double fresnel = fresnelStrength > 0.0
         ? Math.pow(1.0 - Math.clamp(normal.dot(viewDir), 0.0, 1.0), 3.0) * fresnelStrength * ambient
         : 0.0;
      double r = (((baseRgb >> 16) & 0xFF) / 255.0) * diff + spec + fresnel;
      double g = (((baseRgb >> 8) & 0xFF) / 255.0) * diff + spec + fresnel;
      double b = ((baseRgb & 0xFF) / 255.0) * diff + spec * 1.04 + fresnel * 1.1;
      int ir = Math.clamp((int) Math.round(r * 255.0), 0, 255);
      int ig = Math.clamp((int) Math.round(g * 255.0), 0, 255);
      int ib = Math.clamp((int) Math.round(b * 255.0), 0, 255);
      return (ir << 16) | (ig << 8) | ib;
   }

   static int argb(int rgb, double alpha) {
      int ia = Math.clamp((int) Math.round(alpha * 255.0), 0, 255);
      return (ia << 24) | (rgb & 0x00FFFFFF);
   }

   static int mixRgb(int a, int b, double t) {
      double f = Mth.clamp(t, 0.0, 1.0);
      int r = (int) Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * f);
      int g = (int) Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * f);
      int bl = (int) Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * f);
      return (Math.clamp(r, 0, 255) << 16) | (Math.clamp(g, 0, 255) << 8) | Math.clamp(bl, 0, 255);
   }

   /**
    * Renders an articulated translucent ghostly Minecraft player silhouette
    * (head, torso, angled arms, trailing legs — NO crude spheres!).
    */
   public static void emitGhostPlayerSilhouette(
      Matrix4f mat, VertexConsumer vc,
      double ox, double floorY, double oz,
      double yaw, double scale,
      int primaryRgb, int rimRgb, double alpha, double sec
   ) {
      if (alpha <= 0.01 || scale <= 0.01) {
         return;
      }
      double sway = Math.sin(sec * 2.4) * 0.06;
      double armRaise = -0.32 + Math.sin(sec * 2.8) * 0.12;
      double legTrail = 0.18 + Math.cos(sec * 2.6) * 0.08;
      double c = Math.cos(yaw), s = Math.sin(yaw);

      // Helper coordinates rotated by yaw
      java.util.function.BiConsumer<double[], Integer> part = (args, col) -> {
         double lx = args[0] * scale, ly = args[1] * scale, lz = args[2] * scale;
         double wx = ox + lx * c + lz * s;
         double wz = oz - lx * s + lz * c;
         emitShadedBox(
            mat, vc, wx, floorY + ly, wz,
            args[3] * scale, args[4] * scale, args[5] * scale,
            args[6], yaw, args[7],
            col, alpha * args[8], 22, 0.55, 0.45, 1.0
         );
      };

      // Head (0.50 x 0.50 x 0.50) + subtle bright inner face core
      part.accept(new double[]{0.0, 1.56, 0.0, 0.24, 0.24, 0.24, sway * 0.5, sway * 0.3, 0.92}, rimRgb);
      // Torso (0.50 x 0.75 x 0.25)
      part.accept(new double[]{0.0, 0.98, 0.0, 0.24, 0.35, 0.12, 0.04, 0.0, 0.84}, primaryRgb);
      // Left & right arms angled softly outward and gently lifted
      part.accept(new double[]{-0.38, 1.00, 0.02, 0.11, 0.34, 0.11, armRaise, -0.26, 0.76}, primaryRgb);
      part.accept(new double[]{0.38, 1.00, 0.02, 0.11, 0.34, 0.11, armRaise, 0.26, 0.76}, primaryRgb);
      // Trailing translucent legs drifting slightly back as soul ascends
      part.accept(new double[]{-0.13, 0.34, -0.06, 0.11, 0.33, 0.11, legTrail, -0.06, 0.58}, primaryRgb);
      part.accept(new double[]{0.13, 0.34, -0.06, 0.11, 0.33, 0.11, legTrail + 0.08, 0.06, 0.58}, primaryRgb);
   }

   static void vtx(Matrix4f mat, VertexConsumer vc, double x, double y, double z, int argb) {
      vc.addVertex(mat, (float) x, (float) y, (float) z)
         .setColor((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF);
   }

   static void emitShadedBox(
      Matrix4f mat, VertexConsumer vc,
      double cx, double cy, double cz,
      double hx, double hy, double hz,
      double rx, double ry, double rz,
      int rgb, double alpha, double specPower, double specStrength, double fresnelStrength, double ambient
   ) {
      if (alpha <= 0.005 || Math.min(hx, Math.min(hy, hz)) < 0.0005) {
         return;
      }
      Quaternionf q = new Quaternionf().rotationYXZ((float) ry, (float) rx, (float) rz);
      Vector3f u = new Vector3f(1.0F, 0.0F, 0.0F).rotate(q);
      Vector3f v = new Vector3f(0.0F, 1.0F, 0.0F).rotate(q);
      Vector3f w = new Vector3f(0.0F, 0.0F, 1.0F).rotate(q);

      Vec3 center = new Vec3(cx, cy, cz);
      Vec3 ax = new Vec3(u.x * hx, u.y * hx, u.z * hx);
      Vec3 ay = new Vec3(v.x * hy, v.y * hy, v.z * hy);
      Vec3 az = new Vec3(w.x * hz, w.y * hz, w.z * hz);

      emitShadedFace(mat, vc, center.add(az), ax, ay, new Vec3(w.x, w.y, w.z), rgb, alpha, specPower, specStrength, fresnelStrength, ambient);
      emitShadedFace(mat, vc, center.subtract(az), ax.scale(-1.0), ay, new Vec3(-w.x, -w.y, -w.z), rgb, alpha, specPower, specStrength, fresnelStrength, ambient);
      emitShadedFace(mat, vc, center.add(ax), az.scale(-1.0), ay, new Vec3(u.x, u.y, u.z), rgb, alpha, specPower, specStrength, fresnelStrength, ambient);
      emitShadedFace(mat, vc, center.subtract(ax), az, ay, new Vec3(-u.x, -u.y, -u.z), rgb, alpha, specPower, specStrength, fresnelStrength, ambient);
      emitShadedFace(mat, vc, center.add(ay), ax, az.scale(-1.0), new Vec3(v.x, v.y, v.z), rgb, alpha, specPower, specStrength, fresnelStrength, ambient);
      emitShadedFace(mat, vc, center.subtract(ay), ax, az, new Vec3(-v.x, -v.y, -v.z), rgb, alpha, specPower, specStrength, fresnelStrength, ambient);
   }

   private static void emitShadedFace(
      Matrix4f mat, VertexConsumer vc, Vec3 c, Vec3 u, Vec3 v, Vec3 n,
      int rgb, double alpha, double specPower, double specStrength, double fresnelStrength, double ambient
   ) {
      Vec3 viewDir = c.scale(-1.0).normalize();
      int shaded = shadeRgb(rgb, n, viewDir, SUN_DIR, specPower, specStrength, fresnelStrength, ambient);
      int col = argb(shaded, alpha);
      vtx(mat, vc, c.x - u.x - v.x, c.y - u.y - v.y, c.z - u.z - v.z, col);
      vtx(mat, vc, c.x + u.x - v.x, c.y + u.y - v.y, c.z + u.z - v.z, col);
      vtx(mat, vc, c.x + u.x + v.x, c.y + u.y + v.y, c.z + u.z + v.z, col);
      vtx(mat, vc, c.x - u.x + v.x, c.y - u.y + v.y, c.z - u.z + v.z, col);
   }

   static void emitHexCrystal(
      Matrix4f mat, VertexConsumer vc,
      double bx, double by, double bz,
      double dirX, double dirY, double dirZ,
      double totalH, double radius,
      int rgb, double alpha, double specPower, double specStrength, double fresnelStrength, double ambient
   ) {
      Vec3 dir = new Vec3(dirX, dirY, dirZ);
      double len = dir.length();
      dir = len > 1.0E-6 ? dir.scale(1.0 / len) : new Vec3(0.0, 1.0, 0.0);
      double bodyHalfH = totalH * 0.34;
      double tipH = totalH * 0.32;
      double cx = bx + dir.x * bodyHalfH;
      double cy = by + dir.y * bodyHalfH;
      double cz = bz + dir.z * bodyHalfH;
      double rx = Math.acos(Math.clamp(dir.y, -1.0, 1.0));
      double ry = Math.atan2(dir.x, dir.z);
      int tipRgb = mixRgb(rgb, 0xFFFFFF, 0.35);
      emitHexCrystal(mat, vc, cx, cy, cz, radius, bodyHalfH, tipH, rx, ry, 0.0, rgb, tipRgb, alpha, specPower, specStrength, ambient);
   }

   /**
    * 6-sided faceted crystal prism tapering into a pyramidal tip (realistic ice monoliths & crystal shards).
    */
   static void emitHexCrystal(
      Matrix4f mat, VertexConsumer vc,
      double cx, double cy, double cz,
      double radius, double bodyHalfH, double tipH,
      double rx, double ry, double rz,
      int baseRgb, int tipRgb, double alpha, double specPower, double specStrength, double ambient
   ) {
      if (alpha <= 0.005 || radius <= 0.001) {
         return;
      }
      Quaternionf q = new Quaternionf().rotationYXZ((float) ry, (float) rx, (float) rz);
      Vector3f ux = new Vector3f(1.0F, 0.0F, 0.0F).rotate(q);
      Vector3f uy = new Vector3f(0.0F, 1.0F, 0.0F).rotate(q);
      Vector3f uz = new Vector3f(0.0F, 0.0F, 1.0F).rotate(q);
      Vec3 X = new Vec3(ux.x, ux.y, ux.z);
      Vec3 Y = new Vec3(uy.x, uy.y, uy.z);
      Vec3 Z = new Vec3(uz.x, uz.y, uz.z);
      Vec3 center = new Vec3(cx, cy, cz);
      Vec3 botCenter = center.subtract(Y.scale(bodyHalfH));
      Vec3 topCenter = center.add(Y.scale(bodyHalfH));
      Vec3 apex = topCenter.add(Y.scale(tipH));

      int sides = 6;
      Vec3[] bot = new Vec3[sides];
      Vec3[] top = new Vec3[sides];
      for (int i = 0; i < sides; i++) {
         double a = TAU * i / sides;
         Vec3 radial = X.scale(Math.cos(a) * radius).add(Z.scale(Math.sin(a) * radius));
         bot[i] = botCenter.add(radial);
         top[i] = topCenter.add(radial.scale(0.84));
      }

      for (int i = 0; i < sides; i++) {
         int next = (i + 1) % sides;
         Vec3 midSide = bot[i].add(top[next]).scale(0.5);
         Vec3 sideN = top[i].subtract(bot[i]).cross(bot[next].subtract(bot[i])).normalize();
         Vec3 viewSide = midSide.scale(-1.0).normalize();
         int sideCol = argb(shadeRgb(baseRgb, sideN, viewSide, SUN_DIR, specPower, specStrength, 0.22, ambient), alpha);
         int topSideCol = argb(shadeRgb(tipRgb, sideN, viewSide, SUN_DIR, specPower, specStrength * 1.15, 0.28, ambient), alpha);
         vtx(mat, vc, bot[i].x, bot[i].y, bot[i].z, sideCol);
         vtx(mat, vc, bot[next].x, bot[next].y, bot[next].z, sideCol);
         vtx(mat, vc, top[next].x, top[next].y, top[next].z, topSideCol);
         vtx(mat, vc, top[i].x, top[i].y, top[i].z, topSideCol);

         // Pyramid tip face
         Vec3 tipMid = top[i].add(top[next]).add(apex).scale(1.0 / 3.0);
         Vec3 tipN = apex.subtract(top[i]).cross(top[next].subtract(top[i])).normalize();
         Vec3 viewTip = tipMid.scale(-1.0).normalize();
         int tipCol = argb(shadeRgb(tipRgb, tipN, viewTip, SUN_DIR, specPower * 1.2, specStrength * 1.35, 0.32, ambient), alpha);
         vtx(mat, vc, top[i].x, top[i].y, top[i].z, topSideCol);
         vtx(mat, vc, top[next].x, top[next].y, top[next].z, topSideCol);
         vtx(mat, vc, apex.x, apex.y, apex.z, tipCol);
         vtx(mat, vc, apex.x, apex.y, apex.z, tipCol);
      }
      // Bottom cap (two quads covering hexagon)
      int botCol = argb(shadeRgb(baseRgb, Y.scale(-1.0), botCenter.scale(-1.0).normalize(), SUN_DIR, specPower, specStrength * 0.5, 0.08, ambient), alpha);
      vtx(mat, vc, bot[0].x, bot[0].y, bot[0].z, botCol);
      vtx(mat, vc, bot[1].x, bot[1].y, bot[1].z, botCol);
      vtx(mat, vc, bot[2].x, bot[2].y, bot[2].z, botCol);
      vtx(mat, vc, bot[3].x, bot[3].y, bot[3].z, botCol);
      vtx(mat, vc, bot[0].x, bot[0].y, bot[0].z, botCol);
      vtx(mat, vc, bot[3].x, bot[3].y, bot[3].z, botCol);
      vtx(mat, vc, bot[4].x, bot[4].y, bot[4].z, botCol);
      vtx(mat, vc, bot[5].x, bot[5].y, bot[5].z, botCol);
   }

   /**
    * Volumetric multi-sided 3D tube segment between two 3D points (tapered radii supported).
    */
   static void emitTube(
      Matrix4f mat, VertexConsumer vc,
      Vec3 p0, Vec3 p1, double r0, double r1, int sides,
      int rgb, double alpha, boolean lit, double ambient
   ) {
      if (alpha <= 0.005) {
         return;
      }
      Vec3 dir = p1.subtract(p0);
      double len = dir.length();
      if (len < 1.0E-5) {
         return;
      }
      dir = dir.scale(1.0 / len);
      Vec3 ref = Math.abs(dir.y) < 0.92 ? new Vec3(0.0, 1.0, 0.0) : new Vec3(1.0, 0.0, 0.0);
      Vec3 u = dir.cross(ref).normalize();
      Vec3 v = u.cross(dir).normalize();
      Vec3 mid = p0.add(p1).scale(0.5);
      Vec3 viewDir = mid.scale(-1.0).normalize();

      for (int i = 0; i < sides; i++) {
         double a0 = TAU * i / sides;
         double a1 = TAU * (i + 1) / sides;
         Vec3 n0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
         Vec3 n1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));
         Vec3 nAvg = n0.add(n1).normalize();
         int c = lit
            ? argb(shadeRgb(rgb, nAvg, viewDir, SUN_DIR, 18.0, 0.28, 0.16, ambient), alpha)
            : argb(rgb, alpha);

         Vec3 q00 = p0.add(n0.scale(r0));
         Vec3 q01 = p0.add(n1.scale(r0));
         Vec3 q11 = p1.add(n1.scale(r1));
         Vec3 q10 = p1.add(n0.scale(r1));

         vtx(mat, vc, q00.x, q00.y, q00.z, c);
         vtx(mat, vc, q01.x, q01.y, q01.z, c);
         vtx(mat, vc, q11.x, q11.y, q11.z, c);
         vtx(mat, vc, q10.x, q10.y, q10.z, c);
      }
   }

   static void emitShadedSphere(
      Matrix4f mat, VertexConsumer vc,
      double cx, double cy, double cz, double r,
      int stacks, int slices, int rgb, double alpha,
      boolean lit, double specPower, double specStrength, double ambient
   ) {
      if (alpha <= 0.005 || r <= 0.001) {
         return;
      }
      Vec3 viewDir = new Vec3(-cx, -cy, -cz).normalize();
      for (int i = 0; i < stacks; i++) {
         double phi0 = Math.PI * i / stacks;
         double phi1 = Math.PI * (i + 1) / stacks;
         for (int j = 0; j < slices; j++) {
            double th0 = TAU * j / slices;
            double th1 = TAU * (j + 1) / slices;
            Vec3 p00 = spherePt(phi0, th0);
            Vec3 p10 = spherePt(phi1, th0);
            Vec3 p11 = spherePt(phi1, th1);
            Vec3 p01 = spherePt(phi0, th1);
            int c;
            if (lit) {
               Vec3 nAvg = p00.add(p10).add(p11).add(p01).normalize();
               c = argb(shadeRgb(rgb, nAvg, viewDir, SUN_DIR, specPower, specStrength, 0.18, ambient), alpha);
            } else {
               c = argb(rgb, alpha);
            }
            vtx(mat, vc, cx + p00.x * r, cy + p00.y * r, cz + p00.z * r, c);
            vtx(mat, vc, cx + p10.x * r, cy + p10.y * r, cz + p10.z * r, c);
            vtx(mat, vc, cx + p11.x * r, cy + p11.y * r, cz + p11.z * r, c);
            vtx(mat, vc, cx + p01.x * r, cy + p01.y * r, cz + p01.z * r, c);
         }
      }
   }

   /**
    * Expanding translucent hemisphere dome with Fresnel edge brightening (shockwave condensation / lensing).
    */
   static void emitFresnelDome(
      Matrix4f mat, VertexConsumer vc,
      double cx, double cy, double cz, double r,
      int stacks, int slices, int rgb, double alpha
   ) {
      if (alpha <= 0.005 || r <= 0.01) {
         return;
      }
      Vec3 viewDir = new Vec3(-cx, -cy, -cz).normalize();
      for (int i = 0; i < stacks; i++) {
         double phi0 = (Math.PI * 0.5) * i / stacks;
         double phi1 = (Math.PI * 0.5) * (i + 1) / stacks;
         for (int j = 0; j < slices; j++) {
            double th0 = TAU * j / slices;
            double th1 = TAU * (j + 1) / slices;
            Vec3 p00 = spherePt(phi0, th0);
            Vec3 p10 = spherePt(phi1, th0);
            Vec3 p11 = spherePt(phi1, th1);
            Vec3 p01 = spherePt(phi0, th1);
            Vec3 nAvg = p00.add(p10).add(p11).add(p01).normalize();
            double fresnel = Math.pow(1.0 - Math.abs(nAvg.dot(viewDir)), 1.65);
            double edgeFade = smooth(0.0, 0.25, Math.cos(phi1));
            int c = argb(mixRgb(rgb, 0xFFFFFF, fresnel * 0.45), alpha * (0.18 + 0.82 * fresnel) * edgeFade);
            vtx(mat, vc, cx + p00.x * r, cy + p00.y * r, cz + p00.z * r, c);
            vtx(mat, vc, cx + p10.x * r, cy + p10.y * r, cz + p10.z * r, c);
            vtx(mat, vc, cx + p11.x * r, cy + p11.y * r, cz + p11.z * r, c);
            vtx(mat, vc, cx + p01.x * r, cy + p01.y * r, cz + p01.z * r, c);
         }
      }
   }

   static Vec3 spherePt(double phi, double theta) {
      double sp = Math.sin(phi);
      return new Vec3(sp * Math.sin(theta), Math.cos(phi), sp * Math.cos(theta));
   }

   static void emitTiltedRing(
      Matrix4f mat, VertexConsumer vc, double cx, double cy, double cz,
      double rIn, double rOut, int segs, int rgb, double alpha, double rot, double tiltX, double tiltZ
   ) {
      if (alpha <= 0.005) {
         return;
      }
      Quaternionf q = new Quaternionf().rotationXYZ((float) tiltX, (float) rot, (float) tiltZ);
      Vector3f ux = new Vector3f(1.0F, 0.0F, 0.0F).rotate(q);
      Vector3f uz = new Vector3f(0.0F, 0.0F, 1.0F).rotate(q);
      int outerCol = argb(rgb, alpha * 0.12);
      int innerCol = argb(rgb, alpha);

      for (int i = 0; i < segs; i++) {
         double a0 = TAU * i / segs;
         double a1 = TAU * (i + 1) / segs;
         double c0 = Math.cos(a0);
         double s0 = Math.sin(a0);
         double c1 = Math.cos(a1);
         double s1 = Math.sin(a1);

         vtx(mat, vc, cx + (ux.x * c0 + uz.x * s0) * rIn, cy + (ux.y * c0 + uz.y * s0) * rIn, cz + (ux.z * c0 + uz.z * s0) * rIn, innerCol);
         vtx(mat, vc, cx + (ux.x * c0 + uz.x * s0) * rOut, cy + (ux.y * c0 + uz.y * s0) * rOut, cz + (ux.z * c0 + uz.z * s0) * rOut, outerCol);
         vtx(mat, vc, cx + (ux.x * c1 + uz.x * s1) * rOut, cy + (ux.y * c1 + uz.y * s1) * rOut, cz + (ux.z * c1 + uz.z * s1) * rOut, outerCol);
         vtx(mat, vc, cx + (ux.x * c1 + uz.x * s1) * rIn, cy + (ux.y * c1 + uz.y * s1) * rIn, cz + (ux.z * c1 + uz.z * s1) * rIn, innerCol);
      }
   }

   static void emitFlatRing(
      Matrix4f mat, VertexConsumer vc, double cx, double cy, double cz,
      double rIn, double rOut, int segs, int rgb, double alpha, double rot
   ) {
      emitTiltedRing(mat, vc, cx, cy, cz, rIn, rOut, segs, rgb, alpha, rot, 0.0, 0.0);
   }

   static void emitDiamond(Matrix4f mat, VertexConsumer vc, double x, double y, double z, double rx, double ry, int argb) {
      vtx(mat, vc, x, y + ry, z, argb);
      vtx(mat, vc, x + rx, y, z, argb);
      vtx(mat, vc, x, y - ry, z, argb);
      vtx(mat, vc, x - rx, y, z, argb);

      vtx(mat, vc, x, y + ry, z, argb);
      vtx(mat, vc, x, y, z + rx, argb);
      vtx(mat, vc, x, y - ry, z, argb);
      vtx(mat, vc, x, y, z - rx, argb);
   }

   static void emitBeam(
      Matrix4f mat, VertexConsumer vc,
      double x0, double y0, double z0,
      double x1, double y1, double z1,
      double halfW, int argb
   ) {
      double dx = x1 - x0;
      double dy = y1 - y0;
      double dz = z1 - z0;
      double mx = -(x0 + x1) * 0.5;
      double my = -(y0 + y1) * 0.5;
      double mz = -(z0 + z1) * 0.5;
      double sx = dy * mz - dz * my;
      double sy = dz * mx - dx * mz;
      double sz = dx * my - dy * mx;
      double len = Math.sqrt(sx * sx + sy * sy + sz * sz);
      if (len < 1.0E-6) {
         return;
      }
      double k = halfW / len;
      sx *= k;
      sy *= k;
      sz *= k;
      vtx(mat, vc, x0 + sx, y0 + sy, z0 + sz, argb);
      vtx(mat, vc, x1 + sx, y1 + sy, z1 + sz, argb);
      vtx(mat, vc, x1 - sx, y1 - sy, z1 - sz, argb);
      vtx(mat, vc, x0 - sx, y0 - sy, z0 - sz, argb);
   }

   // =========================================================================
   // Textured Geometry Builders (NEW_ENTITY format)
   // =========================================================================
   static void emitTexturedQuad(
      PoseStack.Pose pose, VertexConsumer vc,
      Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
      float u0, float v0, float u1, float v1,
      Vec3 normal, int rgb, double alpha, boolean doubleSided
   ) {
      if (alpha <= 0.005) {
         return;
      }
      Matrix4f mat = pose.pose();
      int r = (rgb >> 16) & 0xFF;
      int g = (rgb >> 8) & 0xFF;
      int b = rgb & 0xFF;
      int a = Math.clamp((int) Math.round(alpha * 255.0), 0, 255);
      float nx = (float) normal.x;
      float ny = (float) normal.y;
      float nz = (float) normal.z;

      texVtx(pose, mat, vc, p0, u0, v1, r, g, b, a, nx, ny, nz);
      texVtx(pose, mat, vc, p1, u1, v1, r, g, b, a, nx, ny, nz);
      texVtx(pose, mat, vc, p2, u1, v0, r, g, b, a, nx, ny, nz);
      texVtx(pose, mat, vc, p3, u0, v0, r, g, b, a, nx, ny, nz);

      if (doubleSided) {
         texVtx(pose, mat, vc, p3, u0, v0, r, g, b, a, -nx, -ny, -nz);
         texVtx(pose, mat, vc, p2, u1, v0, r, g, b, a, -nx, -ny, -nz);
         texVtx(pose, mat, vc, p1, u1, v1, r, g, b, a, -nx, -ny, -nz);
         texVtx(pose, mat, vc, p0, u0, v1, r, g, b, a, -nx, -ny, -nz);
      }
   }

   static void emitGroundDecal(
      PoseStack.Pose pose, VertexConsumer vc,
      double cx, double cy, double cz,
      double radius, double rotY, int rgb, double alpha
   ) {
      if (alpha <= 0.005 || radius <= 0.005) {
         return;
      }
      double c = Math.cos(rotY) * radius;
      double s = Math.sin(rotY) * radius;
      Vec3 p0 = new Vec3(cx - c + s, cy, cz - s - c);
      Vec3 p1 = new Vec3(cx + c + s, cy, cz + s - c);
      Vec3 p2 = new Vec3(cx + c - s, cy, cz + s + c);
      Vec3 p3 = new Vec3(cx - c - s, cy, cz - s + c);
      emitTexturedQuad(pose, vc, p0, p1, p2, p3, 0.0F, 0.0F, 1.0F, 1.0F, new Vec3(0.0, 1.0, 0.0), rgb, alpha, true);
   }

   static void emitTiltedTexturedDisk(
      PoseStack.Pose pose, VertexConsumer vc,
      double cx, double cy, double cz,
      double radius, double rotY, double tiltX, double tiltZ,
      int rgb, double alpha
   ) {
      if (alpha <= 0.005 || radius <= 0.005) {
         return;
      }
      Quaternionf q = new Quaternionf().rotationXYZ((float) tiltX, (float) rotY, (float) tiltZ);
      Vector3f ux = new Vector3f((float) radius, 0.0F, 0.0F).rotate(q);
      Vector3f uz = new Vector3f(0.0F, 0.0F, (float) radius).rotate(q);
      Vector3f ny = new Vector3f(0.0F, 1.0F, 0.0F).rotate(q);
      Vec3 c = new Vec3(cx, cy, cz);
      Vec3 X = new Vec3(ux.x, ux.y, ux.z);
      Vec3 Z = new Vec3(uz.x, uz.y, uz.z);
      emitTexturedQuad(
         pose, vc,
         c.subtract(X).subtract(Z), c.add(X).subtract(Z), c.add(X).add(Z), c.subtract(X).add(Z),
         0.0F, 0.0F, 1.0F, 1.0F, new Vec3(ny.x, ny.y, ny.z), rgb, alpha, true
      );
   }

   static void emitBillboard(
      PoseStack.Pose pose, VertexConsumer vc,
      double cx, double cy, double cz,
      double halfW, double halfH, double roll, int rgb, double alpha
   ) {
      if (alpha <= 0.005 || halfW <= 0.001 || halfH <= 0.001) {
         return;
      }
      Vec3 forward = new Vec3(-cx, -cy, -cz);
      if (forward.lengthSqr() < 1.0E-8) {
         return;
      }
      forward = forward.normalize();
      Vec3 worldUp = Math.abs(forward.y) < 0.96 ? new Vec3(0.0, 1.0, 0.0) : new Vec3(1.0, 0.0, 0.0);
      Vec3 right0 = worldUp.cross(forward).normalize();
      Vec3 up0 = forward.cross(right0).normalize();
      double cr = Math.cos(roll);
      double sr = Math.sin(roll);
      Vec3 right = right0.scale(cr).add(up0.scale(sr)).scale(halfW);
      Vec3 up = up0.scale(cr).subtract(right0.scale(sr)).scale(halfH);
      Vec3 c = new Vec3(cx, cy, cz);
      emitTexturedQuad(
         pose, vc,
         c.subtract(right).subtract(up), c.add(right).subtract(up), c.add(right).add(up), c.subtract(right).add(up),
         0.0F, 0.0F, 1.0F, 1.0F, forward, rgb, alpha, true
      );
   }

   static void emitTexturedBox(
      PoseStack.Pose pose, VertexConsumer vc,
      double cx, double cy, double cz,
      double hx, double hy, double hz,
      double rx, double ry, double rz,
      float u0, float v0, float u1, float v1,
      int rgb, double alpha, double ambient
   ) {
      if (alpha <= 0.005 || Math.min(hx, Math.min(hy, hz)) < 0.0005) {
         return;
      }
      Quaternionf q = new Quaternionf().rotationYXZ((float) ry, (float) rx, (float) rz);
      Vector3f u = new Vector3f(1.0F, 0.0F, 0.0F).rotate(q);
      Vector3f v = new Vector3f(0.0F, 1.0F, 0.0F).rotate(q);
      Vector3f w = new Vector3f(0.0F, 0.0F, 1.0F).rotate(q);

      Vec3 center = new Vec3(cx, cy, cz);
      Vec3 ax = new Vec3(u.x * hx, u.y * hx, u.z * hx);
      Vec3 ay = new Vec3(v.x * hy, v.y * hy, v.z * hy);
      Vec3 az = new Vec3(w.x * hz, w.y * hz, w.z * hz);

      emitShadedTexFace(pose, vc, center.add(az), ax, ay, new Vec3(w.x, w.y, w.z), u0, v0, u1, v1, rgb, alpha, ambient);
      emitShadedTexFace(pose, vc, center.subtract(az), ax.scale(-1.0), ay, new Vec3(-w.x, -w.y, -w.z), u0, v0, u1, v1, rgb, alpha, ambient);
      emitShadedTexFace(pose, vc, center.add(ax), az.scale(-1.0), ay, new Vec3(u.x, u.y, u.z), u0, v0, u1, v1, rgb, alpha, ambient);
      emitShadedTexFace(pose, vc, center.subtract(ax), az, ay, new Vec3(-u.x, -u.y, -u.z), u0, v0, u1, v1, rgb, alpha, ambient);
      emitShadedTexFace(pose, vc, center.add(ay), ax, az.scale(-1.0), new Vec3(v.x, v.y, v.z), u0, v0, u1, v1, rgb, alpha, ambient);
      emitShadedTexFace(pose, vc, center.subtract(ay), ax, az, new Vec3(-v.x, -v.y, -v.z), u0, v0, u1, v1, rgb, alpha, ambient);
   }

   private static void emitShadedTexFace(
      PoseStack.Pose pose, VertexConsumer vc,
      Vec3 c, Vec3 u, Vec3 v, Vec3 n,
      float u0, float v0, float u1, float v1,
      int rgb, double alpha, double ambient
   ) {
      int shaded = shadeRgb(rgb, n, c.scale(-1.0).normalize(), SUN_DIR, 14.0, 0.14, 0.08, ambient);
      emitTexturedQuad(
         pose, vc,
         c.subtract(u).subtract(v), c.add(u).subtract(v), c.add(u).add(v), c.subtract(u).add(v),
         u0, v0, u1, v1, n, shaded, alpha, false
      );
   }

   private static void texVtx(
      PoseStack.Pose pose, Matrix4f mat, VertexConsumer vc,
      Vec3 p, float u, float v, int r, int g, int b, int a, float nx, float ny, float nz
   ) {
      vc.addVertex(mat, (float) p.x, (float) p.y, (float) p.z)
         .setColor(r, g, b, a)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(FULL_BRIGHT)
         .setNormal(pose, nx, ny, nz);
   }

   static double smooth(double a, double b, double x) {
      double t = Mth.clamp((x - a) / (b - a), 0.0, 1.0);
      return t * t * (3.0 - 2.0 * t);
   }

   static double easeOutBack(double x) {
      double t = Mth.clamp(x, 0.0, 1.0) - 1.0;
      double c1 = 1.70158;
      double c3 = c1 + 1.0;
      return 1.0 + c3 * t * t * t + c1 * t * t;
   }
}
