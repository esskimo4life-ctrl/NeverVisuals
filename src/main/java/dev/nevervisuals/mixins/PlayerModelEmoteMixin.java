package dev.nevervisuals.mixins;

import dev.nevervisuals.implement.features.modules.cosmetics.emotion.EmotionManager;
import dev.nevervisuals.implement.features.modules.cosmetics.emotion.LexoraAnimation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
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
      LexoraAnimation anim = EmotionManager.getActive();
      if (anim == null) {
         return;
      }
      float tick = EmotionManager.getCurrentTick();
      PlayerModel model = (PlayerModel)(Object)this;
      apply(model.head, anim.sample("head", tick));
      apply(model.body, anim.sample("body", tick));
      apply(model.leftArm, anim.sample("leftArm", tick));
      apply(model.rightArm, anim.sample("rightArm", tick));
      apply(model.leftLeg, anim.sample("leftLeg", tick));
      apply(model.rightLeg, anim.sample("rightLeg", tick));
      // Outer skin layers (hat, jacket, sleeves, pants) are child ModelParts in 1.21.11 and follow automatically.
   }

   private static void apply(ModelPart part, LexoraAnimation.Pose pose) {
      if (part == null || pose == null) return;
      if (pose.hasRot()) {
         part.xRot = pose.pitch();
         part.yRot = pose.yaw();
         part.zRot = pose.roll();
      }
      if (pose.hasPos()) {
         part.x += pose.x();
         part.y += pose.y();
         part.z += pose.z();
      }
   }
}
