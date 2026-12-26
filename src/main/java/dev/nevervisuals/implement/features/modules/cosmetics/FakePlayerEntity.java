package dev.nevervisuals.implement.features.modules.cosmetics;

import com.mojang.authlib.GameProfile;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.event.events.entity.EntityDamageEvent;
import dev.nevervisuals.api.event.events.entity.EntityDeathEvent;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.core.Main;
import dev.nevervisuals.implement.features.modules.effects.Souls;
import dev.nevervisuals.implement.features.modules.effects.ThunderShatter;

public class FakePlayerEntity extends RemotePlayer implements QuickImports {
   private boolean isSneaking = false;
   private AABB defaultBoundingBox;

   public FakePlayerEntity(ClientLevel clientWorld, GameProfile gameProfile) {
      super(clientWorld, gameProfile);
      this.copyDataFromLocalPlayer();
   }

   public void copyDataFromLocalPlayer() {
      LocalPlayer localPlayer = mc.player;
      if (localPlayer != null) {
         this.updateDataFromClientPlayer(localPlayer);
      }
   }

   public void updateDataFromClientPlayer(LocalPlayer localPlayer) {
      this.copyPosition(localPlayer);
      this.setOldPosAndRot();
      this.setRemainingFireTicks(localPlayer.getRemainingFireTicks());
      this.setHealth(localPlayer.getHealth());
      this.setShiftKeyDown(localPlayer.isShiftKeyDown());
      this.setSprinting(false);
      this.noPhysics = false;
      this.walkAnimation.update(0.0F, 0.0F, 20.0F);
      this.defaultBoundingBox = localPlayer.getBoundingBox();
      this.yBodyRot = localPlayer.yBodyRot;
      this.yBodyRotO = this.yBodyRot;
      this.yHeadRot = localPlayer.yHeadRot;
      this.yHeadRotO = this.yHeadRot;
      this.deathTime = 0;
      this.hurtTime = 0;
      this.fallDistance = localPlayer.fallDistance;
      this.isSneaking = localPlayer.isShiftKeyDown();
      this.setPose(this.isSneaking ? Pose.CROUCHING : Pose.STANDING);
      this.applyArmor();
   }

   public void applyArmor() {
      FakePlayer fakePlayerModule = FakePlayer.getInstance();
      if (fakePlayerModule != null) {
         if (fakePlayerModule.armor.isSelected("Helmet")) {
            this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
         } else {
            this.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
         }

         if (fakePlayerModule.armor.isSelected("Chestplate")) {
            this.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
         } else {
            this.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
         }

         if (fakePlayerModule.armor.isSelected("Leggings")) {
            this.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
         } else {
            this.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
         }

         if (fakePlayerModule.armor.isSelected("Boots")) {
            this.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
         } else {
            this.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
         }
      }
   }

   public void tick() {
      super.tick();
      LocalPlayer localPlayer = mc.player;
      if (localPlayer != null) {
         if (this.isSneaking) {
            Vec3 pos = this.position();
            this.setBoundingBox(new AABB(pos.x - 0.3, pos.y, pos.z - 0.3, pos.x + 0.3, pos.y + 1.5, pos.z + 0.3));
         } else if (this.defaultBoundingBox != null) {
            this.setBoundingBox(this.defaultBoundingBox);
         }
      }
   }

   @Override
   public PlayerSkin getSkin() {
      LocalPlayer localPlayer = Minecraft.getInstance().player;
      return localPlayer != null ? localPlayer.getSkin() : super.getSkin();
   }

   public boolean isCrouching() {
      return this.isSneaking;
   }

   public boolean canBeHitByProjectile() {
      return false;
   }

   public void push(Entity entity) {
   }

   public boolean isPushable() {
      return false;
   }

   protected void doPush(Entity entity) {
   }

   public boolean isModelPartShown(PlayerModelPart modelPart) {
      LocalPlayer localPlayer = Minecraft.getInstance().player;
      return localPlayer != null ? localPlayer.isModelPartShown(modelPart) : super.isModelPartShown(modelPart);
   }

   public void handleAttack() {
      Minecraft mc = Main.mc;
      if (mc.level != null && mc.player != null) {
         mc.level.playSound(mc.player, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 1.0F, 1.0F);
         this.handleDamageEvent(mc.level.damageSources().generic());
         this.hurtTime = 10;
         this.hurtDuration = 10;
         EventManager.callEvent(new EntityDamageEvent(this.getId(), mc.player.getId(), mc.player.getId()));
         float damage = this.calculateDamage();
         boolean isCrit = mc.player.fallDistance > 0.0
            && !mc.player.onGround()
            && !mc.player.onClimbable()
            && !mc.player.isInWater()
            && !mc.player.hasEffect(MobEffects.BLINDNESS)
            && mc.player.getDeltaMovement().y < 0.0
            && !mc.player.isPassenger();
         if (isCrit) {
            damage *= 1.5F;
            mc.level.playSound(mc.player, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 1.0F);

            for (int i = 0; i < 5; i++) {
               double offsetX = this.getRandom().nextGaussian() * 0.02;
               double offsetY = this.getRandom().nextGaussian() * 0.02;
               double offsetZ = this.getRandom().nextGaussian() * 0.02;
               mc.level
                  .addParticle(
                     ParticleTypes.CRIT,
                     this.getX() + offsetX,
                     this.getY() + this.getBbHeight() * 0.5 + offsetY,
                     this.getZ() + offsetZ,
                     offsetX,
                     offsetY,
                     offsetZ
                  );
            }
         }

         boolean wasAlive = this.isAlive() && this.getHealth() > 0.0F;
         FakePlayer mod = FakePlayer.getInstance();
         if (mod != null
            && mod.autoTotem.isValue()
            && this.getOffhandItem().getItem() == Items.TOTEM_OF_UNDYING
            && this.getHealth() + this.getAbsorptionAmount() <= damage) {
            this.setHealth(1.0F);
            this.setAbsorptionAmount(8.0F);
            this.getOffhandItem().shrink(1);
            mc.level.playSound(mc.player, this.getX(), this.getY(), this.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
            mc.particleEngine.createTrackingEmitter(this, ParticleTypes.TOTEM_OF_UNDYING, 30);
            ThunderShatter shatter = ThunderShatter.getInstance();
            if (shatter != null && shatter.isEnabled()) {
               shatter.onTotemPop(this);
            }
            Souls souls = Souls.getInstance();
            if (souls != null && souls.isEnabled()) {
               souls.onTotemPop(this);
            }
         } else {
            if (this.getAbsorptionAmount() > 0.0F) {
               float absorptionDamage = Math.min(damage, this.getAbsorptionAmount());
               this.setAbsorptionAmount(this.getAbsorptionAmount() - absorptionDamage);
               damage -= absorptionDamage;
            }

            this.setHealth(Math.max(0.0F, this.getHealth() - damage));
            if (wasAlive && this.getHealth() <= 0.0F) {
               EventManager.callEvent(new EntityDeathEvent(this, mc.level.damageSources().generic()));
            }
         }
      }
   }

   private float calculateDamage() {
      Minecraft mc = Main.mc;
      ItemStack weapon = mc.player.getMainHandItem();
      if (weapon.isEmpty()) {
         return 1.0F;
      }

      float baseDamage = this.getDamageForItem(weapon.getItem());
      if (mc.player.hasEffect(MobEffects.STRENGTH)) {
         int strengthLevel = Objects.requireNonNull(mc.player.getEffect(MobEffects.STRENGTH)).getAmplifier() + 1;
         baseDamage += 3.0F * strengthLevel;
      }

      if (mc.player.hasEffect(MobEffects.WEAKNESS)) {
         int weaknessLevel = Objects.requireNonNull(mc.player.getEffect(MobEffects.WEAKNESS)).getAmplifier() + 1;
         baseDamage -= 4.0F * weaknessLevel;
      }

      return Math.max(0.0F, baseDamage);
   }

   private float getDamageForItem(Item item) {
      if (item == Items.NETHERITE_SWORD) {
         return 8.0F;
      } else if (item == Items.DIAMOND_SWORD) {
         return 7.0F;
      } else if (item == Items.IRON_SWORD) {
         return 6.0F;
      } else if (item == Items.STONE_SWORD) {
         return 5.0F;
      } else if (item == Items.WOODEN_SWORD || item == Items.GOLDEN_SWORD) {
         return 4.0F;
      } else if (item == Items.NETHERITE_AXE) {
         return 10.0F;
      } else if (item == Items.DIAMOND_AXE) {
         return 9.0F;
      } else if (item == Items.IRON_AXE) {
         return 9.0F;
      } else if (item == Items.STONE_AXE) {
         return 9.0F;
      } else if (item == Items.WOODEN_AXE || item == Items.GOLDEN_AXE) {
         return 7.0F;
      } else if (item == Items.TRIDENT) {
         return 9.0F;
      } else if (item == Items.NETHERITE_PICKAXE || item == Items.DIAMOND_PICKAXE) {
         return 6.0F;
      } else if (item == Items.IRON_PICKAXE) {
         return 5.0F;
      } else if (item == Items.STONE_PICKAXE) {
         return 4.0F;
      } else if (item == Items.WOODEN_PICKAXE || item == Items.GOLDEN_PICKAXE) {
         return 3.0F;
      } else if (item == Items.NETHERITE_SHOVEL || item == Items.DIAMOND_SHOVEL) {
         return 5.5F;
      } else if (item == Items.IRON_SHOVEL) {
         return 4.5F;
      } else if (item == Items.STONE_SHOVEL) {
         return 3.5F;
      } else {
         return item != Items.WOODEN_SHOVEL && item != Items.GOLDEN_SHOVEL ? 1.0F : 2.5F;
      }
   }
}
