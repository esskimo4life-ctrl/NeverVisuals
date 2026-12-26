package dev.nevervisuals.mixins;

import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.event.events.packet.PacketEvent;

@Mixin(Connection.class)
public class ClientConnectionMixin {
   @Inject(method = "genericsFtw", at = @At("HEAD"), cancellable = true)
   private static <T extends PacketListener> void handlePacketPre(Packet<T> packet, PacketListener listener, CallbackInfo info) {
      PacketEvent packetEvent = PacketEvent.RECEIVE_INSTANCE.set(packet, PacketEvent.Type.RECEIVE);
      EventManager.callEvent(packetEvent);
      if (packetEvent.isCancelled()) {
         info.cancel();
      }
   }

   @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), cancellable = true)
   private void sendPre(Packet<?> packet, CallbackInfo info) {
      PacketEvent packetEvent = PacketEvent.SEND_INSTANCE.set(packet, PacketEvent.Type.SEND);
      EventManager.callEvent(packetEvent);
      if (packetEvent.isCancelled()) {
         info.cancel();
      }
   }
}
