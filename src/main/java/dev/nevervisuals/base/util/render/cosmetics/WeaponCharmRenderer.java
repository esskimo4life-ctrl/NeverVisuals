package dev.nevervisuals.base.util.render.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.nevervisuals.api.repository.friend.FriendUtils;
import dev.nevervisuals.implement.features.modules.cosmetics.WeaponCharms;
import dev.nevervisuals.implement.features.modules.cosmetics.WeaponCharms.WeaponType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * 1:1 3D voxel weapon charm renderer with dark-iron curved collar ring, silver U-clasp,
 * all 10 charms from the reference video, and damped spring-pendulum physics.
 */
public final class WeaponCharmRenderer {
   private static final Identifier WHITE_ID = Identifier.fromNamespaceAndPath("nevervisuals", "dynamic/charm_white");
   private static volatile boolean whiteTextureRegistered = false;
   private static final Map<String, List<Box>> MESH_CACHE = new HashMap<>();
   private static final List<Box> RING_CACHE = buildRingBoxes();
   private static final Map<Long, PendulumState> STATES = new HashMap<>();

   public record Box(float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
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

   private WeaponCharmRenderer() {
   }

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

   public static List<Box> getRingBoxes() {
      return RING_CACHE;
   }

   public static List<Box> getCharmBoxes(String name) {
      return MESH_CACHE.computeIfAbsent(name == null ? "Дракончик" : name, WeaponCharmRenderer::buildCharmMesh);
   }

   private static final ItemTransform HANDHELD_1P = new ItemTransform(
      new Vector3f(0.0F, -90.0F, 25.0F), new Vector3f(1.13F / 16.0F, 3.2F / 16.0F, 1.13F / 16.0F), new Vector3f(0.68F, 0.68F, 0.68F)
   );
   private static final ItemTransform HANDHELD_3P = new ItemTransform(
      new Vector3f(0.0F, -90.0F, 55.0F), new Vector3f(0.0F, 4.0F / 16.0F, 0.5F / 16.0F), new Vector3f(0.85F, 0.85F, 0.85F)
   );
   private static final ItemTransform MACE_1P = new ItemTransform(
      new Vector3f(0.0F, -90.0F, 25.0F), new Vector3f(0.0F, 3.0F / 16.0F, 0.8F / 16.0F), new Vector3f(0.9F, 0.9F, 0.9F)
   );
   private static final ItemTransform MACE_3P = new ItemTransform(
      new Vector3f(0.0F, -90.0F, 55.0F), new Vector3f(0.0F, 4.0F / 16.0F, 1.0F / 16.0F), new Vector3f(1.0F, 1.0F, 1.0F)
   );
   private static final ItemTransform BOW_1P = HANDHELD_1P;
   private static final ItemTransform BOW_3P = new ItemTransform(
      new Vector3f(-80.0F, 260.0F, -40.0F), new Vector3f(-1.0F / 16.0F, -2.0F / 16.0F, 2.5F / 16.0F), new Vector3f(0.9F, 0.9F, 0.9F)
   );
   private static final ItemTransform CROSSBOW_1P = new ItemTransform(
      new Vector3f(-90.0F, 0.0F, -55.0F), new Vector3f(1.13F / 16.0F, 3.2F / 16.0F, 1.13F / 16.0F), new Vector3f(0.68F, 0.68F, 0.68F)
   );
   private static final ItemTransform CROSSBOW_3P = new ItemTransform(
      new Vector3f(-90.0F, 0.0F, -60.0F), new Vector3f(2.0F / 16.0F, 0.1F / 16.0F, -3.0F / 16.0F), new Vector3f(0.9F, 0.9F, 0.9F)
   );
   private static final ItemTransform TRIDENT_1P = new ItemTransform(
      new Vector3f(0.0F, -90.0F, 25.0F), new Vector3f(-3.0F / 16.0F, 17.0F / 16.0F, 1.0F / 16.0F), new Vector3f(1.0F, 1.0F, 1.0F)
   );
   private static final ItemTransform TRIDENT_3P = new ItemTransform(
      new Vector3f(0.0F, 60.0F, 0.0F), new Vector3f(11.0F / 16.0F, 17.0F / 16.0F, -2.0F / 16.0F), new Vector3f(1.0F, 1.0F, 1.0F)
   );

   /**
    * Computes the exact weapon-surface attachment point using Minecraft 1.21.11's own ItemTransform math.
    * Eliminates all floating offsets in both 1st person and 3rd person.
    */
   private static Vector3f computeAnchor(WeaponType type, boolean firstPerson, boolean leftHand, boolean crossbowCharged, float userOffsetY) {
      ItemTransform tr = switch (type) {
         case SWORD, AXE -> firstPerson ? HANDHELD_1P : HANDHELD_3P;
         case MACE -> firstPerson ? MACE_1P : MACE_3P;
         case BOW -> firstPerson ? BOW_1P : BOW_3P;
         case CROSSBOW -> firstPerson ? CROSSBOW_1P : CROSSBOW_3P;
         case TRIDENT -> firstPerson ? TRIDENT_1P : TRIDENT_3P;
      };
      // Model-space [0..1] pixel coordinate directly on weapon hilt / guard / shaft / riser
      float lx;
      float ly;
      float lz = 0.5F;
      if (type == WeaponType.TRIDENT) {
         // TridentModel pole runs (0, 2/16..27/16, 0) inverted by TridentSpecialRenderer scale(1, -1, -1)
         PoseStack tmp = new PoseStack();
         tr.apply(leftHand, tmp.last());
         tmp.scale(1.0F, -1.0F, -1.0F);
         // y = 7.5px sits right on the pole just below the prongs / above the grip
         Vector3f out = new Vector3f(0.0F, 7.5F / 16.0F, 0.0F);
         tmp.last().pose().transformPosition(out);
         out.y += userOffsetY;
         return out;
      }
      switch (type) {
         case SWORD -> { lx = 4.5F / 16.0F; ly = 4.5F / 16.0F; }
         case AXE -> { lx = 6.5F / 16.0F; ly = 6.5F / 16.0F; }
         case MACE -> { lx = 7.5F / 16.0F; ly = 7.5F / 16.0F; }
         case BOW -> { lx = 5.5F / 16.0F; ly = 5.5F / 16.0F; }
         case CROSSBOW -> { lx = (crossbowCharged ? 7.5F : 6.5F) / 16.0F; ly = 6.5F / 16.0F; }
         default -> { lx = 0.5F; ly = 0.5F; }
      }
      PoseStack tmp = new PoseStack();
      tr.apply(leftHand, tmp.last());
      Vector3f out = new Vector3f(lx, ly, lz);
      tmp.last().pose().transformPosition(out);
      out.y += userOffsetY;
      return out;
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
      boolean leftHand = !rightHand;
      float side = rightHand ? 1.0F : -1.0F;
      boolean charged = type == WeaponType.CROSSBOW && CrossbowItem.isCharged(stack);

      Vector3f anchor = computeAnchor(type, true, leftHand, charged, mod.offsetY.getValue());
      float ax = anchor.x;
      float ay = anchor.y;
      float az = anchor.z;

      if (STATES.size() > 64) {
         STATES.clear();
      }
      long key = ((long)player.getId() << 2) | (rightHand ? 1L : 0L);
      PendulumState st = STATES.computeIfAbsent(key, h -> new PendulumState());
      updatePhysics(st, player, swingProgress, side, mod.swingPhysics.isValue());

      float s = mod.scale.getValue() * 0.095F;
      boolean showChain = mod.showChain.isValue();
      List<Box> boxes = getCharmBoxes(mod.charm.getSelected());
      int lit = LightTexture.pack(Math.max(12, LightTexture.block(light)), Math.max(12, LightTexture.sky(light)));
      int overlay = OverlayTexture.NO_OVERLAY;

      // Dark-iron collar ring fixed slightly closer to weapon guard
      if (showChain) {
         matrices.pushPose();
         matrices.translate(ax, ay, az);
         matrices.scale(s, s, s);
         queue.submitCustomGeometry(matrices, RenderTypes.entityCutoutNoCull(getWhiteTexture()), (pose, vc) -> {
            for (Box b : RING_CACHE) {
               emitBox(pose, vc, b.x1, b.y1, b.z1, b.x2, b.y2, b.z2, b.argb, lit, overlay);
            }
         });
         matrices.popPose();
      }

      // Swinging charm suspended from the clasp hook
      matrices.pushPose();
      matrices.translate(ax, ay, az);
      matrices.mulPose(Axis.XP.rotationDegrees(st.angX));
      matrices.mulPose(Axis.ZP.rotationDegrees(st.angZ));
      matrices.scale(s, s, s);
      queue.submitCustomGeometry(matrices, RenderTypes.entityCutoutNoCull(getWhiteTexture()), (pose, vc) -> {
         if (showChain) {
            emitClasp(pose, vc, lit, overlay);
         }
         float dropY = showChain ? -0.72F : -0.22F;
         for (Box b : boxes) {
            emitBox(pose, vc, b.x1, b.y1 + dropY, b.z1, b.x2, b.y2 + dropY, b.z2, b.argb, lit, overlay);
         }
      });
      matrices.popPose();
   }

   public static void renderThirdPerson(
      AvatarRenderState state,
      ItemStack stack,
      HumanoidArm arm,
      PoseStack matrices,
      SubmitNodeCollector queue,
      int light
   ) {
      WeaponCharms mod = WeaponCharms.getInstance();
      if (mod == null || !mod.isEnabled()) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.player == null || mc.level == null) {
         return;
      }
      boolean isSelf = state.id == mc.player.getId();
      Player player = isSelf ? mc.player : (mc.level.getEntity(state.id) instanceof Player p ? p : null);
      if (player == null) {
         return;
      }
      boolean isFriend = !isSelf && FriendUtils.isFriend(player);
      boolean visible = (isSelf && mod.showThirdPerson.isValue())
         || (isFriend && mod.showOnFriends.isValue())
         || (!isSelf && !isFriend && mod.showOnOthers.isValue());
      if (!visible) {
         return;
      }
      if (arm != state.mainArm && !mod.showOffhand.isValue()) {
         return;
      }
      WeaponType type = mod.matchesWeapon(stack);
      if (type == null) {
         return;
      }

      boolean rightHand = arm == HumanoidArm.RIGHT;
      boolean leftHand = !rightHand;
      float side = rightHand ? 1.0F : -1.0F;
      boolean charged = type == WeaponType.CROSSBOW && CrossbowItem.isCharged(stack);
      Vector3f anchor = computeAnchor(type, false, leftHand, charged, mod.offsetY.getValue());
      float ax = anchor.x;
      float ay = anchor.y;
      float az = anchor.z;

      if (STATES.size() > 64) {
         STATES.clear();
      }
      long key = ((long)player.getId() << 2) | (rightHand ? 3L : 2L);
      PendulumState st = STATES.computeIfAbsent(key, h -> new PendulumState());
      updatePhysics(st, player, state.attackTime, side, mod.swingPhysics.isValue());

      float s = mod.scale.getValue() * 0.095F;
      boolean showChain = mod.showChain.isValue();
      List<Box> boxes = getCharmBoxes(mod.charm.getSelected());
      int lit = LightTexture.pack(Math.max(10, LightTexture.block(light)), Math.max(10, LightTexture.sky(light)));
      int overlay = OverlayTexture.NO_OVERLAY;

      // In ItemInHandLayer hand space, rotate XP +90 so the charm hangs straight down with gravity
      matrices.pushPose();
      matrices.translate(ax, ay, az);
      matrices.mulPose(Axis.XP.rotationDegrees(90.0F));
      if (showChain) {
         matrices.pushPose();
         matrices.scale(s, s, s);
         queue.submitCustomGeometry(matrices, RenderTypes.entityCutoutNoCull(getWhiteTexture()), (pose, vc) -> {
            for (Box b : RING_CACHE) {
               emitBox(pose, vc, b.x1, b.y1, b.z1, b.x2, b.y2, b.z2, b.argb, lit, overlay);
            }
         });
         matrices.popPose();
      }
      matrices.mulPose(Axis.XP.rotationDegrees(st.angX));
      matrices.mulPose(Axis.ZP.rotationDegrees(st.angZ));
      matrices.scale(s, s, s);
      queue.submitCustomGeometry(matrices, RenderTypes.entityCutoutNoCull(getWhiteTexture()), (pose, vc) -> {
         if (showChain) {
            emitClasp(pose, vc, lit, overlay);
         }
         float dropY = showChain ? -0.72F : -0.22F;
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
      float horizSpeed = (float)Math.hypot(vel.x, vel.z);
      float timeSec = (now % 600_000_000_000L) * 1.0E-9F;

      float targetX = Mth.clamp((float)(-vel.y * 55.0) + dPitch * 1.6F + (dSwing > 0.0F ? dSwing * 145.0F : 0.0F) + Mth.sin(timeSec * 2.1F) * 2.8F, -45.0F, 45.0F);
      float targetZ = Mth.clamp(dYaw * 1.85F + (horizSpeed * 44.0F * Mth.sin(timeSec * 7.5F) * side) + Mth.cos(timeSec * 1.7F) * 3.2F * side, -45.0F, 45.0F);

      float stiffness = 92.0F;
      float damping = 10.5F;
      st.velX += ((targetX - st.angX) * stiffness - st.velX * damping) * dt;
      st.velZ += ((targetZ - st.angZ) * stiffness - st.velZ * damping) * dt;
      st.angX = Mth.clamp(st.angX + st.velX * dt, -48.0F, 48.0F);
      st.angZ = Mth.clamp(st.angZ + st.velZ * dt, -48.0F, 48.0F);
   }

   /**
    * 1:1 curved dark-iron voxel ring/collar hugging the weapon hilt/crossguard.
    */
   private static List<Box> buildRingBoxes() {
      List<Box> ring = new ArrayList<>();
      int darkIron = 0xFF2B2E38;
      int midIron  = 0xFF3E4352;
      int segs = 8;
      float rx = 0.21F;
      float ry = 0.22F;
      for (int i = 0; i < segs; i++) {
         double a = Math.PI * 2.0 * i / segs;
         float cx = (float)Math.cos(a) * rx;
         float cy = (float)Math.sin(a) * ry + 0.06F;
         int col = (i & 1) == 0 ? darkIron : midIron;
         add(ring, cx - 0.075F, cy - 0.075F, -0.075F, cx + 0.075F, cy + 0.075F, 0.075F, col);
      }
      // Small lower eyelet link joining the ring to the silver clasp
      add(ring, -0.075F, -0.26F, -0.075F, 0.075F, -0.10F, 0.075F, midIron);
      return ring;
   }

   /**
    * Metallic silver U-shaped clasp/eyelet anchored directly into the top of the charm.
    */
   private static void emitClasp(PoseStack.Pose pose, VertexConsumer vc, int light, int overlay) {
      int silver = 0xFFBAC2D0;
      int highlight = 0xFFD9E0EC;
      // Top crossbar
      emitBox(pose, vc, -0.11F, -0.24F, -0.07F, 0.11F, -0.16F, 0.07F, highlight, light, overlay);
      // Left & right prongs plunging into charm head
      emitBox(pose, vc, -0.11F, -0.48F, -0.06F, -0.03F, -0.22F, 0.06F, silver, light, overlay);
      emitBox(pose, vc, 0.03F, -0.48F, -0.06F, 0.11F, -0.22F, 0.06F, silver, light, overlay);
   }

   private static List<Box> buildCharmMesh(String name) {
      List<Box> list = new ArrayList<>();
      String key = name == null ? "" : name.trim();
      switch (key) {
         case "Дракончик" -> {
            // 1:1 emerald-mint chibi dragon from reference video close-up
            add(list, -0.34F, -0.38F, -0.28F, 0.34F, 0.14F, 0.28F, 0xFF28A878); // body
            add(list, -0.22F, -0.34F, 0.24F, 0.22F, 0.08F, 0.30F, 0xFF8EF5CF);  // belly
            add(list, -0.38F, 0.10F, -0.34F, 0.38F, 0.62F, 0.34F, 0xFF3ED69E);  // mint head
            add(list, -0.22F, 0.12F, 0.32F, 0.22F, 0.36F, 0.52F, 0xFF5AE8B5);   // snout
            add(list, -0.15F, 0.24F, 0.50F, -0.06F, 0.31F, 0.55F, 0xFF184D3A);  // nostril L
            add(list, 0.06F, 0.24F, 0.50F, 0.15F, 0.31F, 0.55F, 0xFF184D3A);    // nostril R
            // Segmented cream horns flanking the silver clasp
            add(list, -0.33F, 0.62F, -0.16F, -0.17F, 0.80F, 0.02F, 0xFFEFE3B4);
            add(list, -0.31F, 0.80F, -0.14F, -0.19F, 0.94F, 0.00F, 0xFFD9CA93);
            add(list, 0.17F, 0.62F, -0.16F, 0.33F, 0.80F, 0.02F, 0xFFEFE3B4);
            add(list, 0.19F, 0.80F, -0.14F, 0.31F, 0.94F, 0.00F, 0xFFD9CA93);
            // Side mini ears
            add(list, -0.46F, 0.34F, -0.08F, -0.38F, 0.48F, 0.06F, 0xFF28A878);
            add(list, 0.38F, 0.34F, -0.08F, 0.46F, 0.48F, 0.06F, 0xFF28A878);
            // Cute eyes + pink cheek blushes
            add(list, -0.30F, 0.34F, 0.33F, -0.12F, 0.48F, 0.37F, 0xFFFFEA70);
            add(list, 0.12F, 0.34F, 0.33F, 0.30F, 0.48F, 0.37F, 0xFFFFEA70);
            add(list, -0.25F, 0.36F, 0.36F, -0.17F, 0.46F, 0.40F, 0xFF16181D);
            add(list, 0.17F, 0.36F, 0.36F, 0.25F, 0.46F, 0.40F, 0xFF16181D);
            add(list, -0.36F, 0.18F, 0.33F, -0.22F, 0.27F, 0.37F, 0xFFFF8AA8);
            add(list, 0.22F, 0.18F, 0.33F, 0.36F, 0.27F, 0.37F, 0xFFFF8AA8);
            // Wings, tail, paws
            add(list, -0.58F, -0.16F, -0.22F, -0.34F, 0.10F, -0.02F, 0xFF1E7E5B);
            add(list, 0.34F, -0.16F, -0.22F, 0.58F, 0.10F, -0.02F, 0xFF1E7E5B);
            add(list, -0.13F, -0.34F, -0.64F, 0.13F, -0.16F, -0.28F, 0xFF28A878);
            add(list, -0.30F, -0.56F, -0.14F, -0.10F, -0.38F, 0.16F, 0xFF1E7E5B);
            add(list, 0.10F, -0.56F, -0.14F, 0.30F, -0.38F, 0.16F, 0xFF1E7E5B);
         }
         case "Лягушонок" -> {
            // 1:1 lime frog from reference video close-up
            add(list, -0.44F, -0.34F, -0.34F, 0.44F, 0.28F, 0.34F, 0xFF7BE048); // lime body/head
            add(list, -0.32F, -0.30F, 0.28F, 0.32F, 0.06F, 0.38F, 0xFFC5F79C);  // pale belly
            // Raised eye turrets
            add(list, -0.40F, 0.26F, 0.02F, -0.12F, 0.50F, 0.32F, 0xFF7BE048);
            add(list, 0.12F, 0.26F, 0.02F, 0.40F, 0.50F, 0.32F, 0xFF7BE048);
            add(list, -0.36F, 0.30F, 0.28F, -0.16F, 0.46F, 0.36F, 0xFFFFFFFF);
            add(list, 0.16F, 0.30F, 0.28F, 0.36F, 0.46F, 0.36F, 0xFFFFFFFF);
            add(list, -0.30F, 0.33F, 0.34F, -0.22F, 0.43F, 0.39F, 0xFF14161B);
            add(list, 0.22F, 0.33F, 0.34F, 0.30F, 0.43F, 0.39F, 0xFF14161B);
            // Wide dark frog smile & pink blush cheeks
            add(list, -0.24F, 0.08F, 0.33F, 0.24F, 0.15F, 0.39F, 0xFF1F3D14);
            add(list, -0.40F, 0.06F, 0.33F, -0.25F, 0.17F, 0.38F, 0xFFFF8AA8);
            add(list, 0.25F, 0.06F, 0.33F, 0.40F, 0.17F, 0.38F, 0xFFFF8AA8);
            // Stubby dark-green feet
            add(list, -0.52F, -0.46F, -0.20F, -0.34F, -0.22F, 0.22F, 0xFF4FB330);
            add(list, 0.34F, -0.46F, -0.20F, 0.52F, -0.22F, 0.22F, 0xFF4FB330);
         }
         case "Осьминожка" -> {
            // Cute pink/magenta cubic octopus
            add(list, -0.38F, -0.04F, -0.38F, 0.38F, 0.58F, 0.38F, 0xFFEB4CA6); // dome head
            add(list, -0.28F, 0.56F, -0.28F, 0.28F, 0.68F, 0.28F, 0xFFF26BB8);  // rounded top
            add(list, -0.30F, -0.06F, 0.30F, 0.30F, 0.18F, 0.40F, 0xFFFFB3DE);  // belly front
            // Big cute eyes with pixel sparkles
            add(list, -0.28F, 0.20F, 0.37F, -0.10F, 0.38F, 0.42F, 0xFF1A1420);
            add(list, 0.10F, 0.20F, 0.37F, 0.28F, 0.38F, 0.42F, 0xFF1A1420);
            add(list, -0.26F, 0.30F, 0.41F, -0.20F, 0.36F, 0.44F, 0xFFFFFFFF);
            add(list, 0.12F, 0.30F, 0.41F, 0.18F, 0.36F, 0.44F, 0xFFFFFFFF);
            // Blush cheeks
            add(list, -0.35F, 0.10F, 0.36F, -0.24F, 0.18F, 0.41F, 0xFFFF9EC4);
            add(list, 0.24F, 0.10F, 0.36F, 0.35F, 0.18F, 0.41F, 0xFFFF9EC4);
            // 6 chunky curling tentacles below
            float[][] legs = {
               {-0.36F, 0.18F}, {0.18F, 0.18F},
               {-0.40F, -0.08F}, {0.22F, -0.08F},
               {-0.26F, -0.34F}, {0.08F, -0.34F}
            };
            for (int i = 0; i < legs.length; i++) {
               float lx = legs[i][0], lz = legs[i][1];
               int tc = (i % 2 == 0) ? 0xFFD63890 : 0xFFEB4CA6;
               add(list, lx, -0.44F, lz, lx + 0.18F, -0.04F, lz + 0.18F, tc);
            }
         }
         case "Клубничка" -> {
            // Vivid red voxel strawberry with seeds & leafy calyx crown
            add(list, -0.34F, -0.14F, -0.34F, 0.34F, 0.40F, 0.34F, 0xFFE63946);
            add(list, -0.26F, -0.42F, -0.26F, 0.26F, -0.14F, 0.26F, 0xFFC92A37);
            add(list, -0.16F, -0.54F, -0.16F, 0.16F, -0.42F, 0.16F, 0xFFB0222E);
            // Leafy green calyx crown + stem
            add(list, -0.38F, 0.38F, -0.38F, 0.38F, 0.50F, 0.38F, 0xFF47C45A);
            add(list, -0.24F, 0.50F, -0.24F, 0.24F, 0.58F, 0.24F, 0xFF34A847);
            add(list, -0.07F, 0.58F, -0.07F, 0.07F, 0.72F, 0.07F, 0xFF288538);
            // Seed pixels
            int seed = 0xFFFFE599;
            add(list, -0.22F, 0.18F, 0.33F, -0.14F, 0.26F, 0.37F, seed);
            add(list, 0.14F, 0.18F, 0.33F, 0.22F, 0.26F, 0.37F, seed);
            add(list, -0.04F, -0.02F, 0.33F, 0.04F, 0.06F, 0.37F, seed);
            add(list, -0.16F, -0.30F, 0.25F, -0.08F, -0.22F, 0.29F, seed);
            add(list, 0.08F, -0.30F, 0.25F, 0.16F, -0.22F, 0.29F, seed);
            add(list, -0.22F, 0.16F, -0.37F, -0.14F, 0.24F, -0.33F, seed);
            add(list, 0.14F, 0.16F, -0.37F, 0.22F, 0.24F, -0.33F, seed);
         }
         case "Медвежонок" -> {
            // Warm cocoa teddy bear
            int fur = 0xFF8D5524;
            int dark = 0xFF6B3E17;
            int tan = 0xFFD9AE7E;
            add(list, -0.34F, -0.38F, -0.24F, 0.34F, 0.12F, 0.24F, fur); // body
            add(list, -0.22F, -0.32F, 0.20F, 0.22F, 0.04F, 0.28F, tan); // belly patch
            add(list, -0.36F, 0.10F, -0.30F, 0.36F, 0.62F, 0.30F, fur); // head
            // Round-blocky ears with tan inner
            add(list, -0.44F, 0.50F, -0.14F, -0.20F, 0.76F, 0.14F, fur);
            add(list, -0.38F, 0.56F, 0.11F, -0.24F, 0.70F, 0.16F, tan);
            add(list, 0.20F, 0.50F, -0.14F, 0.44F, 0.76F, 0.14F, fur);
            add(list, 0.24F, 0.56F, 0.11F, 0.38F, 0.70F, 0.16F, tan);
            // Muzzle + nose + eyes
            add(list, -0.18F, 0.16F, 0.28F, 0.18F, 0.36F, 0.42F, tan);
            add(list, -0.07F, 0.26F, 0.41F, 0.07F, 0.34F, 0.46F, 0xFF1E140E);
            add(list, -0.26F, 0.36F, 0.29F, -0.14F, 0.48F, 0.34F, 0xFF1E140E);
            add(list, 0.14F, 0.36F, 0.29F, 0.26F, 0.48F, 0.34F, 0xFF1E140E);
            // Arms & paws
            add(list, -0.50F, -0.22F, -0.14F, -0.34F, 0.08F, 0.14F, dark);
            add(list, 0.34F, -0.22F, -0.14F, 0.50F, 0.08F, 0.14F, dark);
            add(list, -0.30F, -0.54F, -0.14F, -0.08F, -0.38F, 0.18F, dark);
            add(list, 0.08F, -0.54F, -0.14F, 0.30F, -0.38F, 0.18F, dark);
         }
         case "Онигири" -> {
            // Stepped triangular white rice-ball pyramid with dark nori wrap
            int rice = 0xFFF4F6FA;
            int riceD = 0xFFE3E7F0;
            int nori = 0xFF1F2B25;
            add(list, -0.44F, -0.34F, -0.22F, 0.44F, 0.04F, 0.22F, rice);
            add(list, -0.34F, 0.04F, -0.20F, 0.34F, 0.28F, 0.20F, riceD);
            add(list, -0.20F, 0.28F, -0.18F, 0.20F, 0.48F, 0.18F, rice);
            add(list, -0.10F, 0.48F, -0.14F, 0.10F, 0.60F, 0.14F, riceD);
            // Dark nori seaweed wrap across bottom center
            add(list, -0.22F, -0.36F, -0.24F, 0.22F, -0.04F, 0.24F, nori);
            // Kawaii dot eyes + blush
            add(list, -0.24F, 0.08F, 0.20F, -0.14F, 0.18F, 0.25F, 0xFF181920);
            add(list, 0.14F, 0.08F, 0.20F, 0.24F, 0.18F, 0.25F, 0xFF181920);
            add(list, -0.32F, 0.02F, 0.20F, -0.22F, 0.10F, 0.24F, 0xFFFF9EC4);
            add(list, 0.22F, 0.02F, 0.20F, 0.32F, 0.10F, 0.24F, 0xFFFF9EC4);
         }
         case "Слаймик" -> {
            // Vivid lime Minecraft slime charm
            add(list, -0.42F, -0.42F, -0.42F, 0.42F, 0.42F, 0.42F, 0xFF76E852);
            add(list, -0.24F, -0.24F, -0.24F, 0.24F, 0.24F, 0.44F, 0xFF3FA329);
            add(list, -0.30F, 0.06F, 0.41F, -0.10F, 0.24F, 0.46F, 0xFF1A2E14);
            add(list, 0.10F, 0.06F, 0.41F, 0.30F, 0.24F, 0.46F, 0xFF1A2E14);
            add(list, -0.10F, -0.18F, 0.41F, 0.06F, -0.06F, 0.46F, 0xFF1A2E14);
            add(list, -0.36F, 0.26F, 0.26F, -0.16F, 0.44F, 0.44F, 0xFFD8FFD0);
            add(list, 0.16F, -0.34F, 0.28F, 0.34F, -0.18F, 0.44F, 0xFFD8FFD0);
         }
         case "Пряник" -> {
            // Gingerbread cookie man with icing accents
            add(list, -0.26F, -0.36F, -0.12F, 0.26F, 0.16F, 0.12F, 0xFFBC7438);
            add(list, -0.24F, 0.16F, -0.14F, 0.24F, 0.58F, 0.14F, 0xFFBC7438);
            add(list, -0.56F, -0.04F, -0.10F, -0.26F, 0.14F, 0.10F, 0xFFBC7438);
            add(list, 0.26F, -0.04F, -0.10F, 0.56F, 0.14F, 0.10F, 0xFFBC7438);
            add(list, -0.24F, -0.66F, -0.10F, -0.04F, -0.36F, 0.10F, 0xFFBC7438);
            add(list, 0.04F, -0.66F, -0.10F, 0.24F, -0.36F, 0.10F, 0xFFBC7438);
            // White icing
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
            // Festive stepped ruby bauble with gold cap, band & white snowflake
            add(list, -0.18F, 0.34F, -0.18F, 0.18F, 0.54F, 0.18F, 0xFFF4C430);
            add(list, -0.08F, 0.54F, -0.08F, 0.08F, 0.66F, 0.08F, 0xFFFFD166);
            add(list, -0.34F, -0.44F, -0.34F, 0.34F, 0.34F, 0.34F, 0xFFD92638);
            add(list, -0.44F, -0.30F, -0.30F, 0.44F, 0.20F, 0.30F, 0xFFD92638);
            add(list, -0.30F, -0.30F, -0.44F, 0.30F, 0.20F, 0.44F, 0xFFB51D2C);
            add(list, -0.24F, -0.52F, -0.24F, 0.24F, 0.40F, 0.24F, 0xFFB51D2C);
            add(list, -0.45F, -0.08F, -0.45F, 0.45F, 0.03F, 0.45F, 0xFFFFD166);
            add(list, -0.26F, 0.12F, 0.32F, -0.08F, 0.26F, 0.44F, 0xFFFFFFFF);
         }
         default -> {
            // "Капибара" with tangerine on head
            add(list, -0.38F, -0.42F, -0.46F, 0.38F, 0.20F, 0.36F, 0xFF9E6B43);
            add(list, -0.32F, 0.06F, 0.16F, 0.32F, 0.56F, 0.72F, 0xFFA8744B);
            add(list, -0.26F, 0.08F, 0.66F, 0.26F, 0.40F, 0.90F, 0xFF5D3D26);
            add(list, -0.10F, 0.24F, 0.89F, 0.10F, 0.34F, 0.93F, 0xFF1F1814);
            add(list, -0.34F, 0.34F, 0.42F, -0.26F, 0.42F, 0.54F, 0xFF1F1814);
            add(list, 0.26F, 0.34F, 0.42F, 0.34F, 0.42F, 0.54F, 0xFF1F1814);
            add(list, -0.32F, 0.56F, 0.18F, -0.16F, 0.70F, 0.32F, 0xFF7A4F30);
            add(list, 0.16F, 0.56F, 0.18F, 0.32F, 0.70F, 0.32F, 0xFF7A4F30);
            add(list, -0.34F, -0.60F, 0.10F, -0.14F, -0.42F, 0.32F, 0xFF6B4429);
            add(list, 0.14F, -0.60F, 0.10F, 0.34F, -0.42F, 0.32F, 0xFF6B4429);
            add(list, -0.34F, -0.60F, -0.40F, -0.14F, -0.42F, -0.18F, 0xFF6B4429);
            add(list, 0.14F, -0.60F, -0.40F, 0.34F, -0.42F, -0.18F, 0xFF6B4429);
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
      PoseStack.Pose p, VertexConsumer vc,
      float x1, float y1, float z1, float x2, float y2, float z2,
      int argb, int light, int overlay
   ) {
      int cTop = shade(argb, 1.00F);
      int cBot = shade(argb, 0.65F);
      int cFB  = shade(argb, 0.90F);
      int cLR  = shade(argb, 0.80F);
      // +Y
      v(p, vc, x1, y2, z1, 0, 1, 0, cTop, light, overlay);
      v(p, vc, x1, y2, z2, 0, 1, 0, cTop, light, overlay);
      v(p, vc, x2, y2, z2, 0, 1, 0, cTop, light, overlay);
      v(p, vc, x2, y2, z1, 0, 1, 0, cTop, light, overlay);
      // -Y
      v(p, vc, x1, y1, z2, 0, -1, 0, cBot, light, overlay);
      v(p, vc, x1, y1, z1, 0, -1, 0, cBot, light, overlay);
      v(p, vc, x2, y1, z1, 0, -1, 0, cBot, light, overlay);
      v(p, vc, x2, y1, z2, 0, -1, 0, cBot, light, overlay);
      // +Z
      v(p, vc, x1, y1, z2, 0, 0, 1, cFB, light, overlay);
      v(p, vc, x2, y1, z2, 0, 0, 1, cFB, light, overlay);
      v(p, vc, x2, y2, z2, 0, 0, 1, cFB, light, overlay);
      v(p, vc, x1, y2, z2, 0, 0, 1, cFB, light, overlay);
      // -Z
      v(p, vc, x2, y1, z1, 0, 0, -1, cFB, light, overlay);
      v(p, vc, x1, y1, z1, 0, 0, -1, cFB, light, overlay);
      v(p, vc, x1, y2, z1, 0, 0, -1, cFB, light, overlay);
      v(p, vc, x2, y2, z1, 0, 0, -1, cFB, light, overlay);
      // +X
      v(p, vc, x2, y1, z2, 1, 0, 0, cLR, light, overlay);
      v(p, vc, x2, y1, z1, 1, 0, 0, cLR, light, overlay);
      v(p, vc, x2, y2, z1, 1, 0, 0, cLR, light, overlay);
      v(p, vc, x2, y2, z2, 1, 0, 0, cLR, light, overlay);
      // -X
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
