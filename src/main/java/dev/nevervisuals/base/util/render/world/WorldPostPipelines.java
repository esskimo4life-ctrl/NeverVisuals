package dev.nevervisuals.base.util.render.world;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.function.Consumer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class WorldPostPipelines {
   public static final TextureFormat EFFECT_FORMAT = TextureFormat.RGBA8;
   public static final TextureFormat MASK_RAW_FORMAT = TextureFormat.RGBA8;
   public static final TextureFormat SKY_CLOUDS_FORMAT = TextureFormat.RGBA8;
   public static final TextureFormat RTX_RAY_FORMAT = TextureFormat.RGBA8;

   private static final Consumer<RenderPipeline.Builder> KAWASE_DOWN_LAYOUT = builder -> builder
      .withSampler("CurrentInput")
      .withUniform("KawaseDownUniforms", UniformType.UNIFORM_BUFFER);

   private static final Consumer<RenderPipeline.Builder> KAWASE_UP_LAYOUT = builder -> builder
      .withSampler("CurrentInput")
      .withUniform("KawaseUpUniforms", UniformType.UNIFORM_BUFFER);




   private static final Consumer<RenderPipeline.Builder> RTX_REFLECTION_LAYOUT = builder -> builder
      .withSampler("SceneSampler")
      .withSampler("BlurredSampler")
      .withSampler("DepthSampler")
      .withUniform("RtxReflectionUniforms", UniformType.UNIFORM_BUFFER);

   private static final Consumer<RenderPipeline.Builder> RTX_RAY_OCCLUSION_LAYOUT = builder -> builder
      .withSampler("SceneSampler")
      .withSampler("DepthSampler")
      .withUniform("RtxRayUniforms", UniformType.UNIFORM_BUFFER);

   private static final Consumer<RenderPipeline.Builder> RTX_RAY_LAYOUT = builder -> builder
      .withSampler("OcclusionSampler")
      .withUniform("RtxRayUniforms", UniformType.UNIFORM_BUFFER);

   private static final Consumer<RenderPipeline.Builder> SATURATION_LAYOUT = builder -> builder
      .withSampler("SceneSampler")
      .withUniform("SaturationUniforms", UniformType.UNIFORM_BUFFER);

   private static final Consumer<RenderPipeline.Builder> FOG_BLUR_LAYOUT = builder -> builder
      .withSampler("SceneSampler")
      .withSampler("BlurSampler")
      .withSampler("DepthSampler")
      .withUniform("FogBlurUniforms", UniformType.UNIFORM_BUFFER);

   private static final Consumer<RenderPipeline.Builder> DISCHARGE_MASK_LAYOUT = builder -> builder
      .withSampler("Sampler0");

   private static final Consumer<RenderPipeline.Builder> DISCHARGE_BLUR_LAYOUT = builder -> builder
      .withSampler("Sampler0")
      .withUniform("TargetDischargeBlurUniforms", UniformType.UNIFORM_BUFFER);

   private static final Consumer<RenderPipeline.Builder> DISCHARGE_COMPOSITE_LAYOUT = builder -> builder
      .withSampler("Sampler0")
      .withSampler("Sampler1")
      .withUniform("TargetDischargeUniforms", UniformType.UNIFORM_BUFFER);

   // ---- Kawase Blur ----
   public static final RenderPipeline ESP_KAWASE_DOWN = postPipeline(
      "blurs/kawase_down", "nevervisuals:post/blurs/esp_kawase_down", KAWASE_DOWN_LAYOUT, null
   );
   public static final RenderPipeline ESP_KAWASE_UP = postPipeline(
      "blurs/kawase_up", "nevervisuals:post/blurs/esp_kawase_up", KAWASE_UP_LAYOUT, null
   );
   public static final RenderPipeline HDR_KAWASE_DOWN = postPipeline(
      "blurs/hdr_kawase_down", "nevervisuals:post/blurs/esp_kawase_down", KAWASE_DOWN_LAYOUT, null
   );
   public static final RenderPipeline HDR_KAWASE_UP = postPipeline(
      "blurs/hdr_kawase_up", "nevervisuals:post/blurs/esp_kawase_up", KAWASE_UP_LAYOUT, null
   );


   // ---- RTX / Fog ----
   public static final RenderPipeline RTX_REFLECTIONS = postPipeline(
      "world/rtx_reflections", "nevervisuals:world/rtx_reflections", RTX_REFLECTION_LAYOUT, null
   );
   public static final RenderPipeline RTX_RAY_OCCLUSION = postPipeline(
      "world/rtx_ray_occlusion", "nevervisuals:world/rtx_ray_occlusion", RTX_RAY_OCCLUSION_LAYOUT, null
   );
   public static final RenderPipeline RTX_RAYS = postPipeline(
      "world/rtx_rays", "nevervisuals:world/rtx_rays", RTX_RAY_LAYOUT, BlendFunction.LIGHTNING
   );
   public static final RenderPipeline WORLD_SATURATION = postPipeline(
      "world/saturation", "nevervisuals:post/world_saturation", SATURATION_LAYOUT, null
   );
   public static final RenderPipeline FOG_BLUR = postPipeline(
      "world/fog_blur", "nevervisuals:post/fog_blur", FOG_BLUR_LAYOUT, null
   );

   // ---- TargetESP Discharge ----
   public static final RenderPipeline TARGET_DISCHARGE_MASK = postPipeline(
      "targetesp/discharge_mask", "nevervisuals:post/target_discharge_mask", DISCHARGE_MASK_LAYOUT, null
   );
   public static final RenderPipeline TARGET_DISCHARGE_BLUR = postPipeline(
      "targetesp/discharge_blur", "nevervisuals:post/target_discharge_blur", DISCHARGE_BLUR_LAYOUT, null
   );
   public static final RenderPipeline TARGET_DISCHARGE_COMPOSITE = postPipeline(
      "targetesp/discharge_composite",
      "nevervisuals:post/target_discharge",
      DISCHARGE_COMPOSITE_LAYOUT,
      BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA
   );

   private static RenderPipeline postPipeline(
      String name,
      String fragment,
      Consumer<RenderPipeline.Builder> layout,
      BlendFunction blendFunction
   ) {
      RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
         .withLocation(Identifier.parse("nevervisuals:pipeline/" + name))
         .withVertexShader(Identifier.parse("nevervisuals:post/world_quad"))
         .withFragmentShader(Identifier.parse(fragment))
         .withVertexFormat(DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.TRIANGLES)
         .withCull(false)
         .withColorWrite(true, true);
      if (blendFunction != null) {
         builder.withBlend(blendFunction);
      } else {
         builder.withoutBlend();
      }
      layout.accept(builder);
      return builder.build();
   }

   private WorldPostPipelines() {
   }
}
