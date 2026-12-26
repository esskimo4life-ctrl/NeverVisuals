package dev.nevervisuals.api.system.shape.implement;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import dev.nevervisuals.api.system.blur.GlobalBlurProcessor;
import dev.nevervisuals.api.system.shape.Shape;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.render.compat.GLCompat;
import dev.nevervisuals.base.util.render.compat.LegacyShaderProgram;
import dev.nevervisuals.base.util.render.compat.RawShaderDraw;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.features.modules.client.Theme;

public class LiquidGlass implements Shape, QuickImports {
   private static final ShaderProgramKey SHADER_KEY = new ShaderProgramKey(
      Identifier.fromNamespaceAndPath("minecraft", "core/liquid_glass"), DefaultVertexFormat.POSITION_TEX, ShaderDefines.EMPTY
   );
   private static final Vector3f SCRATCH_POS = new Vector3f();
   private static final Vector3f SCRATCH_SIZE = new Vector3f();

   @Override
   public void render(ShapeProperties shape) {
      this.render(shape, 18.0F, 1.0F, 2.2F, 22.0F, 0.72F);
   }

   public void render(
      ShapeProperties shape,
      float refractStrength,
      float rimStrength,
      float chromatic,
      float edgeBand,
      float blurMix
   ) {
      if (shape.getWidth() <= 0.0F || shape.getHeight() <= 0.0F) {
         return;
      }

      Theme theme = Theme.getInstance();
      if (theme != null) {
         rectangle.renderDirect(shape);
         return;
      }

      GlobalBlurProcessor.INSTANCE.prepareIfNeeded();
      int blurTexId = GlobalBlurProcessor.INSTANCE.getBlurredTexture();
      int sceneTexId = GlobalBlurProcessor.INSTANCE.getSceneTexture();
      if (blurTexId <= 0 || sceneTexId <= 0) {
         rectangle.renderDirect(shape);
         return;
      }

      GLCompat.enableBlend();
      GLCompat.defaultBlendFunc();
      GLCompat.disableDepthTest();
      GLCompat.disableCull();

      RenderTarget rt = mc.gameRenderer != null ? mc.getMainRenderTarget() : null;
      int fbW = rt != null && rt.width > 0 ? rt.width : window.getWidth();
      int fbH = rt != null && rt.height > 0 ? rt.height : window.getHeight();
      float scaleX = (float) fbW / Math.max(1.0F, (float) window.getGuiScaledWidth());
      float scaleY = (float) fbH / Math.max(1.0F, (float) window.getGuiScaledHeight());
      float alpha = GLCompat.getShaderColor()[3];

      Matrix4f matrix4f = shape.getMatrix().last().pose();
      matrix4f.transformPosition(shape.getX(), shape.getY(), 0.0F, SCRATCH_POS);
      Vector3f scale = matrix4f.getScale(SCRATCH_SIZE);
      scale.x *= scaleX;
      scale.y *= scaleY;
      Vector4f round = shape.getRound().mul(scale.y);
      float width = shape.getWidth() * scale.x;
      float height = shape.getHeight() * scale.y;

      float pad = 1.0F;
      float x0 = shape.getX() - pad;
      float y0 = shape.getY() - pad;
      float x1 = shape.getX() + shape.getWidth() + pad;
      float y1 = shape.getY() + shape.getHeight() + pad;
      float padX = pad * scale.x;
      float padY = pad * scale.y;

      BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
      buffer.addVertex(matrix4f, x0, y0, 0.0F).setUv(-padX, height + padY);
      buffer.addVertex(matrix4f, x0, y1, 0.0F).setUv(-padX, -padY);
      buffer.addVertex(matrix4f, x1, y1, 0.0F).setUv(width + padX, -padY);
      buffer.addVertex(matrix4f, x1, y0, 0.0F).setUv(width + padX, height + padY);

      LegacyShaderProgram shader = LegacyShaderProgram.bind(SHADER_KEY);
      if (shader != null) {
         GL13.glActiveTexture(GL13.GL_TEXTURE0);
         GL11.glBindTexture(GL11.GL_TEXTURE_2D, blurTexId);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
         shader.getUniformOrDefault("Sampler0").set(0);

         GL13.glActiveTexture(GL13.GL_TEXTURE1);
         GL11.glBindTexture(GL11.GL_TEXTURE_2D, sceneTexId);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
         shader.getUniformOrDefault("SceneSampler").set(1);

         shader.getUniformOrDefault("size").set(width, height);
         shader.getUniformOrDefault("radius").set(round);
         shader.getUniformOrDefault("texSize").set((float) fbW, (float) fbH);

         int tint = shape.getColor().x;
         shader.getUniformOrDefault("tintColor").set(
            ColorUtil.redf(tint),
            ColorUtil.greenf(tint),
            ColorUtil.bluef(tint),
            ColorUtil.alphaf(ColorUtil.multAlpha(tint, alpha))
         );
         int rim = shape.getOutlineColor();
         shader.getUniformOrDefault("outlineColor").set(
            ColorUtil.redf(rim),
            ColorUtil.greenf(rim),
            ColorUtil.bluef(rim),
            ColorUtil.alphaf(ColorUtil.multAlpha(rim, alpha))
         );

         float avgScale = (scale.x + scale.y) * 0.5F;
         shader.getUniformOrDefault("refractStrength").set(refractStrength * avgScale);
         shader.getUniformOrDefault("rimStrength").set(rimStrength);
         shader.getUniformOrDefault("chromatic").set(chromatic * avgScale);
         shader.getUniformOrDefault("edgeBand").set(edgeBand * avgScale);
         shader.getUniformOrDefault("blurMix").set(blurMix);

         RawShaderDraw.draw(buffer.buildOrThrow());

         GL13.glActiveTexture(GL13.GL_TEXTURE1);
         GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
         GL13.glActiveTexture(GL13.GL_TEXTURE0);
         GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
         LegacyShaderProgram.restoreEngineProgram();
      } else {
         var built = buffer.build();
         if (built != null) {
            built.close();
         }
         rectangle.renderDirect(shape);
      }
      GLCompat.disableBlend();
   }
}
