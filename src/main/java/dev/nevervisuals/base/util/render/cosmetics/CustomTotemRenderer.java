package dev.nevervisuals.base.util.render.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.features.modules.cosmetics.CustomTotem;
import dev.nevervisuals.implement.features.modules.visuals.stylehub.StyleHubModelResolver;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * High-detail static 3D Totem of Undying figurines.
 * - Zero bouncing, zero spinning, zero wobbling limbs.
 * - Uses entityCutout (proper backface culling) and real world lighting.
 * - Respects StyleHub custom talisman models and DataComponents.ITEM_MODEL overrides.
 */
public final class CustomTotemRenderer {
   private static final Map<String, Identifier> SKIN_CACHE = new ConcurrentHashMap<>();
   private static final Vector3f TMP_N = new Vector3f();

   private CustomTotemRenderer() {
   }

   /** Kept for binary compatibility with GameRendererMixin. */
   public static void onTotemPop() {
      // Intentionally static: no spin/bounce pop animation.
   }

   private static boolean shouldOverride(ItemStack stack) {
      if (stack == null || stack.isEmpty() || !stack.is(Items.TOTEM_OF_UNDYING)) {
         return false;
      }
      if (stack.has(DataComponents.ITEM_MODEL)) {
         return false;
      }
      try {
         ItemStack resolved = StyleHubModelResolver.applyRenderCopy(stack);
         if (resolved != stack && resolved.has(DataComponents.ITEM_MODEL)) {
            return false;
         }
      } catch (Throwable ignored) {
      }
      CustomTotem mod = CustomTotem.getInstance();
      return mod != null && mod.isEnabled();
   }

   public static boolean renderFirstPerson(
      LivingEntity entity,
      ItemStack stack,
      ItemDisplayContext mode,
      InteractionHand hand,
      PoseStack matrices,
      SubmitNodeCollector collector,
      int light
   ) {
      if (entity == null || !shouldOverride(stack) || collector == null) {
         return false;
      }
      CustomTotem mod = CustomTotem.getInstance();
      boolean isLeft = mode == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
         || (mode != ItemDisplayContext.FIRST_PERSON_RIGHT_HAND && hand == InteractionHand.OFF_HAND);
      float s = 0.56F * mod.scale.getValue();

      Identifier skinTex = null;
      boolean slim = false;
      if (entity instanceof AbstractClientPlayer p) {
         skinTex = p.getSkin().body().texturePath();
         slim = p.getSkin().model() == PlayerModelType.SLIM;
      }

      matrices.pushPose();
      // Completely steady resting angle in hand (no bob, no tilt, no spin)
      matrices.translate(0.0F, 0.04F, 0.02F);
      matrices.mulPose(Axis.YP.rotationDegrees(isLeft ? 20.0F : -20.0F));
      matrices.scale(s, s, s);
      submitDoll(skinTex, slim, mod, matrices, collector, light);
      matrices.popPose();
      return true;
   }

   public static boolean renderThirdPerson(
      AvatarRenderState avatar,
      ItemStack stack,
      HumanoidArm arm,
      PoseStack matrices,
      SubmitNodeCollector collector,
      int light
   ) {
      if (avatar == null || !shouldOverride(stack) || collector == null) {
         return false;
      }
      CustomTotem mod = CustomTotem.getInstance();
      if (!mod.showThirdPerson.isValue()) {
         return false;
      }
      float s = 0.42F * mod.scale.getValue();

      Identifier skinTex = null;
      boolean slim = false;
      if (avatar.skin != null) {
         skinTex = avatar.skin.body().texturePath();
         slim = avatar.skin.model() == PlayerModelType.SLIM;
      }

      matrices.pushPose();
      // Grounded steadily inside the player's fist
      matrices.translate(0.0F, 0.14F, 0.04F);
      matrices.mulPose(Axis.XP.rotationDegrees(90.0F));
      matrices.mulPose(Axis.YP.rotationDegrees(arm == HumanoidArm.LEFT ? 18.0F : -18.0F));
      matrices.scale(s, s, s);
      submitDoll(skinTex, slim, mod, matrices, collector, light);
      matrices.popPose();
      return true;
   }

   private static void submitDoll(Identifier skinTex, boolean slim, CustomTotem mod, PoseStack matrices, SubmitNodeCollector collector, int light) {
      String style = mod.style.getSelected();
      if (style == null) {
         style = "Мой скин";
      }

      if ("Мой скин".equals(style)) {
         if (skinTex != null) {
            final boolean isSlim = slim;
            RenderType rt = RenderTypes.entityCutout(skinTex);
            collector.submitCustomGeometry(matrices, rt, (pose, vc) -> emitPlayerFigurine(pose, vc, light, isSlim));
            return;
         }
         // Fall back to golden totem if entity has no player skin
         style = "Золотой тотем";
      }

      final String chosen = style;
      final int accent = HudStyleRenderer.getAccentColor();
      Identifier tex = getOrCreateTexture(chosen, chosen.equals("Орбита Never") ? accent : 0);
      if (tex == null) {
         return;
      }
      RenderType rt = RenderTypes.entityCutout(tex);
      collector.submitCustomGeometry(matrices, rt, (pose, vc) -> {
         switch (chosen) {
            case "Орбита Never" -> emitOrbitRelic(pose, vc, light);
            case "Кристалл" -> emitCrystalSpire(pose, vc, light);
            case "Котик" -> emitCatFigurine(pose, vc, light);
            default -> emitRoyalTotem(pose, vc, light);
         }
      });
   }

   // =========================================================================
   //  1. Мой скин — exact vanilla player proportions + full 2nd skin layer
   // =========================================================================
   private static void emitPlayerFigurine(PoseStack.Pose pose, VertexConsumer vc, int light, boolean slim) {
      float u = 1.0F / 16.0F; // 1 skin pixel
      float armW = slim ? 3.0F * u : 4.0F * u;
      int armTexW = slim ? 3 : 4;
      float armX = slim ? 5.5F * u : 6.0F * u;
      float out = 0.25F * u;

      // Legs (centered around Y = -0.35 -> total height ~2.0u * 16 = 32 -> scale 0.65 inside)
      PoseStack ps = new PoseStack();
      ps.scale(0.62F, 0.62F, 0.62F);
      ps.translate(0.0F, -0.58F, 0.0F);
      PoseStack.Pose base = ps.last();

      // Right leg (-X side)
      emitBox(pose, base, vc, -2.0F * u, 0.0F, 0.0F, 4.0F * u, 12.0F * u, 4.0F * u, 0, 16, 4, 12, 4, 0.0F, light, 0xFFFFFFFF);
      emitBox(pose, base, vc, -2.0F * u, 0.0F, 0.0F, 4.0F * u, 12.0F * u, 4.0F * u, 0, 32, 4, 12, 4, out, light, 0xFFFFFFFF);
      // Left leg (+X side)
      emitBox(pose, base, vc, 2.0F * u, 0.0F, 0.0F, 4.0F * u, 12.0F * u, 4.0F * u, 16, 48, 4, 12, 4, 0.0F, light, 0xFFFFFFFF);
      emitBox(pose, base, vc, 2.0F * u, 0.0F, 0.0F, 4.0F * u, 12.0F * u, 4.0F * u, 0, 48, 4, 12, 4, out, light, 0xFFFFFFFF);

      // Torso (8x12x4) + Jacket
      emitBox(pose, base, vc, 0.0F, 12.0F * u, 0.0F, 8.0F * u, 12.0F * u, 4.0F * u, 16, 16, 8, 12, 4, 0.0F, light, 0xFFFFFFFF);
      emitBox(pose, base, vc, 0.0F, 12.0F * u, 0.0F, 8.0F * u, 12.0F * u, 4.0F * u, 16, 32, 8, 12, 4, out, light, 0xFFFFFFFF);

      // Right arm (gentle calm angle outward)
      ps.pushPose();
      ps.translate(-armX, 23.0F * u, 0.0F);
      ps.mulPose(Axis.ZP.rotationDegrees(-6.0F));
      emitBox(pose, ps.last(), vc, 0.0F, -11.0F * u, 0.0F, armW, 12.0F * u, 4.0F * u, 40, 16, armTexW, 12, 4, 0.0F, light, 0xFFFFFFFF);
      emitBox(pose, ps.last(), vc, 0.0F, -11.0F * u, 0.0F, armW, 12.0F * u, 4.0F * u, 40, 32, armTexW, 12, 4, out, light, 0xFFFFFFFF);
      ps.popPose();

      // Left arm
      ps.pushPose();
      ps.translate(armX, 23.0F * u, 0.0F);
      ps.mulPose(Axis.ZP.rotationDegrees(6.0F));
      emitBox(pose, ps.last(), vc, 0.0F, -11.0F * u, 0.0F, armW, 12.0F * u, 4.0F * u, 32, 48, armTexW, 12, 4, 0.0F, light, 0xFFFFFFFF);
      emitBox(pose, ps.last(), vc, 0.0F, -11.0F * u, 0.0F, armW, 12.0F * u, 4.0F * u, 48, 48, armTexW, 12, 4, out, light, 0xFFFFFFFF);
      ps.popPose();

      // Head (8x8x8) + Hat layer
      emitBox(pose, base, vc, 0.0F, 24.0F * u, 0.0F, 8.0F * u, 8.0F * u, 8.0F * u, 0, 0, 8, 8, 8, 0.0F, light, 0xFFFFFFFF);
      emitBox(pose, base, vc, 0.0F, 24.0F * u, 0.0F, 8.0F * u, 8.0F * u, 8.0F * u, 32, 0, 8, 8, 8, 0.45F * u, light, 0xFFFFFFFF);
   }

   // =========================================================================
   //  2. Золотой тотем — sculpted Royal Totem of Undying with tiered wings
   // =========================================================================
   private static void emitRoyalTotem(PoseStack.Pose pose, VertexConsumer vc, int light) {
      PoseStack ps = new PoseStack();
      ps.translate(0.0F, -0.45F, 0.0F);
      PoseStack.Pose b = ps.last();

      // Pedestal / lower robe base (beveled)
      emitBox(pose, b, vc, 0.0F, 0.0F, 0.0F, 0.34F, 0.14F, 0.24F, 0, 48, 6, 3, 4, 0.0F, light, 0xFFFFFFFF);
      emitBox(pose, b, vc, 0.0F, 0.14F, 0.0F, 0.44F, 0.42F, 0.26F, 0, 16, 8, 8, 4, 0.0F, light, 0xFFFFFFFF);
      // Chest emblem collar
      emitBox(pose, b, vc, 0.0F, 0.48F, 0.01F, 0.48F, 0.10F, 0.28F, 28, 16, 8, 2, 4, 0.0F, light, 0xFFFFFFFF);

      // Ceremonial folded arms (angled cleanly)
      for (int s = -1; s <= 1; s += 2) {
         ps.pushPose();
         ps.translate(s * 0.26F, 0.44F, 0.06F);
         ps.mulPose(Axis.ZP.rotationDegrees(s * -24.0F));
         emitBox(pose, ps.last(), vc, 0.0F, -0.18F, 0.0F, 0.14F, 0.26F, 0.16F, 40, 24, 3, 5, 3, 0.0F, light, 0xFFFFFFFF);
         ps.popPose();
      }

      // Sculpted tiered feather wings (3 stepped feathers per side — crisp, never flat slabs)
      for (int s = -1; s <= 1; s += 2) {
         ps.pushPose();
         ps.translate(s * 0.22F, 0.48F, -0.04F);
         ps.mulPose(Axis.YP.rotationDegrees(s * -14.0F));
         emitBox(pose, ps.last(), vc, s * 0.20F, 0.06F, 0.0F, 0.36F, 0.12F, 0.06F, 0, 34, 8, 3, 2, 0.0F, light, 0xFFFFFFFF);
         emitBox(pose, ps.last(), vc, s * 0.16F, -0.06F, 0.0F, 0.28F, 0.11F, 0.055F, 0, 40, 6, 3, 2, 0.0F, light, 0xFFFFFFFF);
         emitBox(pose, ps.last(), vc, s * 0.11F, -0.17F, 0.0F, 0.20F, 0.10F, 0.05F, 0, 40, 6, 3, 2, 0.0F, light, 0xFFFFFFFF);
         ps.popPose();
      }

      // Head with emerald eyes baked cleanly into texture (zero Z-fighting!)
      emitBox(pose, b, vc, 0.0F, 0.58F, 0.0F, 0.52F, 0.46F, 0.34F, 0, 0, 10, 8, 6, 0.0F, light, 0xFFFFFFFF);
      // Carved nose ridge & brow crown
      emitBox(pose, b, vc, 0.0F, 0.68F, 0.19F, 0.12F, 0.14F, 0.08F, 36, 0, 2, 3, 2, 0.0F, light, 0xFFFFFFFF);
      emitBox(pose, b, vc, 0.0F, 1.03F, 0.0F, 0.38F, 0.08F, 0.22F, 28, 16, 8, 2, 4, 0.0F, light, 0xFFFFFFFF);
      emitBox(pose, b, vc, 0.0F, 1.11F, 0.0F, 0.16F, 0.08F, 0.14F, 36, 8, 4, 2, 2, 0.0F, light, 0xFFFFFFFF);
   }

   // =========================================================================
   //  3. Орбита Never — sleek sculpted obsidian & accent-gem NeverVisuals relic
   // =========================================================================
   private static void emitOrbitRelic(PoseStack.Pose pose, VertexConsumer vc, int light) {
      PoseStack ps = new PoseStack();
      ps.translate(0.0F, 0.04F, 0.0F);

      // Sleek obsidian base pedestal
      emitBox(pose, ps.last(), vc, 0.0F, -0.44F, 0.0F, 0.38F, 0.10F, 0.26F, 0, 0, 8, 2, 6, 0.0F, light, 0xFFFFFFFF);
      emitBox(pose, ps.last(), vc, 0.0F, -0.34F, 0.0F, 0.18F, 0.08F, 0.14F, 0, 0, 4, 2, 4, 0.0F, light, 0xFFFFFFFF);

      // Twin sculpted curved orbital blades around center gem
      for (int s = -1; s <= 1; s += 2) {
         ps.pushPose();
         ps.mulPose(Axis.ZP.rotationDegrees(s * 34.0F));
         emitBox(pose, ps.last(), vc, s * 0.30F, -0.02F, 0.0F, 0.12F, 0.42F, 0.09F, 32, 0, 4, 8, 2, 0.0F, light, 0xFFFFFFFF);
         emitBox(pose, ps.last(), vc, s * 0.22F, 0.24F, 0.0F, 0.22F, 0.10F, 0.08F, 32, 0, 4, 2, 2, 0.0F, light, 0xFFFFFFFF);
         emitBox(pose, ps.last(), vc, s * 0.22F, -0.26F, 0.0F, 0.22F, 0.10F, 0.08F, 32, 0, 4, 2, 2, 0.0F, light, 0xFFFFFFFF);
         ps.popPose();
      }

      // Faceted inner diamond core in accent color
      ps.pushPose();
      ps.mulPose(Axis.ZP.rotationDegrees(45.0F));
      ps.mulPose(Axis.YP.rotationDegrees(45.0F));
      emitBox(pose, ps.last(), vc, 0.0F, -0.14F, 0.0F, 0.28F, 0.28F, 0.28F, 0, 32, 6, 6, 6, 0.0F, light, 0xFFFFFFFF);
      ps.popPose();
   }

   // =========================================================================
   //  4. Кристалл — faceted obsidian-gold crystal spire (static)
   // =========================================================================
   private static void emitCrystalSpire(PoseStack.Pose pose, VertexConsumer vc, int light) {
      PoseStack ps = new PoseStack();
      ps.translate(0.0F, -0.42F, 0.0F);
      PoseStack.Pose b = ps.last();

      // Golden octagonal base collar
      emitBox(pose, b, vc, 0.0F, 0.0F, 0.0F, 0.38F, 0.10F, 0.38F, 0, 32, 8, 2, 8, 0.0F, light, 0xFFFFFFFF);
      ps.pushPose();
      ps.mulPose(Axis.YP.rotationDegrees(45.0F));
      emitBox(pose, ps.last(), vc, 0.0F, 0.02F, 0.0F, 0.36F, 0.09F, 0.36F, 0, 32, 8, 2, 8, 0.0F, light, 0xFFFFFFFF);
      ps.popPose();

      // Tall central crystal prism + angled cross facet
      emitBox(pose, b, vc, 0.0F, 0.10F, 0.0F, 0.28F, 0.62F, 0.28F, 0, 0, 6, 12, 6, 0.0F, light, 0xFFFFFFFF);
      ps.pushPose();
      ps.mulPose(Axis.YP.rotationDegrees(45.0F));
      emitBox(pose, ps.last(), vc, 0.0F, 0.14F, 0.0F, 0.25F, 0.54F, 0.25F, 0, 0, 6, 12, 6, 0.0F, light, 0xFFFFFFFF);
      ps.popPose();
      // Tapered crystal tip
      emitBox(pose, b, vc, 0.0F, 0.72F, 0.0F, 0.18F, 0.16F, 0.18F, 0, 0, 6, 4, 6, 0.0F, light, 0xFFFFFFFF);
      emitBox(pose, b, vc, 0.0F, 0.88F, 0.0F, 0.10F, 0.12F, 0.10F, 32, 0, 4, 4, 4, 0.0F, light, 0xFFFFFFFF);

      // Twin side crystal shards
      for (int s = -1; s <= 1; s += 2) {
         ps.pushPose();
         ps.translate(s * 0.22F, 0.08F, 0.0F);
         ps.mulPose(Axis.ZP.rotationDegrees(s * -20.0F));
         emitBox(pose, ps.last(), vc, 0.0F, 0.0F, 0.0F, 0.13F, 0.38F, 0.13F, 0, 0, 4, 8, 4, 0.0F, light, 0xFFFFFFFF);
         ps.popPose();
      }
   }

   // =========================================================================
   //  5. Котик — clean pixel-art chibi cat figurine (zero Z-fighting overlays)
   // =========================================================================
   private static void emitCatFigurine(PoseStack.Pose pose, VertexConsumer vc, int light) {
      PoseStack ps = new PoseStack();
      ps.translate(0.0F, -0.44F, 0.0F);
      PoseStack.Pose b = ps.last();

      // Paws
      emitBox(pose, b, vc, -0.14F, 0.0F, 0.06F, 0.16F, 0.12F, 0.18F, 32, 24, 3, 3, 3, 0.0F, light, 0xFFFFFFFF);
      emitBox(pose, b, vc, 0.14F, 0.0F, 0.06F, 0.16F, 0.12F, 0.18F, 32, 24, 3, 3, 3, 0.0F, light, 0xFFFFFFFF);
      // Body + gold bell collar
      emitBox(pose, b, vc, 0.0F, 0.08F, -0.02F, 0.42F, 0.38F, 0.32F, 0, 16, 8, 8, 6, 0.0F, light, 0xFFFFFFFF);
      emitBox(pose, b, vc, 0.0F, 0.42F, 0.0F, 0.44F, 0.07F, 0.34F, 0, 44, 8, 2, 6, 0.0F, light, 0xFFFFFFFF);
      emitBox(pose, b, vc, 0.0F, 0.38F, 0.19F, 0.10F, 0.10F, 0.06F, 36, 44, 2, 2, 2, 0.0F, light, 0xFFFFFFFF);
      // Head + muzzle + ears
      emitBox(pose, b, vc, 0.0F, 0.49F, 0.02F, 0.56F, 0.46F, 0.44F, 0, 0, 10, 8, 8, 0.0F, light, 0xFFFFFFFF);
      emitBox(pose, b, vc, 0.0F, 0.52F, 0.25F, 0.22F, 0.14F, 0.07F, 36, 0, 4, 3, 2, 0.0F, light, 0xFFFFFFFF);
      for (int s = -1; s <= 1; s += 2) {
         emitBox(pose, b, vc, s * 0.19F, 0.94F, 0.02F, 0.14F, 0.15F, 0.10F, 36, 12, 3, 3, 2, 0.0F, light, 0xFFFFFFFF);
      }
      // Curved tail (static)
      ps.pushPose();
      ps.translate(0.0F, 0.14F, -0.20F);
      ps.mulPose(Axis.XP.rotationDegrees(-32.0F));
      emitBox(pose, ps.last(), vc, 0.0F, 0.0F, 0.0F, 0.10F, 0.36F, 0.10F, 40, 24, 2, 6, 2, 0.0F, light, 0xFFFFFFFF);
      ps.popPose();
   }

   // =========================================================================
   //  Box emitter with proper standard Minecraft UV net & outward normals
   // =========================================================================
   private static void emitBox(
      PoseStack.Pose outerPose,
      PoseStack.Pose localPose,
      VertexConsumer vc,
      float cx, float minY, float cz,
      float w, float h, float d,
      int u, int v, int tw, int th, int td,
      float inflate,
      int light, int color
   ) {
      float x0 = cx - w * 0.5F - inflate;
      float x1 = cx + w * 0.5F + inflate;
      float y0 = minY - inflate;
      float y1 = minY + h + inflate;
      float z0 = cz - d * 0.5F - inflate;
      float z1 = cz + d * 0.5F + inflate;

      Matrix4f m = new Matrix4f(outerPose.pose()).mul(localPose.pose());
      float inv = 1.0F / 64.0F;

      // Top (+Y)
      quad(m, outerPose, vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0,
         (u + td) * inv, v * inv, (u + td + tw) * inv, (v + td) * inv, 0, 1, 0, light, color);
      // Bottom (-Y)
      quad(m, outerPose, vc, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1,
         (u + td + tw) * inv, v * inv, (u + td + tw * 2) * inv, (v + td) * inv, 0, -1, 0, light, color);
      // Front (+Z)
      quad(m, outerPose, vc, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1,
         (u + td) * inv, (v + td) * inv, (u + td + tw) * inv, (v + td + th) * inv, 0, 0, 1, light, color);
      // Back (-Z)
      quad(m, outerPose, vc, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0,
         (u + td * 2 + tw) * inv, (v + td) * inv, (u + td * 2 + tw * 2) * inv, (v + td + th) * inv, 0, 0, -1, light, color);
      // Right (+X)
      quad(m, outerPose, vc, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0,
         (u + td + tw) * inv, (v + td) * inv, (u + td * 2 + tw) * inv, (v + td + th) * inv, 1, 0, 0, light, color);
      // Left (-X)
      quad(m, outerPose, vc, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1,
         u * inv, (v + td) * inv, (u + td) * inv, (v + td + th) * inv, -1, 0, 0, light, color);
   }

   private static void quad(
      Matrix4f m, PoseStack.Pose normalPose, VertexConsumer vc,
      float x0, float y0, float z0,
      float x1, float y1, float z1,
      float x2, float y2, float z2,
      float x3, float y3, float z3,
      float u0, float v0, float u1, float v1,
      float nx, float ny, float nz,
      int light, int color
   ) {
      normalPose.transformNormal(nx, ny, nz, TMP_N);
      int a = (color >>> 24) & 0xFF;
      int r = (color >>> 16) & 0xFF;
      int g = (color >>> 8) & 0xFF;
      int b = color & 0xFF;
      vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(TMP_N.x, TMP_N.y, TMP_N.z);
      vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(TMP_N.x, TMP_N.y, TMP_N.z);
      vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(TMP_N.x, TMP_N.y, TMP_N.z);
      vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(TMP_N.x, TMP_N.y, TMP_N.z);
   }

   // =========================================================================
   //  Shaded 64x64 pixel-art texture generator (cached per style/accent)
   // =========================================================================
   private static Identifier getOrCreateTexture(String style, int accent) {
      String key = style + ":" + Integer.toHexString(accent & 0xFFFFFF);
      Identifier existing = SKIN_CACHE.get(key);
      if (existing != null) {
         return existing;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc == null) {
         return null;
      }
      NativeImage img = new NativeImage(NativeImage.Format.RGBA, 64, 64, false);
      for (int y = 0; y < 64; y++) {
         for (int x = 0; x < 64; x++) {
            img.setPixel(x, y, 0xFF000000);
         }
      }
      switch (style) {
         case "Орбита Never" -> paintOrbitTexture(img, accent != 0 ? accent : 0xFF669BFF);
         case "Кристалл" -> paintCrystalTexture(img);
         case "Котик" -> paintCatTexture(img);
         default -> paintRoyalTotemTexture(img);
      }
      DynamicTexture dt = new DynamicTexture(() -> "nv_totem_" + key, img);
      dt.upload();
      Identifier id = Identifier.fromNamespaceAndPath("nevervisuals", "dynamic/totem_" + Integer.toHexString(key.hashCode()));
      mc.getTextureManager().register(id, dt);
      SKIN_CACHE.put(key, id);
      return id;
   }

   private static void paintRoyalTotemTexture(NativeImage img) {
      int goldDark = 0xFF8C6214;
      int goldMid = 0xFFC99728;
      int gold = 0xFFF2C84B;
      int goldHi = 0xFFFFE68A;
      int emerald = 0xFF1CC96B;
      int emeraldHi = 0xFF7AF2A8;
      int bronze = 0xFF6B4810;

      // Head (0,0 10x8x6)
      fillShadedBox(img, 0, 0, 10, 8, 6, gold, goldHi, goldMid, goldDark);
      // Crisp emerald eyes baked right into front face (u+td=6, v+td=6, tw=10, th=8)
      put(img, 8, 9, emerald); put(img, 9, 9, emeraldHi);
      put(img, 8, 10, emerald); put(img, 9, 10, emerald);
      put(img, 12, 9, emeraldHi); put(img, 13, 9, emerald);
      put(img, 12, 10, emerald); put(img, 13, 10, emerald);
      // Brow shadow
      for (int x = 7; x < 15; x++) put(img, x, 8, bronze);
      // Body robe (0,16 8x8x4)
      fillShadedBox(img, 0, 16, 8, 8, 4, goldMid, gold, goldDark, bronze);
      // Collar trim (28,16 8x2x4)
      fillShadedBox(img, 28, 16, 8, 2, 4, goldHi, 0xFFFFF4B8, gold, goldMid);
      // Wings (0,34 & 0,40)
      fillShadedBox(img, 0, 34, 8, 3, 2, gold, goldHi, goldMid, goldDark);
      fillShadedBox(img, 0, 40, 6, 3, 2, goldMid, gold, goldDark, bronze);
      // Arms (40,24)
      fillShadedBox(img, 40, 24, 3, 5, 3, gold, goldHi, goldMid, goldDark);
      // Nose (36,0) & crown gem (36,8)
      fillShadedBox(img, 36, 0, 2, 3, 2, goldHi, 0xFFFFF2B0, gold, goldDark);
      fillShadedBox(img, 36, 8, 4, 2, 2, emerald, emeraldHi, 0xFF149E52, 0xFF0B6B36);
      // Pedestal (0,48)
      fillShadedBox(img, 0, 48, 6, 3, 4, bronze, goldDark, 0xFF4D320A, 0xFF332005);
   }

   private static void paintOrbitTexture(NativeImage img, int accent) {
      int a = 0xFF000000 | (accent & 0xFFFFFF);
      int aHi = blend(a, 0xFFFFFFFF, 0.45F);
      int aDk = blend(a, 0xFF000000, 0.35F);
      // Obsidian base
      fillShadedBox(img, 0, 0, 8, 2, 6, 0xFF181A24, 0xFF282C3D, 0xFF101219, 0xFF08090E);
      // Orbital blades
      fillShadedBox(img, 32, 0, 4, 8, 2, 0xFF1E2230, 0xFF363C52, 0xFF141620, 0xFF0C0D14);
      // Glowing accent core
      fillShadedBox(img, 0, 32, 6, 6, 6, a, aHi, aDk, blend(aDk, 0xFF000000, 0.3F));
   }

   private static void paintCrystalTexture(NativeImage img) {
      fillShadedBox(img, 0, 0, 6, 12, 6, 0xFF3CE0FF, 0xFFB8F7FF, 0xFF1BA3D4, 0xFF0F608A);
      fillShadedBox(img, 32, 0, 4, 4, 4, 0xFFA3F5FF, 0xFFFFFFFF, 0xFF52E0FF, 0xFF1D9EC9);
      fillShadedBox(img, 0, 32, 8, 2, 8, 0xFFD9A630, 0xFFFFE07A, 0xFFA8781C, 0xFF6B4A0E);
   }

   private static void paintCatTexture(NativeImage img) {
      int cream = 0xFFF2ECE1;
      int hi = 0xFFFFFFFF;
      int mid = 0xFFD9D0C1;
      int dark = 0xFFBFB4A3;
      int pink = 0xFFF29CB0;
      int eye = 0xFF1E242B;
      int gold = 0xFFF2C249;

      fillShadedBox(img, 0, 0, 10, 8, 8, cream, hi, mid, dark);
      // Cute dark eyes + white catchlight on front face (u+td=8, v+td=8)
      put(img, 10, 11, eye); put(img, 11, 11, eye); put(img, 10, 12, eye); put(img, 11, 12, eye);
      put(img, 10, 11, hi);
      put(img, 14, 11, eye); put(img, 15, 11, eye); put(img, 14, 12, eye); put(img, 15, 12, eye);
      put(img, 14, 11, hi);
      put(img, 12, 13, pink); put(img, 13, 13, pink);
      fillShadedBox(img, 36, 0, 4, 3, 2, hi, hi, cream, mid);
      fillShadedBox(img, 36, 12, 3, 3, 2, cream, hi, pink, mid);
      fillShadedBox(img, 0, 16, 8, 8, 6, cream, hi, mid, dark);
      fillShadedBox(img, 32, 24, 3, 3, 3, hi, hi, cream, mid);
      fillShadedBox(img, 40, 24, 2, 6, 2, mid, cream, dark, 0xFF9C9182);
      fillShadedBox(img, 0, 44, 8, 2, 6, 0xFFC93445, 0xFFE85668, 0xFF9E2130, 0xFF6E1420);
      fillShadedBox(img, 36, 44, 2, 2, 2, gold, 0xFFFFE58F, 0xFFC79522, 0xFF8C640F);
   }

   private static void fillShadedBox(NativeImage img, int u, int v, int tw, int th, int td, int base, int hi, int mid, int dark) {
      fillRect(img, u + td, v, tw, td, hi);                 // top
      fillRect(img, u + td + tw, v, tw, td, dark);          // bottom
      fillRect(img, u + td, v + td, tw, th, base);          // front
      fillRect(img, u + td * 2 + tw, v + td, tw, th, mid);  // back
      fillRect(img, u, v + td, td, th, mid);                // left
      fillRect(img, u + td + tw, v + td, td, th, dark);     // right
      // Subtle pixel bevel highlight on front top edge
      for (int x = u + td; x < u + td + tw; x++) {
         put(img, x, v + td, blend(base, hi, 0.35F));
      }
      // Subtle shadow along front bottom edge
      for (int x = u + td; x < u + td + tw; x++) {
         put(img, x, v + td + th - 1, blend(base, dark, 0.35F));
      }
   }

   private static void fillRect(NativeImage img, int x0, int y0, int w, int h, int argb) {
      for (int y = y0; y < y0 + h; y++) {
         for (int x = x0; x < x0 + w; x++) {
            put(img, x, y, argb);
         }
      }
   }

   private static void put(NativeImage img, int x, int y, int argb) {
      if (x >= 0 && x < 64 && y >= 0 && y < 64) {
         img.setPixel(x, y, argb);
      }
   }

   private static int blend(int c0, int c1, float t) {
      int r = (int)(((c0 >>> 16) & 0xFF) * (1.0F - t) + ((c1 >>> 16) & 0xFF) * t);
      int g = (int)(((c0 >>> 8) & 0xFF) * (1.0F - t) + ((c1 >>> 8) & 0xFF) * t);
      int b = (int)((c0 & 0xFF) * (1.0F - t) + (c1 & 0xFF) * t);
      return 0xFF000000 | (r << 16) | (g << 8) | b;
   }
}
