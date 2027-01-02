package dev.nevervisuals.base.util.render.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.nevervisuals.api.repository.friend.FriendUtils;
import dev.nevervisuals.implement.features.modules.cosmetics.BackItems;
import dev.nevervisuals.implement.features.modules.cosmetics.Cape;
import dev.nevervisuals.implement.features.modules.cosmetics.FakePlayerEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Renders the player's holstered weapon and shield strapped cleanly across their back.
 */
public final class BackItemsRenderer {
   private static final ItemStackRenderState ITEM_STATE = new ItemStackRenderState();

   private BackItemsRenderer() {
   }

   public static boolean shouldRenderFor(BackItems mod, boolean isSelf, boolean isFake, boolean isFriend) {
      if (mod == null || !mod.isEnabled()) {
         return false;
      }
      return isSelf || isFake || (isFriend && mod.showOnFriends.isValue()) || (!isSelf && !isFriend && mod.showOnOthers.isValue());
   }

   public static void render(
      PoseStack matrices,
      SubmitNodeCollector queue,
      int light,
      AvatarRenderState state,
      Player player,
      PlayerModel model,
      boolean isSelf,
      boolean isFake,
      boolean isFriend
   ) {
      BackItems mod = BackItems.getInstance();
      if (!shouldRenderFor(mod, isSelf, isFake, isFriend)) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.level == null || mc.getItemModelResolver() == null) {
         return;
      }

      ItemStack mainHand = player.getMainHandItem();
      ItemStack offHand = player.getOffhandItem();
      int selectedSlot = player.getInventory().getSelectedSlot();

      String weaponMode = mod.weaponMode.getSelected();
      ItemStack weapon = "Выкл".equals(weaponMode) ? ItemStack.EMPTY : pickBestWeapon(player, selectedSlot, offHand, weaponMode);
      ItemStack shield = ItemStack.EMPTY;
      if (mod.showShield.isValue() && !mainHand.is(Items.SHIELD) && !offHand.is(Items.SHIELD)) {
         shield = findShield(player, selectedSlot);
      }

      if (weapon.isEmpty() && shield.isEmpty()) {
         return;
      }

      Cape cape = Cape.getInstance();
      boolean capeVisible = cape != null && cape.isEnabled() && (isSelf || isFake || cape.showOnFriends.isValue()) && !state.chestEquipment.is(Items.ELYTRA);
      float zBack = 0.145F
         + (!state.chestEquipment.isEmpty() ? 0.055F : 0.0F)
         + (capeVisible ? 0.042F : 0.0F)
         + mod.offsetZ.getValue();
      float sc = mod.scale.getValue();

      matrices.pushPose();
      model.body.translateAndRotate(matrices);

      if (!weapon.isEmpty()) {
         matrices.pushPose();
         matrices.translate(0.0F, 0.34F, zBack);
         matrices.mulPose(Axis.YP.rotationDegrees(180.0F));
         String orient = mod.orientation.getSelected();
         if ("Слева направо".equals(orient)) {
            matrices.mulPose(Axis.ZP.rotationDegrees(90.0F));
         } else if ("Вертикально".equals(orient)) {
            matrices.mulPose(Axis.ZP.rotationDegrees(45.0F));
         }
         // Vanilla 2D weapons are drawn diagonally bottom-left -> top-right, so 0° puts hilt cleanly over the shoulder!
         float ws = 0.78F * sc;
         if (weapon.is(Items.TRIDENT)) {
            matrices.translate(0.0F, -0.05F, 0.015F);
            matrices.mulPose(Axis.ZP.rotationDegrees(35.0F));
            ws = 0.62F * sc;
         } else if (weapon.is(Items.BOW) || weapon.is(Items.CROSSBOW)) {
            ws = 0.70F * sc;
         }
         matrices.scale(ws, ws, ws);

         ITEM_STATE.clear();
         mc.getItemModelResolver().updateForTopItem(ITEM_STATE, weapon, ItemDisplayContext.FIXED, mc.level, player, player.getId() + 17);
         ITEM_STATE.submit(matrices, queue, light, OverlayTexture.NO_OVERLAY, 0);
         matrices.popPose();
      }

      if (!shield.isEmpty()) {
         matrices.pushPose();
         matrices.translate(0.0F, 0.42F, zBack + (!weapon.isEmpty() ? 0.05F : 0.018F));
         matrices.mulPose(Axis.YP.rotationDegrees(180.0F));
         float ss = 0.60F * sc;
         matrices.scale(ss, ss, ss);
         ITEM_STATE.clear();
         mc.getItemModelResolver().updateForTopItem(ITEM_STATE, shield, ItemDisplayContext.FIXED, mc.level, player, player.getId() + 31);
         ITEM_STATE.submit(matrices, queue, light, OverlayTexture.NO_OVERLAY, 0);
         matrices.popPose();
      }

      matrices.popPose();
   }

   private static ItemStack pickBestWeapon(Player player, int selectedSlot, ItemStack offHand, String mode) {
      ItemStack best = ItemStack.EMPTY;
      int bestRank = Integer.MAX_VALUE;
      for (int slot = 0; slot < 9; slot++) {
         if (slot == selectedSlot) continue;
         ItemStack st = player.getInventory().getItem(slot);
         if (st.isEmpty() || st == offHand) continue;
         int rank = weaponRank(st, mode);
         if (rank < bestRank) {
            bestRank = rank;
            best = st;
         }
      }
      return best;
   }

   private static int weaponRank(ItemStack stack, String mode) {
      Item item = stack.getItem();
      boolean sword = isSword(item);
      boolean axe = isAxe(item);
      boolean mace = item == Items.MACE;
      boolean trident = item == Items.TRIDENT;
      boolean crossbow = item instanceof CrossbowItem || item == Items.CROSSBOW;
      boolean bow = item instanceof BowItem || item == Items.BOW;
      return switch (mode) {
         case "Меч" -> sword ? 0 : 999;
         case "Топор" -> axe ? 0 : 999;
         case "Булава" -> mace ? 0 : 999;
         case "Трезубец" -> trident ? 0 : 999;
         case "Лук" -> bow ? 0 : 999;
         case "Арбалет" -> crossbow ? 0 : 999;
         default -> { // Авто priority
            if (sword) yield 1;
            if (mace) yield 2;
            if (trident) yield 3;
            if (axe) yield 4;
            if (crossbow) yield 5;
            if (bow) yield 6;
            yield 999;
         }
      };
   }

   private static ItemStack findShield(Player player, int selectedSlot) {
      for (int slot = 0; slot < 9; slot++) {
         if (slot == selectedSlot) continue;
         ItemStack st = player.getInventory().getItem(slot);
         if (st.is(Items.SHIELD)) {
            return st;
         }
      }
      return ItemStack.EMPTY;
   }

   private static boolean isSword(Item item) {
      return item == Items.NETHERITE_SWORD
         || item == Items.DIAMOND_SWORD
         || item == Items.IRON_SWORD
         || item == Items.GOLDEN_SWORD
         || item == Items.STONE_SWORD
         || item == Items.WOODEN_SWORD;
   }

   private static boolean isAxe(Item item) {
      return item == Items.NETHERITE_AXE
         || item == Items.DIAMOND_AXE
         || item == Items.IRON_AXE
         || item == Items.GOLDEN_AXE
         || item == Items.STONE_AXE
         || item == Items.WOODEN_AXE;
   }
}
