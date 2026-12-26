package dev.nevervisuals.base.util.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.math.Axis;
import lombok.Generated;
import net.minecraft.client.Camera;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4i;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.animation.ThreeStageAnimation;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.StopWatch;
import dev.nevervisuals.implement.features.modules.effects.HitBubbles;

public final class HitBubblesRenderer implements QuickImports {
   private static final Identifier BLOOM_TEX = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/bloom.png");
   private static final Identifier FLARE_TEX = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/flare.png");
   private static final PoseStack SCRATCH_MATRIX = new PoseStack();
   private static final Vector4i SCRATCH_COLORS = new Vector4i();

   public static void renderBubble(Vec3 pos, float yaw, float pitch, StopWatch timer, float rotationAngle, HitBubbles module, ThreeStageAnimation animation) {
      if (animation != null) {
         double elapsedSeconds = timer.elapsedTime() / 1000.0;
         if (!animation.isFinished(elapsedSeconds)) {
            double animationValue = animation.getValue(elapsedSeconds);
            float alpha = calculateAlpha(animationValue, module);
            float scale = calculateScale(animationValue, module);
            Vector4i colors = getBubbleColors(alpha, module);
            Vector4i glowColors = new Vector4i(
               ColorUtil.multAlpha(colors.x, 0.35F),
               ColorUtil.multAlpha(colors.y, 0.35F),
               ColorUtil.multAlpha(colors.z, 0.35F),
               ColorUtil.multAlpha(colors.w, 0.35F)
            );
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
            matrix.translate(targetPos.x, targetPos.y, targetPos.z);
            matrix.mulPose(Axis.YP.rotationDegrees(yaw));
            matrix.mulPose(Axis.XP.rotationDegrees(pitch));

            String style = module.getBubbleStyleName();
            float size = 2.0F * scale;
            boolean additiveMain = !"Never".equals(style);

            if ("Slash".equals(style)) {
               matrix.pushPose();
               matrix.mulPose(Axis.ZP.rotationDegrees(rotationAngle * 0.2F + 32.0F));
               Render3DUtil.drawTextureAdditive(matrix.last().copy(), module.getBubbleTexture(), -size * 0.55F, -size * 0.55F, size * 1.1F, size * 1.1F, colors, true);
               matrix.popPose();
               matrix.pushPose();
               matrix.mulPose(Axis.ZP.rotationDegrees(rotationAngle * 0.2F - 38.0F));
               Render3DUtil.drawTextureAdditive(matrix.last().copy(), module.getBubbleTexture(), -size * 0.45F, -size * 0.45F, size * 0.9F, size * 0.9F, colors, true);
               matrix.popPose();
               Render3DUtil.drawTextureAdditive(matrix.last().copy(), BLOOM_TEX, -size * 0.65F, -size * 0.65F, size * 1.3F, size * 1.3F, glowColors, true);
            } else {
               matrix.pushPose();
               matrix.mulPose(Axis.ZP.rotationDegrees(rotationAngle));
               Render3DUtil.drawTextureAdditive(matrix.last().copy(), BLOOM_TEX, -size * 0.62F, -size * 0.62F, size * 1.24F, size * 1.24F, glowColors, true);
               if (additiveMain) {
                  Render3DUtil.drawTextureAdditive(matrix.last().copy(), module.getBubbleTexture(), -size / 2.0F, -size / 2.0F, size, size, colors, true);
               } else {
                  Render3DUtil.drawTexture(matrix.last().copy(), module.getBubbleTexture(), -size / 2.0F, -size / 2.0F, size, size, colors, true);
               }
               matrix.popPose();
               if ("Impact".equals(style)) {
                  matrix.pushPose();
                  matrix.mulPose(Axis.ZP.rotationDegrees(-rotationAngle * 1.5F));
                  float flareSz = size * 0.52F;
                  Render3DUtil.drawTextureAdditive(matrix.last().copy(), FLARE_TEX, -flareSz * 0.5F, -flareSz * 0.5F, flareSz, flareSz, colors, true);
                  matrix.popPose();
               } else if ("Magic".equals(style)) {
                  matrix.pushPose();
                  matrix.mulPose(Axis.ZP.rotationDegrees(-rotationAngle * 1.4F));
                  float innerSz = size * 0.56F;
                  Render3DUtil.drawTextureAdditive(matrix.last().copy(), module.getBubbleTexture(), -innerSz * 0.5F, -innerSz * 0.5F, innerSz, innerSz, colors, true);
                  matrix.popPose();
               }
            }
            matrix.popPose();
         }
      }
   }

   private static Vector4i getBubbleColors(float alpha, HitBubbles module) {
      if (module.getColorMode().isSelected("Custom")) {
         int[] colors = module.getCustomColors();
         if (colors != null && colors.length > 0) {
            String animType = module.colorAnimation.getSelected();
            if ("Wave".equals(animType)) {
               int color = getWaveColor(colors, alpha);
               return SCRATCH_COLORS.set(color, color, color, color);
            }

            if ("Vertexes".equals(animType)) {
               return getVertexColors(colors, alpha);
            }
         }
      }

      int playerColor = ColorUtil.multAlpha(ColorUtil.getClientColor(), alpha);
      return SCRATCH_COLORS.set(playerColor, playerColor, playerColor, playerColor);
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
         return SCRATCH_COLORS.set(color, color, color, color);
      } else {
         int color1 = getVertexGradientColor(0, colors, alpha);
         int color2 = getVertexGradientColor(90, colors, alpha);
         int color3 = getVertexGradientColor(180, colors, alpha);
         int color4 = getVertexGradientColor(270, colors, alpha);
         return SCRATCH_COLORS.set(color1, color2, color3, color4);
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

   private static float calculateAlpha(double animationValue, HitBubbles module) {
      String animType = module.animationType.getSelected();
      return "Scale".equals(animType) ? 1.0F : (float)Math.max(0.0, Math.min(1.0, animationValue));
   }

   private static float calculateScale(double animationValue, HitBubbles module) {
      String animType = module.animationType.getSelected();
      if ("Fade".equals(animType)) {
         return module.scale.getValue();
      }

      float scaleFactor = (float)Math.max(0.0, Math.min(1.0, animationValue));
      return module.scale.getValue() * scaleFactor;
   }

   @Generated
   private HitBubblesRenderer() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
