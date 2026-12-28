package dev.nevervisuals.mixins;

import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import dev.nevervisuals.implement.features.modules.visuals.stylehub.StyleHubModelResolver;

@Mixin(ItemModelResolver.class)
public abstract class ItemModelResolverMixin {
   @ModifyVariable(method = "appendItemLayers", at = @At("HEAD"), argsOnly = true)
   private ItemStack never$styleHubItemModel(ItemStack stack) {
      ItemStack sword = dev.nevervisuals.implement.features.modules.visuals.CustomSwords.applyRenderCopy(stack);
      if (sword != stack) {
         return sword;
      }
      return StyleHubModelResolver.applyRenderCopy(stack);
   }
}
