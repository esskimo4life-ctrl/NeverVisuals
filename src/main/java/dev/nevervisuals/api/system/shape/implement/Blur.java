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

public class Blur implements Shape, QuickImports {
   private final ShaderProgramKey SHADER_KEY = new ShaderProgramKey(
      Identifier.fromNamespaceAndPath("minecraft", "core/blur"), DefaultVertexFormat.POSITION_TEX, ShaderDefines.EMPTY
   );
   private boolean menuLayer = false;
   private static final Vector3f SCRATCH_POS = new Vector3f();
   private static final Vector3f SCRATCH_SIZE = new Vector3f();

   public static void nextFrame() {
      GlobalBlurProcessor.INSTANCE.nextFrame();
   }

   public void resetRegion() {
   }

   public void expandRegion(float guiX, float guiY, float guiW, float guiH) {
   }

   @Override
   public void render(ShapeProperties shape) {
      this.renderDirect(shape);
   }

   public void renderDirect(ShapeProperties shape) {
      if (shape.getWidth() <= 0.0F || shape.getHeight() <= 0.0F) {
         return;
      }
      if (!this.menuLayer) {
         rectangle.renderDirect(shape);
         return;
      }
      GlobalBlurProcessor.INSTANCE.prepareIfNeeded();
      int blurTexId = GlobalBlurProcessor.INSTANCE.getBlurredTexture();
      if (blurTexId <= 0) {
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
      Vector3f pos = matrix4f.transformPosition(shape.getX(), shape.getY(), 0.0F, SCRATCH_POS);
      pos.x *= scaleX;
      pos.y *= scaleY;
      Vector3f size = matrix4f.getScale(SCRATCH_SIZE);
      size.x *= scaleX;
      size.y *= scaleY;
      Vector4f round = shape.getRound().mul(size.y);
      float softness = shape.getSoftness();
      float thickness = shape.getThickness() * (size.y / Math.max(1.0F, scaleY));
      float width = shape.getWidth() * size.x;
      float height = shape.getHeight() * size.y;
      float pad = Math.max(1.0F, softness + 1.0F) * 0.5F;
      float x0 = shape.getX() - pad;
      float y0 = shape.getY() - pad;
      float x1 = shape.getX() + shape.getWidth() + pad;
      float y1 = shape.getY() + shape.getHeight() + pad;
      float padX = pad * size.x;
      float padY = pad * size.y;

      BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
      buffer.addVertex(matrix4f, x0, y0, 0.0F).setUv(-padX, height + padY);
      buffer.addVertex(matrix4f, x0, y1, 0.0F).setUv(-padX, -padY);
      buffer.addVertex(matrix4f, x1, y1, 0.0F).setUv(width + padX, -padY);
      buffer.addVertex(matrix4f, x1, y0, 0.0F).setUv(width + padX, height + padY);

      LegacyShaderProgram shader = LegacyShaderProgram.bind(this.SHADER_KEY);
      if (shader != null) {
         GL13.glActiveTexture(GL13.GL_TEXTURE0);
         GL11.glBindTexture(GL11.GL_TEXTURE_2D, blurTexId);
         shader.getUniformOrDefault("InputSampler").set(0);
         shader.getUniformOrDefault("size").set(width, height);
         shader.getUniformOrDefault("location").set(pos.x, fbH - height - pos.y);
         shader.getUniformOrDefault("radius").set(round);
         shader.getUniformOrDefault("softness").set(softness);
         shader.getUniformOrDefault("thickness").set(thickness);
         shader.getUniformOrDefault("BlurRegionOffset").set(0.0F, 0.0F);
         shader.getUniformOrDefault("BlurRegionSize").set((float) fbW, (float) fbH);
         shader.getUniformOrDefault("color1").set(
            ColorUtil.redf(shape.getColor().x),
            ColorUtil.greenf(shape.getColor().x),
            ColorUtil.bluef(shape.getColor().x),
            ColorUtil.alphaf(ColorUtil.multAlpha(shape.getColor().x, alpha))
         );
         shader.getUniformOrDefault("color2").set(
            ColorUtil.redf(shape.getColor().y),
            ColorUtil.greenf(shape.getColor().y),
            ColorUtil.bluef(shape.getColor().y),
            ColorUtil.alphaf(ColorUtil.multAlpha(shape.getColor().y, alpha))
         );
         shader.getUniformOrDefault("color3").set(
            ColorUtil.redf(shape.getColor().z),
            ColorUtil.greenf(shape.getColor().z),
            ColorUtil.bluef(shape.getColor().z),
            ColorUtil.alphaf(ColorUtil.multAlpha(shape.getColor().z, alpha))
         );
         shader.getUniformOrDefault("color4").set(
            ColorUtil.redf(shape.getColor().w),
            ColorUtil.greenf(shape.getColor().w),
            ColorUtil.bluef(shape.getColor().w),
            ColorUtil.alphaf(ColorUtil.multAlpha(shape.getColor().w, alpha))
         );
         shader.getUniformOrDefault("outlineColor").set(
            ColorUtil.redf(shape.getOutlineColor()),
            ColorUtil.greenf(shape.getOutlineColor()),
            ColorUtil.bluef(shape.getOutlineColor()),
            ColorUtil.alphaf(ColorUtil.multAlpha(shape.getOutlineColor(), alpha))
         );
         RawShaderDraw.draw(buffer.buildOrThrow());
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

   public void setup() {
      // Lazy: blur is prepared only when Blur.renderDirect() or LiquidGlass actually draws.
   }

   public void setupMenu() {
      this.menuLayer = true;
      GlobalBlurProcessor.INSTANCE.prepareIfNeeded();
   }

   public void endMenu() {
      this.menuLayer = false;
   }
}
