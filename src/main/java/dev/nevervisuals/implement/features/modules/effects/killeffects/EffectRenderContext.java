package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

record EffectRenderContext(
   PoseStack poseStack,
   Vec3 camera,
   Consumer<BiConsumer<PoseStack.Pose, VertexConsumer>> geometry,
   Consumer<BiConsumer<PoseStack.Pose, VertexConsumer>> translucentGeometry,
   Consumer<BiConsumer<PoseStack.Pose, VertexConsumer>> energyGeometry,
   Consumer<EntitySnapshot> entities,
   BiConsumer<Identifier, BiConsumer<PoseStack.Pose, VertexConsumer>> effectTextures,
   BiConsumer<Identifier, BiConsumer<PoseStack.Pose, VertexConsumer>> emissiveTextures,
   BiConsumer<Identifier, BiConsumer<PoseStack.Pose, VertexConsumer>> cutoutTextures
) {
   void submitQuads(BiConsumer<PoseStack.Pose, VertexConsumer> consumer) {
      this.geometry.accept(consumer);
   }

   void submitTranslucentQuads(BiConsumer<PoseStack.Pose, VertexConsumer> consumer) {
      this.translucentGeometry.accept(consumer);
   }

   void submitEnergyQuads(BiConsumer<PoseStack.Pose, VertexConsumer> consumer) {
      this.energyGeometry.accept(consumer);
   }

   void submitEntity(EntitySnapshot snapshot) {
      this.entities.accept(snapshot);
   }

   void submitTexture(Identifier texture, BiConsumer<PoseStack.Pose, VertexConsumer> consumer) {
      this.effectTextures.accept(texture, consumer);
   }

   void submitEmissiveTexture(Identifier texture, BiConsumer<PoseStack.Pose, VertexConsumer> consumer) {
      this.emissiveTextures.accept(texture, consumer);
   }

   void submitCutoutTexture(Identifier texture, BiConsumer<PoseStack.Pose, VertexConsumer> consumer) {
      this.cutoutTextures.accept(texture, consumer);
   }
}
