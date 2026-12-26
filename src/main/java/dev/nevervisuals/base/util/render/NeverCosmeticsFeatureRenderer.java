package dev.nevervisuals.base.util.render;

import com.mojang.blaze3d.vertex.PoseStack;
import java.awt.Color;
import java.util.Arrays;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import dev.nevervisuals.api.repository.friend.FriendUtils;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.entity.VisibleUtils;
import dev.nevervisuals.base.util.render.cosmetics.CapeCloth;
import dev.nevervisuals.base.util.render.cosmetics.CosmeticStyleData;
import dev.nevervisuals.base.util.render.cosmetics.Geo;
import dev.nevervisuals.base.util.render.cosmetics.HaloMesh;
import dev.nevervisuals.base.util.render.cosmetics.HatMesh;
import dev.nevervisuals.base.util.render.cosmetics.PetWalker;
import dev.nevervisuals.base.util.render.cosmetics.WingAnimator;
import dev.nevervisuals.base.util.render.cosmetics.WingStyle;
import dev.nevervisuals.base.util.render.cosmetics.WingsMesh;
import dev.nevervisuals.implement.features.modules.cosmetics.Cape;
import dev.nevervisuals.implement.features.modules.cosmetics.ExtraCosmetics;
import dev.nevervisuals.implement.features.modules.cosmetics.FakePlayerEntity;
import dev.nevervisuals.implement.features.modules.cosmetics.Halo;
import dev.nevervisuals.implement.features.modules.cosmetics.Pet;
import dev.nevervisuals.implement.features.modules.cosmetics.Wings;

@Environment(EnvType.CLIENT)
public class NeverCosmeticsFeatureRenderer extends RenderLayer<AvatarRenderState, PlayerModel> implements QuickImports {
   private static final Identifier HALO = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/halo.png");
   private static final Identifier HALO_GLOW = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/halo_glow.png");
   private static final Identifier HATS = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/hats.png");
   private static final Identifier HATS_GLOW = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/hats_glow.png");

   private final float[] wingSamples = new float[96];
   private final double[] wingWorldSamples = new double[96];
   private final Vector3f scratch = new Vector3f();

   public NeverCosmeticsFeatureRenderer(RenderLayerParent<AvatarRenderState, PlayerModel> context) {
      super(context);
   }

   @Override
   public void submit(PoseStack matrices, SubmitNodeCollector queue, int light, AvatarRenderState state, float limbAngle, float limbDistance) {
      Player target = this.resolvePlayer(state);
      if (target == null || VisibleUtils.isFullyInvisible(target) || state.isSpectator) {
         return;
      }

      boolean isSelf = mc.player != null && state.id == mc.player.getId();
      boolean isFake = target instanceof FakePlayerEntity;
      boolean isFriend = !isSelf && !isFake && FriendUtils.isFriend(target);
      if (!isSelf && !isFriend && !isFake) {
         return;
      }

      Vec3 cam = mc.gameRenderer.getMainCamera().position();
      float time = (float)(System.nanoTime() / 1.0E9 % 3600.0);
      int overlay = OverlayTexture.NO_OVERLAY;

      Cape cape = Cape.getInstance();
      if (cape != null && cape.isEnabled() && (isSelf || isFake || cape.showOnFriends.isValue()) && !state.chestEquipment.is(Items.ELYTRA)) {
         this.renderCape(matrices, queue, light, overlay, state, target, cape, cam, time);
      }

      Wings wings = Wings.getInstance();
      if (wings != null && wings.isEnabled() && (isSelf || isFake || wings.showOnFriends.isValue())) {
         this.renderWings(matrices, queue, light, overlay, state, target, wings, cam);
      }

      Halo halo = Halo.getInstance();
      if (halo != null && halo.isEnabled() && (isSelf || isFake || halo.showOnFriends.isValue())) {
         this.renderHalo(matrices, queue, light, overlay, target, halo, time);
      }

      ExtraCosmetics extra = ExtraCosmetics.getInstance();
      if (extra != null && extra.isEnabled() && (isSelf || isFake || extra.showOnFriends.isValue())) {
         this.renderExtra(matrices, queue, light, overlay, state, target, extra, time);
      }

      Pet pet = Pet.getInstance();
      if (pet != null && pet.isEnabled() && (isSelf || isFake || pet.showOnFriends.isValue())) {
         this.renderPet(matrices, queue, target, pet, cam);
      }
   }

   private Player resolvePlayer(AvatarRenderState state) {
      if (mc.player != null && state.id == mc.player.getId()) {
         return mc.player;
      }
      if (mc.level != null && mc.level.getEntity(state.id) instanceof Player p) {
         return p;
      }
      return null;
   }

   private static boolean inWorld(Matrix4f matrix, Vec3 cam, Player player) {
      Vector3f o = matrix.transformPosition(0.0F, 0.0F, 0.0F, new Vector3f());
      double dx = o.x + cam.x - player.getX();
      double dy = o.y + cam.y - (player.getY() + player.getBbHeight() * 0.78);
      double dz = o.z + cam.z - player.getZ();
      return dx * dx + dy * dy + dz * dz < 4.0;
   }

   private static String resolveCustomCapeFile(String style) {
      return switch (style) {
         case "AppIcon" -> "appicon.png";
         case "ASCII" -> "ascii.png";
         case "Barcode" -> "barcode.png";
         case "Glass" -> "glass.png";
         case "MinimalPattern" -> "minimalpatern.png";
         case "Motto" -> "motto.png";
         case "Vandal" -> "vandal.png";
         case "Boykisser" -> "pmcboykisser.png";
         default -> null;
      };
   }

   private void renderCape(
      PoseStack matrices,
      SubmitNodeCollector queue,
      int light,
      int overlay,
      AvatarRenderState state,
      Player player,
      Cape cape,
      Vec3 cam,
      float time
   ) {
      CosmeticStyleData data = cape.toCosmeticData();
      boolean armor = !state.chestEquipment.isEmpty();
      float backOffset = armor ? 0.19F : 0.145F;
      int frame = (int)(time * 14.0F) % 32;

      matrices.pushPose();
      this.getParentModel().body.translateAndRotate(matrices);
      Matrix4f m = matrices.last().pose();
      float[] pos = new float[405];
      float[] nrm = new float[pos.length];

      boolean world = cape.clothPhysics.isValue() && inWorld(m, cam, player);
      if (world) {
         CapeCloth cloth = CapeCloth.of(player.getId());
         Vector3f neck = m.transformPosition(0.0F, 0.0F, 0.0F, new Vector3f());
         m.transformDirection(cloth.right.set(1.0F, 0.0F, 0.0F)).normalize();
         m.transformDirection(cloth.down.set(0.0F, 1.0F, 0.0F)).normalize();
         m.transformDirection(cloth.back.set(0.0F, 0.0F, 1.0F)).normalize();
         cloth.neckX = neck.x + cam.x;
         cloth.neckY = neck.y + cam.y;
         cloth.neckZ = neck.z + cam.z;
         cloth.feetY = state.y;
         cloth.scale = data.size();
         cloth.update(backOffset, state.isCrouching);
         cloth.buildMesh(cam.x, cam.y, cam.z, pos, nrm);
         matrices.popPose();
         matrices.pushPose();
         matrices.setIdentity();
      } else {
         CapeCloth.buildPreview(state.capeLean * 0.6F, data.size(), backOffset, pos, nrm);
      }

      String style = cape.style.getSelected();
      String capeFile = resolveCustomCapeFile(style);
      int[] rowColors = buildCapeRowColors(cape, data, time);

      if (capeFile != null) {
         Identifier tex = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/capes/" + capeFile);
         RenderType base = RenderTypes.entityCutout(tex);
         queue.submitCustomGeometry(matrices, base, (p, vc) -> CapeCloth.emit(p, vc, pos, nrm, rowColors, light, overlay, -1, true));
      } else {
         String s = style.toLowerCase(Locale.ROOT);
         if (!s.equals("fire") && !s.equals("galaxy") && !s.equals("gradient") && !s.equals("royal")) {
            s = "fire";
         }
         Identifier tex = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/capes/" + s + ".png");
         Identifier glowTex = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/capes/" + s + "_glow.png");
         queue.submitCustomGeometry(matrices, RenderTypes.entityCutout(tex), (p, vc) -> CapeCloth.emit(p, vc, pos, nrm, rowColors, light, overlay, -1, false));
         if (cape.glow.isValue()) {
            int[] glowColors = new int[15];
            Arrays.fill(glowColors, -1);
            queue.submitCustomGeometry(
               matrices,
               RenderTypes.entityTranslucentEmissive(glowTex),
               (p, vc) -> CapeCloth.emit(p, vc, pos, nrm, glowColors, light, overlay, frame, false)
            );
         }
      }
      matrices.popPose();
   }

   private static int[] buildCapeRowColors(Cape cape, CosmeticStyleData data, float time) {
      int[] colors = new int[15];
      if (!data.is("gradient")) {
         Arrays.fill(colors, -1);
         return colors;
      }
      int a = data.rainbow() ? data.tint(0.0F) : cape.primaryColor.getColor();
      int b = data.rainbow() ? data.tint(0.25F) : cape.secondaryColor.getColor();
      for (int r = 0; r < 15; r++) {
         float t = r / 14.0F;
         float k = 0.5F + 0.5F * (float)Math.sin(t * 3.2F - time * 1.4F);
         colors[r] = ColorUtil.overCol(a, b, k) | 0xFF000000;
      }
      return colors;
   }

   private void renderWings(
      PoseStack matrices,
      SubmitNodeCollector queue,
      int light,
      int overlay,
      AvatarRenderState state,
      Player player,
      Wings wings,
      Vec3 cam
   ) {
      CosmeticStyleData data = wings.toCosmeticData();
      WingAnimator.Pose pose = WingAnimator.update(player, state);
      boolean chestplate = !state.chestEquipment.isEmpty();
      WingStyle style = WingStyle.byName(wings.style.getSelected());
      int tint = data.tint(0.0F);
      float sz = wings.size.getValue();

      matrices.pushPose();
      this.getParentModel().body.translateAndRotate(matrices);
      queue.submitCustomGeometry(
         matrices,
         RenderTypes.entityCutout(style.texture()),
         (p, vc) -> new WingsMesh(pose, sz, chestplate).emit(p, vc, tint, light, overlay, style)
      );
      if (wings.glow.isValue()) {
         Identifier glowTex = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/wings/" + style.id() + "_glow.png");
         queue.submitCustomGeometry(
            matrices,
            RenderTypes.entityTranslucentEmissive(glowTex),
            (p, vc) -> new WingsMesh(pose, sz, chestplate).emit(p, vc, tint, 15728880, overlay, style)
         );
      }
      matrices.popPose();
   }

   private void renderHalo(PoseStack matrices, SubmitNodeCollector queue, int light, int overlay, Player player, Halo halo, float time) {
      CosmeticStyleData data = halo.toCosmeticData();
      int seed = player.getId();
      matrices.pushPose();
      this.getParentModel().head.translateAndRotate(matrices);
      matrices.translate(0.0F, 0.22F - halo.height.getValue(), 0.0F);
      queue.submitCustomGeometry(
         matrices, RenderTypes.entityCutout(HALO), (p, vc) -> HaloMesh.emit(new Geo(p, vc, light, overlay), false, data, time * halo.rotateSpeed.getValue(), seed)
      );
      if (halo.glow.isValue()) {
         queue.submitCustomGeometry(
            matrices,
            RenderTypes.entityTranslucentEmissive(HALO_GLOW),
            (p, vc) -> HaloMesh.emit(new Geo(p, vc, light, overlay), true, data, time * halo.rotateSpeed.getValue(), seed)
         );
      }
      matrices.popPose();
   }

   private void renderExtra(
      PoseStack matrices,
      SubmitNodeCollector queue,
      int light,
      int overlay,
      AvatarRenderState state,
      Player player,
      ExtraCosmetics extra,
      float time
   ) {
      CosmeticStyleData data = extra.toCosmeticData();
      int seed = player.getId();
      matrices.pushPose();
      this.getParentModel().head.translateAndRotate(matrices);
      if (!state.headEquipment.isEmpty()) {
         matrices.translate(0.0F, -0.06F, 0.0F);
         matrices.scale(1.12F, 1.12F, 1.12F);
      }
      queue.submitCustomGeometry(
         matrices, RenderTypes.entityCutout(HATS), (p, vc) -> HatMesh.emit(new Geo(p, vc, light, overlay), false, data, time, seed)
      );
      if (extra.glow.isValue()) {
         queue.submitCustomGeometry(
            matrices,
            RenderTypes.entityTranslucentEmissive(HATS_GLOW),
            (p, vc) -> HatMesh.emit(new Geo(p, vc, light, overlay), true, data, time, seed)
         );
      }
      matrices.popPose();
   }

   private void renderPet(PoseStack matrices, SubmitNodeCollector queue, Player player, Pet pet, Vec3 cam) {
      CosmeticStyleData data = pet.toCosmeticData();
      matrices.pushPose();
      this.getParentModel().body.translateAndRotate(matrices);
      boolean world = inWorld(matrices.last().pose(), cam, player);
      matrices.popPose();
      if (world) {
         float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
         PetWalker.submitWorld(player, data, matrices, queue, cam, partial);
      } else {
         PetWalker.submitPreview(data, matrices, queue);
      }
   }
}
