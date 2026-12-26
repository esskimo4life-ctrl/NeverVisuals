package dev.nevervisuals.api.system.shape.implement;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import dev.nevervisuals.api.system.shape.Shape;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.render.compat.GLCompat;
import dev.nevervisuals.base.util.render.compat.LegacyShaderProgram;
import dev.nevervisuals.base.util.render.compat.RawShaderDraw;

public class Arc implements Shape, QuickImports {
   private final ShaderProgramKey SHADER_KEY = new ShaderProgramKey(
      Identifier.fromNamespaceAndPath("minecraft", "core/arc"), DefaultVertexFormat.POSITION, ShaderDefines.EMPTY
   );
   private static final Vector3f SCRATCH_POS = new Vector3f();
   private static final Vector3f SCRATCH_SIZE = new Vector3f();

   @Override
   public void render(ShapeProperties shape) {
      ArcBatch batch = ArcBatch.active();
      if (batch != null) {
         batch.submit(shape);
      } else {
         this.renderDirect(shape);
      }
   }

   public void renderDirect(ShapeProperties shape) {
      GLCompat.enableBlend();
      GLCompat.defaultBlendFunc();
      GLCompat.disableDepthTest();
      GLCompat.disableCull();
      RenderTarget rt = mc.gameRenderer != null ? mc.getMainRenderTarget() : null;
      int fbW = rt != null && rt.width > 0 ? rt.width : window.getWidth();
      int fbH = rt != null && rt.height > 0 ? rt.height : window.getHeight();
      float scaleX = (float)fbW / Math.max(1.0F, (float)window.getGuiScaledWidth());
      float scaleY = (float)fbH / Math.max(1.0F, (float)window.getGuiScaledHeight());
      float alpha = GLCompat.getShaderColor()[3];
      Matrix4f matrix4f = shape.getMatrix().last().pose();
      Vector3f pos = matrix4f.transformPosition(shape.getX(), shape.getY(), 0.0F, SCRATCH_POS);
      pos.x *= scaleX;
      pos.y *= scaleY;
      Vector3f size = matrix4f.getScale(SCRATCH_SIZE);
      size.x *= scaleX;
      size.y *= scaleY;
      Vector4f round = shape.getRound().mul(size.y);
      float width = shape.getWidth() * size.x;
      float height = shape.getHeight() * size.y;
      BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
      drawEngine.quad(matrix4f, buffer, shape.getX(), shape.getY(), shape.getWidth(), shape.getHeight());
      LegacyShaderProgram shader = LegacyShaderProgram.bind(this.SHADER_KEY);
      if (shader != null) {
         shader.getUniformOrDefault("size").set(width, height);
         shader.getUniformOrDefault("location").set(pos.x, fbH - height - pos.y);
         shader.getUniformOrDefault("radius").set(round.x);
         shader.getUniformOrDefault("thickness").set(shape.getThickness());
         shader.getUniformOrDefault("start").set(shape.getStart());
         shader.getUniformOrDefault("end").set(shape.getEnd());
         shader.getUniformOrDefault("color1")
            .set(
               ColorUtil.redf(shape.getColor().x),
               ColorUtil.greenf(shape.getColor().x),
               ColorUtil.bluef(shape.getColor().x),
               ColorUtil.alphaf(ColorUtil.multAlpha(shape.getColor().x, alpha))
            );
         shader.getUniformOrDefault("color2")
            .set(
               ColorUtil.redf(shape.getColor().y),
               ColorUtil.greenf(shape.getColor().y),
               ColorUtil.bluef(shape.getColor().y),
               ColorUtil.alphaf(ColorUtil.multAlpha(shape.getColor().y, alpha))
            );
         RawShaderDraw.draw(buffer.buildOrThrow());
         GLCompat.disableBlend();
      }
   }
}
