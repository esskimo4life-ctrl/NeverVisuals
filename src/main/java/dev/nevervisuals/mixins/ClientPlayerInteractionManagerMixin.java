package dev.nevervisuals.mixins;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.event.events.block.BlockInteractEvent;
import dev.nevervisuals.api.event.events.player.EventAttack;
import dev.nevervisuals.implement.features.modules.cosmetics.FakePlayerEntity;

@Mixin(MultiPlayerGameMode.class)
public class ClientPlayerInteractionManagerMixin {
   @Shadow
   @Final
   private Minecraft minecraft;

   @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
   private void onAttackEntityPre(Player player, Entity target, CallbackInfo ci) {
      Vec3 hitPos = this.getHitPosition(target);
      EventAttack event = new EventAttack(target, true, hitPos);
      EventManager.callEvent(event);
      if (event.isCancelled()) {
         ci.cancel();
      }
   }

   @Inject(method = "attack", at = @At("RETURN"))
   private void onAttackEntityPost(Player player, Entity target, CallbackInfo ci) {
      Vec3 hitPos = this.getHitPosition(target);
      EventAttack event = new EventAttack(target, false, hitPos);
      EventManager.callEvent(event);
   }

   @Unique
   private Vec3 getHitPosition(Entity target) {
      HitResult hitResult = this.minecraft.hitResult;
      if (hitResult != null && hitResult.getType() == Type.ENTITY) {
         EntityHitResult entityHit = (EntityHitResult)hitResult;
         if (entityHit.getEntity() == target) {
            return entityHit.getLocation();
         }
      }

      return target.position().add(0.0, target.getBbHeight() / 2.0, 0.0);
   }

   @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
   private void onInteractBlock(LocalPlayer player, InteractionHand hand, BlockHitResult hitResult, CallbackInfoReturnable<InteractionResult> cir) {
      BlockInteractEvent event = new BlockInteractEvent(hitResult.getBlockPos(), hitResult.getDirection(), hand, hitResult);
      EventManager.callEvent(event);
      if (event.isCancelled()) {
         cir.setReturnValue(InteractionResult.FAIL);
      }
   }

   @Inject(method = "useItem", at = @At("HEAD"), cancellable = true)
   private void onUseItemAtFakePlayer(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
      if (this.minecraft.hitResult instanceof EntityHitResult entityHit) {
         if (entityHit.getEntity() instanceof FakePlayerEntity) {
            ItemUseAnimation animation = player.getItemInHand(hand).getUseAnimation();
            if (animation == ItemUseAnimation.EAT || animation == ItemUseAnimation.DRINK) {
               cir.setReturnValue(InteractionResult.PASS);
            }
         }
      }
   }
}
