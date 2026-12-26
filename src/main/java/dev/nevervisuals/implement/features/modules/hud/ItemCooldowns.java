package dev.nevervisuals.implement.features.modules.hud;

import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.base.util.other.Instance;

/**
 * Displays remaining cooldown time as a numeric label directly over items on cooldown.
 */
public final class ItemCooldowns extends Module {
   public final BooleanSetting showDecimals = new BooleanSetting("setting.itemcooldowns.decimals.name", "setting.itemcooldowns.decimals.desc")
      .setValue(true);
   public final BooleanSetting darkBackdrop = new BooleanSetting("setting.itemcooldowns.backdrop.name", "setting.itemcooldowns.backdrop.desc")
      .setValue(true);

   public static ItemCooldowns getInstance() {
      return Instance.get(ItemCooldowns.class);
   }

   public ItemCooldowns() {
      super("module.itemcooldowns.name", ModuleCategory.HUD);
      this.setup(this.showDecimals, this.darkBackdrop);
   }

   public static void renderCooldownNumber(GuiGraphics context, Font font, ItemStack stack, int x, int y) {
      ItemCooldowns mod = getInstance();
      if (mod == null || !mod.isEnabled() || mc.player == null || stack == null || stack.isEmpty()) {
         return;
      }
      net.minecraft.world.item.ItemCooldowns cds = mc.player.getCooldowns();
      Identifier group = cds.getCooldownGroup(stack);
      var inst = cds.cooldowns.get(group);
      if (inst == null) {
         return;
      }
      int remTicks = inst.endTime - cds.tickCount;
      if (remTicks <= 0) {
         return;
      }
      float sec = remTicks / 20.0F;
      String label;
      if (sec < 10.0F) {
         label = mod.showDecimals.isValue()
            ? String.format(Locale.US, "%.1f", sec)
            : String.valueOf((int)Math.ceil(sec));
      } else if (sec < 60.0F) {
         label = String.valueOf((int)Math.ceil(sec));
      } else {
         label = ((int)Math.ceil(sec) / 60) + "m";
      }

      int textW = font.width(label);
      float scale = 0.78F;
      float cx = x + 8.0F;
      float cy = y + 8.0F;
      int textColor = sec <= 3.0F ? 0xFFFDE047 : 0xFFFFFFFF;

      var pose = context.pose();
      pose.pushMatrix();
      pose.translate(cx, cy);
      pose.scale(scale, scale);
      int tx = -textW / 2;
      int ty = -4;
      if (mod.darkBackdrop.isValue()) {
         context.fill(tx - 2, ty - 1, tx + textW + 2, ty + 9, 0xA80A0C12);
      }
      context.drawString(font, label, tx, ty, textColor, true);
      pose.popMatrix();
   }
}
