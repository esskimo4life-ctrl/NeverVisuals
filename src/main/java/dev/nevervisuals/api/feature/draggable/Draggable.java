package dev.nevervisuals.api.feature.draggable;

import net.minecraft.client.gui.GuiGraphics;
import dev.nevervisuals.api.event.events.container.SetScreenEvent;
import dev.nevervisuals.api.event.events.packet.PacketEvent;

public interface Draggable {
   boolean visible();

   void tick();

   void render(GuiGraphics var1, int var2, int var3, float var4);

   void packet(PacketEvent var1);

   void setScreen(SetScreenEvent var1);

   boolean mouseClicked(double var1, double var3, int var5);

   boolean mouseReleased(double var1, double var3, int var5);
}
