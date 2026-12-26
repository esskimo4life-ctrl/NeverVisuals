package dev.nevervisuals.base.util.render.cosmetics;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

public final class CapeCloth {
   static final int COLS = 9;
   static final int ROWS = 15;
   private static final int N = 135;
   private static final float STEP = 0.008333334F;
   private static final float GRAVITY = 13.0F;
   static final float WIDTH = 0.64F;
   static final float LENGTH = 1.02F;
   private static final Map<Integer, CapeCloth> STATES = new HashMap<>();
   final double[] x = new double[135];
   final double[] y = new double[135];
   final double[] z = new double[135];
   private final double[] ox = new double[135];
   private final double[] oy = new double[135];
   private final double[] oz = new double[135];
   private boolean initialised;
   private long lastNanos;
   private long lastUsed;
   private float accumulator;
   private float time;
   private float speed;
   private final double[] ax = new double[9];
   private final double[] ay = new double[9];
   private final double[] az = new double[9];
   private final double[] pax = new double[9];
   private final double[] pay = new double[9];
   private final double[] paz = new double[9];
   public final Vector3f right = new Vector3f();
   public final Vector3f down = new Vector3f();
   public final Vector3f back = new Vector3f();
   public double neckX;
   public double neckY;
   public double neckZ;
   public double feetY;
   public float scale = 1.0F;

   public static CapeCloth of(int entityId) {
      CapeCloth c = STATES.computeIfAbsent(entityId, k -> new CapeCloth());
      c.lastUsed = System.nanoTime();
      return c;
   }

   static void prune() {
      long now = System.nanoTime();
      Iterator<CapeCloth> it = STATES.values().iterator();

      while (it.hasNext()) {
         if (now - it.next().lastUsed > 5000000000L) {
            it.remove();
         }
      }
   }

   public static void clear() {
      STATES.clear();
   }

   private static int idx(int r, int c) {
      return r * 9 + c;
   }

   public void update(float backOffset, boolean crouching) {
      long now = System.nanoTime();
      float dt = this.lastNanos == 0L ? 0.0F : Math.min(0.05F, (float)(now - this.lastNanos) / 1.0E9F);
      this.lastNanos = now;
      float w = 0.64F * this.scale;
      float dx = w / 8.0F;

      for (int c = 0; c < 9; c++) {
         float lx = -w / 2.0F + c * dx;
         float curve = (float)Math.pow(Math.abs(lx) / (w / 2.0F), 2.0) * 0.035F;
         float lz = backOffset - curve;
         this.pax[c] = this.ax[c];
         this.pay[c] = this.ay[c];
         this.paz[c] = this.az[c];
         this.ax[c] = this.neckX + this.right.x * lx + this.back.x * lz + this.down.x * 0.01;
         this.ay[c] = this.neckY + this.right.y * lx + this.back.y * lz + this.down.y * 0.01;
         this.az[c] = this.neckZ + this.right.z * lx + this.back.z * lz + this.down.z * 0.01;
      }

      double jump = this.initialised ? Math.abs(this.ax[0] - this.x[0]) + Math.abs(this.ay[0] - this.y[0]) + Math.abs(this.az[0] - this.z[0]) : 99.0;
      if (this.initialised && !(jump > 3.0)) {
         if (dt > 0.0F) {
            double mx = this.ax[4] - this.pax[4];
            double mz = this.az[4] - this.paz[4];
            float v = (float)(Math.sqrt(mx * mx + mz * mz) / dt);
            this.speed = this.speed + (Math.min(12.0F, v) - this.speed) * Math.min(1.0F, dt * 4.0F);
         }

         this.accumulator += dt;

         int steps;
         for (steps = 0; this.accumulator >= 0.008333334F && steps < 8; steps++) {
            float t = 1.0F - (this.accumulator - 0.008333334F) / Math.max(dt, 0.008333334F);
            this.substep(Mth.clamp(t, 0.0F, 1.0F), crouching);
            this.accumulator -= 0.008333334F;
         }

         if (steps == 8) {
            this.accumulator = 0.0F;
         }
      } else {
         this.reset(backOffset);
      }
   }

   private void reset(float backOffset) {
      float w = 0.64F * this.scale;
      float h = 1.02F * this.scale;

      for (int r = 0; r < 15; r++) {
         for (int c = 0; c < 9; c++) {
            int i = idx(r, c);
            double ly = h * r / 14.0F;
            double lx = -w / 2.0 + w * c / 8.0F;
            double lz = backOffset + ly * 0.12;
            this.x[i] = this.ox[i] = this.neckX + this.right.x * lx + this.down.x * ly + this.back.x * lz;
            this.y[i] = this.oy[i] = this.neckY + this.right.y * lx + this.down.y * ly + this.back.y * lz;
            this.z[i] = this.oz[i] = this.neckZ + this.right.z * lx + this.down.z * ly + this.back.z * lz;
         }
      }

      for (int c = 0; c < 9; c++) {
         this.pax[c] = this.ax[c];
         this.pay[c] = this.ay[c];
         this.paz[c] = this.az[c];
      }

      this.initialised = true;
      this.accumulator = 0.0F;
   }

   private void substep(float t, boolean crouching) {
      this.time += 0.008333334F;
      float dt2 = 6.944445E-5F;
      float gust = 0.6F + 0.4F * (float)Math.sin(this.time * 1.3F) * (float)Math.sin(this.time * 0.47F + 1.7F);
      float windX = (float)Math.sin(this.time * 0.31F) * 1.2F * gust;
      float windZ = (float)Math.cos(this.time * 0.27F) * 1.2F * gust;
      float drag = 0.9816667F;

      for (int i = 9; i < 135; i++) {
         double vx = (this.x[i] - this.ox[i]) * drag;
         double vy = (this.y[i] - this.oy[i]) * drag;
         double vz = (this.z[i] - this.oz[i]) * drag;
         this.ox[i] = this.x[i];
         this.oy[i] = this.y[i];
         this.oz[i] = this.z[i];
         int r = i / 9;
         int c = i % 9;
         float along = r / 15.0F;
         float flow = 0.35F + this.speed * 0.9F;
         float wave = (float)Math.sin(this.time * (7.0F + this.speed * 1.3F) - r * 0.85F + c * 0.35F) * flow * along;
         float sway = (float)Math.sin(this.time * 2.3F + c * 0.25F) * 0.25F * along;
         float fx = windX + this.back.x * wave + this.right.x * sway * 0.6F;
         float fy = this.back.y * wave + this.right.y * sway * 0.6F + Math.min(2.5F, this.speed * 0.35F) * along;
         float fz = windZ + this.back.z * wave + this.right.z * sway * 0.6F;
         this.x[i] = this.x[i] + (vx + fx * dt2);
         this.y[i] = this.y[i] + (vy + (fy - 13.0F) * dt2);
         this.z[i] = this.z[i] + (vz + fz * dt2);
      }

      for (int c = 0; c < 9; c++) {
         this.x[c] = this.ox[c] = this.pax[c] + (this.ax[c] - this.pax[c]) * t;
         this.y[c] = this.oy[c] = this.pay[c] + (this.ay[c] - this.pay[c]) * t;
         this.z[c] = this.oz[c] = this.paz[c] + (this.az[c] - this.paz[c]) * t;
      }

      float w = 0.64F * this.scale;
      float h = 1.02F * this.scale;
      float rx = w / 8.0F;
      float ry = h / 14.0F;
      float diag = (float)Math.sqrt(rx * rx + ry * ry);

      for (int it = 0; it < 6; it++) {
         for (int r = 0; r < 15; r++) {
            for (int c = 0; c < 9; c++) {
               int i = idx(r, c);
               if (c + 1 < 9) {
                  this.constrain(i, idx(r, c + 1), rx, 1.0F);
               }

               if (r + 1 < 15) {
                  this.constrain(i, idx(r + 1, c), ry, 1.0F);
                  if (c + 1 < 9) {
                     this.constrain(i, idx(r + 1, c + 1), diag, 0.5F);
                  }

                  if (c > 0) {
                     this.constrain(i, idx(r + 1, c - 1), diag, 0.5F);
                  }
               }

               if (r + 2 < 15) {
                  this.constrain(i, idx(r + 2, c), ry * 2.0F, 0.18F);
               }

               if (c + 2 < 9) {
                  this.constrain(i, idx(r, c + 2), rx * 2.0F, 0.12F);
               }
            }
         }

         this.collide(crouching);
      }
   }

   private void constrain(int a, int b, float rest, float stiffness) {
      double dx = this.x[b] - this.x[a];
      double dy = this.y[b] - this.y[a];
      double dz = this.z[b] - this.z[a];
      double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (!(d < 1.0E-6)) {
         double diff = (d - rest) / d * stiffness;
         boolean pinA = a < 9;
         boolean pinB = b < 9;
         if (!pinA || !pinB) {
            double ka = pinA ? 0.0 : (pinB ? 1.0 : 0.5);
            double kb = pinB ? 0.0 : (pinA ? 1.0 : 0.5);
            this.x[a] = this.x[a] + dx * diff * ka;
            this.y[a] = this.y[a] + dy * diff * ka;
            this.z[a] = this.z[a] + dz * diff * ka;
            this.x[b] = this.x[b] - dx * diff * kb;
            this.y[b] = this.y[b] - dy * diff * kb;
            this.z[b] = this.z[b] - dz * diff * kb;
         }
      }
   }

   private void collide(boolean crouching) {
      float s = this.scale;

      for (int i = 9; i < 135; i++) {
         double px = this.x[i] - this.neckX;
         double py = this.y[i] - this.neckY;
         double pz = this.z[i] - this.neckZ;
         double lx = px * this.right.x + py * this.right.y + pz * this.right.z;
         double ly = px * this.down.x + py * this.down.y + pz * this.down.z;
         double lz = px * this.back.x + py * this.back.y + pz * this.back.z;
         if (ly > -0.05 && ly < 1.5 && Math.abs(lx) < 0.36 * Math.max(1.0F, s)) {
            double min = ly < 0.76 ? 0.145 : (crouching ? 0.3 : 0.135);
            if (lz < min && lz > -0.3) {
               double push = min - lz;
               this.x[i] = this.x[i] + this.back.x * push;
               this.y[i] = this.y[i] + this.back.y * push;
               this.z[i] = this.z[i] + this.back.z * push;
            }
         }

         if (this.y[i] < this.feetY + 0.03) {
            this.y[i] = this.feetY + 0.03;
            this.ox[i] = this.x[i] + (this.ox[i] - this.x[i]) * 0.5;
            this.oz[i] = this.z[i] + (this.oz[i] - this.z[i]) * 0.5;
         }
      }
   }

   public void buildMesh(double camX, double camY, double camZ, float[] pos, float[] nrm) {
      for (int i = 0; i < 135; i++) {
         pos[i * 3] = (float)(this.x[i] - camX);
         pos[i * 3 + 1] = (float)(this.y[i] - camY);
         pos[i * 3 + 2] = (float)(this.z[i] - camZ);
      }

      normals(pos, nrm, this.back);
   }

   public static void buildPreview(float lean, float scale, float backOffset, float[] pos, float[] nrm) {
      float w = 0.64F * scale;
      float h = 1.02F * scale;
      double t = System.nanoTime() / 1.0E9;

      for (int r = 0; r < 15; r++) {
         for (int c = 0; c < 9; c++) {
            int i = idx(r, c);
            float v = r / 14.0F;
            float a = (6.0F + lean) * (float) (Math.PI / 180.0);
            float wave = (float)Math.sin(t * 2.2 + v * 4.0 + c * 0.4) * 0.012F * v;
            pos[i * 3] = -w / 2.0F + w * c / 8.0F;
            pos[i * 3 + 1] = v * h * Mth.cos(a);
            pos[i * 3 + 2] = backOffset + v * h * Mth.sin(a) + wave;
         }
      }

      normals(pos, nrm, new Vector3f(0.0F, 0.0F, 1.0F));
   }

   private static void normals(float[] pos, float[] nrm, Vector3f outward) {
      Vector3f a = new Vector3f();
      Vector3f b = new Vector3f();
      Vector3f n = new Vector3f();

      for (int r = 0; r < 15; r++) {
         for (int c = 0; c < 9; c++) {
            int l = idx(r, Math.max(0, c - 1));
            int rr = idx(r, Math.min(8, c + 1));
            int u = idx(Math.max(0, r - 1), c);
            int d = idx(Math.min(14, r + 1), c);
            a.set(pos[rr * 3] - pos[l * 3], pos[rr * 3 + 1] - pos[l * 3 + 1], pos[rr * 3 + 2] - pos[l * 3 + 2]);
            b.set(pos[d * 3] - pos[u * 3], pos[d * 3 + 1] - pos[u * 3 + 1], pos[d * 3 + 2] - pos[u * 3 + 2]);
            a.cross(b, n);
            float len = n.length();
            if (len < 1.0E-7F) {
               n.set(outward);
            } else {
               n.div(len);
            }

            if (n.x * outward.x + n.y * outward.y + n.z * outward.z < 0.0F) {
               n.negate();
            }

            int i = idx(r, c);
            nrm[i * 3] = n.x;
            nrm[i * 3 + 1] = n.y;
            nrm[i * 3 + 2] = n.z;
         }
      }
   }

   public static void emit(Pose pose, VertexConsumer vc, float[] pos, float[] nrm, int[] colors, int light, int overlay, int glowFrame) {
      emit(pose, vc, pos, nrm, colors, light, overlay, glowFrame, false);
   }

   public static void emit(Pose pose, VertexConsumer vc, float[] pos, float[] nrm, int[] colors, int light, int overlay, int glowFrame, boolean minecraftUv) {
      boolean glow = glowFrame >= 0;
      float cellU = 0.125F;
      float cellV = 0.25F;
      float fu = glow ? glowFrame % 8 * cellU : 0.0F;
      float fv = glow ? glowFrame / 8 * cellV : 0.0F;

      for (int side = 0; side < (glow ? 1 : 2); side++) {
         boolean outer = side == 0;
         float off = glow ? 0.0055F : (outer ? 0.0028F : -0.0028F);

         for (int r = 0; r < 14; r++) {
            for (int c = 0; c < 8; c++) {
               int[] q = outer
                  ? new int[]{idx(r, c), idx(r, c + 1), idx(r + 1, c + 1), idx(r + 1, c)}
                  : new int[]{idx(r, c), idx(r + 1, c), idx(r + 1, c + 1), idx(r, c + 1)};

               for (int i : q) {
                  int rr = i / 9;
                  int cc = i % 9;
                  float s = outer ? 1.0F : -1.0F;
                  float nx = nrm[i * 3] * s;
                  float ny = nrm[i * 3 + 1] * s;
                  float nz = nrm[i * 3 + 2] * s;
                  float px = pos[i * 3] + nrm[i * 3] * off;
                  float py = pos[i * 3 + 1] + nrm[i * 3 + 1] * off;
                  float pz = pos[i * 3 + 2] + nrm[i * 3 + 2] * off;
                  float tu = cc / 8.0F;
                  float tv = rr / 14.0F;
                  float u;
                  float v;
                  if (glow) {
                     u = fu + (tu * 0.98F + 0.01F) * cellU;
                     v = fv + (tv * 0.98F + 0.01F) * cellV;
                  } else if (minecraftUv) {
                     if (outer) {
                        u = (1.0F + tu * 10.0F) / 64.0F;
                     } else {
                        u = (12.0F + (1.0F - tu) * 10.0F) / 64.0F;
                     }
                     v = (1.0F + tv * 16.0F) / 32.0F;
                  } else if (outer) {
                     u = tu * 0.5F;
                     v = tv;
                  } else {
                     u = 0.5F + (1.0F - tu) * 0.5F;
                     v = tv;
                  }

                  int color = colors[rr];
                  if (!outer) {
                     float k = 0.62F + 0.3F * tv;
                     color = color & 0xFF000000 | (int)((color >> 16 & 0xFF) * k) << 16 | (int)((color >> 8 & 0xFF) * k) << 8 | (int)((color & 0xFF) * k);
                  }

                  vc.addVertex(pose, px, py, pz).setColor(color).setUv(u, v).setOverlay(overlay).setLight(glow ? 15728880 : light).setNormal(pose, nx, ny, nz);
               }
            }
         }
      }
   }
}
