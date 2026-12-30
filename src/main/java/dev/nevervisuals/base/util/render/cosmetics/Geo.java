package dev.nevervisuals.base.util.render.cosmetics;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.ArrayDeque;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class Geo {
   private final Pose pose;
   private final VertexConsumer vc;
   private final int light;
   private final int overlay;
   private final ArrayDeque<Matrix4f> stack = new ArrayDeque<>();
   Matrix4f m = new Matrix4f();
   private final Vector3f pa = new Vector3f();
   private final Vector3f pb = new Vector3f();
   private final Vector3f pc = new Vector3f();
   private final Vector3f pd = new Vector3f();
   private final Vector3f na = new Vector3f();
   private final Vector3f nb = new Vector3f();
   private final Vector3f nc = new Vector3f();
   private final Vector3f nd = new Vector3f();
   private final Vector3f e1 = new Vector3f();
   private final Vector3f e2 = new Vector3f();
   private final Vector3f face = new Vector3f();

   public Geo(Pose pose, VertexConsumer vc, int light, int overlay) {
      this.pose = pose;
      this.vc = vc;
      this.light = light;
      this.overlay = overlay;
   }

   Geo push() {
      this.stack.push(new Matrix4f(this.m));
      return this;
   }

   Geo pop() {
      this.m = this.stack.pop();
      return this;
   }

   Geo translate(float x, float y, float z) {
      this.m.translate(x, y, z);
      return this;
   }

   Geo rotX(float rad) {
      this.m.rotateX(rad);
      return this;
   }

   Geo rotY(float rad) {
      this.m.rotateY(rad);
      return this;
   }

   Geo rotZ(float rad) {
      this.m.rotateZ(rad);
      return this;
   }

   Geo scale(float x, float y, float z) {
      this.m.scale(x, y, z);
      return this;
   }

   private void emit(Vector3f p, float u, float v, int color, int light, Vector3f n) {
      this.vc.addVertex(this.pose, p.x, p.y, p.z).setColor(color).setUv(u, v).setOverlay(this.overlay).setLight(light).setNormal(this.pose, n.x, n.y, n.z);
   }

   void quad(
      float ax,
      float ay,
      float az,
      float au,
      float av,
      float anx,
      float any,
      float anz,
      float bx,
      float by,
      float bz,
      float bu,
      float bv,
      float bnx,
      float bny,
      float bnz,
      float cx,
      float cy,
      float cz,
      float cu,
      float cv,
      float cnx,
      float cny,
      float cnz,
      float dx,
      float dy,
      float dz,
      float du,
      float dv,
      float dnx,
      float dny,
      float dnz,
      int color,
      boolean bright
   ) {
      this.m.transformPosition(ax, ay, az, this.pa);
      this.m.transformPosition(bx, by, bz, this.pb);
      this.m.transformPosition(cx, cy, cz, this.pc);
      this.m.transformPosition(dx, dy, dz, this.pd);
      this.m.transformDirection(this.na.set(anx, any, anz)).normalize();
      this.m.transformDirection(this.nb.set(bnx, bny, bnz)).normalize();
      this.m.transformDirection(this.nc.set(cnx, cny, cnz)).normalize();
      this.m.transformDirection(this.nd.set(dnx, dny, dnz)).normalize();
      this.pb.sub(this.pa, this.e1);
      this.pd.sub(this.pa, this.e2);
      this.e1.cross(this.e2, this.face);
      float sum = (this.na.x + this.nb.x + this.nc.x + this.nd.x) * this.face.x
         + (this.na.y + this.nb.y + this.nc.y + this.nd.y) * this.face.y
         + (this.na.z + this.nb.z + this.nc.z + this.nd.z) * this.face.z;
      int l = bright ? 15728880 : this.light;
      if (sum >= 0.0F) {
         this.emit(this.pa, au, av, color, l, this.na);
         this.emit(this.pb, bu, bv, color, l, this.nb);
         this.emit(this.pc, cu, cv, color, l, this.nc);
         this.emit(this.pd, du, dv, color, l, this.nd);
      } else {
         this.emit(this.pa, au, av, color, l, this.na);
         this.emit(this.pd, du, dv, color, l, this.nd);
         this.emit(this.pc, cu, cv, color, l, this.nc);
         this.emit(this.pb, bu, bv, color, l, this.nb);
      }
   }

   void ellipsoid(float rx, float ry, float rz, int seg, int rings, Geo.Region r, int color, boolean bright, float taper) {
      for (int i = 0; i < rings; i++) {
         float t0 = (float) Math.PI * i / rings;
         float t1 = (float) Math.PI * (i + 1) / rings;

         for (int j = 0; j < seg; j++) {
            float p0 = (float)((Math.PI * 2) * j / seg);
            float p1 = (float)((Math.PI * 2) * (j + 1) / seg);
            float[] a = sphere(t0, p0, taper);
            float[] b = sphere(t1, p0, taper);
            float[] c = sphere(t1, p1, taper);
            float[] d = sphere(t0, p1, taper);
            this.quad(
               a[0] * rx,
               a[1] * ry,
               a[2] * rz,
               r.u((float)j / seg),
               r.v((float)i / rings),
               a[0] / rx,
               a[1] / ry,
               a[2] / rz,
               b[0] * rx,
               b[1] * ry,
               b[2] * rz,
               r.u((float)j / seg),
               r.v((float)(i + 1) / rings),
               b[0] / rx,
               b[1] / ry,
               b[2] / rz,
               c[0] * rx,
               c[1] * ry,
               c[2] * rz,
               r.u((float)(j + 1) / seg),
               r.v((float)(i + 1) / rings),
               c[0] / rx,
               c[1] / ry,
               c[2] / rz,
               d[0] * rx,
               d[1] * ry,
               d[2] * rz,
               r.u((float)(j + 1) / seg),
               r.v((float)i / rings),
               d[0] / rx,
               d[1] / ry,
               d[2] / rz,
               color,
               bright
            );
         }
      }
   }

   private static float[] sphere(float theta, float phi, float taper) {
      float z = (float)Math.cos(theta);
      float s = (float)Math.sin(theta);
      float k = z > 0.0F ? 1.0F - taper * z : 1.0F;
      return new float[]{(float)Math.cos(phi) * s * k, (float)Math.sin(phi) * s * k, z};
   }

   void tube(float ax, float ay, float az, float bx, float by, float bz, float ra, float rb, int seg, Geo.Region r, int color, boolean bright) {
      Vector3f dir = new Vector3f(bx - ax, by - ay, bz - az);
      float len = dir.length();
      if (!(len < 1.0E-5F)) {
         dir.div(len);
         Vector3f side = Math.abs(dir.y) < 0.95F
            ? new Vector3f(0.0F, 1.0F, 0.0F).cross(dir).normalize()
            : new Vector3f(1.0F, 0.0F, 0.0F).cross(dir).normalize();
         Vector3f up = new Vector3f(dir).cross(side).normalize();
         float slope = (ra - rb) / len;

         for (int j = 0; j < seg; j++) {
            float p0 = (float)((Math.PI * 2) * j / seg);
            float p1 = (float)((Math.PI * 2) * (j + 1) / seg);
            float c0 = (float)Math.cos(p0);
            float s0 = (float)Math.sin(p0);
            float c1 = (float)Math.cos(p1);
            float s1 = (float)Math.sin(p1);
            float n0x = side.x * c0 + up.x * s0;
            float n0y = side.y * c0 + up.y * s0;
            float n0z = side.z * c0 + up.z * s0;
            float n1x = side.x * c1 + up.x * s1;
            float n1y = side.y * c1 + up.y * s1;
            float n1z = side.z * c1 + up.z * s1;
            this.quad(
               ax + n0x * ra,
               ay + n0y * ra,
               az + n0z * ra,
               r.u((float)j / seg),
               r.v(0.0F),
               n0x + dir.x * slope,
               n0y + dir.y * slope,
               n0z + dir.z * slope,
               bx + n0x * rb,
               by + n0y * rb,
               bz + n0z * rb,
               r.u((float)j / seg),
               r.v(1.0F),
               n0x + dir.x * slope,
               n0y + dir.y * slope,
               n0z + dir.z * slope,
               bx + n1x * rb,
               by + n1y * rb,
               bz + n1z * rb,
               r.u((float)(j + 1) / seg),
               r.v(1.0F),
               n1x + dir.x * slope,
               n1y + dir.y * slope,
               n1z + dir.z * slope,
               ax + n1x * ra,
               ay + n1y * ra,
               az + n1z * ra,
               r.u((float)(j + 1) / seg),
               r.v(0.0F),
               n1x + dir.x * slope,
               n1y + dir.y * slope,
               n1z + dir.z * slope,
               color,
               bright
            );
            this.quad(
               ax,
               ay,
               az,
               r.u(0.5F),
               r.v(0.0F),
               -dir.x,
               -dir.y,
               -dir.z,
               ax + n1x * ra,
               ay + n1y * ra,
               az + n1z * ra,
               r.u(0.5F),
               r.v(0.0F),
               -dir.x,
               -dir.y,
               -dir.z,
               ax + n0x * ra,
               ay + n0y * ra,
               az + n0z * ra,
               r.u(0.5F),
               r.v(0.0F),
               -dir.x,
               -dir.y,
               -dir.z,
               ax,
               ay,
               az,
               r.u(0.5F),
               r.v(0.0F),
               -dir.x,
               -dir.y,
               -dir.z,
               color,
               bright
            );
            this.quad(
               bx,
               by,
               bz,
               r.u(0.5F),
               r.v(1.0F),
               dir.x,
               dir.y,
               dir.z,
               bx + n0x * rb,
               by + n0y * rb,
               bz + n0z * rb,
               r.u(0.5F),
               r.v(1.0F),
               dir.x,
               dir.y,
               dir.z,
               bx + n1x * rb,
               by + n1y * rb,
               bz + n1z * rb,
               r.u(0.5F),
               r.v(1.0F),
               dir.x,
               dir.y,
               dir.z,
               bx,
               by,
               bz,
               r.u(0.5F),
               r.v(1.0F),
               dir.x,
               dir.y,
               dir.z,
               color,
               bright
            );
         }
      }
   }

   void cone(float radius, float h, int seg, Geo.Region r, int color, boolean bright) {
      this.tube(0.0F, 0.0F, 0.0F, 0.0F, -h, 0.0F, radius, 5.0E-4F, seg, r, color, bright);
   }

   void spike(float radius, float h, int seg, Geo.Region r, int color, boolean bright) {
      this.tube(0.0F, 0.0F, 0.0F, 0.0F, h, 0.0F, radius, 5.0E-4F, seg, r, color, bright);
   }

   void card(float w, float h, Geo.Region r, int color, boolean bright) {
      float x = w / 2.0F;
      float y = h / 2.0F;
      this.quad(
         -x,
         -y,
         0.0F,
         r.u(0.0F),
         r.v(0.0F),
         0.0F,
         0.0F,
         -1.0F,
         x,
         -y,
         0.0F,
         r.u(1.0F),
         r.v(0.0F),
         0.0F,
         0.0F,
         -1.0F,
         x,
         y,
         0.0F,
         r.u(1.0F),
         r.v(1.0F),
         0.0F,
         0.0F,
         -1.0F,
         -x,
         y,
         0.0F,
         r.u(0.0F),
         r.v(1.0F),
         0.0F,
         0.0F,
         -1.0F,
         color,
         bright
      );
      this.quad(
         -x,
         -y,
         0.0F,
         r.u(0.0F),
         r.v(0.0F),
         0.0F,
         0.0F,
         1.0F,
         -x,
         y,
         0.0F,
         r.u(0.0F),
         r.v(1.0F),
         0.0F,
         0.0F,
         1.0F,
         x,
         y,
         0.0F,
         r.u(1.0F),
         r.v(1.0F),
         0.0F,
         0.0F,
         1.0F,
         x,
         -y,
         0.0F,
         r.u(1.0F),
         r.v(0.0F),
         0.0F,
         0.0F,
         1.0F,
         color,
         bright
      );
   }

   void torus(float major, float minor, int seg, int sides, Geo.Region region, int color, boolean bright) {
      for (int i = 0; i < seg; i++) {
         float a0 = (float)((Math.PI * 2) * i / seg);
         float a1 = (float)((Math.PI * 2) * (i + 1) / seg);

         for (int j = 0; j < sides; j++) {
            float b0 = (float)((Math.PI * 2) * j / sides);
            float b1 = (float)((Math.PI * 2) * (j + 1) / sides);
            float[] p = torusPoint(major, minor, a0, b0);
            float[] q = torusPoint(major, minor, a1, b0);
            float[] s = torusPoint(major, minor, a1, b1);
            float[] t = torusPoint(major, minor, a0, b1);
            this.quad(
               p[0],
               p[1],
               p[2],
               region.u((float)i / seg),
               region.v((float)j / sides),
               p[3],
               p[4],
               p[5],
               q[0],
               q[1],
               q[2],
               region.u((float)(i + 1) / seg),
               region.v((float)j / sides),
               q[3],
               q[4],
               q[5],
               s[0],
               s[1],
               s[2],
               region.u((float)(i + 1) / seg),
               region.v((float)(j + 1) / sides),
               s[3],
               s[4],
               s[5],
               t[0],
               t[1],
               t[2],
               region.u((float)i / seg),
               region.v((float)(j + 1) / sides),
               t[3],
               t[4],
               t[5],
               color,
               bright
            );
         }
      }
   }

   private static float[] torusPoint(float major, float minor, float a, float b) {
      float ca = (float)Math.cos(a);
      float sa = (float)Math.sin(a);
      float cb = (float)Math.cos(b);
      float sb = (float)Math.sin(b);
      float nx = ca * cb;
      float nz = sa * cb;
      return new float[]{ca * major + nx * minor, sb * minor, sa * major + nz * minor, nx, sb, nz};
   }

   void annulus(float inner, float outer, int seg, Geo.Region region, int color, boolean bright) {
      for (int i = 0; i < seg; i++) {
         float a0 = (float)((Math.PI * 2) * i / seg);
         float a1 = (float)((Math.PI * 2) * (i + 1) / seg);
         float c0 = (float)Math.cos(a0);
         float s0 = (float)Math.sin(a0);
         float c1 = (float)Math.cos(a1);
         float s1 = (float)Math.sin(a1);
         float u0 = region.u((float)i / seg);
         float u1 = region.u((float)(i + 1) / seg);
         this.quad(
            c0 * inner,
            0.0F,
            s0 * inner,
            u0,
            region.v(0.0F),
            0.0F,
            -1.0F,
            0.0F,
            c1 * inner,
            0.0F,
            s1 * inner,
            u1,
            region.v(0.0F),
            0.0F,
            -1.0F,
            0.0F,
            c1 * outer,
            0.0F,
            s1 * outer,
            u1,
            region.v(1.0F),
            0.0F,
            -1.0F,
            0.0F,
            c0 * outer,
            0.0F,
            s0 * outer,
            u0,
            region.v(1.0F),
            0.0F,
            -1.0F,
            0.0F,
            color,
            bright
         );
         this.quad(
            c0 * inner,
            0.0F,
            s0 * inner,
            u0,
            region.v(0.0F),
            0.0F,
            1.0F,
            0.0F,
            c0 * outer,
            0.0F,
            s0 * outer,
            u0,
            region.v(1.0F),
            0.0F,
            1.0F,
            0.0F,
            c1 * outer,
            0.0F,
            s1 * outer,
            u1,
            region.v(1.0F),
            0.0F,
            1.0F,
            0.0F,
            c1 * inner,
            0.0F,
            s1 * inner,
            u1,
            region.v(0.0F),
            0.0F,
            1.0F,
            0.0F,
            color,
            bright
         );
      }
   }

   private static int shadeColor(int argb, float factor) {
      int a = (argb >>> 24) & 0xFF;
      int r = Math.min(255, Math.round(((argb >> 16) & 0xFF) * factor));
      int g = Math.min(255, Math.round(((argb >> 8) & 0xFF) * factor));
      int b = Math.min(255, Math.round((argb & 0xFF) * factor));
      return (a << 24) | (r << 16) | (g << 8) | b;
   }

   public void box(float x1, float y1, float z1, float x2, float y2, float z2, Geo.Region r, int color, boolean bright) {
      int cTop = bright ? color : shadeColor(color, 1.00F);
      int cBot = bright ? color : shadeColor(color, 0.66F);
      int cFB  = bright ? color : shadeColor(color, 0.90F);
      int cLR  = bright ? color : shadeColor(color, 0.80F);
      float u0 = r.u(0.0F), v0 = r.v(0.0F), u1 = r.u(1.0F), v1 = r.v(1.0F);
      // +Y
      this.quad(x1, y2, z1, u0, v0, 0, 1, 0, x1, y2, z2, u0, v1, 0, 1, 0, x2, y2, z2, u1, v1, 0, 1, 0, x2, y2, z1, u1, v0, 0, 1, 0, cTop, bright);
      // -Y
      this.quad(x1, y1, z2, u0, v0, 0, -1, 0, x1, y1, z1, u0, v1, 0, -1, 0, x2, y1, z1, u1, v1, 0, -1, 0, x2, y1, z2, u1, v0, 0, -1, 0, cBot, bright);
      // +Z
      this.quad(x1, y1, z2, u0, v1, 0, 0, 1, x2, y1, z2, u1, v1, 0, 0, 1, x2, y2, z2, u1, v0, 0, 0, 1, x1, y2, z2, u0, v0, 0, 0, 1, cFB, bright);
      // -Z
      this.quad(x2, y1, z1, u0, v1, 0, 0, -1, x1, y1, z1, u1, v1, 0, 0, -1, x1, y2, z1, u1, v0, 0, 0, -1, x2, y2, z1, u0, v0, 0, 0, -1, cFB, bright);
      // +X
      this.quad(x2, y1, z2, u0, v1, 1, 0, 0, x2, y1, z1, u1, v1, 1, 0, 0, x2, y2, z1, u1, v0, 1, 0, 0, x2, y2, z2, u0, v0, 1, 0, 0, cLR, bright);
      // -X
      this.quad(x1, y1, z1, u0, v1, -1, 0, 0, x1, y1, z2, u1, v1, -1, 0, 0, x1, y2, z2, u1, v0, -1, 0, 0, x1, y2, z1, u0, v0, -1, 0, 0, cLR, bright);
   }

   record Region(float u0, float v0, float u1, float v1) {
      static Geo.Region tile(int col, int row, int cols, int rows) {
         return new Geo.Region((float)col / cols, (float)row / rows, (float)(col + 1) / cols, (float)(row + 1) / rows);
      }

      float u(float t) {
         return this.u0 + (this.u1 - this.u0) * t;
      }

      float v(float t) {
         return this.v0 + (this.v1 - this.v0) * t;
      }
   }
}
