package dev.nevervisuals.implement.features.modules.client;

import net.minecraft.world.effect.MobEffects;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.base.util.other.Instance;

public class AutoSprint extends Module {
   private boolean holdingSprint = false;

   public static AutoSprint getInstance() {
      return Instance.get(AutoSprint.class);
   }

   public AutoSprint() {
      super("module.autosprint.name", ModuleCategory.CLIENT);
      this.setup();
   }

   @Override
   public void deactivate() {
      if (this.holdingSprint && mc.options != null) {
         mc.options.keySprint.setDown(false);
         this.holdingSprint = false;
      }
      super.deactivate();
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.options == null) {
         return;
      }
      if (mc.screen != null) {
         if (this.holdingSprint) {
            mc.options.keySprint.setDown(false);
            this.holdingSprint = false;
         }
         return;
      }
      boolean canSprint = mc.options.keyUp.isDown()
         && !mc.player.isInWater()
         && !mc.player.isUnderWater()
         && !mc.player.isInLava()
         && !mc.player.isShiftKeyDown()
         && !mc.player.isCrouching()
         && !mc.player.horizontalCollision
         && !mc.player.isUsingItem()
         && !mc.player.isPassenger()
         && !mc.player.isFallFlying()
         && (mc.player.getFoodData().getFoodLevel() > 6 || mc.player.getAbilities().mayfly)
         && !mc.player.hasEffect(MobEffects.BLINDNESS);
      if (canSprint) {
         mc.options.keySprint.setDown(true);
         this.holdingSprint = true;
      } else if (this.holdingSprint) {
         mc.options.keySprint.setDown(false);
         this.holdingSprint = false;
      }
   }
}
