package dev.nevervisuals.implement.events.render;

import com.mojang.blaze3d.vertex.PoseStack;

@Deprecated
public class WorldRenderEvent extends dev.nevervisuals.api.event.events.render.WorldRenderEvent {
   public WorldRenderEvent(PoseStack stack, float partialTicks) {
      this.set(stack, partialTicks);
   }
}
