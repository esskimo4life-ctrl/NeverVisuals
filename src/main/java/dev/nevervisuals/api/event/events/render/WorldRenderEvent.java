package dev.nevervisuals.api.event.events.render;

import com.mojang.blaze3d.vertex.PoseStack;
import lombok.Generated;
import dev.nevervisuals.api.event.events.Event;

public class WorldRenderEvent implements Event {
   public static final WorldRenderEvent INSTANCE = new WorldRenderEvent();
   private PoseStack stack;
   private float partialTicks;

   public WorldRenderEvent set(PoseStack stack, float partialTicks) {
      this.stack = stack;
      this.partialTicks = partialTicks;
      return this;
   }

   @Generated
   public PoseStack getStack() {
      return this.stack;
   }

   @Generated
   public float getPartialTicks() {
      return this.partialTicks;
   }
}
