package dev.nevervisuals.implement.features.modules.client;

import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.function.Predicate;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import dev.nevervisuals.api.notification.NotificationService;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.render.Render3DUtil;

public final class ServerHelperUtil implements QuickImports {
   private ServerHelperUtil() {
   }

   /**
    * Strictly scans ONLY the player's hotbar (slots 0..8). Never reads or swaps main inventory (9..35).
    */
   public static int findHotbarSlot(LocalPlayer player, Predicate<ItemStack> predicate) {
      if (player == null || predicate == null) {
         return -1;
      }
      for (int i = 0; i < 9; i++) {
         ItemStack stack = player.getInventory().getItem(i);
         if (!stack.isEmpty() && predicate.test(stack)) {
            return i;
         }
      }
      return -1;
   }

   public static boolean isItemReady(LocalPlayer player, ItemStack stack) {
      return !player.getCooldowns().isOnCooldown(stack);
   }

   public static boolean triggerQuickUse(LocalPlayer player, Predicate<ItemStack> matcher, String displayName, QuickUseState state) {
      if (player == null || mc.gameMode == null || state.pendingTicks > 0) {
         return false;
      }
      int slot = findHotbarSlot(player, matcher);
      if (slot == -1) {
         notifyShort("Предмет не найден в хотбаре: " + displayName);
         return false;
      }
      ItemStack stack = player.getInventory().getItem(slot);
      if (!isItemReady(player, stack)) {
         notifyShort("КД на: " + displayName);
         return false;
      }
      int prev = player.getInventory().getSelectedSlot();
      if (prev != slot) {
         player.getInventory().setSelectedSlot(slot);
      }
      mc.gameMode.useItem(player, InteractionHand.MAIN_HAND);
      if (prev != slot) {
         state.restoreSlot = prev;
         state.pendingTicks = 2;
      }
      return true;
   }

   public static void tickQuickRestore(LocalPlayer player, QuickUseState state) {
      if (player == null || state.pendingTicks <= 0) {
         return;
      }
      state.pendingTicks--;
      if (state.pendingTicks == 0 && state.restoreSlot >= 0 && state.restoreSlot < 9) {
         player.getInventory().setSelectedSlot(state.restoreSlot);
         state.restoreSlot = -1;
      }
   }

   public static void notifyShort(String msg) {
      NotificationService ns = NotificationService.getInstance();
      if (ns != null) {
         ns.show(msg, 2200L);
      } else if (mc.player != null) {
         mc.player.displayClientMessage(Component.literal("§b[NeverVisuals] §f" + msg), false);
      }
   }

   public static void drawFullBox(Pose entry, AABB box, int color) {
      Render3DUtil.drawBox(entry, box, color, 1.8F, true, true, true);
   }

   public static void drawFloorGridOutline(Pose entry, AABB box, double floorY, int color) {
      int bright = ColorUtil.multAlpha(color, 0.95F);
      Vec3 c0 = new Vec3(box.minX, floorY, box.minZ);
      Vec3 c1 = new Vec3(box.maxX, floorY, box.minZ);
      Vec3 c2 = new Vec3(box.maxX, floorY, box.maxZ);
      Vec3 c3 = new Vec3(box.minX, floorY, box.maxZ);
      Render3DUtil.drawLine(entry, c0, c1, bright, bright, 2.4F, true);
      Render3DUtil.drawLine(entry, c1, c2, bright, bright, 2.4F, true);
      Render3DUtil.drawLine(entry, c2, c3, bright, bright, 2.4F, true);
      Render3DUtil.drawLine(entry, c3, c0, bright, bright, 2.4F, true);
      double tickH = Math.min(1.2, Math.max(0.4, (box.maxY - floorY) * 0.25));
      Render3DUtil.drawLine(entry, c0, c0.add(0.0, tickH, 0.0), bright, bright, 2.2F, true);
      Render3DUtil.drawLine(entry, c1, c1.add(0.0, tickH, 0.0), bright, bright, 2.2F, true);
      Render3DUtil.drawLine(entry, c2, c2.add(0.0, tickH, 0.0), bright, bright, 2.2F, true);
      Render3DUtil.drawLine(entry, c3, c3.add(0.0, tickH, 0.0), bright, bright, 2.2F, true);
   }

   public record SnowballImpact(Vec3 landing, double distance, String hitPlayerName) {
   }

   public static SnowballImpact computeSnowballImpact(LocalPlayer player, ClientLevel level) {
      if (player == null || level == null) {
         return null;
      }
      Vec3 start = player.getEyePosition(1.0F).add(0.0, -0.1, 0.0);
      Vec3 pos = start;
      Vec3 look = player.getViewVector(1.0F).normalize();
      Vec3 vel = look.scale(1.5);
      Vec3 landing = pos;
      String hitName = null;

      for (int i = 0; i < 100; i++) {
         Vec3 next = pos.add(vel);
         HitResult blockHit = level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
         Vec3 segEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : next;

         AABB searchBox = new AABB(pos, segEnd).inflate(0.5);
         double bestDist = pos.distanceToSqr(segEnd);
         Vec3 entityHitPos = null;
         Entity hitEntity = null;
         for (Entity e : level.getEntities(player, searchBox, ent -> ent.isPickable() && ent.isAlive())) {
            AABB ebb = e.getBoundingBox().inflate(0.3);
            var opt = ebb.clip(pos, segEnd);
            if (opt.isPresent()) {
               double d = pos.distanceToSqr(opt.get());
               if (d < bestDist) {
                  bestDist = d;
                  entityHitPos = opt.get();
                  hitEntity = e;
               }
            }
         }
         if (entityHitPos != null) {
            landing = entityHitPos;
            if (hitEntity instanceof net.minecraft.world.entity.player.Player p) {
               hitName = p.getName().getString();
            }
            break;
         }
         if (blockHit.getType() != HitResult.Type.MISS) {
            landing = segEnd;
            break;
         }
         pos = next;
         landing = next;
         vel = vel.scale(0.99).add(0.0, -0.03, 0.0);
         if (pos.y < level.getMinY() - 16) {
            break;
         }
      }
      return new SnowballImpact(landing, start.distanceTo(landing), hitName);
   }

   public static void drawBlockAlignedBox(Pose entry, Vec3 center, int radiusX, int downY, int upY, int radiusZ, int color) {
      int cx = (int)Math.floor(center.x);
      int cy = (int)Math.floor(center.y);
      int cz = (int)Math.floor(center.z);
      AABB box = new AABB(
         cx - radiusX,
         cy - downY,
         cz - radiusZ,
         cx + radiusX + 1,
         cy + upY,
         cz + radiusZ + 1
      );
      drawFullBox(entry, box, color);
   }

   public static void drawZoneBox(Pose entry, Vec3 center, double radius, double heightDown, double heightUp, int color) {
      AABB box = new AABB(
         center.x - radius,
         center.y - heightDown,
         center.z - radius,
         center.x + radius,
         center.y + heightUp,
         center.z + radius
      );
      drawFullBox(entry, box, color);
   }

   public static void drawZoneBox(Pose entry, Vec3 center, double radius, int color) {
      drawZoneBox(entry, center, radius, 1.0, Math.max(4.0, Math.min(radius, 8.0)), color);
   }

   public static void drawSnowballPreview(Pose entry, LocalPlayer player, ClientLevel level, double impactRadius, double impactHeight, int color) {
      if (player == null || level == null) {
         return;
      }
      Vec3 pos = player.getEyePosition(1.0F).add(0.0, -0.1, 0.0);
      Vec3 look = player.getViewVector(1.0F).normalize();
      Vec3 vel = look.scale(1.5);
      int lineColor = ColorUtil.multAlpha(color, 0.85F);
      Vec3 landing = pos;
      boolean hit = false;

      for (int i = 0; i < 100; i++) {
         Vec3 next = pos.add(vel);
         HitResult blockHit = level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
         Vec3 segEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : next;

         AABB searchBox = new AABB(pos, segEnd).inflate(0.5);
         double bestDist = pos.distanceToSqr(segEnd);
         Vec3 entityHitPos = null;
         for (Entity e : level.getEntities(player, searchBox, ent -> ent.isPickable() && ent.isAlive())) {
            AABB ebb = e.getBoundingBox().inflate(0.3);
            var opt = ebb.clip(pos, segEnd);
            if (opt.isPresent()) {
               double d = pos.distanceToSqr(opt.get());
               if (d < bestDist) {
                  bestDist = d;
                  entityHitPos = opt.get();
               }
            }
         }

         if (entityHitPos != null) {
            Render3DUtil.drawLine(entry, pos, entityHitPos, lineColor, lineColor, 1.8F, true);
            landing = entityHitPos;
            hit = true;
            break;
         }

         Render3DUtil.drawLine(entry, pos, segEnd, lineColor, lineColor, 1.8F, true);
         if (blockHit.getType() != HitResult.Type.MISS) {
            landing = segEnd;
            hit = true;
            break;
         }

         pos = next;
         landing = next;
         vel = vel.scale(0.99).add(0.0, -0.03, 0.0);
         if (pos.y < level.getMinY() - 16) {
            break;
         }
      }

      if (hit || landing != null) {
         drawZoneBox(entry, landing, impactRadius, 1.0, impactHeight, color);
      }
   }

   public static boolean hasLoreOrCustomName(ItemStack stack) {
      if (stack == null || stack.isEmpty()) {
         return false;
      }
      if (stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME) != null) {
         return true;
      }
      var lore = stack.get(net.minecraft.core.component.DataComponents.LORE);
      return lore != null && !lore.lines().isEmpty();
   }

   public static boolean isCustomNamed(ItemStack stack) {
      return hasLoreOrCustomName(stack);
   }

   public static String getCleanTitle(ItemStack stack) {
      if (stack == null || stack.isEmpty()) {
         return "";
      }
      StringBuilder sb = new StringBuilder();
      Component custom = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
      if (custom != null) {
         sb.append(custom.getString()).append(' ');
      }
      Component hover = stack.getHoverName();
      if (hover != null) {
         sb.append(hover.getString());
      }
      return sb.toString().replaceAll("[§&][0-9a-fA-Fk-oK-OrR]", "").toLowerCase(java.util.Locale.ROOT);
   }

   public static boolean titleContains(ItemStack stack, String... keywords) {
      String clean = getCleanTitle(stack);
      if (clean.isEmpty()) {
         return false;
      }
      for (String kw : keywords) {
         if (clean.contains(kw)) {
            return true;
         }
      }
      return false;
   }

   public static boolean titleContainsWord(ItemStack stack, String word) {
      String clean = getCleanTitle(stack);
      if (clean.isEmpty()) {
         return false;
      }
      java.util.regex.Pattern p = java.util.regex.Pattern.compile("(?:^|[^\\p{L}])" + java.util.regex.Pattern.quote(word) + "(?:$|[^\\p{L}])");
      return p.matcher(clean).find();
   }

   public static boolean nameContains(ItemStack stack, String... keywords) {
      if (stack == null || stack.isEmpty()) {
         return false;
      }
      StringBuilder sb = new StringBuilder();
      Component custom = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
      if (custom != null) {
         sb.append(custom.getString()).append(' ');
      }
      Component hover = stack.getHoverName();
      if (hover != null) {
         sb.append(hover.getString()).append(' ');
      }
      var lore = stack.get(net.minecraft.core.component.DataComponents.LORE);
      if (lore != null) {
         for (Component line : lore.lines()) {
            sb.append(line.getString()).append(' ');
         }
      }
      String clean = sb.toString().replaceAll("[§&][0-9a-fA-Fk-oK-OrR]", "").toLowerCase(java.util.Locale.ROOT);
      for (String kw : keywords) {
         if (clean.contains(kw)) {
            return true;
         }
      }
      return false;
   }

   public static boolean matchesItem(ItemStack stack, Item item, boolean onlyNamed) {
      if (!stack.is(item)) {
         return false;
      }
      return !onlyNamed || hasLoreOrCustomName(stack);
   }

   public static final class QuickUseState {
      public int restoreSlot = -1;
      public int pendingTicks = 0;
   }
}
