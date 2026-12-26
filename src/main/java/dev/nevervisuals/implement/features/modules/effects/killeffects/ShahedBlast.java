package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

final class ShahedBlast {
   static final double DURATION = 2.3000000000000003;
   static final Identifier ATLAS = Identifier.fromNamespaceAndPath("nevervisuals", "textures/effect/shahed_blast.png");
   private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
   private static final int FULL_BRIGHT = 15728880;

   private final List<Puff> puffs;
   private final List<Puff> groundJets;
   private final List<Puff> contactSparks;
   private final List<Smoke> smoke;
   private final ShahedVolume centralVolume;
   private final Vec3 wind;
   private final double ambient;
   private final boolean grounded;

   private ShahedBlast(
      List<Puff> puffs,
      List<Puff> groundJets,
      List<Puff> contactSparks,
      List<Smoke> smoke,
      ShahedVolume centralVolume,
      Vec3 wind,
      double ambient,
      boolean grounded
   ) {
      this.puffs = List.copyOf(puffs);
      this.groundJets = List.copyOf(groundJets);
      this.contactSparks = List.copyOf(contactSparks);
      this.smoke = List.copyOf(smoke);
      this.centralVolume = centralVolume;
      this.wind = wind;
      this.ambient = ambient;
      this.grounded = grounded;
   }

   static ShahedBlast create(Vec3 ground, double seed, double ambient, boolean grounded, List<ShahedFragment.Path> paths) {
      return create(ground, seed, ambient, grounded, paths, seed);
   }

   static ShahedBlast create(Vec3 ground, double seed, double ambient, boolean grounded, List<ShahedFragment.Path> paths, double jetSeed) {
      Random rng = new Random(Double.doubleToLongBits(seed));
      Random jetRng = new Random(Double.doubleToLongBits(seed));
      Vec3 groundCenter = grounded ? Vec3.ZERO : ground.add(0.0, -0.65, 0.0);
      List<Puff> groundJets = groundJets(jetSeed, jetRng, grounded);
      double windAngle = jetSeed + (jetRng.nextBoolean() ? 1 : -1) * (0.9F + 0.6F * jetRng.nextFloat());
      Vec3 wind = radial(windAngle).scale(0.45F + 0.3F * jetRng.nextFloat());

      List<Puff> puffs = new ArrayList<>(96);
      puffs.add(new Puff(3, 0, ground, Vec3.ZERO, 0.0, 0.0, 0.0, 0.15, 0.18, 1.68, 0.9, 0.96, 0.0, 0.0));
      puffs.add(new Puff(1, 0, ground, new Vec3(0.0, 0.7, 0.0), 2.1, 0.0, 0.0, 0.44, 0.25, 1.56, 0.88, 0.96, -0.2, 0.5));
      for (int i = 0; i < 9; i++) {
         Vec3 dir = radial(seed + i * (2.0 * Math.PI) / 9.0 + signed(rng, 0.21));
         Vec3 pos = groundCenter.add(dir.scale(0.18)).add(0.0, 0.38 + rng.nextDouble() * 0.38, 0.0);
         double delay = 0.018 + rng.nextDouble() * 0.056;
         Vec3 vel = dir.scale(4.2 + rng.nextDouble() * 2.4).add(0.0, 0.8 + rng.nextDouble() * 1.8, 0.0);
         puffs.add(new Puff(0, i % 4, pos, vel, 3.3, 0.0, delay, 1.25 + rng.nextDouble() * 0.75, 0.25, 0.95 + rng.nextDouble() * 0.55, 0.82, 0.62, signed(rng, 0.64), signed(rng, 0.84)));
         if (i % 2 == 0) {
            puffs.add(new Puff(1, 1 + (i / 2) % 3, pos.add(0.0, 0.28, 0.0), vel.scale(0.65), 3.1, 0.0, delay + 0.02, 0.44 + rng.nextDouble() * 0.4, 0.2, 0.78 + rng.nextDouble() * 0.46, 0.95, 0.78, signed(rng, 0.58), signed(rng, 0.72)));
         }
      }
      for (int i = 0; i < 24; i++) {
         Vec3 dir = radial(rng.nextDouble() * 2.0 * Math.PI);
         Vec3 vel = dir.scale(2.5 + rng.nextDouble() * 5.5).add(0.0, 1.2 + rng.nextDouble() * 4.3, 0.0);
         puffs.add(new Puff(3, 1, ground.add(dir.scale(0.18)), vel, 0.68, 6.9, rng.nextDouble() * 0.21, 0.42 + rng.nextDouble() * 0.48, 0.033, 0.022 + rng.nextDouble() * 0.04, 2.4, 0.85, signed(rng, 1.25), signed(rng, 2.2)));
      }

      List<Smoke> smoke = new ArrayList<>();
      if (grounded) {
         for (int i = 0; i < 24; i++) {
            Vec3 base = radial(seed + i * 2.4).scale(0.08 + rng.nextDouble() * 0.14).add(0.0, 0.14, 0.0);
            smoke.add(new Smoke(i % 4, base, 0.55 + i * 0.32 + rng.nextDouble() * 0.07, 2.9 + rng.nextDouble() * 0.85, 0.73 + rng.nextDouble() * 0.29, 0.92 + rng.nextDouble() * 0.26, 0.43 + rng.nextDouble() * 0.15, seed + i * 2.4, true));
         }
      }
      for (ShahedFragment.Path path : paths) {
         if (path.piece() >= ShahedMesh.FIRST_SHARD) {
            continue;
         }
         ShahedDebris.Track track = path.track();
         ShahedDebris.Contact hit = track.firstContact();
         if (hit == null) {
            continue;
         }
         double t = hit.time() + 0.1 + 0.15 * path.piece();
         while (t < 6.9) {
            ShahedDebris.Pose pose = track.at(t);
            if (pose == null) {
               break;
            }
            smoke.add(new Smoke(rng.nextInt(4), pose.center().add(0.0, 0.19, 0.0), t, 1.9 + rng.nextDouble() * 0.72, 0.44 + rng.nextDouble() * 0.21, 0.56 + rng.nextDouble() * 0.19, 0.27 + rng.nextDouble() * 0.16, rng.nextDouble() * 2.0 * Math.PI, false));
            t += 0.63 + rng.nextDouble() * 0.31;
         }
      }

      ShahedVolume volume = new ShahedVolume(groundCenter, seed / (2.0 * Math.PI), ambient, grounded, wind, groundJets.stream().map(Puff::velocity).toList());
      return new ShahedBlast(puffs, groundJets, contactSparks(paths, rng), smoke, volume, wind, ambient, grounded);
   }

   private static List<Puff> groundJets(double jetSeed, Random rng, boolean grounded) {
      if (!grounded) {
         return List.of();
      }
      List<Puff> jets = new ArrayList<>(8);
      for (int i = 0; i < 8; i++) {
         double angle = jetSeed + ((i + 0.5F) * 0.125F - 0.5F) * 3.8F + (rng.nextFloat() - 0.5F) * 0.35F;
         double elev = 0.55F + rng.nextFloat() * 0.65F;
         double speed = 5.5F + rng.nextFloat() * 3.0F;
         double norm = (speed - 5.5) / 3.0;
         Vec3 vel = radial(angle).scale(Math.cos(elev) * speed).add(0.0, Math.sin(elev) * speed, 0.0);
         jets.add(new Puff(0, i % 4, Vec3.ZERO, vel, 0.74, 8.5, 0.012 + 0.045 * rng.nextDouble(), 0.82 + 0.24 * norm, 0.12, 0.34 + 0.14 * norm, 2.8, 0.42 + 0.14 * norm, angle, signed(rng, 0.2)));
      }
      return jets;
   }

   private static List<Puff> contactSparks(List<ShahedFragment.Path> paths, Random rng) {
      List<Puff> sparks = new ArrayList<>();
      for (ShahedFragment.Contact c : ShahedFragment.contacts(paths)) {
         ShahedDebris.Contact hit = c.hit();
         double s = Math.clamp(hit.speed() / 12.0, 0.0, 1.0);
         int count = c.piece() >= ShahedMesh.FIRST_SHARD ? 2 : 4;
         for (int i = 0; i < count; i++) {
            Vec3 dir = radial(rng.nextDouble() * 2.0 * Math.PI);
            Vec3 vel = dir.scale(0.4 + s * rng.nextDouble()).add(0.0, 0.85 + s * 1.5, 0.0);
            sparks.add(new Puff(3, 1, hit.point().add(0.0, 0.035, 0.0), vel, 0.8, 5.0, hit.time(), 0.14 + rng.nextDouble() * 0.13, 0.035, 0.016, 1.8, 0.4 + 0.5 * s, signed(rng, 1.0), signed(rng, 4.0)));
         }
      }
      return sparks;
   }

   int groundJetCount() {
      return this.groundJets.size();
   }

   ShahedVolume.FireParameters fireParameters(Vec3 camera, double t) {
      return this.centralVolume.fireParameters(camera, t);
   }

   void submit(EffectRenderContext ctx, Vec3 camera, double t) {
      List<Card> cards = this.rendererCards(camera, t, !KillEffectBridge.shahedGpuBlast());
      if (!cards.isEmpty()) {
         ctx.submitTexture(ATLAS, (pose, vc) -> {
            for (Card card : cards) {
               card.draw(pose, vc);
            }
         });
      }
   }

   List<Card> rendererCards(Vec3 camera, double t, boolean includeFire) {
      if (t < 0.0 || t >= ShahedTiming.AFTERMATH) {
         return List.of();
      }
      List<Card> cards = new ArrayList<>(t < DURATION ? this.puffs.size() + 96 : 32);
      if (includeFire && t < DURATION) {
         double fade = 1.0 - ShahedTiming.smooth(2.04, DURATION, t);
         this.addPuffCards(cards, this.puffs, camera, t, fade, this.grounded);
         this.addLegacyVolumeCards(cards, camera, t);
      }
      this.addPuffCards(cards, this.contactSparks, camera, t, ShahedTiming.smokeFade(t), false);
      this.addSmokeCards(cards, camera, t);
      cards.sort(Comparator.comparingDouble(Card::distance).reversed());
      return cards;
   }

   private void addLegacyVolumeCards(List<Card> cards, Vec3 camera, double t) {
      ShahedVolume.FireParameters fp = this.centralVolume.fireParameters(camera, t);
      double maxFire = Math.max(fp.domeFire(), fp.puffFire());
      double domeOp = Math.clamp(0.16 + 0.14 * maxFire, 0.0, 0.46);
      double puffOp = Math.clamp(0.06 + 0.12 * (fp.domeDensity() + fp.puffDensity()), 0.0, 0.34);
      this.addVolumeBlob(cards, camera, fp.domeCenter(), fp.domeRadius(), fp.domeDensity(), maxFire > 0.16 ? 1 : 0, domeOp, 10, 0.44, true, t * 0.8);
      this.addVolumeBlob(cards, camera, fp.puffCenter(), fp.puffRadius(), fp.puffDensity(), fp.puffFire() > 0.08 ? 1 : 2, puffOp, 8, 0.52, false, t * -0.6);
      if (fp.grounded()) {
         this.addDustCurtain(cards, camera, fp, t);
         this.addJetCards(cards, camera, fp, t);
      }
      if (fp.column() > 0.01) {
         this.addColumnCards(cards, camera, fp, t);
      }
   }

   private void addVolumeBlob(
      List<Card> cards,
      Vec3 camera,
      Vec3 center,
      double radius,
      double density,
      int row,
      double maxOp,
      int count,
      double spread,
      boolean clip,
      double spin
   ) {
      if (density <= 0.001 || radius <= 0.001) {
         return;
      }
      double baseOp = Math.clamp(density * maxOp, 0.0, 0.62);
      for (int i = 0; i < count; i++) {
         double ang = 2.0 * Math.PI * i / count + spin;
         double ring = 0.22 + 0.58 * ((i % 3) / 2.0);
         Vec3 pos = center.add(Math.cos(ang) * radius * spread * ring, ((i % 4) - 1.5) * radius * 0.16, Math.sin(ang) * radius * spread * ring);
         Vec3 toCam = camera.subtract(pos);
         double d = toCam.length();
         if (d < 1.0E-4) {
            continue;
         }
         double alpha = baseOp * (0.72 + 0.28 * (1.0 - (i % 4) / 4.0));
         addCard(cards, row, (i * 3 + row) % 4, pos, toCam.scale(1.0 / d), d, radius * (0.52 + 0.18 * (i % 3)), 0.82 + 0.24 * (i % 2), ang, (ShahedVisual.channel(alpha) << 24) | ShahedVisual.rgb(1.0, 1.0, 1.0), clip);
      }
   }

   private void addDustCurtain(List<Card> cards, Vec3 camera, ShahedVolume.FireParameters fp, double t) {
      double d = fp.surgeDensity();
      if (d <= 0.001) {
         return;
      }
      int count = 18;
      double front = Math.max(0.4, fp.surgeFront());
      for (int i = 0; i < count; i++) {
         double ang = 2.0 * Math.PI * i / count + fp.seed() * 2.1;
         double rad = front + ((i % 3) - 1) * fp.surgeWidth() * 0.35;
         Vec3 pos = fp.crater().add(Math.cos(ang) * rad, fp.surgeHeight() * (0.18 + (i % 4) * 0.16), Math.sin(ang) * rad);
         Vec3 toCam = camera.subtract(pos);
         double dist = toCam.length();
         if (dist < 1.0E-4) {
            continue;
         }
         int ch = ShahedVisual.channel(Math.clamp(d * 0.18, 0.0, 0.28));
         addCard(cards, (i & 1) == 0 ? 0 : 2, (i * 5) % 4, pos, toCam.scale(1.0 / dist), dist, 0.48 + fp.surgeWidth() * 0.38, 0.72 + (i & 1) * 0.2, ang + t, (ch << 24) | ShahedVisual.rgb(0.9, 0.84, 0.72), true);
      }
   }

   private void addJetCards(List<Card> cards, Vec3 camera, ShahedVolume.FireParameters fp, double t) {
      if (fp.jetDensity() <= 0.001) {
         return;
      }
      Vec3 crater = fp.crater();
      Vec3[] tips = fp.jetTips();
      for (int i = 0; i < tips.length; i++) {
         Vec3 tip = tips[i];
         Vec3 pos = crater.lerp(tip, 0.52);
         Vec3 toCam = camera.subtract(pos);
         double dist = toCam.length();
         if (dist < 1.0E-4) {
            continue;
         }
         double len = crater.distanceTo(tip);
         int ch = ShahedVisual.channel(Math.clamp(fp.jetDensity() * 0.11, 0.0, 0.3));
         addCard(cards, (i & 1) == 0 ? 0 : 1, i % 4, pos, toCam.scale(1.0 / dist), dist, Math.max(0.18, len * 0.22), 2.8, t * 2.0 + i, (ch << 24) | ShahedVisual.rgb(1.0, 0.86, 0.65), false);
      }
   }

   private void addColumnCards(List<Card> cards, Vec3 camera, ShahedVolume.FireParameters fp, double t) {
      for (int i = 0; i < 7; i++) {
         double y = fp.crater().y + fp.surgeHeight() * 0.45 + i * 0.42;
         double dy = y - fp.crater().y;
         Vec3 pos = fp.crater().add(fp.wind().scale(dy * 0.55)).add(0.0, dy, 0.0);
         Vec3 toCam = camera.subtract(pos);
         double dist = toCam.length();
         if (dist < 1.0E-4) {
            continue;
         }
         double alpha = Math.clamp(fp.column() * 0.12, 0.0, 0.2) * (1.0 - i / 10.0);
         addCard(cards, 2, (i + 1) % 4, pos, toCam.scale(1.0 / dist), dist, 0.42 + i * 0.055, 1.5, t + i * 0.7, (ShahedVisual.channel(alpha) << 24) | ShahedVisual.rgb(0.62, 0.62, 0.58), false);
      }
   }

   private void addPuffCards(List<Card> cards, List<Puff> list, Vec3 camera, double t, double fade, boolean clip) {
      for (Puff p : list) {
         double age = t - p.delay;
         if (age < 0.0 || age >= p.life) {
            continue;
         }
         double u = age / p.life;
         double dragT = p.drag == 0.0 ? age : -Math.expm1(-p.drag * age) / p.drag;
         Vec3 pos = p.center.add(p.velocity.scale(dragT)).add(0.0, -0.5 * p.gravity * age * age, 0.0);
         if (clip && pos.y < 0.0) {
            continue;
         }
         Vec3 toCam = camera.subtract(pos);
         double dist = toCam.length();
         if (dist < 1.0E-4) {
            continue;
         }
         double camFade = ShahedTiming.smooth(0.35, (p.row == 3 && p.col == 0) ? 2.0 : 1.25, dist);
         double lifeFade = 1.0 - ShahedTiming.smooth(p.row == 3 ? 0.18 : 0.22, 1.0, u);
         double inFade = (p.row == 3 && p.col == 0) ? 1.0 : ShahedTiming.smooth(0.0, 0.075, age);
         int ch = ShahedVisual.channel(p.opacity * camFade * inFade * lifeFade * fade);
         if (ch <= 1) {
            continue;
         }
         double size = p.from + (p.to - p.from) * Math.pow(u, 0.48);
         double shade = (p.row == 1 || p.row == 3) ? 1.0 : 0.49 + 0.51 * this.ambient;
         addCard(cards, p.row, p.col, pos, toCam.scale(1.0 / dist), dist, size, p.aspect, p.roll + p.spin * age, (ch << 24) | ShahedVisual.rgb(shade, shade, shade), clip);
      }
   }

   private void addSmokeCards(List<Card> cards, Vec3 camera, double t) {
      double fade = ShahedTiming.smokeFade(t);
      for (Smoke s : this.smoke) {
         double age = t - s.delay;
         if (age <= 0.0 || age >= s.life) {
            continue;
         }
         double u = age / s.life;
         double rise = age * s.speed * (1.0 - 0.24 * u);
         double ang = s.swirl + age * 0.95;
         Vec3 pos = s.base.add(this.wind.scale(0.8 * rise)).add(radial(ang).scale(0.15 * rise)).add(0.0, rise, 0.0);
         Vec3 toCam = camera.subtract(pos);
         double dist = toCam.length();
         if (dist < 1.0E-4) {
            continue;
         }
         double camFade = ShahedTiming.smooth(0.35, 1.25, dist);
         double alphaEnv = ShahedTiming.smooth(0.0, 0.32, age) * (1.0 - ShahedTiming.smooth(0.32, 1.0, u));
         int ch = ShahedVisual.channel(s.opacity * camFade * alphaEnv * fade);
         if (ch <= 1) {
            continue;
         }
         double size = (0.25 + 0.14 * rise + 0.17 * Math.sqrt(u)) * s.width;
         double shade = (0.58 + 0.42 * this.ambient) * (0.87 + 0.13 * u);
         addCard(cards, 2, s.tile, pos, toCam.scale(1.0 / dist), dist, size, s.crater ? 1.45 : 1.2, 0.46 * Math.sin(ang), (ch << 24) | ShahedVisual.rgb(shade, shade, shade), s.crater);
      }
   }

   private static void addCard(
      List<Card> cards,
      int row,
      int col,
      Vec3 center,
      Vec3 face,
      double dist,
      double radius,
      double aspect,
      double roll,
      int color,
      boolean clip
   ) {
      Vec3 rightRaw = UP.cross(face);
      Vec3 right = rightRaw.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : rightRaw.normalize();
      Vec3 up = face.cross(right).normalize();
      double s = Math.sin(roll);
      double c = Math.cos(roll);
      Vec3 rx = right.scale(c * radius).add(up.scale(s * radius));
      Vec3 ux = up.scale(c * radius * aspect).subtract(right.scale(s * radius * aspect));
      float u0 = col * 0.25F + 0.001953125F;
      float v0 = row * 0.25F + 0.001953125F;
      float span = 0.24609375F;
      Vertex[] quad = new Vertex[]{
         new Vertex(center.subtract(rx).subtract(ux), u0, v0 + span),
         new Vertex(center.add(rx).subtract(ux), u0 + span, v0 + span),
         new Vertex(center.add(rx).add(ux), u0 + span, v0),
         new Vertex(center.subtract(rx).add(ux), u0, v0)
      };
      List<Vertex> poly = clip ? clip(quad) : List.of(quad);
      if (poly.size() >= 3) {
         cards.add(new Card(poly, face, color, dist));
      }
   }

   private static List<Vertex> clip(Vertex[] quad) {
      List<Vertex> out = new ArrayList<>(5);
      Vertex prev = quad[3];
      boolean prevInside = prev.pos.y >= 0.025;
      for (Vertex curr : quad) {
         boolean currInside = curr.pos.y >= 0.025;
         if (currInside != prevInside) {
            double alpha = (0.025 - prev.pos.y) / (curr.pos.y - prev.pos.y);
            out.add(new Vertex(prev.pos.lerp(curr.pos, alpha), (float) (prev.u + (curr.u - prev.u) * alpha), (float) (prev.v + (curr.v - prev.v) * alpha)));
         }
         if (currInside) {
            out.add(curr);
         }
         prev = curr;
         prevInside = currInside;
      }
      return out;
   }

   private static Vec3 radial(double angle) {
      return new Vec3(Math.cos(angle), 0.0, Math.sin(angle));
   }

   private static double signed(Random rng, double mag) {
      return (rng.nextDouble() * 2.0 - 1.0) * mag;
   }

   record Vertex(Vec3 pos, float u, float v) {
   }

   record Puff(int row, int col, Vec3 center, Vec3 velocity, double drag, double gravity, double delay, double life, double from, double to, double aspect, double opacity, double roll, double spin) {
   }

   record Smoke(int tile, Vec3 base, double delay, double life, double speed, double width, double opacity, double swirl, boolean crater) {
   }

   record Card(List<Vertex> polygon, Vec3 face, int color, double distance) {
      void draw(PoseStack.Pose pose, VertexConsumer vc) {
         if (this.polygon.size() == 4) {
            for (Vertex v : this.polygon) {
               this.vertex(pose, vc, v);
            }
            return;
         }
         for (int i = 1; i < this.polygon.size() - 1; i++) {
            this.vertex(pose, vc, this.polygon.getFirst());
            this.vertex(pose, vc, this.polygon.get(i));
            this.vertex(pose, vc, this.polygon.get(i + 1));
            this.vertex(pose, vc, this.polygon.get(i + 1));
         }
      }

      private void vertex(PoseStack.Pose pose, VertexConsumer vc, Vertex v) {
         vc.addVertex(pose, (float) v.pos.x, (float) v.pos.y, (float) v.pos.z)
            .setColor(this.color)
            .setUv(v.u, v.v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(FULL_BRIGHT)
            .setNormal(pose, (float) this.face.x, (float) this.face.y, (float) this.face.z);
      }
   }
}
