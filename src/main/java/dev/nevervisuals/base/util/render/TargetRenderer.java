package dev.nevervisuals.base.util.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import java.awt.Color;
import java.util.Objects;
import lombok.Generated;
import net.minecraft.client.Camera;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4i;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.feature.module.ITargetRenderModule;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.render.compat.GLCompat;
import dev.nevervisuals.base.util.render.targetesp.TargetLightningRenderer;
import dev.nevervisuals.implement.features.modules.effects.render.ParticleBatchRenderer;

public final class TargetRenderer implements QuickImports {
   private static final Identifier SPARK_SQUARE = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/target_square.png");
   private static final Identifier SPARK_GHOST_GLOW = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/ghost_glow.png");
   private static final Identifier ICON_BLOOM = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/never_bloom.png");
   private static final PoseStack scratchGhostStack = new PoseStack();
   private static float espValue = 1.0F;
   private static float espSpeed = 1.0F;
   private static float prevEspValue;
   private static float circleStep;
   private static float prevCircleStep;
   private static boolean flipSpeed;
   private static long lastUpdateTick = -1L;
   private static Vec3 lastGhostEntityPos;
   private static double lastGhostInterpolate;
   private static float lastGhostHalfHeight;
   private static float lastGhostWidth;
   private static Vec3 lastCircleEntityPos;
   private static float lastCircleWidth;
   private static float lastCircleHeight;
   private static double lastCircleCircleStep;
   public static Color topLeft = null;
   public static Color topRight = null;
   public static Color bottomRight = null;
   public static Color bottomLeft = null;

   public static int getGradientColor(int index, float red, ITargetRenderModule module) {
      int[] customColors = module.getCustomColors();
      if (customColors != null && customColors.length > 0) {
         int colorIndex = index % customColors.length;
         return ColorUtil.gradientToRed(customColors[colorIndex], red);
      } else {
         return ColorUtil.gradientToRed(ColorUtil.fade(index * 4), red);
      }
   }

   private static int interpolateColor(int color1, int color2, float factor) {
      int a1 = color1 >> 24 & 0xFF;
      int r1 = color1 >> 16 & 0xFF;
      int g1 = color1 >> 8 & 0xFF;
      int b1 = color1 & 0xFF;
      int a2 = color2 >> 24 & 0xFF;
      int r2 = color2 >> 16 & 0xFF;
      int g2 = color2 >> 8 & 0xFF;
      int b2 = color2 & 0xFF;
      int a = (int)(a1 + (a2 - a1) * factor);
      int r = (int)(r1 + (r2 - r1) * factor);
      int g = (int)(g1 + (g2 - g1) * factor);
      int b = (int)(b1 + (b2 - b1) * factor);
      return a << 24 | r << 16 | g << 8 | b;
   }

   private static int getGhostGradientColor(float ghostPosition, float red, ITargetRenderModule module) {
      int[] customColors = module.getCustomColors();
      if (customColors != null && customColors.length > 0) {
         if (customColors.length == 1) {
            return ColorUtil.gradientToRed(customColors[0], red);
         }

         float normalizedPosition = Math.max(0.0F, Math.min(1.0F, ghostPosition));
         float totalSegments = customColors.length - 1;
         float scaledPosition = normalizedPosition * totalSegments;
         int segmentIndex = Math.min((int)Math.floor(scaledPosition), customColors.length - 2);
         float localPosition = scaledPosition - segmentIndex;
         int color1 = customColors[segmentIndex];
         int color2 = customColors[segmentIndex + 1];
         int interpolated = interpolateColor(color1, color2, localPosition);
         return ColorUtil.gradientToRed(interpolated, red);
      } else {
         float colorIndex = ghostPosition * 180.0F;
         return ColorUtil.gradientToRed(ColorUtil.fade((int)colorIndex), red);
      }
   }

   public static int getCircleGradientColor(int segmentIndex, int totalSegments, float red, ITargetRenderModule module) {
      int[] customColors = module.getCustomColors();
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

   public static void drawLegacy(LivingEntity target, float animation, float red, ITargetRenderModule module) {
      float size = (2.2F - animation) * module.getLegacySize();
      Camera camera = mc.gameRenderer.getMainCamera();
      Vec3 targetPos;
      if (module.isOptimalAim()) {
         Vec3 closestPoint = MathUtil.closestPointToEntity(target);
         targetPos = closestPoint.subtract(camera.position());
      } else {
         targetPos = MathUtil.interpolate(target).subtract(camera.position());
      }

      PoseStack matrix = new PoseStack();
      matrix.pushPose();
      matrix.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
      matrix.mulPose(Axis.YP.rotationDegrees(camera.yRot() + 180.0F));
      if (module.isOptimalAim()) {
         matrix.translate(targetPos.x, targetPos.y, targetPos.z);
      } else {
         matrix.translate(targetPos.x, targetPos.y + target.getBoundingBox().getYsize() / 2.0, targetPos.z);
      }

      matrix.mulPose(Axis.YP.rotationDegrees(-camera.yRot()));
      matrix.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
      if (!module.isStaticMode()) {
         matrix.mulPose(Axis.ZP.rotationDegrees(MathUtil.interpolate(prevEspValue, espValue)));
      } else {
         matrix.mulPose(Axis.ZP.rotationDegrees(-90.0F));
      }

      Pose entry = matrix.last().copy();
      Identifier tex = module.getLegacyTexture();
      Vector4i cols = new Vector4i(
         ColorUtil.multAlpha(getGradientColor(22, red, module), animation),
         ColorUtil.multAlpha(getGradientColor(0, red, module), animation),
         ColorUtil.multAlpha(getGradientColor(45, red, module), animation),
         ColorUtil.multAlpha(getGradientColor(67, red, module), animation)
      );
      boolean depth = !Objects.requireNonNull(mc.player).hasLineOfSight(target);
      String texPath = tex != null ? tex.getPath() : "";
      boolean needsAdditive = texPath.contains("capture")
         || texPath.contains("bo.")
         || texPath.contains("marker")
         || texPath.contains("vegas")
         || texPath.contains("amongus")
         || texPath.contains("jeka");
      if (needsAdditive) {
         Render3DUtil.drawTextureAdditive(entry, tex, -size / 2.0F, -size / 2.0F, size, size, cols, depth);
      } else {
         Render3DUtil.drawTexture(entry, tex, -size / 2.0F, -size / 2.0F, size, size, cols, depth);
      }
      matrix.popPose();
   }

   public static void drawSquare(LivingEntity target, float animation, float red, ITargetRenderModule module) {
      double t = System.nanoTime() / 1.0E9;
      float breathe = 1.0F + 0.04F * (float)Math.sin(t * 3.0);
      float baseSize = (target.getBbWidth() * 0.65F + target.getBbHeight() * 0.45F) * module.getLegacySize() * breathe * (1.0F + red * 0.18F);
      float size = baseSize * (0.4F + 0.6F * animation);
      Camera camera = mc.gameRenderer.getMainCamera();
      Vec3 targetPos = module.isOptimalAim()
         ? MathUtil.closestPointToEntity(target).subtract(camera.position())
         : MathUtil.interpolate(target).add(0.0, target.getBbHeight() * 0.55, 0.0).subtract(camera.position());

      PoseStack matrix = scratchGhostStack;
      matrix.setIdentity();
      matrix.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
      matrix.mulPose(Axis.YP.rotationDegrees(camera.yRot() + 180.0F));
      matrix.translate(targetPos.x, targetPos.y, targetPos.z);
      matrix.mulPose(Axis.YP.rotationDegrees(-camera.yRot()));
      matrix.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
      float spin = module.isStaticMode() ? 0.0F : (float)((t * 62.0) % 360.0) + red * 40.0F;
      matrix.mulPose(Axis.ZP.rotationDegrees(spin));

      int glowCol = ColorUtil.multAlpha(getGradientColor(0, red, module), (0.18F + 0.16F * red) * animation);
      ParticleBatchRenderer.queueGhost(matrix.last().pose(), SPARK_GHOST_GLOW, size * 0.95F, glowCol, "Plasma");

      Pose entry = matrix.last().copy();
      Render3DUtil.drawTexture(
         entry,
         SPARK_SQUARE,
         -size * 0.5F,
         -size * 0.5F,
         size,
         size,
         new Vector4i(
            ColorUtil.multAlpha(getGradientColor(0, red, module), animation),
            ColorUtil.multAlpha(getGradientColor(25, red, module), animation),
            ColorUtil.multAlpha(getGradientColor(0, red, module), animation),
            ColorUtil.multAlpha(getGradientColor(25, red, module), animation)
         ),
         !Objects.requireNonNull(mc.player).hasLineOfSight(target)
      );
   }

   public static void drawSouls(LivingEntity target, float animation, float red, ITargetRenderModule module) {
      TargetSoulsRenderer.render(target, animation, red, module);
   }

   public static void drawLightning(PoseStack matrix, LivingEntity target, float animation, float red, ITargetRenderModule module) {
      TargetLightningRenderer.draw(matrix, target, animation, red, module);
   }

   public static void drawCircle(PoseStack matrix, LivingEntity target, float animation, float red, ITargetRenderModule module) {
      String cStyle = module.getCircleStyle();
      if ("Arms".equals(cStyle)) {
         drawNeverCircleArms(target, animation, red, module);
         return;
      }

      double cs = MathUtil.interpolate(prevCircleStep, circleStep);
      Vec3 targetPos = MathUtil.interpolate(target);
      lastCircleEntityPos = targetPos;
      lastCircleWidth = target.getBbWidth();
      lastCircleHeight = target.getBbHeight();
      lastCircleCircleStep = cs;
      drawSingleWaveRing(matrix, targetPos, target.getBbWidth() * 0.88F, target.getBbHeight(), cs, animation, 1.0F, red, module);
      if ("Double".equals(cStyle)) {
         drawSingleWaveRing(matrix, targetPos, target.getBbWidth() * 0.96F, target.getBbHeight(), cs - 0.85, animation, 0.65F, red, module);
      }
   }

   private static void drawSingleWaveRing(
      PoseStack matrix, Vec3 targetPos, float w, float height, double cs, float animation, float strength, float red, ITargetRenderModule module
   ) {
      GLCompat.enableDepthTest();
      GLCompat.depthMask(false);
      GLCompat.enableBlend();
      GLCompat.disableCull();
      GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
      GLCompat.setShader(ShaderProgramKeys.POSITION_COLOR);
      double yAnim = MathUtil.absSinAnimation(cs) * height;
      double yAnim2 = MathUtil.absSinAnimation(cs - 0.45) * height;
      int size = 80;
      double pi2overSize = MathUtil.PI2 / size;

      BufferBuilder curtain = tessellator.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
      for (int i = 0; i <= size; i++) {
         int idx = Math.min(i, size);
         float cosI = (float)(Math.cos(idx * pi2overSize) * w);
         float sinI = (float)(-Math.sin(idx * pi2overSize) * w);
         int color = getCircleGradientColor(i, size, red, module);
         Render3DUtil.vertexLine(
            matrix,
            curtain,
            targetPos.add(cosI, yAnim, sinI),
            targetPos.add(cosI, yAnim2, sinI),
            ColorUtil.multAlpha(color, 0.42F * animation * strength),
            ColorUtil.multAlpha(color, 0.0F)
         );
      }
      BufferRenderer.drawWithGlobalProgram(curtain.buildOrThrow());

      GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
      BufferBuilder rim = tessellator.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
      for (int i = 0; i <= size; i++) {
         int idx = Math.min(i, size);
         float cosI = (float)(Math.cos(idx * pi2overSize) * w);
         float sinI = (float)(-Math.sin(idx * pi2overSize) * w);
         int color = getCircleGradientColor(i, size, red, module);
         int coreCol = ColorUtil.multAlpha(ColorUtil.overCol(color, 0xFFFFFFFF, 0.55F), 0.92F * animation * strength);
         Render3DUtil.vertexLine(
            matrix,
            rim,
            targetPos.add(cosI, yAnim + 0.018, sinI),
            targetPos.add(cosI, yAnim - 0.018, sinI),
            coreCol,
            coreCol
         );
      }
      BufferRenderer.drawWithGlobalProgram(rim.buildOrThrow());

      GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
      GLCompat.enableCull();
      GLCompat.depthMask(true);
      GLCompat.disableDepthTest();
   }

   private static void drawNeverCircleArms(LivingEntity target, float animation, float red, ITargetRenderModule module) {
      Camera camera = mc.gameRenderer.getMainCamera();
      Vec3 entityPos = MathUtil.interpolate(target);
      Vec3 rel = entityPos.subtract(camera.position());
      double t = System.currentTimeMillis() / 1000.0;
      double cycle = (t * 0.65) % 1.0;
      double progress = 0.5 + 0.5 * Math.cos(cycle * Math.PI * 2.0);
      double movingY = rel.y + target.getBbHeight() * progress;
      double r = target.getBbWidth() * 0.72 + 0.25;
      float hurtBoost = target.hurtTime > 0 ? target.hurtTime * 0.35F : 0.0F;
      double baseAngle = t * 2.6 + hurtBoost;

      for (int arm = 0; arm < 4; arm++) {
         double armOffset = arm * Math.PI * 0.5;
         for (int p = 0; p < 14; p++) {
            float u = p / 13.0F;
            double a = baseAngle + armOffset - p * 0.085;
            double x = rel.x + Math.cos(a) * r;
            double z = rel.z + Math.sin(a) * r;
            scratchGhostStack.setIdentity();
            scratchGhostStack.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
            scratchGhostStack.mulPose(Axis.YP.rotationDegrees(camera.yRot() + 180.0F));
            scratchGhostStack.translate(x, movingY, z);
            scratchGhostStack.mulPose(Axis.YP.rotationDegrees(-camera.yRot()));
            scratchGhostStack.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
            float tail = (float)Math.pow(1.0F - u, 1.3);
            int col = ColorUtil.multAlpha(getCircleGradientColor(arm * 16 + p, 64, red, module), tail * animation);
            ParticleBatchRenderer.queueGhost(scratchGhostStack.last().pose(), ICON_BLOOM, (0.28F - 0.16F * u) * animation, col, "Plasma");
         }
      }
      ParticleBatchRenderer.renderBatches();
   }

   public static void drawGhosts(
      LivingEntity target,
      float animation,
      float red,
      float speed,
      float length,
      float radiusModifier,
      float headSize,
      float tailSize,
      float subdivisions,
      ITargetRenderModule module
   ) {
      drawGhosts(target, animation, red, speed, length, radiusModifier, headSize, tailSize, subdivisions, module, true);
   }

   public static void drawGhosts(
      LivingEntity target,
      float animation,
      float red,
      float speed,
      float length,
      float radiusModifier,
      float headSize,
      float tailSize,
      float subdivisions,
      ITargetRenderModule module,
      boolean rememberForExplosion
   ) {
      Camera camera = mc.gameRenderer.getMainCamera();
      Vec3 entityPos = MathUtil.interpolate(target);
      Vec3 vec = entityPos.subtract(camera.position());
      double interpolate = MathUtil.interpolate(mc.player.tickCount - 1, mc.player.tickCount);
      float halfHeight = target.getBbHeight() / 2.0F + 0.1F;
      float width = target.getBbWidth();
      if (rememberForExplosion) {
         lastGhostEntityPos = entityPos;
         lastGhostInterpolate = interpolate;
         lastGhostHalfHeight = halfHeight;
         lastGhostWidth = width;
      }
      boolean isSpiral = module.getGhostsTrajectory().isSelected("Spiral");
      boolean isDefault = module.getGhostsTrajectory().isSelected("Standard");
      boolean isNever2 = module.getGhostsTrajectory().isSelected("Never 2");
      int ghostsCount = (int)module.getGhostsCount().getValue();
      int baseGhostLength = Math.round(10.0F * length);
      int subdivisionsInt = Math.round(subdivisions);
      double phaseShiftStep = Math.toRadians(360.0 / ghostsCount);

      for (int j = 0; j < ghostsCount; j++) {
         double phaseShift = phaseShiftStep * j;
         double cosX = 0.0;
         double sinX = 0.0;
         double cosY = 0.0;
         double sinY = 0.0;
         double cosZ = 0.0;
         double sinZ = 0.0;
         if (!isSpiral && !isDefault && !isNever2) {
            double angleX = phaseShiftStep * j + interpolate * 0.02;
            double angleY = phaseShiftStep * j * 1.618 + interpolate * 0.024;
            double angleZ = phaseShiftStep * j * 2.618 + interpolate * 0.016;
            cosX = Math.cos(angleX);
            sinX = Math.sin(angleX);
            cosY = Math.cos(angleY);
            sinY = Math.sin(angleY);
            cosZ = Math.cos(angleZ);
            sinZ = Math.sin(angleZ);
         }

         for (int i = 0; i < baseGhostLength; i++) {
            for (int sub = 0; sub < subdivisionsInt; sub++) {
               float t = (float)sub / subdivisionsInt;
               float currentStep = i + t;
               float ghostPosition = 1.0F - currentStep / baseGhostLength;
               double radians;
               double sinQuad;
               if (isNever2) {
                  radians = 0.0;
                  sinQuad = 0.0;
               } else if (isSpiral) {
                  radians = ((currentStep / 2.0F + interpolate * speed) * baseGhostLength + Math.toDegrees(phaseShift)) * Math.PI / 180.0;
                  sinQuad = Math.sin((interpolate * 2.5 * speed + currentStep * (j + halfHeight)) * 2.0 * Math.PI / 180.0) / 2.0;
               } else if (isDefault) {
                  int ghostIndexOnOrbit = j / 3;
                  int ghostsPerOrbit = (ghostsCount + 2) / 3;
                  double orbitPhaseShift = ghostIndexOnOrbit * Math.PI * 2.0 / ghostsPerOrbit;
                  radians = (interpolate * speed + currentStep * 0.5) * 0.3 + orbitPhaseShift;
                  sinQuad = 0.0;
               } else {
                  double baseAngle = (interpolate * speed + currentStep * 0.5) * 0.15;
                  radians = baseAngle + phaseShift;
                  sinQuad = 0.0;
               }

               PoseStack matrices = scratchGhostStack;
               matrices.setIdentity();
               matrices.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
               matrices.mulPose(Axis.YP.rotationDegrees(camera.yRot() + 180.0F));
               if (isNever2) {
                  int spiral = (j % 3) * 3;
                  double spiralPhase = spiral * spiral;
                  double anim = (interpolate * speed * 0.25) + currentStep * 0.12;
                  double rad = 0.72 * width * radiusModifier;
                  double mx = rad * Math.sin(anim + spiralPhase);
                  double my = 0.45 + 0.28 * Math.sin(anim * 1.4 + currentStep * 0.2) + 0.14 * spiral;
                  double mz = rad * Math.cos(anim - spiralPhase);
                  matrices.translate(vec.x + mx, vec.y + my, vec.z + mz);
               } else if (isSpiral) {
                  matrices.translate(
                     vec.x + Math.cos(radians) * width * radiusModifier, vec.y + halfHeight + sinQuad, vec.z + Math.sin(radians) * width * radiusModifier
                  );
               } else if (isDefault) {
                  double radius = width * radiusModifier * 0.7;
                  double s = Math.sin(radians) * radius;
                  double c = Math.cos(radians) * radius;
                  double offsetX = 0.0;
                  double offsetY = 0.0;
                  double offsetZ = 0.0;
                  switch (j % 3) {
                     case 0:
                        offsetX = s;
                        offsetY = c;
                        offsetZ = -c;
                        break;
                     case 1:
                        offsetX = -s;
                        offsetY = s;
                        offsetZ = -c;
                        break;
                     case 2:
                        offsetX = s;
                        offsetY = -c;
                        offsetZ = -c;
                  }

                  matrices.translate(vec.x + offsetX, vec.y + halfHeight + offsetY, vec.z + offsetZ);
               } else {
                  double orbitRadius = width * radiusModifier;
                  double orbitAngle = radians * 2.0 + j * 1.0;
                  double baseX = Math.cos(orbitAngle) * orbitRadius;
                  double baseY = Math.sin(orbitAngle) * orbitRadius;
                  double baseZ = 0.0;
                  double tempY = baseY * cosX - baseZ * sinX;
                  double tempZ = baseY * sinX + baseZ * cosX;
                  baseY = tempY;
                  baseZ = tempZ;
                  double tempX = baseX * cosY + baseZ * sinY;
                  tempZ = -baseX * sinY + baseZ * cosY;
                  baseX = tempX;
                  tempX = baseX * cosZ - baseY * sinZ;
                  tempY = baseX * sinZ + baseY * cosZ;
                  double orbitX = tempX;
                  double orbitY = tempY;
                  double orbitZ = tempZ;
                  matrices.translate(vec.x + orbitX, vec.y + halfHeight + orbitY, vec.z + orbitZ);
               }

               matrices.mulPose(Axis.YP.rotationDegrees(-camera.yRot()));
               matrices.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
               float trailGradient = currentStep / baseGhostLength;
               int color = ColorUtil.multAlpha(getGhostGradientColor(ghostPosition, red, module), trailGradient * animation);
               float baseScale = headSize + (tailSize - headSize) * ghostPosition;
               float scale = baseScale * animation;
               ParticleBatchRenderer.queueGhost(matrices.last().pose(), module.getGhostTexture(), scale, color, module.getGhostsBlend().getSelected());
            }
         }
      }
   }

   public static void updateAnimations(float speedModifier) {
      long currentTick = mc.level != null ? mc.level.getGameTime() : 0L;
      if (lastUpdateTick != currentTick) {
         lastUpdateTick = currentTick;
         prevEspValue = espValue;
         espValue = espValue + espSpeed * speedModifier;
         if (espSpeed > 25.0F) {
            flipSpeed = true;
         }

         if (espSpeed < -25.0F) {
            flipSpeed = false;
         }

         espSpeed = flipSpeed ? espSpeed - 0.5F * speedModifier : espSpeed + 0.5F * speedModifier;
         prevCircleStep = circleStep;
         circleStep += 0.15F * speedModifier;
      }
   }

   public static float getInterpolatedCircleStep() {
      return MathUtil.interpolate(prevCircleStep, circleStep);
   }

   public static Vec3 getLastGhostEntityPos() {
      return lastGhostEntityPos;
   }

   public static double getLastGhostInterpolate() {
      return lastGhostInterpolate;
   }

   public static float getLastGhostHalfHeight() {
      return lastGhostHalfHeight;
   }

   public static float getLastGhostWidth() {
      return lastGhostWidth;
   }

   public static boolean hasLastGhostRenderPos() {
      return lastGhostEntityPos != null;
   }

   public static Vec3 getLastCircleEntityPos() {
      return lastCircleEntityPos;
   }

   public static float getLastCircleWidth() {
      return lastCircleWidth;
   }

   public static float getLastCircleHeight() {
      return lastCircleHeight;
   }

   public static double getLastCircleCircleStep() {
      return lastCircleCircleStep;
   }

   public static boolean hasLastCircleRenderPos() {
      return lastCircleEntityPos != null;
   }

   public static void drawCrystals(WorldRenderEvent event, LivingEntity target, float animation, float red, ITargetRenderModule module) {
      TargetESPCrystals.instance
         .onRenderWorldEvent(
            event,
            target,
            module.getCrystalsDistance(),
            module.getCrystalsSize(),
            module.isCrystalsGlow(),
            module.getCrystalsGlowSize(),
            module.isCrystalsHorizontal(),
            animation,
            red,
            module.getCustomColors()
         );
   }

   @Generated
   private TargetRenderer() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
