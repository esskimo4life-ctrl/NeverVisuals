package dev.nevervisuals.mixins;

import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Scoreboard.class)
public class ScoreboardMixin {
   @Inject(method = "removePlayerFromTeam(Ljava/lang/String;Lnet/minecraft/world/scores/PlayerTeam;)V", at = @At("HEAD"), cancellable = true)
   private void onRemoveScoreHolderFromTeam(String playerName, PlayerTeam team, CallbackInfo ci) {
      Scoreboard scoreboard = (Scoreboard)(Object)this;
      PlayerTeam currentTeam = scoreboard.getPlayersTeam(playerName);
      if (currentTeam != team) {
         ci.cancel();
      }
   }
}
