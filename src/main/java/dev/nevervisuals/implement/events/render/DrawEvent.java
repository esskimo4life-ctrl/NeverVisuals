package dev.nevervisuals.implement.events.render;

import net.minecraft.client.gui.GuiGraphics;
import dev.nevervisuals.api.system.draw.DrawEngine;

@Deprecated
public class DrawEvent extends dev.nevervisuals.api.event.events.render.DrawEvent {
   public DrawEvent(GuiGraphics drawContext, DrawEngine drawEngine, float partialTicks) {
      this.set(drawContext, drawEngine, partialTicks);
   }
}
