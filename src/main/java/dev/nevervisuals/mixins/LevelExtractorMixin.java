package dev.nevervisuals.mixins;

import dev.nevervisuals.implement.features.modules.visuals.HitRange;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class LevelExtractorMixin {
   @Inject(method = "extractVisibleEntities", at = @At("TAIL"))
   private void never$updateHitRange(Camera camera, Frustum frustum, DeltaTracker deltaTracker, LevelRenderState state, CallbackInfo ci) {
      HitRange mod = HitRange.getInstance();
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (mod == null || !mod.isEnabled() || player == null || mc.level == null) {
         return;
      }

      float partial = deltaTracker.getGameTimeDeltaPartialTick(false);
      double px = Mth.lerp(partial, player.xo, player.getX());
      double py = Mth.lerp(partial, player.yo, player.getY());
      double pz = Mth.lerp(partial, player.zo, player.getZ());
      HitRange.playerPos = new Vec3(px, py, pz).subtract(state.cameraRenderState.pos);

      if (mod.nearestOnly.isValue()) {
         double maxDistSq = Math.pow(mod.maxSearchDistance.getValue(), 2.0);
         Player closest = null;
         double bestSq = maxDistSq;
         for (Player other : mc.level.players()) {
            if (other == player || !other.isAlive() || other.isInvisibleTo(player)) {
               continue;
            }
            double distSq = other.distanceToSqr(player);
            if (distSq < bestSq) {
               bestSq = distSq;
               closest = other;
            }
         }
         HitRange.nearestTarget = closest;
      } else {
         HitRange.nearestTarget = null;
      }
   }
}
