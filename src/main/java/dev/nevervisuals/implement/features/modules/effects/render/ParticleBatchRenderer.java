package dev.nevervisuals.implement.features.modules.effects.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ArrayBlockingQueue;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import dev.nevervisuals.api.feature.module.IParticleModule;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.particle.ParticleColorUtil;
import dev.nevervisuals.base.util.render.Render3DUtil;
import dev.nevervisuals.base.util.render.compat.GLCompat;

public class ParticleBatchRenderer implements QuickImports {
   private static final int MATRIX_POOL_SIZE = 256;
   private static final Queue<Matrix4f> MATRIX_POOL = new ArrayBlockingQueue<>(256);
   private static final ArrayDeque<ParticleBatchRenderer.TexturedParticleData> TEXTURED_PARTICLES;
   private static final ArrayDeque<ParticleBatchRenderer.CubeParticleData> CUBE_PARTICLES;
   private static final ArrayDeque<ParticleBatchRenderer.PyramidParticleData> PYRAMID_PARTICLES;
   private static final ArrayDeque<ParticleBatchRenderer.TextParticleData> TEXT_PARTICLES;
   private static final ArrayDeque<ParticleBatchRenderer.BloomParticleData> BLOOM_PARTICLES;
   private static final ArrayDeque<ParticleBatchRenderer.FireflyTrailData> FIREFLY_TRAILS;
   private static final ArrayDeque<ParticleBatchRenderer.BubbleParticleData> BUBBLE_PARTICLES;
   private static final ArrayDeque<ParticleBatchRenderer.GhostParticleData> GHOST_PARTICLES;
   private static final ArrayDeque<ParticleBatchRenderer.AmbientTexturedParticleData> AMBIENT_TEXTURED_PARTICLES;
   private static final Map<Identifier, List<ParticleBatchRenderer.TexturedParticleData>> TEXTURED_GROUPS;
   private static final Map<Identifier, List<ParticleBatchRenderer.AmbientTexturedParticleData>> AMBIENT_GROUPS;
   private static final Map<Identifier, List<ParticleBatchRenderer.BubbleParticleData>> BUBBLE_GROUPS;
   private static final Map<ParticleBatchRenderer.GhostGroupKey, List<ParticleBatchRenderer.GhostParticleData>> GHOST_GROUPS;
   private static final float SQRT_3;
   private static final float SQRT_6;

   private static Matrix4f acquireMatrix(Matrix4f source) {
      Matrix4f matrix = MATRIX_POOL.poll();
      if (matrix == null) {
         matrix = new Matrix4f();
      }

      return matrix.set(source);
   }

   private static void releaseMatrix(Matrix4f matrix) {
      if (MATRIX_POOL.size() < 256) {
         MATRIX_POOL.offer(matrix);
      }
   }

   public static void queueTexturedParticle(
      PoseStack matrices, Identifier texture, float size, float alpha, int color, boolean useVertexGradient, int[] gradientColors, IParticleModule module
   ) {
      TEXTURED_PARTICLES.add(
         new ParticleBatchRenderer.TexturedParticleData(
            acquireMatrix(matrices.last().pose()), texture, size, alpha, color, useVertexGradient, gradientColors, module
         )
      );
   }

   public static void queueCubeParticle(PoseStack matrices, float size, float alpha, int color) {
      CUBE_PARTICLES.add(new ParticleBatchRenderer.CubeParticleData(acquireMatrix(matrices.last().pose()), size, alpha, color));
   }

   public static void queuePyramidParticle(PoseStack matrices, float size, float alpha, int color) {
      PYRAMID_PARTICLES.add(new ParticleBatchRenderer.PyramidParticleData(acquireMatrix(matrices.last().pose()), size, alpha, color));
   }

   public static void queueTextParticle(PoseStack matrices, String text, int color) {
      TEXT_PARTICLES.add(new ParticleBatchRenderer.TextParticleData(acquireMatrix(matrices.last().pose()), text, color));
   }

   public static void queueBloomParticle(
      PoseStack matrices, float size, float alpha, boolean useVertexGradient, int[] gradientColors, IParticleModule module, int colorOffset
   ) {
      BLOOM_PARTICLES.add(
         new ParticleBatchRenderer.BloomParticleData(acquireMatrix(matrices.last().pose()), size, alpha, useVertexGradient, gradientColors, module, colorOffset)
      );
   }

   public static void queueFireflyTrail(Matrix4f matrix, float size, int color) {
      FIREFLY_TRAILS.add(new ParticleBatchRenderer.FireflyTrailData(acquireMatrix(matrix), size, color));
   }

   public static void queueBubble(PoseStack matrices, Identifier texture, float scale, int color1, int color2, int color3, int color4) {
      BUBBLE_PARTICLES.add(new ParticleBatchRenderer.BubbleParticleData(acquireMatrix(matrices.last().pose()), texture, scale, color1, color2, color3, color4));
   }

   public static void queueGhost(Matrix4f matrix, Identifier texture, float scale, int color, String blendMode) {
      GHOST_PARTICLES.add(new ParticleBatchRenderer.GhostParticleData(acquireMatrix(matrix), texture, scale, color, blendMode));
   }

   private static boolean guiPass = false;

   private static void beginDepth() {
      if (guiPass) {
         GLCompat.disableDepthTest();
      } else {
         GLCompat.enableDepthTest();
      }
   }

   public static void renderBatchesGui() {
      guiPass = true;
      try {
         renderBatches();
      } finally {
         guiPass = false;
      }
   }

   public static void renderBatches() {
      if (!BLOOM_PARTICLES.isEmpty()) {
         renderBloomBatch();
      }

      if (!TEXTURED_PARTICLES.isEmpty()) {
         renderTexturedBatch();
      }

      if (!AMBIENT_TEXTURED_PARTICLES.isEmpty()) {
         renderAmbientTexturedBatch();
      }

      if (!FIREFLY_TRAILS.isEmpty()) {
         renderFireflyBatch();
      }

      if (!CUBE_PARTICLES.isEmpty()) {
         renderCubeBatch();
      }

      if (!PYRAMID_PARTICLES.isEmpty()) {
         renderPyramidBatch();
      }

      if (!TEXT_PARTICLES.isEmpty()) {
         renderTextBatch();
      }

      if (!BUBBLE_PARTICLES.isEmpty()) {
         renderBubbleBatch();
      }

      if (!GHOST_PARTICLES.isEmpty()) {
         renderGhostBatch();
      }
   }

   private static void renderTexturedBatch() {
      beginDepth();
      GLCompat.enableBlend();
      GLCompat.depthMask(false);
      GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
      GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
      TEXTURED_GROUPS.values().forEach(List::clear);

      while (!TEXTURED_PARTICLES.isEmpty()) {
         ParticleBatchRenderer.TexturedParticleData data = TEXTURED_PARTICLES.poll();
         TEXTURED_GROUPS.computeIfAbsent(data.texture, k -> new ArrayList<>()).add(data);
      }

      TEXTURED_GROUPS.forEach((texture, particles) -> {
         if (!particles.isEmpty()) {
            GLCompat.setShaderTexture(0, texture);
            BufferBuilder bufferBuilder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

            for (ParticleBatchRenderer.TexturedParticleData datax : particles) {
               if (datax.useVertexGradient && datax.gradientColors != null) {
                  int col1 = ParticleColorUtil.getVertexGradientColor(0, datax.gradientColors, datax.alpha);
                  int col2 = ParticleColorUtil.getVertexGradientColor(90, datax.gradientColors, datax.alpha);
                  int col3 = ParticleColorUtil.getVertexGradientColor(180, datax.gradientColors, datax.alpha);
                  int col4 = ParticleColorUtil.getVertexGradientColor(270, datax.gradientColors, datax.alpha);
                  bufferBuilder.addVertex(datax.matrix, 0.0F, datax.size, 0.0F).setUv(0.0F, 1.0F).setColor(col1);
                  bufferBuilder.addVertex(datax.matrix, datax.size, datax.size, 0.0F).setUv(1.0F, 1.0F).setColor(col2);
                  bufferBuilder.addVertex(datax.matrix, datax.size, 0.0F, 0.0F).setUv(1.0F, 0.0F).setColor(col3);
                  bufferBuilder.addVertex(datax.matrix, 0.0F, 0.0F, 0.0F).setUv(0.0F, 0.0F).setColor(col4);
               } else {
                  bufferBuilder.addVertex(datax.matrix, 0.0F, datax.size, 0.0F).setUv(0.0F, 1.0F).setColor(datax.color);
                  bufferBuilder.addVertex(datax.matrix, datax.size, datax.size, 0.0F).setUv(1.0F, 1.0F).setColor(datax.color);
                  bufferBuilder.addVertex(datax.matrix, datax.size, 0.0F, 0.0F).setUv(1.0F, 0.0F).setColor(datax.color);
                  bufferBuilder.addVertex(datax.matrix, 0.0F, 0.0F, 0.0F).setUv(0.0F, 0.0F).setColor(datax.color);
               }

               releaseMatrix(datax.matrix);
            }

            BufferRenderer.drawWithGlobalProgram(bufferBuilder.buildOrThrow());
         }
      });
      GLCompat.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
      GLCompat.depthMask(true);
      GLCompat.disableBlend();
      GLCompat.disableDepthTest();
   }

   private static void renderCubeBatch() {
      GLCompat.enableBlend();
      GLCompat.defaultBlendFunc();
      GLCompat.setShader(ShaderProgramKeys.POSITION_COLOR);
      beginDepth();
      BufferBuilder bufferBuilder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

      while (!CUBE_PARTICLES.isEmpty()) {
         ParticleBatchRenderer.CubeParticleData data = CUBE_PARTICLES.poll();
         float half = data.size / 2.0F;
         int color = data.color;
         appendParticleLine(bufferBuilder, data.matrix, -half, -half, -half, half, -half, -half, color);
         appendParticleLine(bufferBuilder, data.matrix, half, -half, -half, half, -half, half, color);
         appendParticleLine(bufferBuilder, data.matrix, half, -half, half, -half, -half, half, color);
         appendParticleLine(bufferBuilder, data.matrix, -half, -half, half, -half, -half, -half, color);
         appendParticleLine(bufferBuilder, data.matrix, -half, half, -half, half, half, -half, color);
         appendParticleLine(bufferBuilder, data.matrix, half, half, -half, half, half, half, color);
         appendParticleLine(bufferBuilder, data.matrix, half, half, half, -half, half, half, color);
         appendParticleLine(bufferBuilder, data.matrix, -half, half, half, -half, half, -half, color);
         appendParticleLine(bufferBuilder, data.matrix, -half, -half, -half, -half, half, -half, color);
         appendParticleLine(bufferBuilder, data.matrix, half, -half, -half, half, half, -half, color);
         appendParticleLine(bufferBuilder, data.matrix, half, -half, half, half, half, half, color);
         appendParticleLine(bufferBuilder, data.matrix, -half, -half, half, -half, half, half, color);
         appendParticleLine(bufferBuilder, data.matrix, -half, -half, -half, half, half, half, color);
         appendParticleLine(bufferBuilder, data.matrix, half, -half, -half, -half, half, half, color);
         appendParticleLine(bufferBuilder, data.matrix, half, -half, half, -half, half, -half, color);
         appendParticleLine(bufferBuilder, data.matrix, -half, -half, half, half, half, -half, color);
         releaseMatrix(data.matrix);
      }

      BufferRenderer.drawWithGlobalProgram(bufferBuilder.buildOrThrow());
      GLCompat.enableDepthTest();
      GLCompat.disableBlend();
      GLCompat.disableDepthTest();
   }

   private static void renderPyramidBatch() {
      GLCompat.enableBlend();
      GLCompat.defaultBlendFunc();
      GLCompat.setShader(ShaderProgramKeys.POSITION_COLOR);
      beginDepth();
      BufferBuilder bufferBuilder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

      while (!PYRAMID_PARTICLES.isEmpty()) {
         ParticleBatchRenderer.PyramidParticleData data = PYRAMID_PARTICLES.poll();
         int color = data.color;
         float v1x = 0.0F;
         float v1y = 0.0F;
         float v1z = data.size * SQRT_6 / 4.0F;
         float v2x = -data.size / 2.0F;
         float v2y = -data.size * SQRT_3 / 6.0F;
         float v2z = -data.size * SQRT_6 / 12.0F;
         float v3x = data.size / 2.0F;
         float v3y = -data.size * SQRT_3 / 6.0F;
         float v3z = -data.size * SQRT_6 / 12.0F;
         float v4x = 0.0F;
         float v4y = data.size * SQRT_3 / 3.0F;
         float v4z = -data.size * SQRT_6 / 12.0F;
         appendParticleLine(bufferBuilder, data.matrix, v2x, v2y, v2z, v3x, v3y, v3z, color);
         appendParticleLine(bufferBuilder, data.matrix, v3x, v3y, v3z, v4x, v4y, v4z, color);
         appendParticleLine(bufferBuilder, data.matrix, v4x, v4y, v4z, v2x, v2y, v2z, color);
         appendParticleLine(bufferBuilder, data.matrix, v1x, v1y, v1z, v2x, v2y, v2z, color);
         appendParticleLine(bufferBuilder, data.matrix, v1x, v1y, v1z, v3x, v3y, v3z, color);
         appendParticleLine(bufferBuilder, data.matrix, v1x, v1y, v1z, v4x, v4y, v4z, color);
         releaseMatrix(data.matrix);
      }

      BufferRenderer.drawWithGlobalProgram(bufferBuilder.buildOrThrow());
      GLCompat.enableDepthTest();
      GLCompat.disableBlend();
      GLCompat.disableDepthTest();
   }

   private static void appendParticleLine(BufferBuilder buffer, Matrix4f matrix, float x1, float y1, float z1, float x2, float y2, float z2, int color) {
      Render3DUtil.appendBillboardLineQuad(buffer, matrix, x1, y1, z1, x2, y2, z2, color, color, 1.0F);
   }

   private static void renderTextBatch() {
      if (TEXT_PARTICLES.isEmpty()) {
         return;
      }

      FontRenderer font = Fonts.getSize(18, Fonts.Type.INTER_BOLD);
      while (!TEXT_PARTICLES.isEmpty()) {
         ParticleBatchRenderer.TextParticleData data = TEXT_PARTICLES.poll();
         if (data == null) {
            continue;
         }

         try {
            if (data.text != null && !data.text.isEmpty() && data.matrix != null) {
               font.drawString(data.matrix, data.text, 0.0F, 0.0F, data.color);
            }
         } catch (Throwable ignored) {
         } finally {
            if (data.matrix != null) {
               releaseMatrix(data.matrix);
            }
         }
      }

      GLCompat.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
      GLCompat.disableDepthTest();
   }

   private static void renderBloomBatch() {
      beginDepth();
      GLCompat.enableBlend();
      GLCompat.depthMask(false);
      GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
      GLCompat.setShaderTexture(0, Identifier.parse("textures/particles/bloom/bloom_small.png"));
      GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
      BufferBuilder bufferBuilder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

      while (!BLOOM_PARTICLES.isEmpty()) {
         ParticleBatchRenderer.BloomParticleData data = BLOOM_PARTICLES.poll();
         if (data.useVertexGradient && data.gradientColors != null) {
            int col1 = ParticleColorUtil.getVertexGradientColor(data.colorOffset + 0, data.gradientColors, data.alpha);
            int col2 = ParticleColorUtil.getVertexGradientColor(data.colorOffset + 90, data.gradientColors, data.alpha);
            int col3 = ParticleColorUtil.getVertexGradientColor(data.colorOffset + 180, data.gradientColors, data.alpha);
            int col4 = ParticleColorUtil.getVertexGradientColor(data.colorOffset + 270, data.gradientColors, data.alpha);
            bufferBuilder.addVertex(data.matrix, 0.0F, data.size, 0.0F).setUv(0.0F, 1.0F).setColor(col1);
            bufferBuilder.addVertex(data.matrix, data.size, data.size, 0.0F).setUv(1.0F, 1.0F).setColor(col2);
            bufferBuilder.addVertex(data.matrix, data.size, 0.0F, 0.0F).setUv(1.0F, 0.0F).setColor(col3);
            bufferBuilder.addVertex(data.matrix, 0.0F, 0.0F, 0.0F).setUv(0.0F, 0.0F).setColor(col4);
         } else {
            int color;
            if (data.module.getColorMode().isSelected("Sync")) {
               color = ColorUtil.multAlpha(ColorUtil.getClientColor(), data.alpha);
            } else {
               int[] colors = data.module.getCustomColors();
               if (colors != null && colors.length > 0) {
                  color = ParticleColorUtil.getWaveColor(colors, data.alpha, data.colorOffset);
               } else {
                  color = ColorUtil.multAlpha(-1, data.alpha);
               }
            }

            bufferBuilder.addVertex(data.matrix, 0.0F, data.size, 0.0F).setUv(0.0F, 1.0F).setColor(color);
            bufferBuilder.addVertex(data.matrix, data.size, data.size, 0.0F).setUv(1.0F, 1.0F).setColor(color);
            bufferBuilder.addVertex(data.matrix, data.size, 0.0F, 0.0F).setUv(1.0F, 0.0F).setColor(color);
            bufferBuilder.addVertex(data.matrix, 0.0F, 0.0F, 0.0F).setUv(0.0F, 0.0F).setColor(color);
         }

         releaseMatrix(data.matrix);
      }

      BufferRenderer.drawWithGlobalProgram(bufferBuilder.buildOrThrow());
      GLCompat.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
      GLCompat.depthMask(true);
      GLCompat.disableBlend();
      GLCompat.disableDepthTest();
   }

   private static void renderAmbientTexturedBatch() {
      beginDepth();
      GLCompat.enableBlend();
      GLCompat.depthMask(false);
      GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
      GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
      AMBIENT_GROUPS.values().forEach(List::clear);

      while (!AMBIENT_TEXTURED_PARTICLES.isEmpty()) {
         ParticleBatchRenderer.AmbientTexturedParticleData data = AMBIENT_TEXTURED_PARTICLES.poll();
         AMBIENT_GROUPS.computeIfAbsent(data.texture, k -> new ArrayList<>()).add(data);
      }

      AMBIENT_GROUPS.forEach((texture, particles) -> {
         if (!particles.isEmpty()) {
            GLCompat.setShaderTexture(0, texture);
            BufferBuilder bufferBuilder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

            for (ParticleBatchRenderer.AmbientTexturedParticleData datax : particles) {
               if (datax.useVertexGradient && datax.gradientColors != null) {
                  int col1 = ParticleColorUtil.getVertexGradientColor(0, datax.gradientColors, datax.alpha);
                  int col2 = ParticleColorUtil.getVertexGradientColor(90, datax.gradientColors, datax.alpha);
                  int col3 = ParticleColorUtil.getVertexGradientColor(180, datax.gradientColors, datax.alpha);
                  int col4 = ParticleColorUtil.getVertexGradientColor(270, datax.gradientColors, datax.alpha);
                  bufferBuilder.addVertex(datax.matrix, 0.0F, datax.size, 0.0F).setUv(0.0F, 1.0F).setColor(col1);
                  bufferBuilder.addVertex(datax.matrix, datax.size, datax.size, 0.0F).setUv(1.0F, 1.0F).setColor(col2);
                  bufferBuilder.addVertex(datax.matrix, datax.size, 0.0F, 0.0F).setUv(1.0F, 0.0F).setColor(col3);
                  bufferBuilder.addVertex(datax.matrix, 0.0F, 0.0F, 0.0F).setUv(0.0F, 0.0F).setColor(col4);
               } else {
                  bufferBuilder.addVertex(datax.matrix, 0.0F, datax.size, 0.0F).setUv(0.0F, 1.0F).setColor(datax.color);
                  bufferBuilder.addVertex(datax.matrix, datax.size, datax.size, 0.0F).setUv(1.0F, 1.0F).setColor(datax.color);
                  bufferBuilder.addVertex(datax.matrix, datax.size, 0.0F, 0.0F).setUv(1.0F, 0.0F).setColor(datax.color);
                  bufferBuilder.addVertex(datax.matrix, 0.0F, 0.0F, 0.0F).setUv(0.0F, 0.0F).setColor(datax.color);
               }

               releaseMatrix(datax.matrix);
            }

            BufferRenderer.drawWithGlobalProgram(bufferBuilder.buildOrThrow());
         }
      });
      GLCompat.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
      GLCompat.depthMask(true);
      GLCompat.disableBlend();
      GLCompat.disableDepthTest();
   }

   private static void renderFireflyBatch() {
      GLCompat.setShaderTexture(0, Identifier.parse("textures/particles/firefly.png"));
      GLCompat.enableBlend();
      GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
      beginDepth();
      GLCompat.depthMask(false);
      GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
      BufferBuilder bufferBuilder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

      while (!FIREFLY_TRAILS.isEmpty()) {
         ParticleBatchRenderer.FireflyTrailData data = FIREFLY_TRAILS.poll();
         bufferBuilder.addVertex(data.matrix, 0.0F, -data.size, 0.0F).setUv(0.0F, 1.0F).setColor(data.color);
         bufferBuilder.addVertex(data.matrix, -data.size, -data.size, 0.0F).setUv(1.0F, 1.0F).setColor(data.color);
         bufferBuilder.addVertex(data.matrix, -data.size, 0.0F, 0.0F).setUv(1.0F, 0.0F).setColor(data.color);
         bufferBuilder.addVertex(data.matrix, 0.0F, 0.0F, 0.0F).setUv(0.0F, 0.0F).setColor(data.color);
         releaseMatrix(data.matrix);
      }

      BufferRenderer.drawWithGlobalProgram(bufferBuilder.buildOrThrow());
      GLCompat.depthMask(true);
      GLCompat.disableBlend();
      GLCompat.disableDepthTest();
   }

   public static void queueAmbientTexturedParticle(
      PoseStack matrices, Identifier texture, float size, float alpha, int color, boolean useVertexGradient, int[] gradientColors, IParticleModule module
   ) {
      AMBIENT_TEXTURED_PARTICLES.add(
         new ParticleBatchRenderer.AmbientTexturedParticleData(
            acquireMatrix(matrices.last().pose()), texture, size, alpha, color, useVertexGradient, gradientColors, module
         )
      );
   }

   private static void renderBubbleBatch() {
      beginDepth();
      GLCompat.enableBlend();
      GLCompat.depthMask(false);
      GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
      GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
      BUBBLE_GROUPS.values().forEach(List::clear);

      while (!BUBBLE_PARTICLES.isEmpty()) {
         ParticleBatchRenderer.BubbleParticleData data = BUBBLE_PARTICLES.poll();
         BUBBLE_GROUPS.computeIfAbsent(data.texture, k -> new ArrayList<>()).add(data);
      }

      BUBBLE_GROUPS.forEach((texture, bubbles) -> {
         if (!bubbles.isEmpty()) {
            GLCompat.setShaderTexture(0, texture);
            BufferBuilder bufferBuilder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

            for (ParticleBatchRenderer.BubbleParticleData datax : bubbles) {
               float half = datax.scale / 2.0F;
               bufferBuilder.addVertex(datax.matrix, -half, half, 0.0F).setUv(0.0F, 1.0F).setColor(datax.color1);
               bufferBuilder.addVertex(datax.matrix, half, half, 0.0F).setUv(1.0F, 1.0F).setColor(datax.color2);
               bufferBuilder.addVertex(datax.matrix, half, -half, 0.0F).setUv(1.0F, 0.0F).setColor(datax.color3);
               bufferBuilder.addVertex(datax.matrix, -half, -half, 0.0F).setUv(0.0F, 0.0F).setColor(datax.color4);
               releaseMatrix(datax.matrix);
            }

            BufferRenderer.drawWithGlobalProgram(bufferBuilder.buildOrThrow());
         }
      });
      GLCompat.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
      GLCompat.depthMask(true);
      GLCompat.disableBlend();
      GLCompat.disableDepthTest();
   }

   private static void renderGhostBatch() {
      beginDepth();
      GLCompat.enableBlend();
      GLCompat.depthMask(false);
      GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
      GHOST_GROUPS.values().forEach(List::clear);

      while (!GHOST_PARTICLES.isEmpty()) {
         ParticleBatchRenderer.GhostParticleData data = GHOST_PARTICLES.poll();
         GHOST_GROUPS.computeIfAbsent(new ParticleBatchRenderer.GhostGroupKey(data.texture, data.blendMode), k -> new ArrayList<>()).add(data);
      }

      GHOST_GROUPS.forEach((key, ghosts) -> {
         if (!ghosts.isEmpty()) {
            ParticleBatchRenderer.GhostParticleData firstGhost = ghosts.getFirst();
            GLCompat.setShaderTexture(0, firstGhost.texture);
            switch (firstGhost.blendMode) {
               case "Smoke":
                  GLCompat.blendFunc(GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ONE_MINUS_SRC_COLOR);
                  break;
               case "Plasma":
                  GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
                  break;
               case null:
               default:
                  GLCompat.defaultBlendFunc();
            }

            BufferBuilder bufferBuilder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

            for (ParticleBatchRenderer.GhostParticleData datax : ghosts) {
               float half = datax.scale / 2.0F;
               bufferBuilder.addVertex(datax.matrix, -half, half, 0.0F).setUv(0.0F, 1.0F).setColor(datax.color);
               bufferBuilder.addVertex(datax.matrix, half, half, 0.0F).setUv(1.0F, 1.0F).setColor(datax.color);
               bufferBuilder.addVertex(datax.matrix, half, -half, 0.0F).setUv(1.0F, 0.0F).setColor(datax.color);
               bufferBuilder.addVertex(datax.matrix, -half, -half, 0.0F).setUv(0.0F, 0.0F).setColor(datax.color);
               releaseMatrix(datax.matrix);
            }

            BufferRenderer.drawWithGlobalProgram(bufferBuilder.buildOrThrow());
         }
      });
      GLCompat.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
      GLCompat.depthMask(true);
      GLCompat.disableBlend();
      GLCompat.disableDepthTest();
   }

   static {
      for (int i = 0; i < 256; i++) {
         MATRIX_POOL.offer(new Matrix4f());
      }

      TEXTURED_PARTICLES = new ArrayDeque<>();
      CUBE_PARTICLES = new ArrayDeque<>();
      PYRAMID_PARTICLES = new ArrayDeque<>();
      TEXT_PARTICLES = new ArrayDeque<>();
      BLOOM_PARTICLES = new ArrayDeque<>();
      FIREFLY_TRAILS = new ArrayDeque<>();
      BUBBLE_PARTICLES = new ArrayDeque<>();
      GHOST_PARTICLES = new ArrayDeque<>();
      AMBIENT_TEXTURED_PARTICLES = new ArrayDeque<>();
      TEXTURED_GROUPS = new HashMap<>();
      AMBIENT_GROUPS = new HashMap<>();
      BUBBLE_GROUPS = new HashMap<>();
      GHOST_GROUPS = new HashMap<>();
      SQRT_3 = (float)Math.sqrt(3.0);
      SQRT_6 = (float)Math.sqrt(6.0);
   }

   private record AmbientTexturedParticleData(
      Matrix4f matrix, Identifier texture, float size, float alpha, int color, boolean useVertexGradient, int[] gradientColors, IParticleModule module
   ) {
   }

   private record BloomParticleData(
      Matrix4f matrix, float size, float alpha, boolean useVertexGradient, int[] gradientColors, IParticleModule module, int colorOffset
   ) {
   }

   private record BubbleParticleData(Matrix4f matrix, Identifier texture, float scale, int color1, int color2, int color3, int color4) {
   }

   private record CubeParticleData(Matrix4f matrix, float size, float alpha, int color) {
   }

   private record FireflyTrailData(Matrix4f matrix, float size, int color) {
   }

   private record GhostGroupKey(Identifier texture, String blendMode) {
   }

   private record GhostParticleData(Matrix4f matrix, Identifier texture, float scale, int color, String blendMode) {
   }

   private record PyramidParticleData(Matrix4f matrix, float size, float alpha, int color) {
   }

   private record TextParticleData(Matrix4f matrix, String text, int color) {
   }

   private record TexturedParticleData(
      Matrix4f matrix, Identifier texture, float size, float alpha, int color, boolean useVertexGradient, int[] gradientColors, IParticleModule module
   ) {
   }
}
