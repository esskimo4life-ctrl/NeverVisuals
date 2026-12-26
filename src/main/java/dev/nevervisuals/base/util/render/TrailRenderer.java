package dev.nevervisuals.base.util.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.awt.Color;
import java.util.ArrayDeque;
import java.util.List;
import lombok.Generated;
import net.minecraft.client.Camera;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.render.compat.GLCompat;
import dev.nevervisuals.implement.features.modules.effects.Trails;

public final class TrailRenderer implements QuickImports {
   private static final float FIXED_TRAIL_HEIGHT = 1.8F;
   private static final ArrayDeque<TrailRenderer.TrailData> TRAIL_QUEUE = new ArrayDeque<>();
   private static final ArrayDeque<TrailRenderer.TrailData> RIBBON_QUEUE = new ArrayDeque<>();
   private static final ArrayDeque<TrailRenderer.DebugLineData> DEBUG_LINE_QUEUE = new ArrayDeque<>();
   private static final ArrayDeque<TrailRenderer.TailData> TAIL_QUEUE = new ArrayDeque<>();
   private static final PoseStack SCRATCH_MATRIX = new PoseStack();
   private static long cachedTime = 0L;

   public static void queueTrails(PoseStack stack, List<Trails.Trail> trails, Trails module, Player entity) {
      if (!trails.isEmpty() && trails.size() >= 2) {
         TRAIL_QUEUE.add(new TrailRenderer.TrailData(getRotationOnlyMatrix(stack.last().pose()), trails, module, entity));
      }
   }

   public static void queueDebugLines(PoseStack stack, List<Trails.Trail> trails, Trails module, Player entity) {
      if (!trails.isEmpty() && trails.size() >= 2) {
         DEBUG_LINE_QUEUE.add(new TrailRenderer.DebugLineData(getRotationOnlyMatrix(stack.last().pose()), trails, module, entity));
      }
   }

   public static void queueBraidedRibbons(PoseStack stack, List<Trails.Trail> trails, Trails module, Player entity) {
      if (!trails.isEmpty() && trails.size() >= 2) {
         RIBBON_QUEUE.add(new TrailRenderer.TrailData(getRotationOnlyMatrix(stack.last().pose()), trails, module, entity));
      }
   }

   public static void queueTails(PoseStack stack, List<Trails.Trail> trails, Trails module) {
      if (!trails.isEmpty()) {
         TAIL_QUEUE.add(new TrailRenderer.TailData(new Matrix4f(stack.last().pose()), trails, module));
      }
   }

   public static void renderBatches() {
      cachedTime = System.currentTimeMillis();
      if (!TRAIL_QUEUE.isEmpty()) {
         renderTrailBatch();
      }

      if (!RIBBON_QUEUE.isEmpty()) {
         renderRibbonBatch();
      }

      if (!DEBUG_LINE_QUEUE.isEmpty()) {
         renderDebugLineBatch();
      }

      if (!TAIL_QUEUE.isEmpty()) {
         renderTailBatch();
      }
   }

   private static void renderTrailBatch() {
      GLCompat.disableCull();
      GLCompat.enableBlend();
      GLCompat.defaultBlendFunc();
      GLCompat.enableDepthTest();
      GLCompat.depthMask(false);
      GLCompat.blendFunc(770, 771);
      GLCompat.setShader(ShaderProgramKeys.POSITION_COLOR);
      BufferBuilder bufferBuilder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

      while (!TRAIL_QUEUE.isEmpty()) {
         TrailRenderer.TrailData data = TRAIL_QUEUE.poll();
         List<Trails.Trail> trails = data.trails;
         Trails module = data.module;
         Matrix4f matrix = data.matrix;
         Vec3 cameraPos = mc.gameRenderer.getMainCamera().position();
         float down = module.getDown().getValue();
         boolean renderHalf = module.getRenderHalf().isValue();
         String styleStr = module.getStyle().getSelected();
         boolean isFaded = styleStr.equals("Faded");
         boolean isInvert = styleStr.equals("Invert");
         float alphaFactorValue = module.getAlphaFactor().getValue();

         for (int i = 0; i < trails.size() - 1; i++) {
            Trails.Trail current = trails.get(i);
            Trails.Trail next = trails.get(i + 1);
            Vec3 currentPos = current.currentPos;
            Vec3 nextPos = next.currentPos;
            float currentAlpha = current.getAlpha();
            float nextAlpha = next.getAlpha();
            int currentColor = current.cachedColor;
            int nextColor = next.cachedColor;
            float trailHeight = current.entityHeight > 0.1F ? current.entityHeight : FIXED_TRAIL_HEIGHT;
            float x1 = (float)(currentPos.x - cameraPos.x);
            float y1 = (float)(currentPos.y - cameraPos.y) + down;
            float z1 = (float)(currentPos.z - cameraPos.z);
            float x2 = (float)(nextPos.x - cameraPos.x);
            float y2 = (float)(nextPos.y - cameraPos.y) + down;
            float z2 = (float)(nextPos.z - cameraPos.z);
            int currentBottomAlpha;
            int currentMidAlpha;
            int currentTopAlpha;
            int nextBottomAlpha;
            int nextMidAlpha;
            int nextTopAlpha;
            if (isFaded) {
               currentBottomAlpha = (int)(computeFadedAlpha(0.0F, trailHeight) * currentAlpha);
               currentMidAlpha = (int)(computeFadedAlpha(trailHeight / 2.0F, trailHeight) * currentAlpha);
               currentTopAlpha = renderHalf ? 0 : (int)(computeFadedAlpha(trailHeight, trailHeight) * currentAlpha);
               nextBottomAlpha = (int)(computeFadedAlpha(0.0F, trailHeight) * nextAlpha);
               nextMidAlpha = (int)(computeFadedAlpha(trailHeight / 2.0F, trailHeight) * nextAlpha);
               nextTopAlpha = renderHalf ? 0 : (int)(computeFadedAlpha(trailHeight, trailHeight) * nextAlpha);
            } else if (isInvert) {
               currentBottomAlpha = (int)(computeFadedAlphaInvert(0.0F, trailHeight, alphaFactorValue) * currentAlpha);
               currentMidAlpha = (int)(computeFadedAlphaInvert(trailHeight / 2.0F, trailHeight, alphaFactorValue) * currentAlpha);
               currentTopAlpha = renderHalf ? 0 : (int)(computeFadedAlphaInvert(trailHeight, trailHeight, alphaFactorValue) * currentAlpha);
               nextBottomAlpha = (int)(computeFadedAlphaInvert(0.0F, trailHeight, alphaFactorValue) * nextAlpha);
               nextMidAlpha = (int)(computeFadedAlphaInvert(trailHeight / 2.0F, trailHeight, alphaFactorValue) * nextAlpha);
               nextTopAlpha = renderHalf ? 0 : (int)(computeFadedAlphaInvert(trailHeight, trailHeight, alphaFactorValue) * nextAlpha);
            } else {
               currentBottomAlpha = (int)(currentAlpha * 255.0F);
               currentMidAlpha = (int)(currentAlpha * 255.0F);
               currentTopAlpha = renderHalf ? 0 : (int)(currentAlpha * 255.0F);
               nextBottomAlpha = (int)(nextAlpha * 255.0F);
               nextMidAlpha = (int)(nextAlpha * 255.0F);
               nextTopAlpha = renderHalf ? 0 : (int)(nextAlpha * 255.0F);
            }

            int currentR = currentColor >> 16 & 0xFF;
            int currentG = currentColor >> 8 & 0xFF;
            int currentB = currentColor & 0xFF;
            int nextR = nextColor >> 16 & 0xFF;
            int nextG = nextColor >> 8 & 0xFF;
            int nextB = nextColor & 0xFF;
            bufferBuilder.addVertex(matrix, x1, y1, z1).setColor(currentR, currentG, currentB, currentBottomAlpha);
            bufferBuilder.addVertex(matrix, x2, y2, z2).setColor(nextR, nextG, nextB, nextBottomAlpha);
            bufferBuilder.addVertex(matrix, x2, y2 + trailHeight / 2.0F, z2).setColor(nextR, nextG, nextB, nextMidAlpha);
            bufferBuilder.addVertex(matrix, x1, y1 + trailHeight / 2.0F, z1).setColor(currentR, currentG, currentB, currentMidAlpha);
            if (!renderHalf) {
               bufferBuilder.addVertex(matrix, x1, y1 + trailHeight / 2.0F, z1).setColor(currentR, currentG, currentB, currentMidAlpha);
               bufferBuilder.addVertex(matrix, x2, y2 + trailHeight / 2.0F, z2).setColor(nextR, nextG, nextB, nextMidAlpha);
               bufferBuilder.addVertex(matrix, x2, y2 + trailHeight, z2).setColor(nextR, nextG, nextB, nextTopAlpha);
               bufferBuilder.addVertex(matrix, x1, y1 + trailHeight, z1).setColor(currentR, currentG, currentB, currentTopAlpha);
            }
         }
      }

      BufferRenderer.drawWithGlobalProgram(bufferBuilder.buildOrThrow());
      GLCompat.disableDepthTest();
      GLCompat.disableBlend();
      GLCompat.enableCull();
      GLCompat.depthMask(true);
   }

   private static void renderDebugLineBatch() {
      GLCompat.enableBlend();
      GLCompat.disableCull();
      GLCompat.enableDepthTest();
      GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
      GLCompat.setShader(ShaderProgramKeys.RENDERTYPE_LINES);
      BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH);
      SCRATCH_MATRIX.setIdentity();

      while (!DEBUG_LINE_QUEUE.isEmpty()) {
         TrailRenderer.DebugLineData data = DEBUG_LINE_QUEUE.poll();
         List<Trails.Trail> trails = data.trails;
         Trails module = data.module;
         Vec3 cameraPos = mc.gameRenderer.getMainCamera().position();
         GLCompat.lineWidth(module.getLineWidth().getValue());
         float down = module.getDown().getValue();
         boolean renderHalf = module.getRenderHalf().isValue();
         SCRATCH_MATRIX.last().pose().set(data.matrix);
         Pose entry = SCRATCH_MATRIX.last();

         for (int i = 0; i < trails.size() - 1; i++) {
            Trails.Trail current = trails.get(i);
            Trails.Trail next = trails.get(i + 1);
            Vec3 currentPos = current.currentPos;
            Vec3 nextPos = next.currentPos;
            float currentAlpha = current.getAlpha();
            float nextAlpha = next.getAlpha();
            float currentBottomY = down;
            float currentTopY = (current.entityHeight > 0.1F ? current.entityHeight : FIXED_TRAIL_HEIGHT) + down;
            float nextBottomY = down;
            float nextTopY = (next.entityHeight > 0.1F ? next.entityHeight : FIXED_TRAIL_HEIGHT) + down;
            int currentColor = current.cachedColor;
            int nextColor = next.cachedColor;
            float avgAlpha = (currentAlpha + nextAlpha) / 2.0F;
            int avgR = ((currentColor >> 16 & 0xFF) + (nextColor >> 16 & 0xFF)) / 2;
            int avgG = ((currentColor >> 8 & 0xFF) + (nextColor >> 8 & 0xFF)) / 2;
            int avgB = ((currentColor & 0xFF) + (nextColor & 0xFF)) / 2;
            int avgA = (int)(avgAlpha * 255.0F);
            int avgColorInt = avgA << 24 | avgR << 16 | avgG << 8 | avgB;
            float bsx = (float)(currentPos.x - cameraPos.x);
            float bsy = (float)(currentPos.y - cameraPos.y) + currentBottomY;
            float bsz = (float)(currentPos.z - cameraPos.z);
            float bex = (float)(nextPos.x - cameraPos.x);
            float bey = (float)(nextPos.y - cameraPos.y) + nextBottomY;
            float bez = (float)(nextPos.z - cameraPos.z);
            buffer.addVertex(entry.pose(), bsx, bsy, bsz)
               .setColor(avgColorInt)
               .setNormal(entry, bex - bsx, bey - bsy, bez - bsz)
               .setLineWidth(module.getLineWidth().getValue());
            buffer.addVertex(entry.pose(), bex, bey, bez)
               .setColor(avgColorInt)
               .setNormal(entry, bex - bsx, bey - bsy, bez - bsz)
               .setLineWidth(module.getLineWidth().getValue());
            if (!renderHalf) {
               float tsx = (float)(currentPos.x - cameraPos.x);
               float tsy = (float)(currentPos.y - cameraPos.y) + currentTopY;
               float tsz = (float)(currentPos.z - cameraPos.z);
               float tex = (float)(nextPos.x - cameraPos.x);
               float tey = (float)(nextPos.y - cameraPos.y) + nextTopY;
               float tez = (float)(nextPos.z - cameraPos.z);
               buffer.addVertex(entry.pose(), tsx, tsy, tsz)
                  .setColor(avgColorInt)
                  .setNormal(entry, tex - tsx, tey - tsy, tez - tsz)
                  .setLineWidth(module.getLineWidth().getValue());
               buffer.addVertex(entry.pose(), tex, tey, tez)
                  .setColor(avgColorInt)
                  .setNormal(entry, tex - tsx, tey - tsy, tez - tsz)
                  .setLineWidth(module.getLineWidth().getValue());
            }
         }
      }

      BufferRenderer.drawWithGlobalProgram(buffer.buildOrThrow());
      GLCompat.disableDepthTest();
      GLCompat.lineWidth(1.0F);
      GLCompat.enableCull();
      GLCompat.disableBlend();
   }

   private static void renderRibbonBatch() {
      GLCompat.disableCull();
      GLCompat.enableBlend();
      GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
      GLCompat.enableDepthTest();
      GLCompat.depthMask(false);
      GLCompat.setShader(ShaderProgramKeys.POSITION_COLOR);
      BufferBuilder bufferBuilder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
      Vec3 cameraPos = mc.gameRenderer.getMainCamera().position();
      double timePhase = cachedTime * 0.004;

      while (!RIBBON_QUEUE.isEmpty()) {
         TrailRenderer.TrailData data = RIBBON_QUEUE.poll();
         List<Trails.Trail> trails = data.trails;
         Matrix4f matrix = data.matrix;
         float halfW = 0.045F;

         for (int r = 0; r < 3; r++) {
            double rOffset = (r - 1) * 0.18;
            double rPhase = r * (Math.PI * 2.0 / 3.0);

            for (int i = 0; i < trails.size() - 1; i++) {
               Trails.Trail cur = trails.get(i);
               Trails.Trail nxt = trails.get(i + 1);
               float a1 = cur.getAlpha();
               float a2 = nxt.getAlpha();
               int c1 = ColorUtil.multAlpha(cur.cachedColor, a1 * 0.85F);
               int c2 = ColorUtil.multAlpha(nxt.cachedColor, a2 * 0.85F);

               double wave1 = timePhase + i * 0.35 + rPhase;
               double wave2 = timePhase + (i + 1) * 0.35 + rPhase;
               float yBase = 0.72F + (float)rOffset;

               float x1 = (float)(cur.currentPos.x - cameraPos.x + Math.sin(wave1) * 0.14);
               float y1 = (float)(cur.currentPos.y - cameraPos.y + yBase + Math.cos(wave1) * 0.10);
               float z1 = (float)(cur.currentPos.z - cameraPos.z + Math.cos(wave1) * 0.14);
               float x2 = (float)(nxt.currentPos.x - cameraPos.x + Math.sin(wave2) * 0.14);
               float y2 = (float)(nxt.currentPos.y - cameraPos.y + yBase + Math.cos(wave2) * 0.10);
               float z2 = (float)(nxt.currentPos.z - cameraPos.z + Math.cos(wave2) * 0.14);

               bufferBuilder.addVertex(matrix, x1, y1 - halfW, z1).setColor(c1);
               bufferBuilder.addVertex(matrix, x2, y2 - halfW, z2).setColor(c2);
               bufferBuilder.addVertex(matrix, x2, y2 + halfW, z2).setColor(c2);
               bufferBuilder.addVertex(matrix, x1, y1 + halfW, z1).setColor(c1);
            }
         }
      }

      BufferRenderer.drawWithGlobalProgram(bufferBuilder.buildOrThrow());
      GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
      GLCompat.disableDepthTest();
      GLCompat.disableBlend();
      GLCompat.enableCull();
      GLCompat.depthMask(true);
   }

   private static Identifier resolveTailTexture() {
      Trails mod = Trails.getInstance();
      String mode = mod != null ? mod.getPlayers().getSelected() : "Tail";
      return switch (mode) {
         case "Sparks" -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/spark.png");
         case "Petals" -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/petal.png");
         case "Stars" -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/star.png");
         case "Hearts" -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/heart.png");
         default -> Identifier.parse("textures/particles/firefly.png");
      };
   }

   private static void renderTailBatch() {
      Camera camera = mc.gameRenderer.getMainCamera();
      GLCompat.setShaderTexture(0, resolveTailTexture());
      GLCompat.enableBlend();
      GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
      GLCompat.enableDepthTest();
      GLCompat.depthMask(false);
      GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
      BufferBuilder bufferBuilder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
      float alpha = 1.0F;
      float cameraPitch = camera.xRot();
      float cameraYaw = camera.yRot();
      Vec3 cameraPos = camera.position();
      Matrix4f billboardRotation = new Matrix4f().rotateX((float)Math.toRadians(cameraPitch)).rotateY((float)Math.toRadians(cameraYaw + 180.0F));
      Matrix4f inverseBillboard = new Matrix4f().rotateY((float)Math.toRadians(-cameraYaw)).rotateX((float)Math.toRadians(cameraPitch));
      Matrix4f matrix = new Matrix4f();
      float sc = 0.6F;

      while (!TAIL_QUEUE.isEmpty()) {
         TrailRenderer.TailData data = TAIL_QUEUE.poll();
         List<Trails.Trail> trails = data.trails;
         Trails module = data.module;

         for (Trails.Trail ctx : trails) {
            Vec3 pos = ctx.currentPos;
            matrix.set(billboardRotation)
               .translate((float)(pos.x - cameraPos.x), (float)(pos.y - cameraPos.y + 0.9F), (float)(pos.z - cameraPos.z))
               .mul(inverseBillboard);
            float animAlpha = alpha * ctx.getAlpha();
            if (module.getColorMode().isSelected("Custom")) {
               int[] colors = module.getCustomColors();
               if (colors != null && colors.length > 0) {
                  if (module.getColorAnimation().isSelected("Wave")) {
                     int color = getWaveColor(colors, module, animAlpha);
                     bufferBuilder.addVertex(matrix, -sc, sc, 0.0F).setUv(0.0F, 1.0F).setColor(color);
                     bufferBuilder.addVertex(matrix, sc, sc, 0.0F).setUv(1.0F, 1.0F).setColor(color);
                     bufferBuilder.addVertex(matrix, sc, -sc, 0.0F).setUv(1.0F, 0.0F).setColor(color);
                     bufferBuilder.addVertex(matrix, -sc, -sc, 0.0F).setUv(0.0F, 0.0F).setColor(color);
                  } else {
                     int color1 = getVertexGradientColor(0, colors, module, animAlpha);
                     int color2 = getVertexGradientColor(90, colors, module, animAlpha);
                     int color3 = getVertexGradientColor(180, colors, module, animAlpha);
                     int color4 = getVertexGradientColor(270, colors, module, animAlpha);
                     bufferBuilder.addVertex(matrix, -sc, sc, 0.0F).setUv(0.0F, 1.0F).setColor(color1);
                     bufferBuilder.addVertex(matrix, sc, sc, 0.0F).setUv(1.0F, 1.0F).setColor(color2);
                     bufferBuilder.addVertex(matrix, sc, -sc, 0.0F).setUv(1.0F, 0.0F).setColor(color3);
                     bufferBuilder.addVertex(matrix, -sc, -sc, 0.0F).setUv(0.0F, 0.0F).setColor(color4);
                  }
               } else {
                  int col = ctx.color().getRGB();
                  int animatedAlpha = (int)(animAlpha * 255.0F);
                  int finalColor = ColorUtil.replAlpha(col, animatedAlpha);
                  bufferBuilder.addVertex(matrix, -sc, sc, 0.0F).setUv(0.0F, 1.0F).setColor(finalColor);
                  bufferBuilder.addVertex(matrix, sc, sc, 0.0F).setUv(1.0F, 1.0F).setColor(finalColor);
                  bufferBuilder.addVertex(matrix, sc, -sc, 0.0F).setUv(1.0F, 0.0F).setColor(finalColor);
                  bufferBuilder.addVertex(matrix, -sc, -sc, 0.0F).setUv(0.0F, 0.0F).setColor(finalColor);
               }
            } else {
               Color col = ctx.color();
               float colorFactor = ctx.getProgress();
               int interpolated = interpolateColorRgb(col, Color.WHITE, (float)Math.pow(1.0F - colorFactor, 2.0));
               int animatedAlpha = (int)(animAlpha * 255.0F);
               int finalColor = ColorUtil.replAlpha(interpolated, animatedAlpha);
               bufferBuilder.addVertex(matrix, -sc, sc, 0.0F).setUv(0.0F, 1.0F).setColor(finalColor);
               bufferBuilder.addVertex(matrix, sc, sc, 0.0F).setUv(1.0F, 1.0F).setColor(finalColor);
               bufferBuilder.addVertex(matrix, sc, -sc, 0.0F).setUv(1.0F, 0.0F).setColor(finalColor);
               bufferBuilder.addVertex(matrix, -sc, -sc, 0.0F).setUv(0.0F, 0.0F).setColor(finalColor);
            }
         }
      }

      BufferRenderer.drawWithGlobalProgram(bufferBuilder.buildOrThrow());
      GLCompat.disableDepthTest();
      GLCompat.depthMask(true);
      GLCompat.disableBlend();
   }

   private static int getWaveColor(int[] colors, Trails module, float alpha) {
      if (colors.length == 1) {
         return ColorUtil.multAlpha(colors[0], alpha);
      } else {
         int angle = (int)(cachedTime / 8L % 360L);
         if (colors.length == 2) {
            angle = angle >= 180 ? 360 - angle : angle;
            return ColorUtil.multAlpha(ColorUtil.overCol(colors[0], colors[1], angle / 180.0F), alpha);
         } else {
            float timeProgress = (float)(cachedTime / 10L % (colors.length * 360L)) / 360.0F;
            int index1 = (int)Math.floor(timeProgress) % colors.length;
            int index2 = (index1 + 1) % colors.length;
            float lerp = timeProgress - (int)Math.floor(timeProgress);
            return ColorUtil.multAlpha(ColorUtil.overCol(colors[index1], colors[index2], lerp), alpha);
         }
      }
   }

   private static int getVertexGradientColor(int angleOffset, int[] colors, Trails module, float alpha) {
      if (colors.length == 1) {
         return ColorUtil.multAlpha(colors[0], alpha);
      } else {
         int angle = (int)((cachedTime / 8L + angleOffset) % 360L);
         if (colors.length == 2) {
            angle = angle >= 180 ? 360 - angle : angle;
            return ColorUtil.multAlpha(ColorUtil.overCol(colors[0], colors[1], angle / 180.0F), alpha);
         } else {
            float progress = angle / 360.0F;
            float colorIndex = progress * colors.length;
            int index1 = (int)colorIndex % colors.length;
            int index2 = (index1 + 1) % colors.length;
            float lerp = colorIndex - (int)colorIndex;
            return ColorUtil.multAlpha(ColorUtil.overCol(colors[index1], colors[index2], lerp), alpha);
         }
      }
   }

   private static int interpolateColorRgb(Color c1, Color c2, float percent) {
      int r = (int)(c1.getRed() + (c2.getRed() - c1.getRed()) * percent);
      int g = (int)(c1.getGreen() + (c2.getGreen() - c1.getGreen()) * percent);
      int b = (int)(c1.getBlue() + (c2.getBlue() - c1.getBlue()) * percent);
      return 0xFF000000 | r << 16 | g << 8 | b;
   }

   private static int computeFadedAlpha(float yOffset, float height) {
      float yRelative = yOffset / height;
      return yRelative <= 0.5F ? (int)((1.0F - yRelative / 0.5F) * 255.0F) : (int)((yRelative - 0.5F) / 0.5F * 255.0F);
   }

   private static int computeFadedAlphaInvert(float yOffset, float height, float alphaFactorPercent) {
      float yRelative = yOffset / height;
      int alphaFactor = (int)(255.0F * (alphaFactorPercent / 100.0F));
      return yRelative <= 0.5F ? (int)(alphaFactor + yRelative / 0.5F * (255 - alphaFactor)) : (int)(255.0F - (yRelative - 0.5F) / 0.5F * (255 - alphaFactor));
   }

   private static Color getAnimatedColor(Trails.Trail trail, Trails module, float x, float y) {
      if (module.getColorMode().isSelected("Custom")) {
         int[] colors = module.getCustomColors();
         if (colors != null && colors.length > 0) {
            if (module.getColorAnimation().isSelected("Wave")) {
               int color = getWaveColor(colors, module, 1.0F);
               return new Color(color, true);
            } else {
               float progress = x;
               float colorIndex = progress * colors.length;
               int index1 = Math.min((int)colorIndex, colors.length - 1);
               int index2 = Math.min(index1 + 1, colors.length - 1);
               float lerp = colorIndex - (int)colorIndex;
               int color = ColorUtil.overCol(colors[index1], colors[index2], lerp);
               return new Color(color, true);
            }
         } else {
            return trail.color();
         }
      } else {
         Color c1 = TargetRenderer.topLeft;
         Color c2 = TargetRenderer.topRight;
         Color c3 = TargetRenderer.bottomRight;
         Color c4 = TargetRenderer.bottomLeft;
         if (c1 == null) {
            c1 = new Color(ColorUtil.getClientColor());
         }

         if (c2 == null) {
            c2 = c1;
         }

         if (c3 == null) {
            c3 = c1;
         }

         if (c4 == null) {
            c4 = c1;
         }

         Color top = lerpColor(c1, c2, x);
         Color bottom = lerpColor(c4, c3, x);
         return lerpColor(top, bottom, y);
      }
   }

   private static int getAnimatedColorInt(Trails.Trail trail, Trails module, float x, float y) {
      if (module.getColorMode().isSelected("Custom")) {
         int[] colors = module.getCustomColors();
         if (colors != null && colors.length > 0) {
            if (module.getColorAnimation().isSelected("Wave")) {
               return getWaveColor(colors, module, 1.0F);
            }

            float progress = x;
            float colorIndex = progress * colors.length;
            int index1 = Math.min((int)colorIndex, colors.length - 1);
            int index2 = Math.min(index1 + 1, colors.length - 1);
            float lerp = colorIndex - (int)colorIndex;
            return ColorUtil.overCol(colors[index1], colors[index2], lerp);
         } else {
            return trail.color().getRGB();
         }
      } else {
         Color c1 = TargetRenderer.topLeft;
         Color c2 = TargetRenderer.topRight;
         Color c3 = TargetRenderer.bottomRight;
         Color c4 = TargetRenderer.bottomLeft;
         if (c1 == null) {
            return ColorUtil.getClientColor();
         }

         if (c2 == null) {
            c2 = c1;
         }

         if (c3 == null) {
            c3 = c1;
         }

         if (c4 == null) {
            c4 = c1;
         }

         int topColor = lerpColorInt(c1.getRGB(), c2.getRGB(), x);
         int bottomColor = lerpColorInt(c4.getRGB(), c3.getRGB(), x);
         return lerpColorInt(topColor, bottomColor, y);
      }
   }

   private static Color lerpColor(Color a, Color b, float t) {
      int r = (int)(a.getRed() + (b.getRed() - a.getRed()) * t);
      int g = (int)(a.getGreen() + (b.getGreen() - a.getGreen()) * t);
      int b_ = (int)(a.getBlue() + (b.getBlue() - a.getBlue()) * t);
      return new Color(r, g, b_);
   }

   private static int lerpColorInt(int colorA, int colorB, float t) {
      int aR = colorA >> 16 & 0xFF;
      int aG = colorA >> 8 & 0xFF;
      int aB = colorA & 0xFF;
      int bR = colorB >> 16 & 0xFF;
      int bG = colorB >> 8 & 0xFF;
      int bB = colorB & 0xFF;
      int r = (int)(aR + (bR - aR) * t);
      int g = (int)(aG + (bG - aG) * t);
      int b = (int)(aB + (bB - aB) * t);
      return 0xFF000000 | r << 16 | g << 8 | b;
   }

   private static Matrix4f getRotationOnlyMatrix(Matrix4f source) {
      return new Matrix4f(source).setTranslation(0.0F, 0.0F, 0.0F);
   }

   @Generated
   private TrailRenderer() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   private record DebugLineData(Matrix4f matrix, List<Trails.Trail> trails, Trails module, Player entity) {
   }

   private record TailData(Matrix4f matrix, List<Trails.Trail> trails, Trails module) {
   }

   private record TrailData(Matrix4f matrix, List<Trails.Trail> trails, Trails module, Player entity) {
   }
}
