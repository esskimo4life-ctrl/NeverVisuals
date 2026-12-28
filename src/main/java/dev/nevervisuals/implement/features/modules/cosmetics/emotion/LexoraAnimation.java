package dev.nevervisuals.implement.features.modules.cosmetics.emotion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Emote animation data & keyframe interpolator (compatible with Lexora/SPEmotes JSON format).
 */
public final class LexoraAnimation {
   public record Pose(float pitch, float yaw, float roll, float x, float y, float z, boolean hasRot, boolean hasPos) {
      public static final Pose ZERO = new Pose(0, 0, 0, 0, 0, 0, false, false);
   }

   public record Move(int tick, String bone, float pitch, float yaw, float roll, float x, float y, float z, boolean hasRot, boolean hasPos) {
   }

   public final String id;
   public final boolean loop;
   public final int beginTick;
   public final int endTick;
   public final int returnTick;
   public final boolean degrees;
   public final Map<String, List<Move>> boneTracks = new HashMap<>();

   public LexoraAnimation(String id, boolean loop, int beginTick, int endTick, int returnTick, boolean degrees) {
      this.id = id;
      this.loop = loop;
      this.beginTick = beginTick;
      this.endTick = Math.max(beginTick + 1, endTick);
      this.returnTick = returnTick;
      this.degrees = degrees;
   }

   public void addMove(Move m) {
      this.boneTracks.computeIfAbsent(m.bone(), k -> new ArrayList<>()).add(m);
   }

   public Pose sample(String bone, float tick) {
      List<Move> track = this.boneTracks.get(bone);
      if (track == null || track.isEmpty()) {
         return null;
      }
      Move prev = null;
      Move next = null;
      for (Move m : track) {
         if (m.tick() <= tick) {
            prev = m;
         } else {
            next = m;
            break;
         }
      }
      if (prev == null && next == null) {
         return null;
      }
      if (prev == null) {
         return toPose(next);
      }
      if (next == null || next.tick() <= prev.tick()) {
         return toPose(prev);
      }
      float alpha = (tick - prev.tick()) / (float)(next.tick() - prev.tick());
      alpha = Math.max(0.0F, Math.min(1.0F, alpha));
      float p = lerp(prev.pitch(), next.pitch(), alpha);
      float y = lerp(prev.yaw(), next.yaw(), alpha);
      float r = lerp(prev.roll(), next.roll(), alpha);
      float px = lerp(prev.x(), next.x(), alpha);
      float py = lerp(prev.y(), next.y(), alpha);
      float pz = lerp(prev.z(), next.z(), alpha);
      if (this.degrees) {
         p = (float)Math.toRadians(p);
         y = (float)Math.toRadians(y);
         r = (float)Math.toRadians(r);
      }
      return new Pose(p, y, r, px, py, pz, prev.hasRot() || next.hasRot(), prev.hasPos() || next.hasPos());
   }

   private Pose toPose(Move m) {
      float p = this.degrees ? (float)Math.toRadians(m.pitch()) : m.pitch();
      float y = this.degrees ? (float)Math.toRadians(m.yaw()) : m.yaw();
      float r = this.degrees ? (float)Math.toRadians(m.roll()) : m.roll();
      return new Pose(p, y, r, m.x(), m.y(), m.z(), m.hasRot(), m.hasPos());
   }

   private static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }
}
