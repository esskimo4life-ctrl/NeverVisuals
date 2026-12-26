package dev.nevervisuals.implement.features.modules.cosmetics;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.Generated;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.event.events.packet.PacketEvent;
import dev.nevervisuals.api.event.events.player.EventAttack;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.world.PlayerLeaveWorldEvent;
import dev.nevervisuals.api.event.types.Priority;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.MultiSelectSetting;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.core.Main;
import dev.nevervisuals.mixins.accessor.ServerboundInteractPacketAccessor;

public class FakePlayer extends Module {
   private static final AtomicInteger ID_COUNTER = new AtomicInteger(1);
   public static FakePlayerEntity fakePlayer;
   private boolean isInitialized = false;
   private int deathTime;
   private int regenTicks = 0;
   private boolean wasAttackKeyPressed = false;
   public final BooleanSetting autoTotem = new BooleanSetting("setting.fakeplayer.autototem.name", "setting.fakeplayer.autototem.desc").setValue(false);
   private final BooleanSetting regen = new BooleanSetting("setting.fakeplayer.regen.name", "setting.fakeplayer.regen.desc").setValue(true);
   private final BooleanSetting invisibility = new BooleanSetting("setting.fakeplayer.invisibility.name", "setting.fakeplayer.invisibility.desc")
      .setValue(false);
   public final MultiSelectSetting armor = new MultiSelectSetting("setting.fakeplayer.armor.name", "setting.fakeplayer.armor.desc")
      .value("Helmet", "Chestplate", "Leggings", "Boots")
      .selected();

   public static FakePlayer getInstance() {
      return Instance.get(FakePlayer.class);
   }

   public FakePlayer() {
      super("module.fakeplayer.name", ModuleCategory.COSMETICS);
      this.setup(this.autoTotem, this.regen, this.invisibility, this.armor);
   }

   @Override
   public void activate() {
      super.activate();
      Minecraft client = Main.mc;
      if (client.level != null && client.player != null) {
         this.summonFakePlayer();
      }
   }

   private void summonFakePlayer() {
      this.destroyFakePlayer();
      if (mc.player == null || mc.level == null) {
         return;
      }
      this.deathTime = 0;
      this.regenTicks = 0;
      GameProfile fakeProfile = new GameProfile(UUID.randomUUID(), "[Fake]", mc.player.getGameProfile().properties());
      fakePlayer = new FakePlayerEntity(mc.level, fakeProfile);
      fakePlayer.setId(-133700 - ID_COUNTER.incrementAndGet());
      mc.level.addEntity(fakePlayer);
      this.isInitialized = true;
   }

   private void destroyFakePlayer() {
      if (fakePlayer != null) {
         try {
            fakePlayer.remove(RemovalReason.DISCARDED);
            if (fakePlayer.level() instanceof ClientLevel clientLevel) {
               clientLevel.removeEntity(fakePlayer.getId(), RemovalReason.DISCARDED);
            }
         } catch (Exception e) {
            LoggerUtil.error("Failed to destroy fake player: " + e.getMessage());
         }

         fakePlayer = null;
         this.isInitialized = false;
      }
   }

   @EventHandler
   public void onWorldLeave(PlayerLeaveWorldEvent event) {
      this.destroyFakePlayer();
   }

   @Override
   public void deactivate() {
      super.deactivate();
      this.destroyFakePlayer();
      this.deathTime = 0;
      this.regenTicks = 0;
      this.wasAttackKeyPressed = false;
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (mc.level == null || mc.player == null) {
         return;
      }

      if (fakePlayer == null || fakePlayer.isRemoved() || fakePlayer.level() != mc.level) {
         this.summonFakePlayer();
         return;
      }

      if (this.isInitialized) {
         if (this.autoTotem.isValue() && fakePlayer.getOffhandItem().getItem() != Items.TOTEM_OF_UNDYING) {
            fakePlayer.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
         } else if (!this.autoTotem.isValue() && fakePlayer.getOffhandItem().getItem() == Items.TOTEM_OF_UNDYING) {
            fakePlayer.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
         }

         if (this.regen.isValue()) {
            this.regenTicks++;
            if (this.regenTicks >= 10) {
               this.regenTicks = 0;
               float currentHealth = fakePlayer.getHealth();
               float newHealth = Math.min(currentHealth + 10.0F, 20.0F);
               if (fakePlayer.getHealth() >= 0.0F && fakePlayer.isAlive()) {
                  fakePlayer.setHealth(newHealth);
               }
            }
         }

         fakePlayer.setInvisible(this.invisibility.isValue());
         fakePlayer.applyArmor();
         if (fakePlayer.isDeadOrDying()) {
            this.deathTime++;
            if (this.deathTime > 10) {
               this.setState(false);
            }
         }
      }
   }

   @EventHandler(Priority.LOW)
   public void onAttack(EventAttack event) {
      if (event.isPre() && fakePlayer != null && mc.player != null && event.getTarget() == fakePlayer) {
         event.cancel();
         EventManager.callEvent(new EventAttack(fakePlayer, false, event.getHitPos()));
         if (fakePlayer.hurtTime <= 2 && fakePlayer.isAlive()) {
            fakePlayer.handleAttack();
         }
         mc.player.swing(InteractionHand.MAIN_HAND);
         mc.player.resetAttackStrengthTicker();
      }
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (event.isSend() && fakePlayer != null && mc.level != null && mc.player != null) {
         if (event.getPacket() instanceof ServerboundInteractPacket packet) {
            int entityId = ((ServerboundInteractPacketAccessor)packet).never$getEntityId();
            if (entityId == fakePlayer.getId()) {
               event.cancel();
               packet.dispatch(new ServerboundInteractPacket.Handler() {
                  @Override
                  public void onInteraction(InteractionHand hand) {
                  }

                  @Override
                  public void onInteraction(InteractionHand hand, net.minecraft.world.phys.Vec3 pos) {
                  }

                  @Override
                  public void onAttack() {
                     if (FakePlayer.fakePlayer != null && FakePlayer.fakePlayer.hurtTime == 0) {
                        FakePlayer.fakePlayer.handleAttack();
                     }
                  }
               });
            }
         }
      }
   }

   @Generated
   public boolean isInitialized() {
      return this.isInitialized;
   }

   @Generated
   public int getDeathTime() {
      return this.deathTime;
   }

   @Generated
   public int getRegenTicks() {
      return this.regenTicks;
   }

   @Generated
   public boolean isWasAttackKeyPressed() {
      return this.wasAttackKeyPressed;
   }

   @Generated
   public BooleanSetting getAutoTotem() {
      return this.autoTotem;
   }

   @Generated
   public BooleanSetting getRegen() {
      return this.regen;
   }

   @Generated
   public BooleanSetting getInvisibility() {
      return this.invisibility;
   }

   @Generated
   public MultiSelectSetting getArmor() {
      return this.armor;
   }
}
