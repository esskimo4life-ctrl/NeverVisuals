package dev.nevervisuals.implement.features.modules.effects.killeffects;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.world.phys.Vec3;

record ShahedFragment(ShahedFlight.Frame frame, Vec3 pivot, Vec3 position, ShahedDebris.Rotation rotation) {
   static List<Path> split(ShahedFlight.Frame frame, double seed, ShahedDebris.Terrain terrain) {
      Random rng = new Random(Double.doubleToLongBits(seed));
      List<Path> paths = new ArrayList<>();
      for (int pieceId = 1; pieceId < ShahedMesh.PIECE_COUNT; pieceId++) {
         ShahedMesh.Piece piece = ShahedMesh.detached(pieceId, seed / (2.0 * Math.PI));
         Vec3 startPos = frame.position().add(frame.rotate(piece.pivot()));
         Vec3 vel;
         Vec3 axis;
         double spin;
         double gravity;
         if (pieceId >= ShahedMesh.FIRST_SHARD) {
            double ang = 2.0 * Math.PI * rng.nextDouble();
            double horiz = 5.0F + 7.0F * rng.nextFloat();
            vel = new Vec3(horiz * Math.cos(ang), 4.0F + 7.0F * rng.nextFloat(), horiz * Math.sin(ang));
            axis = new Vec3(Math.sin(ang), rng.nextDouble() - 0.5, -Math.cos(ang)).normalize();
            spin = 12.0 + 18.0 * rng.nextDouble();
            gravity = 18.0;
         } else {
            int side = pieceId == 1 ? -1 : (pieceId == 2 ? 1 : 0);
            Vec3 baseVel = frame.side()
               .scale(side * 3.0 + 0.35 * Math.cos(seed + pieceId))
               .add(frame.forward().scale(side == 0 ? -2.8 : 1.9));
            axis = frame.rotate(new Vec3(0.8, 0.4 * side, 0.5)).normalize();
            vel = new Vec3(baseVel.x, 2.8 + 0.6 * Math.sin(seed + pieceId * 2.31), baseVel.z);
            spin = 4.4 + 0.9 * pieceId;
            gravity = 9.0;
         }
         List<Vec3> worldProbes = probes(piece, pieceId >= ShahedMesh.FIRST_SHARD).stream()
            .map(v -> frame.rotate(v.subtract(piece.pivot())))
            .toList();
         ShahedDebris.Track track = ShahedDebris.simulate(terrain, startPos, vel, axis, spin, gravity, 9.0, worldProbes);
         paths.add(new Path(pieceId, frame, piece, axis, track));
      }
      return List.copyOf(paths);
   }

   private static List<Vec3> probes(ShahedMesh.Piece piece, boolean allVertices) {
      Set<Vec3> unique = new LinkedHashSet<>();
      for (ShahedMesh.Face face : piece.faces()) {
         unique.add(face.a());
         unique.add(face.b());
         unique.add(face.c());
         unique.add(face.d());
      }
      List<Vec3> verts = new ArrayList<>(unique);
      if (allVertices) {
         return List.copyOf(verts);
      }
      Set<Vec3> extreme = new LinkedHashSet<>();
      for (int dx = -1; dx <= 1; dx++) {
         for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
               if ((dx | dy | dz) == 0) {
                  continue;
               }
               Vec3 dir = new Vec3(dx, dy, dz);
               Vec3 best = verts.getFirst();
               double bestDot = best.dot(dir);
               for (int i = 1; i < verts.size(); i++) {
                  Vec3 v = verts.get(i);
                  double d = v.dot(dir);
                  if (d > bestDot) {
                     bestDot = d;
                     best = v;
                  }
               }
               extreme.add(best);
            }
         }
      }
      Vec3 avg = Vec3.ZERO;
      for (Vec3 v : extreme) {
         avg = avg.add(v);
      }
      avg = avg.scale(1.0 / extreme.size());

      Vec3 bottom = null;
      double bottomDist = Double.POSITIVE_INFINITY;
      Vec3 top = null;
      double topDist = Double.POSITIVE_INFINITY;
      for (ShahedMesh.Face face : piece.faces()) {
         double distSq = face.center().distanceToSqr(avg);
         if (face.normal().y < -0.15 && distSq < bottomDist) {
            bottomDist = distSq;
            bottom = face.center();
         } else if (face.normal().y > 0.15 && distSq < topDist) {
            topDist = distSq;
            top = face.center();
         }
      }
      if (bottom != null) {
         extreme.add(bottom);
      }
      if (top != null) {
         extreme.add(top);
      }
      return List.copyOf(extreme);
   }

   Vec3 transform(Vec3 v) {
      return this.position.add(this.rotate(v.subtract(this.pivot)));
   }

   Vec3 rotate(Vec3 v) {
      return this.rotation.apply(this.frame.rotate(v));
   }

   static List<Contact> contacts(List<Path> paths) {
      return paths.stream()
         .filter(p -> p.track.firstContact() != null)
         .map(p -> new Contact(p.piece, p.track.firstContact()))
         .sorted(Comparator.comparingDouble((Contact c) -> c.hit.time()).thenComparingInt(Contact::piece))
         .toList();
   }

   record Contact(int piece, ShahedDebris.Contact hit) {
   }

   record Path(int piece, ShahedFlight.Frame frame, ShahedMesh.Piece mesh, Vec3 axis, ShahedDebris.Track track) {
      ShahedFragment at(double time) {
         ShahedDebris.Pose p = this.track.at(time);
         return p == null ? null : new ShahedFragment(this.frame, this.mesh.pivot(), p.center(), new ShahedDebris.Rotation(this.axis, p.angle()));
      }
   }
}
