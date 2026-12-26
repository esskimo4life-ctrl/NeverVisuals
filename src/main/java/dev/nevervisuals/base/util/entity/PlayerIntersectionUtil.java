package dev.nevervisuals.base.util.entity;

import com.mojang.blaze3d.platform.InputConstants.Type;
import lombok.Generated;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.implement.menu.MenuScreen;

public final class PlayerIntersectionUtil implements QuickImports {
   public static String getHealthString(float hp) {
      return String.format("%.1f", hp).replace(",", ".").replace(".0", "");
   }

   public static float getHealth(LivingEntity entity) {
      float hp = entity.getHealth() + entity.getAbsorptionAmount();
      return Mth.clamp(hp, 0.0F, entity.getMaxHealth());
   }

   public static Type getKeyType(int key) {
      return key < 8 ? Type.MOUSE : Type.KEYSYM;
   }

   public static boolean isChat(Screen screen) {
      return screen instanceof ChatScreen;
   }

   public static boolean isMenu(Screen screen) {
      return screen instanceof MenuScreen;
   }

   public static boolean isChatOrMenu(Screen screen) {
      return isChat(screen) || isMenu(screen);
   }

   public static boolean nullCheck() {
      return mc.player == null || mc.level == null;
   }

   @Generated
   private PlayerIntersectionUtil() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
