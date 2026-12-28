package dev.nevervisuals.base.util.render;

import java.util.ArrayList;
import java.util.List;
import lombok.Generated;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.pipeline.HudRenderPipeline;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.entity.VisibleUtils;
import dev.nevervisuals.core.perftest.HudProfiler;
import dev.nevervisuals.implement.features.modules.hud.TargetHud;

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
               LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ? extends EntityModel<? super LivingEntityRenderState>> renderer = (LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ? extends EntityModel<? super LivingEntityRenderState>>)livingRenderer;
               LivingEntityRenderState state = (LivingEntityRenderState)renderer.createRenderState(target, tickCounter.getGameTimeDeltaPartialTick(true));
               Identifier texture = renderer.getTextureLocation(state);
               return texture != null ? texture : DEFAULT_FACE_TEXTURE;
            }
         } catch (RuntimeException var7) {
         }

         return DEFAULT_FACE_TEXTURE;
      }
   }

   private static void renderFace(GuiGraphics context, LivingEntity target, float x, float y, float round, float size, Identifier textureLocation) {
      if (textureLocation != null) {
         float hurtScale = 1.0F;
         if (target.hurtTime > 0) {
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
         Render2DUtil.drawHead(context, textureLocation, x, y, size, round, ColorUtil.getRect(1.0F), ColorUtil.multRed(-1, 1.0F + target.hurtTime / 4.0F));
         matrix.popMatrix();
      }
   }

   private static void renderBlurFace(GuiGraphics context, LivingEntity target, float x, float y, float round, float size) {
      Matrix3x2fStack matrix = context.pose();
      float hurtScale = 1.0F;
      if (target.hurtTime > 0) {
         float hurtProgress = target.hurtTime / 10.0F;
         hurtScale = (float)(1.0 - 0.075F * Math.sin(hurtProgress * Math.PI));
      }

      matrix.pushMatrix();
      float centerX = x + size / 2.0F;
      float centerY = y + size / 2.0F;
      matrix.translate(centerX, centerY);
      matrix.scale(hurtScale, hurtScale);
      matrix.translate(-centerX, -centerY);
      int blurColor = ColorUtil.multRed(ColorUtil.getRect(0.2F), 1.0F + target.hurtTime / 4.0F);
      blur.render(
         ShapeProperties.create(matrix, x, y, size, size)
            .round(round)
            .softness(1.0F)
            .thickness(2.0F)
            .color(blurColor)
            .outlineColor(ColorUtil.getOutline())
            .build()
      );
      matrix.popMatrix();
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
         context,
         target,
         x,
         y,
         width,
         height,
         hpRatio,
         displayName,
         hpString,
         shouldShowSkin,
         isPartiallyVisible,
         showItems,
         showItemsOverlay,
         true,
         true,
         items,
         faceTex
      );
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
      boolean showStatusLine,
      boolean showPing,
      List<ItemStack> items,
      Identifier faceTex
   ) {
      Matrix3x2fStack matrix = context.pose();
      float ghostRatio = updateGhostRatio(target, hpRatio);
      float round = HudStyleRenderer.getDefaultRound();
      HudStyleRenderer.drawPanel(matrix, x, y, width, height, round);

      float faceSize = height >= 52.0F ? 34.0F : 28.0F;
      float faceX = x + 7.5F;
      float faceY = y + (height - faceSize) * 0.5F;
      float faceRound = 6.5F;

      int frameColor = (target != null && target.hurtTime > 0)
         ? ColorUtil.overCol(0x28FFFFFF, 0xA8FF4D4D, Mth.clamp(target.hurtTime / 10.0F, 0.0F, 1.0F))
         : 0x28FFFFFF;
      rectangle.render(
         ShapeProperties.create(matrix, faceX - 0.8F, faceY - 0.8F, faceSize + 1.6F, faceSize + 1.6F)
            .round(faceRound + 0.6F)
            .color(frameColor)
            .build()
      );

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
               .color(0x1EFFFFFF)
               .build()
         );
         Fonts.getSize(13, Fonts.Type.INTER_BOLD).drawCenteredInRow(matrix, "?", faceX, faceY, faceSize, faceSize, HudStyleRenderer.getTextColor());
      }

      boolean lexora = LexoraHudStyle.active();
      float tx = faceX + faceSize + (lexora ? 7.0F : 7.5F);
      float right = x + width - (lexora ? 7.0F : 7.5F);
      float rawHp = target != null ? Math.max(0.0F, target.getHealth()) : 0.0F;
      float abs = target != null ? Math.max(0.0F, target.getAbsorptionAmount()) : 0.0F;
      int absInt = abs > 0.4F ? Math.round(abs) : 0;
      int armorVal = target != null ? target.getArmorValue() : 0;
      int ping = showPing ? resolvePing(target) : -1;
      String actionTag = resolveActionTag(target);

      FontRenderer nameFont = Fonts.getSize(14, Fonts.Type.INTER_BOLD);
      FontRenderer hpFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      FontRenderer subFont = Fonts.getSize(10, Fonts.Type.INTER_DEFAULT);
      FontRenderer tinyFont = Fonts.getSize(9, Fonts.Type.INTER_BOLD);

      if (lexora) {
         float ringR = 9.5F;
         float cx = right - 10.5F;
         float cy = y + 15.5F;
         int ringColor = hpRatio > 0.65F ? LexoraHudStyle.getAccentColor() : healthColor(hpRatio);
         LexoraHudStyle.drawRing(matrix, cx, cy, ringR, hpRatio, ringColor);
         hpFont.drawCenteredInRow(matrix, String.valueOf(Math.round(rawHp)), cx - ringR, cy - ringR, ringR * 2.0F, ringR * 2.0F, LexoraHudStyle.getTextColor());
         if (absInt > 0) {
            tinyFont.drawCenteredInRow(matrix, "+" + absInt, cx - 12.0F, cy + ringR + 1.0F, 24.0F, 8.0F, 0xFFFFD23A);
         }

         float nameMaxW = Math.max(24.0F, cx - ringR - 5.0F - tx);
         float nameRowY = y + 5.0F;
         if (nameFont.getStringWidth(displayName) > nameMaxW) {
            nameFont.drawStringWithFadeout(matrix, displayName, tx, nameRowY + 1.5F, nameMaxW, nameMaxW * 0.65F, HudStyleRenderer.getTextColor());
         } else {
            nameFont.drawLeftInRow(matrix, displayName, tx, nameRowY, 12.0F, HudStyleRenderer.getTextColor());
         }

         if (showStatusLine) {
            drawStatusSegments(matrix, subFont, target, rawHp, abs, tx, y + 17.5F, Math.max(24.0F, cx - ringR - 4.0F - tx), actionTag, ping, 0);
         }

         if (showItems && items != null && !items.isEmpty()) {
            float iy = y + (showStatusLine ? 29.0F : 19.0F);
            drawGearStrip(context, matrix, items, tx, iy, 13.5F, 15.0F, 0.66F, 10.5F, showItemsOverlay);
         }

         float barY = y + height - 7.5F;
         float barW = Math.max(24.0F, right - tx);
         drawSleekHealthBar(matrix, target, tx, barY, barW, 4.0F, hpRatio, ghostRatio);
         return;
      }

      // HUD 1
      String absSuffix = absInt > 0 ? (" +" + absInt) : "";
      String hpBaseText = hpString;
      float baseW = hpFont.getStringWidth(hpBaseText);
      float absW = absSuffix.isEmpty() ? 0.0F : hpFont.getStringWidth(absSuffix);
      float badgeW = baseW + absW + 9.0F;
      float nameRowY = y + 5.5F;
      float nameMaxW = Math.max(24.0F, right - tx - badgeW - 5.0F);

      if (nameFont.getStringWidth(displayName) > nameMaxW) {
         nameFont.drawStringWithFadeout(matrix, displayName, tx, nameRowY + 1.5F, nameMaxW, nameMaxW * 0.65F, HudStyleRenderer.getTextColor());
      } else {
         nameFont.drawLeftInRow(matrix, displayName, tx, nameRowY, 12.0F, HudStyleRenderer.getTextColor());
      }

      float badgeX = right - badgeW;
      HudStyleRenderer.drawBadge(matrix, badgeX, nameRowY, badgeW, 12.0F, 5.5F, true);
      hpFont.drawLeftInRow(matrix, hpBaseText, badgeX + 4.5F, nameRowY, 12.0F, HudStyleRenderer.getTextColor());
      if (!absSuffix.isEmpty()) {
         hpFont.drawLeftInRow(matrix, absSuffix, badgeX + 4.5F + baseW, nameRowY, 12.0F, 0xFFFFD23A);
      }

      if (showStatusLine) {
         drawStatusSegments(matrix, subFont, target, rawHp, abs, tx, y + 18.5F, Math.max(24.0F, right - tx), actionTag, ping, armorVal);
      }

      if (showItems && items != null && !items.isEmpty()) {
         float iy = y + (showStatusLine ? 30.5F : 20.0F);
         drawGearStrip(context, matrix, items, tx, iy, 14.0F, 15.5F, 0.68F, 11.0F, showItemsOverlay);
      }

      float barY = y + height - 8.5F;
      float barW = Math.max(24.0F, right - tx);
      drawSleekHealthBar(matrix, target, tx, barY, barW, 4.8F, hpRatio, ghostRatio);
   }

   private static void drawGearStrip(
      GuiGraphics context,
      Matrix3x2fStack matrix,
      List<ItemStack> items,
      float tx,
      float iy,
      float slotSize,
      float step,
      float itemScale,
      float durBarW,
      boolean showItemsOverlay
   ) {
      int count = Math.min(6, items.size());
      for (int i = 0; i < count; i++) {
         HudStyleRenderer.drawSubCard(matrix, tx + i * step - 0.5F, iy - 0.5F, slotSize, slotSize, 3.0F);
      }
      for (int i = 0; i < count; i++) {
         ItemStack st = items.get(i);
         if (st.isDamageableItem() && st.getMaxDamage() > 0) {
            float frac = Mth.clamp(1.0F - (float)st.getDamageValue() / st.getMaxDamage(), 0.0F, 1.0F);
            float dx = tx + i * step + (slotSize - 1.0F - durBarW) * 0.5F;
            float dy = iy + slotSize - 2.3F;
            rectangle.render(ShapeProperties.create(matrix, dx, dy, durBarW, 1.2F).round(0.6F).color(0x2AFFFFFF).build());
            rectangle.render(ShapeProperties.create(matrix, dx, dy, Math.max(1.2F, durBarW * frac), 1.2F).round(0.6F).color(healthColor(frac)).build());
         }
      }
      Matrix3x2f gearMat = new Matrix3x2f(matrix);
      HudRenderPipeline.getInstance().recordVanilla(() -> {
         matrix.pushMatrix();
         matrix.set(gearMat);
         for (int i = 0; i < count; i++) {
            ItemStack st = items.get(i);
            matrix.pushMatrix();
            float offset = (slotSize - 1.0F - 16.0F * itemScale) * 0.5F;
            matrix.translate(tx + i * step + offset, iy + offset - 0.6F);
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

   private static void drawStatusSegments(
      Matrix3x2fStack matrix,
      FontRenderer font,
      LivingEntity target,
      float rawHp,
      float abs,
      float x,
      float y,
      float maxW,
      String actionTag,
      int ping,
      int armorVal
   ) {
      if (target == null || mc.player == null) {
         return;
      }
      float dist = mc.player.distanceTo(target);
      float targetTotal = rawHp + abs;
      float myTotal = mc.player.getHealth() + mc.player.getAbsorptionAmount();

      String statusText;
      int statusColor;
      if (target == mc.player) {
         statusText = "Вы";
         statusColor = 0xFF38BDF8;
      } else if (Math.abs(myTotal - targetTotal) <= 0.5F) {
         statusText = "Ничья";
         statusColor = 0xFFFACC15;
      } else if (myTotal > targetTotal) {
         statusText = "Победа";
         statusColor = 0xFF4ADE80;
      } else {
         statusText = "Проигрыш";
         statusColor = 0xFFF87171;
      }

      String distStr = String.format(java.util.Locale.US, "%.1fм", dist);
      String sep = " · ";
      int subCol = HudStyleRenderer.getSubTextColor();
      float rowH = 9.0F;
      float cx = x;
      float limit = x + maxW;

      font.drawLeftInRow(matrix, distStr, cx, y, rowH, subCol);
      cx += font.getStringWidth(distStr);

      float sepW = font.getStringWidth(sep);
      float stW = font.getStringWidth(statusText);
      if (cx + sepW + stW <= limit) {
         font.drawLeftInRow(matrix, sep, cx, y, rowH, subCol);
         cx += sepW;
         font.drawLeftInRow(matrix, statusText, cx, y, rowH, statusColor);
         cx += stW;
      }

      String extra = null;
      int extraCol = 0xFF94A3B8;
      if (actionTag != null && !actionTag.isEmpty()) {
         extra = actionTag;
         extraCol = 0xFFFDE047;
      } else if (ping > 0) {
         extra = ping + "ms";
         extraCol = ping < 90 ? 0xFF94A3B8 : (ping < 180 ? 0xFFFACC15 : 0xFFF87171);
      } else if (armorVal > 0) {
         extra = armorVal + " бр.";
         extraCol = 0xFF94A3B8;
      }
      if (extra != null) {
         float exW = font.getStringWidth(extra);
         if (cx + sepW + exW <= limit) {
            font.drawLeftInRow(matrix, sep, cx, y, rowH, subCol);
            cx += sepW;
            font.drawLeftInRow(matrix, extra, cx, y, rowH, extraCol);
         }
      }
   }

   private static int resolvePing(LivingEntity target) {
      if (!(target instanceof Player player) || mc.getConnection() == null) {
         return -1;
      }
      PlayerInfo info = mc.getConnection().getPlayerInfo(player.getUUID());
      if (info == null) {
         return -1;
      }
      int latency = info.getLatency();
      return latency > 0 ? latency : -1;
   }

   private static String resolveActionTag(LivingEntity target) {
      if (target == null || !target.isUsingItem()) {
         return "";
      }
      ItemStack using = target.getUseItem();
      if (using.isEmpty()) {
         return "";
      }
      Item item = using.getItem();
      if (item instanceof ShieldItem || item == Items.SHIELD) {
         return "Щит";
      }
      if (item instanceof BowItem || item instanceof CrossbowItem) {
         return "Лук";
      }
      ItemUseAnimation anim = using.getUseAnimation();
      if (anim == ItemUseAnimation.DRINK) {
         return "Пьёт";
      }
      if (anim == ItemUseAnimation.EAT) {
         return "Ест";
      }
      return "";
   }

   private static void drawSleekHealthBar(
      Matrix3x2fStack matrix,
      LivingEntity target,
      float x,
      float y,
      float barW,
      float barH,
      float hpRatio,
      float ghostRatio
   ) {
      float barR = barH * 0.5F;
      HudStyleRenderer.drawProgressBar(matrix, x, y, barW, barH, hpRatio, ghostRatio, barR);
      if (target != null && target.getAbsorptionAmount() > 0.0F) {
         float abs = Mth.clamp(target.getAbsorptionAmount() / 20.0F, 0.0F, 1.0F);
         rectangle.render(ShapeProperties.create(matrix, x, y, Math.max(barH, barW * abs), barH).round(barR).color(0xD8FFD23A).build());
      }
   }

   @Generated
   private TargetHudRenderer() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
