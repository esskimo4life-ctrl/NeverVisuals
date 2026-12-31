package dev.nevervisuals.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.nevervisuals.implement.features.modules.visuals.ArmorDurability;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EquipmentLayerRenderer.class)
public abstract class EquipmentLayerRendererMixin {
   @Unique
   private Identifier never$lastArmorTexture;

   @WrapOperation(
      method = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;armorCutoutNoCull(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/rendertype/RenderType;"
      )
   )
   private RenderType never$captureArmorTexture(Identifier texture, Operation<RenderType> original) {
      this.never$lastArmorTexture = texture;
      return original.call(new Object[]{texture});
   }

   @WrapOperation(
      method = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/OrderedSubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
         ordinal = 0
      )
   )
   private <S> void never$tintArmorDurability(
      OrderedSubmitNodeCollector collector,
      Model<? super S> model,
      S renderState,
      PoseStack matrices,
      RenderType renderType,
      int light,
      int overlay,
      int color,
      TextureAtlasSprite sprite,
      int outlineColor,
      ModelFeatureRenderer.CrumblingOverlay crumbling,
      Operation<Void> original,
      @Local(argsOnly = true) ItemStack stack,
      @Local(argsOnly = true) SubmitNodeCollector rootCollector,
      @Local(argsOnly = true, ordinal = 2) int baseOrder
   ) {
      int tinted = ArmorDurability.resolveTint(renderState, stack, color);
      original.call(new Object[]{collector, model, renderState, matrices, renderType, light, overlay, tinted, sprite, outlineColor, crumbling});

      int overlayCol = ArmorDurability.resolveOverlayColor(renderState, stack);
      if (overlayCol != 0 && this.never$lastArmorTexture != null) {
         RenderType translucentType = RenderTypes.armorTranslucent(this.never$lastArmorTexture);
         rootCollector.order(baseOrder + 1).submitModel(model, renderState, matrices, translucentType, light, overlay, overlayCol, null, outlineColor, null);
      }
   }
}
