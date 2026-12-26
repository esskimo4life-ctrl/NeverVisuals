package dev.nevervisuals.api.event.events.player;

import lombok.Generated;
import net.minecraft.world.entity.player.Player;
import dev.nevervisuals.api.event.events.callables.EventCancellable;

public class JumpEvent extends EventCancellable {
   private Player player;

   @Generated
   public Player getPlayer() {
      return this.player;
   }

   @Generated
   public JumpEvent(Player player) {
      this.player = player;
   }
}
