package dev.nevervisuals.base.util.render.world;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.base.util.render.compat.RawFramebuffer;
import dev.nevervisuals.base.util.render.compat.RawGlState;
import dev.nevervisuals.base.util.render.shader.Shader;
import dev.nevervisuals.implement.features.modules.world.WorldTheme;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/**
 * GLES 3.2 / MobileGlues safe procedural sky renderer.
 * Supports: Water, Caustic, Thunder, Pulsar.
 */
public final class CustomSkyRenderer {
   private static final Map<String, Shader> SHADERS = new HashMap<>();
   private static int vao = -1;
   private static int vbo = -1;
   private static boolean disabledByError = false;

   private CustomSkyRenderer() {
   }

   public static boolean isCustomSkyActive() {
      if (disabledByError) {
         return false;
      }
      WorldTheme mod = WorldTheme.getInstance();
      return mod != null && mod.isEnabled() && mod.customSky.isValue() && !"Standard".equals(mod.skyType.getSelected());
   }

   public static boolean renderCustomSky() {
      if (!isCustomSkyActive()) {
         return false;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null || mc.gameRenderer == null || mc.getWindow() == null) {
         return false;
      }
      WorldTheme mod = WorldTheme.getInstance();
      String type = mod.skyType.getSelected().toLowerCase(java.util.Locale.ROOT);
      try {
         RenderTarget target = mc.getMainRenderTarget();
         if (!RawFramebuffer.isUsable(target)) {
            return false;
         }
         Shader shader = SHADERS.computeIfAbsent(type, k -> new Shader("sky", "custom_sky_" + k));
         ensureQuad();
         try (RawGlState ignored = RawGlState.capture(); RawFramebuffer.Binding ignoredFb = RawFramebuffer.bind(target)) {
            float sw = target.width;
            float sh = target.height;
            Camera cam = mc.gameRenderer.getMainCamera();
            float yawRad = (float)Math.toRadians(-cam.yRot());
            float pitchRad = (float)Math.toRadians(cam.xRot());
            float fov = mc.options.fov().get().floatValue();

            int c = mod.getEffectiveSkyColor();
            float r = ((c >> 16) & 0xFF) / 255.0F;
            float g = ((c >> 8) & 0xFF) / 255.0F;
            float b = (c & 0xFF) / 255.0F;

            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GlStateManager._blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            GL11.glDepthMask(false);

            shader.bind();
            shader.setUniform1f("uTime", (float)(System.currentTimeMillis() % 10_000_000L) / 1000.0F);
            shader.setUniform2f("uResolution", sw, sh);
            shader.setUniform3f("uColor", r, g, b);
            shader.setUniform1f("uAlpha", 1.0F);
            shader.setUniform1f("uSpeed", mod.skySpeed.getValue());
            shader.setUniform1f("uScale", mod.skyScale.getValue());
            shader.setUniform1f("uIntensity", 0.015F);
            shader.setUniform2f("uCameraDir", yawRad, pitchRad);
            shader.setUniform1f("uFov", fov);
            if ("thunder".equals(type)) {
               shader.setUniform1f("uThunderInterval", 3.5F);
               shader.setUniform1f("uThunderChance", 0.55F);
               shader.setUniform1f("uThunderGlow", 0.9F);
            }

            GL30.glBindVertexArray(vao);
            GL11.glDrawArrays(GL11.GL_TRIANGLE_STRIP, 0, 4);
            GL30.glBindVertexArray(0);
            shader.unbind();
         }
         return true;
      } catch (Throwable t) {
         disabledByError = true;
         LoggerUtil.error("[NeverVisuals] CustomSkyRenderer disabled after GL/shader error: " + t.getMessage());
         return false;
      }
   }

   private static void ensureQuad() {
      if (vao != -1) {
         return;
      }
      float[] verts = new float[]{-1.0F, -1.0F, 1.0F, -1.0F, -1.0F, 1.0F, 1.0F, 1.0F};
      vao = GL30.glGenVertexArrays();
      vbo = GL15.glGenBuffers();
      GL30.glBindVertexArray(vao);
      GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
      GL15.glBufferData(GL15.GL_ARRAY_BUFFER, verts, GL15.GL_STATIC_DRAW);
      GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 8, 0L);
      GL20.glEnableVertexAttribArray(0);
      GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
      GL30.glBindVertexArray(0);
   }
}
