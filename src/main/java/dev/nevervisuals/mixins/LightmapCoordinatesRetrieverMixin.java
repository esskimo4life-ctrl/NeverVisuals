package dev.nevervisuals.mixins;

import it.unimi.dsi.fastutil.ints.Int2IntFunction;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.blockentity.BrightnessCombiner;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.implement.features.modules.world.Light;

@Environment(EnvType.CLIENT)
@Mixin(BrightnessCombiner.class)
public class LightmapCoordinatesRetrieverMixin<S extends BlockEntity> {
   @Inject(
      method = "acceptDouble(Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/level/block/entity/BlockEntity;)Lit/unimi/dsi/fastutil/ints/Int2IntFunction;",
      at = @At("RETURN"),
      cancellable = true
   )
   private void modifyLightmapFromBoth(S blockEntity, S blockEntity2, CallbackInfoReturnable<Int2IntFunction> cir) {
      Light light = Light.getInstance();
      if (light != null && light.isState()) {
         Int2IntFunction original = (Int2IntFunction)cir.getReturnValue();
         cir.setReturnValue((Int2IntFunction)i -> {
            int originalValue = original.applyAsInt(i);
            return this.applyColorToLightmap(originalValue, light);
         });
      }
   }

   @Inject(
      method = "acceptSingle(Lnet/minecraft/world/level/block/entity/BlockEntity;)Lit/unimi/dsi/fastutil/ints/Int2IntFunction;",
      at = @At("RETURN"),
      cancellable = true
   )
   private void modifyLightmapFrom(S blockEntity, CallbackInfoReturnable<Int2IntFunction> cir) {
      Light light = Light.getInstance();
      if (light != null && light.isState()) {
         Int2IntFunction original = (Int2IntFunction)cir.getReturnValue();
         cir.setReturnValue((Int2IntFunction)i -> {
            int originalValue = original.applyAsInt(i);
            return this.applyColorToLightmap(originalValue, light);
         });
      }
   }

   @Inject(method = "acceptNone()Lit/unimi/dsi/fastutil/ints/Int2IntFunction;", at = @At("RETURN"), cancellable = true)
   private void modifyLightmapFallback(CallbackInfoReturnable<Int2IntFunction> cir) {
      Light light = Light.getInstance();
      if (light != null && light.isState()) {
         Int2IntFunction original = (Int2IntFunction)cir.getReturnValue();
         cir.setReturnValue((Int2IntFunction)i -> {
            int originalValue = original.applyAsInt(i);
            return this.applyColorToLightmap(originalValue, light);
         });
      }
   }

   @Unique
   private int applyColorToLightmap(int lightmapCoords, Light light) {
      int blockLight = LightTexture.block(lightmapCoords);
      int skyLight = LightTexture.sky(lightmapCoords);
      int color = light.getUseCustomLightColor().isValue() ? light.getLightColor().getColor() : ColorUtil.getClientColor();
      float red = ColorUtil.redf(color);
      float green = ColorUtil.greenf(color);
      float blue = ColorUtil.bluef(color);
      float brightness = (red + green + blue) / 3.0F;
      int modifiedBlockLight = Math.min(15, (int)(blockLight * (1.0F + brightness * 0.5F)));
      int modifiedSkyLight = Math.min(15, (int)(skyLight * (1.0F + brightness * 0.5F)));
      return LightTexture.pack(modifiedBlockLight, modifiedSkyLight);
   }
}
