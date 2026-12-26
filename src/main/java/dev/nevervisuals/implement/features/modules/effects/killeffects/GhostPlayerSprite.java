package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.nevervisuals.base.util.color.ColorUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.phys.Vec3;

/**
 * Clean semi-transparent rising player sprite for the Spirit/Souls kill effect.
 * No giant beam/seal/flash clutter — just the player's ghostly silhouette floating upward.
 */
final class GhostPlayerSprite {
   private static final Identifier WISP = Identifier.fromNamespaceAndPath("nevervisuals", "textures/effect/wisp.png");
   private static final Identifier WHITE_TEX_ID = Identifier.fromNamespaceAndPath("nevervisuals", "ghost_sprite_white");
   private static final int FULL_BRIGHT = 15728880;
   private static PlayerModel wideModel;
   private static PlayerModel slimModel;
   private static boolean whiteRegistered;

   private final Vec3 origin;
   private final float yaw;
   private final float height;
   private final int tintRgb;
   private final long startedAtNanos;
   private final boolean hasPlayerPose;
   private final boolean slim;
   private final Identifier skin;
   private final PartPose head;
   private final PartPose body;
   private final PartPose rightArm;
   private final PartPose leftArm;
   private final PartPose rightLeg;
   private final PartPose leftLeg;
   private final boolean hat;
   private final boolean jacket;
   private final boolean leftSleeve;
   private final boolean rightSleeve;
   private final boolean leftPants;
   private final boolean rightPants;

   private GhostPlayerSprite(
      Vec3 origin, float yaw, float height, int tintRgb, long startedAtNanos,
      boolean hasPlayerPose, boolean slim, Identifier skin,
      PartPose head, PartPose body, PartPose rightArm, PartPose leftArm, PartPose rightLeg, PartPose leftLeg,
      boolean hat, boolean jacket, boolean leftSleeve, boolean rightSleeve, boolean leftPants, boolean rightPants
   ) {
      this.origin = origin;
      this.yaw = yaw;
      this.height = height;
      this.tintRgb = tintRgb & 0x00FFFFFF;
      this.startedAtNanos = startedAtNanos;
      this.hasPlayerPose = hasPlayerPose;
      this.slim = slim;
      this.skin = skin;
      this.head = head;
      this.body = body;
      this.rightArm = rightArm;
      this.leftArm = leftArm;
      this.rightLeg = rightLeg;
      this.leftLeg = leftLeg;
      this.hat = hat;
      this.jacket = jacket;
      this.leftSleeve = leftSleeve;
      this.rightSleeve = rightSleeve;
      this.leftPants = leftPants;
      this.rightPants = rightPants;
   }

   @SuppressWarnings("unchecked")
   static GhostPlayerSprite capture(LivingEntity entity, Vec3 origin, int tintRgb, long startedAtNanos) {
      float yaw = entity != null ? Mth.rotLerp(1.0F, entity.yBodyRotO, entity.yBodyRot) : 0.0F;
      float height = entity != null ? Math.max(0.6F, entity.getBbHeight()) : 1.8F;
      if (entity instanceof AbstractClientPlayer player) {
         PlayerModel model = getModel(player.getSkin().model() == PlayerModelType.SLIM);
         Minecraft mc = Minecraft.getInstance();
         EntityRenderer<?, ?> raw = model != null && mc != null ? mc.getEntityRenderDispatcher().getRenderer(player) : null;
         if (model != null && raw instanceof AvatarRenderer<?> avatarRaw) {
            AvatarRenderer<AbstractClientPlayer> renderer = (AvatarRenderer<AbstractClientPlayer>)avatarRaw;
            AvatarRenderState state = renderer.createRenderState();
            renderer.extractRenderState(player, state, 1.0F);
            // Relaxed floating soul pose
            state.walkAnimationSpeed = 0.0F;
            state.isCrouching = false;
            model.setupAnim(state);
            return new GhostPlayerSprite(
               origin, yaw, height, tintRgb, startedAtNanos,
               true, player.getSkin().model() == PlayerModelType.SLIM,
               player.getSkin().body().texturePath(),
               model.head.storePose(),
               model.body.storePose(),
               model.rightArm.storePose(),
               model.leftArm.storePose(),
               model.rightLeg.storePose(),
               model.leftLeg.storePose(),
               player.isModelPartShown(PlayerModelPart.HAT),
               player.isModelPartShown(PlayerModelPart.JACKET),
               player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE),
               player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE),
               player.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG),
               player.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG)
            );
         }
      }
      return new GhostPlayerSprite(
         origin, yaw, height, tintRgb, startedAtNanos,
         false, false, null,
         null, null, null, null, null, null,
         false, false, false, false, false, false
      );
   }

   void submit(EffectRenderContext ctx, Vec3 camPos, long nowNanos) {
      long elapsed = nowNanos - this.startedAtNanos;
      if (elapsed < 0L || elapsed >= KillEffectMode.SPIRIT.durationNanos) {
         return;
      }
      double t = (double)elapsed / KillEffectMode.SPIRIT.durationNanos;
      double sec = elapsed * 1.0E-9;
      double rise = Math.pow(t, 0.85) * 3.2;
      double swayX = Math.sin(sec * 2.1) * 0.08 * t;
      double swayZ = Math.cos(sec * 1.7) * 0.06 * t;
      float alpha = (float)(KillMeshHelper.smooth(0.0, 0.12, t) * (1.0 - KillMeshHelper.smooth(0.28, 1.0, t)) * 0.72);
      if (alpha <= 0.01F) {
         return;
      }

      double rx = this.origin.x + swayX - camPos.x;
      double ry = this.origin.y + rise - camPos.y;
      double rz = this.origin.z + swayZ - camPos.z;

      if (this.hasPlayerPose) {
         PlayerModel model = getModel(this.slim);
         if (model == null) {
            return;
         }
         ensureWhiteTexture();
         Identifier tex = this.skin != null ? this.skin : WHITE_TEX_ID;
         int argb = ColorUtil.multAlpha(ColorUtil.overCol(0xFFFFFFFF, 0xFF000000 | this.tintRgb, 0.35F), alpha);
         PoseStack ps = ctx.poseStack();
         ps.pushPose();
         ps.translate(rx, ry, rz);
         ps.mulPose(Axis.YP.rotationDegrees(180.0F - this.yaw));
         ps.scale(-0.9375F, -0.9375F, 0.9375F);
         ps.translate(0.0F, -1.501F, 0.0F);

         final PlayerModel targetModel = model;
         ctx.submitTexture(tex, (pose, vc) -> {
            targetModel.allParts().forEach(p -> p.visible = true);
            targetModel.head.loadPose(this.head);
            targetModel.body.loadPose(this.body);
            targetModel.rightArm.loadPose(this.rightArm);
            targetModel.leftArm.loadPose(this.leftArm);
            targetModel.rightLeg.loadPose(this.rightLeg);
            targetModel.leftLeg.loadPose(this.leftLeg);
            targetModel.hat.visible = this.hat;
            targetModel.jacket.visible = this.jacket;
            targetModel.leftSleeve.visible = this.leftSleeve;
            targetModel.rightSleeve.visible = this.rightSleeve;
            targetModel.leftPants.visible = this.leftPants;
            targetModel.rightPants.visible = this.rightPants;
            PoseStack local = new PoseStack();
            local.last().pose().set(pose.pose());
            local.last().normal().set(pose.normal());
            targetModel.renderToBuffer(local, vc, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, argb);
         });
         ps.popPose();
      } else {
         // Non-player mob fallback: soft translucent rising ghost silhouette
         ctx.submitTexture(WISP, (pose, vc) -> {
            KillMeshHelper.emitBillboard(pose, vc, rx, ry + this.height * 0.5, rz, 0.42, this.height * 0.48, 0.0, this.tintRgb, alpha * 0.85);
            KillMeshHelper.emitBillboard(pose, vc, rx, ry + this.height * 0.82, rz, 0.24, 0.24, 0.0, 0xFFFFFF, alpha * 0.72);
         });
      }
   }

   private static PlayerModel getModel(boolean slim) {
      Minecraft mc = Minecraft.getInstance();
      EntityModelSet models = mc != null ? mc.getEntityModels() : null;
      if (models == null) {
         return null;
      }
      try {
         if (slim) {
            if (slimModel == null) {
               slimModel = new PlayerModel(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
            }
            return slimModel;
         }
         if (wideModel == null) {
            wideModel = new PlayerModel(models.bakeLayer(ModelLayers.PLAYER), false);
         }
         return wideModel;
      } catch (Throwable ignored) {
         return null;
      }
   }

   private static void ensureWhiteTexture() {
      if (whiteRegistered) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.getTextureManager() == null) {
         return;
      }
      try {
         NativeImage img = new NativeImage(1, 1, false);
         img.setPixel(0, 0, 0xFFFFFFFF);
         mc.getTextureManager().register(WHITE_TEX_ID, new DynamicTexture(() -> "nevervisuals_ghost_white", img));
         whiteRegistered = true;
      } catch (Throwable ignored) {
      }
   }
}
