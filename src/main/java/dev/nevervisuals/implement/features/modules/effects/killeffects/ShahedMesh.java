package dev.nevervisuals.implement.features.modules.effects.killeffects;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;

final class ShahedMesh {
   static final double PROP_X = -1.79;
   static final double PROP_RADIUS = 0.39;
   static final double PROP_HUB = 0.075;
   static final double CUT_Z = 0.8;
   static final double CUT_X = -1.1;
   static final int FIRST_SHARD = 4;
   static final int PIECE_COUNT = 12;

   private static final double[] BODY_STATIONS = new double[]{
      -1.659999966621399, -1.5800000429153442, -1.5, -1.399999976158142,
      -1.2999999523162842, -1.2000000476837158, -1.100000023841858, -1.0,
      -0.8999999761581421, -0.550000011920929, -0.20000000298023224, 0.20000000298023224,
      0.550000011920929, 0.8999999761581421, 1.2699999809265137, 1.3300000429153442,
      1.409999966621399, 1.4900000095367432, 1.559999942779541, 1.6200000047683716,
      1.6699999570846558, 1.7000000476837158, 1.715000033378601, 1.7200000286102295
   };
   private static final double[] WING_STATIONS = cosineRange(16);
   private static final int BODY_SIDES = 32;
   private static final int WING_CHORD_STEPS = 14;
   static final List<Face> AIRFRAME = airframe();
   private static final List<Piece> SHARDS = shards();

   private ShahedMesh() {
   }

   private static List<Face> airframe() {
      List<Face> faces = new ArrayList<>();
      for (int i = 1; i < BODY_STATIONS.length; i++) {
         double x0 = BODY_STATIONS[i - 1];
         double x1 = BODY_STATIONS[i];
         int piece = x1 <= CUT_X ? 3 : 0;
         for (int j = 0; j < BODY_SIDES; j++) {
            double a0 = 2.0 * Math.PI * j / BODY_SIDES;
            double a1 = 2.0 * Math.PI * ((j + 1) % BODY_SIDES) / BODY_SIDES;
            face(faces, body(x0, a0), body(x1, a0), body(x1, a1), body(x0, a1), false, 0, piece);
         }
      }
      for (int side : new int[]{-1, 1}) {
         for (boolean upper : new boolean[]{true, false}) {
            for (int i = 1; i < WING_STATIONS.length; i++) {
               double s0 = WING_STATIONS[i - 1];
               double s1 = WING_STATIONS[i];
               int piece = 0.12 + 1.13 * s1 >= CUT_Z ? wingPiece(side) : 0;
               for (int c = 0; c < WING_CHORD_STEPS; c++) {
                  double c0 = chordSample(c);
                  double c1 = chordSample(c + 1);
                  face(faces, wing(s0, c0, side, upper), wing(s0, c1, side, upper), wing(s1, c1, side, upper), wing(s1, c0, side, upper), upper != (side > 0), 2, piece);
               }
            }
         }
         for (int c = 0; c < WING_CHORD_STEPS; c++) {
            double c0 = chordSample(c);
            double c1 = chordSample(c + 1);
            face(faces, wing(1.0, c0, side, true), wing(1.0, c0, side, false), wing(1.0, c1, side, false), wing(1.0, c1, side, true), side > 0, 3, wingPiece(side));
         }
         winglet(faces, side);
      }
      for (int j = 0; j < BODY_SIDES; j++) {
         double a0 = 2.0 * Math.PI * j / BODY_SIDES;
         double a1 = 2.0 * Math.PI * ((j + 1) % BODY_SIDES) / BODY_SIDES;
         Vec3 p0 = new Vec3(PROP_X, PROP_HUB * Math.sin(a0), PROP_HUB * Math.cos(a0));
         Vec3 p1 = new Vec3(PROP_X, PROP_HUB * Math.sin(a1), PROP_HUB * Math.cos(a1));
         face(faces, p0, body(BODY_STATIONS[0], a0), body(BODY_STATIONS[0], a1), p1, false, 4, 3);
      }
      return List.copyOf(faces);
   }

   static Piece detached(int piece, double cutSeed) {
      if (piece >= FIRST_SHARD) {
         return SHARDS.get(piece - FIRST_SHARD);
      }
      if (piece == 3) {
         return detachedTail(cutSeed);
      }
      return detachedWing(piece == 1 ? -1 : 1, cutSeed);
   }

   private static Piece detachedWing(int side, double cutSeed) {
      int pieceId = wingPiece(side);
      List<Face> faces = new ArrayList<>();
      Vec3[][] grid = new Vec3[73][6];
      for (int i = 0; i <= 72; i++) {
         double x = ShahedPaint.mix(-1.45, -0.18584070796460206, i / 72.0);
         double spanMax = Math.min(1.0, (0.62 - x) / 1.57);
         double zOuter = 0.12 + 1.13 * spanMax;
         double zCut = Math.min(zOuter, wingCut(x, cutSeed, pieceId));
         for (int k = 0; k < 3; k++) {
            double z = k == 0 ? zCut : (k == 1 ? Math.min(zOuter, zCut + 0.065) : zOuter);
            double span = (z - 0.12) / 1.13;
            double leX = 0.62 - 1.57 * span;
            double chord = Math.clamp((leX - x) / (leX + 1.45), 0.0, 1.0);
            grid[i][2 * k] = wing(span, chord, side, true);
            grid[i][2 * k + 1] = wing(span, chord, side, false);
         }
         if (i > 0) {
            for (int s = 0; s < 2; s++) {
               for (int c = 0; c <= 2; c += 2) {
                  int col = s + c;
                  face(faces, grid[i][col], grid[i - 1][col], grid[i - 1][col + 2], grid[i][col + 2], (s == 0) == (side > 0), 2, pieceId);
               }
            }
            face(faces, grid[i][4], grid[i][5], grid[i - 1][5], grid[i - 1][4], side < 0, 3, pieceId);
         }
      }
      winglet(faces, side);
      return new Piece(new Vec3(-1.05, -0.05, side * 1.03), withCutHeat(faces, cutSeed));
   }

   private static void winglet(List<Face> faces, int side) {
      double[][] profile = new double[][]{
         {-0.9300000071525574, -0.019999999552965164},
         {-1.2400000095367432, 0.3799999952316284},
         {-1.5, 0.3799999952316284},
         {-1.4700000286102295, -0.25999999046325684},
         {-1.159999966621399, -0.25999999046325684}
      };
      Vec3[][] verts = new Vec3[2][5];
      for (int j = 0; j < 2; j++) {
         double z = side * 1.254F + (j == 0 ? -0.018F : 0.018F);
         for (int i = 0; i < 5; i++) {
            verts[j][i] = new Vec3(profile[i][0], profile[i][1], z);
         }
      }
      for (int j = 0; j < 2; j++) {
         for (int i = 1; i < 4; i++) {
            face(faces, verts[j][0], verts[j][i], verts[j][i + 1], verts[j][i + 1], j == 0, 3, wingPiece(side));
         }
      }
      for (int i = 0; i < 5; i++) {
         int next = (i + 1) % 5;
         face(faces, verts[0][i], verts[0][next], verts[1][next], verts[1][i], false, 3, wingPiece(side));
      }
   }

   private static Piece detachedTail(double cutSeed) {
      List<Face> faces = new ArrayList<>();
      Vec3[][] rings = new Vec3[64][5];
      for (int i = 0; i < 64; i++) {
         double a = 2.0 * Math.PI * i / 64.0;
         Vec3 ref = body(CUT_X, a);
         double cutX = tailCut(Math.atan2(ref.y, ref.z), cutSeed);
         rings[i] = new Vec3[]{
            new Vec3(PROP_X, PROP_HUB * Math.sin(a), PROP_HUB * Math.cos(a)),
            body(-1.66, a),
            body(-1.4, a),
            body(cutX - 0.065, a),
            body(cutX, a)
         };
      }
      for (int i = 0; i < 64; i++) {
         Vec3[] r0 = rings[i];
         Vec3[] r1 = rings[(i + 1) % 64];
         for (int k = 1; k <= 4; k++) {
            face(faces, r0[k - 1], r0[k], r1[k], r1[k - 1], false, k == 1 ? 4 : 0, 3);
         }
      }
      return new Piece(new Vec3(-1.45, 0.0, 0.0), withCutHeat(faces, cutSeed));
   }

   static double wingCut(double x, double cutSeed, int piece) {
      return CUT_Z
         + (ShahedPaint.noise2(x * 8.0, cutSeed * 31.0 + piece * 5) - 0.5) * 0.16
         + (ShahedPaint.noise2(x * 30.0, cutSeed * 7.0 + piece) - 0.5) * 0.04;
   }

   static double tailCut(double angle, double cutSeed) {
      return CUT_X
         + (ShahedPaint.noise2(angle * 2.5 + 7.0, cutSeed * 17.0) - 0.5) * 0.15
         + (ShahedPaint.noise2(angle * 9.0, cutSeed * 3.0) - 0.5) * 0.04;
   }

   private static List<Face> withCutHeat(List<Face> faces, double cutSeed) {
      List<Face> result = new ArrayList<>(faces.size());
      for (Face f : faces) {
         double dist = f.piece == 3
            ? tailCut(Math.atan2(f.center.y, f.center.z), cutSeed) - f.center.x
            : Math.abs(f.center.z) - wingCut(f.center.x, cutSeed, f.piece);
         result.add(f.withEdge(Math.max(0.0, dist)));
      }
      return List.copyOf(result);
   }

   private static List<Piece> shards() {
      Random rng = new Random(1361L);
      List<Piece> list = new ArrayList<>();
      for (int pieceId = FIRST_SHARD; pieceId < PIECE_COUNT; pieceId++) {
         double x = -0.9F + rng.nextFloat() * 2.1F;
         Vec3 c = body(x, 2.0 * Math.PI * rng.nextFloat());
         Vec3 up = new Vec3(0.0, c.y / 0.8464, c.z).normalize();
         Vec3 tan = up.cross(new Vec3(1.0, 0.0, 0.0));
         double radius = 0.12F + rng.nextFloat() * 0.16F;
         int n = 5 + rng.nextInt(2);
         Vec3[] rim = new Vec3[n];
         for (int i = 0; i < n; i++) {
            double ang = 2.0 * Math.PI * (i + 0.6 * rng.nextFloat()) / n;
            double r = radius * (0.55 + 0.6 * rng.nextFloat());
            double t = r * Math.sin(ang);
            double sag = -(t * t) / (2.0 * Math.max(0.15, bodyRadius(x)));
            rim[i] = c.add(r * Math.cos(ang), 0.0, 0.0).add(tan.scale(t)).add(up.scale(sag));
         }
         List<Face> faces = new ArrayList<>(n);
         for (int i = 0; i < n; i++) {
            Vec3 p1 = rim[i];
            Vec3 p2 = rim[(i + 1) % n];
            faces.add(makeFace(c, p1, p2, p2, false, 0, pieceId, c.add(p1).add(p2).scale(1.0 / 3.0), 0.02));
         }
         list.add(new Piece(c, List.copyOf(faces)));
      }
      return List.copyOf(list);
   }

   private static int wingPiece(int side) {
      return side < 0 ? 1 : 2;
   }

   static Vec3 body(double x, double angle) {
      double r = bodyRadius(x);
      return new Vec3(x, 0.92 * r * roundedAxis(Math.sin(angle)), r * roundedAxis(Math.cos(angle)));
   }

   private static double bodyRadius(double x) {
      double r = 0.225;
      if (x >= 1.72) {
         r = 0.0;
      } else if (x > 1.27) {
         double t = (x - 1.27) / 0.44999999999999996;
         r *= Math.sqrt(1.0 - t * t);
      } else if (x < -0.9) {
         double t = Math.min(1.0, (-0.9 - x) / 0.76);
         r -= 0.125 * t * t;
      }
      return r;
   }

   private static double roundedAxis(double v) {
      return Math.copySign(Math.pow(Math.abs(v), 0.76923078), v);
   }

   private static double chordSample(int i) {
      return (1.0 - Math.cos(Math.PI * i / WING_CHORD_STEPS)) * 0.5;
   }

   private static double[] cosineRange(int n) {
      double[] arr = new double[n + 1];
      for (int i = 0; i <= n; i++) {
         arr[i] = (1.0 - Math.cos(Math.PI * i / n)) * 0.5;
      }
      return arr;
   }

   static Vec3 wing(double span, double chord, int side, boolean upper) {
      double z = side * (0.12 + 1.13 * span);
      double leX = 0.62 - 1.57 * span;
      double cLen = leX + 1.45;
      double c = Math.clamp(chord, 0.0, 1.0);
      double yt = 0.2969 * Math.sqrt(c) + c * (-0.126 + c * (-0.3516 + c * (0.2843 - 0.1036 * c)));
      double halfThick = 5.0 * (0.09 - 0.03 * span) * cLen * Math.max(0.0, yt);
      return new Vec3(leX - chord * cLen, -0.05 + (upper ? halfThick : -halfThick), z);
   }

   private static void face(List<Face> list, Vec3 a, Vec3 b, Vec3 c, Vec3 d, boolean flip, int material, int piece) {
      Face f = makeFace(a, b, c, d, flip, material, piece, a.add(b).add(c).add(d).scale(0.25), 1.0);
      if (f.normal.lengthSqr() != 0.0) {
         list.add(f);
      }
   }

   private static Face makeFace(Vec3 a, Vec3 b, Vec3 c, Vec3 d, boolean flip, int material, int piece, Vec3 center, double edge) {
      Vec3 raw = b.subtract(a).cross(c.subtract(a)).add(c.subtract(a).cross(d.subtract(a)));
      double len = raw.length();
      Vec3 normal = len < 1.0E-10 ? Vec3.ZERO : raw.scale((flip ? -1.0 : 1.0) / len);
      return new Face(a, flip ? d : b, c, flip ? b : d, normal, center, material, piece, ShahedPaint.sample(center, a, b, c, d, material, piece), edge);
   }

   record Face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 normal, Vec3 center, int material, int piece, ShahedPaint paint, double edge) {
      Face withEdge(double newEdge) {
         return new Face(this.a, this.b, this.c, this.d, this.normal, this.center, this.material, this.piece, this.paint, newEdge);
      }

      Face withPiece(int newPiece) {
         return new Face(this.a, this.b, this.c, this.d, this.normal, this.center, this.material, newPiece, this.paint, this.edge);
      }
   }

   record Piece(Vec3 pivot, List<Face> faces) {
   }
}
