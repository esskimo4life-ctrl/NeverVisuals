package dev.nevervisuals.base.util.render;

import java.util.List;
import java.util.Locale;
import lombok.Generated;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.pipeline.HudRenderPipeline;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;

public final class TargetHudRenderer implements QuickImports {
   private static final Identifier DEFAULT_FACE_TEXTURE = Identifier.fromNamespaceAndPath("minecraft", "textures/entity/player/wide/steve.png");
   private static int lastGhostTargetId = -1;
   private static float ghostHpRatio = 1.0F;

   private static float updateGhostRatio(LivingEntity target, float hpRatio) {
      int id = target != null ? target.getId() : -1;
      if (id != lastGhostTargetId) {
         lastGhostTargetId = id;
         ghostHpRatio = hpRatio;
      } else if (hpRatio > ghostHpRatio) {
         ghostHpRatio = hpRatio;
      } else {
         ghostHpRatio += (hpRatio - ghostHpRatio) * 0.08F;
      }
      return ghostHpRatio;
   }

   public static Identifier resolveFaceTexture(LivingEntity target) {
      if (target instanceof AbstractClientPlayer player) {
         try {
            Identifier skin = player.getSkin().body().texturePath();
            return skin != null ? skin : DEFAULT_FACE_TEXTURE;
         } catch (RuntimeException ignored) {
            return DEFAULT_FACE_TEXTURE;
         }
      } else {
         try {
            if (mc.getEntityRenderDispatcher().getRenderer(target) instanceof LivingEntityRenderer<?, ?, ?> livingRenderer) {
               @SuppressWarnings("unchecked")
               LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ? extends EntityModel<? super LivingEntityRenderState>> renderer =
                  (LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ? extends EntityModel<? super LivingEntityRenderState>>)livingRenderer;
               LivingEntityRenderState state = renderer.createRenderState(target, tickCounter.getGameTimeDeltaPartialTick(true));
               Identifier texture = renderer.getTextureLocation(state);
               return texture != null ? texture : DEFAULT_FACE_TEXTURE;
            }
         } catch (RuntimeException ignored) {
         }
         return DEFAULT_FACE_TEXTURE;
      }
   }

   private static void renderFace(GuiGraphics context, LivingEntity target, float x, float y, float round, float size, Identifier textureLocation) {
      if (textureLocation != null) {
         float hurtScale = 1.0F;
         if (target != null && target.hurtTime > 0) {
            float hurtProgress = target.hurtTime / 10.0F;
            hurtScale = (float)(1.0 - 0.075F * Math.sin(hurtProgress * Math.PI));
         }

         Matrix3x2fStack matrix = context.pose();
         matrix.pushMatrix();
         float centerX = x + size / 2.0F;
         float centerY = y + size / 2.0F;
         matrix.translate(centerX, centerY);
         matrix.scale(hurtScale, hurtScale);
         matrix.translate(-centerX, -centerY);
         int tint = target != null ? ColorUtil.multRed(-1, 1.0F + target.hurtTime / 4.0F) : -1;
         Render2DUtil.drawHead(context, textureLocation, x, y, size, round, 0x00000000, tint);
         matrix.popMatrix();
      }
   }

   private static void renderBlurFace(GuiGraphics context, LivingEntity target, float x, float y, float round, float size) {
      Matrix3x2fStack matrix = context.pose();
      rectangle.render(
         ShapeProperties.create(matrix, x, y, size, size)
            .round(round)
            .color(0x36FFFFFF)
            .build()
      );
      Fonts.getSize(12, Fonts.Type.INTER_BOLD).drawCenteredInRow(matrix, "?", x, y, size, size, HudStyleRenderer.getTextColor());
   }

   public static int healthColor(float ratio) {
      float r = Mth.clamp(ratio, 0.0F, 1.0F);
      return r > 0.5F
         ? ColorUtil.overCol(0xFFFFD24A, 0xFF7CDE6B, (r - 0.5F) * 2.0F)
         : ColorUtil.overCol(0xFFFF4D4D, 0xFFFFD24A, r * 2.0F);
   }

   public static void renderNever(
      GuiGraphics context,
      LivingEntity target,
      float x,
      float y,
      float width,
      float height,
      float hpRatio,
      String displayName,
      String hpString,
      boolean shouldShowSkin,
      boolean isPartiallyVisible,
      boolean showItems,
      boolean showItemsOverlay,
      List<ItemStack> items,
      Identifier faceTex
   ) {
      renderNever(
         context, target, x, y, width, height, hpRatio,
         displayName, hpString, shouldShowSkin, isPartiallyVisible,
         showItems, showItemsOverlay, true, true, items, faceTex
      );
   }

   /**
    * 1:1 compact borderless TargetHUD with circular avatar + circular HP ring.
    */
   public static void renderNever(
      GuiGraphics context,
      LivingEntity target,
      float x,
      float y,
      float width,
      float height,
      float hpRatio,
      String displayName,
      String hpString,
      boolean shouldShowSkin,
      boolean isPartiallyVisible,
      boolean showItems,
      boolean showItemsOverlay,
      boolean showStatusLine,
      boolean showPing,
      List<ItemStack> items,
      Identifier faceTex
   ) {
      Matrix3x2fStack matrix = context.pose();
      float ghostRatio = updateGhostRatio(target, hpRatio);
      int accent = HudStyleRenderer.getAccentColor();

      // Borderless dark translucent pill body
      HudStyleRenderer.drawPanel(matrix, x, y, width, height, 10.0F);

      float cx = x + 21.0F;
      float cy = y + height * 0.5F;
      float ringRadius = 14.5F;
      float ringSize = ringRadius * 2.0F;
      float ringX = cx - ringRadius;
      float ringY = cy - ringRadius;

      // Circular HP ring track
      arc.render(
         ShapeProperties.create(matrix, ringX, ringY, ringSize, ringSize)
            .round(0.22F)
            .thickness(0.17F)
            .end(360.0F)
            .color(0x38FFFFFF)
            .build()
      );
      // Ghost damage trailing arc
      if (ghostRatio > hpRatio + 0.005F) {
         arc.render(
            ShapeProperties.create(matrix, ringX, ringY, ringSize, ringSize)
               .round(0.22F)
               .thickness(0.17F)
               .end(360.0F * Mth.clamp(ghostRatio, 0.0F, 1.0F))
               .color(ColorUtil.multAlpha(accent, 0.30F))
               .build()
         );
      }
      // Live HP arc
      if (hpRatio > 0.005F) {
         arc.render(
            ShapeProperties.create(matrix, ringX, ringY, ringSize, ringSize)
               .round(0.22F)
               .thickness(0.17F)
               .end(360.0F * Mth.clamp(hpRatio, 0.0F, 1.0F))
               .color(accent)
               .build()
         );
      }
      // Optional golden absorption ring segment
      float abs = target != null ? Math.max(0.0F, target.getAbsorptionAmount()) : 0.0F;
      if (abs > 0.4F) {
         float absFrac = Mth.clamp(abs / 20.0F, 0.0F, 1.0F);
         arc.render(
            ShapeProperties.create(matrix, ringX, ringY, ringSize, ringSize)
               .round(0.22F)
               .thickness(0.17F)
               .end(360.0F * absFrac)
               .color(0xFFFFD23A)
               .build()
         );
      }

      // Circular avatar inside the ring
      float faceSize = 23.0F;
      float faceX = cx - faceSize * 0.5F;
      float faceY = cy - faceSize * 0.5F;
      float faceRound = faceSize * 0.5F;
      if (shouldShowSkin || isPartiallyVisible) {
         Matrix3x2f captured = new Matrix3x2f(matrix);
         HudRenderPipeline.getInstance().recordVanilla(() -> {
            matrix.pushMatrix();
            matrix.set(captured);
            if (shouldShowSkin) {
               renderFace(context, target, faceX, faceY, faceRound, faceSize, faceTex);
            } else {
               renderBlurFace(context, target, faceX, faceY, faceRound, faceSize);
            }
            matrix.popMatrix();
         }, HudRenderPipeline.VanillaLayer.AFTER_RECT);
      } else {
         rectangle.render(
            ShapeProperties.create(matrix, faceX, faceY, faceSize, faceSize)
               .round(faceRound)
               .color(0x28FFFFFF)
               .build()
         );
         Fonts.getSize(12, Fonts.Type.INTER_BOLD).drawCenteredInRow(matrix, "?", faceX, faceY, faceSize, faceSize, HudStyleRenderer.getTextColor());
      }

      boolean editing = PlayerIntersectionUtil.isChatOrMenu(mc.screen);
      float tx = x + 41.0F;
      float right = x + width - (editing ? 16.0F : 9.0F);
      float rawHp = target != null ? Math.max(0.0F, target.getHealth()) : 0.0F;

      FontRenderer nameFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      FontRenderer hpFont = Fonts.getSize(10, Fonts.Type.SF_BOLD);

      // Top line: Target name + right-aligned "<hp>hp"
      String hpNum = String.format(Locale.US, "%.1f", rawHp + abs);
      String hpUnit = "hp";
      float hpNumW = hpFont.getStringWidth(hpNum);
      float hpUnitW = hpFont.getStringWidth(hpUnit);
      float hpTotalW = hpNumW + hpUnitW;
      float hpX = right - hpTotalW;

      boolean hasGear = showItems && items != null && !items.isEmpty();
      float nameY = hasGear ? y + 8.5F : y + (height - 10.0F) * 0.5F;
      float nameMaxW = Math.max(20.0F, hpX - tx - 5.0F);
      if (nameFont.getStringWidth(displayName) > nameMaxW) {
         nameFont.drawStringWithFadeout(matrix, displayName, tx, nameY + 0.5F, nameMaxW, nameMaxW * 0.65F, HudStyleRenderer.getTextColor());
      } else {
         nameFont.drawLeftInRow(matrix, displayName, tx, nameY, 10.5F, HudStyleRenderer.getTextColor());
      }
      hpFont.drawLeftInRow(matrix, hpNum, hpX, nameY, 10.5F, HudStyleRenderer.getTextColor());
      hpFont.drawLeftInRow(matrix, hpUnit, hpX + hpNumW, nameY, 10.5F, accent);

      // Bottom line: clean borderless inline gear strip
      if (hasGear) {
         int count = Math.min(6, items.size());
         float iy = y + 22.0F;
         float step = 13.5F;
         float itemScale = 0.62F;
         Matrix3x2f gearMat = new Matrix3x2f(matrix);
         HudRenderPipeline.getInstance().recordVanilla(() -> {
            matrix.pushMatrix();
            matrix.set(gearMat);
            for (int i = 0; i < count; i++) {
               ItemStack st = items.get(i);
               matrix.pushMatrix();
               matrix.translate(tx + i * step, iy);
               matrix.scale(itemScale, itemScale);
               context.renderItem(st, 0, 0);
               if (showItemsOverlay) {
                  context.renderItemDecorations(mc.font, st, 0, 0, st.isDamageableItem() ? "" : null);
               }
               matrix.popMatrix();
            }
            matrix.popMatrix();
         }, HudRenderPipeline.VanillaLayer.AFTER_RECT);
      }

      if (editing) {
         HudStyleRenderer.drawDragHandle(matrix, x + width - 8.5F, y + height * 0.5F);
      }
   }

   @Generated
   private TargetHudRenderer() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
