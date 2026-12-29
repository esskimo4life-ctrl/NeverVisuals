package dev.nevervisuals.implement.features.modules.cosmetics.figura;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.implement.features.modules.cosmetics.FakePlayerEntity;
import dev.nevervisuals.implement.features.modules.cosmetics.Figura;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.Player;

/**
 * Renders the equipped native Blockbench (.bbmodel) 3D avatar synced to vanilla PlayerModel poses.
 */
@Environment(EnvType.CLIENT)
public class FiguraAvatarLayer extends RenderLayer<AvatarRenderState, PlayerModel> implements QuickImports {
   public FiguraAvatarLayer(RenderLayerParent<AvatarRenderState, PlayerModel> context) {
      super(context);
   }

   public static boolean shouldUseNativeAvatar(int entityId) {
      Figura mod = Figura.getInstance();
      if (mod == null || !mod.isEnabled()) {
         return false;
      }
      FiguraManager mgr = FiguraManager.getInstance();
      BbModelAvatar active = mgr.getActiveBbModel();
      if (active == null || active.totalQuads <= 0) {
         return false;
      }
      if (mc.player != null && entityId == mc.player.getId()) {
         return true;
      }
      return mc.level != null && mc.level.getEntity(entityId) instanceof FakePlayerEntity;
   }

   @Override
   public void submit(PoseStack matrices, SubmitNodeCollector collector, int light, AvatarRenderState state, float limbAngle, float limbDistance) {
      if (!shouldUseNativeAvatar(state.id)) {
         return;
      }
      BbModelAvatar avatar = FiguraManager.getInstance().getActiveBbModel();
      if (avatar == null) {
         return;
      }
      int overlay = OverlayTexture.NO_OVERLAY;
      avatar.render(matrices, collector, this.getParentModel(), light, overlay, -1);
   }
}
