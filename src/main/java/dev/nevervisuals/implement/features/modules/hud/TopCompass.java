package dev.nevervisuals.implement.features.modules.hud;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import java.util.Locale;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;

/**
 * Tactical top direction compass HUD module with waypoints, death marker, friends
 * (auto-hidden on FunTime & HolyWorld when HW/FT Safe is enabled), and active HolyWorld event chip.
 */
public class TopCompass extends Module {
   public final ValueSetting compassWidth = new ValueSetting("Ширина компаса", "Ширина верхней полосы компаса в пикселях")
      .setValue(216.0F)
      .range(140.0F, 320.0F);

   public final BooleanSetting showDegrees = new BooleanSetting("Градусы", "Показывать точный угол направления по центру")
      .setValue(true);

   public final BooleanSetting showWaypoints = new BooleanSetting("Метки", "Показывать путевые точки из NeverMinimap")
      .setValue(true);

   public final BooleanSetting showDeathPoint = new BooleanSetting("Точка смерти", "Показывать маркер последней смерти")
      .setValue(true);

   public final BooleanSetting showFriends = new BooleanSetting("Друзья", "Показывать метки друзей (скрывается на HW/FT)")
      .setValue(true);

   public final BooleanSetting showEvents = new BooleanSetting("Ивенты HW", "Компактный бейдж ближайшего активного ивента HolyWorld")
      .setValue(true);

   public final BooleanSetting hwFtSafeMode = new BooleanSetting("HW/FT Safe", "Автоматически скрывать друзей на HolyWorld и FunTime")
      .setValue(true);

   private boolean cachedFriendsAllowed = true;
   private long lastCheckMs = 0L;

   public static TopCompass getInstance() {
      return Instance.get(TopCompass.class);
   }

   public TopCompass() {
      super("TopCompass", ModuleCategory.HUD);
      this.setup(
         this.compassWidth,
         this.showDegrees,
         this.showWaypoints,
         this.showDeathPoint,
         this.showFriends,
         this.showEvents,
         this.hwFtSafeMode
      );
   }

   public boolean isFriendsAllowed() {
      if (!this.hwFtSafeMode.isValue()) {
         return true;
      }
      NeverMinimap mm = NeverMinimap.getInstance();
      if (mm != null && mm.hwFtSafeMode.isValue()) {
         return mm.getComplianceBadge() == null;
      }
      long now = System.currentTimeMillis();
      if (now - this.lastCheckMs < 1000L) {
         return this.cachedFriendsAllowed;
      }
      this.lastCheckMs = now;
      this.cachedFriendsAllowed = !isRestrictedServer();
      return this.cachedFriendsAllowed;
   }

   private static boolean isRestrictedServer() {
      StringBuilder sb = new StringBuilder();
      ServerData server = mc.getCurrentServer();
      if (server != null) {
         if (server.ip != null) {
            sb.append(' ').append(server.ip.toLowerCase(Locale.ROOT));
         }
         if (server.name != null) {
            sb.append(' ').append(server.name.toLowerCase(Locale.ROOT));
         }
      }
      if (mc.level != null) {
         try {
            Scoreboard board = mc.level.getScoreboard();
            Objective obj = board.getDisplayObjective(DisplaySlot.SIDEBAR);
            if (obj != null && obj.getDisplayName() != null) {
               sb.append(' ').append(obj.getDisplayName().getString().toLowerCase(Locale.ROOT));
            }
         } catch (Throwable ignored) {
         }
      }
      String s = sb.toString();
      return s.contains("funtime") || s.contains("fun-time") || s.contains("ft.su") || s.contains("mc.funtime")
         || s.contains("holyworld") || s.contains("holy-world") || s.contains("hw.su") || (s.contains("holy") && s.contains("lite"));
   }
}
