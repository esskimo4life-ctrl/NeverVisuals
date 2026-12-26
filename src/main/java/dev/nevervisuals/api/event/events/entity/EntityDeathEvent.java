package dev.nevervisuals.api.event.events.entity;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import dev.nevervisuals.api.event.events.Event;

public record EntityDeathEvent(LivingEntity entity, DamageSource damageSource) implements Event {
}
