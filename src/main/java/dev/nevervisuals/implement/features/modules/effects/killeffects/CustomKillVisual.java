package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.SimPose;
import dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.TerrainShard;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Pure 3D procedural & textured visual effects for KillEffect modes (Shahed & Freeze kept intact; others hyper-realistic).
 */
final class CustomKillVisual {
   private static final int FULL_BRIGHT = 15728880;
   private static final Vec3 SUN_DIR = KillMeshHelper.SUN_DIR;
   private static final double TAU = KillMeshHelper.TAU;

   private final KillEffectMode mode;
   private final Vec3 origin;
   private final double feetOffset;
   private final float height;
   private final float width;
   private final double yaw;
   private final double viewYaw;
   private final int primaryRgb;
   private final int accentRgb;
   private final boolean starBurst;
   private final int starRgb;
   private final Identifier victimSkin;
   private final double skyAmbient;
   private final ShahedDebrisTerrain terrain;
   private final long startedAtNanos;

   private final List<TerrainShard> primaryShards;
   private final List<TerrainShard> starShards;

   CustomKillVisual(
      KillEffectMode mode,
      Vec3 origin,
      double feetOffset,
      float height,
      float width,
      double yaw,
      double viewYaw,
      int primaryRgb,
      int accentRgb,
      boolean starBurst,
      int starRgb,
      Identifier victimSkin,
      double skyAmbient,
      ShahedDebrisTerrain terrain,
      long startedAtNanos
   ) {
      this.mode = mode;
      this.origin = origin;
      this.feetOffset = feetOffset;
      this.height = Math.max(0.4F, height);
      this.width = Math.max(0.4F, width);
      this.yaw = yaw;
      this.viewYaw = viewYaw;
      this.primaryRgb = primaryRgb & 0x00FFFFFF;
      this.accentRgb = accentRgb & 0x00FFFFFF;
      this.starBurst = starBurst;
      this.starRgb = starRgb & 0x00FFFFFF;
      this.victimSkin = victimSkin;
      this.skyAmbient = Math.clamp(skyAmbient, 0.35, 1.0);
      this.terrain = terrain;
      this.startedAtNanos = startedAtNanos;

      long seed = Float.floatToIntBits((float) origin.x) * 73856093L
         ^ Float.floatToIntBits((float) origin.z) * 19349663L
         ^ startedAtNanos;
      Random rnd = new Random(seed);
      this.primaryShards = buildPrimaryShards(mode, this.width, this.height, this.primaryRgb, this.accentRgb, rnd);
      this.starShards = starBurst ? buildStarShards(this.height, this.starRgb, rnd) : List.of();
   }

   private static List<TerrainShard> buildPrimaryShards(
      KillEffectMode mode, float width, float height, int primaryRgb, int accentRgb, Random rnd
   ) {
      int count = switch (mode) {
         case FREEZE -> 80;
         case BALLOON -> 64;
         case SINGULARITY -> 105;
         case PIANO -> 95;
         case BURN -> 95;
         case LIGHTNING -> 80;

         case METEOR -> 110;
         case TORNADO -> 110;
         case SAKURA -> 520;
         case SLASH -> 80;
         case SHATTER -> 120;
         case GRAVE -> 56;
         case TRAIN -> 68;
         case TOILET -> 54;
         case BLOOD_NOVA -> 76;
         case DIVINE_WRATH -> 64;
         case SPIRIT -> 36;
         case COFFIN -> 40;
         case END_PORTAL, UFO, ANVIL_DROP, DRAGON_SWOOP -> 48;
         case ORBITAL_STRIKE -> 64;
         case DARK_GRASP -> 44;
         default -> 0;
      };
      if (count == 0) {
         return List.of();
      }
      List<TerrainShard> list = new ArrayList<>(count);
      int[] freezePalette = new int[]{0xF4FAFF, 0xDCEFFF, 0xB8E6FF, 0x89D0F5, 0x6AA6C9, 0xE2F7FF};
      int[] confettiPalette = new int[]{0xFFBE3B, 0xFF4B5C, 0x3CE5FF, 0xFFFFFF, 0xD26BFF, 0x6AFF95, primaryRgb};
      int[] burnPalette = new int[]{0xFF6B1A, 0xFFAA33, 0xFFD966, 0xFF3A0E, 0x302624};
      int[] earthPalette = new int[]{0x4A4847, 0x363434, 0x5B5855, 0x2B2A2C, 0x68635E};
      int[] lightningPalette = new int[]{0x444750, 0x2E3138, 0x585B64, 0xE8F7FF, primaryRgb};
      int[] meteorPalette = new int[]{0xFF4514, 0xFF8C24, 0xFFE07D, 0x3C2620, 0x231A18};
      int[] sakuraPalette = new int[]{0xFFB8DC, 0xFFE3F2, 0xFF8EC5, 0xFFCDE7, 0xFFF5FA, 0xFFFFD8E8, primaryRgb};
      int[] glassPalette = new int[]{0xB8F0FF, 0xE6FBFF, 0x70D2F2, 0xFFFFFF, 0xD8D4FF, primaryRgb};

      for (int i = 0; i < count; i++) {
         double ang = (TAU * i / count) + (rnd.nextDouble() - 0.5) * 0.45;
         double rad;
         double ox;
         double oy;
         double oz;
         double vx;
         double vy;
         double vz;
         double sx;
         double sy;
         double sz;
         int rgb;
         boolean crystal = false;

         if (mode == KillEffectMode.FREEZE) {
            rad = width * (0.14 + 0.52 * rnd.nextDouble());
            ox = Math.cos(ang) * rad;
            oz = Math.sin(ang) * rad;
            oy = 0.08 + rnd.nextDouble() * height * 1.02;
            double spd = 1.9 + rnd.nextDouble() * 3.8;
            vx = Math.cos(ang) * spd + (rnd.nextDouble() - 0.5) * 0.9;
            vz = Math.sin(ang) * spd + (rnd.nextDouble() - 0.5) * 0.9;
            vy = 0.8 + (oy / height) * 2.4 + rnd.nextDouble() * 2.2;
            crystal = i % 2 == 0;
            sx = 0.055 + rnd.nextDouble() * 0.11;
            sy = crystal ? 0.08 + rnd.nextDouble() * 0.14 : 0.03 + rnd.nextDouble() * 0.05;
            sz = 0.05 + rnd.nextDouble() * 0.10;
            rgb = freezePalette[rnd.nextInt(freezePalette.length)];
         } else if (mode == KillEffectMode.BALLOON) {
            ox = (rnd.nextDouble() - 0.5) * 0.20;
            oy = (rnd.nextDouble() - 0.5) * 0.20;
            oz = (rnd.nextDouble() - 0.5) * 0.20;
            if (i < 16) {
               // Torn curled latex rubber shreds snapping outward and falling under gravity
               double elev = (rnd.nextDouble() - 0.35) * 1.1;
               double spd = 2.6 + rnd.nextDouble() * 3.8;
               vx = Math.cos(ang) * Math.cos(elev) * spd;
               vz = Math.sin(ang) * Math.cos(elev) * spd;
               vy = Math.sin(elev) * spd + 0.6;
               sx = 0.065 + rnd.nextDouble() * 0.08;
               sy = 0.012;
               sz = 0.025 + rnd.nextDouble() * 0.04;
               rgb = i % 3 == 0 ? 0xD9B594 : (i % 3 == 1 ? primaryRgb : 0xB88B68);
               crystal = true; // tag as latex shred
            } else {
               // Metallic foil & colorful paper confetti with high drag and flutter
               double elev = (rnd.nextDouble() - 0.15) * 1.35;
               double spd = 2.2 + rnd.nextDouble() * 4.0;
               vx = Math.cos(ang) * Math.cos(elev) * spd;
               vz = Math.sin(ang) * Math.cos(elev) * spd;
               vy = Math.sin(elev) * spd + 1.5;
               sx = 0.055 + rnd.nextDouble() * 0.065;
               sy = 0.008;
               sz = 0.045 + rnd.nextDouble() * 0.055;
               rgb = confettiPalette[rnd.nextInt(confettiPalette.length)];
            }
         } else if (mode == KillEffectMode.SINGULARITY) {
            if (i < 25) {
               // Physical ripped terrain rock/earth chunks pulled into orbit
               rad = 1.6 + rnd.nextDouble() * 2.5;
               ox = ang;
               oy = -0.35 - rnd.nextDouble() * 0.45;
               oz = rad;
               vx = 0.52 + rnd.nextDouble() * 0.55;
               vy = 0.25 + rnd.nextDouble() * 0.55;
               vz = 1.5 + rnd.nextDouble() * 2.0;
               sx = 0.05 + rnd.nextDouble() * 0.08;
               sy = 0.04 + rnd.nextDouble() * 0.07;
               sz = 0.05 + rnd.nextDouble() * 0.08;
               rgb = earthPalette[rnd.nextInt(earthPalette.length)];
               crystal = true; // tag as physical terrain debris
            } else {
               // Relativistic spaghettifying plasma filaments
               rad = 1.8 + rnd.nextDouble() * 2.8;
               ox = ang;
               oy = (rnd.nextDouble() - 0.5) * 1.55;
               oz = rad;
               vx = 0.65 + rnd.nextDouble() * 0.72;
               vy = 0.2 + rnd.nextDouble() * 0.6;
               vz = 1.7 + rnd.nextDouble() * 2.4;
               sx = 0.025 + rnd.nextDouble() * 0.035;
               sy = 0.025 + rnd.nextDouble() * 0.035;
               sz = 0.26 + rnd.nextDouble() * 0.34;
               rgb = i % 4 == 0 ? 0xFFFFFF : (i % 2 == 0 ? primaryRgb : accentRgb);
            }
         } else if (mode == KillEffectMode.PIANO) {
            rad = 0.20 + rnd.nextDouble() * 0.85;
            ox = Math.cos(ang) * rad;
            oz = Math.sin(ang) * rad;
            oy = 0.14 + rnd.nextDouble() * 0.68;
            if (i < 14) {
               // 14 fluttering white sheet music pages
               double spd = 1.6 + rnd.nextDouble() * 2.6;
               vx = Math.cos(ang) * spd;
               vz = Math.sin(ang) * spd;
               vy = 2.6 + rnd.nextDouble() * 2.8;
               sx = 0.095;
               sy = 0.005;
               sz = 0.125;
               rgb = 0xFAF6EB;
               crystal = true; // tag as sheet music page
            } else {
               double spd = 2.2 + rnd.nextDouble() * 3.8;
               vx = Math.cos(ang) * spd;
               vz = Math.sin(ang) * spd;
               vy = 1.8 + rnd.nextDouble() * 3.6;
               int kind = i % 4;
               if (kind == 0) { // White ivory key
                  sx = 0.030;
                  sy = 0.015;
                  sz = 0.125;
                  rgb = 0xF7F4EC;
               } else if (kind == 1) { // Black sharp key
                  sx = 0.021;
                  sy = 0.019;
                  sz = 0.082;
                  rgb = 0x15151A;
               } else if (kind == 2) { // Snapped brass harp string
                  sx = 0.012;
                  sy = 0.012;
                  sz = 0.22;
                  rgb = 0xDEC055;
               } else { // Lacquered mahogany & ebony splinters
                  sx = 0.065 + rnd.nextDouble() * 0.09;
                  sy = 0.025 + rnd.nextDouble() * 0.045;
                  sz = 0.06 + rnd.nextDouble() * 0.09;
                  rgb = (i % 8 == 3) ? 0x141418 : (i % 8 == 7 ? 0x3D2A1C : 0x261B16);
               }
            }
         } else if (mode == KillEffectMode.BURN) {
            rad = width * (0.18 + 0.72 * rnd.nextDouble());
            ox = Math.cos(ang) * rad;
            oz = Math.sin(ang) * rad;
            oy = 0.06 + rnd.nextDouble() * height * 0.70;
            int kind = i % 3;
            if (kind == 0) {
               // Terrain-bouncing glowing charred ember chunks
               double spd = 1.5 + rnd.nextDouble() * 2.8;
               vx = Math.cos(ang) * spd;
               vz = Math.sin(ang) * spd;
               vy = 1.8 + rnd.nextDouble() * 2.8;
               sx = 0.040 + rnd.nextDouble() * 0.055;
               sy = 0.032 + rnd.nextDouble() * 0.045;
               sz = 0.040 + rnd.nextDouble() * 0.055;
               rgb = burnPalette[rnd.nextInt(4)];
            } else if (kind == 1) {
               // Convection-spiraling sparks
               double spd = 0.9 + rnd.nextDouble() * 1.8;
               vx = Math.cos(ang) * spd;
               vz = Math.sin(ang) * spd;
               vy = 1.8 + rnd.nextDouble() * 2.6;
               sx = 0.028;
               sy = 0.055;
               sz = 0.028;
               rgb = burnPalette[rnd.nextInt(3)];
            } else {
               // Fluttering thin dark ash flakes rising in helical updraft
               double spd = 0.5 + rnd.nextDouble() * 1.2;
               vx = Math.cos(ang) * spd;
               vz = Math.sin(ang) * spd;
               vy = 0.9 + rnd.nextDouble() * 1.5;
               sx = 0.045 + rnd.nextDouble() * 0.04;
               sy = 0.007;
               sz = 0.035 + rnd.nextDouble() * 0.035;
               rgb = i % 6 == 2 ? 0xFF6B24 : 0x2A2422;
               crystal = true; // tag as ash flake
            }
         } else if (mode == KillEffectMode.METEOR) {
            rad = width * (0.15 + 0.65 * rnd.nextDouble());
            ox = Math.cos(ang) * rad;
            oz = Math.sin(ang) * rad;
            oy = 0.08 + rnd.nextDouble() * 0.55;
            double spd = 3.0 + rnd.nextDouble() * 5.6;
            vx = Math.cos(ang) * spd;
            vz = Math.sin(ang) * spd;
            vy = 2.6 + rnd.nextDouble() * 5.2;
            crystal = i % 3 == 0;
            sx = 0.055 + rnd.nextDouble() * 0.11;
            sy = 0.045 + rnd.nextDouble() * 0.095;
            sz = 0.055 + rnd.nextDouble() * 0.11;
            rgb = crystal ? meteorPalette[rnd.nextInt(3)] : meteorPalette[3 + rnd.nextInt(2)];
         } else if (mode == KillEffectMode.TORNADO) {
            ox = ang;
            oy = rnd.nextDouble() * 4.8;
            oz = 0.28 + (oy / 4.8) * 1.65;
            vx = 2.8 + rnd.nextDouble() * 4.2;
            vy = 0.75 + rnd.nextDouble() * 1.3;
            vz = 0.35 + rnd.nextDouble() * 0.55;
            crystal = i % 3 == 0;
            sx = crystal ? 0.025 : 0.05 + rnd.nextDouble() * 0.075;
            sy = crystal ? 0.015 : 0.04 + rnd.nextDouble() * 0.065;
            sz = crystal ? 0.30 + rnd.nextDouble() * 0.34 : 0.05 + rnd.nextDouble() * 0.075;
            rgb = crystal ? KillMeshHelper.mixRgb(primaryRgb, 0xFFFFFF, 0.55) : earthPalette[rnd.nextInt(earthPalette.length)];
         } else if (mode == KillEffectMode.SAKURA) {
            rad = width * (0.18 + 1.05 * rnd.nextDouble());
            ox = Math.cos(ang) * rad;
            oz = Math.sin(ang) * rad;
            oy = 0.15 + rnd.nextDouble() * height * 1.55;
            double spd = 0.70 + rnd.nextDouble() * 1.75;
            vx = Math.cos(ang) * spd + 0.38;
            vz = Math.sin(ang) * spd - 0.28;
            vy = 0.65 + rnd.nextDouble() * 1.55;
            sx = 0.048 + rnd.nextDouble() * 0.044;
            sy = 0.005;
            sz = 0.070 + rnd.nextDouble() * 0.058;
            rgb = sakuraPalette[rnd.nextInt(sakuraPalette.length)];
            crystal = true;
         } else if (mode == KillEffectMode.SLASH) {
            rad = width * (0.10 + 0.48 * rnd.nextDouble());
            ox = Math.cos(ang) * rad;
            oz = Math.sin(ang) * rad;
            oy = 0.25 + rnd.nextDouble() * height * 0.85;
            double spd = 3.2 + rnd.nextDouble() * 5.8;
            vx = Math.cos(ang) * spd;
            vz = Math.sin(ang) * spd;
            vy = 1.6 + rnd.nextDouble() * 3.8;
            crystal = i % 2 == 0;
            sx = crystal ? 0.018 : 0.032;
            sy = crystal ? 0.018 : 0.032;
            sz = crystal ? 0.26 : 0.065;
            rgb = i % 4 == 0 ? 0xFFFFFF : (i % 2 == 0 ? primaryRgb : accentRgb);
         } else if (mode == KillEffectMode.SHATTER) {
            rad = width * (0.12 + 0.58 * rnd.nextDouble());
            ox = Math.cos(ang) * rad;
            oz = Math.sin(ang) * rad;
            oy = 0.08 + rnd.nextDouble() * height * 1.08;
            double spd = 2.4 + rnd.nextDouble() * 4.8;
            vx = Math.cos(ang) * spd;
            vz = Math.sin(ang) * spd;
            vy = 1.3 + (oy / height) * 2.8 + rnd.nextDouble() * 2.5;
            crystal = i % 2 == 0;
            sx = 0.055 + rnd.nextDouble() * 0.11;
            sy = crystal ? 0.10 + rnd.nextDouble() * 0.15 : 0.016;
            sz = 0.055 + rnd.nextDouble() * 0.11;
            rgb = glassPalette[rnd.nextInt(glassPalette.length)];
         } else if (mode == KillEffectMode.GRAVE) {
            rad = 0.12 + rnd.nextDouble() * 0.48;
            ox = Math.cos(ang) * rad;
            oz = Math.sin(ang) * rad;
            oy = 0.08 + rnd.nextDouble() * 0.25;
            crystal = i >= 36;
            double spd = 1.6 + rnd.nextDouble() * (crystal ? 3.2 : 2.5);
            vx = Math.cos(ang) * spd;
            vz = Math.sin(ang) * spd;
            vy = 1.8 + rnd.nextDouble() * 3.4;
            sx = crystal ? 0.028 : 0.045 + rnd.nextDouble() * 0.06;
            sy = crystal ? 0.048 : 0.038 + rnd.nextDouble() * 0.05;
            sz = crystal ? 0.028 : 0.045 + rnd.nextDouble() * 0.06;
            rgb = crystal ? (i % 2 == 0 ? 0xFFE699 : primaryRgb) : earthPalette[rnd.nextInt(earthPalette.length)];
         } else if (mode == KillEffectMode.TRAIN) {
            ox = (rnd.nextDouble() - 0.5) * 0.35;
            oy = 0.12 + rnd.nextDouble() * 0.65;
            oz = (rnd.nextDouble() - 0.5) * 0.35;
            double spd = 2.8 + rnd.nextDouble() * 5.8;
            vx = Math.cos(ang) * spd;
            vz = Math.sin(ang) * spd;
            vy = 1.8 + rnd.nextDouble() * 4.4;
            sx = 0.032;
            sy = 0.048;
            sz = 0.032;
            rgb = i % 3 == 0 ? 0xFFF2B2 : (i % 3 == 1 ? 0xFF8C24 : 0xFF4514);
         } else if (mode == KillEffectMode.TOILET) {
            rad = rnd.nextDouble() * 0.18;
            ox = Math.cos(ang) * rad;
            oz = Math.sin(ang) * rad;
            oy = 0.04 + rnd.nextDouble() * 0.12;
            double spd = 1.1 + rnd.nextDouble() * 2.4;
            vx = Math.cos(ang) * spd;
            vz = Math.sin(ang) * spd;
            vy = 2.8 + rnd.nextDouble() * 3.2;
            boolean foam = i % 3 == 0;
            sx = foam ? 0.048 + rnd.nextDouble() * 0.035 : 0.032 + rnd.nextDouble() * 0.025;
            sy = sx;
            sz = sx;
            rgb = foam ? 0xF0F9FF : (i % 2 == 0 ? 0x38BDF8 : 0x0EA5E9);
         } else {
            // LIGHTNING: charred rock clods (even) + crackling plasma spark streaks (odd)
            rad = width * (0.14 + 0.56 * rnd.nextDouble());
            ox = Math.cos(ang) * rad;
            oz = Math.sin(ang) * rad;
            oy = 0.08 + rnd.nextDouble() * height * 0.65;
            double spd = 2.4 + rnd.nextDouble() * 4.8;
            vx = Math.cos(ang) * spd;
            vz = Math.sin(ang) * spd;
            vy = 2.0 + rnd.nextDouble() * 4.2;
            crystal = i % 2 == 1; // odd = plasma spark streak
            if (crystal) {
               sx = 0.035;
               sy = 0.035;
               sz = 0.035;
               rgb = i % 4 == 1 ? 0xFFFFFF : primaryRgb;
            } else {
               sx = 0.045 + rnd.nextDouble() * 0.075;
               sy = 0.035 + rnd.nextDouble() * 0.060;
               sz = 0.045 + rnd.nextDouble() * 0.075;
               rgb = lightningPalette[rnd.nextInt(3)];
            }
         }

         list.add(new TerrainShard(
            ox, oy, oz, vx, vy, vz, sx, sy, sz,
            rnd.nextDouble() * TAU, rnd.nextDouble() * TAU, rnd.nextDouble() * TAU,
            (rnd.nextDouble() - 0.5) * 14.0,
            (rnd.nextDouble() - 0.5) * 14.0,
            (rnd.nextDouble() - 0.5) * 14.0,
            rgb, rnd.nextDouble(), crystal
         ));
      }
      return List.copyOf(list);
   }

   private static List<TerrainShard> buildStarShards(float height, int starRgb, Random rnd) {
      List<TerrainShard> list = new ArrayList<>(24);
      for (int i = 0; i < 24; i++) {
         double ang = TAU * i / 24.0 + rnd.nextDouble() * 0.25;
         double elev = (rnd.nextDouble() - 0.25) * 1.1;
         double spd = 1.8 + rnd.nextDouble() * 2.6;
         list.add(new TerrainShard(
            0.0, height * 0.55, 0.0,
            Math.cos(ang) * Math.cos(elev) * spd,
            Math.sin(elev) * spd + 1.0,
            Math.sin(ang) * Math.cos(elev) * spd,
            0.06, 0.06, 0.06,
            rnd.nextDouble() * TAU, rnd.nextDouble() * TAU, rnd.nextDouble() * TAU,
            6.0, 8.0, 5.0,
            i % 3 == 0 ? 0xFFFFFF : starRgb,
            rnd.nextDouble(), false
         ));
      }
      return List.copyOf(list);
   }

   void submit(EffectRenderContext ctx, Vec3 camPos, long nowNanos) {
      long elapsed = nowNanos - this.startedAtNanos;
      if (elapsed < 0L || elapsed >= this.mode.durationNanos) {
         return;
      }
      double t = (double) elapsed / this.mode.durationNanos;
      double sec = elapsed * 1.0E-9;
      double ox = this.origin.x - camPos.x;
      double oy = this.origin.y + this.feetOffset - camPos.y;
      double oz = this.origin.z - camPos.z;

      if (this.starBurst && !this.starShards.isEmpty() && sec < 1.1) {
         this.renderStarBurst(ctx, ox, oy, oz, sec);
      }

      double floor = oy - feetOffset;
      if (mode == KillEffectMode.BUS) {
         Van.draw(ctx,ox,floor,oz,yaw,sec,skyAmbient,primaryRgb);
         return;
      }
      double durationSec = this.mode.durationNanos * 1.0E-9;
      if (ExtraKillVisual.render(mode, ctx, ox, floor, oz, t, sec, this.primaryRgb, this.primaryShards)) {
         return;
      }
      if (mode == KillEffectMode.GRAVE) {
         GraveScene.render(ctx, ox, floor, oz, this.viewYaw, t, sec, durationSec, this.primaryRgb, this.skyAmbient, this.terrain, this.primaryShards);
         return;
      }
      if (mode == KillEffectMode.TRAIN) {
         TrainScene.render(ctx, ox, floor, oz, this.viewYaw, t, sec, durationSec, this.skyAmbient, this.terrain, this.primaryShards);
         return;
      }
      if (mode == KillEffectMode.TOILET) {
         ToiletScene.render(ctx, ox, floor, oz, this.viewYaw + Math.PI * 0.5, t, sec, durationSec, this.skyAmbient, this.terrain, this.primaryShards);
         return;
      }
      airMotion(ctx,ox,oy,oz,t,sec);
      switch (this.mode) {
         case FREEZE -> this.renderFreeze(ctx, ox, oy, oz, t, sec);
         case BALLOON -> this.renderBalloon(ctx, ox, oy, oz, t, sec);
         case SINGULARITY -> this.renderSingularity(ctx, ox, oy, oz, t, sec);
         case PIANO -> this.renderPiano(ctx, ox, oy, oz, t, sec);
         case LIGHTNING -> this.renderLightningDebris(ctx, ox, oy, oz, t, sec);

         case BURN -> this.renderBurn(ctx, ox, oy, oz, t, sec);
         case METEOR -> this.renderMeteor(ctx, ox, oy, oz, t, sec);
         case TORNADO -> this.renderTornado(ctx, ox, oy, oz, t, sec);
         case SAKURA -> this.renderSakura(ctx, ox, floor, oz, t, sec);
         case SLASH -> this.renderSlash(ctx, ox, oy, oz, t, sec);
         case SHATTER -> this.renderShatter(ctx, ox, oy, oz, t, sec);
         default -> {
         }
      }
   }

   private static final Identifier WISP = Identifier.fromNamespaceAndPath("nevervisuals","textures/effect/wisp.png");

   // Follow the impact times of the individual meshes. Phase offsets are stable across frames.
   private void airMotion(EffectRenderContext ctx,double x,double y,double z,double t,double seconds) {
      double start=switch(mode) {
         case FREEZE,METEOR -> .38;
         case PIANO -> .28;
         case SHATTER -> .22;
         case SINGULARITY -> .74;
         case SLASH -> .34;
         default -> 0;
      };
      double dt=seconds-start*mode.durationNanos*1e-9;
      Ritual.impact(ctx,x,y-feetOffset,z,dt,primaryRgb,mode);
      if (mode==KillEffectMode.BALLOON || mode==KillEffectMode.SHAHED || mode==KillEffectMode.SAKURA) return;
      if (mode==KillEffectMode.SINGULARITY && dt<0) {
         ctx.submitEmissiveTexture(WISP,(pose,vc)->{
            for(int i=0;i<26;i++) {
               double phase=i*.61803399+seconds*.56;
               double u=phase-Math.floor(phase);
               double a=i*2.4+seconds*2.1+u*u*5;
               double radius=2.8-2.2*u;
               double size=.14+.21*u;
               KillMeshHelper.emitBillboard(pose,vc,x+radius*Math.cos(a),y+height*.65+radius*.29*Math.sin(a),
                  z+radius*Math.sin(a),size*1.6,size*.46,a,KillMeshHelper.mixRgb(primaryRgb,0xFFF4D0,u*u),
                  .65*Math.sin(Math.PI*u)*smooth(0,.09,t)*(1-smooth(.67,.74,t)));
            }
         });
         return;
      }
      if(dt<0) return;
      boolean fire=mode==KillEffectMode.BURN, wind=mode==KillEffectMode.TORNADO;
      boolean continuous=fire || wind;
      boolean ice=mode==KillEffectMode.FREEZE || mode==KillEffectMode.SHATTER;
      double lifetime=wind?2.1:fire?1.85:ice?1.25:mode==KillEffectMode.SLASH?.55:1.6;
      if(!continuous && dt>lifetime+.15) return;
      int count=wind?42:continuous?26:18;
      ctx.submitTexture(WISP,(pose,vc)->{
         for(int i=0;i<count;i++) {
            double phase=(i*.618033989)%1, seed=i*2.39996+yaw;
            double u=continuous ? (phase+seconds/lifetime)%1 : (dt-.15*phase)/lifetime;
            if(u<=0 || u>=1) continue;
            double fade=smooth(0,.13,u)*(1-smooth(.38,1,u))*(1-smooth(.76,1,t));
            if(continuous) fade*=smooth(0,.1,t);
            double a=seed, r, dy, size;
            int tint;
            if(wind) {
               dy=.12+5.3*u;
               r=.46+1.75*u*u+.33*phase;
               a+=12*u-4*u*u+seconds*1.1;
               size=.53+.85*u;
               tint=KillMeshHelper.mixRgb(0x796554,0xB8C9D2,smooth(0,.42,u));
            } else if(fire) {
               dy=.8+3.4*u;
               r=.15+phase*.41+.21*u;
               a+=u*3;
               size=.34+.84*u;
               tint=KillMeshHelper.mixRgb(0xFFAB57,0x383739,smooth(.05,.55,u));
            } else {
               double impulse=mode==KillEffectMode.METEOR?3.5:mode==KillEffectMode.SLASH?1.3:2.15;
               r=.12+impulse*(.52+.48*phase)*(1-Math.exp(-4*u));
               dy=.08+u*(.42+phase*.53);
               if(mode==KillEffectMode.SLASH || mode==KillEffectMode.SHATTER) dy+=height*.42;
               size=.21+u*(.83+phase*.47);
               tint=ice?0xD6EEFF:mode==KillEffectMode.PIANO?0xB59F83:mode==KillEffectMode.LIGHTNING?0x848894:
                  mode==KillEffectMode.SINGULARITY?primaryRgb:mode==KillEffectMode.SLASH?0xD9D1CC:KillMeshHelper.mixRgb(0xEE8D4D,0x514641,smooth(0,.4,u));
            }
            double drift=(fire?.65:wind?0:.19)*u*u;
            KillMeshHelper.emitBillboard(pose,vc,x+r*Math.cos(a)+drift,y+dy,z+r*Math.sin(a),size,size*(continuous?1:.68),
               seed+u*(i%2==0?1:-1),tint,fade*(wind?.45:.52)*skyAmbient);
         }
      });
   }

   // Two curved halves meet at the midrib. Each petal rotates around its own long axis.
   private static void petal(Matrix4f mat,VertexConsumer vc,SimPose p,TerrainShard s,double rx,double ry,double rz,double alpha) {
      var rotation=new org.joml.Quaternionf().rotationYXZ((float)ry,(float)rx,(float)rz);
      org.joml.Vector3f side=rotation.transform(new org.joml.Vector3f((float)s.sx(),0,0));
      org.joml.Vector3f rib=rotation.transform(new org.joml.Vector3f(0,0,(float)s.sz()));
      org.joml.Vector3f up=rotation.transform(new org.joml.Vector3f(0,1,0));
      double light=.66+.34*Math.abs(up.y);
      for(int half=-1;half<=1;half+=2) {
         for(int j=0;j<4;j++) {
            double along=j==0?-1:j==3?.87:0;
            double across=j==1?half:j==2?half*.42:0;
            double fold=j==1?.019:j==2?.012:0;
            int color=KillMeshHelper.mixRgb(s.rgb(),j==0?0xBB5071:0xFFF5FA,j==0?.41:.23);
            KillMeshHelper.vtx(mat,vc,p.x()+side.x*across+rib.x*along+up.x*fold,
               p.y()+side.y*across+rib.y*along+up.y*fold,p.z()+side.z*across+rib.z*along+up.z*fold,argb(color,alpha*light));
         }
      }
   }

   private void renderStarBurst(EffectRenderContext ctx, double ox, double oy, double oz, double sec) {
      double fade = 1.0 - smooth(0.45, 1.05, sec);
      if (fade <= 0.01) {
         return;
      }
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         for (TerrainShard s : this.starShards) {
            double x = ox + s.ox() + s.vx() * sec * 0.72;
            double y = oy + s.oy() + s.vy() * sec * 0.72 - 3.6 * sec * sec;
            double z = oz + s.oz() + s.vz() * sec * 0.72;
            double r = 0.08 * fade;
            KillMeshHelper.emitDiamond(mat, vc, x, y, z, r, r * 1.4, argb(s.rgb(), fade * 0.9));
         }
      });
   }

   // =========================================================================
   // 1. FREEZE (Intact: Realistic Glacial Crystal Monolith + Frost Decal + 80 Ice Crystals)
   // =========================================================================
   private void renderFreeze(EffectRenderContext ctx, double ox, double oy, double oz, double t, double sec) {
      final double shatterT = 0.38;
      double groundFade = t < shatterT ? smooth(0.0, 0.25, t / shatterT) : 1.0 - smooth(0.70, 1.0, (t - shatterT) / (1.0 - shatterT));
      if (groundFade > 0.01) {
         double frostRadius = (t < shatterT ? 0.65 + 1.55 * smooth(0.0, 0.65, t / shatterT) : 2.20);
         ctx.submitTexture(KillEffectTextures.FROST_GROUND, (pose, vc) ->
            KillMeshHelper.emitGroundDecal(pose, vc, ox, oy + 0.018, oz, frostRadius, this.yaw, 0xE8F8FF, groundFade * 0.90)
         );
      }

      if (t < shatterT) {
         double p = t / shatterT;
         double encaseGrow = easeOutBack(Math.min(1.0, p / 0.45));
         double shake = t > 0.20 ? Math.sin(sec * 95.0) * 0.020 * ((t - 0.20) / (shatterT - 0.20)) : 0.0;
         double iceH = this.height * (0.28 + 0.85 * Math.min(1.05, encaseGrow));
         double iceW = this.width * 0.72 * (0.80 + 0.24 * Math.min(1.05, encaseGrow));

         double cx = ox + shake;
         double cz = oz - shake * 0.6;
         double cy = oy + iceH * 0.48;

         ctx.submitTranslucentQuads((pose, vc) -> {
            Matrix4f mat = pose.pose();
            EffectModels.ice(mat,vc,new Vec3(cx,oy,cz),yaw,iceW,iceH,Math.min(1,p*2.5),primaryRgb);
            for (int k = 0; k < 10; k++) {
               double delay = (k % 5) * 0.07;
               double spireGrow = smooth(delay, delay + 0.36, p);
               if (spireGrow <= 0.01) {
                  continue;
               }
               double ka = k * (TAU / 10.0) + this.yaw + 0.22;
               double kr = iceW * (0.95 + (k % 2) * 0.26);
               double rad = 0.085 + (k % 3) * 0.025;
               double sh = this.height * (0.24 + (k % 3) * 0.11) * spireGrow;
               KillMeshHelper.emitHexCrystal(
                  mat, vc,
                  cx + Math.cos(ka) * kr, oy + sh * 0.48, cz + Math.sin(ka) * kr,
                  rad, sh * 0.48, sh * 0.55,
                  0.32 * Math.sin(ka), ka, -0.32 * Math.cos(ka),
                  0x8AD6FA, 0xFFFFFF, 0.72 * spireGrow, 28.0, 0.50, this.skyAmbient
               );
            }
         });

         // Volumetric cold-air sinking frost mist around crystal monolith
         ctx.submitTexture(WISP, (pose, vc) -> {
            for (int i = 0; i < 10; i++) {
               double a = TAU * i / 10.0 + sec * 0.6;
               double r = iceW * 1.15 + 0.35 * ((i % 3) * 0.4 + sec * 0.35);
               double my = oy + 0.14 + (1.0 - ((sec * 0.55 + i * 0.13) % 1.0)) * 0.55;
               double sz = 0.36 + (i % 3) * 0.14;
               KillMeshHelper.emitBillboard(pose, vc, ox + Math.cos(a) * r, my, oz + Math.sin(a) * r, sz, sz * 0.65, a, 0xD8F2FF, 0.34 * Math.min(1.0, p * 2.2));
            }
         });

         // Internal glowing frost core, fracture spiderweb cracks & sinking sub-zero vapor mist
         ctx.submitEnergyQuads((pose, vc) -> {
            Matrix4f mat = pose.pose();
            for (int i = 0; i < 28; i++) {
               double ang = i * (TAU / 28.0) + sec * (1.7 + (i % 3) * 0.5);
               double h = ((i * 0.27 + sec * 0.62) % 1.0) * this.height * 1.08;
               double r = iceW * (1.12 + 0.45 * Math.sin(i * 2.3 + sec * 3.0));
               double sx = ox + Math.cos(ang) * r;
               double sz = oz + Math.sin(ang) * r;
               double sy = oy + h;
               double sp = 0.04 * (0.7 + 0.3 * Math.sin(sec * 12.0 + i));
               KillMeshHelper.emitDiamond(mat, vc, sx, sy, sz, sp, sp * 1.35, argb(i % 2 == 0 ? 0xFFFFFF : 0xA8ECFF, 0.85 * Math.min(1.0, p * 2.2)));
            }
            if (t > 0.18) {
               double crackFrac = smooth(0.18, shatterT, t);
               for (int c = 0; c < 14; c++) {
                  double ca = c * (TAU / 14.0) + this.yaw;
                  double x0 = ox + Math.cos(ca) * iceW * 1.08;
                  double z0 = oz + Math.sin(ca) * iceW * 1.08;
                  double y0 = oy + this.height * (0.14 + (c % 5) * 0.18);
                  double ca2 = ca + (c % 2 == 0 ? 0.42 : -0.38) * crackFrac;
                  double x1 = ox + Math.cos(ca2) * iceW * 1.12;
                  double z1 = oz + Math.sin(ca2) * iceW * 1.12;
                  double y1 = y0 + (c % 2 == 0 ? 0.42 : -0.32) * crackFrac;
                  KillMeshHelper.emitBeam(mat, vc, x0, y0, z0, x1, y1, z1, 0.025, argb(0xFFFFFF, 0.94 * crackFrac));
               }
            }
         });
         return;
      }

      // Shatter burst!
      double dtAfter = sec - shatterT * (this.mode.durationNanos * 1.0E-9);
      double shatterNorm = (t - shatterT) / (1.0 - shatterT);
      double fade = 1.0 - smooth(0.70, 1.0, shatterNorm);
      if (fade <= 0.01) {
         return;
      }

      if (shatterNorm < 0.34) {
         double p = shatterNorm / 0.34;
         double blastAlpha = (1.0 - p) * 0.90;
         double rad = 0.45 + Math.pow(p, 0.65) * 3.1;
         ctx.submitEmissiveTexture(KillEffectTextures.SHOCKWAVE_RING, (pose, vc) ->
            KillMeshHelper.emitGroundDecal(pose, vc, ox, oy + 0.05, oz, rad, dtAfter * 1.2, 0xB8F0FF, blastAlpha)
         );
         ctx.submitEnergyQuads((pose, vc) ->
            KillMeshHelper.emitShadedSphere(pose.pose(), vc, ox, oy + this.height * 0.48, oz, 0.28 + p * 0.95, 8, 12, 0xE6F8FF, blastAlpha * 0.72, false, 1.0, 0.0, 1.0)
         );
      }

      // 80 terrain-colliding faceted 3D ice crystals & glacial slabs with crisp specular glints
      ctx.submitQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         for (TerrainShard s : this.primaryShards) {
            SimPose sp = KillMeshHelper.simulateAt(s, dtAfter, ox, oy, oz, this.terrain, 15.0, 0.36, 0.74);
            double sc = 0.42 + 0.58 * fade;
            if (s.crystal()) {
               KillMeshHelper.emitHexCrystal(
                  mat, vc, sp.x(), sp.y(), sp.z(),
                  s.sx() * sc * 0.8, s.sy() * sc * 0.55, s.sy() * sc * 0.55,
                  sp.rx(), sp.ry(), sp.rz(),
                  s.rgb(), 0xFFFFFF, fade, 28.0, 0.52, this.skyAmbient
               );
            } else {
               KillMeshHelper.emitShadedBox(
                  mat, vc, sp.x(), sp.y(), sp.z(),
                  s.sx() * sc, s.sy() * sc, s.sz() * sc,
                  sp.rx(), sp.ry(), sp.rz(),
                  s.rgb(), fade, 26.0, 0.48, 0.25, this.skyAmbient
               );
            }
         }
      });
   }

   // =========================================================================
   // 2. BALLOON (Teardrop Latex Physics + Phong Specular + Neck Knot + Wave String + Terrain Confetti/Latex Shreds)
   // =========================================================================
   private void renderBalloon(EffectRenderContext ctx, double ox, double oy, double oz, double t, double sec) {
      final double popT = 0.64;
      if (t < popT) {
         double u = t / popT;
         double inflate = easeOutBack(Math.min(1.0, t / 0.14));
         double overinflate = u > 0.84 ? 1.0 + 0.09 * smooth(0.84, 1.0, u) : 1.0;
         double tremor = u > 0.86 ? Math.sin(sec * 95.0) * 0.018 * smooth(0.86, 1.0, u) : 0.0;
         double stretchY = (1.0 + 0.06 * Math.sin(sec * 6.5) * (1.0 - u * 0.5)) * overinflate;
         double rXZ = 0.56 * inflate * overinflate / Math.sqrt(stretchY);
         double rY = 0.61 * inflate * stretchY;

         double rise = (u * u * 0.68 + u * 0.32) * 6.0;
         double swayX = Math.sin(sec * 3.2 + this.yaw) * 0.28 * u + tremor;
         double swayZ = Math.cos(sec * 2.6 - this.yaw) * 0.22 * u - tremor * 0.6;
         double bx = ox + swayX;
         double by = oy + 0.72 + rise;
         double bz = oz + swayZ;
         double rotY = this.yaw + Math.sin(sec * 1.7) * 0.28;

         if (this.victimSkin != null) {
            ctx.submitTexture(this.victimSkin, (pose, vc) ->
               emitTeardropSkinBalloon(pose, vc, bx, by, bz, rXZ, rY, rotY)
            );
         } else {
            ctx.submitQuads((pose, vc) ->
               emitTeardropColoredBalloon(pose.pose(), vc, bx, by, bz, rXZ, rY, this.primaryRgb, this.skyAmbient)
            );
         }

         // Sculpted tied latex neck, flared rubber lip & 14-segment wave-propagating silk ribbon string
         ctx.submitQuads((pose, vc) -> {
            Matrix4f mat = pose.pose();
            double neckTopY = by - rY * 0.96;
            double knotY = neckTopY - 0.055 * inflate;
            EffectModels.bow(mat,vc,new Vec3(bx,knotY,bz),rotY,inflate,sec,primaryRgb);
            KillMeshHelper.emitTube(mat, vc, new Vec3(bx, neckTopY + 0.02, bz), new Vec3(bx, knotY, bz), 0.048 * inflate, 0.022 * inflate, 8, 0xD2A064, 1.0, true, this.skyAmbient);
            KillMeshHelper.emitTube(mat, vc, new Vec3(bx, knotY, bz), new Vec3(bx, knotY - 0.045 * inflate, bz), 0.026 * inflate, 0.056 * inflate, 8, 0xC89356, 1.0, true, this.skyAmbient);

            int segs = 14;
            double len = Math.min(1.65 * inflate, Math.max(0,knotY-oy-.05));
            double prevX = bx;
            double prevY = knotY - 0.03;
            double prevZ = bz;
            for (int i = 1; i <= segs; i++) {
               double f = i / (double) segs;
               double lag = f * 2.8;
               double nx = bx + Math.sin(sec * 3.8 - lag + 0.4) * 0.14 * f - swayX * 0.18 * f;
               double ny = (knotY - 0.03) - len * f;
               double nz = bz + Math.cos(sec * 3.1 - lag) * 0.11 * f - swayZ * 0.18 * f;
               KillMeshHelper.emitTube(mat, vc, new Vec3(prevX, prevY, prevZ), new Vec3(nx, ny, nz), 0.008, 0.007, 4, 0xECECEC, 0.95, true, this.skyAmbient);
               prevX = nx;
               prevY = ny;
               prevZ = nz;
            }
         });
         return;
      }

      double dtPop = sec - popT * (this.mode.durationNanos * 1.0E-9);
      double popNorm = (t - popT) / (1.0 - popT);
      double fade = 1.0 - smooth(0.58, 1.0, popNorm);
      if (fade <= 0.01) {
         return;
      }
      double popY = oy + 0.72 + 6.0;
      double popX = ox + Math.sin(sec * 3.2 + this.yaw) * 0.28;
      double popZ = oz + Math.cos(sec * 2.6 - this.yaw) * 0.22;

      // Pressurized air-burst condensation cloud + crisp pop ring
      if (popNorm < 0.26) {
         double p = popNorm / 0.26;
         double ringFade = 1.0 - p;
         double rad = 0.35 + Math.pow(p, 0.55) * 1.85;
         ctx.submitTranslucentQuads((pose, vc) ->
            KillMeshHelper.emitShadedSphere(pose.pose(), vc, popX, popY, popZ, 0.52 + p * 0.90, 8, 12, 0xF5FAFF, ringFade * 0.42, true, 6.0, 0.05, this.skyAmbient)
         );
         ctx.submitEnergyQuads((pose, vc) ->
            KillMeshHelper.emitFlatRing(pose.pose(), vc, popX, popY, popZ, rad * 0.62, rad, 24, 0xFFF2C8, ringFade * 0.85, 0.0)
         );
      }

      // 64 terrain-colliding shreds: curled latex rubber strips + fluttering metallic confetti
      ctx.submitQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         for (int i = 0; i < this.primaryShards.size(); i++) {
            TerrainShard s = this.primaryShards.get(i);
            boolean latexShred = s.crystal();
            double gravity = latexShred ? 10.5 : 3.2;
            double dragRate = latexShred ? 1.8 : 4.2;
            double drag = 1.0 - Math.exp(-dtPop * dragRate);
            double x = popX + s.ox() + s.vx() * (drag / dragRate);
            double z = popZ + s.oz() + s.vz() * (drag / dragRate);
            double y = popY + s.oy() + s.vy() * (drag / dragRate) - 0.5 * gravity * dtPop * dtPop;
            if (!latexShred) {
               // Aerodynamic horizontal flutter for paper/foil confetti
               double flutter = Math.sin(dtPop * 7.5 + s.phase() * TAU) * 0.16 * Math.min(1.0, dtPop * 2.5);
               x += Math.cos(s.phase() * TAU) * flutter;
               z += Math.sin(s.phase() * TAU) * flutter;
            }
            double floor = this.terrain != null ? this.terrain.floor(x - ox, z - oz, (y - oy) + 0.3, (y - oy) - 0.3) : Double.NEGATIVE_INFINITY;
            double absFloor = floor == Double.NEGATIVE_INFINITY ? oy : oy + floor;
            boolean landed = y <= absFloor + 0.02;
            if (landed) {
               y = absFloor + 0.02;
            }
            double spinScale = landed ? 0.1 : (latexShred ? 1.3 : 0.85);
            double sc = 0.55 + 0.45 * fade;
            KillMeshHelper.emitShadedBox(
               mat, vc, x, y, z,
               s.sx() * sc, s.sy() * sc, s.sz() * sc,
               landed ? 0.0 : s.rx0() + s.vrx() * dtPop * spinScale,
               s.ry0() + s.vry() * dtPop * spinScale,
               landed ? 0.0 : s.rz0() + s.vrz() * dtPop * spinScale,
               s.rgb(), fade, latexShred ? 14.0 : 32.0, latexShred ? 0.25 : 0.65, 0.15, this.skyAmbient
            );
         }
      });
   }

   // =========================================================================
   // 3. SINGULARITY (Gargantua Black Hole + Einstein Lensing Arches + Relativistic Jets + Debris)
   // =========================================================================
   private void renderSingularity(EffectRenderContext ctx, double ox, double oy, double oz, double t, double sec) {
      final double collapseT = 0.74;
      double cy = oy + this.height * 0.65;

      if (t < collapseT) {
         double u = t / collapseT;
         double open = easeOutBack(Math.min(1.0, u / 0.20));
         double pinch = u > 0.90 ? 1.0 - smooth(0.90, 1.0, u) * 0.82 : 1.0;
         double radius = 0.72 * open * pinch;

         // High-res pitch-black event horizon sphere
         ctx.submitQuads((pose, vc) ->
            KillMeshHelper.emitShadedSphere(pose.pose(), vc, ox, cy, oz, radius, 16, 28, 0x020105, 1.0, false, 1.0, 0.0, 1.0)
         );

         // Camera-facing Einstein lensing halo + subtle gravitational lensing distortion sphere
         Vec3 toEye = new Vec3(-ox, -cy, -oz);
         double eyeDist = Math.max(0.1, toEye.length());
         double camYaw = Math.atan2(toEye.x / eyeDist, toEye.z / eyeDist);
         double camPitch = Math.asin(Math.clamp(toEye.y / eyeDist, -0.99, 0.99));

         double diskFade = open * Math.min(1.0, pinch * 1.2);
         ctx.submitTranslucentQuads((pose, vc) ->
            KillMeshHelper.emitFresnelDome(pose.pose(), vc, ox, cy, oz, radius * 1.26, 10, 18, this.primaryRgb, diskFade * 0.26)
         );
         if (diskFade > 0.01) {
            ctx.submitEmissiveTexture(KillEffectTextures.ACCRETION_DISK, (pose, vc) -> {
               KillMeshHelper.emitTiltedTexturedDisk(pose, vc, ox, cy, oz, radius * 2.1, sec * 4.8, 0.34, 0.20, 0xEEF6FF, diskFade * 0.95);
               KillMeshHelper.emitTiltedTexturedDisk(pose, vc, ox, cy, oz, radius * 3.4, sec * 2.5, 0.34, 0.20, this.primaryRgb, diskFade * 0.90);
               KillMeshHelper.emitTiltedTexturedDisk(pose, vc, ox, cy, oz, radius * 4.5, sec * 1.2, 0.34, 0.20, this.accentRgb, diskFade * 0.58);
               // Camera-facing Gargantua warped gravitational lensing halo
               KillMeshHelper.emitBillboard(pose, vc, ox, cy, oz, radius * 1.56, radius * 1.78, sec * 1.3, 0xF5DEFF, diskFade * 0.90);
            });
         }

         // Live spaghettified plasma tether pulling from the fleeing victim into the event horizon!
         if (t >= 0.32 && t < 0.72) {
            Vec3 vOff = EntityVisual.singularityVictimOffset(t, this.viewYaw, this.height);
            double vx = ox + vOff.x;
            double vy = oy + vOff.y + this.height * 0.52;
            double vz = oz + vOff.z;
            double tetherAlpha = smooth(0.32, 0.42, t) * (1.0 - smooth(0.68, 0.72, t)) * diskFade;
            ctx.submitEnergyQuads((pose, vc) -> {
               Matrix4f mat = pose.pose();
               Vec3 corePt = new Vec3(ox, cy, oz);
               Vec3 victimPt = new Vec3(vx, vy, vz);
               int segs = 12;
               Vec3 prev = corePt;
               for (int k = 1; k <= segs; k++) {
                  double f = k / (double)segs;
                  Vec3 next = corePt.lerp(victimPt, f).add(
                     Math.sin(sec * 16.0 + f * 7.0) * 0.08 * Math.sin(f * Math.PI),
                     Math.cos(sec * 14.0 + f * 6.0) * 0.06 * Math.sin(f * Math.PI),
                     Math.sin(sec * 12.0 - f * 5.0) * 0.08 * Math.sin(f * Math.PI)
                  );
                  double w = 0.022 + 0.036 * (1.0 - f);
                  KillMeshHelper.emitBeam(mat, vc, prev.x, prev.y, prev.z, next.x, next.y, next.z, w, argb(KillMeshHelper.mixRgb(this.primaryRgb, 0xFFF2D6, 0.55 - 0.35 * f), tetherAlpha * 0.85));
                  prev = next;
               }
            });
         }

         // Razor-sharp Einstein photon ring, bent lensing arches, twin polar jets & magnetic coils + 95 shards
         ctx.submitEnergyQuads((pose, vc) -> {
            Matrix4f mat = pose.pose();
            EffectModels.disk(mat,vc,new Vec3(ox,cy,oz),radius,sec,diskFade,primaryRgb);
            // Camera-aligned photon ring hugging the black event horizon silhouette + upper/lower Gargantua bent arches
            KillMeshHelper.emitTiltedRing(mat, vc, ox, cy, oz, radius * 0.995, radius * 1.22, 42, 0xFFFFFF, 0.96 * diskFade, camYaw, Math.PI * 0.5 - camPitch, 0.0);
            KillMeshHelper.emitTiltedRing(mat, vc, ox, cy + radius * 0.34, oz, radius * 1.04, radius * 1.42, 36, KillMeshHelper.mixRgb(this.primaryRgb, 0xFFFFFF, 0.55), 0.72 * diskFade, camYaw, Math.PI * 0.42 - camPitch, 0.16);
            KillMeshHelper.emitTiltedRing(mat, vc, ox, cy - radius * 0.34, oz, radius * 1.04, radius * 1.38, 36, this.accentRgb, 0.65 * diskFade, camYaw, Math.PI * 0.58 - camPitch, -0.16);
            // Secondary orbital photon ring
            KillMeshHelper.emitTiltedRing(mat, vc, ox, cy, oz, radius * 0.99, radius * 1.48, 40, this.primaryRgb, 0.85 * diskFade, sec * 6.5, 0.34, 0.20);

            // Twin pulsing relativistic polar jets + helical magnetic coil
            double pulse = 0.85 + 0.15 * Math.sin(sec * 16.0);
            double jetLen = radius * 3.2 * Math.sin(Math.min(1.0, u * 1.35) * Math.PI * 0.5) * pulse;
            Vec3 core = new Vec3(ox, cy, oz);
            Vec3 jetTop = new Vec3(ox, cy + jetLen, oz);
            Vec3 jetBot = new Vec3(ox, cy - jetLen, oz);
            KillMeshHelper.emitTube(mat, vc, core, jetTop, radius * 0.10, 0.015, 8, 0xFFFFFF, diskFade * 0.90, false, 1.0);
            KillMeshHelper.emitTube(mat, vc, core, jetTop, radius * 0.26, 0.03, 8, this.primaryRgb, diskFade * 0.48, false, 1.0);
            KillMeshHelper.emitTube(mat, vc, core, jetBot, radius * 0.10, 0.015, 8, 0xFFFFFF, diskFade * 0.90, false, 1.0);
            KillMeshHelper.emitTube(mat, vc, core, jetBot, radius * 0.26, 0.03, 8, this.primaryRgb, diskFade * 0.48, false, 1.0);

            for (int sign = -1; sign <= 1; sign += 2) {
               int coilSegs = 16;
               for (int k = 0; k < coilSegs; k++) {
                  double f0 = k / (double) coilSegs;
                  double f1 = (k + 1) / (double) coilSegs;
                  double a0 = f0 * TAU * 2.2 - sec * 9.0;
                  double a1 = f1 * TAU * 2.2 - sec * 9.0;
                  double cr0 = radius * (0.36 - f0 * 0.28);
                  double cr1 = radius * (0.36 - f1 * 0.28);
                  KillMeshHelper.emitBeam(
                     mat, vc,
                     ox + Math.cos(a0) * cr0, cy + sign * (radius * 0.5 + f0 * jetLen * 0.85), oz + Math.sin(a0) * cr0,
                     ox + Math.cos(a1) * cr1, cy + sign * (radius * 0.5 + f1 * jetLen * 0.85), oz + Math.sin(a1) * cr1,
                     0.016, argb(this.primaryRgb, diskFade * 0.72 * (1.0 - f0))
                  );
               }
            }

            // Plasma filaments & ripped earth chunks spiraling inward
            for (TerrainShard s : this.primaryShards) {
               if (s.crystal()) {
                  continue;
               }
               double frac = (t * s.vx() + s.phase()) % 1.0;
               double r = s.oz() * (1.0 - frac * frac);
               if (r <= radius * 0.65) {
                  continue;
               }
               double ang = s.ox() + frac * TAU * (1.55 + (1.0 - r / Math.max(0.4, s.oz())) * 1.9);
               double h = s.oy() * (1.0 - frac);
               double x = ox + Math.cos(ang) * r;
               double y = cy + h;
               double z = oz + Math.sin(ang) * r;
               double tx = -Math.sin(ang) * 0.65 - Math.cos(ang) * 0.75;
               double tz = Math.cos(ang) * 0.65 - Math.sin(ang) * 0.75;
               double ty = -h * 0.8;
               double tLen = Math.sqrt(tx * tx + ty * ty + tz * tz);
               double streakLen = Math.min(0.55, 0.16 + 0.42 * frac);
               double a = Math.sin(frac * Math.PI) * 0.94 * diskFade;
               KillMeshHelper.emitBeam(
                  mat, vc, x, y, z,
                  x + (tx / tLen) * streakLen, y + (ty / tLen) * streakLen, z + (tz / tLen) * streakLen,
                  0.024, argb(s.rgb(), a)
               );
            }
         });

         // Ground dust/suction streaks dragged radially inward from 3.6m toward the singularity!
         ctx.submitTexture(WISP, (pose, vc) -> {
            for (int i = 0; i < 16; i++) {
               double frac = (sec * 0.75 + i / 16.0) % 1.0;
               double r = 3.6 * (1.0 - frac * frac);
               double a = i * (TAU / 16.0) + frac * 1.4 + sec * 0.8;
               double sz = 0.24 + 0.28 * (1.0 - frac);
               double alpha = Math.sin(frac * Math.PI) * 0.40 * diskFade;
               KillMeshHelper.emitBillboard(
                  pose, vc,
                  ox + Math.cos(a) * r, oy + 0.14 + frac * (this.height * 0.55), oz + Math.sin(a) * r,
                  sz * 1.35, sz * 0.65, a, KillMeshHelper.mixRgb(0x6B5A7A, 0xFFD9A6, frac * 0.55), alpha
               );
            }
         });

         // Ripped physical terrain chunks orbiting & spaghettifying into the event horizon
         ctx.submitQuads((pose, vc) -> {
            Matrix4f mat = pose.pose();
            for (TerrainShard s : this.primaryShards) {
               if (!s.crystal()) {
                  continue;
               }
               double frac = (t * s.vx() + s.phase()) % 1.0;
               double r = s.oz() * (1.0 - frac * frac);
               if (r <= radius * 0.75) {
                  continue;
               }
               double ang = s.ox() + frac * TAU * 1.45;
               double h = s.oy() * (1.0 - frac);
               double x = ox + Math.cos(ang) * r;
               double y = cy + h;
               double z = oz + Math.sin(ang) * r;
               double stretch = 1.0 + frac * 2.2;
               EffectModels.rock(
                  mat, vc, x, y, z,
                  s.sx() * (1.0 - frac * 0.45), s.sy() * (1.0 - frac * 0.45), s.sz() * stretch,
                  s.rx0() + sec * 3.0, ang + 0.4, s.rz0() + sec * 2.0,
                  s.rgb(), Math.sin(frac * Math.PI) * diskFade, this.skyAmbient,false
               );
            }
         });
         return;
      }

      // Hawking collapse implosion burst!
      double p = (t - collapseT) / (1.0 - collapseT);
      double fade = 1.0 - p;
      double shockR = 0.35 + Math.pow(p, 0.52) * 4.8;
      ctx.submitTexture(KillEffectTextures.SCORCHED_GROUND, (pose, vc) ->
         KillMeshHelper.emitGroundDecal(pose, vc, ox, oy + 0.018, oz, 2.3 * Math.min(1.0, p * 3.0), this.yaw, 0x2F293B, fade * 0.85)
      );
      ctx.submitTranslucentQuads((pose, vc) ->
         KillMeshHelper.emitFresnelDome(pose.pose(), vc, ox, oy + 0.02, oz, shockR * 0.82, 12, 22, this.primaryRgb, fade * 0.68)
      );
      ctx.submitEmissiveTexture(KillEffectTextures.SHOCKWAVE_RING, (pose, vc) -> {
         KillMeshHelper.emitTiltedTexturedDisk(pose, vc, ox, cy, oz, shockR, p * 2.4, 0.25, -0.15, 0xFFFFFF, fade * 0.96);
         KillMeshHelper.emitTiltedTexturedDisk(pose, vc, ox, cy, oz, shockR * 0.88, -p * 2.9, -0.22, 0.28, this.primaryRgb, fade * 0.88);
      });
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         if (p < 0.32) {
            KillMeshHelper.emitShadedSphere(mat, vc, ox, cy, oz, (0.32 - p) * 2.0, 10, 14, 0xFFFFFF, 1.0, false, 1.0, 0.0, 1.0);
         }
         for (int i = 0; i < 32; i++) {
            double a = TAU * i / 32.0;
            double el = ((i % 5) - 2) * 0.24;
            double r0 = 0.2 + p * 2.5;
            double r1 = r0 + 0.72 * fade;
            double ce = Math.cos(el);
            double se = Math.sin(el);
            KillMeshHelper.emitBeam(
               mat, vc,
               ox + Math.cos(a) * ce * r0, cy + se * r0, oz + Math.sin(a) * ce * r0,
               ox + Math.cos(a) * ce * r1, cy + se * r1, oz + Math.sin(a) * ce * r1,
               0.026 * fade, argb(i % 2 == 0 ? 0xFFFFFF : this.primaryRgb, fade)
            );
         }
      });
   }

   // =========================================================================
   // 4. PIANO (Concert Grand Piano + Sheet Music + 3-Pedal Lyre + Dust Plumes + 80 Terrain Splinters)
   // =========================================================================
   private void renderPiano(EffectRenderContext ctx, double ox, double oy, double oz, double t, double sec) {
      final double impactT = 0.28;
      double fade = 1.0 - smooth(0.76, 1.0, t);
      if (fade <= 0.01) {
         return;
      }

      double fallOffset;
      double squash = 1.0;
      double tilt = 0.0;
      double lidSlam = 0.0;
      double legSplay = 0.0;
      if (t < impactT) {
         double u = t / impactT;
         fallOffset = 16.0 * (1.0 - u * u);
         tilt = 0.11 * (1.0 - u);
      } else {
         double dt = sec - impactT * (this.mode.durationNanos * 1.0E-9);
         fallOffset = dt < 0.24 ? Math.abs(Math.sin(dt * Math.PI / 0.24)) * 0.26 * (1.0 - dt / 0.24) : 0.0;
         squash = dt < 0.16 ? 1.0 - 0.18 * Math.sin(dt * Math.PI / 0.16) : 1.0;
         lidSlam = dt < 0.38 ? Math.sin(dt * Math.PI / 0.19) * 0.26 * (1.0 - dt / 0.38) : 0.0;
         legSplay = Math.min(1.0, dt * 6.0) * 0.14;
      }

      double py = oy + 0.04 + fallOffset;
      double sy = squash;
      double sXZ = 1.0 + (1.0 - squash) * 0.45;
      double yawP = this.yaw;
      double sinY = Math.sin(yawP);
      double cosY = Math.cos(yawP);

      // Ground drop shadow + impact dust clouds & crater
      if (t < impactT) {
         double shadowR = 0.45 + (t / impactT) * 1.05;
         ctx.submitTranslucentQuads((pose, vc) ->
            KillMeshHelper.emitFlatRing(pose.pose(), vc, ox, oy + 0.02, oz, 0.01, shadowR, 20, 0x050508, 0.62 * (t / impactT), 0.0)
         );
         ctx.submitEnergyQuads((pose, vc) -> {
            Matrix4f mat = pose.pose();
            for (int k = 0; k < 10; k++) {
               double a = k * TAU / 10.0;
               double wx = ox + Math.cos(a) * 0.78;
               double wz = oz + Math.sin(a) * 0.78;
               KillMeshHelper.emitBeam(mat, vc, wx, py + 0.3, wz, wx, py + 2.8, wz, 0.016, argb(0xEAEAEA, 0.32));
            }
         });
      } else {
         double post = t - impactT;
         double dtAfter = sec - impactT * (this.mode.durationNanos * 1.0E-9);
         ctx.submitTexture(KillEffectTextures.SCORCHED_GROUND, (pose, vc) ->
            KillMeshHelper.emitGroundDecal(pose, vc, ox, oy + 0.016, oz, 2.2, this.yaw, 0x3A332D, fade * 0.82)
         );
         if (post < 0.28) {
            double p = post / 0.28;
            double rad = 0.65 + p * 3.3;
            ctx.submitEmissiveTexture(KillEffectTextures.SHOCKWAVE_RING, (pose, vc) ->
               KillMeshHelper.emitGroundDecal(pose, vc, ox, oy + 0.04, oz, rad, p * 0.8, 0xF5EFE2, (1.0 - p) * 0.88)
            );
         }
         // Soft volumetric WISP ground dust puffs expanding from impact + 8 vibrating snapped brass harp strings
         if (dtAfter < 1.35) {
            double dustProg = dtAfter / 1.35;
            double dustAlpha = Math.sin(dustProg * Math.PI) * 0.52 * fade;
            if (dustAlpha > 0.01) {
               ctx.submitTexture(WISP, (pose, vc) -> {
                  for (int i = 0; i < 18; i++) {
                     double a = TAU * i / 18.0 + 0.18;
                     double r = 0.65 + Math.pow(dustProg, 0.58) * 2.55;
                     double sz = (0.36 + dustProg * 0.58) * (1.0 - dustProg * 0.22);
                     KillMeshHelper.emitBillboard(
                        pose, vc,
                        ox + Math.cos(a) * r, oy + 0.18 + dustProg * 0.44, oz + Math.sin(a) * r,
                        sz, sz * 0.78, a + dustProg * 0.8, 0x9C9285, dustAlpha
                     );
                  }
               });
            }
         }
         if (dtAfter < 1.4) {
            double strFade = (1.0 - dtAfter / 1.4) * fade;
            ctx.submitEnergyQuads((pose, vc) -> {
               Matrix4f mat = pose.pose();
               // 6 floating glowing 3D golden musical notes bursting upward from the slammed piano!
               for (int n = 0; n < 6; n++) {
                  double na = n * (TAU / 6.0) + sec * 0.9;
                  double nr = 0.55 + dtAfter * 1.15;
                  double nx = ox + Math.cos(na) * nr;
                  double nz = oz + Math.sin(na) * nr;
                  double ny = oy + 0.95 + dtAfter * (1.55 + (n % 3) * 0.35) + Math.sin(sec * 6.0 + n) * 0.12;
                  // Note head + vertical stem + top flag
                  KillMeshHelper.emitShadedBox(mat, vc, nx, ny, nz, 0.068, 0.052, 0.042, 0, -na, 0.25, 0xFDE047, strFade * 0.95, 22, 0.6, 0.2, 1.0);
                  KillMeshHelper.emitShadedBox(mat, vc, nx + 0.052, ny + 0.16, nz, 0.018, 0.16, 0.018, 0, -na, 0, 0xFEF08A, strFade * 0.92, 20, 0.5, 0.2, 1.0);
                  KillMeshHelper.emitShadedBox(mat, vc, nx + 0.095, ny + 0.28, nz, 0.055, 0.032, 0.018, 0, -na, -0.35, 0xFACC15, strFade * 0.90, 20, 0.5, 0.2, 1.0);
               }
               for (int k = 0; k < 8; k++) {
                  double oxS = ox + cosY * (-0.42 + k * 0.12);
                  double ozS = oz - sinY * (-0.42 + k * 0.12);
                  double vib = Math.sin(sec * 52.0 + k * 1.4) * 0.14 * strFade;
                  KillMeshHelper.emitBeam(
                     mat, vc,
                     oxS, oy + 0.85, ozS,
                     oxS + vib, oy + 0.92 + 0.55 * strFade, ozS + Math.cos(sec * 42.0 + k) * 0.12 * strFade,
                     0.011, argb(0xDEC055, strFade * 0.85)
                  );
               }
            });
         }
      }

      // Textured ebony piano body + curved bentside tail + open soundboard & brass strings
      double bodyY = py + 0.62 * sy;
      double kbX = ox - sinY * 0.68 * sXZ;
      double kbZ = oz - cosY * 0.68 * sXZ;
      double finalTilt = tilt;
      double finalLidSlam = lidSlam;
      double finalLegSplay = legSplay;

      ctx.submitTexture(KillEffectTextures.PIANO_WOOD, (pose, vc) -> {
         // Keyboard cheek blocks & fallboard
         KillMeshHelper.emitTexturedBox(pose, vc, kbX, py + 0.44 * sy, kbZ, 0.72 * sXZ, 0.048 * sy, 0.15 * sXZ, 0, yawP, 0.0, 0.0F, 0.0F, 1.0F, 0.48F, 0xFFFFFF, fade, this.skyAmbient);
      });

      ctx.submitQuads((pose,vc)->EffectModels.piano(pose.pose(),vc,ox,py,oz,yawP,sXZ,sy,
         finalLidSlam,fade,skyAmbient,sec));

      // Turned legs, brass casters, hinges, music desk with sheet music, 3-pedal lyre + 80 Terrain Splinters
      ctx.submitQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         double legH = 0.41 * sy;
         double[][] legs = new double[][]{{-0.60, -0.46}, {0.60, -0.46}, {0.0, 0.66}};
         for (int li = 0; li < legs.length; li++) {
            double[] l = legs[li];
            double lx = l[0] * sXZ;
            double lz = l[1] * sXZ;
            double wx = ox + lx * cosY + lz * sinY;
            double wz = oz - lx * sinY + lz * cosY;
            double splayX = wx + (lx * finalLegSplay * cosY);
            double splayZ = wz + (-lx * finalLegSplay * sinY);
            KillMeshHelper.emitTube(mat, vc, new Vec3(splayX, py + 0.03, splayZ), new Vec3(wx, py + legH, wz), 0.042 * sXZ, 0.072 * sXZ, 8, 0x16161B, fade, true, this.skyAmbient);
            KillMeshHelper.emitShadedBox(mat, vc, splayX, py + 0.02, splayZ, 0.042, 0.022, 0.042, 0.0, yawP, 0.0, 0xD8B44A, fade, 24.0, 0.45, 0.20, this.skyAmbient);
         }
         // Brass lid hinges
         for (double hOff : new double[]{-0.35, 0.35}) {
            double hx = ox - cosY * 0.72 * sXZ + sinY * hOff;
            double hz = oz + sinY * 0.72 * sXZ + cosY * hOff;
            KillMeshHelper.emitShadedBox(mat, vc, hx, bodyY + 0.22 * sy, hz, 0.025, 0.025, 0.05, finalTilt, yawP, 0.0, 0xDFBA4D, fade, 24.0, 0.50, 0.20, this.skyAmbient);
         }
         // Music desk + sheet music pages (before impact)
         double deskX = kbX + sinY * 0.14;
         double deskZ = kbZ + cosY * 0.14;
         KillMeshHelper.emitShadedBox(mat, vc, deskX, bodyY + 0.28 * sy, deskZ, 0.34, 0.11, 0.015, finalTilt - 0.35, yawP, 0.0, 0x1A181C, fade, 16.0, 0.2, 0.1, this.skyAmbient);
         if (t < impactT) {
            KillMeshHelper.emitShadedBox(mat, vc, deskX - sinY * 0.02, bodyY + 0.29 * sy, deskZ - cosY * 0.02, 0.22, 0.13, 0.008, finalTilt - 0.35, yawP, 0.0, 0xFAF6EB, fade, 6.0, 0.05, 0.05, this.skyAmbient);
         }
         // 3-pedal brass lyre (sustain, sostenuto, una corda)
         KillMeshHelper.emitTube(mat, vc, new Vec3(kbX, py + 0.40 * sy, kbZ), new Vec3(kbX, py + 0.04, kbZ), 0.028, 0.028, 6, 0x18181E, fade, true, this.skyAmbient);
         KillMeshHelper.emitShadedBox(mat, vc, kbX, py + 0.035, kbZ, 0.15, 0.018, 0.04, 0.0, yawP, 0.0, 0x201E24, fade, 14.0, 0.2, 0.1, this.skyAmbient);
         for (double pOff : new double[]{-0.075, 0.0, 0.075}) {
            KillMeshHelper.emitShadedBox(mat, vc, kbX + cosY * pOff - sinY * 0.04, py + 0.025, kbZ - sinY * pOff - cosY * 0.04, 0.018, 0.010, 0.045, 0.0, yawP, 0.0, 0xDFBA4D, fade, 28.0, 0.55, 0.2, this.skyAmbient);
         }

         if (t >= impactT) {
            double dtAfter = sec - impactT * (this.mode.durationNanos * 1.0E-9);
            for (TerrainShard s : this.primaryShards) {
               boolean sheetPage = s.crystal();
               if (sheetPage) {
                  // Sheet music pages glide on air currents with gentle pendulum sway
                  double drag = 1.0 - Math.exp(-dtAfter * 3.5);
                  double sway = Math.sin(dtAfter * 4.5 + s.phase() * TAU) * 0.28;
                  double x = ox + s.ox() + s.vx() * (drag / 3.5) + sway;
                  double z = oz + s.oz() + s.vz() * (drag / 3.5) + Math.cos(dtAfter * 3.8 + s.phase()) * 0.22;
                  double y = oy + s.oy() + s.vy() * (drag / 3.5) - 0.5 * 2.4 * dtAfter * dtAfter;
                  double floor = this.terrain != null ? this.terrain.floor(x - ox, z - oz, (y - oy) + 0.3, (y - oy) - 0.3) : Double.NEGATIVE_INFINITY;
                  double absFloor = floor == Double.NEGATIVE_INFINITY ? oy : oy + floor;
                  boolean landed = y <= absFloor + 0.015;
                  if (landed) {
                     y = absFloor + 0.015;
                  }
                  KillMeshHelper.emitShadedBox(
                     mat, vc, x, y, z, s.sx(), s.sy(), s.sz(),
                     landed ? 0.0 : Math.sin(dtAfter * 5.0 + s.phase()) * 0.45,
                     s.ry0() + dtAfter * 0.8,
                     landed ? 0.0 : Math.cos(dtAfter * 4.2 + s.phase()) * 0.55,
                     s.rgb(), fade, 6.0, 0.05, 0.05, this.skyAmbient
                  );
               } else {
                  SimPose sp = KillMeshHelper.simulateAt(s, dtAfter, ox, oy, oz, this.terrain, 16.0, 0.32, 0.72);
                  double sc = 0.45 + 0.55 * fade;
                  KillMeshHelper.emitShadedBox(
                     mat, vc, sp.x(), sp.y(), sp.z(),
                     s.sx() * sc, s.sy() * sc, s.sz() * sc,
                     sp.rx(), sp.ry(), sp.rz(),
                     s.rgb(), fade, 18.0, 0.30, 0.12, this.skyAmbient
                  );
               }
            }
         }
      });
   }

   // =========================================================================
   // 6. BURN (Thermal Ignition Flash + 4-Layer Flame Vortex + Buoyant Soot-to-Ash Smoke + Cooling Embers)
   // =========================================================================
   private void renderBurn(EffectRenderContext ctx, double ox, double oy, double oz, double t, double sec) {
      double fade = 1.0 - smooth(0.68, 1.0, t);
      if (fade <= 0.01) {
         return;
      }

      // Ground scorch crater + molten ember bed + glowing cooling magma core
      double scorchR = 0.55 + smooth(0.0, 0.28, t) * 2.15;
      int scorchTint = KillMeshHelper.mixRgb(0xFFB347, 0x2F2320, smooth(0.20, 0.86, t));
      ctx.submitTexture(KillEffectTextures.SCORCHED_GROUND, (pose, vc) ->
         KillMeshHelper.emitGroundDecal(pose, vc, ox, oy + 0.018, oz, scorchR, this.yaw, scorchTint, fade * 0.94)
      );
      if (t < 0.72) {
         double emberGlow = (1.0 - smooth(0.15, 0.72, t)) * fade;
         ctx.submitEnergyQuads((pose, vc) ->
            KillMeshHelper.emitFlatRing(pose.pose(), vc, ox, oy + 0.028, oz, 0.04, 0.58 * scorchR, 20, 0xFF6B1A, emberGlow * 0.65, sec * 0.6)
         );
      }

      // Brief thermal ignition fireball flash on impact
      if (t < 0.18) {
         double p = t / 0.18;
         double flashFade = 1.0 - p;
         ctx.submitEnergyQuads((pose, vc) ->
            KillMeshHelper.emitShadedSphere(pose.pose(), vc, ox, oy + this.height * 0.42, oz, 0.35 + Math.pow(p, 0.55) * 1.05, 8, 12, 0xFFDF9E, flashFade * 0.78, false, 1.0, 0.0, 1.0)
         );
      }

      // 4-layer helical turbulent flame vortex
      double fireFade = smooth(0.0, 0.08, t) * (1.0 - smooth(0.55, 0.90, t));
      if (fireFade > 0.01) {
         ctx.submitEnergyQuads((pose,vc)->EffectModels.flames(pose.pose(),vc,new Vec3(ox,oy,oz),width,height,sec,fireFade));
         ctx.submitEmissiveTexture(KillEffectTextures.FLAME_PLUME, (pose, vc) -> {
            for (int ring = 0; ring < 4; ring++) {
               int tongues = switch (ring) {
                  case 0 -> 4;
                  case 1 -> 6;
                  case 2 -> 8;
                  default -> 10;
               };
               double ringR = switch (ring) {
                  case 0 -> 0.10;
                  case 1 -> this.width * 0.42;
                  case 2 -> this.width * 0.72;
                  default -> this.width * 1.05;
               };
               ringR *= (1.0 - t * 0.28);
               double plumeH = this.height * switch (ring) {
                  case 0 -> 1.32;
                  case 1 -> 0.98;
                  case 2 -> 0.72;
                  default -> 0.42;
               } * fireFade;
               double plumeW = switch (ring) {
                  case 0 -> 0.32;
                  case 1 -> 0.28;
                  case 2 -> 0.24;
                  default -> 0.20;
               };
               int tint = switch (ring) {
                  case 0 -> 0xFFF7C8;
                  case 1 -> 0xFF9A28;
                  case 2 -> 0xE63C12;
                  default -> 0xB8250A;
               };
               double spin = sec * (ring % 2 == 0 ? 2.6 : -2.1);
               for (int i = 0; i < tongues; i++) {
                  double ang = i * (TAU / tongues) + spin;
                  double fx = ox + Math.cos(ang) * ringR;
                  double fz = oz + Math.sin(ang) * ringR;
                  double wave = 0.80 + 0.20 * Math.sin(sec * 12.5 + i * 2.3 + ring * 1.4);
                  KillMeshHelper.emitBillboard(pose, vc, fx, oy + plumeH * 0.46 * wave, fz, plumeW * fireFade, plumeH * 0.52 * wave, Math.sin(sec * 5.5 + i) * 0.14, tint, fireFade * 0.86);
               }
            }
         });
      }

      // Soft volumetric WISP pyroclastic smoke column: glowing orange soot base -> charcoal -> wispy gray
      ctx.submitTexture(WISP, (pose, vc) -> {
         for (int i = 0; i < 28; i++) {
            double frac = (sec * 0.42 + i / 28.0) % 1.0;
            double smokeAlpha = Math.sin(frac * Math.PI) * 0.56 * fade;
            if (smokeAlpha <= 0.01) {
               continue;
            }
            double sy = oy + this.height * 0.25 + frac * 5.1;
            double windDrift = frac * frac * 1.45;
            double sx = ox + Math.cos(i * 1.7 + sec * 0.9) * (0.18 + frac * 0.72) + windDrift * 0.45;
            double sz = oz + Math.sin(i * 2.1 + sec * 0.75) * (0.18 + frac * 0.72) + windDrift * 0.25;
            double szW = (0.34 + frac * 0.88) * (0.62 + 0.38 * fade);
            int baseSmoke = KillMeshHelper.mixRgb(0x7A3214, 0x201D1E, smooth(0.0, 0.26, frac));
            int smokeCol = KillMeshHelper.mixRgb(baseSmoke, 0x625F62, smooth(0.42, 1.0, frac));
            KillMeshHelper.emitBillboard(pose, vc, sx, sy, sz, szW, szW * 1.08, i * 1.1 + sec * (i % 2 == 0 ? 0.45 : -0.40), smokeCol, smokeAlpha);
         }
      });

      // Convection-spiraling sparks + terrain-bouncing cooling ember chunks + fluttering ash flakes
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         for (int i = 0; i < this.primaryShards.size(); i++) {
            if (i % 3 != 1) {
               continue;
            }
            TerrainShard s = this.primaryShards.get(i);
            double swirl = sec * 2.8 + s.phase() * TAU;
            double r = 0.22 + 0.42 * sec;
            double x = ox + Math.cos(swirl) * r;
            double y = oy + s.oy() + s.vy() * sec * 0.95;
            double z = oz + Math.sin(swirl) * r;
            KillMeshHelper.emitDiamond(mat, vc, x, y, z, 0.032 * fade, 0.055 * fade, argb(s.rgb(), fade * 0.92));
         }
      });

      ctx.submitQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         for (int i = 0; i < this.primaryShards.size(); i++) {
            int kind = i % 3;
            if (kind == 1) {
               continue;
            }
            TerrainShard s = this.primaryShards.get(i);
            if (kind == 0) {
               // Bouncing charred ember chunks cooling down over time
               SimPose sp = KillMeshHelper.simulateAt(s, sec, ox, oy, oz, this.terrain, 10.5, 0.30, 0.76);
               int emberRgb = KillMeshHelper.mixRgb(s.rgb(), 0x241D1B, smooth(0.35, 0.92, t));
               KillMeshHelper.emitShadedBox(
                  mat, vc, sp.x(), sp.y(), sp.z(),
                  s.sx(), s.sy(), s.sz(),
                  sp.rx(), sp.ry(), sp.rz(),
                  emberRgb, fade * 0.92, 10.0, 0.14, 0.10, this.skyAmbient
               );
            } else {
               // Fluttering ash flakes rising in helical updraft
               double swirl = sec * 1.4 + s.phase() * TAU;
               double r = 0.35 + 0.52 * sec + Math.sin(sec * 3.0 + s.phase() * 6.0) * 0.18;
               double x = ox + Math.cos(swirl) * r;
               double z = oz + Math.sin(swirl) * r;
               double y = oy + s.oy() + s.vy() * sec * 0.85;
               KillMeshHelper.emitShadedBox(
                  mat, vc, x, y, z,
                  s.sx(), s.sy(), s.sz(),
                  sec * 3.2 + s.rx0(), swirl, sec * 2.5 + s.rz0(),
                  s.rgb(), fade * 0.82, 4.0, 0.04, 0.04, this.skyAmbient
               );
            }
         }
      });
   }

   // =========================================================================
   // 7. LIGHTNING Crater + Fulgurite Core + Ozone Steam + Terrain-Colliding Clods & Plasma Sparks
   // =========================================================================
   private void renderLightningDebris(EffectRenderContext ctx, double ox, double oy, double oz, double t, double sec) {
      double fade = 1.0 - smooth(0.45, 1.0, t);
      if (fade <= 0.01) {
         return;
      }
      ctx.submitQuads((pose,vc)->EffectModels.lightning(pose.pose(),vc,new Vec3(ox,oy,oz),yaw,t,fade));
      int craterTint = KillMeshHelper.mixRgb(0xFFD89A, 0x3B404C, smooth(0.05, 0.42, t));
      ctx.submitTexture(KillEffectTextures.SCORCHED_GROUND, (pose, vc) ->
         KillMeshHelper.emitGroundDecal(pose, vc, ox, oy + 0.018, oz, 2.25, this.yaw, craterTint, fade * 0.94)
      );
      // Glowing molten fulgurite ground strike core cooling from white-orange -> glassy charcoal
      if (t < 0.75) {
         double fulgFade = (1.0 - smooth(0.18, 0.75, t)) * fade;
         int fulgCol = KillMeshHelper.mixRgb(0xFFE6A3, 0x48586B, smooth(0.08, 0.60, t));
         ctx.submitEnergyQuads((pose, vc) ->
            KillMeshHelper.emitFlatRing(pose.pose(), vc, ox, oy + 0.032, oz, 0.03, 0.68, 18, fulgCol, fulgFade * 0.82, this.yaw)
         );
      }
      if (t < 0.24) {
         double p = t / 0.24;
         ctx.submitTranslucentQuads((pose, vc) ->
            KillMeshHelper.emitFresnelDome(pose.pose(), vc, ox, oy + 0.02, oz, 0.35 + Math.pow(p, 0.55) * 2.95, 8, 16, this.primaryRgb, (1.0 - p) * 0.60)
         );
      }
      if (t < 0.36) {
         double p = t / 0.36;
         ctx.submitEmissiveTexture(KillEffectTextures.SHOCKWAVE_RING, (pose, vc) ->
            KillMeshHelper.emitGroundDecal(pose, vc, ox, oy + 0.04, oz, 0.45 + p * 3.6, sec * 1.4, this.primaryRgb, (1.0 - p) * 0.92)
         );
      }

      // Soft volumetric WISP superheated ozone steam & dark scorch smoke column
      if (t > 0.03 && t < 0.94) {
         double smokeFade = smooth(0.03, 0.16, t) * (1.0 - smooth(0.55, 0.94, t));
         if (smokeFade > 0.01) {
            ctx.submitTexture(WISP, (pose, vc) -> {
               for (int i = 0; i < 16; i++) {
                  double frac = (sec * 0.62 + i / 16.0) % 1.0;
                  double a = Math.sin(frac * Math.PI) * 0.48 * smokeFade;
                  if (a <= 0.01) {
                     continue;
                  }
                  double sy = oy + 0.18 + frac * 3.6;
                  double sx = ox + Math.cos(i * 2.1 + sec * 0.9) * (0.16 + frac * 0.48);
                  double sz = oz + Math.sin(i * 1.7 + sec * 0.8) * (0.16 + frac * 0.48);
                  double szW = (0.30 + frac * 0.62) * (0.72 + 0.28 * smokeFade);
                  int sCol = KillMeshHelper.mixRgb(0x3D434E, 0x9CB4CF, frac * 0.55);
                  KillMeshHelper.emitBillboard(pose, vc, sx, sy, sz, szW, szW, i * 0.9 + sec * 0.5, sCol, a);
               }
            });
         }
      }

      // 3D charred earth clods bouncing on terrain
      ctx.submitQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         for (TerrainShard s : this.primaryShards) {
            if (s.crystal()) {
               continue;
            }
            SimPose sp = KillMeshHelper.simulateAt(s, sec, ox, oy, oz, this.terrain, 15.0, 0.32, 0.72);
            double sc = 0.45 + 0.55 * fade;
            EffectModels.rock(
               mat, vc, sp.x(), sp.y(), sp.z(),
               s.sx() * sc, s.sy() * sc, s.sz() * sc,
               sp.rx(), sp.ry(), sp.rz(),
               s.rgb(), fade, this.skyAmbient,false
            );
         }
      });

      // Crackling terrain-bouncing plasma sparks
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         for (TerrainShard s : this.primaryShards) {
            if (!s.crystal()) {
               continue;
            }
            SimPose sp = KillMeshHelper.simulateAt(s, sec, ox, oy, oz, this.terrain, 13.5, 0.48, 0.76);
            KillMeshHelper.emitDiamond(mat, vc, sp.x(), sp.y(), sp.z(), 0.042 * fade, 0.072 * fade, argb(s.rgb(), fade * 0.95));
         }
      });
   }

   // =========================================================================
   // Geometry Helpers (Teardrop Latex Balloon + Oriented Box)
   // =========================================================================
   private static void emitTeardropSkinBalloon(
      PoseStack.Pose pose, VertexConsumer vc, double cx, double cy, double cz, double rXZ, double rY, double rotY
   ) {
      final int stacks = 16;
      final int slices = 24;
      Matrix4f mat = pose.pose();
      double sinY = Math.sin(rotY);
      double cosY = Math.cos(rotY);

      for (int i = 0; i < stacks; i++) {
         double phi0 = Math.PI * i / stacks;
         double phi1 = Math.PI * (i + 1) / stacks;

         float v0 = 8.0F / 64.0F + (float) (i / (double) stacks) * (8.0F / 64.0F);
         float v1 = 8.0F / 64.0F + (float) ((i + 1) / (double) stacks) * (8.0F / 64.0F);

         for (int j = 0; j < slices; j++) {
            double th0 = -Math.PI * 0.25 + TAU * j / slices;
            double th1 = -Math.PI * 0.25 + TAU * (j + 1) / slices;

            int faceSlice = j % 6;
            float baseFaceU = switch (j / 6) {
               case 0 -> 8.0F;
               case 1 -> 16.0F;
               case 2 -> 24.0F;
               default -> 0.0F;
            };
            float u0 = (baseFaceU + faceSlice * (8.0F / 6.0F)) / 64.0F;
            float u1 = (baseFaceU + (faceSlice + 1) * (8.0F / 6.0F)) / 64.0F;

            emitBalloonVert(pose, mat, vc, cx, cy, cz, rXZ, rY, phi0, th0, sinY, cosY, u0, v0);
            emitBalloonVert(pose, mat, vc, cx, cy, cz, rXZ, rY, phi1, th0, sinY, cosY, u0, v1);
            emitBalloonVert(pose, mat, vc, cx, cy, cz, rXZ, rY, phi1, th1, sinY, cosY, u1, v1);
            emitBalloonVert(pose, mat, vc, cx, cy, cz, rXZ, rY, phi0, th1, sinY, cosY, u1, v0);
         }
      }
   }

   private static void emitBalloonVert(
      PoseStack.Pose pose, Matrix4f mat, VertexConsumer vc,
      double cx, double cy, double cz, double rXZ, double rY,
      double phi, double th, double sinY, double cosY, float u, float v
   ) {
      double sp = Math.sin(phi);
      double cp = Math.cos(phi);
      // Pear/teardrop lower taper toward the tied neck (phi > 0.62 * PI)
      double lowerFrac = Mth.clamp((phi - Math.PI * 0.55) / (Math.PI * 0.45), 0.0, 1.0);
      double taper = 1.0 - 0.30 * lowerFrac * lowerFrac;
      double lx = sp * Math.sin(th) * taper;
      double ly = cp;
      double lz = sp * Math.cos(th) * taper;
      double nx = lx * cosY + lz * sinY;
      double ny = ly;
      double nz = -lx * sinY + lz * cosY;
      Vec3 n = new Vec3(nx, ny, nz).normalize();
      double px = cx + nx * rXZ;
      double py = cy + ny * rY;
      double pz = cz + nz * rXZ;
      Vec3 viewDir = new Vec3(-px, -py, -pz).normalize();
      double ndl = Math.max(0.0, n.dot(SUN_DIR));
      double ndh = Math.max(0.0, n.dot(SUN_DIR.add(viewDir).normalize()));
      double spec = Math.pow(ndh, 28.0) * 0.55;
      double fresnel = Math.pow(1.0 - Math.clamp(n.dot(viewDir), 0.0, 1.0), 3.0) * 0.16;
      float shade = (float) Math.clamp(0.68 + 0.32 * ndl + spec + fresnel, 0.55, 1.0);
      vc.addVertex(mat, (float) px, (float) py, (float) pz)
         .setColor(shade, shade, shade, 1.0F)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(FULL_BRIGHT)
         .setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
   }

   private static void emitTeardropColoredBalloon(
      Matrix4f mat, VertexConsumer vc, double cx, double cy, double cz, double rXZ, double rY, int rgb, double ambient
   ) {
      final int stacks = 16;
      final int slices = 24;
      Vec3 viewDir = new Vec3(-cx, -cy, -cz).normalize();
      for (int i = 0; i < stacks; i++) {
         double phi0 = Math.PI * i / stacks;
         double phi1 = Math.PI * (i + 1) / stacks;
         for (int j = 0; j < slices; j++) {
            double th0 = TAU * j / slices;
            double th1 = TAU * (j + 1) / slices;
            Vec3 p00 = balloonPt(phi0, th0, rXZ, rY);
            Vec3 p10 = balloonPt(phi1, th0, rXZ, rY);
            Vec3 p11 = balloonPt(phi1, th1, rXZ, rY);
            Vec3 p01 = balloonPt(phi0, th1, rXZ, rY);
            Vec3 nAvg = p00.add(p10).add(p11).add(p01).normalize();
            int c = argb(KillMeshHelper.shadeRgb(rgb, nAvg, viewDir, SUN_DIR, 28.0, 0.55, 0.18, ambient), 1.0);
            KillMeshHelper.vtx(mat, vc, cx + p00.x, cy + p00.y, cz + p00.z, c);
            KillMeshHelper.vtx(mat, vc, cx + p10.x, cy + p10.y, cz + p10.z, c);
            KillMeshHelper.vtx(mat, vc, cx + p11.x, cy + p11.y, cz + p11.z, c);
            KillMeshHelper.vtx(mat, vc, cx + p01.x, cy + p01.y, cz + p01.z, c);
         }
      }
   }

   private static Vec3 balloonPt(double phi, double th, double rXZ, double rY) {
      double lowerFrac = Mth.clamp((phi - Math.PI * 0.55) / (Math.PI * 0.45), 0.0, 1.0);
      double taper = 1.0 - 0.30 * lowerFrac * lowerFrac;
      double sp = Math.sin(phi) * taper;
      return new Vec3(sp * Math.sin(th) * rXZ, Math.cos(phi) * rY, sp * Math.cos(th) * rXZ);
   }

   private static int argb(int rgb, double a) {
      return KillMeshHelper.argb(rgb, a);
   }

   private static double smooth(double a, double b, double x) {
      return KillMeshHelper.smooth(a, b, x);
   }

   private static double easeOutBack(double x) {
      return KillMeshHelper.easeOutBack(x);
   }

   // =========================================================================
   // 8. METEOR (Jagged Volcanic Asteroid + Bow-Shock Cone + Magma Crater + Pyroclastic Plume + Basalt Ejecta)
   // =========================================================================
   private void renderMeteor(EffectRenderContext ctx, double ox, double oy, double oz, double t, double sec) {
      final double impactT = 0.38;
      if (t < impactT) {
         double u = t / impactT;
         double ease = u * u;
         double mx = ox + 4.8 * (1.0 - u);
         double my = oy + 0.55 + 19.0 * (1.0 - ease);
         double mz = oz + 2.6 * (1.0 - u);

         ctx.submitQuads((pose,vc)->EffectModels.rock(pose.pose(),vc,mx,my,mz,.86,.79,.72,
            sec*2.4,sec*1.8,.43,0x50392F,1,skyAmbient,true));

         // Atmospheric bow-shock plasma cone & glowing meteor contrail
         ctx.submitEnergyQuads((pose, vc) -> {
            Matrix4f mat = pose.pose();
            Vec3 nose = new Vec3(mx - 0.30, my - 0.62, mz - 0.16);
            Vec3 tail = new Vec3(mx + 1.85, my + 4.4, mz + 1.02);
            KillMeshHelper.emitTube(mat, vc, nose, tail, 0.85, 0.12, 10, this.primaryRgb, 0.55, false, 1.0);
            KillMeshHelper.emitTube(mat, vc, nose, nose.lerp(tail, 0.55), 0.58, 0.08, 10, 0xFFE38A, 0.82, false, 1.0);
            KillMeshHelper.emitShadedSphere(mat, vc, mx - 0.14, my - 0.34, mz - 0.08, 0.64, 7, 10, 0xFFD27A, 0.72, false, 1.0, 0.0, 1.0);
            for (int k = 0; k < 12; k++) {
               double frac = k / 12.0;
               double tx = mx + 4.8 * frac * 0.24;
               double ty = my + 5.8 * frac;
               double tz = mz + 2.6 * frac * 0.24;
               double rad = (0.54 - frac * 0.38) * (0.9 + 0.12 * Math.sin(sec * 24.0 + k));
               KillMeshHelper.emitDiamond(mat, vc, tx, ty, tz, rad, rad * 1.9, argb(k < 4 ? 0xFFE38A : this.primaryRgb, (1.0 - frac) * 0.82));
            }
         });

         // Sample the previous positions along the actual flight path.
         ctx.submitTexture(WISP,(pose,vc)->{
            for(int k=1;k<=18;k++) {
               double age=k/18.0, past=u-age*.26;
               if(past<0) break;
               double size=.45+.85*age;
               KillMeshHelper.emitBillboard(pose,vc,ox+4.8*(1-past),oy+.55+19*(1-past*past),oz+2.6*(1-past),
                  size,size*1.3,k*.78+sec*.45,KillMeshHelper.mixRgb(0xF0793C,0x423938,smooth(0,.52,age)),.68*(1-age));
            }
         });
         return;
      }

      double uAfter = (t - impactT) / (1.0 - impactT);
      double dtAfter = sec - impactT * (this.mode.durationNanos * 1.0E-9);
      double decalFade = 1.0 - smooth(0.68, 1.0, uAfter);

      if (decalFade > 0.01) {
         // Molten crater decal + cooling incandescent magma center
         int magmaTint = KillMeshHelper.mixRgb(0xFFE0A0, 0x453532, smooth(0.10, 0.72, uAfter));
         ctx.submitTexture(KillEffectTextures.SCORCHED_GROUND, (pose, vc) ->
            KillMeshHelper.emitGroundDecal(pose, vc, ox, oy + 0.020, oz, 3.15, this.yaw, magmaTint, decalFade * 0.96)
         );
         // 12 raised basalt crater rim boulders
         ctx.submitQuads((pose, vc) -> {
            Matrix4f mat = pose.pose();
            for (int b = 0; b < 12; b++) {
               double a = TAU * b / 12.0 + this.yaw;
               double r = 1.85 + (b % 3) * 0.28;
               double bx = ox + Math.cos(a) * r;
               double bz = oz + Math.sin(a) * r;
               EffectModels.rock(
                  mat, vc, bx, oy + 0.14, bz,
                  0.30 + (b % 2) * 0.10, 0.16 + (b % 3) * 0.06, 0.24,
                  0.25 * Math.sin(a), a, -0.25 * Math.cos(a),
                  0x2D2320, decalFade * 0.92, this.skyAmbient,false
               );
            }
         });
         if (uAfter < 0.44) {
            double p = uAfter / 0.44;
            double r = 0.6 + 5.2 * smooth(0.0, 1.0, p);
            double ringAlpha = (1.0 - p) * 0.90;
            ctx.submitEmissiveTexture(KillEffectTextures.SHOCKWAVE_RING, (pose, vc) ->
               KillMeshHelper.emitGroundDecal(pose, vc, ox, oy + 0.045, oz, r, sec * 1.8, this.primaryRgb, ringAlpha)
            );
            ctx.submitTranslucentQuads((pose, vc) ->
               KillMeshHelper.emitFresnelDome(pose.pose(), vc, ox, oy + 0.02, oz, 0.4 + Math.pow(p, 0.55) * 4.4, 10, 18, 0xFFAE68, (1.0 - p) * 0.65)
            );
         }
         // Pulsing incandescent magma fissure rings + rising lava embers inside crater
         ctx.submitEnergyQuads((pose, vc) -> {
            Matrix4f mat = pose.pose();
            double pulse = 0.72 + 0.28 * Math.sin(sec * 7.5);
            KillMeshHelper.emitFlatRing(mat, vc, ox, oy + 0.038, oz, 0.15, 1.25, 28, 0xFF5514, decalFade * pulse * 0.75, sec * 0.8);
            KillMeshHelper.emitFlatRing(mat, vc, ox, oy + 0.044, oz, 0.45, 0.92, 24, 0xFFE08A, decalFade * pulse * 0.62, -sec * 1.1);
            for (int e = 0; e < 10; e++) {
               double ea = e * (TAU / 10.0) + sec * 0.6;
               double er = 0.35 + (e % 4) * 0.42;
               double ey = oy + 0.18 + ((sec * 1.8 + e * 0.37) % 2.4);
               KillMeshHelper.emitShadedBox(mat, vc, ox + Math.cos(ea) * er, ey, oz + Math.sin(ea) * er, 0.042, 0.042, 0.042, sec * 3, ea, 0, e % 2 == 0 ? 0xFFE08A : 0xFF5514, decalFade * 0.88, 16, 0.4, 0.2, 1.0);
            }
         });
      }

      // Expanding thermal fireball + 28-puff pyroclastic mushroom smoke plume
      if (uAfter < 0.85) {
         double plumeFade = 1.0 - smooth(0.45, 0.85, uAfter);
         if (uAfter < 0.30) {
            double fp = uAfter / 0.30;
            double fbR = 0.65 + Math.pow(fp, 0.5) * 1.45;
            int fbCol = KillMeshHelper.mixRgb(0xFFF3B8, 0xFF5514, fp);
            ctx.submitEnergyQuads((pose, vc) ->
               KillMeshHelper.emitShadedSphere(pose.pose(), vc, ox, oy + 0.5 + fp * 1.1, oz, fbR, 8, 12, fbCol, (1.0 - fp) * 0.85, false, 1.0, 0.0, 1.0)
            );
         }
         ctx.submitTexture(WISP, (pose, vc) -> {
            for (int i = 0; i < 24; i++) {
               double frac = (dtAfter * 0.40 + i / 24.0) % 1.0;
               double alpha = Math.sin(frac * Math.PI) * 0.54 * plumeFade;
               if (alpha <= 0.01) {
                  continue;
               }
               double mushroomSpread = frac > 0.55 ? 0.85 + (frac - 0.55) * 2.9 : 0.25 + frac * 0.7;
               double sx = ox + Math.cos(i * 1.9 + sec * 0.7) * mushroomSpread;
               double sz = oz + Math.sin(i * 2.3 + sec * 0.6) * mushroomSpread;
               double sy = oy + 0.35 + frac * 4.8;
               double szW = 0.48 + frac * 0.96;
               int sCol = KillMeshHelper.mixRgb(0x9C3D18, 0x262122, smooth(0.0, 0.32, frac));
               KillMeshHelper.emitBillboard(pose, vc, sx, sy, sz, szW, szW * 1.02, i * 1.3 + sec * 0.35, sCol, alpha);
            }
         });
      }

      double debrisFade = 1.0 - smooth(0.70, 1.0, uAfter);
      if (debrisFade > 0.01) {
         ctx.submitQuads((pose, vc) -> {
            Matrix4f mat = pose.pose();
            for (TerrainShard s : this.primaryShards) {
               SimPose p = KillMeshHelper.simulateAt(s, dtAfter, ox, oy, oz, this.terrain, 16.5, 0.40, 0.72);
               int col = s.crystal() ? KillMeshHelper.mixRgb(s.rgb(), 0x241B18, smooth(0.25, 0.95, uAfter)) : s.rgb();
               KillMeshHelper.emitShadedBox(mat, vc, p.x(), p.y(), p.z(), s.sx(), s.sy(), s.sz(), p.rx(), p.ry(), p.rz(), col, debrisFade, 16.0, 0.3, 0.1, s.crystal() ? 1.0 : this.skyAmbient);
            }
         });
      }
   }

   // =========================================================================
   // 9. TORNADO (Volumetric S-Curved EF-5 Funnel Cloud + Wall Cloud + Dust Collar + 110 Debris)
   // =========================================================================
   private void renderTornado(EffectRenderContext ctx, double ox, double oy, double oz, double t, double sec) {
      double env = smooth(0.0, 0.14, t) * (1.0 - smooth(0.72, 1.0, t));
      if (env <= 0.01) {
         return;
      }
      ctx.submitEmissiveTexture(KillEffectTextures.SHOCKWAVE_RING, (pose, vc) ->
         KillMeshHelper.emitGroundDecal(pose, vc, ox, oy + 0.025, oz, 1.95 * env, sec * 4.5, this.primaryRgb, env * 0.58)
      );

      ctx.submitTranslucentQuads((pose,vc)->EffectModels.funnel(pose.pose(),vc,new Vec3(ox,oy,oz),sec,env,primaryRgb));
      ctx.submitTexture(WISP,(pose,vc)->{
         for(int i=0;i<20;i++) {
            double a=TAU*i/20+sec*1.12, radius=1.65+(i%3)*.59;
            KillMeshHelper.emitBillboard(pose,vc,ox+Math.cos(a)*radius,oy+5.12+(i%2)*.42,
               oz+Math.sin(a)*radius,1.86,1.08,.18*Math.sin(a),0x525968,env*.76);
         }
      });

      // Swirling high-velocity wind shear ribbons inside & around funnel
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         int tiers = 16;
         for (int tier = 0; tier < tiers; tier++) {
            double hFrac = tier / (double) (tiers - 1);
            double y = oy + 0.12 + hFrac * 5.0;
            double r = (0.32 + Math.pow(hFrac, 1.25) * 1.65) * (0.85 + 0.15 * env);
            double spin = sec * (9.0 - hFrac * 3.2) + hFrac * 3.8;
            double wobbleX = Math.sin(sec * 3.1 + hFrac * 3.6) * 0.28 * Math.sin(hFrac * Math.PI);
            double wobbleZ = Math.cos(sec * 2.6 + hFrac * 3.1) * 0.24 * Math.sin(hFrac * Math.PI);
            int col = argb(KillMeshHelper.mixRgb(this.primaryRgb, 0xE8FAFF, 0.55), env * (0.50 - 0.18 * hFrac));
            int segs = 10;
            for (int j = 0; j < segs; j += 2) {
               double a0 = spin + TAU * j / segs;
               double a1 = a0 + TAU * 0.15;
               double x0 = ox + wobbleX + Math.cos(a0) * r;
               double z0 = oz + wobbleZ + Math.sin(a0) * r;
               double x1 = ox + wobbleX + Math.cos(a1) * r;
               double z1 = oz + wobbleZ + Math.sin(a1) * r;
               KillMeshHelper.emitBeam(mat, vc, x0, y, z0, x1, y + 0.12, z1, 0.045, col);
            }
         }
      });

      ctx.submitQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         for (TerrainShard s : this.primaryShards) {
            double h = (s.oy() + s.vy() * sec * 0.58) % 5.0;
            double hFrac = h / 5.0;
            double ang = s.ox() + s.vx() * sec;
            double rad = (0.30 + Math.pow(hFrac, 1.15) * 1.65) * (0.85 + 0.25 * s.vz());
            double wobbleX = Math.sin(sec * 3.1 + hFrac * 3.6) * 0.28 * Math.sin(hFrac * Math.PI);
            double wobbleZ = Math.cos(sec * 2.6 + hFrac * 3.1) * 0.24 * Math.sin(hFrac * Math.PI);
            double sx = ox + wobbleX + Math.cos(ang) * rad;
            double sy = oy + h;
            double sz = oz + wobbleZ + Math.sin(ang) * rad;
            KillMeshHelper.emitShadedBox(mat, vc, sx, sy, sz, s.sx(), s.sy(), s.sz(), sec * 5.2, ang, sec * 4.2, s.rgb(), env * 0.92, 14.0, 0.25, 0.1, this.skyAmbient);
         }
      });
   }

   // =========================================================================
   private void renderSakura(EffectRenderContext ctx,double x,double y,double z,double t,double sec) {
      double fade = 1-smooth(.84,1,t);
      double burst = smooth(.39,.58,t);
      double seal = smooth(.55,.71,t);
      double wave = 8.5*(1-Math.exp(-sec*1.55));
      int pearl = KillMeshHelper.mixRgb(primaryRgb,0xffffff,.72);
      Ritual.pillar(ctx,x,y,z,primaryRgb,1-smooth(.49,.74,t),1.13);
      ctx.submitEmissiveTexture(Ritual.TAIJI,(pose,vc)->
         KillMeshHelper.emitGroundDecal(pose,vc,x,y+.032,z,2.1*seal,sec*.8,pearl,fade*seal));
      ctx.submitEmissiveTexture(Ritual.BLOOM,(pose,vc)->{
         KillMeshHelper.emitBillboard(pose,vc,x,y+1.35,z,2.4,2.4,0,primaryRgb,.69*(1-burst));
         KillMeshHelper.emitGroundDecal(pose,vc,x,y+.02,z,3.1,0,primaryRgb,.56*fade);
         for(int i=0;i<44 && t<.6;i++) {
            double a=i*TAU/44;
            KillMeshHelper.emitBillboard(pose,vc,x+wave*Math.cos(a),y+.16,z+wave*Math.sin(a),
               1.25,.51,0,pearl,.58*(1-smooth(.06,.6,t)));
         }
      });
      ctx.submitTranslucentQuads((pose,vc)->{
         int i=0;
         for(TerrainShard s:primaryShards) {
            double f=s.phase(), a=i*2.399963+sec*(.62+f*.4);
            double r,h,alpha,tilt=1;
            if(i<220) {
               // Fibonacci sphere opens into a falling shower.
               double v=(i+.5)/110-1;
               double k=smooth(0,.075,t)*(1.48+.09*Math.sin(sec*4+f*TAU));
               double dt=Math.max(0,sec-5.45-f*.95);
               r=k*Math.sqrt(1-v*v)+dt*(.62+f);
               h=1.55+k*v+dt*(1+f)-.98*dt*dt;
               alpha=1-smooth(.55,.72,t);
            } else if(i<420) {
               r=wave*(.22+.78*Math.sqrt(f));
               a=i*2.399963+.23*Math.min(sec,1.8);
               double fall=Math.max(0,sec-.52*f);
               h=(1+f)*Math.exp(-fall*1.7)+.04;
               tilt=Math.exp(-fall*1.7);
               alpha=1-smooth(.33,.61,t);
            } else {
               r=2.09+.34*f;
               h=.13+.34*Math.pow(Math.sin(sec*2+i),2);
               alpha=seal*fade;
            }
            i++;
            if(alpha<.01) continue;
            double dx=r*Math.cos(a),dz=r*Math.sin(a);
            if(h<.55) {
               double ground=terrain.floor(dx,dz,.55,-1.25);
               if(!Double.isFinite(ground)) continue;
               h=Math.max(ground+.034,h+ground*(1-smooth(.1,.55,h)));
            }
            double rx=tilt*Math.sin(sec*4+s.rx0()),rz=tilt*Math.cos(sec*3+s.rz0());
            SimPose p=new SimPose(x+dx,y+h,z+dz,rx,a,rz,false);
            petal(pose.pose(),vc,p,s,rx,a+tilt*sec,rz,alpha);
         }
      });
   }

   // 11. SLASH (Blade-Draw Glint + 3 High-Res Katana Crescent Arcs + Spatial Severance Flash + 80 Sparks)
   // =========================================================================
   private void renderSlash(EffectRenderContext ctx, double ox, double oy, double oz, double t, double sec) {
      // 6 rapid criss-crossing anime dimensional katana slashes!
      double[] slashTimes = {0.03, 0.09, 0.15, 0.21, 0.27, 0.33};
      double[] slashTilts = {0.48, -0.58, 0.14, 0.92, -0.88, 0.02};
      double[] slashYaws = {
         this.yaw + 0.30, this.yaw - 0.65, this.yaw + 1.15,
         this.yaw - 1.25, this.yaw + 0.78, this.yaw - 0.18
      };
      ctx.submitQuads((pose,vc)->{
         for(int k=0;k<slashTimes.length;k++) {
            double u=(t-slashTimes[k])/.22;
            if(u<=0 || u>=.68) continue;
            double y=oy+height*(0.30 + (k % 3) * 0.18);
            EffectModels.blade(pose.pose(),vc,ox,y,oz,slashYaws[k],slashTilts[k],-1.45+2.90*Math.min(1,u*2.8),
               (k==5?2.15:1.55)*(.78+.46*u),smooth(0,.08,u)*(1-smooth(.38,.68,u)), k % 2 == 0 ? primaryRgb : 0x67E8F9);
         }
      });
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         // Initial iaido blade-draw flash star
         if (t < 0.09) {
            double gFade = (1.0 - t / 0.09);
            KillMeshHelper.emitDiamond(mat, vc, ox, oy + this.height * 0.55, oz, 0.42 * gFade, 0.06, argb(0xFFFFFF, gFade * 0.95));
            KillMeshHelper.emitDiamond(mat, vc, ox, oy + this.height * 0.55, oz, 0.06, 0.42 * gFade, argb(this.primaryRgb, gFade * 0.90));
         }
         for (int k = 0; k < slashTimes.length; k++) {
            double local = (t - slashTimes[k]) / 0.22;
            if (local < 0.0 || local > 1.0) {
               continue;
            }
            double alpha = smooth(0.0, 0.14, local) * (1.0 - smooth(0.35, 1.0, local));
            double radius = (k == 5 ? 2.15 : 1.55) * (0.78 + 0.46 * local);
            double cy = oy + this.height * (0.30 + (k % 3) * 0.18);
            int segs = 24;
            double startAng = -1.45;
            double sweep = 2.90 * Math.min(1.0, local * 2.8);
            double cosY = Math.cos(slashYaws[k]);
            double sinY = Math.sin(slashYaws[k]);
            double cosT = Math.cos(slashTilts[k]);
            double sinT = Math.sin(slashTilts[k]);
            int bladeAccent = k == 5 ? 0xFFF2F6 : (k % 2 == 0 ? this.primaryRgb : 0x67E8F9);
            for (int j = 0; j < segs; j++) {
               double a0 = startAng + sweep * (j / (double) segs);
               double a1 = startAng + sweep * ((j + 1) / (double) segs);
               double taper0 = Math.sin(Math.PI * (j / (double) segs));
               double taper1 = Math.sin(Math.PI * ((j + 1) / (double) segs));
               double w0 = 0.28 * taper0;
               double w1 = 0.28 * taper1;
               Vec3 p0i = rotSlash(Math.cos(a0) * (radius - w0), 0.0, Math.sin(a0) * (radius - w0), cosY, sinY, cosT, sinT);
               Vec3 p0o = rotSlash(Math.cos(a0) * (radius + w0), 0.0, Math.sin(a0) * (radius + w0), cosY, sinY, cosT, sinT);
               Vec3 p1o = rotSlash(Math.cos(a1) * (radius + w1), 0.0, Math.sin(a1) * (radius + w1), cosY, sinY, cosT, sinT);
               Vec3 p1i = rotSlash(Math.cos(a1) * (radius - w1), 0.0, Math.sin(a1) * (radius - w1), cosY, sinY, cosT, sinT);
               int coreCol = argb(0xFFFFFF, alpha);
               int edgeCol = argb(bladeAccent, alpha * 0.90);
               KillMeshHelper.vtx(mat, vc, ox + p0i.x, cy + p0i.y, oz + p0i.z, edgeCol);
               KillMeshHelper.vtx(mat, vc, ox + p0o.x, cy + p0o.y, oz + p0o.z, coreCol);
               KillMeshHelper.vtx(mat, vc, ox + p1o.x, cy + p1o.y, oz + p1o.z, coreCol);
               KillMeshHelper.vtx(mat, vc, ox + p1i.x, cy + p1i.y, oz + p1i.z, edgeCol);
            }
         }
         // Lingering glowing spatial severance cut-lines through target space
         if (t > 0.10 && t < 0.78) {
            double lineFade = smooth(0.10, 0.20, t) * (1.0 - smooth(0.42, 0.78, t));
            for (int k = 0; k < slashTimes.length; k++) {
               double cy = oy + this.height * (0.30 + (k % 3) * 0.18);
               double cosY = Math.cos(slashYaws[k]);
               double sinY = Math.sin(slashYaws[k]);
               double cosT = Math.cos(slashTilts[k]);
               double sinT = Math.sin(slashTilts[k]);
               Vec3 pA = rotSlash(-1.85, 0.0, 0.0, cosY, sinY, cosT, sinT);
               Vec3 pB = rotSlash(1.85, 0.0, 0.0, cosY, sinY, cosT, sinT);
               KillMeshHelper.emitBeam(
                  mat, vc,
                  ox + pA.x, cy + pA.y, oz + pA.z,
                  ox + pB.x, cy + pB.y, oz + pB.z,
                  0.019 * lineFade, argb(k == 5 ? 0xFFFFFF : (k % 2 == 0 ? this.primaryRgb : 0x67E8F9), lineFade * 0.92)
               );
            }
         }
      });

      if (t >= 0.34) {
         double uAfter = (t - 0.34) / 0.66;
         double dtAfter = sec - 0.34 * (this.mode.durationNanos * 1.0E-9);
         if (uAfter < 0.35) {
            double p = uAfter / 0.35;
            ctx.submitEmissiveTexture(KillEffectTextures.SHOCKWAVE_RING, (pose, vc) ->
               KillMeshHelper.emitTiltedTexturedDisk(pose, vc, ox, oy + this.height * 0.5, oz, 0.4 + p * 2.8, sec * 2.2, 0.15, -0.10, this.primaryRgb, (1.0 - p) * 0.85)
            );
         }
         double fade = 1.0 - smooth(0.70, 1.0, uAfter);
         if (fade > 0.01) {
            ctx.submitEnergyQuads((pose, vc) -> {
               Matrix4f mat = pose.pose();
               for (TerrainShard s : this.primaryShards) {
                  SimPose p = KillMeshHelper.simulateAt(s, dtAfter, ox, oy, oz, this.terrain, 12.0, 0.45, 0.78);
                  double trail=p.settled()?0:.027*Math.exp(-dtAfter*1.3);
                  int heat=KillMeshHelper.mixRgb(0xFFF7CF,s.rgb(),smooth(0,.35,dtAfter));
                  if(trail>0) KillMeshHelper.emitBeam(mat,vc,p.x(),p.y(),p.z(),
                     p.x()-s.vx()*trail,p.y()-(s.vy()-12*dtAfter)*trail,p.z()-s.vz()*trail,.012,argb(heat,fade*.82));
                  KillMeshHelper.emitDiamond(mat,vc,p.x(),p.y(),p.z(),.018,.021,argb(heat,fade*(1-smooth(.36,1.35,dtAfter))));
               }
            });
         }
      }
   }

   private static Vec3 rotSlash(double x, double y, double z, double cosY, double sinY, double cosT, double sinT) {
      double y1 = y * cosT - z * sinT;
      double z1 = y * sinT + z * cosT;
      double x2 = x * cosY + z1 * sinY;
      double z2 = -x * sinY + z1 * cosY;
      return new Vec3(x2, y1, z2);
   }

   // =========================================================================
   // 12. SHATTER (Crystalline Prism + Stress Cracks + Fresnel Dome -> 120 Specular Glass Shards)
   // =========================================================================
   private void renderShatter(EffectRenderContext ctx, double ox, double oy, double oz, double t, double sec) {
      final double breakT = 0.22;
      if (t < breakT) {
         double p = t / breakT;
         double alpha = smooth(0.0, 0.40, p) * 0.74;
         double jitter = p > 0.45 ? Math.sin(sec * 120.0) * 0.025 : 0.0;
         ctx.submitTranslucentQuads((pose, vc) -> {
            Matrix4f mat = pose.pose();
            KillMeshHelper.emitHexCrystal(
               mat, vc, ox + jitter, oy + this.height * 0.48, oz - jitter,
               this.width * 0.76, this.height * 0.48, this.height * 0.26,
               0.02, this.yaw, -0.02, this.primaryRgb, 0xFFFFFF, alpha, 72.0, 0.90, 1.0
            );
         });
         if (p > 0.35) {
            double crackFrac = smooth(0.35, 1.0, p);
            double rW = this.width * 0.80;
            ctx.submitEnergyQuads((pose, vc) -> {
               Matrix4f mat = pose.pose();
               for (int c = 0; c < 18; c++) {
                  double ca = c * (TAU / 18.0) + this.yaw;
                  double x0 = ox + Math.cos(ca) * rW;
                  double z0 = oz + Math.sin(ca) * rW;
                  double y0 = oy + this.height * (0.12 + (c % 5) * 0.19);
                  double ca2 = ca + (c % 2 == 0 ? 0.46 : -0.40) * crackFrac;
                  double x1 = ox + Math.cos(ca2) * (rW + 0.04);
                  double z1 = oz + Math.sin(ca2) * (rW + 0.04);
                  double y1 = y0 + (c % 2 == 0 ? 0.44 : -0.34) * crackFrac;
                  KillMeshHelper.emitBeam(mat, vc, x0, y0, z0, x1, y1, z1, 0.022, argb(0xFFFFFF, 0.95 * crackFrac));
               }
            });
         }
         return;
      }

      double uAfter = (t - breakT) / (1.0 - breakT);
      double dtAfter = sec - breakT * (this.mode.durationNanos * 1.0E-9);
      double fade = 1.0 - smooth(0.68, 1.0, uAfter);
      if (fade <= 0.01) {
         return;
      }
      if (uAfter < 0.32) {
         double p = uAfter / 0.32;
         ctx.submitEmissiveTexture(KillEffectTextures.SHOCKWAVE_RING, (pose, vc) ->
            KillMeshHelper.emitGroundDecal(pose, vc, ox, oy + 0.04, oz, 0.4 + p * 3.1, dtAfter * 1.4, this.primaryRgb, (1.0 - p) * 0.88)
         );
         ctx.submitTranslucentQuads((pose, vc) ->
            KillMeshHelper.emitFresnelDome(pose.pose(), vc, ox, oy + this.height * 0.35, oz, 0.3 + Math.pow(p, 0.55) * 2.4, 8, 16, 0xE6FBFF, (1.0 - p) * 0.55)
         );
      }
      ctx.submitTranslucentQuads((pose, vc) -> {
         Matrix4f mat = pose.pose();
         for (TerrainShard s : this.primaryShards) {
            SimPose p = KillMeshHelper.simulateAt(s, dtAfter, ox, oy, oz, this.terrain, 14.5, 0.42, 0.78);
            EffectModels.glass(mat,vc,p,s,fade);
         }
      });
      // Sunlight glint sparkles on flying shards
      if (uAfter < 0.65) {
         double glintFade = (1.0 - uAfter / 0.65) * fade;
         ctx.submitEnergyQuads((pose, vc) -> {
            Matrix4f mat = pose.pose();
            for (int i = 0; i < this.primaryShards.size(); i += 4) {
               TerrainShard s = this.primaryShards.get(i);
               SimPose p = KillMeshHelper.simulateAt(s, dtAfter, ox, oy, oz, this.terrain, 14.5, 0.42, 0.78);
               double flash = Math.max(0.0, Math.sin(sec * 18.0 + s.phase() * TAU));
               if (flash > 0.35) {
                  KillMeshHelper.emitDiamond(mat, vc, p.x(), p.y(), p.z(), 0.045 * flash, 0.085 * flash, argb(0xFFFFFF, glintFade * flash));
               }
            }
         });
      }
   }
}
