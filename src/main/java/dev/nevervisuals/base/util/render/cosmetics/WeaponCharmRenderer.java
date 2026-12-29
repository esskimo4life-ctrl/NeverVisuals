package dev.nevervisuals.base.util.render.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.nevervisuals.implement.features.modules.cosmetics.WeaponCharms;
import dev.nevervisuals.implement.features.modules.cosmetics.WeaponCharms.WeaponType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * First-person 3D weapon charm renderer with damped spring-pendulum physics.
 * Supports swords, axes, bow, crossbow, mace, and trident (main hand + optional offhand).
 */
public final class WeaponCharmRenderer {
   private static final Identifier WHITE_ID = Identifier.fromNamespaceAndPath("nevervisuals", "dynamic/charm_white");
   private static volatile boolean whiteTextureRegistered = false;
   private static final Map<String, List<Box>> MESH_CACHE = new java.util.HashMap<>();
   private static final Map<InteractionHand, PendulumState> STATES = new EnumMap<>(InteractionHand.class);

   private static Identifier getWhiteTexture() {
      if (!whiteTextureRegistered) {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.getTextureManager() != null) {
            NativeImage img = new NativeImage(NativeImage.Format.RGBA, 1, 1, false);
            img.setPixel(0, 0, 0xFFFFFFFF);
            mc.getTextureManager().register(WHITE_ID, new DynamicTexture(() -> "nevervisuals_charm_white", img));
            whiteTextureRegistered = true;
         }
      }
      return WHITE_ID;
   }

   private static final class PendulumState {
      float angX;
      float angZ;
      float velX;
      float velZ;
      float lastYaw;
      float lastPitch;
      float lastSwing;
      long lastNanos;
      boolean init;
   }

   private record Box(float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
   }

   private WeaponCharmRenderer() {
   }

   public static void renderInHand(
      LivingEntity entity,
      ItemStack stack,
      ItemDisplayContext displayContext,
      InteractionHand hand,
      float swingProgress,
      PoseStack matrices,
      SubmitNodeCollector queue,
      int light
   ) {
      if (!(entity instanceof Player player)) {
         return;
      }
      if (displayContext != ItemDisplayContext.FIRST_PERSON_RIGHT_HAND && displayContext != ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
         return;
      }
      WeaponCharms mod = WeaponCharms.getInstance();
      if (mod == null || !mod.isEnabled()) {
         return;
      }
      if (hand == InteractionHand.OFF_HAND && !mod.showOffhand.isValue()) {
         return;
      }
      WeaponType type = mod.matchesWeapon(stack);
      if (type == null) {
         return;
      }

      boolean rightHand = displayContext == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
      float side = rightHand ? 1.0F : -1.0F;

      // Weapon-specific anchor offsets in first-person item space (raised into clear viewport)
      float ax;
      float ay;
      float az;
      switch (type) {
         case SWORD -> {
            ax = -0.07F * side;
            ay = 0.18F;
            az = 0.02F;
         }
         case AXE -> {
            ax = -0.05F * side;
            ay = 0.22F;
            az = 0.0F;
         }
         case BOW -> {
            float draw = player.isUsingItem() && player.getUsedItemHand() == hand
               ? Math.min(1.0F, player.getTicksUsingItem() / 20.0F) : 0.0F;
            ax = -0.03F * side;
            ay = 0.08F - draw * 0.02F;
            az = 0.04F;
         }
         case CROSSBOW -> {
            ax = 0.07F * side;
            ay = 0.10F;
            az = -0.08F;
         }
         case MACE -> {
            ax = -0.05F * side;
            ay = 0.22F;
            az = 0.0F;
         }
         case TRIDENT -> {
            ax = -0.05F * side;
            ay = 0.24F;
            az = 0.0F;
         }
         default -> {
            return;
         }
      }

      PendulumState st = STATES.computeIfAbsent(hand, h -> new PendulumState());
      updatePhysics(st, player, swingProgress, side, mod.swingPhysics.isValue());

      float s = mod.scale.getValue() * 0.115F;
      boolean showChain = mod.showChain.isValue();
      String charmName = mod.charm.getSelected();
      List<Box> boxes = MESH_CACHE.computeIfAbsent(charmName, WeaponCharmRenderer::buildCharmMesh);
      int lit = LightTexture.pack(Math.max(12, LightTexture.block(light)), Math.max(12, LightTexture.sky(light)));

      matrices.pushPose();
      matrices.translate(ax, ay, az);
      matrices.mulPose(Axis.XP.rotationDegrees(st.angX));
      matrices.mulPose(Axis.ZP.rotationDegrees(st.angZ));
      matrices.scale(s, s, s);

      final int overlay = OverlayTexture.NO_OVERLAY;
      queue.submitCustomGeometry(matrices, RenderTypes.entityCutoutNoCull(getWhiteTexture()), (pose, vc) -> {
         if (showChain) {
            emitChain(pose, vc, lit, overlay);
         }
         float dropY = showChain ? -0.85F : -0.25F;
         for (Box b : boxes) {
            emitBox(pose, vc, b.x1, b.y1 + dropY, b.z1, b.x2, b.y2 + dropY, b.z2, b.argb, lit, overlay);
         }
      });

      matrices.popPose();
   }

   private static void updatePhysics(PendulumState st, Player player, float swingProgress, float side, boolean enabled) {
      long now = System.nanoTime();
      if (!st.init) {
         st.init = true;
         st.lastYaw = player.getYRot();
         st.lastPitch = player.getXRot();
         st.lastSwing = swingProgress;
         st.lastNanos = now;
         return;
      }
      float dt = Mth.clamp((now - st.lastNanos) * 1.0E-9F, 0.001F, 0.05F);
      st.lastNanos = now;

      if (!enabled) {
         st.angX = 0.0F;
         st.angZ = 0.0F;
         st.velX = 0.0F;
         st.velZ = 0.0F;
         st.lastYaw = player.getYRot();
         st.lastPitch = player.getXRot();
         st.lastSwing = swingProgress;
         return;
      }

      float dYaw = Mth.wrapDegrees(player.getYRot() - st.lastYaw);
      float dPitch = player.getXRot() - st.lastPitch;
      float dSwing = swingProgress - st.lastSwing;
      st.lastYaw = player.getYRot();
      st.lastPitch = player.getXRot();
      st.lastSwing = swingProgress;

      Vec3 vel = player.getDeltaMovement();
      float horizSpeed = (float) Math.hypot(vel.x, vel.z);
      float timeSec = (now % 600_000_000_000L) * 1.0E-9F;

      // External impulses from camera turn, movement, jumping/falling, weapon swing, and subtle idle sway
      float targetX = Mth.clamp((float) (-vel.y * 55.0) + dPitch * 1.6F + (dSwing > 0.0F ? dSwing * 140.0F : 0.0F) + Mth.sin(timeSec * 2.1F) * 2.8F, -45.0F, 45.0F);
      float targetZ = Mth.clamp(dYaw * 1.8F + (horizSpeed * 42.0F * Mth.sin(timeSec * 7.5F) * side) + Mth.cos(timeSec * 1.7F) * 3.2F * side, -45.0F, 45.0F);

      float stiffness = 92.0F;
      float damping = 10.5F;
      st.velX += ((targetX - st.angX) * stiffness - st.velX * damping) * dt;
      st.velZ += ((targetZ - st.angZ) * stiffness - st.velZ * damping) * dt;
      st.angX = Mth.clamp(st.angX + st.velX * dt, -48.0F, 48.0F);
      st.angZ = Mth.clamp(st.angZ + st.velZ * dt, -48.0F, 48.0F);
   }

   private static void emitChain(PoseStack.Pose pose, VertexConsumer vc, int light, int overlay) {
      // Mounting ring at weapon anchor
      emitBox(pose, vc, -0.14F, -0.14F, -0.14F, 0.14F, 0.14F, 0.14F, 0xFF3A3F4B, light, overlay);
      // 3 alternating vertical links descending from y = -0.14 to y = -1.10
      emitBox(pose, vc, -0.07F, -0.46F, -0.05F, 0.07F, -0.14F, 0.05F, 0xFF555C6B, light, overlay);
      emitBox(pose, vc, -0.05F, -0.78F, -0.07F, 0.05F, -0.44F, 0.07F, 0xFF2B2F3A, light, overlay);
      emitBox(pose, vc, -0.07F, -1.10F, -0.05F, 0.07F, -0.76F, 0.05F, 0xFF555C6B, light, overlay);
      // Top hook connecting to charm
      emitBox(pose, vc, -0.09F, -1.26F, -0.09F, 0.09F, -1.06F, 0.09F, 0xFF3A3F4B, light, overlay);
   }

   private static List<Box> buildCharmMesh(String name) {
      List<Box> list = new ArrayList<>();
      String key = name == null ? "" : name.trim();
      switch (key) {
         case "Дракончик" -> {
            // Emerald-teal chibi dragon
            add(list, -0.34F, -0.40F, -0.28F, 0.34F, 0.16F, 0.28F, 0xFF26A678); // body
            add(list, -0.24F, -0.36F, 0.24F, 0.24F, 0.08F, 0.30F, 0xFF7CF2C6);  // belly
            add(list, -0.38F, 0.12F, -0.34F, 0.38F, 0.64F, 0.34F, 0xFF26A678);  // head
            add(list, -0.20F, 0.16F, 0.32F, 0.20F, 0.38F, 0.50F, 0xFF1E8762);   // snout
            add(list, -0.34F, 0.64F, -0.18F, -0.16F, 0.90F, 0.00F, 0xFFE8D49E); // left horn
            add(list, 0.16F, 0.64F, -0.18F, 0.34F, 0.90F, 0.00F, 0xFFE8D49E);   // right horn
            add(list, -0.29F, 0.36F, 0.33F, -0.11F, 0.50F, 0.37F, 0xFFFFF275);  // left eye
            add(list, 0.11F, 0.36F, 0.33F, 0.29F, 0.50F, 0.37F, 0xFFFFF275);    // right eye
            add(list, -0.24F, 0.38F, 0.36F, -0.16F, 0.46F, 0.39F, 0xFF16181D);  // pupil L
            add(list, 0.16F, 0.38F, 0.36F, 0.24F, 0.46F, 0.39F, 0xFF16181D);    // pupil R
            add(list, -0.60F, -0.18F, -0.22F, -0.34F, 0.12F, -0.02F, 0xFF186E50); // wing L
            add(list, 0.34F, -0.18F, -0.22F, 0.60F, 0.12F, -0.02F, 0xFF186E50);   // wing R
            add(list, -0.14F, -0.36F, -0.66F, 0.14F, -0.16F, -0.28F, 0xFF1E8762); // tail
            add(list, -0.30F, -0.58F, -0.14F, -0.10F, -0.40F, 0.16F, 0xFF1E8762); // foot L
            add(list, 0.10F, -0.58F, -0.14F, 0.30F, -0.40F, 0.16F, 0xFF1E8762);   // foot R
         }
         case "Лягушонок" -> {
            // Cute lime frog
            add(list, -0.42F, -0.36F, -0.34F, 0.42F, 0.24F, 0.34F, 0xFF67D94A); // body
            add(list, -0.30F, -0.32F, 0.30F, 0.30F, 0.08F, 0.38F, 0xFFBDF598);  // belly
            add(list, -0.38F, 0.22F, 0.04F, -0.12F, 0.46F, 0.30F, 0xFF67D94A);  // eye bump L
            add(list, 0.12F, 0.22F, 0.04F, 0.38F, 0.46F, 0.30F, 0xFF67D94A);    // eye bump R
            add(list, -0.34F, 0.28F, 0.26F, -0.16F, 0.42F, 0.33F, 0xFFFFFFFF);  // sclera L
            add(list, 0.16F, 0.28F, 0.26F, 0.34F, 0.42F, 0.33F, 0xFFFFFFFF);    // sclera R
            add(list, -0.29F, 0.31F, 0.32F, -0.21F, 0.39F, 0.35F, 0xFF16181D);  // pupil L
            add(list, 0.21F, 0.31F, 0.32F, 0.29F, 0.39F, 0.35F, 0xFF16181D);    // pupil R
            add(list, -0.38F, 0.02F, 0.33F, -0.22F, 0.14F, 0.37F, 0xFFFF8AA8);  // cheek L
            add(list, 0.22F, 0.02F, 0.33F, 0.38F, 0.14F, 0.37F, 0xFFFF8AA8);    // cheek R
            add(list, -0.50F, -0.44F, -0.22F, -0.34F, -0.20F, 0.20F, 0xFF4EB835); // leg L
            add(list, 0.34F, -0.44F, -0.22F, 0.50F, -0.20F, 0.20F, 0xFF4EB835);   // leg R
         }
         case "Слаймик" -> {
            // Minecraft slime charm
            add(list, -0.42F, -0.42F, -0.42F, 0.42F, 0.42F, 0.42F, 0xFF74E354); // outer cube
            add(list, -0.24F, -0.24F, -0.24F, 0.24F, 0.24F, 0.44F, 0xFF42A828); // core tint front
            add(list, -0.30F, 0.06F, 0.41F, -0.10F, 0.24F, 0.46F, 0xFF1A2E14);  // eye L
            add(list, 0.10F, 0.06F, 0.41F, 0.30F, 0.24F, 0.46F, 0xFF1A2E14);    // eye R
            add(list, -0.10F, -0.18F, 0.41F, 0.06F, -0.06F, 0.46F, 0xFF1A2E14); // mouth
            add(list, -0.36F, 0.26F, 0.26F, -0.16F, 0.44F, 0.44F, 0xFFD8FFD0);  // highlight 1
            add(list, 0.16F, -0.34F, 0.28F, 0.34F, -0.18F, 0.44F, 0xFFD8FFD0);  // highlight 2
         }
         case "Пряник" -> {
            // Gingerbread man
            add(list, -0.26F, -0.36F, -0.12F, 0.26F, 0.16F, 0.12F, 0xFFB8733A); // torso
            add(list, -0.24F, 0.16F, -0.14F, 0.24F, 0.58F, 0.14F, 0xFFB8733A);  // head
            add(list, -0.56F, -0.04F, -0.10F, -0.26F, 0.14F, 0.10F, 0xFFB8733A); // arm L
            add(list, 0.26F, -0.04F, -0.10F, 0.56F, 0.14F, 0.10F, 0xFFB8733A);   // arm R
            add(list, -0.24F, -0.66F, -0.10F, -0.04F, -0.36F, 0.10F, 0xFFB8733A); // leg L
            add(list, 0.04F, -0.66F, -0.10F, 0.24F, -0.36F, 0.10F, 0xFFB8733A);   // leg R
            // White icing accents
            add(list, -0.20F, 0.13F, -0.15F, 0.20F, 0.19F, 0.15F, 0xFFF6F6FA);
            add(list, -0.54F, -0.05F, -0.11F, -0.46F, 0.15F, 0.11F, 0xFFF6F6FA);
            add(list, 0.46F, -0.05F, -0.11F, 0.54F, 0.15F, 0.11F, 0xFFF6F6FA);
            add(list, -0.25F, -0.56F, -0.11F, -0.03F, -0.50F, 0.11F, 0xFFF6F6FA);
            add(list, 0.03F, -0.56F, -0.11F, 0.25F, -0.50F, 0.11F, 0xFFF6F6FA);
            // Face & buttons
            add(list, -0.16F, 0.36F, 0.13F, -0.06F, 0.46F, 0.17F, 0xFF291B12);
            add(list, 0.06F, 0.36F, 0.13F, 0.16F, 0.46F, 0.17F, 0xFF291B12);
            add(list, -0.14F, 0.24F, 0.13F, 0.14F, 0.30F, 0.17F, 0xFFF6F6FA);
            add(list, -0.08F, -0.02F, 0.11F, 0.08F, 0.10F, 0.16F, 0xFFE63946);
            add(list, -0.08F, -0.22F, 0.11F, 0.08F, -0.10F, 0.16F, 0xFF2EC460);
         }
         case "Ёлочный шар" -> {
            // Festive faceted ruby bauble
            add(list, -0.18F, 0.34F, -0.18F, 0.18F, 0.54F, 0.18F, 0xFFF4C430); // gold cap
            add(list, -0.08F, 0.54F, -0.08F, 0.08F, 0.66F, 0.08F, 0xFFFFD166); // gold loop
            add(list, -0.34F, -0.44F, -0.34F, 0.34F, 0.34F, 0.34F, 0xFFD62839); // main core
            add(list, -0.44F, -0.30F, -0.30F, 0.44F, 0.20F, 0.30F, 0xFFD62839); // bevel X
            add(list, -0.30F, -0.30F, -0.44F, 0.30F, 0.20F, 0.44F, 0xFFB51D2C); // bevel Z
            add(list, -0.24F, -0.52F, -0.24F, 0.24F, 0.40F, 0.24F, 0xFFB51D2C); // bevel Y
            add(list, -0.45F, -0.08F, -0.45F, 0.45F, 0.03F, 0.45F, 0xFFFFD166); // gold belt
            add(list, -0.26F, 0.10F, 0.30F, -0.08F, 0.26F, 0.42F, 0xFFFFF5F5);  // specular glint
         }
         default -> {
            // "Капибара" with tangerine on head
            add(list, -0.38F, -0.42F, -0.46F, 0.38F, 0.20F, 0.36F, 0xFF9E6B43); // body
            add(list, -0.32F, 0.06F, 0.16F, 0.32F, 0.56F, 0.72F, 0xFFA8744B);   // head
            add(list, -0.26F, 0.08F, 0.66F, 0.26F, 0.40F, 0.90F, 0xFF5D3D26);   // snout
            add(list, -0.10F, 0.24F, 0.89F, 0.10F, 0.34F, 0.93F, 0xFF1F1814);   // nose
            add(list, -0.34F, 0.34F, 0.42F, -0.26F, 0.42F, 0.54F, 0xFF1F1814);  // eye L
            add(list, 0.26F, 0.34F, 0.42F, 0.34F, 0.42F, 0.54F, 0xFF1F1814);    // eye R
            add(list, -0.32F, 0.56F, 0.18F, -0.16F, 0.70F, 0.32F, 0xFF7A4F30);  // ear L
            add(list, 0.16F, 0.56F, 0.18F, 0.32F, 0.70F, 0.32F, 0xFF7A4F30);    // ear R
            // 4 paws
            add(list, -0.34F, -0.60F, 0.10F, -0.14F, -0.42F, 0.32F, 0xFF6B4429);
            add(list, 0.14F, -0.60F, 0.10F, 0.34F, -0.42F, 0.32F, 0xFF6B4429);
            add(list, -0.34F, -0.60F, -0.40F, -0.14F, -0.42F, -0.18F, 0xFF6B4429);
            add(list, 0.14F, -0.60F, -0.40F, 0.34F, -0.42F, -0.18F, 0xFF6B4429);
            // Tangerine + leaf on head
            add(list, -0.16F, 0.56F, 0.34F, 0.16F, 0.84F, 0.66F, 0xFFFF8C1A);
            add(list, -0.04F, 0.84F, 0.46F, 0.14F, 0.94F, 0.54F, 0xFF38A849);
         }
      }
      return list;
   }

   private static void add(List<Box> list, float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
      list.add(new Box(x1, y1, z1, x2, y2, z2, argb));
   }

   private static int shade(int argb, float factor) {
      int a = (argb >>> 24) & 0xFF;
      int r = Math.min(255, Math.round(((argb >> 16) & 0xFF) * factor));
      int g = Math.min(255, Math.round(((argb >> 8) & 0xFF) * factor));
      int b = Math.min(255, Math.round((argb & 0xFF) * factor));
      return (a << 24) | (r << 16) | (g << 8) | b;
   }

   private static void emitBox(
      PoseStack.Pose p,
      VertexConsumer vc,
      float x1,
      float y1,
      float z1,
      float x2,
      float y2,
      float z2,
      int argb,
      int light,
      int overlay
   ) {
      int cTop = shade(argb, 1.00F);
      int cBot = shade(argb, 0.65F);
      int cFB = shade(argb, 0.90F);
      int cLR = shade(argb, 0.80F);
      // +Y top
      v(p, vc, x1, y2, z1, 0, 1, 0, cTop, light, overlay);
      v(p, vc, x1, y2, z2, 0, 1, 0, cTop, light, overlay);
      v(p, vc, x2, y2, z2, 0, 1, 0, cTop, light, overlay);
      v(p, vc, x2, y2, z1, 0, 1, 0, cTop, light, overlay);
      // -Y bottom
      v(p, vc, x1, y1, z2, 0, -1, 0, cBot, light, overlay);
      v(p, vc, x1, y1, z1, 0, -1, 0, cBot, light, overlay);
      v(p, vc, x2, y1, z1, 0, -1, 0, cBot, light, overlay);
      v(p, vc, x2, y1, z2, 0, -1, 0, cBot, light, overlay);
      // +Z front
      v(p, vc, x1, y1, z2, 0, 0, 1, cFB, light, overlay);
      v(p, vc, x2, y1, z2, 0, 0, 1, cFB, light, overlay);
      v(p, vc, x2, y2, z2, 0, 0, 1, cFB, light, overlay);
      v(p, vc, x1, y2, z2, 0, 0, 1, cFB, light, overlay);
      // -Z back
      v(p, vc, x2, y1, z1, 0, 0, -1, cFB, light, overlay);
      v(p, vc, x1, y1, z1, 0, 0, -1, cFB, light, overlay);
      v(p, vc, x1, y2, z1, 0, 0, -1, cFB, light, overlay);
      v(p, vc, x2, y2, z1, 0, 0, -1, cFB, light, overlay);
      // +X right
      v(p, vc, x2, y1, z2, 1, 0, 0, cLR, light, overlay);
      v(p, vc, x2, y1, z1, 1, 0, 0, cLR, light, overlay);
      v(p, vc, x2, y2, z1, 1, 0, 0, cLR, light, overlay);
      v(p, vc, x2, y2, z2, 1, 0, 0, cLR, light, overlay);
      // -X left
      v(p, vc, x1, y1, z1, -1, 0, 0, cLR, light, overlay);
      v(p, vc, x1, y1, z2, -1, 0, 0, cLR, light, overlay);
      v(p, vc, x1, y2, z2, -1, 0, 0, cLR, light, overlay);
      v(p, vc, x1, y2, z1, -1, 0, 0, cLR, light, overlay);
   }

   private static void v(
      PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float nx, float ny, float nz, int argb, int light, int overlay
   ) {
      vc.addVertex(p, x, y, z).setColor(argb).setUv(0.5F, 0.5F).setOverlay(overlay).setLight(light).setNormal(p, nx, ny, nz);
   }
}
