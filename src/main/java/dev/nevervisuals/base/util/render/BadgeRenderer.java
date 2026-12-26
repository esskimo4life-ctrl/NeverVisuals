package dev.nevervisuals.base.util.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.RoleCache;
import dev.nevervisuals.base.util.render.compat.GuiMatrixCompat;
import dev.nevervisuals.base.util.render.compat.LegacyRenderLayers;

public class BadgeRenderer {
   private static final Identifier BADGE_ICON_DEFAULT = Identifier.parse("textures/never_logo_flat.png");

   private static Identifier getBadgeIconForRole(String role) {
      return BADGE_ICON_DEFAULT;
   }

   public static void render2D(Object matrices, MultiBufferSource vertexConsumers, float x, float y, String username) {
      float iconSize = 10.0F;
      float offsetY = -1.0F;
      String role = RoleCache.getUserRole(username);
      int[] roleColors = ColorUtil.getBadgeColors(role);
      int color1 = roleColors[0];
      int color2 = roleColors[1];
      float time = (float)System.currentTimeMillis() / 1000.0F;
      float phase1 = (float)((Math.sin(time * 1.5) + 1.0) / 2.0);
      float phase2 = (float)((Math.sin(time * 1.5 + (Math.PI / 2)) + 1.0) / 2.0);
      float phase3 = (float)((Math.sin(time * 1.5 + Math.PI) + 1.0) / 2.0);
      float phase4 = (float)((Math.sin(time * 1.5 + (Math.PI * 3.0 / 2.0)) + 1.0) / 2.0);
      int topLeftColor = ColorUtil.multAlpha(ColorUtil.overCol(color1, color2, phase1), 0.9F);
      int topRightColor = ColorUtil.multAlpha(ColorUtil.overCol(color1, color2, phase2), 0.9F);
      int bottomRightColor = ColorUtil.multAlpha(ColorUtil.overCol(color1, color2, phase3), 0.9F);
      int bottomLeftColor = ColorUtil.multAlpha(ColorUtil.overCol(color1, color2, phase4), 0.9F);
      GuiMatrixCompat.push(matrices);
      Matrix4f matrix4f = GuiMatrixCompat.positionMatrix(matrices);
      Identifier badgeTexture = getBadgeIconForRole(role);
      RenderType renderLayer = LegacyRenderLayers.texturedQuads(badgeTexture);
      VertexConsumer buffer = vertexConsumers.getBuffer(renderLayer);
      buffer.addVertex(matrix4f, x, y + offsetY + iconSize, 0.0F).setUv(0.0F, 1.0F).setColor(bottomLeftColor);
      buffer.addVertex(matrix4f, x + iconSize, y + offsetY + iconSize, 0.0F).setUv(1.0F, 1.0F).setColor(bottomRightColor);
      buffer.addVertex(matrix4f, x + iconSize, y + offsetY, 0.0F).setUv(1.0F, 0.0F).setColor(topRightColor);
      buffer.addVertex(matrix4f, x, y + offsetY, 0.0F).setUv(0.0F, 0.0F).setColor(topLeftColor);
      GuiMatrixCompat.pop(matrices);
   }

   public static void render3D(PoseStack matrices, MultiBufferSource vertexConsumers, float x, float y, boolean seeThrough, int light, String username) {
      float iconSize = 10.0F;
      String role = RoleCache.getUserRole(username);
      int[] roleColors = ColorUtil.getBadgeColors(role);
      int color1 = roleColors[0];
      int color2 = roleColors[1];
      float time = (float)System.currentTimeMillis() / 1000.0F;
      float phase1 = (float)((Math.sin(time * 1.5) + 1.0) / 2.0);
      float phase2 = (float)((Math.sin(time * 1.5 + (Math.PI / 2)) + 1.0) / 2.0);
      float phase3 = (float)((Math.sin(time * 1.5 + Math.PI) + 1.0) / 2.0);
      float phase4 = (float)((Math.sin(time * 1.5 + (Math.PI * 3.0 / 2.0)) + 1.0) / 2.0);
      int topLeftColor = ColorUtil.multAlpha(ColorUtil.overCol(color1, color2, phase1), 0.9F);
      int topRightColor = ColorUtil.multAlpha(ColorUtil.overCol(color1, color2, phase2), 0.9F);
      int bottomRightColor = ColorUtil.multAlpha(ColorUtil.overCol(color1, color2, phase3), 0.9F);
      int bottomLeftColor = ColorUtil.multAlpha(ColorUtil.overCol(color1, color2, phase4), 0.9F);
      matrices.pushPose();
      Matrix4f matrix4f = matrices.last().pose();
      Identifier badgeTexture = getBadgeIconForRole(role);
      RenderType renderLayer = seeThrough ? RenderTypes.textSeeThrough(badgeTexture) : RenderTypes.text(badgeTexture);
      VertexConsumer buffer = vertexConsumers.getBuffer(renderLayer);
      buffer.addVertex(matrix4f, x, y + iconSize, 0.0F).setUv(0.0F, 1.0F).setColor(bottomLeftColor).setLight(light);
      buffer.addVertex(matrix4f, x + iconSize, y + iconSize, 0.0F).setUv(1.0F, 1.0F).setColor(bottomRightColor).setLight(light);
      buffer.addVertex(matrix4f, x + iconSize, y, 0.0F).setUv(1.0F, 0.0F).setColor(topRightColor).setLight(light);
      buffer.addVertex(matrix4f, x, y, 0.0F).setUv(0.0F, 0.0F).setColor(topLeftColor).setLight(light);
      matrices.popPose();
   }

   public static void queue3D(PoseStack matrices, SubmitNodeCollector queue, float x, float y, boolean seeThrough, int light, String username) {
      float iconSize = 10.0F;
      String role = RoleCache.getUserRole(username);
      int[] roleColors = ColorUtil.getBadgeColors(role);
      int color1 = roleColors[0];
      int color2 = roleColors[1];
      float time = (float)System.currentTimeMillis() / 1000.0F;
      int topLeftColor = ColorUtil.multAlpha(ColorUtil.overCol(color1, color2, (float)((Math.sin(time * 1.5) + 1.0) / 2.0)), 0.9F);
      int topRightColor = ColorUtil.multAlpha(ColorUtil.overCol(color1, color2, (float)((Math.sin(time * 1.5 + (Math.PI / 2)) + 1.0) / 2.0)), 0.9F);
      int bottomRightColor = ColorUtil.multAlpha(ColorUtil.overCol(color1, color2, (float)((Math.sin(time * 1.5 + Math.PI) + 1.0) / 2.0)), 0.9F);
      int bottomLeftColor = ColorUtil.multAlpha(ColorUtil.overCol(color1, color2, (float)((Math.sin(time * 1.5 + (Math.PI * 3.0 / 2.0)) + 1.0) / 2.0)), 0.9F);
      Identifier badgeTexture = getBadgeIconForRole(role);
      RenderType renderLayer = seeThrough ? RenderTypes.textSeeThrough(badgeTexture) : RenderTypes.text(badgeTexture);
      queue.submitCustomGeometry(matrices, renderLayer, (entry, buffer) -> {
         Matrix4f matrix = entry.pose();
         buffer.addVertex(matrix, x, y + iconSize, 0.0F).setUv(0.0F, 1.0F).setColor(bottomLeftColor).setLight(light);
         buffer.addVertex(matrix, x + iconSize, y + iconSize, 0.0F).setUv(1.0F, 1.0F).setColor(bottomRightColor).setLight(light);
         buffer.addVertex(matrix, x + iconSize, y, 0.0F).setUv(1.0F, 0.0F).setColor(topRightColor).setLight(light);
         buffer.addVertex(matrix, x, y, 0.0F).setUv(0.0F, 0.0F).setColor(topLeftColor).setLight(light);
      });
   }
}
