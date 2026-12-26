package dev.nevervisuals.implement.features.modules.visuals.stylehub;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ItemLore;
import dev.nevervisuals.implement.features.modules.visuals.StyleHub;

public final class StyleHubModelResolver {
   private static final Map<String, Identifier> ID_CACHE = new ConcurrentHashMap<>();
   private static final Identifier[] INV_FRAME_CACHE = new Identifier[256];

   public static Identifier cachedId(String namespace, String path) {
      return ID_CACHE.computeIfAbsent(namespace + ":" + path, k -> Identifier.fromNamespaceAndPath(namespace, path));
   }

   public static ItemStack applyRenderCopy(ItemStack stack) {
      if (stack == null || stack.isEmpty()) {
         return stack;
      }
      StyleHub mod = StyleHub.getInstance();
      if (mod == null || !mod.isEnabled()) {
         return stack;
      }
      Identifier current = stack.get(DataComponents.ITEM_MODEL);
      if (current != null) {
         String ns = current.getNamespace();
         if ("swordstyle".equals(ns) || "macestyle".equals(ns) || "applestyle".equals(ns) || "talismanindication".equals(ns)) {
            return stack;
         }
      }

      StyleHubState st = StyleHubState.get();
      Item item = stack.getItem();
      Identifier override = null;

      if (item == Items.NETHERITE_SWORD || item == Items.DIAMOND_SWORD) {
         int pick = item == Items.DIAMOND_SWORD ? st.diamondSwordPick : st.netheriteSwordPick;
         if (pick >= 0 && pick < StyleHubCatalog.SWORDS.length) {
            override = cachedId("swordstyle", "s" + pick);
         }
      } else if (item == Items.MACE) {
         if (st.macePick >= 0 && st.macePick < StyleHubCatalog.MACES.length) {
            override = cachedId("macestyle", "s" + st.macePick);
         }
      } else if (item == Items.ENCHANTED_GOLDEN_APPLE) {
         if (st.applePick >= 0 && st.applePick < StyleHubCatalog.APPLES.length) {
            override = cachedId("applestyle", "s" + st.applePick);
         }
      } else if (mod.enableTalismans.isValue()) {
         if (item == Items.TOTEM_OF_UNDYING && !st.talismanStyles.isEmpty()) {
            override = resolveTalisman(stack, st);
         } else if (item == Items.PLAYER_HEAD && !st.sphereStyles.isEmpty()) {
            override = resolveSphere(stack, st);
         }
      }

      if (override == null || override.equals(current)) {
         return stack;
      }
      ItemStack copy = stack.copy();
      copy.set(DataComponents.ITEM_MODEL, override);
      return copy;
   }

   private static Identifier resolveTalisman(ItemStack stack, StyleHubState st) {
      StyleHubCatalog.TalismanType type = null;
      CustomModelData cmd = stack.get(DataComponents.CUSTOM_MODEL_DATA);
      if (cmd != null) {
         Float f = cmd.getFloat(0);
         if (f != null) {
            type = StyleHubCatalog.TalismanType.fromCmd(Math.round(f));
         }
      }
      if (type == null) {
         Component customName = stack.get(DataComponents.CUSTOM_NAME);
         if (customName != null) {
            type = StyleHubCatalog.TalismanType.fromName(StyleHubCatalog.normalize(customName.getString()));
         }
      }
      if (type == null) {
         return null;
      }
      String styleId = st.getTalismanStyle(type);
      if (styleId == null || styleId.isEmpty()) {
         return null;
      }
      return cachedId("talismanindication", StyleHubCatalog.talismanModelPath(styleId, type));
   }

   private static Identifier resolveSphere(ItemStack stack, StyleHubState st) {
      StyleHubCatalog.SphereType type = null;
      Component customName = stack.get(DataComponents.CUSTOM_NAME);
      if (customName != null) {
         type = StyleHubCatalog.SphereType.fromName(StyleHubCatalog.normalize(customName.getString()));
      }
      if (type == null) {
         ItemLore lore = stack.get(DataComponents.LORE);
         if (lore != null) {
            for (Component line : lore.lines()) {
               String norm = StyleHubCatalog.normalize(line.getString());
               type = StyleHubCatalog.SphereType.fromLore(norm);
               if (type == null) {
                  type = StyleHubCatalog.SphereType.fromName(norm);
               }
               if (type != null) {
                  break;
               }
            }
         }
      }
      if (type == null) {
         return null;
      }
      String styleId = st.getSphereStyle(type);
      if (styleId == null || styleId.isEmpty()) {
         return null;
      }
      String path = StyleHubCatalog.sphereModelPath(styleId, type);
      return path == null ? null : cachedId("talismanindication", path);
   }

   public static Identifier resolveInventoryTexture(Identifier original) {
      StyleHub mod = StyleHub.getInstance();
      if (mod == null || !mod.isEnabled() || !mod.enableInventory.isValue()) {
         return original;
      }
      int inv = StyleHubState.get().inventoryPick;
      if (inv < 0 || inv >= StyleHubCatalog.INVENTORIES.length) {
         return original;
      }
      int frame = currentInventoryFrame(inv);
      return inventoryFrameTexture(inv, frame);
   }

   public static int currentInventoryFrame(int inv) {
      int frames = StyleHubCatalog.INV_FRAMES[inv];
      int time = Math.max(1, StyleHubCatalog.INV_TIMES[inv]);
      if (frames <= 1) {
         return 0;
      }
      return Math.floorMod(System.nanoTime() / (50_000_000L * time), frames);
   }

   public static Identifier inventoryFrameTexture(int inv, int frame) {
      return cachedId("stylehub", "textures/invs/" + inv + "/" + frame + ".png");
   }

   private StyleHubModelResolver() {
   }
}
