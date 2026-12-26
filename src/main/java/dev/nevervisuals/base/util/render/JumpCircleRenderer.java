package dev.nevervisuals.base.util.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.math.Axis;
import java.awt.Color;
import lombok.Generated;
import net.minecraft.client.Camera;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4i;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.animation.ThreeStageAnimation;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.StopWatch;
import dev.nevervisuals.implement.features.modules.effects.JumpCircles;

public final class JumpCircleRenderer implements QuickImports {
   private static final Identifier BLOOM_TEX = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/bloom.png");
   private static final PoseStack SCRATCH_MATRIX = new PoseStack();

   public static void renderCircle(Vec3 pos, StopWatch timer, float rotationAngle, JumpCircles module, ThreeStageAnimation animation) {
      if (animation != null) {
         double elapsedSeconds = timer.elapsedTime() / 1000.0;
         if (!animation.isFinished(elapsedSeconds)) {
            ThreeStageAnimation.AnimationStage stage = animation.getStage(elapsedSeconds);
            double animationValue = animation.getValue(elapsedSeconds);
            boolean isOverlapping = animation.getExistDuration() < 0.0;
            double overlapStart = animation.getAppearDuration() + animation.getExistDuration();
            boolean inOverlapZone = isOverlapping && elapsedSeconds > overlapStart && elapsedSeconds <= animation.getAppearDuration();
            float alpha;
            float scale;
            if (inOverlapZone) {
               alpha = calculateOverlappingAlpha(animationValue, elapsedSeconds, animation, module);
               scale = calculateOverlappingScale(animationValue, elapsedSeconds, animation, module);
            } else {
               alpha = calculateAlpha(animationValue, stage, module);
               scale = calculateScale(animationValue, stage, module);
            }

            Vector4i colors = getCircleColors(alpha, module);
            PoseStack matrix = SCRATCH_MATRIX;
            matrix.setIdentity();
            matrix.pushPose();
            Camera cam = mc.gameRenderer.getMainCamera();
            if (cam == null) {
               return;
            }
            Vec3 targetPos = pos.subtract(cam.position());
            matrix.mulPose(Axis.XP.rotationDegrees(cam.xRot()));
            matrix.mulPose(Axis.YP.rotationDegrees(cam.yRot() + 180.0F));
            matrix.translate(targetPos.x, targetPos.y + 0.01, targetPos.z);
            matrix.mulPose(Axis.XP.rotationDegrees(90.0F));
            String style = module.getCircleStyleName();
            float size = 2.0F * scale;
            if (module.bloomGlow.isValue()) {
               Vector4i glowCols = new Vector4i(
                  ColorUtil.multAlpha(colors.x, 0.34F),
                  ColorUtil.multAlpha(colors.y, 0.34F),
                  ColorUtil.multAlpha(colors.z, 0.34F),
                  ColorUtil.multAlpha(colors.w, 0.34F)
               );
               Render3DUtil.drawTextureAdditive(matrix.last().copy(), BLOOM_TEX, -size * 0.65F, -size * 0.65F, size * 1.3F, size * 1.3F, glowCols, true);
            }

            if ("Spectrum".equals(style)) {
               drawProceduralSpectrumRing(matrix, size * 0.5F, rotationAngle, alpha);
            } else {
               boolean useAdditive = !"Never".equals(style);
               matrix.pushPose();
               matrix.mulPose(Axis.ZP.rotationDegrees(rotationAngle));
               if (useAdditive) {
                  Render3DUtil.drawTextureAdditive(matrix.last().copy(), module.getCircleTexture(), -size / 2.0F, -size / 2.0F, size, size, colors, true);
               } else {
                  Render3DUtil.drawTexture(matrix.last().copy(), module.getCircleTexture(), -size / 2.0F, -size / 2.0F, size, size, colors, true);
               }
               matrix.popPose();

               if ("Magic".equals(style)) {
                  matrix.pushPose();
                  matrix.mulPose(Axis.ZP.rotationDegrees(-rotationAngle * 1.5F));
                  float innerSz = size * 0.56F;
                  Render3DUtil.drawTextureAdditive(matrix.last().copy(), module.getCircleTexture(), -innerSz / 2.0F, -innerSz / 2.0F, innerSz, innerSz, colors, true);
                  matrix.popPose();
               } else if ("Ring".equals(style) || "Wave".equals(style)) {
                  drawProceduralAccentRing(matrix, size * 0.48F, alpha, colors.x, "Wave".equals(style));
               }
            }
            matrix.popPose();
         }
      }
   }

   private static void drawProceduralSpectrumRing(PoseStack matrix, float outerRadius, float rotationAngle, float alpha) {
      int segs = 64;
      float innerR = Math.max(0.05F, outerRadius * 0.68F);
      float midR = (innerR + outerRadius) * 0.5F;
      float rotRad = (float)Math.toRadians(rotationAngle);
      double timeShift = (System.currentTimeMillis() % 4000L) / 4000.0;
      Pose pose = matrix.last().copy();

      for (int i = 0; i < segs; i++) {
         double a0 = rotRad + (i / (double)segs) * Math.PI * 2.0;
         double a1 = rotRad + ((i + 1) / (double)segs) * Math.PI * 2.0;
         float hue = (float)(((i / (double)segs) + timeShift) % 1.0);
         int rgb = Color.HSBtoRGB(hue, 0.85F, 1.0F) & 0x00FFFFFF;
         int colSoft = ColorUtil.multAlpha(0xFF000000 | rgb, alpha * 0.55F);
         int colBright = ColorUtil.multAlpha(0xFF000000 | rgb, alpha * 0.95F);
         int colCore = ColorUtil.multAlpha(0xFFFFFFFF, alpha * 0.72F);

         Vec3 i0 = new Vec3(Math.cos(a0) * innerR, Math.sin(a0) * innerR, 0.0);
         Vec3 o0 = new Vec3(Math.cos(a0) * outerRadius, Math.sin(a0) * outerRadius, 0.0);
         Vec3 o1 = new Vec3(Math.cos(a1) * outerRadius, Math.sin(a1) * outerRadius, 0.0);
         Vec3 i1 = new Vec3(Math.cos(a1) * innerR, Math.sin(a1) * innerR, 0.0);
         Render3DUtil.drawQuad(pose, i0, o0, o1, i1, colSoft, true);

         Vec3 m0 = new Vec3(Math.cos(a0) * midR, Math.sin(a0) * midR, 0.002);
         Vec3 m1 = new Vec3(Math.cos(a1) * midR, Math.sin(a1) * midR, 0.002);
         Render3DUtil.drawLine(pose, m0, m1, colBright, colBright, 3.0F, true);
         Render3DUtil.drawLine(pose, m0, m1, colCore, colCore, 1.1F, true);
      }
   }

   private static void drawProceduralAccentRing(PoseStack matrix, float radius, float alpha, int baseColor, boolean doubleRipple) {
      int segs = 48;
      Pose pose = matrix.last().copy();
      int ringCol = ColorUtil.multAlpha(baseColor, alpha * 0.75F);
      for (int i = 0; i < segs; i++) {
         double a0 = (i / (double)segs) * Math.PI * 2.0;
         double a1 = ((i + 1) / (double)segs) * Math.PI * 2.0;
         Vec3 p0 = new Vec3(Math.cos(a0) * radius, Math.sin(a0) * radius, 0.002);
         Vec3 p1 = new Vec3(Math.cos(a1) * radius, Math.sin(a1) * radius, 0.002);
         Render3DUtil.drawLine(pose, p0, p1, ringCol, ringCol, 2.2F, true);
         if (doubleRipple) {
            float r2 = radius * 0.72F;
            Vec3 q0 = new Vec3(Math.cos(a0) * r2, Math.sin(a0) * r2, 0.002);
            Vec3 q1 = new Vec3(Math.cos(a1) * r2, Math.sin(a1) * r2, 0.002);
            Render3DUtil.drawLine(pose, q0, q1, ColorUtil.multAlpha(baseColor, alpha * 0.45F), ringCol, 1.5F, true);
         }
      }
   }

   private static Vector4i getCircleColors(float alpha, JumpCircles module) {
      if (module.getColorMode().isSelected("Custom")) {
         int[] colors = module.getCustomColors();
         if (colors != null && colors.length > 0) {
            String animType = module.colorAnimation.getSelected();
            if ("Wave".equals(animType)) {
               int color = getWaveColor(colors, alpha);
               return new Vector4i(color, color, color, color);
            }

            if ("Vertexes".equals(animType)) {
               return getVertexColors(colors, alpha);
            }
         }
      }

      int playerColor = ColorUtil.multAlpha(ColorUtil.getClientColor(), alpha);
      return new Vector4i(playerColor, playerColor, playerColor, playerColor);
   }

   private static int getWaveColor(int[] colors, float alpha) {
      if (colors.length == 1) {
         return ColorUtil.multAlpha(colors[0], alpha);
      } else if (colors.length == 2) {
         int angle = (int)(System.currentTimeMillis() / 8L % 360L);
         angle = angle >= 180 ? 360 - angle : angle;
         return ColorUtil.multAlpha(ColorUtil.overCol(colors[0], colors[1], angle / 180.0F), alpha);
      } else {
         float timeProgress = (float)(System.currentTimeMillis() / 10L % (colors.length * 360L)) / 360.0F;
         int index1 = (int)Math.floor(timeProgress) % colors.length;
         int index2 = (index1 + 1) % colors.length;
         float lerp = timeProgress - (int)Math.floor(timeProgress);
         return ColorUtil.multAlpha(ColorUtil.overCol(colors[index1], colors[index2], lerp), alpha);
      }
   }

   private static Vector4i getVertexColors(int[] colors, float alpha) {
      if (colors.length == 1) {
         int color = ColorUtil.multAlpha(colors[0], alpha);
         return new Vector4i(color, color, color, color);
      } else {
         int color1 = getVertexGradientColor(0, colors, alpha);
         int color2 = getVertexGradientColor(90, colors, alpha);
         int color3 = getVertexGradientColor(180, colors, alpha);
         int color4 = getVertexGradientColor(270, colors, alpha);
         return new Vector4i(color1, color2, color3, color4);
      }
   }

   private static int getVertexGradientColor(int angleOffset, int[] colors, float alpha) {
      if (colors.length == 1) {
         return ColorUtil.multAlpha(colors[0], alpha);
      } else {
         int angle = (int)((System.currentTimeMillis() / 8L + angleOffset) % 360L);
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

   private static float calculateAlpha(double animationValue, ThreeStageAnimation.AnimationStage stage, JumpCircles module) {
      String animType;
      if (stage == ThreeStageAnimation.AnimationStage.APPEAR) {
         animType = module.appearAnimationType.getSelected();
      } else {
         if (stage != ThreeStageAnimation.AnimationStage.DISAPPEAR) {
            return 1.0F;
         }

         animType = module.disappearAnimationType.getSelected();
      }

      return "Scale".equals(animType) ? 1.0F : (float)Math.max(0.0, Math.min(1.0, animationValue));
   }

   private static float calculateScale(double animationValue, ThreeStageAnimation.AnimationStage stage, JumpCircles module) {
      String animType;
      if (stage == ThreeStageAnimation.AnimationStage.APPEAR) {
         animType = module.appearAnimationType.getSelected();
      } else {
         if (stage != ThreeStageAnimation.AnimationStage.DISAPPEAR) {
            return module.circleScale.getValue();
         }

         animType = module.disappearAnimationType.getSelected();
      }

      if ("Fade".equals(animType)) {
         return module.circleScale.getValue();
      }

      float scaleFactor = (float)Math.max(0.0, Math.min(1.0, animationValue));
      return module.circleScale.getValue() * scaleFactor;
   }

   private static float calculateOverlappingAlpha(double animationValue, double elapsedSeconds, ThreeStageAnimation animation, JumpCircles module) {
      String appearType = module.appearAnimationType.getSelected();
      String disappearType = module.disappearAnimationType.getSelected();
      double overlapStart = animation.getAppearDuration() + animation.getExistDuration();
      double appearProgress = elapsedSeconds / animation.getAppearDuration();
      double disappearProgress = (elapsedSeconds - overlapStart) / animation.getDisappearDuration();
      boolean bothUseFade = !"Scale".equals(appearType) && !"Scale".equals(disappearType);
      if (bothUseFade) {
         return (float)Math.max(0.0, Math.min(1.0, appearProgress));
      }

      float appearAlpha = 1.0F;
      float disappearAlpha = 1.0F;
      if (!"Scale".equals(appearType)) {
         appearAlpha = (float)Math.max(0.0, Math.min(1.0, appearProgress));
      }

      if (!"Scale".equals(disappearType)) {
         disappearAlpha = (float)Math.max(0.0, Math.min(1.0, 1.0 - disappearProgress));
      }

      return Math.min(appearAlpha, disappearAlpha);
   }

   private static float calculateOverlappingScale(double animationValue, double elapsedSeconds, ThreeStageAnimation animation, JumpCircles module) {
      String appearType = module.appearAnimationType.getSelected();
      String disappearType = module.disappearAnimationType.getSelected();
      double overlapStart = animation.getAppearDuration() + animation.getExistDuration();
      double appearProgress = elapsedSeconds / animation.getAppearDuration();
      double disappearProgress = (elapsedSeconds - overlapStart) / animation.getDisappearDuration();
      boolean bothUseScale = !"Fade".equals(appearType) && !"Fade".equals(disappearType);
      if (bothUseScale) {
         float scaleFactor = (float)Math.max(0.0, Math.min(1.0, appearProgress));
         return module.circleScale.getValue() * scaleFactor;
      }

      float appearScale = module.circleScale.getValue();
      float disappearScale = module.circleScale.getValue();
      if (!"Fade".equals(appearType)) {
         float scaleFactor = (float)Math.max(0.0, Math.min(1.0, appearProgress));
         appearScale = module.circleScale.getValue() * scaleFactor;
      }

      if (!"Fade".equals(disappearType)) {
         float scaleFactor = (float)Math.max(0.0, Math.min(1.0, 1.0 - disappearProgress));
         disappearScale = module.circleScale.getValue() * scaleFactor;
      }

      return Math.min(appearScale, disappearScale);
   }

   @Generated
   private JumpCircleRenderer() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
