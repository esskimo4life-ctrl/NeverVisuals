package dev.nevervisuals.api.event.events.render;

import lombok.Generated;
import net.minecraft.client.gui.GuiGraphics;
import dev.nevervisuals.api.event.events.Event;
import dev.nevervisuals.api.system.draw.DrawEngine;

public class DrawEvent implements Event {
   public static final DrawEvent INSTANCE = new DrawEvent();
   private GuiGraphics drawContext;
   private DrawEngine drawEngine;
   private float partialTicks;

   public DrawEvent set(GuiGraphics drawContext, DrawEngine drawEngine, float partialTicks) {
      this.drawContext = drawContext;
      this.drawEngine = drawEngine;
      this.partialTicks = partialTicks;
      return this;
   }

   @Generated
   public GuiGraphics getDrawContext() {
      return this.drawContext;
   }

   @Generated
   public DrawEngine getDrawEngine() {
      return this.drawEngine;
   }

   @Generated
   public float getPartialTicks() {
      return this.partialTicks;
   }
}
