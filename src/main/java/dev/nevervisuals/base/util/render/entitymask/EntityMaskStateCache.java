package dev.nevervisuals.base.util.render.entitymask;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

public final class EntityMaskStateCache {
   private static volatile List<EntityRenderState> frameStates = Collections.emptyList();

   private EntityMaskStateCache() {
   }

   public static void capture(List<EntityRenderState> states) {
      frameStates = states != null && !states.isEmpty() ? new ArrayList<>(states) : Collections.emptyList();
   }

   public static List<EntityRenderState> currentStates() {
      return frameStates;
   }

   public static void clear() {
      frameStates = Collections.emptyList();
   }
}
