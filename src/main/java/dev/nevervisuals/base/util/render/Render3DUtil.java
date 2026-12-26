package dev.nevervisuals.base.util.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import lombok.Generated;
import net.minecraft.client.Camera;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Tuple;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.joml.Vector4i;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.ProjectionUtil;
import dev.nevervisuals.base.util.render.compat.GLCompat;
import dev.nevervisuals.implement.features.modules.effects.render.ParticleBatchRenderer;

public final class Render3DUtil implements QuickImports {
   private static final Vector3f SCRATCH_START = new Vector3f();
   private static final Vector3f SCRATCH_END = new Vector3f();
   private static final Vector3f SCRATCH_NORMAL = new Vector3f();
   private static final Vector3f SCRATCH_V1 = new Vector3f();
   private static final Vector3f SCRATCH_V2 = new Vector3f();
   private static final Vector3f SCRATCH_V3 = new Vector3f();
   private static final Vector3f SCRATCH_V4 = new Vector3f();
   private static final Matrix4f BILLBOARD_IDENTITY_MATRIX = new Matrix4f();
   private static final PoseStack BILLBOARD_STACK = new PoseStack();
   private static final float MIN_BILLBOARD_HALF_WIDTH = 5.0E-4F;
   private static final int POOL_CAP = 1024;
   private static final ArrayDeque<Render3DUtil.Line> LINE_POOL = new ArrayDeque<>(256);
   private static final ArrayDeque<Render3DUtil.Quad> QUAD_POOL = new ArrayDeque<>(256);
   private static final ArrayDeque<Render3DUtil.Texture> TEXTURE_POOL = new ArrayDeque<>(64);
   private static final ArrayDeque<Render3DUtil.Triangle> TRI_POOL = new ArrayDeque<>(256);
   private static final ArrayDeque<Render3DUtil.GhostTexture> GHOST_POOL = new ArrayDeque<>(64);
   private static final Map<VoxelShape, Tuple<List<AABB>, List<Render3DUtil.Line>>> SHAPE_OUTLINES = new HashMap<>();
   public static final List<Render3DUtil.Texture> TEXTURE_DEPTH = new ArrayList<>();
   public static final List<Render3DUtil.Texture> TEXTURE = new ArrayList<>();
   public static final List<Render3DUtil.Texture> TEXTURE_DEPTH_ADDITIVE = new ArrayList<>();
   public static final List<Render3DUtil.Texture> TEXTURE_ADDITIVE = new ArrayList<>();
   public static final List<Render3DUtil.Line> LINE_DEPTH = new ArrayList<>();
   public static final List<Render3DUtil.Line> LINE = new ArrayList<>();
   public static final List<Render3DUtil.Quad> QUAD_DEPTH = new ArrayList<>();
   public static final List<Render3DUtil.Quad> QUAD = new ArrayList<>();
   public static final List<Render3DUtil.Triangle> TRI_DEPTH = new ArrayList<>();
   public static final List<Render3DUtil.Triangle> TRI = new ArrayList<>();
   public static final List<Render3DUtil.GhostTexture> GHOST_TEXTURE_DEPTH = new ArrayList<>();
   public static final List<Render3DUtil.GhostTexture> GHOST_TEXTURE = new ArrayList<>();
   private static final Map<Identifier, List<Render3DUtil.Texture>> TEXTURE_BATCHES = new LinkedHashMap<>();
   private static final Map<Identifier, List<Render3DUtil.Texture>> TEXTURE_DEPTH_BATCHES = new LinkedHashMap<>();
   private static final Map<Identifier, List<Render3DUtil.Texture>> TEXTURE_ADDITIVE_BATCHES = new LinkedHashMap<>();
   private static final Map<Identifier, List<Render3DUtil.Texture>> TEXTURE_DEPTH_ADDITIVE_BATCHES = new LinkedHashMap<>();
   private static final Map<Float, List<Render3DUtil.Line>> LINE_BATCHES = new LinkedHashMap<>();
   private static final Map<Float, List<Render3DUtil.Line>> LINE_DEPTH_BATCHES = new LinkedHashMap<>();
   private static final Map<Identifier, Map<Runnable, List<Render3DUtil.GhostTexture>>> GHOST_BATCHES = new LinkedHashMap<>();
   private static final Map<Identifier, Map<Runnable, List<Render3DUtil.GhostTexture>>> GHOST_DEPTH_BATCHES = new LinkedHashMap<>();
   public static Matrix4f lastProjMat = new Matrix4f();
   public static Pose lastWorldSpaceMatrix = new PoseStack().last();
   private static final Matrix4f lastWorldRotationMatrix = new Matrix4f();
   private static Vec3 lastCameraPos = Vec3.ZERO;

   private static void drawOrDiscard(BufferBuilder buffer, boolean draw) {
      MeshData mesh = buffer.build();
      if (mesh != null) {
         if (draw) {
            BufferRenderer.drawWithGlobalProgram(mesh);
         } else {
            mesh.close();
         }
      }
   }

   public static void onWorldRender() {
      prepareWorldPrecisionState();
      ParticleBatchRenderer.renderBatches();
      if (!TEXTURE.isEmpty()) {
         groupTexturesById(TEXTURE, TEXTURE_BATCHES);
         GLCompat.enableBlend();
         GLCompat.disableDepthTest();
         GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
         GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

         for (Entry<Identifier, List<Render3DUtil.Texture>> batch : TEXTURE_BATCHES.entrySet()) {
            if (!batch.getValue().isEmpty()) {
               GLCompat.setShaderTexture(0, batch.getKey());
               GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
               BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

               for (Render3DUtil.Texture tex : batch.getValue()) {
                  quadTexture(tex.entry, buffer, tex.x, tex.y, tex.width, tex.height, tex.color);
               }

               drawOrDiscard(buffer, true);
            }
         }

         GLCompat.disableBlend();
         TEXTURE_BATCHES.values().forEach(List::clear);
         returnAll(TEXTURE, TEXTURE_POOL);
         TEXTURE.clear();
      }

      if (!TEXTURE_DEPTH.isEmpty()) {
         groupTexturesById(TEXTURE_DEPTH, TEXTURE_DEPTH_BATCHES);
         GLCompat.enableBlend();
         GLCompat.enableDepthTest();
         GLCompat.depthMask(false);
         GLCompat.disableCull();
         GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);

         for (Entry<Identifier, List<Render3DUtil.Texture>> batch : TEXTURE_DEPTH_BATCHES.entrySet()) {
            if (!batch.getValue().isEmpty()) {
               GLCompat.setShaderTexture(0, batch.getKey());
               GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
               BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

               for (Render3DUtil.Texture tex : batch.getValue()) {
                  quadTexture(tex.entry, buffer, tex.x, tex.y, tex.width, tex.height, tex.color);
               }

               drawOrDiscard(buffer, true);
            }
         }

         GLCompat.disableBlend();
         GLCompat.depthMask(true);
         GLCompat.defaultBlendFunc();
         GLCompat.enableCull();
         TEXTURE_DEPTH_BATCHES.values().forEach(List::clear);
         returnAll(TEXTURE_DEPTH, TEXTURE_POOL);
         TEXTURE_DEPTH.clear();
      }

      if (!TEXTURE_ADDITIVE.isEmpty()) {
         groupTexturesById(TEXTURE_ADDITIVE, TEXTURE_ADDITIVE_BATCHES);
         GLCompat.enableBlend();
         GLCompat.disableDepthTest();
         GLCompat.disableCull();
         GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);

         for (Entry<Identifier, List<Render3DUtil.Texture>> batch : TEXTURE_ADDITIVE_BATCHES.entrySet()) {
            if (!batch.getValue().isEmpty()) {
               GLCompat.setShaderTexture(0, batch.getKey());
               GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
               BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

               for (Render3DUtil.Texture tex : batch.getValue()) {
                  quadTexture(tex.entry, buffer, tex.x, tex.y, tex.width, tex.height, tex.color);
               }

               drawOrDiscard(buffer, true);
            }
         }

         GLCompat.defaultBlendFunc();
         GLCompat.enableCull();
         GLCompat.disableBlend();
         TEXTURE_ADDITIVE_BATCHES.values().forEach(List::clear);
         returnAll(TEXTURE_ADDITIVE, TEXTURE_POOL);
         TEXTURE_ADDITIVE.clear();
      }

      if (!TEXTURE_DEPTH_ADDITIVE.isEmpty()) {
         groupTexturesById(TEXTURE_DEPTH_ADDITIVE, TEXTURE_DEPTH_ADDITIVE_BATCHES);
         GLCompat.enableBlend();
         GLCompat.enableDepthTest();
         GLCompat.depthMask(false);
         GLCompat.disableCull();
         GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);

         for (Entry<Identifier, List<Render3DUtil.Texture>> batch : TEXTURE_DEPTH_ADDITIVE_BATCHES.entrySet()) {
            if (!batch.getValue().isEmpty()) {
               GLCompat.setShaderTexture(0, batch.getKey());
               GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
               BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

               for (Render3DUtil.Texture tex : batch.getValue()) {
                  quadTexture(tex.entry, buffer, tex.x, tex.y, tex.width, tex.height, tex.color);
               }

               drawOrDiscard(buffer, true);
            }
         }

         GLCompat.disableBlend();
         GLCompat.depthMask(true);
         GLCompat.defaultBlendFunc();
         GLCompat.enableCull();
         TEXTURE_DEPTH_ADDITIVE_BATCHES.values().forEach(List::clear);
         returnAll(TEXTURE_DEPTH_ADDITIVE, TEXTURE_POOL);
         TEXTURE_DEPTH_ADDITIVE.clear();
      }

      if (!LINE.isEmpty()) {
         GLCompat.enableBlend();
         GLCompat.disableCull();
         GLCompat.disableDepthTest();
         GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
         GLCompat.setShader(ShaderProgramKeys.POSITION_COLOR);
         BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
         boolean anyLine = false;

         for (Render3DUtil.Line line : LINE) {
            anyLine |= appendLineBillboard(buffer, line);
         }

         if (anyLine) {
            drawOrDiscard(buffer, true);
         } else {
            drawOrDiscard(buffer, false);
         }

         GLCompat.enableDepthTest();
         GLCompat.enableCull();
         GLCompat.disableBlend();
         returnAll(LINE, LINE_POOL);
         LINE.clear();
      }

      if (!QUAD.isEmpty()) {
         GLCompat.enableBlend();
         GLCompat.disableCull();
         GLCompat.disableDepthTest();
         GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
         GLCompat.setShader(ShaderProgramKeys.POSITION_COLOR);
         BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
         QUAD.forEach(quad -> vertexQuad(quad.entry, buffer, quad.x, quad.y, quad.w, quad.z, quad.color));
         drawOrDiscard(buffer, true);
         GLCompat.enableDepthTest();
         GLCompat.enableCull();
         GLCompat.disableBlend();
         returnAll(QUAD, QUAD_POOL);
         QUAD.clear();
      }

      if (!TRI.isEmpty()) {
         GLCompat.enableBlend();
         GLCompat.disableCull();
         GLCompat.disableDepthTest();
         GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
         GLCompat.setShader(ShaderProgramKeys.POSITION_COLOR);
         BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

         for (Render3DUtil.Triangle tri : TRI) {
            vertexTriangle(tri.entry, buffer, tri.a, tri.b, tri.c, tri.color);
         }

         drawOrDiscard(buffer, true);
         GLCompat.enableDepthTest();
         GLCompat.enableCull();
         GLCompat.disableBlend();
         returnAll(TRI, TRI_POOL);
         TRI.clear();
      }

      if (!LINE_DEPTH.isEmpty()) {
         GLCompat.enableBlend();
         GLCompat.disableCull();
         GLCompat.enableDepthTest();
         GLCompat.depthMask(false);
         GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
         GLCompat.setShader(ShaderProgramKeys.POSITION_COLOR);
         BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
         boolean anyLine = false;

         for (Render3DUtil.Line line : LINE_DEPTH) {
            anyLine |= appendLineBillboard(buffer, line);
         }

         if (anyLine) {
            drawOrDiscard(buffer, true);
         } else {
            drawOrDiscard(buffer, false);
         }

         GLCompat.depthMask(true);
         GLCompat.enableCull();
         GLCompat.disableBlend();
         returnAll(LINE_DEPTH, LINE_POOL);
         LINE_DEPTH.clear();
      }

      if (!QUAD_DEPTH.isEmpty()) {
         GLCompat.enableBlend();
         GLCompat.disableCull();
         GLCompat.enableDepthTest();
         GLCompat.depthMask(false);
         GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
         GLCompat.setShader(ShaderProgramKeys.POSITION_COLOR);
         BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
         QUAD_DEPTH.forEach(quad -> vertexQuad(quad.entry, buffer, quad.x, quad.y, quad.w, quad.z, quad.color));
         drawOrDiscard(buffer, true);
         GLCompat.depthMask(true);
         GLCompat.enableCull();
         GLCompat.disableBlend();
         returnAll(QUAD_DEPTH, QUAD_POOL);
         QUAD_DEPTH.clear();
      }

      if (!TRI_DEPTH.isEmpty()) {
         GLCompat.enableBlend();
         GLCompat.disableCull();
         GLCompat.enableDepthTest();
         GLCompat.depthMask(false);
         GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
         GLCompat.setShader(ShaderProgramKeys.POSITION_COLOR);
         BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

         for (Render3DUtil.Triangle tri : TRI_DEPTH) {
            vertexTriangle(tri.entry, buffer, tri.a, tri.b, tri.c, tri.color);
         }

         drawOrDiscard(buffer, true);
         GLCompat.depthMask(true);
         GLCompat.enableCull();
         GLCompat.disableBlend();
         returnAll(TRI_DEPTH, TRI_POOL);
         TRI_DEPTH.clear();
      }

      if (!GHOST_TEXTURE.isEmpty()) {
         groupGhostTextures(GHOST_TEXTURE, GHOST_BATCHES);
         GLCompat.enableBlend();

         for (Entry<Identifier, Map<Runnable, List<Render3DUtil.GhostTexture>>> texBatch : GHOST_BATCHES.entrySet()) {
            GLCompat.setShaderTexture(0, texBatch.getKey());
            GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

            for (Entry<Runnable, List<Render3DUtil.GhostTexture>> blendBatch : texBatch.getValue().entrySet()) {
               if (!blendBatch.getValue().isEmpty()) {
                  blendBatch.getKey().run();
                  BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

                  for (Render3DUtil.GhostTexture tex : blendBatch.getValue()) {
                     quadTexture(tex.entry, buffer, tex.x, tex.y, tex.width, tex.height, tex.color);
                  }

                  drawOrDiscard(buffer, true);
               }
            }
         }

         GLCompat.disableBlend();
         GLCompat.defaultBlendFunc();
         clearGhostBatches(GHOST_BATCHES);
         returnAll(GHOST_TEXTURE, GHOST_POOL);
         GHOST_TEXTURE.clear();
      }

      if (!GHOST_TEXTURE_DEPTH.isEmpty()) {
         groupGhostTextures(GHOST_TEXTURE_DEPTH, GHOST_DEPTH_BATCHES);
         GLCompat.enableBlend();
         GLCompat.enableDepthTest();
         GLCompat.depthMask(false);

         for (Entry<Identifier, Map<Runnable, List<Render3DUtil.GhostTexture>>> texBatch : GHOST_DEPTH_BATCHES.entrySet()) {
            GLCompat.setShaderTexture(0, texBatch.getKey());
            GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

            for (Entry<Runnable, List<Render3DUtil.GhostTexture>> blendBatch : texBatch.getValue().entrySet()) {
               if (!blendBatch.getValue().isEmpty()) {
                  blendBatch.getKey().run();
                  BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

                  for (Render3DUtil.GhostTexture tex : blendBatch.getValue()) {
                     quadTexture(tex.entry, buffer, tex.x, tex.y, tex.width, tex.height, tex.color);
                  }

                  drawOrDiscard(buffer, true);
               }
            }
         }

         GLCompat.disableBlend();
         GLCompat.depthMask(true);
         GLCompat.defaultBlendFunc();
         clearGhostBatches(GHOST_DEPTH_BATCHES);
         returnAll(GHOST_TEXTURE_DEPTH, GHOST_POOL);
         GHOST_TEXTURE_DEPTH.clear();
      }
   }

   private static <T> void returnAll(List<T> list, ArrayDeque<T> pool) {
      if (pool.size() < 1024) {
         for (T obj : list) {
            if (pool.size() >= 1024) {
               break;
            }

            pool.offerLast(obj);
         }
      }
   }

   private static void clearGhostBatches(Map<Identifier, Map<Runnable, List<Render3DUtil.GhostTexture>>> batches) {
      for (Map<Runnable, List<Render3DUtil.GhostTexture>> inner : batches.values()) {
         inner.values().forEach(List::clear);
      }
   }

   private static boolean appendLineBillboard(BufferBuilder buffer, Render3DUtil.Line line) {
      Pose entry = line.entry != null ? line.entry : lastWorldSpaceMatrix;
      boolean useWorldRebase = usesLegacyWorldSpace(entry);
      Matrix4f positionMatrix = useWorldRebase ? lastWorldRotationMatrix : (entry != null ? entry.pose() : BILLBOARD_IDENTITY_MATRIX);
      if (useWorldRebase) {
         toCameraRelative(line.start, SCRATCH_START);
         toCameraRelative(line.end, SCRATCH_END);
      } else {
         SCRATCH_START.set((float)line.start.x, (float)line.start.y, (float)line.start.z);
         SCRATCH_END.set((float)line.end.x, (float)line.end.y, (float)line.end.z);
      }

      return appendBillboardLineQuad(
         buffer,
         positionMatrix,
         SCRATCH_START.x,
         SCRATCH_START.y,
         SCRATCH_START.z,
         SCRATCH_END.x,
         SCRATCH_END.y,
         SCRATCH_END.z,
         line.colorStart,
         line.colorEnd,
         Math.max(1.0F, line.width)
      );
   }

   public static void drawShapeAlternative(BlockPos blockPos, VoxelShape voxelShape, int color, float width, boolean fill, boolean depth) {
      Vec3 vec3d = Vec3.atLowerCornerOf(blockPos);
      if (ProjectionUtil.canSee(new AABB(blockPos))) {
         if (SHAPE_OUTLINES.size() > 256) {
            SHAPE_OUTLINES.clear();
         }

         Tuple<List<AABB>, List<Render3DUtil.Line>> pair = SHAPE_OUTLINES.computeIfAbsent(voxelShape, shape -> {
            List<Render3DUtil.Line> lines = new ArrayList<>();
            shape.forAllEdges(
               (minX, minY, minZ, maxX, maxY, maxZ) -> lines.add(new Render3DUtil.Line(null, new Vec3(minX, minY, minZ), new Vec3(maxX, maxY, maxZ), 0, 0, 0.0F))
            );
            return new Tuple<>(shape.toAabbs(), lines);
         });

         if (fill) {
            for (AABB box : pair.getA()) {
               drawBox(box.move(vec3d), color, width, false, true, depth);
            }
         }

         for (Render3DUtil.Line line : pair.getB()) {
            drawLine(line.start.add(vec3d), line.end.add(vec3d), color, width, depth);
         }
      }
   }

   public static void drawBox(AABB box, int color, float width, boolean line, boolean fill, boolean depth) {
      drawBox(null, box, color, width, line, fill, depth);
   }

   public static void drawBox(Pose entry, AABB box, int color, float width, boolean line, boolean fill, boolean depth) {
      box = box.inflate(0.001);
      double x1 = box.minX;
      double y1 = box.minY;
      double z1 = box.minZ;
      double x2 = box.maxX;
      double y2 = box.maxY;
      double z2 = box.maxZ;
      if (fill) {
         int fillColor = ColorUtil.multAlpha(color, 0.1F);
         drawQuad(entry, new Vec3(x1, y1, z1), new Vec3(x2, y1, z1), new Vec3(x2, y1, z2), new Vec3(x1, y1, z2), fillColor, depth);
         drawQuad(entry, new Vec3(x1, y1, z1), new Vec3(x1, y2, z1), new Vec3(x2, y2, z1), new Vec3(x2, y1, z1), fillColor, depth);
         drawQuad(entry, new Vec3(x2, y1, z1), new Vec3(x2, y2, z1), new Vec3(x2, y2, z2), new Vec3(x2, y1, z2), fillColor, depth);
         drawQuad(entry, new Vec3(x1, y1, z2), new Vec3(x2, y1, z2), new Vec3(x2, y2, z2), new Vec3(x1, y2, z2), fillColor, depth);
         drawQuad(entry, new Vec3(x1, y1, z1), new Vec3(x1, y1, z2), new Vec3(x1, y2, z2), new Vec3(x1, y2, z1), fillColor, depth);
         drawQuad(entry, new Vec3(x1, y2, z1), new Vec3(x1, y2, z2), new Vec3(x2, y2, z2), new Vec3(x2, y2, z1), fillColor, depth);
      }

      if (line) {
         drawLine(entry, x1, y1, z1, x2, y1, z1, color, width, depth);
         drawLine(entry, x2, y1, z1, x2, y1, z2, color, width, depth);
         drawLine(entry, x2, y1, z2, x1, y1, z2, color, width, depth);
         drawLine(entry, x1, y1, z2, x1, y1, z1, color, width, depth);
         drawLine(entry, x1, y1, z2, x1, y2, z2, color, width, depth);
         drawLine(entry, x1, y1, z1, x1, y2, z1, color, width, depth);
         drawLine(entry, x2, y1, z2, x2, y2, z2, color, width, depth);
         drawLine(entry, x2, y1, z1, x2, y2, z1, color, width, depth);
         drawLine(entry, x1, y2, z1, x2, y2, z1, color, width, depth);
         drawLine(entry, x2, y2, z1, x2, y2, z2, color, width, depth);
         drawLine(entry, x2, y2, z2, x1, y2, z2, color, width, depth);
         drawLine(entry, x1, y2, z2, x1, y2, z1, color, width, depth);
      }
   }

   public static void vertexLine(PoseStack matrices, VertexConsumer buffer, Vec3 start, Vec3 end, int startColor, int endColor) {
      vertexLine(matrices != null ? matrices.last() : null, buffer, start, end, startColor, endColor);
   }

   public static void vertexLine(Pose entry, VertexConsumer buffer, Vec3 start, Vec3 end, int startColor, int endColor) {
      vertexLine(entry, buffer, start, end, startColor, endColor, Float.NaN);
   }

   public static void vertexLine(Pose entry, VertexConsumer buffer, Vec3 start, Vec3 end, int startColor, int endColor, float lineWidth) {
      if (entry == null) {
         entry = lastWorldSpaceMatrix;
      }

      boolean useWorldRebase = usesLegacyWorldSpace(entry);
      Matrix4f positionMatrix = useWorldRebase ? lastWorldRotationMatrix : entry.pose();
      if (useWorldRebase) {
         toCameraRelative(start, SCRATCH_START);
         toCameraRelative(end, SCRATCH_END);
      } else {
         SCRATCH_START.set((float)start.x, (float)start.y, (float)start.z);
         SCRATCH_END.set((float)end.x, (float)end.y, (float)end.z);
      }

      computeNormal(SCRATCH_START, SCRATCH_END, SCRATCH_NORMAL);
      VertexConsumer startVertex = buffer.addVertex(positionMatrix, SCRATCH_START.x, SCRATCH_START.y, SCRATCH_START.z)
         .setColor(startColor)
         .setNormal(entry, SCRATCH_NORMAL);
      if (!Float.isNaN(lineWidth)) {
         startVertex.setLineWidth(lineWidth);
      }

      VertexConsumer endVertex = buffer.addVertex(positionMatrix, SCRATCH_END.x, SCRATCH_END.y, SCRATCH_END.z)
         .setColor(endColor)
         .setNormal(entry, SCRATCH_NORMAL);
      if (!Float.isNaN(lineWidth)) {
         endVertex.setLineWidth(lineWidth);
      }
   }

   public static void vertexLine(Pose entry, VertexConsumer buffer, Vector3f start, Vector3f end, int startColor, int endColor) {
      vertexLine(entry, buffer, start, end, startColor, endColor, Float.NaN);
   }

   public static void vertexLine(Pose entry, VertexConsumer buffer, Vector3f start, Vector3f end, int startColor, int endColor, float lineWidth) {
      if (entry == null) {
         entry = lastWorldSpaceMatrix;
      }

      computeNormal(start, end, SCRATCH_NORMAL);
      Matrix4f positionMatrix = entry.pose();
      VertexConsumer startVertex = buffer.addVertex(positionMatrix, start.x, start.y, start.z).setColor(startColor).setNormal(entry, SCRATCH_NORMAL);
      if (!Float.isNaN(lineWidth)) {
         startVertex.setLineWidth(lineWidth);
      }

      VertexConsumer endVertex = buffer.addVertex(positionMatrix, end.x, end.y, end.z).setColor(endColor).setNormal(entry, SCRATCH_NORMAL);
      if (!Float.isNaN(lineWidth)) {
         endVertex.setLineWidth(lineWidth);
      }
   }

   public static void vertexQuad(Pose entry, VertexConsumer buffer, Vec3 vec1, Vec3 vec2, Vec3 vec3, Vec3 vec4, int color) {
      if (entry == null) {
         entry = lastWorldSpaceMatrix;
      }

      boolean useWorldRebase = usesLegacyWorldSpace(entry);
      Matrix4f positionMatrix = useWorldRebase ? lastWorldRotationMatrix : entry.pose();
      if (useWorldRebase) {
         toCameraRelative(vec1, SCRATCH_V1);
         toCameraRelative(vec2, SCRATCH_V2);
         toCameraRelative(vec3, SCRATCH_V3);
         toCameraRelative(vec4, SCRATCH_V4);
      } else {
         SCRATCH_V1.set((float)vec1.x, (float)vec1.y, (float)vec1.z);
         SCRATCH_V2.set((float)vec2.x, (float)vec2.y, (float)vec2.z);
         SCRATCH_V3.set((float)vec3.x, (float)vec3.y, (float)vec3.z);
         SCRATCH_V4.set((float)vec4.x, (float)vec4.y, (float)vec4.z);
      }

      vertexQuad(positionMatrix, buffer, SCRATCH_V1, SCRATCH_V2, SCRATCH_V3, SCRATCH_V4, color);
   }

   public static void vertexQuad(Pose entry, VertexConsumer buffer, Vector3f vec1, Vector3f vec2, Vector3f vec3, Vector3f vec4, int color) {
      if (entry == null) {
         entry = lastWorldSpaceMatrix;
      }

      vertexQuad(entry.pose(), buffer, vec1, vec2, vec3, vec4, color);
   }

   public static void vertexTriangle(Pose entry, VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 c, int color) {
      if (entry == null) {
         entry = lastWorldSpaceMatrix;
      }

      boolean useWorldRebase = usesLegacyWorldSpace(entry);
      Matrix4f positionMatrix = useWorldRebase ? lastWorldRotationMatrix : entry.pose();
      Vector3f va = new Vector3f();
      Vector3f vb = new Vector3f();
      Vector3f vc = new Vector3f();
      if (useWorldRebase) {
         toCameraRelative(a, va);
         toCameraRelative(b, vb);
         toCameraRelative(c, vc);
      } else {
         va.set((float)a.x, (float)a.y, (float)a.z);
         vb.set((float)b.x, (float)b.y, (float)b.z);
         vc.set((float)c.x, (float)c.y, (float)c.z);
      }

      buffer.addVertex(positionMatrix, va.x, va.y, va.z).setColor(color);
      buffer.addVertex(positionMatrix, vb.x, vb.y, vb.z).setColor(color);
      buffer.addVertex(positionMatrix, vc.x, vc.y, vc.z).setColor(color);
   }

   public static void quadTexture(Pose entry, BufferBuilder buffer, float x, float y, float width, float height, Vector4i color) {
      buffer.addVertex(entry, x, y + height, 0.0F).setUv(0.0F, 0.0F).setColor(color.x);
      buffer.addVertex(entry, x + width, y + height, 0.0F).setUv(0.0F, 1.0F).setColor(color.y);
      buffer.addVertex(entry, x + width, y, 0.0F).setUv(1.0F, 1.0F).setColor(color.w);
      buffer.addVertex(entry, x, y, 0.0F).setUv(1.0F, 0.0F).setColor(color.z);
   }

   public static boolean appendBillboardLineQuad(
      VertexConsumer consumer, Matrix4f matrix, float x1, float y1, float z1, float x2, float y2, float z2, int color1, int color2, float lineWidth
   ) {
      Vector4f start = new Vector4f(x1, y1, z1, 1.0F).mul(matrix);
      Vector4f end = new Vector4f(x2, y2, z2, 1.0F).mul(matrix);
      float segmentX = end.x - start.x;
      float segmentY = end.y - start.y;
      float segmentZ = end.z - start.z;
      float segmentLengthSq = segmentX * segmentX + segmentY * segmentY + segmentZ * segmentZ;
      if (segmentLengthSq <= 1.0E-6F) {
         return false;
      }

      float midX = (start.x + end.x) * 0.5F;
      float midY = (start.y + end.y) * 0.5F;
      float midZ = (start.z + end.z) * 0.5F;
      float sideX = segmentY * -midZ - segmentZ * -midY;
      float sideY = segmentZ * -midX - segmentX * -midZ;
      float sideZ = segmentX * -midY - segmentY * -midX;
      float sideLengthSq = sideX * sideX + sideY * sideY + sideZ * sideZ;
      if (sideLengthSq <= 1.0E-6F) {
         sideX = -segmentZ;
         sideY = 0.0F;
         sideZ = segmentX;
         sideLengthSq = sideX * sideX + sideZ * sideZ;
         if (sideLengthSq <= 1.0E-6F) {
            sideX = 0.0F;
            sideY = segmentZ;
            sideZ = -segmentY;
            sideLengthSq = sideY * sideY + sideZ * sideZ;
            if (sideLengthSq <= 1.0E-6F) {
               return false;
            }
         }
      }

      float distance = Math.max(0.25F, (float)Math.sqrt(midX * midX + midY * midY + midZ * midZ));
      float screenHeight = Math.max(1.0F, mc.getWindow().getHeight());
      double fov = Math.max(1.0, ((Integer)mc.options.fov().get()).intValue());
      float worldPerPixel = (float)(2.0 * distance * Math.tan(Math.toRadians(fov * 0.5)) / screenHeight);
      float halfWidth = Math.max(5.0E-4F, Math.max(1.0F, lineWidth) * worldPerPixel * 0.5F);
      float invSideLength = halfWidth / (float)Math.sqrt(sideLengthSq);
      float offsetX = sideX * invSideLength;
      float offsetY = sideY * invSideLength;
      float offsetZ = sideZ * invSideLength;
      consumer.addVertex(BILLBOARD_IDENTITY_MATRIX, start.x - offsetX, start.y - offsetY, start.z - offsetZ).setColor(color1);
      consumer.addVertex(BILLBOARD_IDENTITY_MATRIX, start.x + offsetX, start.y + offsetY, start.z + offsetZ).setColor(color1);
      consumer.addVertex(BILLBOARD_IDENTITY_MATRIX, end.x + offsetX, end.y + offsetY, end.z + offsetZ).setColor(color2);
      consumer.addVertex(BILLBOARD_IDENTITY_MATRIX, end.x - offsetX, end.y - offsetY, end.z - offsetZ).setColor(color2);
      return true;
   }

   @NotNull
   public static Vector3f getNormal(Vector3f start, Vector3f end) {
      Vector3f normal = new Vector3f(start).sub(end);
      float lengthSq = normal.lengthSquared();
      return lengthSq <= 1.0E-8F ? new Vector3f(0.0F, 1.0F, 0.0F) : normal.div(Mth.sqrt(lengthSq));
   }

   public static void drawLine(Pose entry, double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int color, float width, boolean depth) {
      drawLine(entry, new Vec3(minX, minY, minZ), new Vec3(maxX, maxY, maxZ), color, color, width, depth);
   }

   public static void drawLine(Vec3 start, Vec3 end, int color, float width, boolean depth) {
      drawLine(null, start, end, color, color, width, depth);
   }

   public static void drawLine(Pose entry, Vec3 start, Vec3 end, int colorStart, int colorEnd, float width, boolean depth) {
      Render3DUtil.Line line = LINE_POOL.pollFirst();
      if (line == null) {
         line = new Render3DUtil.Line();
      }

      line.set(entry, start, end, colorStart, colorEnd, width);
      if (depth) {
         LINE_DEPTH.add(line);
      } else {
         LINE.add(line);
      }
   }

   public static void drawQuad(Pose entry, Vec3 x, Vec3 y, Vec3 w, Vec3 z, int color, boolean depth) {
      Render3DUtil.Quad quad = QUAD_POOL.pollFirst();
      if (quad == null) {
         quad = new Render3DUtil.Quad();
      }

      quad.set(entry, x, y, w, z, color);
      if (depth) {
         QUAD_DEPTH.add(quad);
      } else {
         QUAD.add(quad);
      }
   }

   public static void drawTriangle(Pose entry, Vec3 a, Vec3 b, Vec3 c, int color, boolean depth) {
      Render3DUtil.Triangle tri = TRI_POOL.pollFirst();
      if (tri == null) {
         tri = new Render3DUtil.Triangle();
      }

      tri.set(entry, a, b, c, color);
      if (depth) {
         TRI_DEPTH.add(tri);
      } else {
         TRI.add(tri);
      }
   }

   public static void drawDebugSphere(
      Pose entry, Vec3 center, double radius, int color, int segments, boolean depth, boolean fill, boolean outline, float lineWidth
   ) {
      double cx = center.x;
      double cy = center.y;
      double cz = center.z;

      for (int lat = 0; lat < segments; lat++) {
         double theta1 = Math.PI * lat / segments;
         double theta2 = Math.PI * (lat + 1) / segments;
         double sinT1 = Math.sin(theta1);
         double cosT1 = Math.cos(theta1);
         double sinT2 = Math.sin(theta2);
         double cosT2 = Math.cos(theta2);

         for (int lon = 0; lon < segments; lon++) {
            double phi1 = (Math.PI * 2) * lon / segments;
            double phi2 = (Math.PI * 2) * (lon + 1) / segments;
            double sinP1 = Math.sin(phi1);
            double cosP1 = Math.cos(phi1);
            double sinP2 = Math.sin(phi2);
            double cosP2 = Math.cos(phi2);
            Vec3 v00 = new Vec3(cx + radius * sinT1 * cosP1, cy + radius * cosT1, cz + radius * sinT1 * sinP1);
            Vec3 v10 = new Vec3(cx + radius * sinT2 * cosP1, cy + radius * cosT2, cz + radius * sinT2 * sinP1);
            Vec3 v11 = new Vec3(cx + radius * sinT2 * cosP2, cy + radius * cosT2, cz + radius * sinT2 * sinP2);
            Vec3 v01 = new Vec3(cx + radius * sinT1 * cosP2, cy + radius * cosT1, cz + radius * sinT1 * sinP2);
            if (fill) {
               if (lat == 0) {
                  drawTriangle(entry, v00, v10, v11, color, depth);
               } else if (lat == segments - 1) {
                  drawTriangle(entry, v00, v10, v01, color, depth);
               } else {
                  drawTriangle(entry, v00, v10, v11, color, depth);
                  drawTriangle(entry, v00, v11, v01, color, depth);
               }
            }

            if (outline) {
               drawLine(entry, v10, v11, color, color, lineWidth, depth);
               drawLine(entry, v00, v10, color, color, lineWidth, depth);
            }
         }
      }
   }

   public static void drawTexture(Pose entry, Identifier id, float x, float y, float width, float height, Vector4i color, boolean depth) {
      Render3DUtil.Texture texture = TEXTURE_POOL.pollFirst();
      if (texture == null) {
         texture = new Render3DUtil.Texture();
      }

      texture.set(entry, id, x, y, width, height, color);
      if (depth) {
         TEXTURE_DEPTH.add(texture);
      } else {
         TEXTURE.add(texture);
      }
   }

   public static void drawTextureAdditive(Pose entry, Identifier id, float x, float y, float width, float height, Vector4i color, boolean depth) {
      Render3DUtil.Texture texture = TEXTURE_POOL.pollFirst();
      if (texture == null) {
         texture = new Render3DUtil.Texture();
      }

      texture.set(entry, id, x, y, width, height, color);
      if (depth) {
         TEXTURE_DEPTH_ADDITIVE.add(texture);
      } else {
         TEXTURE_ADDITIVE.add(texture);
      }
   }

   public static void drawBillboard(Identifier id, Vec3 worldPos, float size, int argb, boolean depth) {
      if (mc == null || mc.gameRenderer == null || size <= 1.0E-4F) {
         return;
      }
      Camera cam = mc.gameRenderer.getMainCamera();
      if (cam == null) {
         return;
      }
      Vec3 rel = worldPos.subtract(cam.position());
      BILLBOARD_STACK.setIdentity();
      BILLBOARD_STACK.mulPose(Axis.XP.rotationDegrees(cam.xRot()));
      BILLBOARD_STACK.mulPose(Axis.YP.rotationDegrees(cam.yRot() + 180.0F));
      BILLBOARD_STACK.translate(rel.x, rel.y, rel.z);
      BILLBOARD_STACK.mulPose(Axis.YP.rotationDegrees(-cam.yRot()));
      BILLBOARD_STACK.mulPose(Axis.XP.rotationDegrees(cam.xRot()));
      float half = size * 0.5F;
      drawTexture(BILLBOARD_STACK.last().copy(), id, -half, -half, size, size, new Vector4i(argb), depth);
   }

   public static void drawBillboardAdditive(Identifier id, Vec3 worldPos, float size, int argb, boolean depth) {
      if (mc == null || mc.gameRenderer == null || size <= 1.0E-4F) {
         return;
      }
      Camera cam = mc.gameRenderer.getMainCamera();
      if (cam == null) {
         return;
      }
      Vec3 rel = worldPos.subtract(cam.position());
      BILLBOARD_STACK.setIdentity();
      BILLBOARD_STACK.mulPose(Axis.XP.rotationDegrees(cam.xRot()));
      BILLBOARD_STACK.mulPose(Axis.YP.rotationDegrees(cam.yRot() + 180.0F));
      BILLBOARD_STACK.translate(rel.x, rel.y, rel.z);
      BILLBOARD_STACK.mulPose(Axis.YP.rotationDegrees(-cam.yRot()));
      BILLBOARD_STACK.mulPose(Axis.XP.rotationDegrees(cam.xRot()));
      float half = size * 0.5F;
      drawTextureAdditive(BILLBOARD_STACK.last().copy(), id, -half, -half, size, size, new Vector4i(argb), depth);
   }

   public static void drawGhostTexture(
      Pose entry, Identifier id, float x, float y, float width, float height, Vector4i color, boolean depth, Runnable setupBlendFunc
   ) {
      Render3DUtil.GhostTexture texture = GHOST_POOL.pollFirst();
      if (texture == null) {
         texture = new Render3DUtil.GhostTexture();
      }

      texture.set(entry, id, x, y, width, height, color, setupBlendFunc);
      if (depth) {
         GHOST_TEXTURE_DEPTH.add(texture);
      } else {
         GHOST_TEXTURE.add(texture);
      }
   }

   private static void groupTexturesById(List<Render3DUtil.Texture> textures, Map<Identifier, List<Render3DUtil.Texture>> batches) {
      batches.values().forEach(List::clear);

      for (Render3DUtil.Texture texture : textures) {
         batches.computeIfAbsent(texture.id, k -> new ArrayList<>()).add(texture);
      }
   }

   private static void groupLinesByWidth(List<Render3DUtil.Line> lines, Map<Float, List<Render3DUtil.Line>> batches) {
      batches.values().forEach(List::clear);

      for (Render3DUtil.Line line : lines) {
         batches.computeIfAbsent(line.width, k -> new ArrayList<>()).add(line);
      }
   }

   private static void groupGhostTextures(List<Render3DUtil.GhostTexture> textures, Map<Identifier, Map<Runnable, List<Render3DUtil.GhostTexture>>> batches) {
      clearGhostBatches(batches);

      for (Render3DUtil.GhostTexture texture : textures) {
         Map<Runnable, List<Render3DUtil.GhostTexture>> byBlend = batches.computeIfAbsent(texture.id, k -> new LinkedHashMap<>());
         byBlend.computeIfAbsent(texture.setupBlendFunc, k -> new ArrayList<>()).add(texture);
      }
   }

   private static void prepareWorldPrecisionState() {
      if (mc != null && mc.gameRenderer != null && mc.gameRenderer.getMainCamera() != null) {
         lastCameraPos = mc.gameRenderer.getMainCamera().position();
      } else {
         lastCameraPos = Vec3.ZERO;
      }

      if (lastWorldSpaceMatrix != null) {
         lastWorldRotationMatrix.set(lastWorldSpaceMatrix.pose());
         lastWorldRotationMatrix.setTranslation(0.0F, 0.0F, 0.0F);
      } else {
         lastWorldRotationMatrix.identity();
      }
   }

   private static boolean usesLegacyWorldSpace(Pose entry) {
      if (entry == null || lastWorldSpaceMatrix == null) {
         return false;
      } else {
         return entry == lastWorldSpaceMatrix ? true : entry.pose().equals(lastWorldSpaceMatrix.pose()) && entry.normal().equals(lastWorldSpaceMatrix.normal());
      }
   }

   private static void toCameraRelative(Vec3 worldPos, Vector3f out) {
      out.set((float)(worldPos.x - lastCameraPos.x), (float)(worldPos.y - lastCameraPos.y), (float)(worldPos.z - lastCameraPos.z));
   }

   private static void computeNormal(Vector3f start, Vector3f end, Vector3f out) {
      out.set(start).sub(end);
      float lenSq = out.lengthSquared();
      if (lenSq <= 1.0E-8F) {
         out.set(0.0F, 1.0F, 0.0F);
      } else {
         out.div(Mth.sqrt(lenSq));
      }
   }

   private static void vertexQuad(Matrix4f matrix, VertexConsumer buffer, Vector3f vec1, Vector3f vec2, Vector3f vec3, Vector3f vec4, int color) {
      buffer.addVertex(matrix, vec1.x, vec1.y, vec1.z).setColor(color);
      buffer.addVertex(matrix, vec2.x, vec2.y, vec2.z).setColor(color);
      buffer.addVertex(matrix, vec3.x, vec3.y, vec3.z).setColor(color);
      buffer.addVertex(matrix, vec4.x, vec4.y, vec4.z).setColor(color);
   }

   @Generated
   private Render3DUtil() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   @Generated
   public static void setLastProjMat(Matrix4f lastProjMat) {
      Render3DUtil.lastProjMat = lastProjMat;
   }

   @Generated
   public static void setLastWorldSpaceMatrix(Pose lastWorldSpaceMatrix) {
      Render3DUtil.lastWorldSpaceMatrix = lastWorldSpaceMatrix;
   }

   public static final class GhostTexture {
      public Pose entry;
      public Identifier id;
      public float x;
      public float y;
      public float width;
      public float height;
      public final Vector4i color = new Vector4i();
      public Runnable setupBlendFunc;

      GhostTexture() {
      }

      void set(Pose entry, Identifier id, float x, float y, float width, float height, Vector4i color, Runnable setupBlendFunc) {
         this.entry = entry;
         this.id = id;
         this.x = x;
         this.y = y;
         this.width = width;
         this.height = height;
         this.color.set(color);
         this.setupBlendFunc = setupBlendFunc;
      }
   }

   public static final class Line {
      public Pose entry;
      public Vec3 start;
      public Vec3 end;
      public int colorStart;
      public int colorEnd;
      public float width;

      Line() {
      }

      public Line(Pose entry, Vec3 start, Vec3 end, int colorStart, int colorEnd, float width) {
         this.set(entry, start, end, colorStart, colorEnd, width);
      }

      void set(Pose entry, Vec3 start, Vec3 end, int colorStart, int colorEnd, float width) {
         this.entry = entry;
         this.start = start;
         this.end = end;
         this.colorStart = colorStart;
         this.colorEnd = colorEnd;
         this.width = width;
      }
   }

   public static final class Quad {
      public Pose entry;
      public Vec3 x;
      public Vec3 y;
      public Vec3 w;
      public Vec3 z;
      public int color;

      Quad() {
      }

      void set(Pose entry, Vec3 x, Vec3 y, Vec3 w, Vec3 z, int color) {
         this.entry = entry;
         this.x = x;
         this.y = y;
         this.w = w;
         this.z = z;
         this.color = color;
      }
   }

   public static final class Texture {
      public Pose entry;
      public Identifier id;
      public float x;
      public float y;
      public float width;
      public float height;
      public final Vector4i color = new Vector4i();

      Texture() {
      }

      void set(Pose entry, Identifier id, float x, float y, float width, float height, Vector4i color) {
         this.entry = entry;
         this.id = id;
         this.x = x;
         this.y = y;
         this.width = width;
         this.height = height;
         this.color.set(color);
      }
   }

   public static final class Triangle {
      public Pose entry;
      public Vec3 a;
      public Vec3 b;
      public Vec3 c;
      public int color;

      Triangle() {
      }

      void set(Pose entry, Vec3 a, Vec3 b, Vec3 c, int color) {
         this.entry = entry;
         this.a = a;
         this.b = b;
         this.c = c;
         this.color = color;
      }
   }
}
