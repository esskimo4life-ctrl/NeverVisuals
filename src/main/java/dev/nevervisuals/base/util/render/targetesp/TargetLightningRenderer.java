package dev.nevervisuals.base.util.render.targetesp;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.platform.GlStateManager.DstFactor;
import com.mojang.blaze3d.platform.GlStateManager.SrcFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.nevervisuals.api.feature.module.ITargetRenderModule;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.render.TargetRenderer;
import dev.nevervisuals.base.util.render.compat.GLCompat;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * TargetESP lightning bolt renderer and state.
 */
public final class TargetLightningRenderer implements QuickImports {
   private static final int BOLT_COUNT = 3;
   private static final int POINTS_PER_BOLT = 4;
   private static final int SUBDIV_DEPTH = 4;
   private static final int MAX_BRANCH_DEPTH = 2;
   private static final float JITTER_CELL_RATE = 6.0F;
   private static final float RIBBON_HALF_SCALE = 0.0048F;

   private static final class LightningState {
      float time;
      float occlusion;
      long lastNanos;
   }

   private static final Map<Integer, LightningState> STATES = new HashMap<>();

   private TargetLightningRenderer() {
   }

   public static void draw(PoseStack matrix, LivingEntity target, float animation, float red, ITargetRenderModule module) {
      if (animation <= 0.01F || target == null || mc.level == null) {
         return;
      }
      Camera camera = mc.gameRenderer.getMainCamera();
      if (camera == null) {
         return;
      }

      long nowNanos = System.nanoTime();
      LightningState state = STATES.computeIfAbsent(target.getId(), k -> {
         LightningState s = new LightningState();
         s.lastNanos = nowNanos;
         return s;
      });
      float dt = state.lastNanos == 0L ? 0.016F : Math.min(0.05F, (nowNanos - state.lastNanos) * 1.0E-9F);
      state.lastNanos = nowNanos;

      float speed = Math.max(0.25F, module.getLightningSpeed());
      float widthMult = Math.max(0.25F, module.getLightningWidth());
      state.time += dt * speed;

      boolean occluded = target.isInvisible()
         || mc.level.clip(new ClipContext(
            camera.position(),
            target.getEyePosition(),
            ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE,
            mc.player != null ? mc.player : target
         )).getType() != HitResult.Type.MISS;

      float targetOcc = occluded ? 1.0F : 0.0F;
      state.occlusion += (targetOcc - state.occlusion) * Math.min(1.0F, dt / 0.35F);

      Vec3 camPos = camera.position();
      Vec3 relBase = MathUtil.interpolate(target).subtract(camPos);
      Matrix4f mat = matrix.last().pose();

      int espRgb = TargetRenderer.getGradientColor(0, red, module);
      int baseColor = ColorUtil.multAlpha(espRgb, animation);

      GLCompat.enableBlend();
      GLCompat.blendFunc(SrcFactor.SRC_ALPHA, DstFactor.ONE);
      GLCompat.disableCull();
      GLCompat.depthMask(false);
      GLCompat.setShader(ShaderProgramKeys.POSITION_COLOR);

      // Pass 1: visible segments in front of world geometry (depth test GL_GEQUAL)
      GLCompat.enableDepthTest();
      drawPass(mat, relBase, target.getBbWidth(), target.getBbHeight(), state.time, baseColor, 1.0F, animation, widthMult);

      // Pass 2: soft through-wall glow when occluded
      if (state.occlusion > 0.01F) {
         GLCompat.disableDepthTest();
         drawPass(mat, relBase, target.getBbWidth(), target.getBbHeight(), state.time, baseColor, state.occlusion * 0.45F, animation, widthMult);
         GLCompat.enableDepthTest();
      }

      GLCompat.defaultBlendFunc();
      GLCompat.depthMask(true);
      GLCompat.enableCull();
   }

   private static void drawPass(
      Matrix4f mat,
      Vec3 relBase,
      float entityWidth,
      float entityHeight,
      float time,
      int baseColor,
      float alphaScale,
      float progress,
      float widthMult
   ) {
      if (alphaScale <= 0.005F) {
         return;
      }

      BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
      buildGeometry(mat, buffer, relBase, entityWidth, entityHeight, time, baseColor, alphaScale, progress, widthMult);
      MeshData mesh = buffer.build();
      if (mesh != null) {
         BufferRenderer.drawWithGlobalProgram(mesh);
      }
   }

   private static void buildGeometry(
      Matrix4f mat,
      BufferBuilder out,
      Vec3 relBase,
      float entityWidth,
      float entityHeight,
      float time,
      int baseColor,
      float alphaScale,
      float progress,
      float widthMult
   ) {
      float radius = entityWidth * 0.75F + 0.16F;
      float height = Math.max(0.4F, entityHeight);
      float cellPos = time * JITTER_CELL_RATE;
      int cell = (int) Math.floor(cellPos);
      float cellFrac = cellPos - cell;

      int baseA = (baseColor >>> 24) & 0xFF;
      int scaledRgb = baseColor & 0x00FFFFFF;
      float baseAlpha = (baseA / 255.0F) * alphaScale;

      float[] px = new float[POINTS_PER_BOLT];
      float[] py = new float[POINTS_PER_BOLT];
      float[] pz = new float[POINTS_PER_BOLT];

      for (int b = 0; b < BOLT_COUNT; b++) {
         float phase = time * 1.3F + b / (float) BOLT_COUNT;
         int cycle = (int) Math.floor(phase);
         float frac = phase - cycle;

         float fadeIn = Mth.clamp(frac / 0.08F, 0.0F, 1.0F);
         float fadeOut = 1.0F - Mth.clamp((frac - 0.42F) / 0.30F, 0.0F, 1.0F);
         float flicker = Mth.clamp(0.55F + 0.45F * hashNoise(b, 900, cell * 4), 0.0F, 1.0F);
         float intensity = fadeIn * fadeOut * flicker;
         if (intensity <= 0.01F) {
            continue;
         }

         float bob = height * 0.16F * Mth.sin(time * 1.7F + b * 2.1F);
         float startAngle = hashNoise(b, 11, cycle) * (float) Math.PI;
         float turns = 0.6F + 0.5F * Math.abs(hashNoise(b, 12, cycle));
         float dir = hashNoise(b, 13, cycle) >= 0.0F ? 1.0F : -1.0F;
         float topY = height * (0.85F + 0.05F * hashNoise(b, 14, cycle));
         float spanY = height * 0.67F;
         float boltRadius = radius * (1.0F + 0.12F * hashNoise(b, 15, cycle));
         float spin = time * 0.9F;

         for (int p = 0; p < POINTS_PER_BOLT; p++) {
            float t = p / (float) (POINTS_PER_BOLT - 1);
            float ang = startAngle + spin + dir * turns * (float) (Math.PI * 2.0) * t;
            px[p] = (float) relBase.x + Mth.cos(ang) * boltRadius;
            pz[p] = (float) relBase.z + Mth.sin(ang) * boltRadius;
            py[p] = (float) relBase.y + topY - spanY * t + bob;
         }

         float aOuter = Math.min(1.0F, intensity * 0.38F) * baseAlpha;
         float aMid = Math.min(1.0F, intensity * 0.95F) * baseAlpha;
         float aCore = Math.min(1.0F, intensity) * baseAlpha;

         float wOuter = 22.0F * intensity * progress;
         float wMid = 10.0F * intensity * progress;
         float wCore = 9.0F * intensity * progress;

         for (int p = 1; p < POINTS_PER_BOLT; p++) {
            int seed = ((b * 131 + p) * 17 + cycle * 101) | 1;
            subdivide(mat, out, px[p - 1], py[p - 1], pz[p - 1], px[p], py[p], pz[p], SUBDIV_DEPTH, wOuter, scaledRgb, aOuter, aOuter, seed, cell, cellFrac, 0, widthMult);
            subdivide(mat, out, px[p - 1], py[p - 1], pz[p - 1], px[p], py[p], pz[p], SUBDIV_DEPTH, wMid, scaledRgb, aMid, aMid, seed, cell, cellFrac, 0, widthMult);
            subdivide(mat, out, px[p - 1], py[p - 1], pz[p - 1], px[p], py[p], pz[p], SUBDIV_DEPTH, wCore, 0x00FFFFFF, aCore, aCore, seed, cell, cellFrac, 0, widthMult);
         }
      }
   }

   private static void subdivide(
      Matrix4f mat,
      BufferBuilder out,
      float x0, float y0, float z0,
      float x1, float y1, float z1,
      int depth,
      float width,
      int rgb,
      float a0,
      float a1,
      int seed,
      int cell,
      float cellFrac,
      int branchDepth,
      float widthMult
   ) {
      if (depth <= 0) {
         emitSegment(mat, out, x0, y0, z0, x1, y1, z1, width * widthMult, rgb, a0, a1);
         return;
      }

      float dx = x1 - x0;
      float dy = y1 - y0;
      float dz = z1 - z0;
      float lenSq = dx * dx + dy * dy + dz * dz;
      if (lenSq <= 1.0E-8F) {
         return;
      }
      float len = (float) Math.sqrt(lenSq);
      float invLen = 1.0F / len;
      float nx = dx * invLen;
      float ny = dy * invLen;
      float nz = dz * invLen;

      // Build orthonormal basis (u, v) perpendicular to segment
      float ax = Math.abs(ny) < 0.9F ? 0.0F : 1.0F;
      float ay = Math.abs(ny) < 0.9F ? 1.0F : 0.0F;
      float az = 0.0F;
      float ux = ny * az - nz * ay;
      float uy = nz * ax - nx * az;
      float uz = nx * ay - ny * ax;
      float uLen = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
      if (uLen > 1.0E-5F) {
         ux /= uLen;
         uy /= uLen;
         uz /= uLen;
      }
      float vx = ny * uz - nz * uy;
      float vy = nz * ux - nx * uz;
      float vz = nx * uy - ny * ux;

      float jU = smoothNoise(seed, 0, cell, cellFrac);
      float jV = smoothNoise(seed, 1, cell, cellFrac);
      float disp = len * 0.30F;
      float mx = (x0 + x1) * 0.5F + (ux * jU + vx * jV) * disp;
      float my = (y0 + y1) * 0.5F + (uy * jU + vy * jV) * disp;
      float mz = (z0 + z1) * 0.5F + (uz * jU + vz * jV) * disp;
      float midA = (a0 + a1) * 0.5F;

      subdivide(mat, out, x0, y0, z0, mx, my, mz, depth - 1, width, rgb, a0, midA, seed * 2 + 7, cell, cellFrac, branchDepth, widthMult);
      subdivide(mat, out, mx, my, mz, x1, y1, z1, depth - 1, width, rgb, midA, a1, seed * 2 + 9, cell, cellFrac, branchDepth, widthMult);

      if (branchDepth < MAX_BRANCH_DEPTH && depth >= 2 && smoothNoise(seed, 2, cell, cellFrac) > 0.45F) {
         float bU = smoothNoise(seed, 3, cell, cellFrac);
         float bV = smoothNoise(seed, 4, cell, cellFrac);
         float bdx = nx * 0.40F + ux * bU + vx * bV;
         float bdy = ny * 0.40F + uy * bU + vy * bV;
         float bdz = nz * 0.40F + uz * bU + vz * bV;
         float bLen = (float) Math.sqrt(bdx * bdx + bdy * bdy + bdz * bdz);
         if (bLen > 1.0E-5F) {
            float scaleLen = (len * 0.75F) / bLen;
            subdivide(
               mat,
               out,
               mx,
               my,
               mz,
               mx + bdx * scaleLen,
               my + bdy * scaleLen,
               mz + bdz * scaleLen,
               Math.min(depth - 1, 3),
               width * 0.55F,
               rgb,
               midA * 0.70F,
               0.0F,
               seed * 3 + 13,
               cell,
               cellFrac,
               branchDepth + 1,
               widthMult
            );
         }
      }
   }

   private static void emitSegment(
      Matrix4f mat,
      BufferBuilder out,
      float x0, float y0, float z0,
      float x1, float y1, float z1,
      float width,
      int rgb,
      float a0,
      float a1
   ) {
      float dx = x1 - x0;
      float dy = y1 - y0;
      float dz = z1 - z0;

      // Segment is already in camera-relative world space, so toCam = -midpoint
      float mx = -(x0 + x1) * 0.5F;
      float my = -(y0 + y1) * 0.5F;
      float mz = -(z0 + z1) * 0.5F;

      float sx = dy * mz - dz * my;
      float sy = dz * mx - dx * mz;
      float sz = dx * my - dy * mx;
      float sLen = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
      if (sLen <= 1.0E-6F) {
         return;
      }
      float hw = (width * RIBBON_HALF_SCALE) / sLen;
      sx *= hw;
      sy *= hw;
      sz *= hw;

      int r = (rgb >> 16) & 0xFF;
      int g = (rgb >> 8) & 0xFF;
      int b = rgb & 0xFF;
      int alpha0 = Math.clamp(Math.round(a0 * 255.0F), 0, 255);
      int alpha1 = Math.clamp(Math.round(a1 * 255.0F), 0, 255);

      out.addVertex(mat, x0 + sx, y0 + sy, z0 + sz).setColor(r, g, b, alpha0);
      out.addVertex(mat, x1 + sx, y1 + sy, z1 + sz).setColor(r, g, b, alpha1);
      out.addVertex(mat, x1 - sx, y1 - sy, z1 - sz).setColor(r, g, b, alpha1);
      out.addVertex(mat, x0 - sx, y0 - sy, z0 - sz).setColor(r, g, b, alpha0);
   }

   private static float hashNoise(int x, int y, int z) {
      int h = x * 374761393 + y * 668265263 + z * 1274126177;
      h = (h ^ (h >>> 13)) * 1274126177;
      h ^= h >>> 16;
      return (h & 0xFFFF) / 32768.0F - 1.0F;
   }

   private static float smoothNoise(int x, int y, int cell, float frac) {
      float u = frac * frac * (3.0F - 2.0F * frac);
      float n0 = hashNoise(x, y, cell * 4);
      float n1 = hashNoise(x, y, (cell + 1) * 4);
      return n0 + (n1 - n0) * u;
   }
}
