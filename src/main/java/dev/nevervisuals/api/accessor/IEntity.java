package dev.nevervisuals.api.accessor;

import java.util.List;
import dev.nevervisuals.implement.features.modules.effects.Trails;

@FunctionalInterface
public interface IEntity {
   List<Trails.Trail> getTrails();
}
