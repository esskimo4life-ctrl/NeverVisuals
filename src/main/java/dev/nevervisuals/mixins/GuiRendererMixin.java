package dev.nevervisuals.mixins;

import net.minecraft.client.gui.render.GuiRenderer;

import net.minecraft.client.gui.render.state.GuiItemRenderState;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.api.accessor.IGuiItemAlpha;

@Mixin(GuiRenderer.class)
public class GuiRendererMixin {
   @Unique
   private float never$itemAlpha = 1.0F;

   @Inject(method = "submitBlitFromItemAtlas", at = @At("HEAD"))
   private void never$readItemAlpha(GuiItemRenderState state, float u, float v, int width, int height, CallbackInfo ci) {
      this.never$itemAlpha = (Object)state instanceof IGuiItemAlpha a ? a.never$getAlpha() : 1.0F;
   }

   @ModifyArg(
      method = "submitBlitFromItemAtlas",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/render/state/BlitRenderState;<init>(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/gui/render/TextureSetup;Lorg/joml/Matrix3x2f;IIIIFFFFILnet/minecraft/client/gui/navigation/ScreenRectangle;Lnet/minecraft/client/gui/navigation/ScreenRectangle;)V"
      ),
      index = 11
   )
   private int never$applyItemAlpha(int color) {
      float alpha = this.never$itemAlpha;
      return alpha >= 0.999F ? color : ARGB.scaleRGB(ARGB.multiplyAlpha(color, alpha), alpha);
   }
}
