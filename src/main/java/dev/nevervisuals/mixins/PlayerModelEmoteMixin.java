package dev.nevervisuals.mixins;

import dev.nevervisuals.implement.features.modules.cosmetics.emotion.EmoteAnimation;
import dev.nevervisuals.implement.features.modules.cosmetics.emotion.EmotionManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class PlayerModelEmoteMixin {
   @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
   private void never$applyEmote(AvatarRenderState state, CallbackInfo ci) {
      if (!EmotionManager.isPlaying()) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || state.id != mc.player.getId()) {
         return;
      }
      EmoteAnimation anim = EmotionManager.getActive();
      if (anim == null) {
         return;
      }
      float sec = EmotionManager.getCurrentSeconds();
      if (!EmotionManager.isPlaying()) {
         return;
      }
      float weight = EmotionManager.getCurrentWeight(sec);
      PlayerModel model = (PlayerModel)(Object)this;
      anim.apply(model, sec, weight);
   }
}
