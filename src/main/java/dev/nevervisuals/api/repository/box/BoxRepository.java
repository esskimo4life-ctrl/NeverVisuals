package dev.nevervisuals.api.repository.box;

import java.util.HashMap;
import java.util.Map;
import lombok.Generated;
import net.minecraft.world.entity.EntityType;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.QuickLogger;

public class BoxRepository implements QuickImports, QuickLogger {
   private final Map<EntityType<?>, Boolean> entities = new HashMap<>();

   public BoxRepository(EventManager eventManager) {
      eventManager.register(this);
   }

   @Generated
   public Map<EntityType<?>, Boolean> getEntities() {
      return this.entities;
   }
}
