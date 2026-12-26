package dev.nevervisuals.base.util.item;

import lombok.Generated;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import dev.nevervisuals.base.QuickImports;

public final class ItemUtil implements QuickImports {
   public static int maxUseTick(Item item) {
      return maxUseTick(item.getDefaultInstance());
   }

   public static int maxUseTick(ItemStack stack) {
      return switch (stack.getUseAnimation()) {
         case EAT, DRINK -> 32;
         case CROSSBOW, SPEAR -> 10;
         case BOW -> 20;
         case BLOCK -> 0;
         default -> stack.getUseDuration(mc.player);
      };
   }

   @Generated
   private ItemUtil() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
