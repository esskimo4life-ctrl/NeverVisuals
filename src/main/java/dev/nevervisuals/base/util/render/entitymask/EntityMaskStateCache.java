package dev.nevervisuals.base.util.render.entitymask;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import dev.nevervisuals.implement.features.modules.visuals.FriendsTargetRender;
import dev.nevervisuals.implement.features.modules.visuals.TargetRender;
import dev.nevervisuals.implement.features.modules.world.Atmosphere;

public final class EntityMaskStateCache {
   private static volatile List<EntityRenderState> frameStates = Collections.emptyList();

   private EntityMaskStateCache() {
   }

   private static boolean isNeeded() {
      TargetRender tr = TargetRender.getInstance();
      if (tr != null && tr.isEnabled()) {
         return true;
      }
      FriendsTargetRender ftr = FriendsTargetRender.getInstance();
      if (ftr != null && ftr.isEnabled()) {
         return true;
      }
      Atmosphere atm = Atmosphere.getInstance();
      return atm != null && atm.isEnabled();
   }

   public static void capture(List<EntityRenderState> states) {
      if (!isNeeded() || states == null || states.isEmpty()) {
         if (!frameStates.isEmpty()) {
            frameStates = Collections.emptyList();
         }
         return;
      }
      frameStates = new ArrayList<>(states);
   }

   public static List<EntityRenderState> currentStates() {
      return frameStates;
   }

   public static void clear() {
      frameStates = Collections.emptyList();
   }
}
