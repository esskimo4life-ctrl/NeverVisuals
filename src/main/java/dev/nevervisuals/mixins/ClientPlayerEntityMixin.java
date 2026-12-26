package dev.nevervisuals.mixins;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.event.events.container.CloseScreenEvent;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.notification.NotificationService;
import dev.nevervisuals.implement.features.modules.client.LockSlot;

@Mixin(LocalPlayer.class)
public abstract class ClientPlayerEntityMixin extends AbstractClientPlayer {
   @Final
   @Shadow
   protected Minecraft minecraft;

   @Shadow
   public abstract float getViewXRot(float var1);

   @Shadow
   public abstract float getViewYRot(float var1);

   public ClientPlayerEntityMixin(ClientLevel world, GameProfile profile) {
      super(world, profile);
   }

   @Inject(method = "tick", at = @At("HEAD"))
   public void tick(CallbackInfo info) {
      if (this.minecraft.player != null && this.minecraft.level != null) {
         EventManager.callEvent(TickEvent.INSTANCE);
      }
   }

   @Inject(method = "closeContainer", at = @At("HEAD"), cancellable = true)
   private void closeHandledScreenHook(CallbackInfo info) {
      CloseScreenEvent event = new CloseScreenEvent(this.minecraft.screen);
      EventManager.callEvent(event);
      if (event.isCancelled()) {
         info.cancel();
      }
   }

   @Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true)
   private void onDrop(boolean entireStack, CallbackInfoReturnable<Boolean> cir) {
      LockSlot lockSlot = LockSlot.getInstance();
      if (lockSlot != null && lockSlot.isCurrentSlotLocked()) {
         NotificationService ns = NotificationService.getInstance();
         if (ns != null) {
            ns.show("Слот заблокирован (LockSlot)", 1200L);
         }
         cir.setReturnValue(false);
      }
   }
}
