package dev.nevervisuals.implement.features.modules.effects.killeffects;

import dev.nevervisuals.api.system.sound.SoundManager;
import dev.nevervisuals.base.util.entity.VisibleUtils;
import java.util.List;
import java.util.Random;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;

final class ParticleEffect {
   private final Vec3 origin;
   private final double feetOffset;
   private final float height;
   private final double yaw;
   private final KillEffectMode mode;
   private final float volume;
   private final Random random = new Random();
   private final ShahedFlight shahedFlight;
   private final ShahedScar shahedScar;
   private final boolean shahedFromLeft;
   private final ShahedAudio shahedAudio;
   private final ShahedEmbers shahedEmbers;
   private final LivingEntity hiddenTarget;
   private final long hiddenUntilNanos;
   private final ShahedVisual shahedVisual;
   private final EntityVisual entityVisual;
   private final GhostPlayerSprite ghostSprite;
   private final EnergyVisual energyVisual;
   private final CustomKillVisual customKillVisual;
   private final String victimName;
   private final int primaryRgb;

   private int age;
   private final long startedAtNanos;
   private boolean soundStarted;
   private boolean stage1Done;
   private boolean stage2Done;

   ParticleEffect(
      ClientLevel world,
      LivingEntity target,
      Vec3 pos,
      Vec3 viewerPos,
      EffectConfig cfg,
      ShahedSurface surface,
      ShahedGround ground,
      double shahedSeed,
      double ambient,
      EntityVisual entityVisual,
      GhostPlayerSprite ghostSprite,
      EntitySnapshot shahedTargetSnapshot,
      long nowNanos
   ) {
      this.origin = surface == null ? pos : surface.origin();
      this.feetOffset = pos.y - this.origin.y;
      float rawHeight = target != null ? target.getBbHeight() : 1.8F;
      float rawWidth = target != null ? target.getBbWidth() : 0.6F;
      this.height = Math.max(0.35F, rawHeight);
      this.yaw = target != null ? Math.toRadians(target.getYRot()) : 0.0;
      this.mode = cfg.mode();
      this.volume = cfg.sounds() ? cfg.volume() : 0.0F;
      EntityDimensions standingDims = target != null ? target.getDimensions(Pose.STANDING) : null;

      if (this.mode == KillEffectMode.SHAHED) {
         this.shahedFromLeft = this.random.nextBoolean();
         this.shahedFlight = new ShahedFlight(
            viewerPos.subtract(this.origin),
            standingDims == null ? rawHeight : standingDims.width(),
            this.shahedFromLeft
         );
      } else {
         this.shahedFromLeft = false;
         this.shahedFlight = null;
      }

      ShahedTargetVisual targetVisual = shahedTargetSnapshot == null || this.shahedFlight == null
         ? null
         : ShahedTargetVisual.create(
            shahedTargetSnapshot,
            pos.subtract(this.origin),
            this.shahedFlight,
            standingDims == null ? (target != null ? target.getEyeHeight() : 1.62F) : standingDims.eyeHeight()
         );

      this.shahedScar = ground.contacts().isEmpty() ? null : new ShahedScar(ground.contacts());
      this.hiddenTarget = (entityVisual != null || ghostSprite != null || targetVisual != null) ? target : null;
      this.hiddenUntilNanos = this.mode == KillEffectMode.SHAHED ? ShahedTiming.END_NANOS : this.mode.durationNanos;
      ShahedDebrisTerrain debrisTerrain = this.mode == KillEffectMode.SHAHED ? null : new ShahedDebrisTerrain(world, this.origin);
      this.energyVisual = this.mode == KillEffectMode.LIGHTNING
         ? new EnergyVisual(this.mode, this.origin, rawHeight, cfg.primaryColor(), debrisTerrain, nowNanos)
         : null;
      this.entityVisual = entityVisual;
      this.ghostSprite = ghostSprite;
      this.primaryRgb = cfg.primaryColor();
      this.victimName = target != null ? VisibleUtils.getDisplayName(target) : "";
      Identifier victimSkin = target instanceof AbstractClientPlayer acp && acp.getSkin() != null && acp.getSkin().body() != null
         ? acp.getSkin().body().texturePath()
         : null;
      double viewYaw = Math.atan2(viewerPos.x - this.origin.x, viewerPos.z - this.origin.z);
      this.customKillVisual = (this.mode != KillEffectMode.SHAHED && this.mode != KillEffectMode.SPIRIT)
         ? new CustomKillVisual(
            this.mode,
            this.origin,
            this.feetOffset,
            rawHeight,
            rawWidth,
            this.mode == KillEffectMode.BALLOON || this.mode == KillEffectMode.BUS ? viewYaw : this.yaw,
            viewYaw,
            cfg.primaryColor(),
            cfg.accentColor(),
            cfg.starBurst(),
            cfg.starColorRgb(),
            victimSkin,
            ambient,
            debrisTerrain,
            nowNanos
         )
         : null;
      this.startedAtNanos = nowNanos;
      if (this.mode != KillEffectMode.SHAHED && this.volume > 0.0F) {
         this.soundStarted = true;
         this.startSound(world);
      }

      if (this.shahedFlight == null) {
         this.shahedVisual = null;
         this.shahedAudio = null;
         this.shahedEmbers = null;
      } else {
         ShahedDebrisTerrain terrain = new ShahedDebrisTerrain(world, this.origin);
         ShahedFlight.Frame impactFrame = this.shahedFlight.frame(ShahedTiming.IMPACT_NANOS, shahedSeed);
         List<ShahedFragment.Path> fragments = ShahedFragment.split(impactFrame, shahedSeed, terrain);
         boolean hasGround = surface != null && surface.block() != null;
         Vec3 impactPt = this.shahedFlight.impactPoint();
         Vec3 retreat = this.shahedFlight.retreatDirection();
         ShahedBlast blast = ShahedBlast.create(impactPt, shahedSeed, ambient, hasGround, fragments, Math.atan2(retreat.z, retreat.x));
         this.shahedVisual = new ShahedVisual(
            this.origin,
            this.shahedFlight,
            this.startedAtNanos,
            shahedSeed,
            cfg.shahedGray(),
            ambient,
            ground.cells(),
            targetVisual,
            fragments,
            blast
         );
         this.shahedAudio = new ShahedAudio(this.origin, viewerPos, fragments, this.volume);
         this.shahedEmbers = new ShahedEmbers(impactPt, hasGround ? terrain : null, shahedSeed);
      }
   }

   boolean tick(ClientLevel world) {
      long elapsed = System.nanoTime() - this.startedAtNanos;
      if (elapsed >= this.mode.durationNanos) {
         this.clear(world);
         return true;
      }
      double p = (double) elapsed / this.mode.durationNanos;
      double sec = elapsed * 1.0E-9;
      if (!this.soundStarted) {
         this.soundStarted = true;
         this.startSound(world);
      }

      switch (this.mode) {
         case LIGHTNING -> {
            if (!this.stage1Done && p >= 0.18 && this.volume > 0.0F) {
               this.stage1Done = true;
               EffectAudio.playSpatial(this.origin, SoundEvents.LIGHTNING_BOLT_THUNDER, this.volume, 0.85F, 0.78F);
               EffectAudio.playSpatial(this.origin, SoundEvents.TRIDENT_THUNDER.value(), this.volume, 0.55F, 1.65F);
            }
            if (sec < 0.70 && this.age % 2 == 0) {
               this.emit(world, ParticleTypes.ELECTRIC_SPARK, (this.random.nextDouble() - 0.5) * 1.1, 0.2 + this.random.nextDouble() * this.height, (this.random.nextDouble() - 0.5) * 1.1, (this.random.nextDouble() - 0.5) * 0.16, 0.05 + this.random.nextDouble() * 0.14, (this.random.nextDouble() - 0.5) * 0.16);
               if (this.age % 3 == 0) {
                  this.emit(world, ParticleTypes.CAMPFIRE_COSY_SMOKE, (this.random.nextDouble() - 0.5) * 0.6, 0.14, (this.random.nextDouble() - 0.5) * 0.6, 0.0, 0.04, 0.0);
               }
            }
         }
         case BUS -> {
            if (!stage1Done && sec >= 1.26 && volume > 0) {
               stage1Done = true;
               EffectAudio.playSpatial(origin, SoundEvents.IRON_DOOR_OPEN, volume, .8F, .76F);
            }
            if (!stage2Done && sec >= 4.88 && volume > 0) {
               stage2Done = true;
               EffectAudio.playSpatial(origin, SoundEvents.IRON_DOOR_CLOSE, volume, .9F, .72F);
               EffectAudio.playSpatial(origin, SoundEvents.MINECART_RIDING, volume, .6F, .85F);
            }
         }
         case SPIRIT -> {
            if (p < 0.72 && this.age % 3 == 0) {
               double rise = Math.pow(p, 0.85) * 3.2;
               this.emit(world, ParticleTypes.SOUL, (this.random.nextDouble() - 0.5) * 0.45, rise + 0.5, (this.random.nextDouble() - 0.5) * 0.45, 0.0, 0.025, 0.0);
            }
         }
         case GRAVE -> {
            if (!this.stage1Done && p >= 0.22) {
               this.stage1Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundEvents.ANVIL_PLACE, this.volume, 0.95F, 0.82F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.DEEPSLATE_BREAK, this.volume, 1.0F, 0.75F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.NOTE_BLOCK_BELL.value(), this.volume, 0.85F, 0.65F);
               }
               for (int i = 0; i < 12; i++) {
                  double a = Math.PI * 2.0 * i / 12.0;
                  this.emit(world, ParticleTypes.CAMPFIRE_COSY_SMOKE, Math.cos(a) * 0.45, 0.14, Math.sin(a) * 0.45, Math.cos(a) * 0.08, 0.04, Math.sin(a) * 0.08);
               }
            }
         }
         case TRAIN -> {
            if (!this.stage1Done && p >= 0.24) {
               this.stage1Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundEvents.MINECART_RIDING, this.volume, 1.0F, 0.85F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.NOTE_BLOCK_BASS.value(), this.volume, 0.95F, 0.62F);
               }
            }
            if (!this.stage2Done && p >= TrainScene.IMPACT_T) {
               this.stage2Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundEvents.ANVIL_LAND, this.volume, 1.0F, 0.70F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.GENERIC_EXPLODE.value(), this.volume, 0.85F, 0.92F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.IRON_DOOR_CLOSE, this.volume, 0.90F, 0.68F);
               }
               for (int i = 0; i < 14; i++) {
                  double a = Math.PI * 2.0 * i / 14.0;
                  this.emit(world, ParticleTypes.CRIT, Math.cos(a) * 0.35, 0.45, Math.sin(a) * 0.35, Math.cos(a) * 0.22, 0.16, Math.sin(a) * 0.22);
               }
            }
         }
         case TOILET -> {
            if (!this.stage1Done && p >= ToiletScene.PLUNGE_T) {
               this.stage1Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundManager.TRINKET_BUBBLE, this.volume, 1.25F, 0.90F);
                  EffectAudio.playSpatial(this.origin, SoundManager.TRINKET_SQUISH, this.volume, 1.0F, 0.85F);
               }
            }
            if (!this.stage2Done && p >= ToiletScene.FLUSH_START_T) {
               this.stage2Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundEvents.BREEZE_WHIRL, this.volume, 0.95F, 1.22F);
                  EffectAudio.playSpatial(this.origin, SoundManager.TRINKET_BUBBLE, this.volume, 1.0F, 1.35F);
               }
            }
         }
         case BURN -> {
            if (!this.stage1Done && p >= 0.24 && this.volume > 0.0F) {
               this.stage1Done = true;
               EffectAudio.playSpatial(this.origin, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, this.volume, 1.00F, 0.95F);
               EffectAudio.playSpatial(this.origin, SoundEvents.CAMPFIRE_CRACKLE, this.volume, 1.00F, 1.00F);
            }
            if (!this.stage2Done && p >= 0.65 && this.volume > 0.0F) {
               this.stage2Done = true;
               EffectAudio.playSpatial(this.origin, SoundEvents.FIRE_EXTINGUISH, this.volume, 0.65F, 1.15F);
            }
            if (p < 0.82) {
               if (this.age % 2 == 0) {
                  this.emit(world, ParticleTypes.FLAME, (this.random.nextDouble() - 0.5) * 0.95, 0.15 + this.random.nextDouble() * 0.8, (this.random.nextDouble() - 0.5) * 0.95, 0.0, 0.05 + this.random.nextDouble() * 0.04, 0.0);
                  this.emit(world, ParticleTypes.WHITE_ASH, (this.random.nextDouble() - 0.5) * 1.2, 0.3 + this.random.nextDouble() * 1.3, (this.random.nextDouble() - 0.5) * 1.2, 0.02, 0.03, 0.01);
               }
               if (p < 0.32 && this.age % 2 == 0) {
                  this.emit(world, ParticleTypes.LAVA, (this.random.nextDouble() - 0.5) * 0.6, 0.25, (this.random.nextDouble() - 0.5) * 0.6, (this.random.nextDouble() - 0.5) * 0.16, 0.13, (this.random.nextDouble() - 0.5) * 0.16);
               }
               if (this.age % 3 == 0) {
                  this.emit(world, ParticleTypes.LARGE_SMOKE, (this.random.nextDouble() - 0.5) * 0.65, 0.4 + p * 1.5, (this.random.nextDouble() - 0.5) * 0.65, 0.015, 0.06, 0.01);
               }
            }
         }
         case FREEZE -> {
            if (!this.stage1Done && p >= 0.20) {
               this.stage1Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundEvents.GLASS_HIT, this.volume, 1.25F, 1.40F);
                  EffectAudio.playSpatial(this.origin, SoundManager.TRINKET_GLASS, this.volume, 0.95F, 1.25F);
               }
            }
            if (!this.stage2Done && p >= 0.38) {
               this.stage2Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundEvents.GLASS_BREAK, this.volume, 1.55F, 0.95F);
                  EffectAudio.playSpatial(this.origin, SoundManager.TRINKET_GLASS, this.volume, 1.20F, 0.88F);
               }
            }
         }
         case BALLOON -> {
            if (!this.stage1Done && p >= 0.64) {
               this.stage1Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundManager.TRINKET_POP, this.volume, 1.55F, 1.15F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.FIREWORK_ROCKET_BLAST, this.volume, 1.30F, 1.55F);
               }
               for (int i = 0; i < 10; i++) {
                  double a = Math.PI * 2.0 * i / 10.0;
                  this.emit(world, ParticleTypes.CLOUD, Math.cos(a) * 0.2, 6.72, Math.sin(a) * 0.2, Math.cos(a) * 0.14, (this.random.nextDouble() - 0.5) * 0.12, Math.sin(a) * 0.14);
               }
            }
         }
         case SINGULARITY -> {
            if (p < 0.74 && this.age % 2 == 0) {
               double ang = this.random.nextDouble() * Math.PI * 2.0;
               double rad = 1.6 + this.random.nextDouble() * 1.5;
               this.emit(world, ParticleTypes.REVERSE_PORTAL, Math.cos(ang) * rad, this.height * 0.65 + (this.random.nextDouble() - 0.5) * 1.1, Math.sin(ang) * rad, -Math.cos(ang) * 0.18, 0.0, -Math.sin(ang) * 0.18);
            }
            if (!this.stage1Done && p >= 0.36) {
               this.stage1Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), this.volume, 1.0F, 0.88F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.BREEZE_INHALE, this.volume, 0.95F, 0.68F);
               }
            }
            if (!this.stage2Done && p >= 0.74) {
               this.stage2Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundEvents.GENERIC_EXPLODE.value(), this.volume, 1.0F, 0.58F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.LIGHTNING_BOLT_THUNDER, this.volume, 0.85F, 0.62F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), this.volume, 1.0F, 0.65F);
               }
               for (int i = 0; i < 16; i++) {
                  double a = Math.PI * 2.0 * i / 16.0;
                  this.emit(world, ParticleTypes.END_ROD, 0.0, this.height * 0.65, 0.0, Math.cos(a) * 0.25, (this.random.nextDouble() - 0.5) * 0.18, Math.sin(a) * 0.25);
               }
            }
         }
         case PIANO -> {
            if (!this.stage1Done && p >= 0.28) {
               this.stage1Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundEvents.ANVIL_LAND, this.volume, 1.0F, 0.62F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.ANVIL_DESTROY, this.volume, 0.85F, 0.72F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.CHERRY_WOOD_BREAK, this.volume, 1.0F, 0.70F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.NOTE_BLOCK_BASS.value(), this.volume, 1.0F, 0.50F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.NOTE_BLOCK_PLING.value(), this.volume, 0.95F, 0.55F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.NOTE_BLOCK_PLING.value(), this.volume, 0.90F, 0.68F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.NOTE_BLOCK_PLING.value(), this.volume, 0.85F, 0.85F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.NOTE_BLOCK_BELL.value(), this.volume, 0.80F, 1.12F);
               }
               for (int i = 0; i < 14; i++) {
                  double a = Math.PI * 2.0 * i / 14.0;
                  this.emit(world, ParticleTypes.CAMPFIRE_COSY_SMOKE, Math.cos(a) * 0.75, 0.12, Math.sin(a) * 0.75, Math.cos(a) * 0.10, 0.04, Math.sin(a) * 0.10);
               }
               for (int i = 0; i < 8; i++) {
                  this.emit(world, ParticleTypes.NOTE, (this.random.nextDouble() - 0.5) * 1.2, 0.7 + this.random.nextDouble() * 0.6, (this.random.nextDouble() - 0.5) * 1.2, i * 0.14, 0.08, 0.0);
               }
            }
            if (!this.stage2Done && p >= 0.44) {
               this.stage2Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundEvents.NOTE_BLOCK_PLING.value(), this.volume, 0.75F, 1.45F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.NETHER_WOOD_BREAK, this.volume, 0.80F, 0.95F);
               }
            }
         }
         case METEOR -> {
            if (p < 0.38) {
               double u = p / 0.38;
               double my = 18.0 * (1.0 - u * u) + 0.6;
               double mx = 4.2 * (1.0 - u);
               double mz = 2.4 * (1.0 - u);
               this.emit(world, ParticleTypes.FLAME, mx, my, mz, (this.random.nextDouble() - 0.5) * 0.16, 0.09, (this.random.nextDouble() - 0.5) * 0.16);
               this.emit(world, ParticleTypes.LARGE_SMOKE, mx, my + 0.35, mz, (this.random.nextDouble() - 0.5) * 0.08, 0.06, (this.random.nextDouble() - 0.5) * 0.08);
            } else if (!this.stage1Done) {
               this.stage1Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundEvents.GENERIC_EXPLODE.value(), this.volume, 1.0F, 0.55F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.DRAGON_FIREBALL_EXPLODE, this.volume, 1.0F, 0.72F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.LIGHTNING_BOLT_THUNDER, this.volume, 0.95F, 0.75F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.BASALT_BREAK, this.volume, 1.0F, 0.68F);
               }
               for (int i = 0; i < 20; i++) {
                  double a = Math.PI * 2.0 * i / 20.0;
                  this.emit(world, ParticleTypes.LAVA, Math.cos(a) * 0.45, 0.4, Math.sin(a) * 0.45, Math.cos(a) * 0.24, 0.26, Math.sin(a) * 0.24);
                  this.emit(world, ParticleTypes.CAMPFIRE_COSY_SMOKE, Math.cos(a) * 0.95, 0.2, Math.sin(a) * 0.95, Math.cos(a) * 0.14, 0.06, Math.sin(a) * 0.14);
               }
            } else if (!this.stage2Done && p >= 0.56) {
               this.stage2Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundEvents.DEEPSLATE_BREAK, this.volume, 0.95F, 0.80F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.CAMPFIRE_CRACKLE, this.volume, 0.90F, 0.95F);
               }
            }
         }
         case TORNADO -> {
            if (!this.stage1Done && p >= 0.25 && this.volume > 0.0F) {
               this.stage1Done = true;
               EffectAudio.playSpatial(this.origin, SoundEvents.BREEZE_WHIRL, this.volume, 1.0F, 0.95F);
               EffectAudio.playSpatial(this.origin, SoundEvents.BREEZE_SHOOT, this.volume, 0.90F, 0.72F);
               EffectAudio.playSpatial(this.origin, SoundEvents.DEEPSLATE_BREAK, this.volume, 0.75F, 0.85F);
            }
            if (!this.stage2Done && p >= 0.55 && this.volume > 0.0F) {
               this.stage2Done = true;
               EffectAudio.playSpatial(this.origin, SoundEvents.BREEZE_WHIRL, this.volume, 0.95F, 0.82F);
               EffectAudio.playSpatial(this.origin, SoundEvents.ENDER_DRAGON_FLAP, this.volume, 0.80F, 0.85F);
               EffectAudio.playSpatial(this.origin, SoundEvents.CHERRY_WOOD_BREAK, this.volume, 0.70F, 0.90F);
            }
            if (p < 0.90 && this.age % 2 == 0) {
               double h = this.random.nextDouble() * 5.0;
               double r = 0.30 + (h / 5.0) * 1.45;
               double a = sec * 9.5 + h * 1.4;
               this.emit(world, ParticleTypes.CLOUD, Math.cos(a) * r, h + 0.15, Math.sin(a) * r, -Math.sin(a) * 0.18, 0.09, Math.cos(a) * 0.18);
               if (this.age % 3 == 0) {
                  this.emit(world, ParticleTypes.CAMPFIRE_COSY_SMOKE, Math.cos(a) * 0.6, 0.15, Math.sin(a) * 0.6, -Math.sin(a) * 0.12, 0.03, Math.cos(a) * 0.12);
               }
            }
         }
         case SAKURA -> {
            if (!this.stage1Done && p >= 0.22 && this.volume > 0.0F) {
               this.stage1Done = true;
               EffectAudio.playSpatial(this.origin, SoundEvents.AMETHYST_BLOCK_RESONATE, this.volume, 0.90F, 1.25F);
               EffectAudio.playSpatial(this.origin, SoundEvents.NOTE_BLOCK_CHIME.value(), this.volume, 0.90F, 1.18F);
            }
            if (!this.stage2Done && p >= 0.48 && this.volume > 0.0F) {
               this.stage2Done = true;
               EffectAudio.playSpatial(this.origin, SoundEvents.NOTE_BLOCK_BELL.value(), this.volume, 0.85F, 1.33F);
               EffectAudio.playSpatial(this.origin, SoundEvents.NOTE_BLOCK_CHIME.value(), this.volume, 0.85F, 1.50F);
            }
            if (p < 0.88 && this.age % 2 == 0) {
               double r = 0.35 + this.random.nextDouble() * 1.75;
               double a = this.random.nextDouble() * Math.PI * 2.0;
               this.emit(world, ParticleTypes.CHERRY_LEAVES, Math.cos(a) * r, 0.4 + this.random.nextDouble() * 2.3, Math.sin(a) * r, (this.random.nextDouble() - 0.5) * 0.05, 0.025, (this.random.nextDouble() - 0.5) * 0.05);
               if (this.age % 4 == 0) {
                  this.emit(world, ParticleTypes.END_ROD, Math.cos(a) * r * 0.7, 0.5 + this.random.nextDouble() * 1.8, Math.sin(a) * r * 0.7, 0.0, 0.02, 0.0);
               }
            }
         }
         case SLASH -> {
            if (!this.stage1Done && p >= 0.18) {
               this.stage1Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundEvents.PLAYER_ATTACK_SWEEP, this.volume, 1.0F, 1.50F);
               }
            }
            if (!this.stage2Done && p >= 0.34) {
               this.stage2Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundManager.KILL_SEVER, this.volume, 1.0F, 1.00F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.ANVIL_PLACE, this.volume, 0.85F, 1.85F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.TRIDENT_THUNDER.value(), this.volume, 0.70F, 1.65F);
               }
               for (int i = 0; i < 16; i++) {
                  double a = Math.PI * 2.0 * i / 16.0;
                  this.emit(world, ParticleTypes.CRIT, 0.0, this.height * 0.55, 0.0, Math.cos(a) * 0.28, (this.random.nextDouble() - 0.3) * 0.20, Math.sin(a) * 0.28);
               }
            }
         }
         case SHATTER -> {
            if (!this.stage1Done && p >= 0.22) {
               this.stage1Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundEvents.GLASS_BREAK, this.volume, 1.0F, 1.10F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.AMETHYST_CLUSTER_BREAK, this.volume, 1.0F, 1.25F);
                  EffectAudio.playSpatial(this.origin, SoundManager.TRINKET_GLASS, this.volume, 1.0F, 1.05F);
               }
               for (int i = 0; i < 16; i++) {
                  double a = Math.PI * 2.0 * i / 16.0;
                  this.emit(world, ParticleTypes.END_ROD, 0.0, this.height * 0.5, 0.0, Math.cos(a) * 0.22, 0.08 + this.random.nextDouble() * 0.16, Math.sin(a) * 0.22);
               }
            }
            if (!this.stage2Done && p >= 0.46) {
               this.stage2Done = true;
               if (this.volume > 0.0F) {
                  EffectAudio.playSpatial(this.origin, SoundEvents.AMETHYST_BLOCK_CHIME, this.volume, 0.90F, 1.55F);
                  EffectAudio.playSpatial(this.origin, SoundEvents.GLASS_BREAK, this.volume, 0.70F, 1.65F);
               }
            }
         }
         case SHAHED -> this.tickShahed(world, elapsed);
         default -> {
         }
      }

      this.age++;
      return false;
   }

   private void tickShahed(ClientLevel world, long elapsed) {
      if (elapsed < ShahedTiming.IMPACT_NANOS) {
         ShahedFlight.Frame frame = this.shahedFlight.frame(elapsed, this.shahedVisual.phase());
         Vec3 fwd = frame.forward();
         Vec3 exhaust = frame.position().add(frame.rotate(new Vec3(-1.75, -0.08, 0.0)));
         this.emit(world, ParticleTypes.LARGE_SMOKE, exhaust.x, exhaust.y, exhaust.z, -fwd.x * 0.04, 0.02, -fwd.z * 0.04);
      } else {
         double tAfter = (elapsed - ShahedTiming.IMPACT_NANOS) * 1.0E-9;
         if (this.shahedAudio != null) {
            this.shahedAudio.tick(world, tAfter, this.random);
         }
         if (this.shahedEmbers != null) {
            this.shahedEmbers.tick(tAfter, (pOff, vel) -> this.emit(world, ParticleTypes.FLAME, pOff.x, pOff.y, pOff.z, vel.x, vel.y, vel.z));
         }
         if (this.shahedScar != null) {
            this.shahedScar.tick(world, tAfter);
         }
      }
   }

   private void startSound(ClientLevel world) {
      if (this.volume <= 0.0F) {
         return;
      }
      switch (this.mode) {
         case LIGHTNING -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.LIGHTNING_BOLT_THUNDER, this.volume, 1.00F, 1.10F);
            EffectAudio.playSpatial(this.origin, SoundEvents.LIGHTNING_BOLT_IMPACT, this.volume, 1.00F, 1.05F);
            EffectAudio.playSpatial(this.origin, SoundEvents.GENERIC_EXPLODE.value(), this.volume, 0.75F, 1.45F);
         }
         case BUS -> EffectAudio.playSpatial(origin, SoundEvents.MINECART_RIDING, volume, .6F, .7F);
         case SPIRIT -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.SOUL_ESCAPE.value(), this.volume, 0.78F, 1.08F);
         }
         case GRAVE -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.BASALT_BREAK, this.volume, 0.85F, 0.72F);
            EffectAudio.playSpatial(this.origin, SoundEvents.BREEZE_INHALE, this.volume, 0.65F, 0.78F);
         }
         case TRAIN -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.ANVIL_PLACE, this.volume, 0.80F, 1.35F);
            EffectAudio.playSpatial(this.origin, SoundEvents.NOTE_BLOCK_BELL.value(), this.volume, 0.90F, 0.88F);
         }
         case TOILET -> {
            EffectAudio.playSpatial(this.origin, SoundManager.TRINKET_POP, this.volume, 0.95F, 1.15F);
            EffectAudio.playSpatial(this.origin, SoundEvents.CHERRY_WOOD_BREAK, this.volume, 0.65F, 1.35F);
         }
         case BURN -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.FIRECHARGE_USE, this.volume, 1.00F, 0.75F);
            EffectAudio.playSpatial(this.origin, SoundEvents.BLAZE_SHOOT, this.volume, 0.95F, 0.85F);
            EffectAudio.playSpatial(this.origin, SoundEvents.GENERIC_EXPLODE.value(), this.volume, 0.65F, 1.35F);
         }
         case FREEZE -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.PLAYER_HURT_FREEZE, this.volume, 1.40F, 0.85F);
            EffectAudio.playSpatial(this.origin, SoundManager.TRINKET_GLASS, this.volume, 0.90F, 1.50F);
         }
         case BALLOON -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.WIND_CHARGE_BURST.value(), this.volume, 0.95F, 1.45F);
            EffectAudio.playSpatial(this.origin, SoundManager.TRINKET_BUBBLE, this.volume, 1.10F, 0.85F);
         }
         case SINGULARITY -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), this.volume, 1.00F, 0.52F);
            EffectAudio.playSpatial(this.origin, SoundEvents.BEACON_DEACTIVATE, this.volume, 0.90F, 0.65F);
            EffectAudio.playSpatial(this.origin, SoundManager.KILL_ABMISS, this.volume, 0.75F, 0.75F);
         }
         case PIANO -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.BREEZE_SHOOT, this.volume, 0.85F, 0.65F);
            EffectAudio.playSpatial(this.origin, SoundEvents.WIND_CHARGE_BURST.value(), this.volume, 0.90F, 0.60F);
         }
         case SHAHED -> {
            if (this.shahedAudio != null) {
               this.shahedAudio.flyby(this.shahedFromLeft ? SoundManager.KILL_SHAHED_LEFT : SoundManager.KILL_SHAHED_RIGHT);
            }
         }
         case METEOR -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.BLAZE_SHOOT, this.volume, 1.00F, 0.60F);
            EffectAudio.playSpatial(this.origin, SoundEvents.FIRECHARGE_USE, this.volume, 1.00F, 0.55F);
            EffectAudio.playSpatial(this.origin, SoundEvents.BREEZE_WHIRL, this.volume, 0.95F, 0.72F);
         }
         case TORNADO -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), this.volume, 1.00F, 0.65F);
            EffectAudio.playSpatial(this.origin, SoundEvents.BREEZE_WHIRL, this.volume, 1.00F, 0.78F);
         }
         case SAKURA -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.CHERRY_LEAVES_BREAK, this.volume, 0.95F, 1.15F);
            EffectAudio.playSpatial(this.origin, SoundEvents.AMETHYST_BLOCK_CHIME, this.volume, 1.00F, 1.10F);
            EffectAudio.playSpatial(this.origin, SoundEvents.NOTE_BLOCK_CHIME.value(), this.volume, 0.95F, 1.00F);
         }
         case SLASH -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.PLAYER_ATTACK_CRIT, this.volume, 1.00F, 1.40F);
            EffectAudio.playSpatial(this.origin, SoundEvents.PLAYER_ATTACK_SWEEP, this.volume, 1.00F, 1.25F);
         }
         case SHATTER -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.GLASS_HIT, this.volume, 1.00F, 1.55F);
            EffectAudio.playSpatial(this.origin, SoundEvents.AMETHYST_BLOCK_HIT, this.volume, 0.95F, 1.45F);
         }
         case COFFIN -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.NOTE_BLOCK_BASS.value(), this.volume, 1.00F, 0.78F);
            EffectAudio.playSpatial(this.origin, SoundEvents.NOTE_BLOCK_BELL.value(), this.volume, 0.95F, 1.15F);
            EffectAudio.playSpatial(this.origin, SoundEvents.NOTE_BLOCK_SNARE.value(), this.volume, 0.65F, 1.05F);
         }
         case END_PORTAL -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.END_PORTAL_FRAME_FILL, this.volume * 0.9F, 0.92F, 1.10F);
            EffectAudio.playSpatial(this.origin, SoundEvents.ENDERMAN_TELEPORT, this.volume, 0.85F, 1.05F);
            EffectAudio.playSpatial(this.origin, SoundEvents.END_PORTAL_SPAWN, this.volume * 0.45F, 0.95F, 1.05F);
         }
         case UFO -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.BEACON_ACTIVATE, this.volume * 0.85F, 1.15F, 1.35F);
            EffectAudio.playSpatial(this.origin, SoundEvents.AMETHYST_BLOCK_CHIME, this.volume, 0.90F, 1.40F);
         }
         case ANVIL_DROP -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.ANVIL_LAND, this.volume, 0.92F, 1.05F);
            EffectAudio.playSpatial(this.origin, SoundEvents.GENERIC_EXPLODE.value(), this.volume * 0.65F, 1.15F, 1.30F);
         }
         case BLOOD_NOVA -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.GENERIC_EXPLODE.value(), this.volume * 0.55F, 0.72F, 0.88F);
            EffectAudio.playSpatial(this.origin, SoundEvents.GLASS_BREAK, this.volume * 0.85F, 0.78F, 0.95F);
         }
         case DIVINE_WRATH -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.LIGHTNING_BOLT_THUNDER, this.volume * 0.78F, 0.95F, 1.08F);
            EffectAudio.playSpatial(this.origin, SoundEvents.BEACON_ACTIVATE, this.volume * 0.75F, 1.05F, 1.18F);
            EffectAudio.playSpatial(this.origin, SoundEvents.AMETHYST_BLOCK_CHIME, this.volume * 0.90F, 1.10F, 1.35F);
         }
         case ORBITAL_STRIKE -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.BEACON_ACTIVATE, this.volume * 0.90F, 1.25F, 1.40F);
            EffectAudio.playSpatial(this.origin, SoundEvents.WARDEN_SONIC_BOOM, this.volume * 0.78F, 0.82F, 0.96F);
            EffectAudio.playSpatial(this.origin, SoundEvents.GENERIC_EXPLODE.value(), this.volume * 0.80F, 0.70F, 0.88F);
         }
         case DARK_GRASP -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.WARDEN_EMERGE, this.volume * 0.85F, 0.88F, 1.02F);
            EffectAudio.playSpatial(this.origin, SoundEvents.SCULK_SHRIEKER_SHRIEK, this.volume * 0.65F, 0.76F, 0.90F);
            EffectAudio.playSpatial(this.origin, SoundEvents.WARDEN_SONIC_BOOM, this.volume * 0.35F, 0.65F, 0.78F);
         }
         case DRAGON_SWOOP -> {
            EffectAudio.playSpatial(this.origin, SoundEvents.ENDER_DRAGON_GROWL, this.volume * 0.80F, 0.92F, 1.06F);
            EffectAudio.playSpatial(this.origin, SoundEvents.ENDER_DRAGON_FLAP, this.volume * 0.90F, 0.85F, 1.05F);
            EffectAudio.playSpatial(this.origin, SoundEvents.ENDER_DRAGON_SHOOT, this.volume * 0.85F, 0.90F, 1.05F);
         }
      }
   }

   private void emit(ClientLevel world, ParticleOptions particle, double dx, double dy, double dz, double vx, double vy, double vz) {
      world.addParticle(particle, this.origin.x + dx, this.origin.y + dy, this.origin.z + dz, vx, vy, vz);
   }

   void clear(ClientLevel world) {
      if (this.shahedScar != null && world != null) {
         this.shahedScar.clear(world);
      }
   }

   ShahedVisual shahedVisual() {
      return this.shahedVisual;
   }

   EntityVisual entityVisual() {
      return this.entityVisual;
   }

   GhostPlayerSprite ghostSprite() {
      return this.ghostSprite;
   }

   KillEffectMode mode() {
      return this.mode;
   }

   Vec3 origin() {
      return this.origin;
   }

   String victimName() {
      return this.victimName;
   }

   int primaryRgb() {
      return this.primaryRgb;
   }

   long startedAtNanos() {
      return this.startedAtNanos;
   }

   EnergyVisual energyVisual() {
      return this.energyVisual;
   }

   CustomKillVisual customKillVisual() {
      return this.customKillVisual;
   }

   boolean hasVisual() {
      return this.shahedVisual != null
         || this.entityVisual != null
         || this.ghostSprite != null
         || this.energyVisual != null
         || this.customKillVisual != null;
   }

   boolean hides(Entity entity, long nowNanos) {
      return entity == this.hiddenTarget && (nowNanos - this.startedAtNanos) < this.hiddenUntilNanos;
   }
}
