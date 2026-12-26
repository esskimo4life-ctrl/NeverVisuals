package dev.nevervisuals.implement.features.modules.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;

/**
 * Highlights Mace slots in the hotbar with a Red -> Orange -> Green gradient indicating smash damage charge.
 */
public final class MaceIndicator extends Module {
   private static final int COLOR_RED = 0xFFEF4444;
   private static final int COLOR_ORANGE = 0xFFF97316;
   private static final int COLOR_GREEN = 0xFF22C55E;

   public final BooleanSetting onlyWhenHeld = new BooleanSetting("setting.maceindicator.onlyheld.name", "setting.maceindicator.onlyheld.desc")
      .setValue(true);
   public final BooleanSetting showDamage = new BooleanSetting("setting.maceindicator.damage.name", "setting.maceindicator.damage.desc")
      .setValue(true);
   public final BooleanSetting showBar = new BooleanSetting("setting.maceindicator.bar.name", "setting.maceindicator.bar.desc")
      .setValue(true);

   public static MaceIndicator getInstance() {
      return Instance.get(MaceIndicator.class);
   }

   public MaceIndicator() {
      super("module.maceindicator.name", ModuleCategory.HUD);
      this.setup(this.onlyWhenHeld, this.showDamage, this.showBar);
   }

   public static float computeSmashDamage(LocalPlayer player, ItemStack mace) {
      if (player == null || mace == null || !mace.is(Items.MACE)) {
         return 6.0F;
      }
      if (player.onGround() || player.isFallFlying() || player.isInWater() || player.fallDistance <= 1.5) {
         return 6.0F;
      }
      float fall = (float)player.fallDistance;
      float d1 = Math.min(fall, 3.0F);
      float d2 = Math.min(Math.max(fall - 3.0F, 0.0F), 5.0F);
      float d3 = Math.max(fall - 8.0F, 0.0F);
      int densityLvl = getDensityLevel(mace);
      return 6.0F + 4.0F * d1 + 2.0F * d2 + 1.0F * d3 + 0.5F * densityLvl * fall;
   }

   private static int getDensityLevel(ItemStack mace) {
      ItemEnchantments ench = mace.get(DataComponents.ENCHANTMENTS);
      if (ench == null || ench.isEmpty()) {
         return 0;
      }
      for (var entry : ench.entrySet()) {
         String path = entry.getKey().unwrapKey().map(k -> k.identifier().getPath()).orElse("");
         if ("density".equals(path)) {
            return entry.getIntValue();
         }
      }
      return 0;
   }

   public static float computeChargeProgress(float damage) {
      return Mth.clamp((damage - 6.0F) / 28.0F, 0.0F, 1.0F);
   }

   public static int computeColor(float t) {
      float clamped = Mth.clamp(t, 0.0F, 1.0F);
      if (clamped <= 0.5F) {
         return ColorUtil.overCol(COLOR_RED, COLOR_ORANGE, clamped * 2.0F);
      }
      return ColorUtil.overCol(COLOR_ORANGE, COLOR_GREEN, (clamped - 0.5F) * 2.0F);
   }

   public static void renderVanillaOverlay(GuiGraphics context, Font font, ItemStack stack, int x, int y) {
      MaceIndicator mod = getInstance();
      if (mod == null || !mod.isEnabled() || mc.player == null || stack == null || !stack.is(Items.MACE)) {
         return;
      }
      // Only annotate items in vanilla hotbar when custom HotBar module is disabled
      var customHotbar = HotBar.getInstance();
      if (customHotbar != null && customHotbar.isEnabled()) {
         return;
      }
      boolean isHeld = mc.player.getMainHandItem() == stack || mc.player.getOffhandItem() == stack;
      if (mod.onlyWhenHeld.isValue() && !isHeld) {
         return;
      }
      // Skip if this is an inventory/container screen (not HUD hotbar)
      if (mc.screen != null) {
         return;
      }
      drawSlotOverlay(context, font, stack, x, y, mod);
   }

   public static void drawSlotOverlay(GuiGraphics context, Font font, ItemStack stack, int x, int y, MaceIndicator mod) {
      float damage = computeSmashDamage(mc.player, stack);
      float progress = computeChargeProgress(damage);
      int color = computeColor(progress);
      int tintAlpha = Math.round(68 + 34 * progress);
      int tint = (tintAlpha << 24) | (color & 0x00FFFFFF);

      context.fill(x, y, x + 16, y + 16, tint);
      if (mod.showBar.isValue()) {
         int barW = Math.max(2, Math.round(16.0F * Math.max(0.12F, progress)));
         context.fill(x, y + 14, x + 16, y + 16, 0xAA0A0C12);
         context.fill(x, y + 14, x + barW, y + 16, color);
      }
      if (mod.showDamage.isValue() && damage > 6.5F) {
         String dmg = String.valueOf(Math.round(damage));
         var pose = context.pose();
         pose.pushMatrix();
         pose.translate(x + 1.0F, y + 1.0F);
         pose.scale(0.68F, 0.68F);
         context.drawString(font, dmg, 0, 0, 0xFFFFFFFF, true);
         pose.popMatrix();
      }
   }
}
