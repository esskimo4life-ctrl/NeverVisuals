package dev.nevervisuals.implement.features.modules.visuals;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.MultiSelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.repository.friend.FriendUtils;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Tints each worn armor piece directly on players (self, enemies, friends) based on its durability:
 *   100%-75%: Greenish  |  75%-50%: Yellow  |  50%-25%: Orange  |  25%-10%: Bright Red  |  <=10%: Dark Red
 * Preserves the original armor material texture & shading.
 */
public class ArmorDurability extends Module {
   public final MultiSelectSetting targets = new MultiSelectSetting("setting.armordurability.targets.name", "setting.armordurability.targets.desc")
      .value("Себя", "Противников", "Друзей")
      .selected("Себя", "Противников", "Друзей");

   public final ValueSetting intensity = new ValueSetting("setting.armordurability.intensity.name", "setting.armordurability.intensity.desc")
      .setValue(0.62F)
      .range(0.25F, 1.0F);

   public final BooleanSetting pulseCritical = new BooleanSetting("setting.armordurability.pulse.name", "setting.armordurability.pulse.desc")
      .setValue(true);

   public final BooleanSetting boostDarkArmor = new BooleanSetting("setting.armordurability.darkboost.name", "setting.armordurability.darkboost.desc")
      .setValue(true);

   public static ArmorDurability getInstance() {
      return Instance.get(ArmorDurability.class);
   }

   public ArmorDurability() {
      super("module.armordurability.name", ModuleCategory.VISUALS);
      this.setup(this.targets, this.intensity, this.pulseCritical, this.boostDarkArmor);
   }

   public static int tierColor(float pct, boolean pulse) {
      if (pct > 0.75F) {
         return 0xFF4ADE80; // 100%..75% green
      }
      if (pct > 0.50F) {
         return 0xFFFACC15; // 75%..50% yellow
      }
      if (pct > 0.25F) {
         return 0xFFFB923C; // 50%..25% orange
      }
      if (pct > 0.10F) {
         return 0xFFFF2424; // 25%..10% bright red
      }
      if (pulse) {
         float k = 0.5F + 0.5F * (float)Math.sin(System.currentTimeMillis() * 0.011);
         return ColorUtil.overCol(0xFF7A0606, 0xFFCC1212, k) | 0xFF000000;
      }
      return 0xFF990A0A; // <=10% dark red
   }

   private static boolean matchesTarget(ArmorDurability mod, Object renderState) {
      if (!(renderState instanceof AvatarRenderState avatar)) {
         return false;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.player == null || mc.level == null) {
         return false;
      }
      boolean isSelf = avatar.id == mc.player.getId();
      if (isSelf) {
         return mod.targets.isSelected("Себя");
      }
      if (mc.level.getEntity(avatar.id) instanceof Player player) {
         if (FriendUtils.isFriend(player)) {
            return mod.targets.isSelected("Друзей");
         }
         return mod.targets.isSelected("Противников");
      }
      return false;
   }

   private static float durabilityPct(ItemStack stack) {
      if (stack == null || stack.isEmpty() || !stack.isDamageableItem() || stack.getMaxDamage() <= 0) {
         return -1.0F;
      }
      return Mth.clamp(1.0F - (float)stack.getDamageValue() / (float)stack.getMaxDamage(), 0.0F, 1.0F);
   }

   public static int resolveTint(Object renderState, ItemStack stack, int originalColor) {
      ArmorDurability mod = getInstance();
      if (mod == null || !mod.isEnabled() || !matchesTarget(mod, renderState)) {
         return originalColor;
      }
      float pct = durabilityPct(stack);
      if (pct < 0.0F) {
         return originalColor;
      }
      int durCol = tierColor(pct, mod.pulseCritical.isValue());
      float k = mod.intensity.getValue();
      // Preserve alpha channel from originalColor while blending RGB smoothly toward durability tier color
      int origA = (originalColor >>> 24) & 0xFF;
      int alpha = origA == 0 ? 0xFF : origA;
      int blended = ColorUtil.overCol(originalColor | 0xFF000000, durCol, k);
      return (alpha << 24) | (blended & 0x00FFFFFF);
   }

   public static int resolveOverlayColor(Object renderState, ItemStack stack) {
      ArmorDurability mod = getInstance();
      if (mod == null || !mod.isEnabled() || !mod.boostDarkArmor.isValue() || !matchesTarget(mod, renderState)) {
         return 0;
      }
      float pct = durabilityPct(stack);
      if (pct < 0.0F) {
         return 0;
      }
      int durCol = tierColor(pct, mod.pulseCritical.isValue());
      String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
      boolean isDark = id.contains("netherite") || id.contains("black") || id.contains("gray");
      float alpha = (isDark ? 0.34F : 0.18F) * mod.intensity.getValue();
      int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
      return (a << 24) | (durCol & 0x00FFFFFF);
   }
}
