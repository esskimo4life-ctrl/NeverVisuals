package dev.nevervisuals.base.util.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import dev.nevervisuals.api.repository.friend.FriendUtils;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.entity.VisibleUtils;
import dev.nevervisuals.base.util.render.compat.LegacyRenderLayers;
import dev.nevervisuals.base.util.render.cosmetics.CosmeticStyleData;
import dev.nevervisuals.base.util.render.cosmetics.Geo;
import dev.nevervisuals.base.util.render.cosmetics.HaloMesh;
import dev.nevervisuals.base.util.render.cosmetics.HatMesh;
import dev.nevervisuals.implement.features.modules.cosmetics.ChinaHat;

@Environment(EnvType.CLIENT)
public class ChinaHatFeatureRenderer extends RenderLayer<AvatarRenderState, PlayerModel> implements QuickImports {
   private static final Identifier HATS = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/hats.png");
   private static final Identifier HATS_GLOW = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/hats_glow.png");
   private static final Identifier HALO = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/halo.png");
   private static final Identifier HALO_GLOW = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/halo_glow.png");
   private static final Map<Integer, Player> PLAYER_CACHE = new HashMap<>();
   private static long lastCacheUpdate = 0L;
   private static final long CACHE_REFRESH_MS = 1000L;

   public ChinaHatFeatureRenderer(RenderLayerParent<AvatarRenderState, PlayerModel> context) {
      super(context);
   }

   public void submit(PoseStack matrices, SubmitNodeCollector queue, int light, AvatarRenderState state, float limbAngle, float limbDistance) {
      if (ChinaHat.getInstance().isEnabled()) {
         long currentTime = System.currentTimeMillis();
         if (currentTime - lastCacheUpdate > 1000L) {
            updatePlayerCache();
            lastCacheUpdate = currentTime;
         }

         Player player = null;
         Player var17;
         if (state.id == mc.player.getId()) {
            var17 = mc.player;
         } else {
            if (!ChinaHat.getInstance().getRenderOnFriends().isValue()) {
               return;
            }

            var17 = PLAYER_CACHE.get(state.id);
            if (var17 == null) {
               return;
            }
         }

         if (var17 != null) {
            if (!VisibleUtils.isFullyInvisible((LivingEntity)var17)) {
               matrices.pushPose();
               PlayerModel playerModel = (PlayerModel)this.getParentModel();
               ModelPart head = playerModel.getHead();
               head.translateAndRotate(matrices);
               ItemStack headItem = var17.getItemBySlot(EquipmentSlot.HEAD);
               String style = ChinaHat.getInstance().getHatStyle().getSelected();
               float rotationSpeed = ChinaHat.getInstance().getRotationSpeed().getValue();

               if ("ChinaHat".equals(style)) {
                  float offset = headItem.isEmpty() ? -0.72F : -0.78F;
                  matrices.translate(0.0F, offset, 0.0F);
                  if (rotationSpeed != 0.0F) {
                     float rotationAngle = (float)(System.currentTimeMillis() % 360000L) / 1000.0F * rotationSpeed * 360.0F;
                     matrices.mulPose(Axis.YP.rotationDegrees(rotationAngle));
                  }
                  queue.submitCustomGeometry(matrices, ChinaHatBatchRenderer.HAT_LAYER, (entry, consumer) -> this.renderHatGeometry(entry.pose(), consumer));
                  queue.submitCustomGeometry(matrices, LegacyRenderLayers.colorQuads(), (entry, consumer) -> this.renderHatOutline(entry.pose(), consumer));
               } else {
                  if (!headItem.isEmpty()) {
                     matrices.translate(0.0F, -0.06F, 0.0F);
                     matrices.scale(1.12F, 1.12F, 1.12F);
                  }
                  if (rotationSpeed != 0.0F) {
                     float rotationAngle = (float)(System.currentTimeMillis() % 360000L) / 1000.0F * rotationSpeed * 360.0F;
                     matrices.mulPose(Axis.YP.rotationDegrees(rotationAngle));
                  }
                  int hatTint = this.getHatGradientColor(0, ChinaHat.getInstance()) | 0xFF000000;
                  String mappedStyle = mapHatStyle(style);
                  CosmeticStyleData data = new CosmeticStyleData(mappedStyle, hatTint, false, 1.0F);
                  float time = (float)(System.nanoTime() / 1.0E9 % 3600.0);
                  int seed = var17.getId();
                  int overlay = OverlayTexture.NO_OVERLAY;
                  if ("Crown".equals(style)) {
                     queue.submitCustomGeometry(
                        matrices, RenderTypes.entityCutout(HALO), (p, vc) -> HaloMesh.emit(new Geo(p, vc, light, overlay), false, data, time, seed)
                     );
                     queue.submitCustomGeometry(
                        matrices,
                        RenderTypes.entityTranslucentEmissive(HALO_GLOW),
                        (p, vc) -> HaloMesh.emit(new Geo(p, vc, light, overlay), true, data, time, seed)
                     );
                  } else {
                     queue.submitCustomGeometry(
                        matrices, RenderTypes.entityCutout(HATS), (p, vc) -> HatMesh.emit(new Geo(p, vc, light, overlay), false, data, time, seed)
                     );
                     queue.submitCustomGeometry(
                        matrices,
                        RenderTypes.entityTranslucentEmissive(HATS_GLOW),
                        (p, vc) -> HatMesh.emit(new Geo(p, vc, light, overlay), true, data, time, seed)
                     );
                  }
               }
               matrices.popPose();
            }
         }
      }
   }

   private static String mapHatStyle(String style) {
      return switch (style) {
         case "ChinaHat 3D" -> "China Hat";
         case "TopHat" -> "Top Hat";
         case "Wizard" -> "Witch Hat";
         case "DevilHorns" -> "Devil Horns";
         case "CatEars" -> "Cat Ears";
         case "FoxEars" -> "Fox Ears";
         case "BunnyEars" -> "Bunny Ears";
         case "SantaHat" -> "Santa Hat";
         case "CowboyHat" -> "Cowboy Hat";
         default -> style;
      };
   }

   private void renderHatGeometry(Matrix4f matrix, VertexConsumer vertexConsumer) {
      ChinaHat module = ChinaHat.getInstance();
      String style = module.getHatStyle().getSelected();
      int step = 9;
      float centerY = style.equals("Wizard") ? -0.35F : (style.equals("TopHat") ? -0.08F : 0.0F);
      float brimY = 0.3F;
      float radius = style.equals("TopHat") ? 0.42F : (style.equals("Crown") ? 0.34F : 0.65F);
      if (style.equals("Crown")) {
         brimY = 0.25F;
         for (int i = 0; i < 360; i += 30) {
            float a1 = i * (float)(Math.PI / 180.0);
            float a2 = (i + 30) * (float)(Math.PI / 180.0);
            float am = (i + 15) * (float)(Math.PI / 180.0);
            float x1 = Mth.sin(a1) * radius;
            float z1 = -Mth.cos(a1) * radius;
            float x2 = Mth.sin(a2) * radius;
            float z2 = -Mth.cos(a2) * radius;
            float xm = Mth.sin(am) * (radius * 1.05F);
            float zm = -Mth.cos(am) * (radius * 1.05F);
            int c1 = this.getHatGradientColor(i, module) & 0xFFFFFF | (int)(module.getCenterAlpha().getValue() * 255.0F) << 24;
            int c2 = this.getHatGradientColor(i + 30, module) & 0xFFFFFF | (int)(module.getEdgeAlpha().getValue() * 255.0F) << 24;
            vertexConsumer.addVertex(matrix, xm, 0.02F, zm).setColor(c1);
            vertexConsumer.addVertex(matrix, x1, brimY, z1).setColor(c2);
            vertexConsumer.addVertex(matrix, x2, brimY, z2).setColor(c2);
            vertexConsumer.addVertex(matrix, x2, brimY, z2).setColor(c2);
         }
         return;
      }

      for (int i = 0; i < 360; i += step) {
         float angle1 = i * (float) (Math.PI / 180.0);
         float angle2 = (i + step) * (float) (Math.PI / 180.0);
         float x1 = Mth.sin(angle1) * radius;
         float z1 = -Mth.cos(angle1) * radius;
         float x2 = Mth.sin(angle2) * radius;
         float z2 = -Mth.cos(angle2) * radius;
         int color1 = this.getHatGradientColor(i, module);
         int color2 = this.getHatGradientColor(i + step, module);
         int centerColor = this.getHatGradientColor(i, module);
         int alphaColor1 = color1 & 16777215 | (int)(module.getEdgeAlpha().getValue() * 255.0F) << 24;
         int alphaColor2 = color2 & 16777215 | (int)(module.getEdgeAlpha().getValue() * 255.0F) << 24;
         int alphaCenterColor = centerColor & 16777215 | (int)(module.getCenterAlpha().getValue() * 255.0F) << 24;
         vertexConsumer.addVertex(matrix, 0.0F, centerY, 0.0F).setColor(alphaCenterColor);
         vertexConsumer.addVertex(matrix, x1, brimY, z1).setColor(alphaColor1);
         vertexConsumer.addVertex(matrix, x2, brimY, z2).setColor(alphaColor2);
         vertexConsumer.addVertex(matrix, x2, brimY, z2).setColor(alphaColor2);
      }

      for (int i = 0; i < 360; i += step) {
         float angle1 = i * (float) (Math.PI / 180.0);
         float angle2 = (i + step) * (float) (Math.PI / 180.0);
         float x1 = Mth.sin(angle1) * radius;
         float z1 = -Mth.cos(angle1) * radius;
         float x2 = Mth.sin(angle2) * radius;
         float z2 = -Mth.cos(angle2) * radius;
         int color1 = ColorUtil.darker(this.getHatGradientColor(i, module), 4);
         int color2 = ColorUtil.darker(this.getHatGradientColor(i + step, module), 4);
         int centerColor = ColorUtil.darker(this.getHatGradientColor(i, module));
         int alphaColor1 = color1 & 16777215 | (int)(module.getEdgeAlpha().getValue() * 255.0F) << 24;
         int alphaColor2 = color2 & 16777215 | (int)(module.getEdgeAlpha().getValue() * 255.0F) << 24;
         int alphaCenterColor = centerColor & 16777215 | (int)(module.getCenterAlpha().getValue() * 255.0F) << 24;
         vertexConsumer.addVertex(matrix, x2, brimY, z2).setColor(alphaColor2);
         vertexConsumer.addVertex(matrix, x1, brimY, z1).setColor(alphaColor1);
         vertexConsumer.addVertex(matrix, 0.0F, centerY, 0.0F).setColor(alphaCenterColor);
         vertexConsumer.addVertex(matrix, 0.0F, centerY, 0.0F).setColor(alphaCenterColor);
      }
   }

   private void renderHatOutline(Matrix4f matrix, VertexConsumer consumer) {
      if (!(mc.screen instanceof CreativeModeInventoryScreen) && !(mc.screen instanceof InventoryScreen)) {
         ChinaHat module = ChinaHat.getInstance();
         int step = 9;
         float radius = 0.65F;
         float brimY = 0.3F;

         for (int i = 0; i < 360; i += step) {
            float x1 = Mth.sin(i * (float) (Math.PI / 180.0)) * radius;
            float z1 = -Mth.cos(i * (float) (Math.PI / 180.0)) * radius;
            float x2 = Mth.sin((i + step) * (float) (Math.PI / 180.0)) * radius;
            float z2 = -Mth.cos((i + step) * (float) (Math.PI / 180.0)) * radius;
            int color1 = this.getHatGradientColor(i, module);
            int color2 = this.getHatGradientColor(i + step, module);
            int darkerColor1 = ColorUtil.darker(color1) | 0xFF000000;
            int darkerColor2 = ColorUtil.darker(color2) | 0xFF000000;
            this.appendBillboardLineQuad(consumer, matrix, x1, brimY, z1, x2, brimY, z2, darkerColor1, darkerColor2, 4.0F);
         }
      }
   }

   private boolean appendBillboardLineQuad(
      VertexConsumer consumer, Matrix4f matrix, float x1, float y1, float z1, float x2, float y2, float z2, int color1, int color2, float lineWidth
   ) {
      Vector4f start = new Vector4f(x1, y1, z1, 1.0F).mul(matrix);
      Vector4f end = new Vector4f(x2, y2, z2, 1.0F).mul(matrix);
      float segmentX = end.x - start.x;
      float segmentY = end.y - start.y;
      float segmentZ = end.z - start.z;
      float lengthSq = segmentX * segmentX + segmentY * segmentY + segmentZ * segmentZ;
      if (lengthSq <= 1.0E-6F) {
         return false;
      }

      float midX = (start.x + end.x) * 0.5F;
      float midY = (start.y + end.y) * 0.5F;
      float midZ = (start.z + end.z) * 0.5F;
      float sideX = segmentY * -midZ - segmentZ * -midY;
      float sideY = segmentZ * -midX - segmentX * -midZ;
      float sideZ = segmentX * -midY - segmentY * -midX;
      float sideLengthSq = sideX * sideX + sideY * sideY + sideZ * sideZ;
      if (sideLengthSq <= 1.0E-6F) {
         sideX = -segmentZ;
         sideY = 0.0F;
         sideZ = segmentX;
         sideLengthSq = sideX * sideX + sideZ * sideZ;
         if (sideLengthSq <= 1.0E-6F) {
            return false;
         }
      }

      float distance = Math.max(0.25F, (float)Math.sqrt(midX * midX + midY * midY + midZ * midZ));
      float screenHeight = Math.max(1.0F, mc.getWindow().getHeight());
      double fov = Math.max(1.0, ((Integer)mc.options.fov().get()).intValue());
      float worldPerPixel = (float)(2.0 * distance * Math.tan(Math.toRadians(fov * 0.5)) / screenHeight);
      float halfWidth = Math.max(5.0E-4F, Math.max(1.0F, lineWidth) * worldPerPixel * 0.5F);
      float invLength = halfWidth / (float)Math.sqrt(sideLengthSq);
      float ox = sideX * invLength;
      float oy = sideY * invLength;
      float oz = sideZ * invLength;
      Matrix4f identity = new Matrix4f();
      consumer.addVertex(identity, start.x - ox, start.y - oy, start.z - oz).setColor(color1);
      consumer.addVertex(identity, start.x + ox, start.y + oy, start.z + oz).setColor(color1);
      consumer.addVertex(identity, end.x + ox, end.y + oy, end.z + oz).setColor(color2);
      consumer.addVertex(identity, end.x - ox, end.y - oy, end.z - oz).setColor(color2);
      return true;
   }

   private int getHatGradientColor(float angle, ChinaHat module) {
      int[] customColors = module.getCustomColors();
      if (customColors != null && customColors.length > 0) {
         float normalizedAngle = angle % 360.0F;
         if (normalizedAngle < 0.0F) {
            normalizedAngle += 360.0F;
         }

         float degreesPerColor = 360.0F / customColors.length;
         int colorIndex1 = (int)(normalizedAngle / degreesPerColor) % customColors.length;
         int colorIndex2 = (colorIndex1 + 1) % customColors.length;
         float factor = normalizedAngle % degreesPerColor / degreesPerColor;
         int color1 = customColors[colorIndex1];
         int color2 = customColors[colorIndex2];
         return this.interpolateColor(color1, color2, factor);
      } else {
         return ColorUtil.getClientColor();
      }
   }

   private int interpolateColor(int color1, int color2, float factor) {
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

   private static void updatePlayerCache() {
      PLAYER_CACHE.clear();
      if (mc.level != null) {
         for (Player player : mc.level.players()) {
            if (FriendUtils.isFriend(player)) {
               PLAYER_CACHE.put(player.getId(), player);
            }
         }
      }
   }
}
