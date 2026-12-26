package dev.nevervisuals.mixins.accessor;

import net.minecraft.client.renderer.ShaderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ShaderManager.class)
public interface MotionBlurShaderManagerAccessor {
   @Accessor("compilationCache")
   ShaderManager.CompilationCache nvBlur$getCompilationCache();
}
