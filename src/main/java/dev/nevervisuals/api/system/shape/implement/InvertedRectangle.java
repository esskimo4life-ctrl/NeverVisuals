package dev.nevervisuals.api.system.shape.implement;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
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
import dev.nevervisuals.base.util.render.compat.GLCompat;
import dev.nevervisuals.base.util.render.compat.LegacyShaderProgram;
import dev.nevervisuals.base.util.render.compat.RawShaderDraw;

public class InvertedRectangle implements Shape, QuickImports {
   private final ShaderProgramKey SHADER_KEY = new ShaderProgramKey(
      Identifier.fromNamespaceAndPath("minecraft", "core/round_inverted"), DefaultVertexFormat.POSITION, ShaderDefines.EMPTY
   );
   private static final Vector3f SCRATCH_POS = new Vector3f();
   private static final Vector3f SCRATCH_SIZE = new Vector3f();

   @Override
   public void render(ShapeProperties shape) {
      InvertedRectangleBatch batch = InvertedRectangleBatch.active();
      if (batch != null) {
         batch.submit(shape);
      } else {
         GLCompat.enableBlend();
         GLCompat.blendFuncSeparate(
            GlStateManager.SrcFactor.ONE_MINUS_DST_COLOR,
            GlStateManager.DstFactor.ONE_MINUS_SRC_COLOR,
            GlStateManager.SrcFactor.ONE,
            GlStateManager.DstFactor.ZERO
         );
         GLCompat.disableDepthTest();
         GLCompat.disableCull();
         RenderTarget rt = mc.gameRenderer != null ? mc.getMainRenderTarget() : null;
         int fbW = rt != null && rt.width > 0 ? rt.width : window.getWidth();
         int fbH = rt != null && rt.height > 0 ? rt.height : window.getHeight();
         float scaleX = (float)fbW / Math.max(1.0F, (float)window.getGuiScaledWidth());
         float scaleY = (float)fbH / Math.max(1.0F, (float)window.getGuiScaledHeight());
         Matrix4f matrix4f = shape.getMatrix().last().pose();
         Vector3f pos = matrix4f.transformPosition(shape.getX(), shape.getY(), 0.0F, SCRATCH_POS);
         pos.x *= scaleX;
         pos.y *= scaleY;
         Vector3f size = matrix4f.getScale(SCRATCH_SIZE);
         size.x *= scaleX;
         size.y *= scaleY;
         Vector4f round = shape.getRound().mul(size.y);
         float softness = shape.getSoftness();
         float width = shape.getWidth() * size.x;
         float height = shape.getHeight() * size.y;
         float quadPad = Math.max(1.0F, softness + 1.0F);
         BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
         drawEngine.quad(
            matrix4f, buffer, shape.getX() - quadPad / 2.0F, shape.getY() - quadPad / 2.0F, shape.getWidth() + quadPad, shape.getHeight() + quadPad
         );
         LegacyShaderProgram shader = LegacyShaderProgram.bind(this.SHADER_KEY);
         if (shader != null) {
            shader.getUniformOrDefault("size").set(width, height);
            shader.getUniformOrDefault("location").set(pos.x, fbH - height - pos.y);
            shader.getUniformOrDefault("radius").set(round);
            shader.getUniformOrDefault("softness").set(softness);
            RawShaderDraw.draw(buffer.buildOrThrow());
            GLCompat.disableBlend();
            GLCompat.defaultBlendFunc();
         }
      }
   }
}
