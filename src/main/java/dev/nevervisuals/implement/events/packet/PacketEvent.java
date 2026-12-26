package dev.nevervisuals.implement.events.packet;

import net.minecraft.network.protocol.Packet;

@Deprecated
public class PacketEvent extends dev.nevervisuals.api.event.events.packet.PacketEvent {
   public PacketEvent(Packet<?> packet, dev.nevervisuals.api.event.events.packet.PacketEvent.Type type) {
      this.set(packet, type);
   }
}
