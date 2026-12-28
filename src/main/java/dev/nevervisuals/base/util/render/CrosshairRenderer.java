package dev.nevervisuals.base.util.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import lombok.Generated;
import net.minecraft.world.phys.EntityHitResult;
import org.joml.Matrix4f;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.animation.Interpolation;
import dev.nevervisuals.base.util.animation.Interpolations;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.render.compat.LegacyRenderLayers;
import dev.nevervisuals.implement.features.modules.visuals.CrossHair;

public final class CrosshairRenderer implements QuickImports {
   private static final PoseStack IDENTITY_STACK = new PoseStack();
   private static final Matrix4f IDENTITY_MATRIX = IDENTITY_STACK.last().pose();
   private static float colorAnimation = 0.0F;
   private static float hitAnimation = 0.0F;
   private static float lastAttackProgress = 1.0F;
   private static long lastBlobUpdateTime = System.currentTimeMillis();
   private static long lastCacheRefresh = 0L;
   private static final long CACHE_INTERVAL_MS = 50L;
   private static String cachedStyle = "Cross";
   private static boolean cachedDynamic = false;
   private static int cachedAttackIndent = 10;
   private static float cachedCrossWidth = 4.0F;
   private static float cachedCrossHeight = 1.0F;
   private static int cachedIndent = 0;
   private static boolean cachedInvertColor = false;
   private static float cachedColorAnimSpeed = 2.0F;
   private static float cachedBlobSize = 6.0F;
   private static float cachedBlobThickness = 2.0F;
   private static float cachedAttackSizeMul = 0.9F;
   private static float cachedEntityWidthMul = 0.7F;
   private static float cachedEntityHeightMul = 0.2F;
   private static float cachedHitStretchMul = 0.0F;
   private static float cachedOutlineThickness = 3.5F;
   private static float cachedFillMaxAlpha = 0.5F;
   private static boolean cachedEnableFill = true;
   private static float cachedHitAnimSpeed = 5.0F;
   private static Interpolation cachedInterpolation = Interpolations.getByName("Ease Out");
   private static float cachedRingSize = 18.0F;
   private static float cachedRingThickness = 0.3F;
   private static float cachedRingRoundness = 0.15F;
   private static boolean cachedDynInvert = true;
   private static float cachedDynSpeed = 3.0F;
   private static float cachedDynRange = 15.0F;
   private static float cachedDynBackSpeed = 5.0F;
   private static boolean cachedCustomColorMode = false;
   private static int[] cachedCustomColors = null;
   private static String cachedColorAnimType = "Wave";
   private static int cachedTargetColor = ColorUtil.RED;
   private static boolean cachedTMode = false;
   private static boolean cachedCenterDot = true;
   private static boolean cachedCrossOutline = true;
   private static boolean cachedCooldownIndicator = true;
   private static float dynamicSpreadAnim = 0.0F;
   private static float styleCooldownAnim = 0.0F;
   private static long lastCrosshairNanos = 0L;

   private static void refreshCache(CrossHair module) {
      long now = System.currentTimeMillis();
      if (now - lastCacheRefresh >= 50L) {
         lastCacheRefresh = now;
         cachedStyle = module.getStyleSetting().getSelected();
         cachedDynamic = module.getDynamicSetting().isValue();
         cachedAttackIndent = module.getAttackSetting().getInt();
         cachedCrossWidth = module.getSize1Setting().getValue();
         cachedCrossHeight = module.getSize2Setting().getValue();
         cachedIndent = module.getIndentSetting().getInt();
         cachedInvertColor = module.getInvertColorSetting().isValue();
         cachedColorAnimSpeed = module.getColorAnimationSpeedSetting().getValue();
         cachedBlobSize = module.getBlobSizeSetting().getValue();
         cachedBlobThickness = module.getBlobThicknessSetting().getValue();
         cachedAttackSizeMul = module.getAttackSizeMultiplierSetting().getValue();
         cachedEntityWidthMul = module.getEntityWidthMultiplierSetting().getValue();
         cachedEntityHeightMul = module.getEntityHeightMultiplierSetting().getValue();
         cachedHitStretchMul = module.getHitStretchMultiplierSetting().getValue();
         cachedOutlineThickness = module.getOutlineThicknessSetting().getValue();
         cachedFillMaxAlpha = module.getFillMaxAlphaSetting().getValue();
         cachedEnableFill = module.getEnableFillSetting().isValue();
         cachedHitAnimSpeed = module.getHitAnimationSpeedSetting().getValue();
         cachedInterpolation = Interpolations.getByName(module.getAnimationTypeSetting().getSelected());
         cachedRingSize = module.getRingSizeSetting().getValue();
         cachedRingThickness = module.getRingThicknessSetting().getValue();
         cachedRingRoundness = module.getRingRoundnessSetting().getValue();
         cachedDynInvert = module.getDynamicInvertSetting().isValue();
         cachedDynSpeed = module.getDynamicSpeedSetting().getValue();
         cachedDynRange = module.getDynamicRangeSetting().getInt();
         cachedDynBackSpeed = module.getDynamicBackSpeedSetting().getValue();
         cachedCustomColorMode = module.getColorMode().isSelected("Custom");
         cachedCustomColors = module.getCustomColors();
         cachedColorAnimType = module.getColorAnimation().getSelected();
         cachedTargetColor = ColorUtil.multAlpha(module.getTargetColorSetting().getColor(), 1.0F);
         cachedTMode = module.getTModeSetting().isValue();
         cachedCenterDot = module.getCenterDotSetting().isValue();
         cachedCrossOutline = module.getCrossOutlineSetting().isValue();
         cachedCooldownIndicator = module.getCooldownIndicatorSetting().isValue();
      }
   }

   public static void render(CrossHair module) {
      refreshCache(module);
      float colorSpeed = "Blob".equals(cachedStyle) ? cachedColorAnimSpeed : 2.0F;
      colorAnimation = MathUtil.interpolateSmooth(colorSpeed, colorAnimation, mc.hitResult instanceof EntityHitResult ? 1.0F : 0.0F);
      int mainColor = getCrosshairColor();
      float centerX = window.getGuiScaledWidth() / 2.0F;
      float centerY = window.getGuiScaledHeight() / 2.0F;
      if (cachedDynamic) {
         updateDynamicPosition(module, centerX, centerY);
         centerX = module.xAnim;
         centerY = module.yAnim;
      } else {
         module.xAnim = centerX;
         module.yAnim = centerY;
      }

      float cooldown = cachedAttackIndent - cachedAttackIndent * mc.player.getAttackStrengthScale(tickCounter.getGameTimeDeltaPartialTick(false));
      if ("Never 2".equals(cachedStyle)) {
         renderNever2(centerX, centerY, cooldown, mainColor);
      } else if ("Never 3".equals(cachedStyle)) {
         renderNever3(centerX, centerY, cooldown, mainColor);
      } else if ("Cross".equals(cachedStyle)) {
         renderCross(centerX, centerY, cooldown, mainColor);
      } else if ("Blob".equals(cachedStyle)) {
         renderBlob(centerX, centerY, mainColor);
      } else if ("Ring".equals(cachedStyle)) {
         renderRing(centerX, centerY);
      } else if (module.isLexoraStyle()) {
         renderLexoraCrosshair(module, centerX, centerY, mainColor);
      }

      renderCombatFeedback(module, centerX, centerY, mainColor);
   }

   private static float lexoraAnimGap = 2.5F;
   private static float lexoraHoverAnim = 0.0F;
   private static long lexoraLastMs = 0L;

   private static void renderLexoraCrosshair(CrossHair mod, float cx, float cy, int baseColor) {
      if (mc.player == null) {
         return;
      }
      long now = System.currentTimeMillis();
      float dt = lexoraLastMs == 0L ? 0.016F : Math.min((now - lexoraLastMs) / 1000.0F, 0.1F);
      lexoraLastMs = now;

      boolean dynGap = mod.lexoraDynamicGap.isValue();
      float cooldown = dynGap ? 1.0F - mc.player.getAttackStrengthScale(0.0F) : 0.0F;
      float targetGap = mod.lexoraGap.getValue() + (dynGap ? 5.0F * cooldown : 0.0F);
      lexoraAnimGap += (targetGap - lexoraAnimGap) * (1.0F - (float)Math.exp(-20.0 * dt));

      boolean onEntity = mod.lexoraHighlightTarget.isValue() && mc.hitResult instanceof EntityHitResult;
      lexoraHoverAnim += ((onEntity ? 1.0F : 0.0F) - lexoraHoverAnim) * (1.0F - (float)Math.exp(-15.0 * dt));
      int col = lexoraHoverAnim > 0.01F ? ColorUtil.overCol(baseColor, 0xFFFF3333, lexoraHoverAnim) : baseColor;

      float gap = lexoraAnimGap;
      float len = mod.lexoraLength.getValue();
      float th = mod.lexoraThickness.getValue();
      boolean outline = mod.lexoraOutline.isValue();
      String style = mod.getStyleSetting().getSelected();

      if ("Lexora Classic".equals(style) || "T-Shape".equals(style)) {
         if (!"T-Shape".equals(style)) {
            drawCrossBar(cx - th * 0.5F, cy - gap - len, th, len, col, outline);
         }
         drawCrossBar(cx - th * 0.5F, cy + gap, th, len, col, outline);
         drawCrossBar(cx - gap - len, cy - th * 0.5F, len, th, col, outline);
         drawCrossBar(cx + gap, cy - th * 0.5F, len, th, col, outline);
         if (mod.lexoraCenterDot.isValue()) {
            float d = Math.max(1.0F, th);
            drawCrossBar(cx - d * 0.5F, cy - d * 0.5F, d, d, col, outline);
         }
      } else if ("Dot".equals(style)) {
         float d = Math.max(1.8F, th * 1.6F);
         if (outline) {
            rectangle.render(ShapeProperties.create(IDENTITY_STACK, cx - d * 0.5F - 0.8F, cy - d * 0.5F - 0.8F, d + 1.6F, d + 1.6F).round((d + 1.6F) * 0.5F).color(0xCC000000).build());
         }
         rectangle.render(ShapeProperties.create(IDENTITY_STACK, cx - d * 0.5F, cy - d * 0.5F, d, d).round(d * 0.5F).color(col).build());
      } else if ("Custom Pixel".equals(style)) {
         dev.nevervisuals.implement.features.modules.visuals.crosshair.CustomCrosshairData.load();
         int n = dev.nevervisuals.implement.features.modules.visuals.crosshair.CustomCrosshairData.GRID_SIZE;
         int c = n / 2;
         float px = mod.lexoraPixelSize.getValue();
         boolean[][] m = dev.nevervisuals.implement.features.modules.visuals.crosshair.CustomCrosshairData.MATRIX;
         for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
               if (m[y][x]) {
                  float rx = cx + (x - c) * px - px * 0.5F;
                  float ry = cy + (y - c) * px - px * 0.5F;
                  drawCrossBar(rx, ry, px, px, col, outline);
               }
            }
         }
      }
   }

   private static void drawCrossBar(float x, float y, float w, float h, int color, boolean outline) {
      float r = Math.min(1.0F, Math.min(w, h) * 0.45F);
      if (outline) {
         rectangle.render(ShapeProperties.create(IDENTITY_STACK, x - 0.6F, y - 0.6F, w + 1.2F, h + 1.2F).round(r).color(0xB8000000).build());
      }
      rectangle.render(ShapeProperties.create(IDENTITY_STACK, x, y, w, h).round(r).color(color).build());
   }

   private static void renderCombatFeedback(CrossHair module, float centerX, float centerY, int mainColor) {
      if (mc.player == null) {
         return;
      }
      float strength = mc.player.getAttackStrengthScale(tickCounter.getGameTimeDeltaPartialTick(false));
      if (module.cooldownRingSetting.isValue() && strength < 0.995F && !"Ring".equals(cachedStyle)) {
         float ringSize = 18.0F;
         arc.render(
            ShapeProperties.create(IDENTITY_STACK, centerX - ringSize * 0.5F, centerY - ringSize * 0.5F, ringSize, ringSize)
               .round(0.15F)
               .thickness(0.18F)
               .end(strength * 360.0F)
               .color(ColorUtil.replAlpha(mainColor, 0.78F))
               .build()
         );
      }

      long elapsed = System.currentTimeMillis() - module.lastHitTimeMs;
      if (elapsed >= 0L && elapsed <= 280L) {
         float frac = 1.0F - elapsed / 280.0F;
         boolean crit = module.lastHitCrit && module.critFlashSetting.isValue();
         if (module.hitMarkerSetting.isValue()) {
            int hitCol = ColorUtil.replAlpha(crit ? 0xFFFFD23A : 0xFFFFFFFF, frac);
            float inner = 3.5F + (1.0F - frac) * 3.5F;
            float outer = inner + (crit ? 4.8F : 3.6F);
            BufferBuilder buf = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            drawDiagTick(buf, centerX, centerY, inner, outer, 1.0F, 1.0F, crit ? 1.05F : 0.8F, hitCol);
            drawDiagTick(buf, centerX, centerY, inner, outer, -1.0F, 1.0F, crit ? 1.05F : 0.8F, hitCol);
            drawDiagTick(buf, centerX, centerY, inner, outer, 1.0F, -1.0F, crit ? 1.05F : 0.8F, hitCol);
            drawDiagTick(buf, centerX, centerY, inner, outer, -1.0F, -1.0F, crit ? 1.05F : 0.8F, hitCol);
            LegacyRenderLayers.draw(buf.buildOrThrow(), null, LegacyRenderLayers.BlendMode.TRANSLUCENT, false);
         }
         if (crit) {
            float pulseSize = 12.0F + (1.0F - frac) * 16.0F;
            arc.render(
               ShapeProperties.create(IDENTITY_STACK, centerX - pulseSize * 0.5F, centerY - pulseSize * 0.5F, pulseSize, pulseSize)
                  .round(0.20F)
                  .thickness(0.20F)
                  .end(360.0F)
                  .color(ColorUtil.replAlpha(0xFFFFD23A, frac * 0.82F))
                  .build()
            );
         }
      }
   }

   private static void drawDiagTick(BufferBuilder buf, float cx, float cy, float r0, float r1, float sx, float sy, float halfW, int col) {
      float inv = 0.7071F;
      float dx = sx * inv;
      float dy = sy * inv;
      float px = -dy * halfW;
      float py = dx * halfW;
      float x0 = cx + dx * r0;
      float y0 = cy + dy * r0;
      float x1 = cx + dx * r1;
      float y1 = cy + dy * r1;
      buf.addVertex(IDENTITY_MATRIX, x0 - px, y0 - py, 0.0F).setColor(col);
      buf.addVertex(IDENTITY_MATRIX, x1 - px, y1 - py, 0.0F).setColor(col);
      buf.addVertex(IDENTITY_MATRIX, x1 + px, y1 + py, 0.0F).setColor(col);
      buf.addVertex(IDENTITY_MATRIX, x0 + px, y0 + py, 0.0F).setColor(col);
   }

   private static void renderNever2(float centerX, float centerY, float cooldown, int mainColor) {
      long now = System.nanoTime();
      float dt = lastCrosshairNanos == 0L ? 0.016F : Math.min(0.05F, (now - lastCrosshairNanos) / 1.0E9F);
      lastCrosshairNanos = now;
      double horizSpeed = mc.player.getDeltaMovement().horizontalDistance();
      float moveSpread = (float)Math.min(horizSpeed * 16.0, 4.0) + (mc.player.onGround() ? 0.0F : 1.5F);
      dynamicSpreadAnim += (moveSpread - dynamicSpreadAnim) * (1.0F - (float)Math.exp(-12.0F * dt));
      float gap = Math.max(1.0F, cachedIndent + 2.0F + dynamicSpreadAnim + cooldown * 0.6F);
      float length = Math.max(2.0F, cachedCrossWidth);
      float thickness = Math.max(1.0F, cachedCrossHeight);
      float halfT = thickness * 0.5F;
      float round = halfT;
      int outline = ColorUtil.getColor(0, 190);
      drawArmedBar(centerX - halfT, centerY + gap, thickness, length, round, mainColor, outline, cachedCrossOutline);
      drawArmedBar(centerX - gap - length, centerY - halfT, length, thickness, round, mainColor, outline, cachedCrossOutline);
      drawArmedBar(centerX + gap, centerY - halfT, length, thickness, round, mainColor, outline, cachedCrossOutline);
      if (!cachedTMode) {
         drawArmedBar(centerX - halfT, centerY - gap - length, thickness, length, round, mainColor, outline, cachedCrossOutline);
      }
      if (cachedCenterDot) {
         float dotSize = Math.max(1.6F, thickness * 1.35F);
         if (cachedCrossOutline) {
            rectangle.render(ShapeProperties.create(IDENTITY_STACK, centerX - dotSize * 0.5F - 0.6F, centerY - dotSize * 0.5F - 0.6F, dotSize + 1.2F, dotSize + 1.2F).round((dotSize + 1.2F) * 0.5F).color(outline).build());
         }
         rectangle.render(ShapeProperties.create(IDENTITY_STACK, centerX - dotSize * 0.5F, centerY - dotSize * 0.5F, dotSize, dotSize).round(dotSize * 0.5F).color(mainColor).build());
      }
      if (cachedCooldownIndicator) {
         float strength = mc.player.getAttackStrengthScale(tickCounter.getGameTimeDeltaPartialTick(false));
         if (strength < 0.995F) {
            float barW = 16.0F;
            float barY = centerY + gap + length + 5.0F;
            rectangle.render(ShapeProperties.create(IDENTITY_STACK, centerX - barW * 0.5F, barY, barW, 2.0F).round(1.0F).color(0x50000000).build());
            rectangle.render(ShapeProperties.create(IDENTITY_STACK, centerX - barW * 0.5F, barY, Math.max(2.0F, barW * strength), 2.0F).round(1.0F).color(mainColor).build());
         }
      }
   }

   private static void renderNever3(float centerX, float centerY, float cooldown, int mainColor) {
      long now = System.nanoTime();
      float dt = lastCrosshairNanos == 0L ? 0.016F : Math.min(0.05F, (now - lastCrosshairNanos) / 1.0E9F);
      lastCrosshairNanos = now;
      float targetCd = 1.0F - mc.player.getAttackStrengthScale(tickCounter.getGameTimeDeltaPartialTick(false));
      styleCooldownAnim += (targetCd - styleCooldownAnim) * (1.0F - (float)Math.exp(-16.0F * dt));
      float gap = Math.max(1.5F, cachedIndent + 2.0F + styleCooldownAnim * Math.max(2.0F, cachedAttackIndent * 0.7F));
      float length = Math.max(2.0F, cachedCrossWidth);
      float thickness = Math.max(1.0F, cachedCrossHeight);
      float halfT = thickness * 0.5F;
      int outline = ColorUtil.getColor(0, 215);
      drawArmedBar(centerX - halfT, centerY + gap, thickness, length, 0.4F, mainColor, outline, cachedCrossOutline);
      drawArmedBar(centerX - gap - length, centerY - halfT, length, thickness, 0.4F, mainColor, outline, cachedCrossOutline);
      drawArmedBar(centerX + gap, centerY - halfT, length, thickness, 0.4F, mainColor, outline, cachedCrossOutline);
      if (!cachedTMode) {
         drawArmedBar(centerX - halfT, centerY - gap - length, thickness, length, 0.4F, mainColor, outline, cachedCrossOutline);
      }
      if (cachedCenterDot) {
         float dotSize = Math.max(1.8F, thickness * 1.4F);
         if (cachedCrossOutline) {
            rectangle.render(ShapeProperties.create(IDENTITY_STACK, centerX - dotSize * 0.5F - 0.6F, centerY - dotSize * 0.5F - 0.6F, dotSize + 1.2F, dotSize + 1.2F).round((dotSize + 1.2F) * 0.5F).color(outline).build());
         }
         rectangle.render(ShapeProperties.create(IDENTITY_STACK, centerX - dotSize * 0.5F, centerY - dotSize * 0.5F, dotSize, dotSize).round(dotSize * 0.5F).color(mainColor).build());
      }
      if (cachedCooldownIndicator) {
         float strength = mc.player.getAttackStrengthScale(tickCounter.getGameTimeDeltaPartialTick(false));
         if (strength < 0.995F) {
            float ringSize = Math.max(14.0F, (gap + length) * 2.1F);
            arc.render(
               ShapeProperties.create(IDENTITY_STACK, centerX - ringSize * 0.5F, centerY - ringSize * 0.5F, ringSize, ringSize)
                  .round(0.18F)
                  .thickness(0.22F)
                  .end(strength * 360.0F)
                  .color(ColorUtil.replAlpha(mainColor, 0.85F))
                  .build()
            );
         }
      }
   }

   private static void drawArmedBar(float x, float y, float w, float h, float round, int fill, int outline, boolean drawOutline) {
      if (drawOutline) {
         rectangle.render(ShapeProperties.create(IDENTITY_STACK, x - 0.6F, y - 0.6F, w + 1.2F, h + 1.2F).round(round + 0.4F).color(outline).build());
      }
      rectangle.render(ShapeProperties.create(IDENTITY_STACK, x, y, w, h).round(round).color(fill).build());
   }

   private static void updateDynamicPosition(CrossHair module, float midX, float midY) {
      float yawDelta = mc.player.yHeadRotO - mc.player.getYHeadRot();
      float pitchDelta = module.prevPitch - mc.player.getXRot();
      module.prevPitch = mc.player.getXRot();
      float invertMultiplier = cachedDynInvert ? -1.0F : 1.0F;
      float speed = cachedDynSpeed * 0.05F;
      module.xAnim += yawDelta * speed * invertMultiplier;
      module.yAnim += pitchDelta * speed * invertMultiplier;
      float offsetX = module.xAnim - midX;
      float offsetY = module.yAnim - midY;
      double distance = Math.sqrt(offsetX * offsetX + offsetY * offsetY);
      double attractionFactor = Math.min(distance / cachedDynRange, 1.0);
      float maxSmoothingFactor = cachedDynBackSpeed * 0.1F;
      float smoothingFactor = (float)(maxSmoothingFactor * attractionFactor);
      smoothingFactor = Math.min(smoothingFactor, 0.8F);
      module.xAnim = module.xAnim + (midX - module.xAnim) * smoothingFactor;
      module.yAnim = module.yAnim + (midY - module.yAnim) * smoothingFactor;
   }

   private static void renderCross(float centerX, float centerY, float cooldown, int mainColor) {
      float width = cachedCrossWidth;
      float height = cachedCrossHeight;
      float offset = height / 2.0F;
      float indent = cachedIndent + cooldown;
      if (cachedInvertColor) {
         BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
         int white = -1;
         renderQuad(buffer, IDENTITY_MATRIX, centerX - offset, centerY - width - indent, height, width, white);
         renderQuad(buffer, IDENTITY_MATRIX, centerX - offset, centerY + indent, height, width, white);
         renderQuad(buffer, IDENTITY_MATRIX, centerX - width - indent, centerY - offset, width, height, white);
         renderQuad(buffer, IDENTITY_MATRIX, centerX + indent, centerY - offset, width, height, white);
         LegacyRenderLayers.draw(buffer.buildOrThrow(), null, LegacyRenderLayers.BlendMode.INVERT, false);
      } else {
         int outlineColor = ColorUtil.BLACK;
         renderCrosshairLines(centerX, centerY, width, height, 1.0F, indent, offset, outlineColor);
         renderCrosshairLines(centerX, centerY, width, height, 0.0F, indent, offset, mainColor);
      }
   }

   private static void renderQuad(VertexConsumer buffer, Matrix4f matrix, float x, float y, float width, float height, int color) {
      buffer.addVertex(matrix, x, y, 0.0F).setColor(color);
      buffer.addVertex(matrix, x, y + height, 0.0F).setColor(color);
      buffer.addVertex(matrix, x + width, y + height, 0.0F).setColor(color);
      buffer.addVertex(matrix, x + width, y, 0.0F).setColor(color);
   }

   private static void renderBlob(float centerX, float centerY, int mainColor) {
      float baseSize = cachedBlobSize;
      float thicknessFactor = Math.max(0.1F, cachedBlobThickness / 2.0F);
      float attackProgress = 1.0F - mc.player.getAttackStrengthScale(tickCounter.getGameTimeDeltaPartialTick(false));
      float attackProgressDelta = attackProgress - lastAttackProgress;
      boolean attackedThisFrame = attackProgressDelta > 0.35F || lastAttackProgress < 0.1F && attackProgress > 0.9F;
      if (attackedThisFrame && mc.hitResult instanceof EntityHitResult) {
         hitAnimation = 1.0F;
      }

      lastAttackProgress = attackProgress;
      long currentTime = System.currentTimeMillis();
      float deltaMs = Math.max(1.0F, Math.min(100.0F, (float)(currentTime - lastBlobUpdateTime)));
      lastBlobUpdateTime = currentTime;
      float hitDecay = (float)Math.exp(-cachedHitAnimSpeed * deltaMs * 0.0035F);
      hitAnimation *= hitDecay;
      if (hitAnimation < 0.001F) {
         hitAnimation = 0.0F;
      }

      float easedProgress = (float)cachedInterpolation.interpolate(attackProgress);
      float animatedSize = baseSize + baseSize * cachedAttackSizeMul * easedProgress;
      float width = animatedSize * (1.0F + colorAnimation * cachedEntityWidthMul);
      float height = baseSize * thicknessFactor * (1.0F - colorAnimation * cachedEntityHeightMul);
      float rounded = height / 2.0F;
      float hitMultiplier = 1.0F + hitAnimation * cachedHitStretchMul;
      width *= hitMultiplier;
      height /= hitMultiplier;
      int fillColor = cachedEnableFill ? ColorUtil.replAlpha(mainColor, easedProgress * cachedFillMaxAlpha) : ColorUtil.replAlpha(mainColor, 0);
      rectangle.render(
         ShapeProperties.create(IDENTITY_STACK, centerX - width / 2.0F, centerY - height / 2.0F, width, height)
            .round(rounded)
            .thickness(cachedOutlineThickness)
            .outlineColor(mainColor)
            .color(fillColor)
            .build()
      );
   }

   private static void renderEllipse(VertexConsumer buffer, Matrix4f matrix, float x, float y, float width, float height, int color) {
      int segments = 64;
      float centerX = x + width / 2.0F;
      float centerY = y + height / 2.0F;
      float radiusX = width / 2.0F;
      float radiusY = height / 2.0F;

      for (int i = 0; i < segments; i++) {
         float angle1 = (float)((Math.PI * 2) * i / segments);
         float angle2 = (float)((Math.PI * 2) * (i + 1) / segments);
         float x1 = centerX + (float)Math.cos(angle1) * radiusX;
         float y1 = centerY + (float)Math.sin(angle1) * radiusY;
         float x2 = centerX + (float)Math.cos(angle2) * radiusX;
         float y2 = centerY + (float)Math.sin(angle2) * radiusY;
         buffer.addVertex(matrix, centerX, centerY, 0.0F).setColor(color);
         buffer.addVertex(matrix, x1, y1, 0.0F).setColor(color);
         buffer.addVertex(matrix, x2, y2, 0.0F).setColor(color);
      }
   }

   private static void renderRoundedRect(VertexConsumer buffer, Matrix4f matrix, float x, float y, float width, float height, float radius, int color) {
      float maxRadius = Math.min(width, height) / 2.0F;
      radius = Math.min(radius, maxRadius);
      if (radius <= 0.0F) {
         renderQuad(buffer, matrix, x, y, width, height, color);
      } else {
         float innerX = x + radius;
         float innerY = y + radius;
         float innerWidth = width - radius * 2.0F;
         float innerHeight = height - radius * 2.0F;
         if (innerWidth > 0.0F) {
            renderQuad(buffer, matrix, innerX, y, innerWidth, height, color);
         }

         if (innerHeight > 0.0F) {
            renderQuad(buffer, matrix, x, innerY, radius, innerHeight, color);
            renderQuad(buffer, matrix, innerX + innerWidth, innerY, radius, innerHeight, color);
         }

         int cornerSegments = 16;
         renderCorner(buffer, matrix, innerX, innerY, radius, 180.0F, 270.0F, cornerSegments, color);
         renderCorner(buffer, matrix, innerX + innerWidth, innerY, radius, 270.0F, 360.0F, cornerSegments, color);
         renderCorner(buffer, matrix, innerX + innerWidth, innerY + innerHeight, radius, 0.0F, 90.0F, cornerSegments, color);
         renderCorner(buffer, matrix, innerX, innerY + innerHeight, radius, 90.0F, 180.0F, cornerSegments, color);
      }
   }

   private static void renderCorner(
      VertexConsumer buffer, Matrix4f matrix, float centerX, float centerY, float radius, float startAngle, float endAngle, int segments, int color
   ) {
      float angleStep = (endAngle - startAngle) / segments;

      for (int i = 0; i < segments; i++) {
         float angle1 = (float)Math.toRadians(startAngle + i * angleStep);
         float angle2 = (float)Math.toRadians(startAngle + (i + 1) * angleStep);
         float x1 = centerX + (float)Math.cos(angle1) * radius;
         float y1 = centerY + (float)Math.sin(angle1) * radius;
         float x2 = centerX + (float)Math.cos(angle2) * radius;
         float y2 = centerY + (float)Math.sin(angle2) * radius;
         buffer.addVertex(matrix, centerX, centerY, 0.0F).setColor(color);
         buffer.addVertex(matrix, x1, y1, 0.0F).setColor(color);
         buffer.addVertex(matrix, x2, y2, 0.0F).setColor(color);
         buffer.addVertex(matrix, centerX, centerY, 0.0F).setColor(color);
      }
   }

   private static void renderCrosshairLines(float x, float y, float width, float height, float padding, float indent, float offset, int color) {
      Render2DUtil.drawQuad(x - offset - padding / 2.0F, y - width - indent - padding / 2.0F, height + padding, width + padding, color);
      Render2DUtil.drawQuad(x - offset - padding / 2.0F, y + indent - padding / 2.0F, height + padding, width + padding, color);
      Render2DUtil.drawQuad(x - width - indent - padding / 2.0F, y - offset - padding / 2.0F, width + padding, height + padding, color);
      Render2DUtil.drawQuad(x + indent - padding / 2.0F, y - offset - padding / 2.0F, width + padding, height + padding, color);
   }

   private static void renderRing(float centerX, float centerY) {
      float attackProgress = mc.player.getAttackStrengthScale(tickCounter.getGameTimeDeltaPartialTick(false)) * 360.0F;
      int color1 = getRingVertexColor(0);
      int color2 = getRingVertexColor(90);
      int color3 = getRingVertexColor(180);
      int color4 = getRingVertexColor(270);
      arc.render(
         ShapeProperties.create(IDENTITY_STACK, centerX - cachedRingSize / 2.0F, centerY - cachedRingSize / 2.0F, cachedRingSize, cachedRingSize)
            .round(cachedRingRoundness)
            .thickness(cachedRingThickness)
            .end(attackProgress)
            .color(color1, color2, color3, color4)
            .build()
      );
   }

   private static void renderArcTriangles(
      VertexConsumer buffer, Matrix4f matrix, float x, float y, float width, float height, float startAngle, float endAngle, float thickness, int color
   ) {
      int segments = 64;
      float centerX = x + width / 2.0F;
      float centerY = y + height / 2.0F;
      float outerRadiusX = width / 2.0F;
      float outerRadiusY = height / 2.0F;
      float actualThickness = thickness;
      if (thickness < 1.0F) {
         actualThickness = outerRadiusX * thickness;
      }

      float innerRadiusX = Math.max(0.1F, outerRadiusX - actualThickness);
      float innerRadiusY = Math.max(0.1F, outerRadiusY - actualThickness);
      if (!(endAngle <= 0.0F)) {
         int actualSegments = Math.max(4, (int)(segments * endAngle / 360.0F));
         float angleStep = endAngle / actualSegments;

         for (int i = 0; i < actualSegments; i++) {
            float angle1 = (float)Math.toRadians(startAngle + i * angleStep);
            float angle2 = (float)Math.toRadians(startAngle + (i + 1) * angleStep);
            float cos1 = (float)Math.cos(angle1);
            float sin1 = (float)Math.sin(angle1);
            float cos2 = (float)Math.cos(angle2);
            float sin2 = (float)Math.sin(angle2);
            float x1Outer = centerX + cos1 * outerRadiusX;
            float y1Outer = centerY + sin1 * outerRadiusY;
            float x2Outer = centerX + cos2 * outerRadiusX;
            float y2Outer = centerY + sin2 * outerRadiusY;
            float x1Inner = centerX + cos1 * innerRadiusX;
            float y1Inner = centerY + sin1 * innerRadiusY;
            float x2Inner = centerX + cos2 * innerRadiusX;
            float y2Inner = centerY + sin2 * innerRadiusY;
            buffer.addVertex(matrix, x1Inner, y1Inner, 0.0F).setColor(color);
            buffer.addVertex(matrix, x1Outer, y1Outer, 0.0F).setColor(color);
            buffer.addVertex(matrix, x2Outer, y2Outer, 0.0F).setColor(color);
            buffer.addVertex(matrix, x1Inner, y1Inner, 0.0F).setColor(color);
            buffer.addVertex(matrix, x2Outer, y2Outer, 0.0F).setColor(color);
            buffer.addVertex(matrix, x2Inner, y2Inner, 0.0F).setColor(color);
         }
      }
   }

   private static void renderArc(
      VertexConsumer buffer, Matrix4f matrix, float x, float y, float width, float height, float startAngle, float endAngle, float thickness, int color
   ) {
      int segments = 64;
      float centerX = x + width / 2.0F;
      float centerY = y + height / 2.0F;
      float outerRadiusX = width / 2.0F;
      float outerRadiusY = height / 2.0F;
      float actualThickness = thickness;
      if (thickness < 1.0F) {
         actualThickness = outerRadiusX * thickness;
      }

      float innerRadiusX = Math.max(0.1F, outerRadiusX - actualThickness);
      float innerRadiusY = Math.max(0.1F, outerRadiusY - actualThickness);
      if (!(endAngle <= 0.0F)) {
         int actualSegments = Math.max(4, (int)(segments * endAngle / 360.0F));
         float angleStep = endAngle / actualSegments;

         for (int i = 0; i < actualSegments; i++) {
            float angle1 = (float)Math.toRadians(startAngle + i * angleStep);
            float angle2 = (float)Math.toRadians(startAngle + (i + 1) * angleStep);
            float cos1 = (float)Math.cos(angle1);
            float sin1 = (float)Math.sin(angle1);
            float cos2 = (float)Math.cos(angle2);
            float sin2 = (float)Math.sin(angle2);
            float x1Outer = centerX + cos1 * outerRadiusX;
            float y1Outer = centerY + sin1 * outerRadiusY;
            float x2Outer = centerX + cos2 * outerRadiusX;
            float y2Outer = centerY + sin2 * outerRadiusY;
            float x1Inner = centerX + cos1 * innerRadiusX;
            float y1Inner = centerY + sin1 * innerRadiusY;
            float x2Inner = centerX + cos2 * innerRadiusX;
            float y2Inner = centerY + sin2 * innerRadiusY;
            buffer.addVertex(matrix, x1Inner, y1Inner, 0.0F).setColor(color);
            buffer.addVertex(matrix, x1Outer, y1Outer, 0.0F).setColor(color);
            buffer.addVertex(matrix, x2Outer, y2Outer, 0.0F).setColor(color);
            buffer.addVertex(matrix, x2Inner, y2Inner, 0.0F).setColor(color);
         }
      }
   }

   private static int getRingVertexColor(int vertexAngle) {
      int baseColor = getBaseColorAtAngle(vertexAngle);
      return ColorUtil.overCol(baseColor, cachedTargetColor, colorAnimation);
   }

   private static int getBaseColorAtAngle(int angle) {
      if (!cachedCustomColorMode || cachedCustomColors == null || cachedCustomColors.length <= 0) {
         return ColorUtil.multAlpha(ColorUtil.getClientColor(), 1.0F);
      } else {
         return "Wave".equals(cachedColorAnimType) ? getWaveColorAtAngle(cachedCustomColors, angle) : ColorUtil.multAlpha(cachedCustomColors[0], 1.0F);
      }
   }

   private static int getWaveColorAtAngle(int[] colors, int angle) {
      if (colors.length == 1) {
         return ColorUtil.multAlpha(colors[0], 1.0F);
      }

      long time = System.currentTimeMillis() / 10L;
      float totalAngle = (float)((angle + time) % 360L);
      float anglePerColor = 360.0F / colors.length;
      float colorProgress = totalAngle / anglePerColor;
      int index1 = (int)Math.floor(colorProgress) % colors.length;
      int index2 = (index1 + 1) % colors.length;
      float lerp = colorProgress - (int)Math.floor(colorProgress);
      return ColorUtil.multAlpha(ColorUtil.overCol(colors[index1], colors[index2], lerp), 1.0F);
   }

   private static int getCrosshairColor() {
      int defaultColor = getBaseColor();
      return ColorUtil.overCol(defaultColor, cachedTargetColor, colorAnimation);
   }

   private static int getBaseColor() {
      if (!cachedCustomColorMode || cachedCustomColors == null || cachedCustomColors.length <= 0) {
         return ColorUtil.multAlpha(ColorUtil.getClientColor(), 1.0F);
      } else {
         return "Wave".equals(cachedColorAnimType) ? getWaveColor(cachedCustomColors) : ColorUtil.multAlpha(cachedCustomColors[0], 1.0F);
      }
   }

   private static int getWaveColor(int[] colors) {
      if (colors.length == 1) {
         return ColorUtil.multAlpha(colors[0], 1.0F);
      } else if (colors.length == 2) {
         int angle = (int)(System.currentTimeMillis() / 8L % 360L);
         angle = angle >= 180 ? 360 - angle : angle;
         return ColorUtil.multAlpha(ColorUtil.overCol(colors[0], colors[1], angle / 180.0F), 1.0F);
      } else {
         float timeProgress = (float)(System.currentTimeMillis() / 10L % (colors.length * 360L)) / 360.0F;
         int index1 = (int)Math.floor(timeProgress) % colors.length;
         int index2 = (index1 + 1) % colors.length;
         float lerp = timeProgress - (int)Math.floor(timeProgress);
         return ColorUtil.multAlpha(ColorUtil.overCol(colors[index1], colors[index2], lerp), 1.0F);
      }
   }

   @Generated
   private CrosshairRenderer() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
