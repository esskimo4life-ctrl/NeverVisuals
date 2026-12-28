package dev.nevervisuals.mixins;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.base.util.render.ChinaHatFeatureRenderer;
import dev.nevervisuals.base.util.render.NeverCosmeticsFeatureRenderer;
import dev.nevervisuals.implement.features.modules.cosmetics.figura.FiguraAvatarLayer;

@Mixin(AvatarRenderer.class)
@Environment(EnvType.CLIENT)
public abstract class PlayerEntityRendererMixin extends LivingEntityRenderer<Player, AvatarRenderState, PlayerModel> {
   public PlayerEntityRendererMixin(Context context, PlayerModel model, float shadowRadius) {
      super(context, model, shadowRadius);
   }

   @Inject(method = "<init>", at = @At("TAIL"))
   private void addChinaHatFeature(Context ctx, boolean slim, CallbackInfo ci) {
      this.addLayer(new ChinaHatFeatureRenderer(this));
      this.addLayer(new NeverCosmeticsFeatureRenderer(this));
      this.addLayer(new FiguraAvatarLayer(this));
   }
}
