package dev.nevervisuals.base.util.render.atmosphere;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.nevervisuals.implement.features.modules.world.Atmosphere;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 3D branching storm lightning bolts, sky-flash synchronization, and thunder audio for Atmosphere Storm mode.
 */
public final class StormLightningRenderer {
   private static final long DURATION_NANOS = 580_000_000L;
   private static final int TRUNK_SEGMENTS = 18;
   private static final double BOLT_HEIGHT = 64.0;
   private static final List<Bolt> ACTIVE_BOLTS = new ArrayList<>();

   private static long nextSpawnNanos = 0L;
   private static long pausedAtNanos = 0L;
   private static float currentFlashIntensity = 0.0F;
   private static ClientLevel lastLevel = null;

   private record Segment(double x0, double y0, double z0, double x1, double y1, double z1, boolean mainTrunk) {
   }

   private static final class Bolt {
      final Vec3 groundPos;
      final List<Segment> segments;
      final long startedAtNanos;
      final double thunderDelaySec;
      final float thunderVolume;
      final float thunderPitch;
      final boolean closeImpact;
      boolean thunderPlayed;

      Bolt(
         Vec3 groundPos,
         List<Segment> segments,
         long startedAtNanos,
         double thunderDelaySec,
         float thunderVolume,
         float thunderPitch,
         boolean closeImpact
      ) {
         this.groundPos = groundPos;
         this.segments = segments;
         this.startedAtNanos = startedAtNanos;
         this.thunderDelaySec = thunderDelaySec;
         this.thunderVolume = thunderVolume;
         this.thunderPitch = thunderPitch;
         this.closeImpact = closeImpact;
      }
   }

   private StormLightningRenderer() {
   }

   public static float currentFlashIntensity() {
      return currentFlashIntensity;
   }

   public static void reset() {
      ACTIVE_BOLTS.clear();
      nextSpawnNanos = 0L;
      pausedAtNanos = 0L;
      currentFlashIntensity = 0.0F;
      lastLevel = null;
   }

   public static void tickAndSubmit(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos) {
      Minecraft mc = Minecraft.getInstance();
      Atmosphere mod = Atmosphere.getInstance();
      ClientLevel level = mc.level;
      if (mod == null
         || !mod.isEnabled()
         || mod.currentMode() != Atmosphere.Mode.STORM
         || level == null
         || !level.dimensionType().hasSkyLight()
         || mc.player == null) {
         if (!ACTIVE_BOLTS.isEmpty() || currentFlashIntensity > 0.0F) {
            reset();
         }
         return;
      }

      if (level != lastLevel) {
         reset();
         lastLevel = level;
      }

      long now = System.nanoTime();
      if (mc.isPaused()) {
         if (pausedAtNanos == 0L) {
            pausedAtNanos = now;
         }
         submitBolts(poseStack, collector, camPos, pausedAtNanos);
         return;
      } else if (pausedAtNanos != 0L) {
         long shift = now - pausedAtNanos;
         nextSpawnNanos += shift;
         pausedAtNanos = 0L;
      }

      if (nextSpawnNanos == 0L) {
         nextSpawnNanos = now + 900_000_000L;
      }

      if (now >= nextSpawnNanos) {
         spawnBolt(mc, level, now);
         double gustFactor = 1.0 - 0.30 * (mod.gusts.getValue() / 100.0);
         long delayMs = (long) ((3600L + ThreadLocalRandom.current().nextLong(3800L)) * gustFactor);
         nextSpawnNanos = now + delayMs * 1_000_000L;
      }

      float maxFlash = 0.0F;
      Iterator<Bolt> it = ACTIVE_BOLTS.iterator();
      while (it.hasNext()) {
         Bolt b = it.next();
         long elapsed = now - b.startedAtNanos;
         if (elapsed >= DURATION_NANOS) {
            it.remove();
            continue;
         }
         double sec = elapsed * 1.0E-9;
         if (!b.thunderPlayed && sec >= b.thunderDelaySec) {
            b.thunderPlayed = true;
            if (mc.getSoundManager() != null) {
               mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.LIGHTNING_BOLT_THUNDER, b.thunderPitch, b.thunderVolume));
               if (b.closeImpact) {
                  mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.GENERIC_EXPLODE.value(), 0.72F, Math.min(0.85F, b.thunderVolume * 0.55F)));
               }
            }
         }
         float env = flashEnvelope(elapsed / (double) DURATION_NANOS);
         if (env > maxFlash) {
            maxFlash = env;
         }
      }
      currentFlashIntensity = maxFlash * Mth.clamp(0.45F + 0.55F * (mod.haze.getValue() / 100.0F), 0.25F, 1.0F);

      if (!ACTIVE_BOLTS.isEmpty()) {
         submitBolts(poseStack, collector, camPos, now);
      }
   }

   private static void spawnBolt(Minecraft mc, ClientLevel level, long now) {
      ThreadLocalRandom rnd = ThreadLocalRandom.current();
      double playerYawRad = Math.toRadians(mc.player.getYRot());
      double forwardAng = playerYawRad + Math.PI * 0.5 + (rnd.nextDouble() - 0.5) * Math.toRadians(145.0);
      double dist = 20.0 + rnd.nextDouble() * 36.0;
      double gx = mc.player.getX() + Math.cos(forwardAng) * dist;
      double gz = mc.player.getZ() + Math.sin(forwardAng) * dist;
      int bx = Mth.floor(gx);
      int bz = Mth.floor(gz);
      double gy = Math.max(level.getMinY() + 1.0, level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz));
      Vec3 ground = new Vec3(gx, gy, gz);

      List<Segment> segs = new ArrayList<>(TRUNK_SEGMENTS + 24);
      double curX = 0.0;
      double curY = 0.0;
      double curZ = 0.0;
      double topDriftX = (rnd.nextDouble() - 0.5) * 14.0;
      double topDriftZ = (rnd.nextDouble() - 0.5) * 14.0;

      for (int i = 0; i < TRUNK_SEGMENTS; i++) {
         double frac = (i + 1) / (double) TRUNK_SEGMENTS;
         double taper = Math.sin(frac * Math.PI);
         double nextX = topDriftX * frac + (rnd.nextDouble() - 0.5) * 3.8 * (0.25 + 0.75 * taper);
         double nextZ = topDriftZ * frac + (rnd.nextDouble() - 0.5) * 3.8 * (0.25 + 0.75 * taper);
         double nextY = frac * BOLT_HEIGHT;
         segs.add(new Segment(curX, curY, curZ, nextX, nextY, nextZ, true));

         if (i >= 3 && i <= TRUNK_SEGMENTS - 3 && rnd.nextDouble() < 0.42) {
            double brX = nextX;
            double brY = nextY;
            double brZ = nextZ;
            double bDirX = (rnd.nextDouble() - 0.5) * 2.8;
            double bDirZ = (rnd.nextDouble() - 0.5) * 2.8;
            int brCount = 3 + rnd.nextInt(3);
            for (int k = 0; k < brCount; k++) {
               double nx = brX + bDirX * 0.7 + (rnd.nextDouble() - 0.5) * 1.4;
               double ny = brY - (2.4 + rnd.nextDouble() * 2.2);
               double nz = brZ + bDirZ * 0.7 + (rnd.nextDouble() - 0.5) * 1.4;
               segs.add(new Segment(brX, brY, brZ, nx, ny, nz, false));
               brX = nx;
               brY = ny;
               brZ = nz;
            }
         }
         curX = nextX;
         curY = nextY;
         curZ = nextZ;
      }

      double delay = Math.clamp(0.08 + dist * 0.007, 0.08, 0.42);
      float vol = (float) Math.clamp(1.15 - dist * 0.012, 0.45, 1.15);
      float pitch = 0.68F + rnd.nextFloat() * 0.24F;
      ACTIVE_BOLTS.add(new Bolt(ground, segs, now, delay, vol, pitch, dist < 34.0));
   }

   private static void submitBolts(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos, long now) {
      collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, vc) -> {
         Matrix4f mat = pose.pose();
         for (Bolt b : ACTIVE_BOLTS) {
            long elapsed = now - b.startedAtNanos;
            if (elapsed < 0L || elapsed >= DURATION_NANOS) {
               continue;
            }
            double t = elapsed / (double) DURATION_NANOS;
            float env = flashEnvelope(t);
            if (env <= 0.01F) {
               continue;
            }
            double ox = b.groundPos.x - camPos.x;
            double oy = b.groundPos.y - camPos.y;
            double oz = b.groundPos.z - camPos.z;

            for (Segment s : b.segments) {
               double x0 = ox + s.x0;
               double y0 = oy + s.y0;
               double z0 = oz + s.z0;
               double x1 = ox + s.x1;
               double y1 = oy + s.y1;
               double z1 = oz + s.z1;

               if (s.mainTrunk) {
                  emitRibbon(mat, vc, x0, y0, z0, x1, y1, z1, 0.62, 0x64, 0xB8, 0xFF, (int) (88 * env));
                  emitRibbon(mat, vc, x0, y0, z0, x1, y1, z1, 0.28, 0xC8, 0xEC, 0xFF, (int) (170 * env));
                  emitRibbon(mat, vc, x0, y0, z0, x1, y1, z1, 0.11, 0xFF, 0xFF, 0xFF, (int) (252 * env));
               } else {
                  emitRibbon(mat, vc, x0, y0, z0, x1, y1, z1, 0.28, 0x64, 0xB8, 0xFF, (int) (72 * env));
                  emitRibbon(mat, vc, x0, y0, z0, x1, y1, z1, 0.075, 0xF0, 0xFA, 0xFF, (int) (220 * env));
               }
            }

            // Ground impact flare & shock ring
            double rOut = 1.4 + t * 5.2;
            double rIn = rOut * 0.42;
            int segs = 16;
            int innerA = (int) (185 * env);
            int outerA = (int) (24 * env);
            for (int i = 0; i < segs; i++) {
               double a0 = Math.PI * 2.0 * i / segs;
               double a1 = Math.PI * 2.0 * (i + 1) / segs;
               double c0 = Math.cos(a0);
               double s0 = Math.sin(a0);
               double c1 = Math.cos(a1);
               double s1 = Math.sin(a1);
               vc.addVertex(mat, (float) (ox + c0 * rIn), (float) (oy + 0.08), (float) (oz + s0 * rIn)).setColor(235, 248, 255, innerA);
               vc.addVertex(mat, (float) (ox + c0 * rOut), (float) (oy + 0.08), (float) (oz + s0 * rOut)).setColor(100, 180, 255, outerA);
               vc.addVertex(mat, (float) (ox + c1 * rOut), (float) (oy + 0.08), (float) (oz + s1 * rOut)).setColor(100, 180, 255, outerA);
               vc.addVertex(mat, (float) (ox + c1 * rIn), (float) (oy + 0.08), (float) (oz + s1 * rIn)).setColor(235, 248, 255, innerA);
            }
         }
      });
   }

   private static void emitRibbon(
      Matrix4f mat,
      VertexConsumer vc,
      double x0,
      double y0,
      double z0,
      double x1,
      double y1,
      double z1,
      double halfW,
      int r,
      int g,
      int b,
      int a
   ) {
      if (a <= 1) {
         return;
      }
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
      vc.addVertex(mat, (float) (x0 + sx), (float) (y0 + sy), (float) (z0 + sz)).setColor(r, g, b, a);
      vc.addVertex(mat, (float) (x1 + sx), (float) (y1 + sy), (float) (z1 + sz)).setColor(r, g, b, a);
      vc.addVertex(mat, (float) (x1 - sx), (float) (y1 - sy), (float) (z1 - sz)).setColor(r, g, b, a);
      vc.addVertex(mat, (float) (x0 - sx), (float) (y0 - sy), (float) (z0 - sz)).setColor(r, g, b, a);
   }

   private static float flashEnvelope(double t) {
      if (t < 0.0 || t >= 1.0) {
         return 0.0F;
      }
      double p1 = t < 0.14 ? 1.0 : Math.exp(-(t - 0.14) * 14.0);
      double p2 = t >= 0.22 ? Math.exp(-Math.pow((t - 0.27) / 0.09, 2.0)) * 0.92 : 0.0;
      double tail = Math.exp(-t * 4.8) * 0.55;
      return (float) Mth.clamp(Math.max(Math.max(p1, p2), tail) * (1.0 - Math.pow(t, 3.0)), 0.0, 1.0);
   }
}
