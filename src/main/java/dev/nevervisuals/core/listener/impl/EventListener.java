package dev.nevervisuals.core.listener.impl;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.packet.PacketEvent;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.base.util.world.ServerUtil;
import dev.nevervisuals.core.Main;
import dev.nevervisuals.core.listener.Listener;

public class EventListener implements Listener {
   @EventHandler
   public void onTick(TickEvent e) {
      for (AbstractDraggable draggable : Main.getInstance().getDraggableRepository().draggable()) {
         draggable.tick();
      }
   }

   @EventHandler
   public void onPacket(PacketEvent e) {
      ServerUtil.packet(e);

      for (AbstractDraggable draggable : Main.getInstance().getDraggableRepository().draggable()) {
         draggable.packet(e);
      }
   }
}
