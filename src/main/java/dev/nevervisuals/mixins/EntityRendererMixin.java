package dev.nevervisuals.mixins;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nevervisuals.api.repository.client.OnlinePlayersManager;
import dev.nevervisuals.base.util.render.BadgeRenderer;
import dev.nevervisuals.implement.features.modules.client.Optimizations;
import dev.nevervisuals.implement.features.modules.effects.killeffects.KillEffectBridge;
import dev.nevervisuals.implement.features.modules.visuals.NameTags;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin<S extends EntityRenderState> {
   @Unique
   private static final int ICON_SIZE = 10;
   @Unique
   private static final int SPACING = 2;
   @Unique
   private static final int ICON_WIDTH = 12;
   @Unique
   private Component nevervisuals$modifiedText = null;
   @Unique
   private String nevervisuals$originalUsername = null;
   @Unique
   private Component nevervisuals$originalDisplayName = null;

   @Shadow
   public abstract Font getFont();

   @Inject(
      method = "shouldRender(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDD)Z",
      at = @At("HEAD"),
      cancellable = true
   )
   private void never$cullDistantEntities(Entity entity, Frustum frustum, double camX, double camY, double camZ, CallbackInfoReturnable<Boolean> cir) {
      if (KillEffectBridge.hidesVanillaEntity(entity)) {
         cir.setReturnValue(false);
         return;
      }
      Optimizations opt = Optimizations.getInstance();
      if (opt != null && opt.isEntityCullingEnabled() && entity != null && !(entity instanceof Player)) {
         double dx = entity.getX() - camX;
         double dy = entity.getY() - camY;
         double dz = entity.getZ() - camZ;
         if (dx * dx + dy * dy + dz * dz > opt.getMaxEntityDistanceSq()) {
            cir.setReturnValue(false);
         }
      }
   }

   @Inject(
      method = "getShadowRadius(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;)F",
      at = @At("HEAD"),
      cancellable = true
   )
   private void never$disableEntityShadows(S state, CallbackInfoReturnable<Float> cir) {
      Optimizations opt = Optimizations.getInstance();
      if (opt != null && opt.isDisableEntityShadows()) {
         cir.setReturnValue(0.0F);
      }
   }

   @Unique
   private boolean nevervisuals$shouldRenderBadge(EntityRenderState state) {
      if (state instanceof AvatarRenderState) {
         return true;
      } else {
         return state instanceof ArmorStandRenderState ? state.isInvisible : false;
      }
   }

   @Inject(
      method = "submitNameTag(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void modifyText(S state, PoseStack matrices, SubmitNodeCollector queue, CameraRenderState cameraState, CallbackInfo ci) {
      NameTags nameTags = NameTags.getInstance();
      if (nameTags != null && nameTags.isEnabled() && state instanceof AvatarRenderState) {
         this.nevervisuals$modifiedText = null;
         this.nevervisuals$originalUsername = null;
         this.nevervisuals$originalDisplayName = null;
         ci.cancel();
         return;
      }
      Component text = state.nameTag;
      this.nevervisuals$originalDisplayName = text;
      if (text != null && this.nevervisuals$shouldRenderBadge(state)) {
         String displayText = text.getString();
         String realUsername = null;
         if (state instanceof AvatarRenderState playerState) {
            String playerName = playerState.scoreText == null ? null : playerState.scoreText.getString();
            if (playerName != null && OnlinePlayersManager.isPlayerOnline(playerName)) {
               realUsername = playerName;
            }
         } else {
            for (String username : OnlinePlayersManager.getOnlinePlayers()) {
               if (displayText.equals(username)) {
                  realUsername = username;
                  break;
               }
            }
         }

         if (realUsername != null) {
            this.nevervisuals$originalUsername = realUsername;
            Font textRenderer = this.getFont();
            int spaceWidth = textRenderer.width(" ");
            int spacesNeeded = (12 + spaceWidth - 1) / spaceWidth;
            this.nevervisuals$modifiedText = Component.literal(" ".repeat(Math.max(0, spacesNeeded)) + displayText);
            state.nameTag = this.nevervisuals$modifiedText;
         } else {
            this.nevervisuals$modifiedText = null;
            this.nevervisuals$originalUsername = null;
         }
      } else {
         this.nevervisuals$modifiedText = null;
         this.nevervisuals$originalUsername = null;
      }
   }

   @Inject(
      method = "submitNameTag(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
      at = @At("TAIL")
   )
   private void onRenderLabel(S state, PoseStack matrices, SubmitNodeCollector queue, CameraRenderState cameraState, CallbackInfo ci) {
      if (this.nevervisuals$modifiedText != null && this.nevervisuals$originalUsername != null) {
         Vec3 vec3d = state.nameTagAttachment;
         if (vec3d != null) {
            Font textRenderer = this.getFont();
            float textWidth = -textRenderer.width(this.nevervisuals$modifiedText) / 2;
            float badgeX = textWidth - 2.0F + 1.0F;
            float badgeY = -1.0F;
            boolean seeThrough = !state.isDiscrete;
            matrices.pushPose();
            matrices.translate(vec3d.x, vec3d.y + 0.5, vec3d.z);
            matrices.mulPose(cameraState.orientation);
            matrices.scale(0.025F, -0.025F, 0.025F);
            BadgeRenderer.queue3D(matrices, queue, badgeX, badgeY, seeThrough, state.lightCoords, this.nevervisuals$originalUsername);
            matrices.popPose();
         }
      }

      state.nameTag = this.nevervisuals$originalDisplayName;
      this.nevervisuals$originalDisplayName = null;
      this.nevervisuals$modifiedText = null;
      this.nevervisuals$originalUsername = null;
   }
}
