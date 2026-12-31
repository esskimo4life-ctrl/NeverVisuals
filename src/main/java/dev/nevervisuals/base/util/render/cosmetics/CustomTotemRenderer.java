package dev.nevervisuals.base.util.render.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.nevervisuals.api.repository.friend.FriendUtils;
import dev.nevervisuals.implement.features.modules.cosmetics.CustomTotem;
import java.util.HashMap;
import java.util.Map;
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
 * Renders sculpted, articulated 3D miniature Totem of Undying figurines with dedicated
 * procedurally painted 64x64 pixel-art DynamicTexture skins, expressive glossy eyes,
 * flapping multi-segment wings, swaying tails, glowing emissive accents, and full
 * 2-layer base+overlay player skin dolls for "Мой скин".
 */
public final class CustomTotemRenderer {
   private static final Identifier STEVE_SKIN = Identifier.fromNamespaceAndPath("minecraft", "textures/entity/player/wide/steve.png");
   private static final Identifier WHITE_ID = Identifier.fromNamespaceAndPath("nevervisuals", "dynamic/totem_glow_white");
   private static final Map<String, Identifier> SKIN_CACHE = new HashMap<>();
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
            mc.getTextureManager().register(WHITE_ID, new DynamicTexture(() -> "nevervisuals_totem_glow", img));
            whiteRegistered = true;
         }
      }
      return WHITE_ID;
   }

   private static Identifier figurineTex(String key) {
      Identifier existing = SKIN_CACHE.get(key);
      if (existing != null) {
         return existing;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.getTextureManager() == null) {
         return whiteTex();
      }
      NativeImage img = new NativeImage(NativeImage.Format.RGBA, 64, 64, false);
      switch (key) {
         case "angel" -> paintAngelSkin(img);
         case "cat" -> paintCatSkin(img);
         case "dragon" -> paintDragonSkin(img);
         default -> paintDemonSkin(img);
      }
      Identifier id = Identifier.fromNamespaceAndPath("nevervisuals", "dynamic/totem_skin_" + key);
      mc.getTextureManager().register(id, new DynamicTexture(() -> "nevervisuals_totem_" + key, img));
      SKIN_CACHE.put(key, id);
      return id;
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
      float bob = mod.bobbing.isValue() ? Mth.sin(time * 2.6F) * 0.022F : 0.0F;
      float tiltZ = mod.bobbing.isValue() ? Mth.sin(time * 1.9F) * 3.0F : 0.0F;
      float spin = mod.spinSpeed.getValue() > 0.001F
         ? time * mod.spinSpeed.getValue() * 52.0F
         : (displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? 20.0F : -20.0F);
      float popBoost = 1.0F;
      if (mod.popEffect.isValue() && lastPopNanos > 0L) {
         float dt = (System.nanoTime() - lastPopNanos) * 1.0E-9F;
         if (dt >= 0.0F && dt < 0.85F) {
            float p = 1.0F - dt / 0.85F;
            spin += p * p * 540.0F;
            popBoost = 1.0F + Mth.sin(p * (float)Math.PI) * 0.36F;
         }
      }

      // Heroic framing right inside first-person hand without clipping bottom edge
      float s = 0.42F * mod.scale.getValue() * popBoost;
      Identifier skin = resolveSkin(mc, entity instanceof AbstractClientPlayer p ? p : null);

      matrices.pushPose();
      matrices.translate(0.0F, 0.06F + bob, 0.02F);
      matrices.mulPose(Axis.ZP.rotationDegrees(tiltZ));
      matrices.mulPose(Axis.YP.rotationDegrees(spin));
      matrices.scale(s, s, s);
      submitFigurine(mod.style.getSelected(), skin, matrices, queue, light, OverlayTexture.NO_OVERLAY, time);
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
      float bob = mod.bobbing.isValue() ? Mth.sin(time * 2.6F) * 0.015F : 0.0F;
      float s = 0.28F * mod.scale.getValue();
      Identifier skin = resolveSkin(mc, target);

      matrices.pushPose();
      matrices.translate(0.0F, 0.14F + bob, 0.05F);
      matrices.mulPose(Axis.XP.rotationDegrees(90.0F));
      matrices.mulPose(Axis.YP.rotationDegrees(arm == HumanoidArm.LEFT ? 18.0F : -18.0F));
      matrices.scale(s, s, s);
      submitFigurine(mod.style.getSelected(), skin, matrices, queue, light, OverlayTexture.NO_OVERLAY, time);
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

   private static void submitFigurine(String style, Identifier playerSkin, PoseStack matrices, SubmitNodeCollector queue, int light, int ov, float time) {
      int lit = LightTexture.pack(Math.max(11, LightTexture.block(light)), Math.max(11, LightTexture.sky(light)));
      int bright = LightTexture.FULL_BRIGHT;
      String st = style == null ? "Демонёнок" : style;

      if ("Мой скин".equals(st)) {
         queue.submitCustomGeometry(matrices, RenderTypes.entityCutoutNoCull(playerSkin), (pose, vc) -> {
            PoseStack local = copyPose(pose);
            emitPlayerDoll(local, vc, lit, ov, time);
         });
         queue.submitCustomGeometry(matrices, RenderTypes.entityTranslucentEmissive(whiteTex()), (pose, vc) -> emitOrbitSparkles(pose, vc, 0xFF38BDF8, 0xFFFFFFFF, time, bright, ov, 0.72F));
         return;
      }

      String key = switch (st) {
         case "Ангелок" -> "angel";
         case "Котик" -> "cat";
         case "Дракончик" -> "dragon";
         default -> "demon";
      };
      Identifier tex = figurineTex(key);

      // Textured sculpted 3D voxel pass (use snapshot PoseStack derived from captured pose!)
      queue.submitCustomGeometry(matrices, RenderTypes.entityCutoutNoCull(tex), (pose, vc) -> {
         PoseStack local = copyPose(pose);
         switch (key) {
            case "angel" -> emitAngel(vc, local, lit, ov, time);
            case "cat" -> emitCat(vc, local, lit, ov, time);
            case "dragon" -> emitDragon(vc, local, lit, ov, time);
            default -> emitDemon(vc, local, lit, ov, time);
         }
      });

      // Glowing emissive accents (eyes, halo, lava tips, crystal ridge, bell glint, sparkles)
      queue.submitCustomGeometry(matrices, RenderTypes.entityTranslucentEmissive(whiteTex()), (pose, vc) -> {
         switch (key) {
            case "angel" -> emitAngelGlow(pose, vc, bright, ov, time);
            case "cat" -> emitCatGlow(pose, vc, bright, ov, time);
            case "dragon" -> emitDragonGlow(pose, vc, bright, ov, time);
            default -> emitDemonGlow(pose, vc, bright, ov, time);
         }
      });
   }

   private static PoseStack copyPose(PoseStack.Pose pose) {
      PoseStack local = new PoseStack();
      local.last().pose().set(pose.pose());
      local.last().normal().set(pose.normal());
      return local;
   }

   // =========================================================================
   //  UV Layout inside our custom 64x64 pixel-art skins:
   //    Head (8x8x8)       at (0, 0)
   //    Torso (8x12x4)     at (16, 16)
   //    Arms (4x10x4)      at (40, 16)
   //    Legs (4x6x4)       at (0, 16)
   //    Wings (8x8x1)      at (0, 32)
   //    Extras/Tail/Horn   at (32, 32)  (4x4x4)
   //    Snout/Ears         at (0, 48)   (6x4x4)
   //    Accent trim tile   at (32, 48)  (8x8 solid shaded block)
   // =========================================================================

   // ---------------------- 1. DEMON FIGURINE ----------------------
   private static void emitDemon(VertexConsumer vc, PoseStack ms, int lit, int ov, float time) {
      float inv = 1.0F / 64.0F;
      float swing = Mth.sin(time * 2.6F) * 8.0F;
      float flap = 22.0F + Mth.sin(time * 4.4F) * 18.0F;
      float tailWag = Mth.sin(time * 3.1F) * 14.0F;

      // Short clawed legs
      emitSkinBox(ms.last(), vc, -0.24F, -0.82F, -0.13F, -0.04F, -0.44F, 0.13F, 0, 16, 4, 6, 4, inv, lit, ov);
      emitSkinBox(ms.last(), vc, 0.04F, -0.82F, -0.13F, 0.24F, -0.44F, 0.13F, 0, 16, 4, 6, 4, inv, lit, ov);

      // Torso with shaded crimson armor & gold belt
      emitSkinBox(ms.last(), vc, -0.27F, -0.46F, -0.16F, 0.27F, 0.08F, 0.16F, 16, 16, 8, 12, 4, inv, lit, ov);
      // Shoulder pauldrons
      emitSkinBox(ms.last(), vc, -0.34F, -0.02F, -0.18F, -0.21F, 0.12F, 0.18F, 32, 48, 4, 4, 4, inv, lit, ov);
      emitSkinBox(ms.last(), vc, 0.21F, -0.02F, -0.18F, 0.34F, 0.12F, 0.18F, 32, 48, 4, 4, 4, inv, lit, ov);

      // Articulated swinging arms
      for (int s : new int[]{-1, 1}) {
         ms.pushPose();
         ms.translate(s * 0.31F, 0.03F, 0.0F);
         ms.mulPose(Axis.XP.rotationDegrees(s * swing));
         ms.mulPose(Axis.ZP.rotationDegrees(-s * 8.0F));
         emitSkinBox(ms.last(), vc, -0.09F, -0.40F, -0.11F, 0.09F, 0.04F, 0.11F, 40, 16, 4, 10, 4, inv, lit, ov);
         ms.popPose();
      }

      // Big expressive chibi head
      emitSkinBox(ms.last(), vc, -0.37F, 0.08F, -0.33F, 0.37F, 0.80F, 0.33F, 0, 0, 8, 8, 8, inv, lit, ov);

      // Curved sculpted multi-segment obsidian horns
      for (int s : new int[]{-1, 1}) {
         ms.pushPose();
         ms.translate(s * 0.26F, 0.77F, -0.02F);
         ms.mulPose(Axis.ZP.rotationDegrees(-s * 18.0F));
         ms.mulPose(Axis.XP.rotationDegrees(-12.0F));
         emitSkinBox(ms.last(), vc, -0.075F, 0.0F, -0.075F, 0.075F, 0.22F, 0.075F, 32, 32, 4, 4, 4, inv, lit, ov);
         ms.translate(0.0F, 0.20F, -0.02F);
         ms.mulPose(Axis.ZP.rotationDegrees(-s * 24.0F));
         ms.mulPose(Axis.XP.rotationDegrees(-18.0F));
         emitSkinBox(ms.last(), vc, -0.055F, 0.0F, -0.055F, 0.055F, 0.20F, 0.055F, 32, 32, 4, 4, 4, inv, lit, ov);
         ms.popPose();
      }

      // Articulated flapping bat wings (inner + outer tapered panel)
      for (int s : new int[]{-1, 1}) {
         ms.pushPose();
         ms.translate(s * 0.20F, -0.02F, -0.17F);
         ms.mulPose(Axis.YP.rotationDegrees(-s * flap));
         ms.mulPose(Axis.ZP.rotationDegrees(s * 12.0F));
         float xA = s < 0 ? -0.44F : 0.0F;
         float xB = s < 0 ? 0.0F : 0.44F;
         emitSkinBox(ms.last(), vc, xA, -0.18F, -0.03F, xB, 0.24F, 0.03F, 0, 32, 8, 8, 1, inv, lit, ov);
         ms.translate(s * 0.42F, 0.04F, 0.0F);
         ms.mulPose(Axis.YP.rotationDegrees(-s * (flap * 0.55F)));
         float oxA = s < 0 ? -0.34F : 0.0F;
         float oxB = s < 0 ? 0.0F : 0.34F;
         emitSkinBox(ms.last(), vc, oxA, -0.24F, -0.025F, oxB, 0.20F, 0.025F, 0, 32, 8, 8, 1, inv, lit, ov);
         ms.popPose();
      }

      // Multi-segment swaying tail
      ms.pushPose();
      ms.translate(0.0F, -0.38F, -0.16F);
      ms.mulPose(Axis.YP.rotationDegrees(tailWag));
      emitSkinBox(ms.last(), vc, -0.055F, -0.055F, -0.24F, 0.055F, 0.055F, 0.0F, 32, 32, 4, 4, 4, inv, lit, ov);
      ms.translate(0.0F, 0.02F, -0.22F);
      ms.mulPose(Axis.YP.rotationDegrees(tailWag * 0.85F));
      ms.mulPose(Axis.XP.rotationDegrees(26.0F));
      emitSkinBox(ms.last(), vc, -0.045F, -0.045F, -0.22F, 0.045F, 0.045F, 0.0F, 32, 32, 4, 4, 4, inv, lit, ov);
      ms.popPose();
   }

   private static void emitDemonGlow(PoseStack.Pose p, VertexConsumer vc, int bright, int ov, float time) {
      float pulse = 0.72F + 0.28F * Mth.sin(time * 5.0F);
      // Glowing fiery amber-gold eyes (soft halo so painted irises & catchlights shine clearly)
      emitFlatColorBox(p, vc, -0.26F, 0.34F, 0.325F, -0.09F, 0.48F, 0.355F, withA(0xFFFFB020, 0.36F * pulse), bright, ov);
      emitFlatColorBox(p, vc, 0.09F, 0.34F, 0.325F, 0.26F, 0.48F, 0.355F, withA(0xFFFFB020, 0.36F * pulse), bright, ov);
      // Glowing chest core rune
      emitFlatColorBox(p, vc, -0.09F, -0.26F, 0.155F, 0.09F, -0.06F, 0.185F, withA(0xFFFF4D2E, 0.85F * pulse), bright, ov);
      // Fiery floating ember crown sparkles
      emitOrbitSparkles(p, vc, 0xFFFF6B2B, 0xFFFFE066, time, bright, ov, 0.68F);
   }

   // ---------------------- 2. ANGEL FIGURINE ----------------------
   private static void emitAngel(VertexConsumer vc, PoseStack ms, int lit, int ov, float time) {
      float inv = 1.0F / 64.0F;
      float swing = Mth.sin(time * 2.1F) * 6.0F;
      float flap = 18.0F + Mth.sin(time * 3.2F) * 14.0F;

      // Flowing ivory & gold-embroidered robe body
      emitSkinBox(ms.last(), vc, -0.29F, -0.80F, -0.19F, 0.29F, 0.08F, 0.19F, 16, 16, 8, 12, 4, inv, lit, ov);
      // Flared lower robe hem
      emitSkinBox(ms.last(), vc, -0.33F, -0.82F, -0.22F, 0.33F, -0.62F, 0.22F, 32, 48, 8, 4, 4, inv, lit, ov);

      // Sleeved articulated arms
      for (int s : new int[]{-1, 1}) {
         ms.pushPose();
         ms.translate(s * 0.32F, 0.03F, 0.0F);
         ms.mulPose(Axis.XP.rotationDegrees(s * swing));
         ms.mulPose(Axis.ZP.rotationDegrees(-s * 10.0F));
         emitSkinBox(ms.last(), vc, -0.085F, -0.38F, -0.10F, 0.085F, 0.04F, 0.10F, 40, 16, 4, 10, 4, inv, lit, ov);
         ms.popPose();
      }

      // Porcelain head + golden layered hair overlay
      emitSkinBox(ms.last(), vc, -0.35F, 0.08F, -0.31F, 0.35F, 0.78F, 0.31F, 0, 0, 8, 8, 8, inv, lit, ov);
      // Side hair curls
      emitSkinBox(ms.last(), vc, -0.38F, 0.20F, -0.24F, -0.30F, 0.76F, 0.18F, 32, 32, 4, 6, 4, inv, lit, ov);
      emitSkinBox(ms.last(), vc, 0.30F, 0.20F, -0.24F, 0.38F, 0.76F, 0.18F, 32, 32, 4, 6, 4, inv, lit, ov);

      // Articulated layered feathered wings
      for (int s : new int[]{-1, 1}) {
         ms.pushPose();
         ms.translate(s * 0.20F, 0.02F, -0.19F);
         ms.mulPose(Axis.YP.rotationDegrees(-s * flap));
         ms.mulPose(Axis.ZP.rotationDegrees(s * 10.0F));
         float xA = s < 0 ? -0.46F : 0.0F;
         float xB = s < 0 ? 0.0F : 0.46F;
         emitSkinBox(ms.last(), vc, xA, -0.16F, -0.03F, xB, 0.28F, 0.03F, 0, 32, 8, 8, 1, inv, lit, ov);
         ms.translate(s * 0.44F, 0.06F, 0.0F);
         ms.mulPose(Axis.YP.rotationDegrees(-s * (flap * 0.50F)));
         float oxA = s < 0 ? -0.36F : 0.0F;
         float oxB = s < 0 ? 0.0F : 0.36F;
         emitSkinBox(ms.last(), vc, oxA, -0.22F, -0.025F, oxB, 0.22F, 0.025F, 0, 32, 8, 8, 1, inv, lit, ov);
         ms.popPose();
      }
   }

   private static void emitAngelGlow(PoseStack.Pose p, VertexConsumer vc, int bright, int ov, float time) {
      float pulse = 0.80F + 0.20F * Mth.sin(time * 3.8F);
      float hy = 0.96F + Mth.sin(time * 2.5F) * 0.04F;
      // Radiant golden filigree halo ring
      int gold = withA(0xFFFFD84D, 0.92F * pulse);
      emitFlatColorBox(p, vc, -0.30F, hy, -0.30F, 0.30F, hy + 0.065F, -0.21F, gold, bright, ov);
      emitFlatColorBox(p, vc, -0.30F, hy, 0.21F, 0.30F, hy + 0.065F, 0.30F, gold, bright, ov);
      emitFlatColorBox(p, vc, -0.30F, hy, -0.21F, -0.21F, hy + 0.065F, 0.21F, gold, bright, ov);
      emitFlatColorBox(p, vc, 0.21F, hy, -0.21F, 0.30F, hy + 0.065F, 0.21F, gold, bright, ov);
      // Soft halo outer aura
      int aura = withA(0xFFFFF3B0, 0.36F * pulse);
      emitFlatColorBox(p, vc, -0.36F, hy - 0.02F, -0.36F, 0.36F, hy + 0.085F, -0.30F, aura, bright, ov);
      emitFlatColorBox(p, vc, -0.36F, hy - 0.02F, 0.30F, 0.36F, hy + 0.085F, 0.36F, aura, bright, ov);
      // Sky-blue luminous eye shimmer (translucent so painted irises remain crisp)
      emitFlatColorBox(p, vc, -0.24F, 0.34F, 0.305F, -0.10F, 0.46F, 0.330F, withA(0xFF7DD3FC, 0.34F), bright, ov);
      emitFlatColorBox(p, vc, 0.10F, 0.34F, 0.305F, 0.24F, 0.46F, 0.330F, withA(0xFF7DD3FC, 0.34F), bright, ov);
      emitOrbitSparkles(p, vc, 0xFFFDE047, 0xFFE0F2FE, time, bright, ov, 0.72F);
   }

   // ---------------------- 3. CAT FIGURINE ----------------------
   private static void emitCat(VertexConsumer vc, PoseStack ms, int lit, int ov, float time) {
      float inv = 1.0F / 64.0F;
      float wag = Mth.sin(time * 3.8F) * 18.0F;
      float earTwitch = Mth.sin(time * 5.2F) > 0.90F ? 8.0F : 0.0F;

      // Chunky paws
      emitSkinBox(ms.last(), vc, -0.24F, -0.76F, -0.14F, -0.05F, -0.44F, 0.16F, 0, 16, 4, 6, 4, inv, lit, ov);
      emitSkinBox(ms.last(), vc, 0.05F, -0.76F, -0.14F, 0.24F, -0.44F, 0.16F, 0, 16, 4, 6, 4, inv, lit, ov);

      // Torso with cream bib, tabby stripes & red collar
      emitSkinBox(ms.last(), vc, -0.27F, -0.48F, -0.19F, 0.27F, 0.06F, 0.19F, 16, 16, 8, 12, 4, inv, lit, ov);
      // Mini sitting arms
      emitSkinBox(ms.last(), vc, -0.37F, -0.36F, -0.10F, -0.25F, 0.02F, 0.12F, 40, 16, 4, 10, 4, inv, lit, ov);
      emitSkinBox(ms.last(), vc, 0.25F, -0.36F, -0.10F, 0.37F, 0.02F, 0.12F, 40, 16, 4, 10, 4, inv, lit, ov);

      // Big cute kawaii cat head
      emitSkinBox(ms.last(), vc, -0.36F, 0.06F, -0.32F, 0.36F, 0.74F, 0.32F, 0, 0, 8, 8, 8, inv, lit, ov);

      // Sculpted pointed ears with pink inner cavities
      for (int s : new int[]{-1, 1}) {
         ms.pushPose();
         ms.translate(s * 0.22F, 0.72F, 0.0F);
         ms.mulPose(Axis.ZP.rotationDegrees(-s * (8.0F + earTwitch)));
         emitSkinBox(ms.last(), vc, -0.11F, 0.0F, -0.09F, 0.11F, 0.24F, 0.09F, 0, 48, 6, 4, 4, inv, lit, ov);
         ms.popPose();
      }

      // Red collar & golden bell on chest
      emitSkinBox(ms.last(), vc, -0.29F, -0.02F, -0.21F, 0.29F, 0.07F, 0.21F, 32, 48, 8, 4, 4, inv, lit, ov);

      // Striped swaying cat tail
      ms.pushPose();
      ms.translate(0.0F, -0.40F, -0.19F);
      ms.mulPose(Axis.YP.rotationDegrees(wag));
      emitSkinBox(ms.last(), vc, -0.065F, -0.065F, -0.28F, 0.065F, 0.065F, 0.0F, 32, 32, 4, 4, 4, inv, lit, ov);
      ms.translate(0.0F, 0.02F, -0.26F);
      ms.mulPose(Axis.XP.rotationDegrees(55.0F));
      ms.mulPose(Axis.YP.rotationDegrees(wag * 0.65F));
      emitSkinBox(ms.last(), vc, -0.06F, -0.06F, -0.26F, 0.06F, 0.06F, 0.0F, 32, 32, 4, 4, 4, inv, lit, ov);
      ms.popPose();
   }

   private static void emitCatGlow(PoseStack.Pose p, VertexConsumer vc, int bright, int ov, float time) {
      float pulse = 0.82F + 0.18F * Mth.sin(time * 4.5F);
      // Shiny golden collar bell
      emitFlatColorBox(p, vc, -0.075F, -0.11F, 0.19F, 0.075F, 0.02F, 0.28F, withA(0xFFFFD84D, 0.96F), bright, ov);
      // Emerald glossy eye sparkle (subtle overlay preserving pixel highlights)
      emitFlatColorBox(p, vc, -0.23F, 0.32F, 0.315F, -0.09F, 0.46F, 0.338F, withA(0xFF4ADE80, 0.34F * pulse), bright, ov);
      emitFlatColorBox(p, vc, 0.09F, 0.32F, 0.315F, 0.23F, 0.46F, 0.338F, withA(0xFF4ADE80, 0.34F * pulse), bright, ov);
      emitOrbitSparkles(p, vc, 0xFFFDA4AF, 0xFFFFF1F2, time, bright, ov, 0.66F);
   }

   // ---------------------- 4. DRAGON FIGURINE ----------------------
   private static void emitDragon(VertexConsumer vc, PoseStack ms, int lit, int ov, float time) {
      float inv = 1.0F / 64.0F;
      float flap = 20.0F + Mth.sin(time * 4.0F) * 20.0F;
      float wag = Mth.sin(time * 2.8F) * 15.0F;

      // Clawed hind legs
      emitSkinBox(ms.last(), vc, -0.26F, -0.78F, -0.14F, -0.05F, -0.44F, 0.14F, 0, 16, 4, 6, 4, inv, lit, ov);
      emitSkinBox(ms.last(), vc, 0.05F, -0.78F, -0.14F, 0.26F, -0.44F, 0.14F, 0, 16, 4, 6, 4, inv, lit, ov);

      // Scaled torso with pale plated belly
      emitSkinBox(ms.last(), vc, -0.29F, -0.46F, -0.19F, 0.29F, 0.08F, 0.19F, 16, 16, 8, 12, 4, inv, lit, ov);
      // Small forearms
      emitSkinBox(ms.last(), vc, -0.41F, -0.34F, -0.08F, -0.27F, 0.02F, 0.12F, 40, 16, 4, 10, 4, inv, lit, ov);
      emitSkinBox(ms.last(), vc, 0.27F, -0.34F, -0.08F, 0.41F, 0.02F, 0.12F, 40, 16, 4, 10, 4, inv, lit, ov);

      // Sculpted dragon head + protruding 3D snout
      emitSkinBox(ms.last(), vc, -0.37F, 0.08F, -0.33F, 0.37F, 0.78F, 0.33F, 0, 0, 8, 8, 8, inv, lit, ov);
      emitSkinBox(ms.last(), vc, -0.22F, 0.12F, 0.30F, 0.22F, 0.38F, 0.56F, 0, 48, 6, 4, 4, inv, lit, ov);

      // Swept-back crystalline dragon horns
      for (int s : new int[]{-1, 1}) {
         ms.pushPose();
         ms.translate(s * 0.25F, 0.74F, -0.10F);
         ms.mulPose(Axis.XP.rotationDegrees(-28.0F));
         ms.mulPose(Axis.ZP.rotationDegrees(-s * 14.0F));
         emitSkinBox(ms.last(), vc, -0.075F, 0.0F, -0.075F, 0.075F, 0.30F, 0.075F, 32, 32, 4, 4, 4, inv, lit, ov);
         ms.popPose();
      }

      // Dorsal spine ridge plates down head & back
      emitSkinBox(ms.last(), vc, -0.055F, 0.76F, -0.16F, 0.055F, 0.90F, 0.12F, 32, 48, 4, 4, 4, inv, lit, ov);
      emitSkinBox(ms.last(), vc, -0.055F, 0.24F, -0.42F, 0.055F, 0.58F, -0.30F, 32, 48, 4, 4, 4, inv, lit, ov);
      emitSkinBox(ms.last(), vc, -0.05F, -0.32F, -0.28F, 0.05F, 0.02F, -0.17F, 32, 48, 4, 4, 4, inv, lit, ov);

      // Articulated dragon membrane wings
      for (int s : new int[]{-1, 1}) {
         ms.pushPose();
         ms.translate(s * 0.22F, 0.00F, -0.19F);
         ms.mulPose(Axis.YP.rotationDegrees(-s * flap));
         ms.mulPose(Axis.ZP.rotationDegrees(s * 14.0F));
         float xA = s < 0 ? -0.46F : 0.0F;
         float xB = s < 0 ? 0.0F : 0.46F;
         emitSkinBox(ms.last(), vc, xA, -0.18F, -0.03F, xB, 0.28F, 0.03F, 0, 32, 8, 8, 1, inv, lit, ov);
         ms.translate(s * 0.44F, 0.06F, 0.0F);
         ms.mulPose(Axis.YP.rotationDegrees(-s * (flap * 0.55F)));
         float oxA = s < 0 ? -0.36F : 0.0F;
         float oxB = s < 0 ? 0.0F : 0.36F;
         emitSkinBox(ms.last(), vc, oxA, -0.24F, -0.025F, oxB, 0.22F, 0.025F, 0, 32, 8, 8, 1, inv, lit, ov);
         ms.popPose();
      }

      // Multi-segment spiked tail
      ms.pushPose();
      ms.translate(0.0F, -0.38F, -0.19F);
      ms.mulPose(Axis.YP.rotationDegrees(wag));
      emitSkinBox(ms.last(), vc, -0.08F, -0.07F, -0.28F, 0.08F, 0.07F, 0.0F, 32, 32, 4, 4, 4, inv, lit, ov);
      ms.translate(0.0F, 0.02F, -0.26F);
      ms.mulPose(Axis.YP.rotationDegrees(wag * 0.8F));
      emitSkinBox(ms.last(), vc, -0.055F, -0.055F, -0.26F, 0.055F, 0.055F, 0.0F, 32, 32, 4, 4, 4, inv, lit, ov);
      ms.popPose();
   }

   private static void emitDragonGlow(PoseStack.Pose p, VertexConsumer vc, int bright, int ov, float time) {
      float pulse = 0.78F + 0.22F * Mth.sin(time * 4.8F);
      // Glowing magenta-cyan crystal eyes (translucent so painted slit pupils shine through)
      emitFlatColorBox(p, vc, -0.27F, 0.38F, 0.325F, -0.10F, 0.52F, 0.352F, withA(0xFF22D3EE, 0.38F * pulse), bright, ov);
      emitFlatColorBox(p, vc, 0.10F, 0.38F, 0.325F, 0.27F, 0.52F, 0.352F, withA(0xFF22D3EE, 0.38F * pulse), bright, ov);
      // Glowing dorsal crest runes
      emitFlatColorBox(p, vc, -0.04F, 0.80F, -0.14F, 0.04F, 0.92F, 0.08F, withA(0xFFE879F9, 0.85F * pulse), bright, ov);
      emitOrbitSparkles(p, vc, 0xFFC084FC, 0xFF67E8F9, time, bright, ov, 0.74F);
   }

   // ---------------------- 5. PLAYER SKIN DOLL (2-LAYER!) ----------------------
   private static void emitPlayerDoll(PoseStack ms, VertexConsumer vc, int light, int ov, float time) {
      float u = 1.0F / 64.0F;
      float swing = Mth.sin(time * 2.2F) * 8.0F;

      // Legs (base + pants overlay)
      emitSkinBox(ms.last(), vc, -0.24F, -0.82F, -0.12F, 0.0F, -0.12F, 0.12F, 0, 16, 4, 12, 4, u, light, ov);
      emitSkinBox(ms.last(), vc, -0.255F, -0.835F, -0.135F, 0.015F, -0.105F, 0.135F, 0, 32, 4, 12, 4, u, light, ov);
      emitSkinBox(ms.last(), vc, 0.0F, -0.82F, -0.12F, 0.24F, -0.12F, 0.12F, 16, 48, 4, 12, 4, u, light, ov);
      emitSkinBox(ms.last(), vc, -0.015F, -0.835F, -0.135F, 0.255F, -0.105F, 0.135F, 0, 48, 4, 12, 4, u, light, ov);

      // Torso (base + jacket overlay)
      emitSkinBox(ms.last(), vc, -0.24F, -0.12F, -0.12F, 0.24F, 0.56F, 0.12F, 16, 16, 8, 12, 4, u, light, ov);
      emitSkinBox(ms.last(), vc, -0.258F, -0.138F, -0.138F, 0.258F, 0.578F, 0.138F, 16, 32, 8, 12, 4, u, light, ov);

      // Articulated arms (base + sleeve overlay)
      ms.pushPose();
      ms.translate(-0.35F, 0.48F, 0.0F);
      ms.mulPose(Axis.XP.rotationDegrees(swing));
      emitSkinBox(ms.last(), vc, -0.11F, -0.54F, -0.11F, 0.11F, 0.06F, 0.11F, 40, 16, 4, 12, 4, u, light, ov);
      emitSkinBox(ms.last(), vc, -0.125F, -0.555F, -0.125F, 0.125F, 0.075F, 0.125F, 40, 32, 4, 12, 4, u, light, ov);
      ms.popPose();

      ms.pushPose();
      ms.translate(0.35F, 0.48F, 0.0F);
      ms.mulPose(Axis.XP.rotationDegrees(-swing));
      emitSkinBox(ms.last(), vc, -0.11F, -0.54F, -0.11F, 0.11F, 0.06F, 0.11F, 32, 48, 4, 12, 4, u, light, ov);
      emitSkinBox(ms.last(), vc, -0.125F, -0.555F, -0.125F, 0.125F, 0.075F, 0.125F, 48, 48, 4, 12, 4, u, light, ov);
      ms.popPose();

      // Head + full hat overlay
      emitSkinBox(ms.last(), vc, -0.32F, 0.56F, -0.32F, 0.32F, 1.20F, 0.32F, 0, 0, 8, 8, 8, u, light, ov);
      emitSkinBox(ms.last(), vc, -0.355F, 0.525F, -0.355F, 0.355F, 1.235F, 0.355F, 32, 0, 8, 8, 8, u, light, ov);
   }

   private static void emitOrbitSparkles(PoseStack.Pose p, VertexConsumer vc, int c1, int c2, float time, int bright, int ov, float rad) {
      for (int i = 0; i < 4; i++) {
         float ang = time * 2.4F + i * ((float)Math.PI * 0.5F);
         float ox = Mth.cos(ang) * rad;
         float oz = Mth.sin(ang) * rad;
         float oy = 0.05F + Mth.sin(time * 3.5F + i * 1.4F) * 0.38F;
         float sz = 0.040F + 0.018F * Mth.sin(time * 6.0F + i);
         int col = withA((i & 1) == 0 ? c1 : c2, 0.85F);
         emitFlatColorBox(p, vc, ox - sz, oy - sz, oz - sz, ox + sz, oy + sz, oz + sz, col, bright, ov);
      }
   }

   // =========================================================================
   //  Hand-crafted 64x64 pixel-art DynamicTexture skin painters
   // =========================================================================

   private static void paintDemonSkin(NativeImage img) {
      fill(img, 0, 0, 64, 64, 0xFF7A1419);
      // Head (0,0, 8,8,8) — deep crimson shaded skin with dark bangs
      paintBoxNet(img, 0, 0, 8, 8, 8, 0xFFB8242C, 0xFFD93B3B, 0xFF7D151B, 0xFF941B22);
      // Dark hair/brow band on forehead
      fill(img, 8, 8, 8, 2, 0xFF28121B);
      fill(img, 8, 10, 2, 1, 0xFF3E1824);
      fill(img, 14, 10, 2, 1, 0xFF3E1824);
      // Fierce glowing amber eyes with crisp white catchlight dots
      fill(img, 9, 11, 2, 2, 0xFFFFAE19);
      img.setPixel(9, 11, 0xFFFFFFE6);
      fill(img, 13, 11, 2, 2, 0xFFFFAE19);
      img.setPixel(13, 11, 0xFFFFFFE6);
      // Tiny smirking fangs
      img.setPixel(11, 14, 0xFF3B090E);
      img.setPixel(12, 14, 0xFF3B090E);
      img.setPixel(11, 15, 0xFFFFF5E6);
      // Torso (16,16, 8,12,4) — dark obsidian tunic with crimson core & gold belt
      paintBoxNet(img, 16, 16, 8, 12, 4, 0xFF2B1C2E, 0xFF3D2842, 0xFF1A101C, 0xFF231626);
      fill(img, 20, 26, 8, 2, 0xFFE6B430); // gold belt
      fill(img, 23, 26, 2, 2, 0xFFFFEA8A); // buckle
      fill(img, 22, 21, 4, 4, 0xFFCC2B2B); // chest sigil border
      fill(img, 23, 22, 2, 2, 0xFFFF8822); // ember core
      // Arms (40,16, 4,10,4)
      paintBoxNet(img, 40, 16, 4, 10, 4, 0xFFA82028, 0xFFBF2B34, 0xFF6B1218, 0xFF8C1920);
      fill(img, 44, 28, 4, 2, 0xFF2D1924); // dark wrist cuffs
      // Legs (0,16, 4,6,4)
      paintBoxNet(img, 0, 16, 4, 6, 4, 0xFF6B1218, 0xFF8C1920, 0xFF231015, 0xFF520D12);
      // Wings (0,32, 8,8,1) — tattered crimson-burgundy membrane with dark ribs
      paintBoxNet(img, 0, 32, 8, 8, 1, 0xFF6E111B, 0xFF991B29, 0xFF240C14, 0xFF420D16);
      fill(img, 1, 33, 8, 1, 0xFF240C14);
      fill(img, 1, 35, 6, 1, 0xFF240C14);
      fill(img, 2, 34, 5, 1, 0xFFCC2936);
      // Obsidian horn/tail texture (32,32, 4,4,4)
      paintBoxNet(img, 32, 32, 4, 4, 4, 0xFF24161F, 0xFF3E2634, 0xFF140B12, 0xFF1F121A);
      // Gold accent trim tile (32,48, 8,4,4)
      paintBoxNet(img, 32, 48, 8, 4, 4, 0xFF3B1A26, 0xFFD99B26, 0xFF1C0D12, 0xFF2E141E);
   }

   private static void paintAngelSkin(NativeImage img) {
      fill(img, 0, 0, 64, 64, 0xFFF2F5FA);
      // Porcelain head with soft golden hair crown & rosy cheeks
      paintBoxNet(img, 0, 0, 8, 8, 8, 0xFFFDE2CE, 0xFFF4C542, 0xFFE6BE9E, 0xFFE6C8AE);
      fill(img, 8, 8, 8, 3, 0xFFF5CA45); // golden bangs
      fill(img, 10, 10, 4, 1, 0xFFFDE2CE); // parted bangs
      fill(img, 16, 8, 16, 6, 0xFFE3B12E); // hair sides & back
      fill(img, 0, 8, 8, 5, 0xFFE3B12E);
      // Big sky-blue glossy eyes + sparkles
      fill(img, 9, 12, 2, 2, 0xFF38BDF8);
      img.setPixel(9, 12, 0xFFFFFFFF);
      img.setPixel(10, 13, 0xFF0284C7);
      fill(img, 13, 12, 2, 2, 0xFF38BDF8);
      img.setPixel(13, 12, 0xFFFFFFFF);
      img.setPixel(14, 13, 0xFF0284C7);
      // Soft blush
      img.setPixel(8, 14, 0xFFFBA8B5);
      img.setPixel(15, 14, 0xFFFBA8B5);
      // Pure ivory silk robe with royal gold sash & trim
      paintBoxNet(img, 16, 16, 8, 12, 4, 0xFFF8FAFC, 0xFFFFFFFF, 0xFFD8E0EC, 0xFFE6ECF5);
      fill(img, 20, 25, 8, 2, 0xFFF4C430); // gold sash
      fill(img, 23, 20, 2, 12, 0xFFF4C430); // vertical gold stole
      // Arms
      paintBoxNet(img, 40, 16, 4, 10, 4, 0xFFF2F6FC, 0xFFFFFFFF, 0xFFF5CEB3, 0xFFE2E8F0);
      // Feathered wings (0,32, 8,8,1) — soft white-to-sky-blue feather gradient
      paintBoxNet(img, 0, 32, 8, 8, 1, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFBAE6FD, 0xFFE0F2FE);
      for (int x = 1; x < 9; x += 2) {
         fill(img, x, 37, 1, 4, 0xFF93C5FD);
      }
      // Golden hair curl tile (32,32, 4,6,4)
      paintBoxNet(img, 32, 32, 4, 6, 4, 0xFFF2C138, 0xFFFFE066, 0xFFC7941A, 0xFFDFAD28);
      // Lower robe hem trim (32,48, 8,4,4)
      paintBoxNet(img, 32, 48, 8, 4, 4, 0xFFEEF2F8, 0xFFF4C430, 0xFFC9D5E8, 0xFFDCE4F0);
      fill(img, 36, 54, 8, 1, 0xFFF4C430);
   }

   private static void paintCatSkin(NativeImage img) {
      fill(img, 0, 0, 64, 64, 0xFFE88F3E);
      // Ginger tabby cat head with cream muzzle & stripes
      paintBoxNet(img, 0, 0, 8, 8, 8, 0xFFED9A46, 0xFFD67C29, 0xFFC26D21, 0xFFDE8735);
      // Forehead tabby stripes
      fill(img, 10, 8, 1, 2, 0xFFA65214);
      fill(img, 12, 8, 1, 2, 0xFFA65214);
      fill(img, 14, 8, 1, 2, 0xFFA65214);
      // Cream muzzle patch
      fill(img, 10, 13, 4, 3, 0xFFFFF3DF);
      // Cute emerald eyes with dual sparkles
      fill(img, 9, 11, 2, 2, 0xFF22C55E);
      img.setPixel(9, 11, 0xFFFFFFFF);
      img.setPixel(10, 12, 0xFF15803D);
      fill(img, 13, 11, 2, 2, 0xFF22C55E);
      img.setPixel(13, 11, 0xFFFFFFFF);
      img.setPixel(14, 12, 0xFF15803D);
      // Pink nose & :3 mouth
      img.setPixel(11, 13, 0xFFF472B6);
      img.setPixel(12, 13, 0xFFF472B6);
      img.setPixel(11, 14, 0xFF6B3A1E);
      img.setPixel(12, 14, 0xFF6B3A1E);
      // Torso with soft cream belly bib & tabby back stripes
      paintBoxNet(img, 16, 16, 8, 12, 4, 0xFFED9A46, 0xFFDE8735, 0xFFC26D21, 0xFFDC8230);
      fill(img, 22, 21, 4, 10, 0xFFFFF3DF); // white chest bib
      fill(img, 32, 22, 8, 1, 0xFFA65214); // back stripes
      fill(img, 32, 26, 8, 1, 0xFFA65214);
      // Striped paws & arms
      paintBoxNet(img, 40, 16, 4, 10, 4, 0xFFED9A46, 0xFFDE8735, 0xFFFFF3DF, 0xFFC26D21);
      fill(img, 44, 28, 4, 2, 0xFFFFF3DF); // white mittens
      paintBoxNet(img, 0, 16, 4, 6, 4, 0xFFED9A46, 0xFFDE8735, 0xFFFFF3DF, 0xFFC26D21);
      // Cat ears (0,48, 6,4,4) with pink inner ear
      paintBoxNet(img, 0, 48, 6, 4, 4, 0xFFED9A46, 0xFFD67C29, 0xFFC26D21, 0xFFDE8735);
      fill(img, 5, 53, 4, 2, 0xFFF9A8D4);
      // Tail stripes (32,32, 4,4,4)
      paintBoxNet(img, 32, 32, 4, 4, 4, 0xFFED9A46, 0xFFA65214, 0xFFFFF3DF, 0xFFD67C29);
      // Crimson collar (32,48, 8,4,4)
      paintBoxNet(img, 32, 48, 8, 4, 4, 0xFFDC2626, 0xFFEF4444, 0xFF991B1B, 0xFFB91C1C);
   }

   private static void paintDragonSkin(NativeImage img) {
      fill(img, 0, 0, 64, 64, 0xFF4C1D95);
      // Amethyst-violet scaled head with lighter lilac ridges
      paintBoxNet(img, 0, 0, 8, 8, 8, 0xFF6D28D9, 0xFF8B5CF6, 0xFF3B0764, 0xFF5B21B6);
      // Scale pixel texture
      for (int y = 8; y < 16; y += 2) {
         for (int x = 0; x < 32; x += 2) {
            if (((x + y) & 2) == 0) img.setPixel(x, y, 0xFF7C3AED);
         }
      }
      // Fierce glowing cyan-magenta eyes
      fill(img, 9, 11, 2, 2, 0xFF22D3EE);
      img.setPixel(9, 11, 0xFFFFFFFF);
      img.setPixel(10, 12, 0xFF0E7490);
      fill(img, 13, 11, 2, 2, 0xFF22D3EE);
      img.setPixel(13, 11, 0xFFFFFFFF);
      img.setPixel(14, 12, 0xFF0E7490);
      // Torso with plated lilac belly
      paintBoxNet(img, 16, 16, 8, 12, 4, 0xFF5B21B6, 0xFF7C3AED, 0xFF2E1065, 0xFF4C1D95);
      fill(img, 22, 20, 4, 12, 0xFFD8B4FE);
      for (int y = 22; y < 32; y += 3) {
         fill(img, 22, y, 4, 1, 0xFFA855F7);
      }
      // Arms & legs
      paintBoxNet(img, 40, 16, 4, 10, 4, 0xFF5B21B6, 0xFF7C3AED, 0xFF2E1065, 0xFF4C1D95);
      paintBoxNet(img, 0, 16, 4, 6, 4, 0xFF4C1D95, 0xFF6D28D9, 0xFF2E1065, 0xFF3B0764);
      // Glowing violet-magenta membrane wings (0,32, 8,8,1)
      paintBoxNet(img, 0, 32, 8, 8, 1, 0xFF7E22CE, 0xFFA855F7, 0xFF1E1B4B, 0xFF581C87);
      fill(img, 1, 33, 8, 1, 0xFF1E1B4B);
      fill(img, 2, 35, 6, 2, 0xFFC084FC);
      // Snout (0,48, 6,4,4) with nostrils & tiny fangs
      paintBoxNet(img, 0, 48, 6, 4, 4, 0xFF7C3AED, 0xFFA855F7, 0xFF4C1D95, 0xFF6D28D9);
      img.setPixel(5, 53, 0xFF1E1B4B);
      img.setPixel(8, 53, 0xFF1E1B4B);
      img.setPixel(5, 55, 0xFFF5F3FF);
      img.setPixel(8, 55, 0xFFF5F3FF);
      // Horns & tail (32,32, 4,4,4)
      paintBoxNet(img, 32, 32, 4, 4, 4, 0xFF3B0764, 0xFFC084FC, 0xFF1E1B4B, 0xFF2E1065);
      // Crystal dorsal plates (32,48, 4,4,4)
      paintBoxNet(img, 32, 48, 4, 4, 4, 0xFFE879F9, 0xFFF5D0FE, 0xFF86198F, 0xFFC026D3);
   }

   private static void paintBoxNet(NativeImage img, int u, int v, int w, int h, int d, int front, int top, int bot, int side) {
      fill(img, u + d, v, w, d, top);
      fill(img, u + d + w, v, w, d, bot);
      fill(img, u, v + d, d, h, side);
      fill(img, u + d, v + d, w, h, front);
      fill(img, u + d + w, v + d, d, h, side);
      fill(img, u + d + w + d, v + d, w, h, side);
   }

   private static void fill(NativeImage img, int x, int y, int w, int h, int argb) {
      for (int py = Math.max(0, y); py < Math.min(img.getHeight(), y + h); py++) {
         for (int px = Math.max(0, x); px < Math.min(img.getWidth(), x + w); px++) {
            img.setPixel(px, py, argb);
         }
      }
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

   private static void emitFlatColorBox(
      PoseStack.Pose p, VertexConsumer vc,
      float x1, float y1, float z1, float x2, float y2, float z2,
      int argb, int light, int ov
   ) {
      int cTop = argb;
      int cBot = shade(argb, 0.72F);
      int cFB = shade(argb, 0.92F);
      int cLR = shade(argb, 0.85F);
      faceUv(p, vc, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, 0, 0, 1, 1, 0, 1, 0, cTop, light, ov);
      faceUv(p, vc, x1, y1, z2, x1, y1, z1, x2, y1, z1, x2, y1, z2, 0, 0, 1, 1, 0, -1, 0, cBot, light, ov);
      faceUv(p, vc, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, 0, 0, 1, 1, 0, 0, 1, cFB, light, ov);
      faceUv(p, vc, x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1, 0, 0, 1, 1, 0, 0, -1, cFB, light, ov);
      faceUv(p, vc, x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2, 0, 0, 1, 1, 1, 0, 0, cLR, light, ov);
      faceUv(p, vc, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, 0, 0, 1, 1, -1, 0, 0, cLR, light, ov);
   }

   private static int withA(int rgb, float alpha) {
      int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
      return (a << 24) | (rgb & 0x00FFFFFF);
   }

   private static int shade(int argb, float factor) {
      int a = (argb >>> 24) & 0xFF;
      int r = Math.min(255, Math.round(((argb >> 16) & 0xFF) * factor));
      int g = Math.min(255, Math.round(((argb >> 8) & 0xFF) * factor));
      int b = Math.min(255, Math.round((argb & 0xFF) * factor));
      return (a << 24) | (r << 16) | (g << 8) | b;
   }
}
