package dev.nevervisuals.mixins;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerChatPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.event.events.chat.ReceiveChatMessageEvent;
import dev.nevervisuals.api.event.events.chat.SendChatMessageEvent;
import dev.nevervisuals.api.event.events.entity.EntityDamageEvent;
import dev.nevervisuals.api.event.events.entity.EntityDeathEvent;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.implement.features.modules.effects.Souls;
import dev.nevervisuals.implement.features.modules.effects.ThunderShatter;

@Mixin(ClientPacketListener.class)
public abstract class ClientPlayNetworkHandlerMixin {
   @Shadow
   private ClientLevel level;

   @Inject(method = "handleLogin", at = @At("RETURN"))
   private void onGameJoin(ClientboundLoginPacket packet, CallbackInfo ci) {
      if (this.level != null) {
         EventManager.callEvent(new PlayerJoinWorldEvent(this.level));
      }
   }

   @Inject(method = "sendChat", at = @At("HEAD"), cancellable = true)
   private void onSendChatMessage(String message, CallbackInfo ci) {
      SendChatMessageEvent event = new SendChatMessageEvent(message);
      EventManager.callEvent(event);
      if (event.isCancelled()) {
         ci.cancel();
      }
   }

   @Inject(method = "handleSystemChat", at = @At("HEAD"), cancellable = true)
   private void onGameMessage(ClientboundSystemChatPacket packet, CallbackInfo ci) {
      ReceiveChatMessageEvent event = new ReceiveChatMessageEvent(packet.content(), !packet.overlay());
      EventManager.callEvent(event);
      if (event.isCancelled()) {
         ci.cancel();
      }
   }

   @Inject(method = "handlePlayerChat", at = @At("HEAD"), cancellable = true)
   private void onChatMessage(ClientboundPlayerChatPacket packet, CallbackInfo ci) {
      ReceiveChatMessageEvent event = new ReceiveChatMessageEvent(Component.literal(packet.body().content()));
      EventManager.callEvent(event);
      if (event.isCancelled()) {
         ci.cancel();
      }
   }

   @Inject(
      method = "handleDamageEvent",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
         shift = Shift.AFTER
      )
   )
   private void onEntityDamagePacket(ClientboundDamageEventPacket packet, CallbackInfo ci) {
      EventManager.callEvent(new EntityDamageEvent(packet.entityId(), packet.sourceCauseId(), packet.sourceDirectId()));
   }

   @Inject(
      method = "handleEntityEvent",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
         shift = Shift.AFTER
      ),
      cancellable = true
   )
   private void onEntityEvent(ClientboundEntityEventPacket packet, CallbackInfo ci) {
      if (this.level == null) {
         return;
      }

      if (packet.getEventId() == 3) {
         Entity entity = packet.getEntity(this.level);
         if (entity instanceof LivingEntity living) {
            EventManager.callEvent(new EntityDeathEvent(living, living.damageSources().generic()));
         }
         return;
      }

      if (packet.getEventId() == 35) {
         Entity entity = packet.getEntity(this.level);
         ThunderShatter shatter = ThunderShatter.getInstance();
         if (shatter != null && shatter.isEnabled() && entity != null) {
            shatter.onTotemPop(entity);
         }
         Souls souls = Souls.getInstance();
         if (souls != null && souls.isEnabled() && entity != null) {
            souls.onTotemPop(entity);
         }
      }
   }
}
