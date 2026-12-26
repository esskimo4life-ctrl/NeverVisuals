package dev.nevervisuals.mixins.accessor;

import com.mojang.blaze3d.buffers.GpuBuffer;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.PostPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PostPass.class)
public interface MotionBlurPostPassAccessor {
   @Accessor("customUniforms")
   Map<String, GpuBuffer> nvBlur$getCustomUniforms();

   @Accessor("inputs")
   List<PostPass.Input> nvBlur$getInputs();
}
