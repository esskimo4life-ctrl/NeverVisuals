package dev.nevervisuals.implement.features.modules.client;

import net.minecraft.network.chat.Component;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.features.modules.world.Gps;

public class DeathCoords extends Module {
   private final BooleanSetting addWaypoint = new BooleanSetting("setting.deathcoords.waypoint.name", "setting.deathcoords.waypoint.desc")
      .setValue(true);

   private boolean wasDead = false;

   public static DeathCoords getInstance() {
      return Instance.get(DeathCoords.class);
   }

   public DeathCoords() {
      super("module.deathcoords.name", ModuleCategory.CLIENT);
      this.setup(this.addWaypoint);
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.level == null) {
         this.wasDead = false;
         return;
      }
      boolean dead = mc.player.isDeadOrDying();
      if (dead && !this.wasDead) {
         this.wasDead = true;
         int x = mc.player.getBlockX();
         int y = mc.player.getBlockY();
         int z = mc.player.getBlockZ();
         String dim = mc.level.dimension().identifier().getPath();
         mc.player.displayClientMessage(Component.literal("§c[DeathCoords] §fКоординаты смерти: §e" + x + " " + y + " " + z + " §7(" + dim + ")"), false);
         if (this.addWaypoint.isValue()) {
            Gps.addWaypoint("Death", x + 0.5, y, z + 0.5, 0xFFEF4444, true);
         }
      } else if (!dead) {
         this.wasDead = false;
      }
   }
}
