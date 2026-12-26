package dev.nevervisuals.api.event.events.render;

import lombok.Generated;
import net.minecraft.client.renderer.LightTexture;
import dev.nevervisuals.api.event.events.Event;

public class LightmapUpdateEvent implements Event {
   public static final LightmapUpdateEvent INSTANCE = new LightmapUpdateEvent();
   private LightTexture lightmapTextureManager;

   public LightmapUpdateEvent set(LightTexture lightmapTextureManager) {
      this.lightmapTextureManager = lightmapTextureManager;
      return this;
   }

   @Generated
   public LightTexture getLightmapTextureManager() {
      return this.lightmapTextureManager;
   }
}
