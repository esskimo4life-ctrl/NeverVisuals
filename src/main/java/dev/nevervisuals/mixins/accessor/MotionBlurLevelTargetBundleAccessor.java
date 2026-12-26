package dev.nevervisuals.mixins.accessor;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.ResourceHandle;
import net.minecraft.client.renderer.LevelTargetBundle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LevelTargetBundle.class)
public interface MotionBlurLevelTargetBundleAccessor {
   @Accessor("main")
   ResourceHandle<RenderTarget> nvBlur$getMain();

   @Accessor("main")
   void nvBlur$setMain(ResourceHandle<RenderTarget> handle);
}
