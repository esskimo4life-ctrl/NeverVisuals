package dev.nevervisuals.mixins;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import dev.nevervisuals.base.util.render.entitymask.EntityMaskDispatcherBridge;

@Mixin(EntityRenderDispatcher.class)
public abstract class EntityMaskDispatcherMixin implements EntityMaskDispatcherBridge {
   @Shadow
   public abstract <S extends EntityRenderState> EntityRenderer<?, ? super S> getRenderer(S state);

   @Unique
   @Override
   public <S extends EntityRenderState> void submitForMask(
      S state, CameraRenderState cameraState, double x, double y, double z, PoseStack poseStack, SubmitNodeCollector collector
   ) {
      EntityRenderer<?, ? super S> renderer = this.getRenderer(state);
      Vec3 renderOffset = renderer.getRenderOffset(state);
      poseStack.pushPose();
      poseStack.translate(x + renderOffset.x(), y + renderOffset.y(), z + renderOffset.z());
      Component nameTag = state.nameTag;
      state.nameTag = null;

      try {
         renderer.submit(state, poseStack, collector, cameraState);
      } finally {
         state.nameTag = nameTag;
         poseStack.popPose();
      }
   }
}
