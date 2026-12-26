package dev.nevervisuals.implement.features.modules.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.player.Player;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.notification.NotificationService;
import dev.nevervisuals.base.util.other.Instance;

public class CheatDetector extends Module {
   private final Map<UUID, PlayerMonitor> monitors = new HashMap<>();

   public static CheatDetector getInstance() {
      return Instance.get(CheatDetector.class);
   }

   public CheatDetector() {
      super("module.cheatdetector.name", ModuleCategory.CLIENT);
      this.setup();
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.level == null || mc.player == null) {
         this.monitors.clear();
         return;
      }

      long now = System.currentTimeMillis();
      for (Player player : mc.level.players()) {
         if (player == mc.player || player.isCreative() || player.isSpectator() || player.isFallFlying() || player.isPassenger()) {
            continue;
         }
         PlayerMonitor mon = this.monitors.computeIfAbsent(player.getUUID(), id -> new PlayerMonitor(player.getX(), player.getZ()));
         double dx = player.getX() - mon.lastX;
         double dz = player.getZ() - mon.lastZ;
         double horizSpeed = Math.hypot(dx, dz);
         mon.lastX = player.getX();
         mon.lastZ = player.getZ();

         if (!player.onGround() && !player.isInWater() && !player.isInLava() && !player.onClimbable()) {
            mon.airTicks++;
         } else {
            mon.airTicks = 0;
         }

         if (now - mon.lastFlagMs < 6000L) {
            continue;
         }

         if (mon.airTicks > 45 && player.getDeltaMovement().y >= -0.05) {
            mon.lastFlagMs = now;
            this.flag(player.getName().getString(), "Flight / AirStuck");
         } else if (horizSpeed > 1.25 && horizSpeed < 10.0 && player.onGround()) {
            mon.lastFlagMs = now;
            this.flag(player.getName().getString(), "Speed");
         }
      }
   }

   private void flag(String name, String check) {
      NotificationService ns = NotificationService.getInstance();
      if (ns != null) {
         ns.show("[CheatDetector] " + name + " -> " + check, 2600L);
      }
   }

   private static final class PlayerMonitor {
      double lastX;
      double lastZ;
      int airTicks = 0;
      long lastFlagMs = 0L;

      PlayerMonitor(double x, double z) {
         this.lastX = x;
         this.lastZ = z;
      }
   }
}
