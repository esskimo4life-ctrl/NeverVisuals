package dev.nevervisuals.base.util.render.entitymask;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;

public interface EntityMaskDispatcherBridge {
   <S extends EntityRenderState> void submitForMask(
      S state, CameraRenderState cameraState, double x, double y, double z, PoseStack poseStack, SubmitNodeCollector collector
   );
}
