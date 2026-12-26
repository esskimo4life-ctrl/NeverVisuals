package dev.nevervisuals.implement.events.player;

import net.minecraft.world.entity.player.Player;

@Deprecated
public class JumpEvent extends dev.nevervisuals.api.event.events.player.JumpEvent {
   public JumpEvent(Player player) {
      super(player);
   }
}
