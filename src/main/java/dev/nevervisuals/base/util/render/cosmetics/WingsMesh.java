package dev.nevervisuals.base.util.render.cosmetics;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class WingsMesh {
   private static final float ATLAS_W = 512.0F;
   private static final float ATLAS_H = 1024.0F;
   private static final int[] ROW_Y = new int[]{0, 320, 576, 768, 896};
   private static final int[] ROW_H = new int[]{320, 256, 192, 128, 128};
   private static final int P = 0;
   private static final int S = 1;
   private static final int T = 2;
   private static final int C = 3;
   private static final int D = 4;
   private static final float L_ARM = 0.22F;
   private static final float L_FORE = 0.3F;
   private static final float L_HAND = 0.26F;
   private static final float S_ELBOW = 0.28F;
   private static final float S_WRIST = 0.62F;
   private static final int SEGMENTS = 4;
   private static final WingsMesh.Feather[] FEATHERS = buildFeathers();
   private final float[] j0 = new float[3];
   private final float[] j1 = new float[3];
   private final float[] j2 = new float[3];
   private final float[] j3 = new float[3];
   private final float[] m0 = new float[9];
   private final float[] m1 = new float[9];
   private final float[] m2 = new float[9];
   private final float[] ta = new float[9];
   private final float[] tb = new float[9];
   private final float[] tc = new float[9];
   private final float[] tmp = new float[12];
   private final WingAnimator.Pose pose;
   private final float size;
   private final float downstroke;
   private final float chest;
   private Pose out;
   private VertexConsumer vc;
   private int color;
   private int light;
   private int overlay;
   private float[] samples;
   private int sampleCount;
   private final float[] lx = new float[5];
   private final float[] ly = new float[5];
   private final float[] lz = new float[5];
   private final float[] rx = new float[5];
   private final float[] ry = new float[5];
   private final float[] rz = new float[5];
   private final float[] vec = new float[24];
   private static final float DEMON_ATLAS = 512.0F;
   private static final float[] FINGER_ANGLE = new float[]{-20.0F, 16.0F, 50.0F, 84.0F};
   private static final float[] FINGER_LENGTH = new float[]{0.88F, 0.82F, 0.68F, 0.52F};
   private static final int GRID_U = 5;
   private static final int GRID_V = 6;
   private final float[][] rays = new float[5][21];
   private final float[] grid = new float[126];

   private static WingsMesh.Feather[] buildFeathers() {
      List<WingsMesh.Feather> list = new ArrayList<>();
      int[] idx = new int[]{0};
      Consumer<WingsMesh.Feather> add = list::add;

      for (int i = 0; i < 4; i++) {
         float s = 0.02F + i * 0.06F;
         add.accept(
            new WingsMesh.Feather(
               2, i * 3 & 7, s, 4.0F + i * 2.0F, (0.34F + i * 0.02F) * 1.3F, 0.004F + i * 0.0012F, 0.0F, 0.07F, 0.0F, false, 0.5F, (int)(idx[0]++)
            )
         );
      }

      for (int i = 0; i < 11; i++) {
         float t = i / 10.0F;
         float s = 0.22F + t * 0.4F;
         add.accept(
            new WingsMesh.Feather(
               1,
               i * 5 + 1 & 7,
               s,
               8.0F + t * 10.0F,
               (0.42F + 0.03F * (float)Math.sin(t * Math.PI)) * 1.35F,
               0.0015F * (i & 1),
               0.0F,
               0.06F,
               0.0F,
               false,
               0.7F,
               (int)(idx[0]++)
            )
         );
      }

      float[] primaryLength = new float[]{0.64F, 0.7F, 0.76F, 0.81F, 0.86F, 0.9F, 0.93F, 0.92F, 0.86F, 0.76F};

      for (int i = 0; i < 10; i++) {
         float t = i / 9.0F;
         float s = 0.63F + t * 0.365F;
         add.accept(
            new WingsMesh.Feather(
               0,
               i * 3 + 2 & 7,
               s,
               20.0F + (float)Math.pow(t, 0.9) * 58.0F,
               primaryLength[i],
               0.0015F * (i & 1),
               0.0F,
               0.08F,
               0.06F + t * 0.06F,
               false,
               1.0F,
               (int)(idx[0]++)
            )
         );
      }

      for (int i = 0; i < 15; i++) {
         float t = i / 14.0F;
         float s = 0.04F + t * 0.9F;
         float a = s < 0.62F ? 12.0F + t * 12.0F : 26.0F + (s - 0.62F) / 0.38F * 50.0F;
         add.accept(
            new WingsMesh.Feather(
               2,
               i * 7 + 3 & 7,
               s,
               a,
               (0.2F + 0.04F * (float)Math.sin(t * Math.PI)) * 1.25F,
               0.012F + 0.001F * (i & 1),
               0.006F,
               0.05F,
               0.02F,
               false,
               0.45F,
               (int)(idx[0]++)
            )
         );
      }

      for (int i = 0; i < 16; i++) {
         float t = i / 15.0F;
         float s = 0.03F + t * 0.88F;
         float a = s < 0.62F ? 18.0F + t * 14.0F : 34.0F + (s - 0.62F) / 0.38F * 40.0F;
         add.accept(
            new WingsMesh.Feather(
               3,
               i * 5 + 2 & 7,
               s,
               a,
               (0.125F + 0.02F * (float)Math.sin(t * Math.PI)) * 1.2F,
               0.021F + 0.0012F * (i & 1),
               0.012F,
               0.04F,
               0.0F,
               false,
               0.3F,
               (int)(idx[0]++)
            )
         );
      }

      for (int i = 0; i < 12; i++) {
         float t = i / 11.0F;
         float s = 0.02F + t * 0.86F;
         add.accept(
            new WingsMesh.Feather(
               3, i * 3 + 1 & 7, s, 30.0F + t * 30.0F, 0.085F - t * 0.015F, 0.029F + 0.001F * (i & 1), 0.022F, 0.03F, 0.0F, false, 0.2F, (int)(idx[0]++)
            )
         );
      }

      for (int i = 0; i < 5; i++) {
         float s = i * 0.035F;
         add.accept(
            new WingsMesh.Feather(
               4, i * 5 + 4 & 7, s, -6.0F + i * 5.0F, 0.12F - i * 0.01F, 0.033F + 0.001F * i, 0.0F, 0.05F, 0.0F, false, 0.25F, (int)(idx[0]++)
            )
         );
      }

      for (int i = 0; i < 12; i++) {
         float t = i / 11.0F;
         float s = 0.05F + t * 0.85F;
         float a = s < 0.62F ? 14.0F + t * 12.0F : 28.0F + (s - 0.62F) / 0.38F * 46.0F;
         add.accept(
            new WingsMesh.Feather(
               i % 3 == 0 ? 3 : 2,
               i * 7 + 5 & 7,
               s,
               a,
               i % 3 == 0 ? 0.15F : 0.24F,
               -0.011F - 0.001F * (i & 1),
               0.006F,
               -0.03F,
               0.0F,
               true,
               0.35F,
               (int)(idx[0]++)
            )
         );
      }

      return list.toArray(new WingsMesh.Feather[0]);
   }

   private static void rotX(float[] m, float deg) {
      float r = deg * (float) (Math.PI / 180.0);
      float c = (float)Math.cos(r);
      float s = (float)Math.sin(r);
      set(m, 1.0F, 0.0F, 0.0F, 0.0F, c, -s, 0.0F, s, c);
   }

   private static void rotY(float[] m, float deg) {
      float r = deg * (float) (Math.PI / 180.0);
      float c = (float)Math.cos(r);
      float s = (float)Math.sin(r);
      set(m, c, 0.0F, s, 0.0F, 1.0F, 0.0F, -s, 0.0F, c);
   }

   private static void rotZ(float[] m, float deg) {
      float r = deg * (float) (Math.PI / 180.0);
      float c = (float)Math.cos(r);
      float s = (float)Math.sin(r);
      set(m, c, -s, 0.0F, s, c, 0.0F, 0.0F, 0.0F, 1.0F);
   }

   private static void set(float[] m, float a, float b, float c, float d, float e, float f, float g, float h, float i) {
      m[0] = a;
      m[1] = b;
      m[2] = c;
      m[3] = d;
      m[4] = e;
      m[5] = f;
      m[6] = g;
      m[7] = h;
      m[8] = i;
   }

   private static void mul(float[] out, float[] a, float[] b) {
      for (int r = 0; r < 3; r++) {
         for (int c = 0; c < 3; c++) {
            out[r * 3 + c] = a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c];
         }
      }
   }

   private static void apply(float[] out, int o, float[] m, float x, float y, float z) {
      out[o] = m[0] * x + m[1] * y + m[2] * z;
      out[o + 1] = m[3] * x + m[4] * y + m[5] * z;
      out[o + 2] = m[6] * x + m[7] * y + m[8] * z;
   }

   private static void normalize(float[] v, int o) {
      float len = (float)Math.sqrt(v[o] * v[o] + v[o + 1] * v[o + 1] + v[o + 2] * v[o + 2]);
      if (len > 1.0E-6F) {
         v[o] /= len;
         v[o + 1] = v[o + 1] / len;
         v[o + 2] = v[o + 2] / len;
      }
   }

   private static float smooth(float a, float b, float x) {
      float t = Math.max(0.0F, Math.min(1.0F, (x - a) / (b - a)));
      return t * t * (3.0F - 2.0F * t);
   }

   public WingsMesh(WingAnimator.Pose pose, float size, boolean chestplate) {
      this.pose = pose;
      this.size = size;
      this.chest = chestplate ? 0.035F : 0.0F;
      float phi = pose.flapPhase() * (float) (Math.PI * 2);
      float a = pose.flapAmp();
      this.downstroke = a * (float)Math.sin(phi);
      float lift = pose.lift() + a * 40.0F * (float)Math.cos(phi);
      float sweep = pose.sweep() - a * 14.0F * (float)Math.sin(phi);
      float elbow = pose.elbow() + a * (8.0F + 18.0F * Math.max(0.0F, -((float)Math.sin(phi))));
      float wrist = pose.wrist() + a * 24.0F * Math.max(0.0F, -((float)Math.sin(phi - 0.5F)));
      float tilt = pose.tilt() + a * 16.0F * (float)Math.sin(phi + 0.4F);
      this.j0[0] = 0.075F;
      this.j0[1] = 0.17F;
      this.j0[2] = 0.135F + this.chest;
      rotY(this.ta, -sweep);
      rotZ(this.tb, -lift);
      mul(this.tc, this.ta, this.tb);
      rotX(this.ta, tilt);
      mul(this.m0, this.tc, this.ta);
      rotZ(this.ta, elbow);
      mul(this.m1, this.m0, this.ta);
      rotZ(this.ta, wrist);
      mul(this.m2, this.m1, this.ta);
      this.joint(this.j1, this.j0, this.m0, 0.22F * size);
      this.joint(this.j2, this.j1, this.m1, 0.3F * size);
      this.joint(this.j3, this.j2, this.m2, 0.26F * size);
   }

   private void joint(float[] out, float[] from, float[] frame, float length) {
      apply(this.tmp, 0, frame, length, 0.0F, 0.0F);
      out[0] = from[0] + this.tmp[0];
      out[1] = from[1] + this.tmp[1];
      out[2] = from[2] + this.tmp[2];
   }

   private float[] bone(float s, float[] point) {
      float[] a;
      float[] b;
      float[] frame;
      float t;
      if (s < 0.28F) {
         a = this.j0;
         b = this.j1;
         frame = this.m0;
         t = s / 0.28F;
      } else if (s < 0.62F) {
         a = this.j1;
         b = this.j2;
         frame = this.m1;
         t = (s - 0.28F) / 0.34F;
      } else {
         a = this.j2;
         b = this.j3;
         frame = this.m2;
         t = (s - 0.62F) / 0.38F;
      }

      point[0] = a[0] + (b[0] - a[0]) * t;
      point[1] = a[1] + (b[1] - a[1]) * t;
      point[2] = a[2] + (b[2] - a[2]) * t;
      return frame;
   }

   public void emit(Pose out, VertexConsumer vc, int color, int light, int overlay, WingStyle style) {
      this.out = out;
      this.vc = vc;
      this.color = color;
      this.light = light;
      this.overlay = overlay;
      this.samples = null;
      this.build(style);
   }

   public int samples(float[] into, WingStyle style) {
      this.samples = into;
      this.sampleCount = 0;
      this.vc = null;
      this.build(style);
      return this.sampleCount;
   }

   private void build(WingStyle style) {
      for (int side = 0; side < 2; side++) {
         float mirror = side == 0 ? 1.0F : -1.0F;
         if (style.feathered()) {
            this.feathers(mirror, side);
         } else {
            this.demon(mirror, side);
         }
      }
   }

   private void feathers(float mirror, int side) {
      WingAnimator.Pose wp = this.pose;
      float spread = (float)Math.pow(Math.max(0.0F, Math.min(1.0F, wp.spread())), 0.8);
      float time = wp.time();
      float flutter = wp.flutter();
      float[] p = this.vec;

      for (WingsMesh.Feather f : FEATHERS) {
         float[] frame = this.bone(f.s, p);
         float foldStretch = f.row <= 2 && !f.under ? 1.0F + 0.3F * (1.0F - spread) : 1.0F;
         float length = f.length * foldStretch * this.size * (0.97F + 0.06F * hash(f.index * 3 + side));
         float a = (f.angle + (hash(f.index) - 0.5F) * 3.0F) * (float) (Math.PI / 180.0);
         apply(p, 3, frame, (float)Math.sin(a), (float)Math.cos(a), 0.0F);
         apply(p, 6, frame, 0.0F, 0.0F, 1.0F);
         float fs = f.s;
         p[9] = -0.1F + 0.2F * fs;
         p[10] = 1.0F;
         p[11] = 0.26F;
         normalize(p, 9);
         p[12] = 0.0F;
         p[13] = -0.27F;
         p[14] = 1.0F;
         normalize(p, 12);

         for (int k = 0; k < 3; k++) {
            p[15 + k] = p[9 + k] + (p[3 + k] - p[9 + k]) * spread;
            p[18 + k] = p[12 + k] + (p[6 + k] - p[12 + k]) * spread;
         }

         normalize(p, 15);
         float dot = p[18] * p[15] + p[19] * p[16] + p[20] * p[17];

         for (int k = 0; k < 3; k++) {
            p[18 + k] = p[18 + k] - p[15 + k] * dot;
         }

         normalize(p, 18);
         float wx = p[19] * p[17] - p[20] * p[16];
         float wy = p[20] * p[15] - p[18] * p[17];
         float wz = p[18] * p[16] - p[19] * p[15];
         float dx = p[15];
         float dy = p[16];
         float dz = p[17];
         float nx = p[18];
         float ny = p[19];
         float nz = p[20];
         float bx = p[0] + nx * f.layer * this.size - frame[1] * f.lean * this.size;
         float by = p[1] + ny * f.layer * this.size - frame[4] * f.lean * this.size;
         float bz = p[2] + nz * f.layer * this.size - frame[7] * f.lean * this.size;
         int row = f.row;
         float width = length * (64.0F / ROW_H[row]) * 0.98F;
         float u0 = (f.variant * 64.0F + 0.5F) / 512.0F;
         float u1 = ((f.variant + 1) * 64.0F - 0.5F) / 512.0F;
         float v0 = (ROW_Y[row] + 0.5F) / 1024.0F;
         float v1 = (ROW_Y[row] + ROW_H[row] - 0.5F) / 1024.0F;
         float phase = f.index * 0.71F + wp.seed() * 10.0F + side * 1.3F;
         float wave = (float)Math.sin(time * (9.0F + 3.0F * hash(f.index + 7)) + phase);
         float curl = f.curl + this.downstroke * 0.1F * f.flex + flutter * 0.035F * f.flex * wave;
         if (f.under) {
            curl = f.curl - this.downstroke * 0.04F;
         }

         float twistBase = (0.1F * f.flex * this.downstroke + flutter * 0.1F * f.flex * (float)Math.sin(time * 7.0F + phase * 1.7F)) * spread;

         for (int k = 0; k <= 4; k++) {
            float l = k / 4.0F;
            float along = length * l;
            float bow = curl * length * l * l;
            float out = -f.bend * length * l * l;
            float cx = bx + dx * along + nx * bow + wx * out;
            float cy = by + dy * along + ny * bow + wy * out;
            float cz = bz + dz * along + nz * bow + wz * out;
            float tw = twistBase * l;
            float c = (float)Math.cos(tw) * width * 0.5F;
            float s = (float)Math.sin(tw) * width * 0.5F;
            float hx = wx * c + nx * s;
            float hy = wy * c + ny * s;
            float hz = wz * c + nz * s;
            this.lx[k] = (cx - hx) * mirror;
            this.ly[k] = cy - hy;
            this.lz[k] = cz - hz;
            this.rx[k] = (cx + hx) * mirror;
            this.ry[k] = cy + hy;
            this.rz[k] = cz + hz;
         }

         if (this.samples == null) {
            for (int k = 0; k < 4; k++) {
               float va = v0 + (v1 - v0) * (k / 4.0F);
               float vb = v0 + (v1 - v0) * ((k + 1) / 4.0F);
               float shadeA = 0.72F + 0.28F * smooth(0.0F, 0.6F, k / 4.0F);
               float shadeB = 0.72F + 0.28F * smooth(0.0F, 0.6F, (k + 1) / 4.0F);
               this.quad(
                  this.lx[k],
                  this.ly[k],
                  this.lz[k],
                  u0,
                  va,
                  shadeA,
                  this.lx[k + 1],
                  this.ly[k + 1],
                  this.lz[k + 1],
                  u0,
                  vb,
                  shadeB,
                  this.rx[k + 1],
                  this.ry[k + 1],
                  this.rz[k + 1],
                  u1,
                  vb,
                  shadeB,
                  this.rx[k],
                  this.ry[k],
                  this.rz[k],
                  u1,
                  va,
                  shadeA
               );
            }
         } else if (row == 0 && (f.index & 1) == 0 || row == 1 && f.index % 4 == 0) {
            this.sample((this.lx[4] + this.rx[4]) * 0.5F, (this.ly[4] + this.ry[4]) * 0.5F, (this.lz[4] + this.rz[4]) * 0.5F);
         }
      }
   }

   private void sample(float x, float y, float z) {
      if (this.samples != null && (this.sampleCount + 1) * 3 <= this.samples.length) {
         this.samples[this.sampleCount * 3] = x;
         this.samples[this.sampleCount * 3 + 1] = y;
         this.samples[this.sampleCount * 3 + 2] = z;
         this.sampleCount++;
      }
   }

   private static float hash(int n) {
      float x = (float)Math.sin(n * 12.9898F + 4.1414F) * 43758.547F;
      return x - (float)Math.floor(x);
   }

   private void demon(float mirror, int side) {
      WingAnimator.Pose wp = this.pose;
      float spread = (float)Math.pow(Math.max(0.0F, Math.min(1.0F, wp.spread())), 0.8);
      float time = wp.time();
      float s = this.size;
      float[] p = this.vec;
      apply(p, 0, this.m2, 0.0F, 0.0F, 1.0F);
      p[3] = 0.0F;
      p[4] = -0.27F;
      p[5] = 1.0F;
      normalize(p, 3);

      for (int k = 0; k < 3; k++) {
         p[6 + k] = p[3 + k] + (p[k] - p[3 + k]) * spread;
      }

      normalize(p, 6);
      float nx = p[6];
      float ny = p[7];
      float nz = p[8];

      for (int f = 0; f < 4; f++) {
         float a = FINGER_ANGLE[f] * (float) (Math.PI / 180.0);
         apply(p, 9, this.m2, (float)Math.cos(a), (float)Math.sin(a), 0.0F);
         p[12] = -0.12F + 0.07F * f;
         p[13] = 1.0F;
         p[14] = 0.25F;
         normalize(p, 12);

         for (int k = 0; k < 3; k++) {
            p[15 + k] = p[12 + k] + (p[9 + k] - p[12 + k]) * spread;
         }

         normalize(p, 15);
         float len = FINGER_LENGTH[f] * s * (0.55F + 0.45F * spread);

         for (int i = 0; i <= 6; i++) {
            float t = i / 6.0F;
            float bow = 0.05F * len * t * t;
            this.rays[f][i * 3] = this.j2[0] + p[15] * len * t + nx * bow;
            this.rays[f][i * 3 + 1] = this.j2[1] + p[16] * len * t + ny * bow + 0.04F * len * t * t;
            this.rays[f][i * 3 + 2] = this.j2[2] + p[17] * len * t + nz * bow;
         }
      }

      float hx = 0.1F;
      float hy = 0.7F;
      float hz = 0.15F + this.chest;

      for (int i = 0; i <= 6; i++) {
         float t = i / 6.0F;
         this.rays[4][i * 3] = this.j2[0] + (hx - this.j2[0]) * t;
         this.rays[4][i * 3 + 1] = this.j2[1] + (hy - this.j2[1]) * t;
         this.rays[4][i * 3 + 2] = this.j2[2] + (hz - this.j2[2]) * t;
      }

      float flutter = wp.flutter();
      float billow = 0.1F + 0.1F * this.downstroke;

      for (int panel = 0; panel < 4; panel++) {
         float[] a = this.rays[panel];
         float[] b = this.rays[panel + 1];

         for (int i = 0; i <= 6; i++) {
            float v = i / 6.0F;

            for (int j = 0; j <= 5; j++) {
               float u = j / 5.0F;
               float x = a[i * 3] + (b[i * 3] - a[i * 3]) * u;
               float y = a[i * 3 + 1] + (b[i * 3 + 1] - a[i * 3 + 1]) * u;
               float z = a[i * 3 + 2] + (b[i * 3 + 2] - a[i * 3 + 2]) * u;
               float dx = b[i * 3] - a[i * 3];
               float dy = b[i * 3 + 1] - a[i * 3 + 1];
               float dz = b[i * 3 + 2] - a[i * 3 + 2];
               float span = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
               float sag = span
                  * (billow + flutter * 0.03F * (float)Math.sin(time * 6.0F + v * 5.0F + panel * 1.7F + side))
                  * (float)Math.sin(Math.PI * u)
                  * (float)Math.pow(Math.sin(Math.PI * Math.min(1.0F, v * 1.1F)), 0.8);
               int o = (i * 6 + j) * 3;
               this.grid[o] = (x + nx * sag) * mirror;
               this.grid[o + 1] = y + ny * sag;
               this.grid[o + 2] = z + nz * sag;
            }
         }

         if (this.samples != null) {
            int o = 114;
            this.sample(this.grid[o], this.grid[o + 1], this.grid[o + 2]);
            int var54 = 60;
            this.sample(this.grid[var54], this.grid[var54 + 1], this.grid[var54 + 2]);
         } else {
            float u0 = panel * 0.25F + 9.765625E-4F;
            float uw = 0.24804688F;
            this.membrane(u0, uw, 0.0F, 0.74902344F);
         }
      }

      for (int i = 0; i <= 6; i++) {
         float b = i / 6.0F;

         for (int j = 0; j <= 5; j++) {
            float a = j / 5.0F;
            float tx;
            float ty;
            float tz;
            if (a < 0.4F) {
               float t = a / 0.4F;
               tx = this.j0[0] + (this.j1[0] - this.j0[0]) * t;
               ty = this.j0[1] + (this.j1[1] - this.j0[1]) * t;
               tz = this.j0[2] + (this.j1[2] - this.j0[2]) * t;
            } else {
               float t = (a - 0.4F) / 0.6F;
               tx = this.j1[0] + (this.j2[0] - this.j1[0]) * t;
               ty = this.j1[1] + (this.j2[1] - this.j1[1]) * t;
               tz = this.j1[2] + (this.j2[2] - this.j1[2]) * t;
            }

            float x = tx + (hx - tx) * b;
            float y = ty + (hy - ty) * b;
            float z = tz + (hz - tz) * b;
            float sag = 0.06F * s * (float)Math.sin(Math.PI * a) * (float)Math.sin(Math.PI * b);
            int o = (i * 6 + j) * 3;
            this.grid[o] = (x + nx * sag) * mirror;
            this.grid[o + 1] = y + ny * sag;
            this.grid[o + 2] = z + nz * sag;
         }
      }

      if (this.samples == null) {
         this.membrane(0.75097656F, 0.24804688F, 0.0F, 0.42F);
      }

      if (this.samples != null) {
         for (int f = 0; f < 4; f++) {
            float[] r = this.rays[f];
            this.sample(r[18] * mirror, r[19], r[20]);
         }
      } else {
         this.tube(this.j0, this.j1, 0.026F * s, 0.022F * s, mirror, 0.0F, 0.25F);
         this.tube(this.j1, this.j2, 0.022F * s, 0.018F * s, mirror, 0.25F, 0.5F);

         for (int f = 0; f < 4; f++) {
            float[] r = this.rays[f];
            int mid = 3;
            this.tube3(r, 0, mid, 0.015F * s, 0.011F * s, mirror, 0.5F, 0.75F);
            this.tube3(r, mid, 6, 0.011F * s, 0.004F * s, mirror, 0.75F, 1.0F);
         }

         apply(p, 9, this.m2, 0.5F, -0.86F, 0.0F);
         float[] tip = new float[]{this.j2[0] + p[9] * 0.085F * s, this.j2[1] + p[10] * 0.085F * s, this.j2[2] + p[11] * 0.085F * s};
         this.claw(this.j2, tip, 0.016F * s, mirror);
         float[] r0 = this.rays[0];
         float[] base = new float[]{r0[18], r0[19], r0[20]};
         float[] hook = new float[]{base[0] + (r0[18] - r0[15]) * 0.9F, base[1] + (r0[19] - r0[16]) * 0.9F + 0.02F * s, base[2] + (r0[20] - r0[17]) * 0.9F};
         this.claw(base, hook, 0.008F * s, mirror);
      }
   }

   private void membrane(float u0, float uw, float v0, float vh) {
      for (int i = 0; i < 6; i++) {
         for (int j = 0; j < 5; j++) {
            int a = (i * 6 + j) * 3;
            int b = ((i + 1) * 6 + j) * 3;
            int c = ((i + 1) * 6 + j + 1) * 3;
            int d = (i * 6 + j + 1) * 3;
            float ua = u0 + uw * j / 5.0F;
            float ub = u0 + uw * (j + 1) / 5.0F;
            float va = v0 + vh * i / 6.0F;
            float vb = v0 + vh * (i + 1) / 6.0F;
            float[] g = this.grid;
            this.quad(
               g[a],
               g[a + 1],
               g[a + 2],
               ua,
               va,
               1.0F,
               g[b],
               g[b + 1],
               g[b + 2],
               ua,
               vb,
               1.0F,
               g[c],
               g[c + 1],
               g[c + 2],
               ub,
               vb,
               1.0F,
               g[d],
               g[d + 1],
               g[d + 2],
               ub,
               va,
               1.0F
            );
         }
      }
   }

   private void tube3(float[] ray, int from, int to, float r0, float r1, float mirror, float ua, float ub) {
      float[] a = new float[]{ray[from * 3], ray[from * 3 + 1], ray[from * 3 + 2]};
      float[] b = new float[]{ray[to * 3], ray[to * 3 + 1], ray[to * 3 + 2]};
      this.tube(a, b, r0, r1, mirror, ua, ub);
   }

   private void tube(float[] a, float[] b, float r0, float r1, float mirror, float ua, float ub) {
      float dx = b[0] - a[0];
      float dy = b[1] - a[1];
      float dz = b[2] - a[2];
      float len = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (!(len < 1.0E-5F)) {
         dx /= len;
         dy /= len;
         dz /= len;
         float ex;
         float ey;
         float ez;
         if (Math.abs(dz) < 0.9F) {
            ex = dy;
            ey = -dx;
            ez = 0.0F;
         } else {
            ex = 0.0F;
            ey = dz;
            ez = -dy;
         }

         float el = (float)Math.sqrt(ex * ex + ey * ey + ez * ez);
         ex /= el;
         ey /= el;
         ez /= el;
         float fx = dy * ez - dz * ey;
         float fy = dz * ex - dx * ez;
         float fz = dx * ey - dy * ex;
         float vBase = 0.75F;
         float vSpan = 0.125F;

         for (int k = 0; k < 4; k++) {
            double t0 = k * Math.PI / 2.0;
            double t1 = (k + 1) * Math.PI / 2.0;
            float c0 = (float)Math.cos(t0);
            float s0 = (float)Math.sin(t0);
            float c1 = (float)Math.cos(t1);
            float s1 = (float)Math.sin(t1);
            float ox0 = ex * c0 + fx * s0;
            float oy0 = ey * c0 + fy * s0;
            float oz0 = ez * c0 + fz * s0;
            float ox1 = ex * c1 + fx * s1;
            float oy1 = ey * c1 + fy * s1;
            float oz1 = ez * c1 + fz * s1;
            float va = vBase + vSpan * k / 4.0F;
            float vb = vBase + vSpan * (k + 1) / 4.0F;
            this.quad(
               (a[0] + ox0 * r0) * mirror,
               a[1] + oy0 * r0,
               a[2] + oz0 * r0,
               ua,
               va,
               1.0F,
               (b[0] + ox0 * r1) * mirror,
               b[1] + oy0 * r1,
               b[2] + oz0 * r1,
               ub,
               va,
               1.0F,
               (b[0] + ox1 * r1) * mirror,
               b[1] + oy1 * r1,
               b[2] + oz1 * r1,
               ub,
               vb,
               1.0F,
               (a[0] + ox1 * r0) * mirror,
               a[1] + oy1 * r0,
               a[2] + oz1 * r0,
               ua,
               vb,
               1.0F
            );
         }
      }
   }

   private void claw(float[] base, float[] tip, float r, float mirror) {
      float dx = tip[0] - base[0];
      float dy = tip[1] - base[1];
      float dz = tip[2] - base[2];
      float len = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (!(len < 1.0E-5F)) {
         dx /= len;
         dy /= len;
         dz /= len;
         float ex = Math.abs(dz) < 0.9F ? dy : 0.0F;
         float ey = Math.abs(dz) < 0.9F ? -dx : dz;
         float ez = Math.abs(dz) < 0.9F ? 0.0F : -dy;
         float el = (float)Math.sqrt(ex * ex + ey * ey + ez * ez);
         ex /= el;
         ey /= el;
         ez /= el;
         float fx = dy * ez - dz * ey;
         float fy = dz * ex - dx * ez;
         float fz = dx * ey - dy * ex;
         float v0 = 0.875F;
         float v1 = 0.9980469F;

         for (int k = 0; k < 4; k++) {
            double t0 = k * Math.PI / 2.0;
            double t1 = (k + 1) * Math.PI / 2.0;
            float ax = base[0] + (ex * (float)Math.cos(t0) + fx * (float)Math.sin(t0)) * r;
            float ay = base[1] + (ey * (float)Math.cos(t0) + fy * (float)Math.sin(t0)) * r;
            float az = base[2] + (ez * (float)Math.cos(t0) + fz * (float)Math.sin(t0)) * r;
            float bx = base[0] + (ex * (float)Math.cos(t1) + fx * (float)Math.sin(t1)) * r;
            float by = base[1] + (ey * (float)Math.cos(t1) + fy * (float)Math.sin(t1)) * r;
            float bz = base[2] + (ez * (float)Math.cos(t1) + fz * (float)Math.sin(t1)) * r;
            this.quad(
               ax * mirror,
               ay,
               az,
               0.05F,
               v0,
               1.0F,
               tip[0] * mirror,
               tip[1],
               tip[2],
               0.98F,
               v0,
               1.0F,
               tip[0] * mirror,
               tip[1],
               tip[2],
               0.98F,
               v1,
               1.0F,
               bx * mirror,
               by,
               bz,
               0.05F,
               v1,
               1.0F
            );
         }
      }
   }

   private void quad(
      float ax,
      float ay,
      float az,
      float au,
      float av,
      float as,
      float bx,
      float by,
      float bz,
      float bu,
      float bv,
      float bs,
      float cx,
      float cy,
      float cz,
      float cu,
      float cv,
      float cs,
      float dx,
      float dy,
      float dz,
      float du,
      float dv,
      float ds
   ) {
      if (this.vc != null) {
         float e1x = cx - ax;
         float e1y = cy - ay;
         float e1z = cz - az;
         float e2x = dx - bx;
         float e2y = dy - by;
         float e2z = dz - bz;
         float nx = e1y * e2z - e1z * e2y;
         float ny = e1z * e2x - e1x * e2z;
         float nz = e1x * e2y - e1y * e2x;
         float len = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
         if (!(len < 1.0E-9F)) {
            nx /= len;
            ny /= len;
            nz /= len;
            this.vertex(ax, ay, az, au, av, as, nx, ny, nz);
            this.vertex(bx, by, bz, bu, bv, bs, nx, ny, nz);
            this.vertex(cx, cy, cz, cu, cv, cs, nx, ny, nz);
            this.vertex(dx, dy, dz, du, dv, ds, nx, ny, nz);
            this.vertex(ax, ay, az, au, av, as, -nx, -ny, -nz);
            this.vertex(dx, dy, dz, du, dv, ds, -nx, -ny, -nz);
            this.vertex(cx, cy, cz, cu, cv, cs, -nx, -ny, -nz);
            this.vertex(bx, by, bz, bu, bv, bs, -nx, -ny, -nz);
         }
      }
   }

   private void vertex(float x, float y, float z, float u, float v, float shade, float nx, float ny, float nz) {
      int c = this.color;
      int r = Math.min(255, (int)((c >> 16 & 0xFF) * shade));
      int g = Math.min(255, (int)((c >> 8 & 0xFF) * shade));
      int b = Math.min(255, (int)((c & 0xFF) * shade));
      int argb = c & 0xFF000000 | r << 16 | g << 8 | b;
      this.vc.addVertex(this.out, x, y, z).setColor(argb).setUv(u, v).setOverlay(this.overlay).setLight(this.light).setNormal(this.out, nx, ny, nz);
   }

   private record Feather(
      int row, int variant, float s, float angle, float length, float layer, float lean, float curl, float bend, boolean under, float flex, int index
   ) {
   }
}
