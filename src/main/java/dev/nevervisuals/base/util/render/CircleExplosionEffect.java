package dev.nevervisuals.base.util.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.world.phys.Vec3;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.render.compat.GLCompat;
import dev.nevervisuals.core.Main;

public class CircleExplosionEffect {
   private static final Minecraft mc = Main.mc;
   private static final Tesselator tessellator = Tesselator.getInstance();
   private static final List<CircleExplosionEffect.ActiveShockwave> activeShockwaves = new ArrayList<>();
   private static final int SEGMENTS = 90;
   private static final double PI2_OVER_SEGMENTS = MathUtil.PI2 / 90.0;
   private static final float MAX_RADIUS_MULT = 6.0F;
   private static final float LINE_WIDTH = 3.0F;

   public static void spawn(
      Vec3 centerPos, float entityWidth, float entityHeight, double circleStep, float red, int[] customColors, long lifetimeMs, float extraSpeed
   ) {
      long now = System.currentTimeMillis();
      float startRadius = entityWidth * 0.9F;
      double yAnim = MathUtil.absSinAnimation(circleStep) * entityHeight;
      double yAnim2 = MathUtil.absSinAnimation(circleStep - 0.45) * entityHeight;
      float verticalHeight = (float)Math.abs(yAnim - yAnim2);
      if (verticalHeight < 0.1F) {
         verticalHeight = 0.1F;
      }

      double ringY = centerPos.y + Math.max(yAnim, yAnim2);
      activeShockwaves.add(
         new CircleExplosionEffect.ActiveShockwave(now, centerPos.x, ringY, centerPos.z, startRadius, verticalHeight, red, customColors, lifetimeMs, extraSpeed)
      );
   }

   public static void render(PoseStack eventMatrix) {
      if (!activeShockwaves.isEmpty()) {
         if (RenderSystem.isOnRenderThread()) {
            long now = System.currentTimeMillis();
            activeShockwaves.removeIf(s -> now - s.startTime > s.lifetimeMs + 100L);
            if (!activeShockwaves.isEmpty()) {
               GLCompat.enableDepthTest();
               GLCompat.depthMask(false);
               GLCompat.enableBlend();
               GLCompat.disableCull();
               GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
               GLCompat.setShader(ShaderProgramKeys.POSITION_COLOR);

               for (CircleExplosionEffect.ActiveShockwave sw : activeShockwaves) {
                  float progress = Math.min((float)(now - sw.startTime) / (float)sw.lifetimeMs, 1.0F);
                  if (!(progress >= 1.0F)) {
                     renderShockwave(eventMatrix, sw, progress);
                  }
               }

               GLCompat.defaultBlendFunc();
               GLCompat.disableBlend();
               GLCompat.enableCull();
               GLCompat.depthMask(true);
               GLCompat.enableDepthTest();
            }
         }
      }
   }

   public static boolean hasActiveShockwaves() {
      return !activeShockwaves.isEmpty();
   }

   public static void clear() {
      activeShockwaves.clear();
   }

   private static void renderShockwave(PoseStack eventMatrix, CircleExplosionEffect.ActiveShockwave sw, float progress) {
      float eased = 1.0F - (float)Math.pow(1.0F - progress, 3.0);
      float radius = sw.startRadius * (1.0F + eased * 5.0F * sw.extraSpeed);
      float life = 1.0F - progress;
      float alpha = life * life;
      float vertHeight = sw.verticalHeight * life;
      if (vertHeight < 0.01F) {
         vertHeight = 0.01F;
      }

      if (!(alpha < 0.01F)) {
         BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);

         for (int i = 0; i <= 90; i++) {
            int idx = Math.min(i, 90);
            float cosI = (float)(Math.cos(idx * PI2_OVER_SEGMENTS) * radius);
            float sinI = (float)(-Math.sin(idx * PI2_OVER_SEGMENTS) * radius);
            int nextIdx = Math.min(i + 1, 90);
            float cosN = (float)(Math.cos(nextIdx * PI2_OVER_SEGMENTS) * radius);
            float sinN = (float)(-Math.sin(nextIdx * PI2_OVER_SEGMENTS) * radius);
            int color = getCircleGradientColor(i, 90, sw.red, sw.customColors);
            Vec3 top = new Vec3(sw.centerX + cosI, sw.ringY, sw.centerZ + sinI);
            Vec3 bottom = new Vec3(sw.centerX + cosI, sw.ringY - vertHeight, sw.centerZ + sinI);
            Render3DUtil.vertexLine(eventMatrix, buffer, top, bottom, ColorUtil.multAlpha(color, 0.6F * alpha), ColorUtil.multAlpha(color, 0.0F));
            Vec3 currentTop = new Vec3(sw.centerX + cosI, sw.ringY, sw.centerZ + sinI);
            Vec3 nextTop = new Vec3(sw.centerX + cosN, sw.ringY, sw.centerZ + sinN);
            Render3DUtil.drawLine(currentTop, nextTop, ColorUtil.multAlpha(color, alpha), 3.0F, true);
         }

         BufferRenderer.drawWithGlobalProgram(buffer.buildOrThrow());
      }
   }

   private static int getCircleGradientColor(int segmentIndex, int totalSegments, float red, int[] customColors) {
      if (customColors != null && customColors.length > 0) {
         float degreesPerColor = 360.0F / customColors.length;
         float currentDegree = segmentIndex * 360.0F / totalSegments;
         int colorIndex1 = (int)(currentDegree / degreesPerColor) % customColors.length;
         int colorIndex2 = (colorIndex1 + 1) % customColors.length;
         float factor = currentDegree % degreesPerColor / degreesPerColor;
         int color1 = customColors[colorIndex1];
         int color2 = customColors[colorIndex2];
         int interpolated = interpolateColor(color1, color2, factor);
         return ColorUtil.gradientToRed(interpolated, red);
      } else {
         return ColorUtil.gradientToRed(ColorUtil.fade(segmentIndex * 4), red);
      }
   }

   private static int interpolateColor(int c1, int c2, float factor) {
      int a1 = c1 >> 24 & 0xFF;
      int r1 = c1 >> 16 & 0xFF;
      int g1 = c1 >> 8 & 0xFF;
      int b1 = c1 & 0xFF;
      int a2 = c2 >> 24 & 0xFF;
      int r2 = c2 >> 16 & 0xFF;
      int g2 = c2 >> 8 & 0xFF;
      int b2 = c2 & 0xFF;
      return (int)(a1 + (a2 - a1) * factor) << 24 | (int)(r1 + (r2 - r1) * factor) << 16 | (int)(g1 + (g2 - g1) * factor) << 8 | (int)(b1 + (b2 - b1) * factor);
   }

   private static class ActiveShockwave {
      final long startTime;
      final double centerX;
      final double ringY;
      final double centerZ;
      final float startRadius;
      final float verticalHeight;
      final float red;
      final int[] customColors;
      final long lifetimeMs;
      final float extraSpeed;

      ActiveShockwave(
         long startTime,
         double centerX,
         double ringY,
         double centerZ,
         float startRadius,
         float verticalHeight,
         float red,
         int[] customColors,
         long lifetimeMs,
         float extraSpeed
      ) {
         this.startTime = startTime;
         this.centerX = centerX;
         this.ringY = ringY;
         this.centerZ = centerZ;
         this.startRadius = startRadius;
         this.verticalHeight = verticalHeight;
         this.red = red;
         this.customColors = customColors;
         this.lifetimeMs = lifetimeMs;
         this.extraSpeed = extraSpeed;
      }
   }
}
