package dev.nevervisuals.base.util.render.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.nevervisuals.api.repository.friend.FriendUtils;
import dev.nevervisuals.implement.features.modules.cosmetics.CustomTotem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Renders cute chunky 3D miniature Totem of Undying figurines in first-person and third-person hands.
 * Supports: Демонёнок (offhand chibi demon), Мой скин (real player skin doll), Ангелок, Котик, Дракончик.
 */
public final class CustomTotemRenderer {
   private static final Identifier WHITE_ID = Identifier.fromNamespaceAndPath("nevervisuals", "dynamic/totem_white");
   private static final Identifier STEVE_SKIN = Identifier.fromNamespaceAndPath("minecraft", "textures/entity/player/wide/steve.png");
   private static volatile boolean whiteRegistered = false;
   private static volatile long lastPopNanos = 0L;

   private CustomTotemRenderer() {
   }

   public static void onTotemPop() {
      lastPopNanos = System.nanoTime();
   }

   private static Identifier whiteTex() {
      if (!whiteRegistered) {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.getTextureManager() != null) {
            NativeImage img = new NativeImage(NativeImage.Format.RGBA, 1, 1, false);
            img.setPixel(0, 0, 0xFFFFFFFF);
            mc.getTextureManager().register(WHITE_ID, new DynamicTexture(() -> "nevervisuals_totem_white", img));
            whiteRegistered = true;
         }
      }
      return WHITE_ID;
   }

   public static boolean renderFirstPerson(
      LivingEntity entity,
      ItemStack stack,
      ItemDisplayContext displayContext,
      InteractionHand hand,
      PoseStack matrices,
      SubmitNodeCollector queue,
      int light
   ) {
      if (stack == null || !stack.is(Items.TOTEM_OF_UNDYING)) {
         return false;
      }
      if (displayContext != ItemDisplayContext.FIRST_PERSON_RIGHT_HAND && displayContext != ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
         return false;
      }
      CustomTotem mod = CustomTotem.getInstance();
      if (mod == null || !mod.isEnabled()) {
         return false;
      }
      Minecraft mc = Minecraft.getInstance();
      float time = (float)((System.nanoTime() % 600_000_000_000L) * 1.0E-9);
      float bob = mod.bobbing.isValue() ? Mth.sin(time * 2.8F) * 0.025F : 0.0F;
      float spin = mod.spinSpeed.getValue() > 0.001F
         ? time * mod.spinSpeed.getValue() * 55.0F
         : (displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? 22.0F : -22.0F);
      float popBoost = 1.0F;
      if (mod.popEffect.isValue() && lastPopNanos > 0L) {
         float dt = (System.nanoTime() - lastPopNanos) * 1.0E-9F;
         if (dt >= 0.0F && dt < 0.85F) {
            float p = 1.0F - dt / 0.85F;
            spin += p * p * 540.0F;
            popBoost = 1.0F + Mth.sin(p * (float)Math.PI) * 0.38F;
         }
      }

      float s = 0.34F * mod.scale.getValue() * popBoost;
      Identifier skin = resolveSkin(mc, entity instanceof AbstractClientPlayer p ? p : null);

      matrices.pushPose();
      matrices.translate(0.0F, 0.04F + bob, 0.0F);
      matrices.mulPose(Axis.YP.rotationDegrees(spin));
      matrices.scale(s, s, s);
      submitFigurine(mod.style.getSelected(), skin, matrices, queue, light, OverlayTexture.NO_OVERLAY);
      matrices.popPose();
      return true;
   }

   public static boolean renderThirdPerson(
      AvatarRenderState state,
      ItemStack stack,
      HumanoidArm arm,
      PoseStack matrices,
      SubmitNodeCollector queue,
      int light
   ) {
      if (stack == null || !stack.is(Items.TOTEM_OF_UNDYING)) {
         return false;
      }
      CustomTotem mod = CustomTotem.getInstance();
      if (mod == null || !mod.isEnabled() || !mod.showThirdPerson.isValue()) {
         return false;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.player == null || mc.level == null) {
         return false;
      }
      boolean isSelf = state.id == mc.player.getId();
      AbstractClientPlayer target = isSelf ? mc.player : (mc.level.getEntity(state.id) instanceof AbstractClientPlayer p ? p : null);
      if (target == null) {
         return false;
      }
      if (!isSelf && !FriendUtils.isFriend(target)) {
         return false;
      }

      float time = (float)((System.nanoTime() % 600_000_000_000L) * 1.0E-9);
      float bob = mod.bobbing.isValue() ? Mth.sin(time * 2.8F) * 0.015F : 0.0F;
      float s = 0.24F * mod.scale.getValue();
      Identifier skin = resolveSkin(mc, target);

      matrices.pushPose();
      // In ItemInHandLayer hand space, -Z is forward out of palm and +Y points up
      matrices.translate(0.0F, 0.14F + bob, 0.06F);
      matrices.mulPose(Axis.XP.rotationDegrees(90.0F));
      matrices.mulPose(Axis.YP.rotationDegrees(arm == HumanoidArm.LEFT ? 18.0F : -18.0F));
      matrices.scale(s, s, s);
      submitFigurine(mod.style.getSelected(), skin, matrices, queue, light, OverlayTexture.NO_OVERLAY);
      matrices.popPose();
      return true;
   }

   private static Identifier resolveSkin(Minecraft mc, AbstractClientPlayer p) {
      try {
         if (p != null) {
            Identifier s = p.getSkin().body().texturePath();
            if (s != null) return s;
         }
         if (mc != null && mc.player != null) {
            Identifier s = mc.player.getSkin().body().texturePath();
            if (s != null) return s;
         }
      } catch (Throwable ignored) {
      }
      return STEVE_SKIN;
   }

   private static void submitFigurine(String style, Identifier skin, PoseStack matrices, SubmitNodeCollector queue, int light, int overlay) {
      if ("Мой скин".equals(style)) {
         queue.submitCustomGeometry(matrices, RenderTypes.entityCutoutNoCull(skin), (pose, vc) -> emitPlayerDoll(pose, vc, light, overlay));
         return;
      }
      int lit = LightTexture.pack(Math.max(10, LightTexture.block(light)), Math.max(10, LightTexture.sky(light)));
      int fullBright = LightTexture.FULL_BRIGHT;
      queue.submitCustomGeometry(matrices, RenderTypes.entityCutoutNoCull(whiteTex()), (pose, vc) -> {
         switch (style == null ? "Демонёнок" : style) {
            case "Ангелок" -> emitAngel(pose, vc, lit, fullBright, overlay);
            case "Котик" -> emitCatTotem(pose, vc, lit, fullBright, overlay);
            case "Дракончик" -> emitDragonTotem(pose, vc, lit, fullBright, overlay);
            default -> emitDemon(pose, vc, lit, fullBright, overlay);
         }
      });
   }

   private static void emitDemon(PoseStack.Pose p, VertexConsumer vc, int lit, int bright, int ov) {
      int skin = 0xFFA62626;
      int skinDark = 0xFF751616;
      int horn = 0xFF211418;
      int robe = 0xFF1E1822;
      int eye = 0xFFFF3838;
      // Feet & short legs
      emitBox(p, vc, -0.26F, -0.82F, -0.14F, -0.04F, -0.44F, 0.14F, skinDark, lit, ov);
      emitBox(p, vc, 0.04F, -0.82F, -0.14F, 0.26F, -0.44F, 0.14F, skinDark, lit, ov);
      // Torso with dark tunic
      emitBox(p, vc, -0.28F, -0.46F, -0.16F, 0.28F, 0.06F, 0.16F, robe, lit, ov);
      emitBox(p, vc, -0.12F, -0.34F, 0.15F, 0.12F, -0.02F, 0.19F, 0xFFCC2828, bright, ov); // glowing sigil
      // Mini arms
      emitBox(p, vc, -0.46F, -0.38F, -0.12F, -0.28F, 0.04F, 0.12F, skin, lit, ov);
      emitBox(p, vc, 0.28F, -0.38F, -0.12F, 0.46F, 0.04F, 0.12F, skin, lit, ov);
      // Big chibi head
      emitBox(p, vc, -0.38F, 0.06F, -0.34F, 0.38F, 0.78F, 0.34F, skin, lit, ov);
      // Curved dark horns
      emitBox(p, vc, -0.34F, 0.76F, -0.10F, -0.18F, 1.00F, 0.10F, horn, lit, ov);
      emitBox(p, vc, -0.42F, 0.96F, -0.14F, -0.24F, 1.18F, 0.04F, horn, lit, ov);
      emitBox(p, vc, 0.18F, 0.76F, -0.10F, 0.34F, 1.00F, 0.10F, horn, lit, ov);
      emitBox(p, vc, 0.24F, 0.96F, -0.14F, 0.42F, 1.18F, 0.04F, horn, lit, ov);
      // Glowing red eyes
      emitBox(p, vc, -0.28F, 0.34F, 0.33F, -0.08F, 0.50F, 0.39F, eye, bright, ov);
      emitBox(p, vc, 0.08F, 0.34F, 0.33F, 0.28F, 0.50F, 0.39F, eye, bright, ov);
      // Bat wings on back
      emitBox(p, vc, -0.82F, -0.18F, -0.24F, -0.28F, 0.18F, -0.16F, horn, lit, ov);
      emitBox(p, vc, 0.28F, -0.18F, -0.24F, 0.82F, 0.18F, -0.16F, horn, lit, ov);
      // Pointed tail
      emitBox(p, vc, -0.06F, -0.44F, -0.48F, 0.06F, -0.30F, -0.16F, skinDark, lit, ov);
      emitBox(p, vc, -0.11F, -0.34F, -0.60F, 0.11F, -0.16F, -0.44F, horn, lit, ov);
   }

   private static void emitAngel(PoseStack.Pose p, VertexConsumer vc, int lit, int bright, int ov) {
      int robe = 0xFFF4F6FB;
      int gold = 0xFFF4C430;
      int skin = 0xFFF7D5BC;
      int wing = 0xFFFFFFFF;
      // Robe body
      emitBox(p, vc, -0.30F, -0.78F, -0.20F, 0.30F, 0.06F, 0.20F, robe, lit, ov);
      emitBox(p, vc, -0.31F, -0.44F, -0.21F, 0.31F, -0.32F, 0.21F, gold, bright, ov);
      // Arms
      emitBox(p, vc, -0.46F, -0.36F, -0.12F, -0.28F, 0.04F, 0.12F, robe, lit, ov);
      emitBox(p, vc, 0.28F, -0.36F, -0.12F, 0.46F, 0.04F, 0.12F, robe, lit, ov);
      // Head + golden hair + cute eyes
      emitBox(p, vc, -0.36F, 0.06F, -0.32F, 0.36F, 0.74F, 0.32F, skin, lit, ov);
      emitBox(p, vc, -0.38F, 0.54F, -0.34F, 0.38F, 0.78F, 0.34F, gold, lit, ov);
      emitBox(p, vc, -0.24F, 0.32F, 0.31F, -0.10F, 0.44F, 0.36F, 0xFF38BDF8, bright, ov);
      emitBox(p, vc, 0.10F, 0.32F, 0.31F, 0.24F, 0.44F, 0.36F, 0xFF38BDF8, bright, ov);
      // Glowing halo ring
      emitBox(p, vc, -0.32F, 0.96F, -0.32F, 0.32F, 1.04F, -0.20F, gold, bright, ov);
      emitBox(p, vc, -0.32F, 0.96F, 0.20F, 0.32F, 1.04F, 0.32F, gold, bright, ov);
      emitBox(p, vc, -0.32F, 0.96F, -0.20F, -0.20F, 1.04F, 0.20F, gold, bright, ov);
      emitBox(p, vc, 0.20F, 0.96F, -0.20F, 0.32F, 1.04F, 0.20F, gold, bright, ov);
      // Feathered wings
      emitBox(p, vc, -0.84F, -0.20F, -0.26F, -0.28F, 0.26F, -0.18F, wing, lit, ov);
      emitBox(p, vc, 0.28F, -0.20F, -0.26F, 0.84F, 0.26F, -0.18F, wing, lit, ov);
   }

   private static void emitCatTotem(PoseStack.Pose p, VertexConsumer vc, int lit, int bright, int ov) {
      int fur = 0xFFE68C3A;
      int cream = 0xFFFFF0D8;
      int pink = 0xFFF5A9BC;
      emitBox(p, vc, -0.28F, -0.68F, -0.20F, 0.28F, 0.04F, 0.20F, fur, lit, ov);
      emitBox(p, vc, -0.20F, -0.58F, 0.16F, 0.20F, -0.06F, 0.23F, cream, lit, ov);
      emitBox(p, vc, -0.36F, 0.02F, -0.32F, 0.36F, 0.70F, 0.32F, fur, lit, ov);
      emitBox(p, vc, -0.32F, 0.68F, -0.12F, -0.12F, 0.96F, 0.10F, fur, lit, ov);
      emitBox(p, vc, 0.12F, 0.68F, -0.12F, 0.32F, 0.96F, 0.10F, fur, lit, ov);
      emitBox(p, vc, -0.28F, 0.72F, 0.06F, -0.16F, 0.88F, 0.13F, pink, lit, ov);
      emitBox(p, vc, 0.16F, 0.72F, 0.06F, 0.28F, 0.88F, 0.13F, pink, lit, ov);
      emitBox(p, vc, -0.24F, 0.30F, 0.31F, -0.08F, 0.44F, 0.36F, 0xFF4ADE80, bright, ov);
      emitBox(p, vc, 0.08F, 0.30F, 0.31F, 0.24F, 0.44F, 0.36F, 0xFF4ADE80, bright, ov);
      emitBox(p, vc, -0.06F, 0.20F, 0.32F, 0.06F, 0.28F, 0.37F, pink, lit, ov);
      emitBox(p, vc, -0.08F, -0.52F, -0.54F, 0.08F, -0.36F, -0.18F, fur, lit, ov);
      emitBox(p, vc, -0.08F, -0.38F, -0.60F, 0.08F, -0.04F, -0.44F, cream, lit, ov);
   }

   private static void emitDragonTotem(PoseStack.Pose p, VertexConsumer vc, int lit, int bright, int ov) {
      int green = 0xFF3ED69E;
      int dark = 0xFF28A878;
      int belly = 0xFF8EF5CF;
      int horn = 0xFFEFE3B4;
      emitBox(p, vc, -0.30F, -0.66F, -0.22F, 0.30F, 0.06F, 0.22F, dark, lit, ov);
      emitBox(p, vc, -0.20F, -0.58F, 0.18F, 0.20F, -0.02F, 0.25F, belly, lit, ov);
      emitBox(p, vc, -0.38F, 0.04F, -0.34F, 0.38F, 0.72F, 0.34F, green, lit, ov);
      emitBox(p, vc, -0.22F, 0.08F, 0.32F, 0.22F, 0.32F, 0.50F, 0xFF5AE8B5, lit, ov);
      emitBox(p, vc, -0.32F, 0.70F, -0.14F, -0.16F, 0.98F, 0.06F, horn, lit, ov);
      emitBox(p, vc, 0.16F, 0.70F, -0.14F, 0.32F, 0.98F, 0.06F, horn, lit, ov);
      emitBox(p, vc, -0.28F, 0.34F, 0.33F, -0.10F, 0.48F, 0.38F, 0xFFFFEA70, bright, ov);
      emitBox(p, vc, 0.10F, 0.34F, 0.33F, 0.28F, 0.48F, 0.38F, 0xFFFFEA70, bright, ov);
      emitBox(p, vc, -0.74F, -0.20F, -0.26F, -0.28F, 0.18F, -0.18F, 0xFF1E7E5B, lit, ov);
      emitBox(p, vc, 0.28F, -0.20F, -0.26F, 0.74F, 0.18F, -0.18F, 0xFF1E7E5B, lit, ov);
   }

   private static void emitPlayerDoll(PoseStack.Pose p, VertexConsumer vc, int light, int ov) {
      float u = 1.0F / 64.0F;
      // Legs
      emitSkinBox(p, vc, -0.24F, -0.82F, -0.12F, 0.0F, -0.12F, 0.12F, 0, 16, 4, 12, 4, u, light, ov);
      emitSkinBox(p, vc, 0.0F, -0.82F, -0.12F, 0.24F, -0.12F, 0.12F, 16, 48, 4, 12, 4, u, light, ov);
      // Body
      emitSkinBox(p, vc, -0.24F, -0.12F, -0.12F, 0.24F, 0.56F, 0.12F, 16, 16, 8, 12, 4, u, light, ov);
      // Arms
      emitSkinBox(p, vc, -0.46F, -0.06F, -0.11F, -0.24F, 0.54F, 0.11F, 40, 16, 4, 12, 4, u, light, ov);
      emitSkinBox(p, vc, 0.24F, -0.06F, -0.11F, 0.46F, 0.54F, 0.11F, 32, 48, 4, 12, 4, u, light, ov);
      // Head + hat layer
      emitSkinBox(p, vc, -0.32F, 0.56F, -0.32F, 0.32F, 1.20F, 0.32F, 0, 0, 8, 8, 8, u, light, ov);
      emitSkinBox(p, vc, -0.35F, 0.53F, -0.35F, 0.35F, 1.23F, 0.35F, 32, 0, 8, 8, 8, u, light, ov);
   }

   private static void emitSkinBox(
      PoseStack.Pose p, VertexConsumer vc,
      float x1, float y1, float z1, float x2, float y2, float z2,
      int u, int v, int w, int h, int d, float inv, int light, int ov
   ) {
      faceUv(p, vc, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, (u + d) * inv, (v + d + h) * inv, (u + d + w) * inv, (v + d) * inv, 0, 0, 1, 0xFFFFFFFF, light, ov);
      faceUv(p, vc, x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1, (u + d + w + d) * inv, (v + d + h) * inv, (u + d + w + d + w) * inv, (v + d) * inv, 0, 0, -1, 0xFFDDDDDD, light, ov);
      faceUv(p, vc, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, u * inv, (v + d + h) * inv, (u + d) * inv, (v + d) * inv, -1, 0, 0, 0xFFE6E6E6, light, ov);
      faceUv(p, vc, x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2, (u + d + w) * inv, (v + d + h) * inv, (u + d + w + d) * inv, (v + d) * inv, 1, 0, 0, 0xFFE6E6E6, light, ov);
      faceUv(p, vc, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, (u + d) * inv, v * inv, (u + d + w) * inv, (v + d) * inv, 0, 1, 0, 0xFFFFFFFF, light, ov);
      faceUv(p, vc, x1, y1, z2, x1, y1, z1, x2, y1, z1, x2, y1, z2, (u + d + w) * inv, (v + d) * inv, (u + d + w + w) * inv, v * inv, 0, -1, 0, 0xFFBBBBBB, light, ov);
   }

   private static void faceUv(
      PoseStack.Pose p, VertexConsumer vc,
      float ax, float ay, float az, float bx, float by, float bz,
      float cx, float cy, float cz, float dx, float dy, float dz,
      float u0, float v1, float u1, float v0,
      float nx, float ny, float nz, int argb, int light, int ov
   ) {
      vc.addVertex(p, ax, ay, az).setColor(argb).setUv(u0, v1).setOverlay(ov).setLight(light).setNormal(p, nx, ny, nz);
      vc.addVertex(p, bx, by, bz).setColor(argb).setUv(u1, v1).setOverlay(ov).setLight(light).setNormal(p, nx, ny, nz);
      vc.addVertex(p, cx, cy, cz).setColor(argb).setUv(u1, v0).setOverlay(ov).setLight(light).setNormal(p, nx, ny, nz);
      vc.addVertex(p, dx, dy, dz).setColor(argb).setUv(u0, v0).setOverlay(ov).setLight(light).setNormal(p, nx, ny, nz);
   }

   private static void emitBox(
      PoseStack.Pose p, VertexConsumer vc,
      float x1, float y1, float z1, float x2, float y2, float z2,
      int argb, int light, int ov
   ) {
      int cTop = shade(argb, 1.00F);
      int cBot = shade(argb, 0.65F);
      int cFB = shade(argb, 0.90F);
      int cLR = shade(argb, 0.82F);
      v(p, vc, x1, y2, z1, 0, 1, 0, cTop, light, ov);
      v(p, vc, x1, y2, z2, 0, 1, 0, cTop, light, ov);
      v(p, vc, x2, y2, z2, 0, 1, 0, cTop, light, ov);
      v(p, vc, x2, y2, z1, 0, 1, 0, cTop, light, ov);
      v(p, vc, x1, y1, z2, 0, -1, 0, cBot, light, ov);
      v(p, vc, x1, y1, z1, 0, -1, 0, cBot, light, ov);
      v(p, vc, x2, y1, z1, 0, -1, 0, cBot, light, ov);
      v(p, vc, x2, y1, z2, 0, -1, 0, cBot, light, ov);
      v(p, vc, x1, y1, z2, 0, 0, 1, cFB, light, ov);
      v(p, vc, x2, y1, z2, 0, 0, 1, cFB, light, ov);
      v(p, vc, x2, y2, z2, 0, 0, 1, cFB, light, ov);
      v(p, vc, x1, y2, z2, 0, 0, 1, cFB, light, ov);
      v(p, vc, x2, y1, z1, 0, 0, -1, cFB, light, ov);
      v(p, vc, x1, y1, z1, 0, 0, -1, cFB, light, ov);
      v(p, vc, x1, y2, z1, 0, 0, -1, cFB, light, ov);
      v(p, vc, x2, y2, z1, 0, 0, -1, cFB, light, ov);
      v(p, vc, x2, y1, z2, 1, 0, 0, cLR, light, ov);
      v(p, vc, x2, y1, z1, 1, 0, 0, cLR, light, ov);
      v(p, vc, x2, y2, z1, 1, 0, 0, cLR, light, ov);
      v(p, vc, x2, y2, z2, 1, 0, 0, cLR, light, ov);
      v(p, vc, x1, y1, z1, -1, 0, 0, cLR, light, ov);
      v(p, vc, x1, y1, z2, -1, 0, 0, cLR, light, ov);
      v(p, vc, x1, y2, z2, -1, 0, 0, cLR, light, ov);
      v(p, vc, x1, y2, z1, -1, 0, 0, cLR, light, ov);
   }

   private static void v(
      PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float nx, float ny, float nz, int argb, int light, int ov
   ) {
      vc.addVertex(p, x, y, z).setColor(argb).setUv(0.5F, 0.5F).setOverlay(ov).setLight(light).setNormal(p, nx, ny, nz);
   }

   private static int shade(int argb, float factor) {
      int a = (argb >>> 24) & 0xFF;
      int r = Math.min(255, Math.round(((argb >> 16) & 0xFF) * factor));
      int g = Math.min(255, Math.round(((argb >> 8) & 0xFF) * factor));
      int b = Math.min(255, Math.round((argb & 0xFF) * factor));
      return (a << 24) | (r << 16) | (g << 8) | b;
   }
}
