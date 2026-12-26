package dev.nevervisuals.api.event.events.entity;

import dev.nevervisuals.api.event.events.Event;

public record EntityDamageEvent(int entityId, int sourceCauseId, int sourceDirectId) implements Event {
}
