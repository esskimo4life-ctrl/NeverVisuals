package dev.nevervisuals.mixins;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.event.events.entity.EntityDeathEvent;
import dev.nevervisuals.api.event.events.item.SwingDurationEvent;
import dev.nevervisuals.api.event.events.player.JumpEvent;
import dev.nevervisuals.core.Main;
import dev.nevervisuals.implement.features.modules.cosmetics.FakePlayerEntity;

@Mixin(value = LivingEntity.class, priority = 999)
public abstract class LivingEntityMixin {
   @Unique
   private final Minecraft client = Main.mc;

   @Shadow
   public abstract boolean hasEffect(Holder<MobEffect> var1);

   @Shadow
   @Nullable
   public abstract MobEffectInstance getEffect(Holder<MobEffect> var1);

   @Inject(method = "checkAutoSpinAttack", at = @At("HEAD"), cancellable = true)
   private void skipRiptideOnFakePlayer(AABB a, AABB b, CallbackInfo ci) {
      LivingEntity self = (LivingEntity)(Object)this;
      AABB box = a.minmax(b);

      for (Entity entity : self.level().getEntities(self, box)) {
         if (entity instanceof FakePlayerEntity) {
            ci.cancel();
            return;
         }
      }
   }

   @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
   private void jump(CallbackInfo info) {
      if ((Object)this instanceof Player player) {
         JumpEvent event = new JumpEvent(player);
         EventManager.callEvent(event);
         if (event.isCancelled()) {
            info.cancel();
         }
      }
   }

   @Inject(method = "getCurrentSwingDuration", at = @At("HEAD"), cancellable = true)
   private void onGetHandSwingDuration(CallbackInfoReturnable<Integer> cir) {
      if ((Object)this == this.client.player) {
         SwingDurationEvent event = new SwingDurationEvent();
         EventManager.callEvent(event);
         if (event.isCancelled()) {
            float animation = event.getAnimation();
            if (MobEffectUtil.hasDigSpeed(this.client.player)) {
               animation *= 6 - (1 + MobEffectUtil.getDigSpeedAmplification(this.client.player));
            } else if (this.hasEffect(MobEffects.MINING_FATIGUE)) {
               MobEffectInstance effect = this.getEffect(MobEffects.MINING_FATIGUE);
               animation *= 6 + (1 + effect.getAmplifier()) * 2;
            } else {
               animation *= 6.0F;
            }

            cir.setReturnValue(Math.max(1, Math.round(animation)));
         }
      }
   }

   @Inject(method = "die", at = @At("HEAD"))
   private void onEntityDeath(DamageSource damageSource, CallbackInfo ci) {
      LivingEntity self = (LivingEntity)(Object)this;
      if (!self.level().isClientSide()) {
         return;
      }
      EventManager.callEvent(new EntityDeathEvent(self, damageSource));
   }
}
