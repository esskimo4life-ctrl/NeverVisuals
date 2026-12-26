package dev.nevervisuals.mixins;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import dev.nevervisuals.api.accessor.IEntity;
import dev.nevervisuals.implement.features.modules.effects.Trails;

@Mixin(Entity.class)
public class EntityMixin implements IEntity {
   @Unique
   private final List<Trails.Trail> trails = new ArrayList<>();

   @Override
   public List<Trails.Trail> getTrails() {
      return this.trails;
   }
}
