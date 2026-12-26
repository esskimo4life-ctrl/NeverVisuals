package dev.nevervisuals.mixins;

import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import dev.nevervisuals.implement.features.modules.visuals.stylehub.StyleHubModelResolver;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
   @ModifyArg(
      method = "renderBg",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"
      ),
      index = 1
   )
   private Identifier never$styleHubInventoryTexture(Identifier original) {
      return StyleHubModelResolver.resolveInventoryTexture(original);
   }
}
