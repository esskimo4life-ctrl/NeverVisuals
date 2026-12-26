package dev.nevervisuals.mixins;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.implement.features.modules.hud.ItemCooldowns;
import dev.nevervisuals.implement.features.modules.hud.MaceIndicator;

@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsMixin {
   @Inject(
      method = "renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
      at = @At("TAIL")
   )
   private void never$itemDecorationsTail(Font font, ItemStack stack, int x, int y, String countOverride, CallbackInfo ci) {
      GuiGraphics self = (GuiGraphics)(Object)this;
      MaceIndicator.renderVanillaOverlay(self, font, stack, x, y);
      ItemCooldowns.renderCooldownNumber(self, font, stack, x, y);
   }
}
