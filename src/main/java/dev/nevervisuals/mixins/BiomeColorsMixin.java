package dev.nevervisuals.mixins;

import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ColorResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nevervisuals.base.util.render.world.WorldThemeVisuals;

@Mixin(BiomeColors.class)
public abstract class BiomeColorsMixin {
   @Inject(method = "getAverageColor", at = @At("RETURN"), cancellable = true)
   private static void never$applyWorldThemeTint(BlockAndTintGetter level, BlockPos pos, ColorResolver resolver, CallbackInfoReturnable<Integer> cir) {
      if (WorldThemeVisuals.theme() == null) {
         return;
      }

      int kind;
      if (resolver == BiomeColors.GRASS_COLOR_RESOLVER) {
         kind = WorldThemeVisuals.GRASS;
      } else if (resolver == BiomeColors.FOLIAGE_COLOR_RESOLVER) {
         kind = WorldThemeVisuals.FOLIAGE;
      } else if (resolver == BiomeColors.DRY_FOLIAGE_COLOR_RESOLVER) {
         kind = WorldThemeVisuals.DRY_FOLIAGE;
      } else if (resolver == BiomeColors.WATER_COLOR_RESOLVER) {
         kind = WorldThemeVisuals.WATER;
      } else {
         return;
      }

      cir.setReturnValue(WorldThemeVisuals.tint(kind, cir.getReturnValue()));
   }
}
