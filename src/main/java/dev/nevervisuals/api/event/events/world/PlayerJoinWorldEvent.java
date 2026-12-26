package dev.nevervisuals.api.event.events.world;

import net.minecraft.client.multiplayer.ClientLevel;
import dev.nevervisuals.api.event.events.Event;

public record PlayerJoinWorldEvent(ClientLevel world) implements Event {
}
