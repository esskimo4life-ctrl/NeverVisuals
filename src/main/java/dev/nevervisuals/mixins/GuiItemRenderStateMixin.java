package dev.nevervisuals.mixins;

import net.minecraft.client.gui.render.state.GuiItemRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.api.accessor.IGuiItemAlpha;
import dev.nevervisuals.base.util.render.compat.GLCompat;

@Mixin(GuiItemRenderState.class)
public class GuiItemRenderStateMixin implements IGuiItemAlpha {
   @Unique
   private float never$alpha = 1.0F;

   @Inject(method = "<init>", at = @At("RETURN"))
   private void never$captureAlpha(CallbackInfo ci) {
      this.never$alpha = GLCompat.getShaderColor()[3];
   }

   @Override
   public float never$getAlpha() {
      return this.never$alpha;
   }
}
