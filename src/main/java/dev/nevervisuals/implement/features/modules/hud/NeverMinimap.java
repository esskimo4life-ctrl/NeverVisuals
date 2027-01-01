package dev.nevervisuals.implement.features.modules.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;

/**
 * Tactical obsidian minimap HUD module with automatic compliance for FunTime & HolyWorld:
 * - On FT / HW servers (when HW/FT Safe is enabled), entity/player/mob radar dots are hidden
 *   and surface-only rendering is enforced; an emerald "FT Safe" / "HW Safe" badge is shown.
 * - On all other servers & singleplayer, full radar, waypoints and death point are available.
 */
public class NeverMinimap extends Module {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final File WAYPOINT_FILE = new File("./NeverVisuals/files/minimap_waypoints.json");

   public final SelectSetting shape = new SelectSetting("Форма", "Форма рамки миникарты")
      .value("Круглая", "Квадратная")
      .selected("Круглая");

   public final BooleanSetting rotateWithPlayer = new BooleanSetting("Поворот с игроком", "Вращать карту по направлению взгляда")
      .setValue(true);

   public final ValueSetting mapSize = new ValueSetting("Размер карты", "Размер виджета миникарты в пикселях")
      .setValue(96.0F)
      .range(64.0F, 148.0F);

   public final ValueSetting zoom = new ValueSetting("Масштаб", "Увеличение миникарты")
      .setValue(1.0F)
      .range(0.5F, 2.5F);

   public final BooleanSetting hwFtSafeMode = new BooleanSetting("HW/FT Safe", "Автоматически скрывает игроков и мобов на HolyWorld и FunTime")
      .setValue(true);

   public final BooleanSetting showPlayers = new BooleanSetting("Игроки", "Показывать игроков (отключается на HW/FT)")
      .setValue(true);

   public final BooleanSetting showFriends = new BooleanSetting("Друзья", "Выделять друзей цветом темы (отключается на HW/FT)")
      .setValue(true);

   public final BooleanSetting showMobs = new BooleanSetting("Мобы", "Показывать ближайших мобов (отключается на HW/FT)")
      .setValue(false);

   public final BooleanSetting showDeathPoint = new BooleanSetting("Точка смерти", "Отмечать место последней смерти на карте")
      .setValue(true);

   public final BooleanSetting showCoords = new BooleanSetting("Координаты", "Показывать координаты под миникартой")
      .setValue(true);

   private final List<Waypoint> waypoints = new ArrayList<>();
   private boolean waypointsLoaded = false;

   private boolean lastAlive = true;
   private boolean hasDeath = false;
   private double deathX;
   private double deathY;
   private double deathZ;
   private String deathDim = "";

   private String cachedBadge;
   private long lastBadgeCheckMs;

   public static NeverMinimap getInstance() {
      return Instance.get(NeverMinimap.class);
   }

   public NeverMinimap() {
      super("NeverMinimap", ModuleCategory.HUD);
      ButtonSetting addWpBtn = new ButtonSetting("Метка здесь", "Сохранить путевую точку на текущих координатах")
         .onClick(this::addWaypointHere);
      ButtonSetting clearWpBtn = new ButtonSetting("Очистить метки", "Удалить все метки текущего сервера")
         .onClick(this::clearCurrentServerWaypoints);
      this.setup(
         this.shape,
         this.rotateWithPlayer,
         this.mapSize,
         this.zoom,
         this.hwFtSafeMode,
         this.showPlayers,
         this.showFriends,
         this.showMobs,
         this.showDeathPoint,
         this.showCoords,
         addWpBtn,
         clearWpBtn
      );
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (mc.player == null || mc.level == null) {
         return;
      }
      boolean alive = mc.player.isAlive() && mc.player.getHealth() > 0.0F;
      if (this.lastAlive && !alive) {
         this.hasDeath = true;
         this.deathX = mc.player.getX();
         this.deathY = mc.player.getY();
         this.deathZ = mc.player.getZ();
         this.deathDim = this.currentDimension();
      }
      this.lastAlive = alive;
   }

   public String getComplianceBadge() {
      if (!this.hwFtSafeMode.isValue()) {
         return null;
      }
      long now = System.currentTimeMillis();
      if (now - this.lastBadgeCheckMs < 1000L) {
         return this.cachedBadge;
      }
      this.lastBadgeCheckMs = now;
      this.cachedBadge = detectRestrictedServer();
      return this.cachedBadge;
   }

   public boolean isRadarAllowed() {
      return this.getComplianceBadge() == null;
   }

   private static String detectRestrictedServer() {
      StringBuilder haystack = new StringBuilder();
      ServerData server = mc.getCurrentServer();
      if (server != null) {
         if (server.ip != null) {
            haystack.append(' ').append(server.ip.toLowerCase(Locale.ROOT));
         }
         if (server.name != null) {
            haystack.append(' ').append(server.name.toLowerCase(Locale.ROOT));
         }
      }
      if (mc.level != null) {
         try {
            Scoreboard sb = mc.level.getScoreboard();
            Objective sidebar = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
            if (sidebar != null && sidebar.getDisplayName() != null) {
               haystack.append(' ').append(sidebar.getDisplayName().getString().toLowerCase(Locale.ROOT));
            }
         } catch (Throwable ignored) {
         }
      }
      String s = haystack.toString();
      if (s.contains("funtime") || s.contains("fun-time") || s.contains("ft.su") || s.contains("mc.funtime")) {
         return "FT Safe";
      }
      if (s.contains("holyworld") || s.contains("holy-world") || s.contains("hw.su") || (s.contains("holy") && s.contains("lite"))) {
         return "HW Safe";
      }
      return null;
   }

   public String currentServerKey() {
      if (mc.isLocalServer()) {
         return "local";
      }
      ServerData srv = mc.getCurrentServer();
      return srv != null && srv.ip != null ? srv.ip.toLowerCase(Locale.ROOT) : "local";
   }

   public String currentDimension() {
      return mc.level != null ? mc.level.dimension().identifier().toString() : "minecraft:overworld";
   }

   public List<Waypoint> getCurrentWaypoints() {
      this.ensureLoaded();
      String srv = this.currentServerKey();
      String dim = this.currentDimension();
      List<Waypoint> out = new ArrayList<>();
      for (Waypoint wp : this.waypoints) {
         if (srv.equalsIgnoreCase(wp.server) && dim.equalsIgnoreCase(wp.dimension)) {
            out.add(wp);
         }
      }
      return out;
   }

   public boolean hasDeathInCurrentDim() {
      return this.hasDeath && this.deathDim.equalsIgnoreCase(this.currentDimension());
   }

   public double getDeathX() {
      return this.deathX;
   }

   public double getDeathY() {
      return this.deathY;
   }

   public double getDeathZ() {
      return this.deathZ;
   }

   private void addWaypointHere() {
      if (mc.player == null || mc.level == null) {
         return;
      }
      this.ensureLoaded();
      String srv = this.currentServerKey();
      String dim = this.currentDimension();
      int count = 1;
      for (Waypoint wp : this.waypoints) {
         if (srv.equalsIgnoreCase(wp.server)) {
            count++;
         }
      }
      int[] palette = {0xFF38BDF8, 0xFFA855F7, 0xFF34D399, 0xFFFBBF24, 0xFFFB7185};
      int col = palette[(count - 1) % palette.length];
      this.waypoints.add(new Waypoint("WP #" + count, mc.player.getX(), mc.player.getY(), mc.player.getZ(), srv, dim, col));
      this.saveWaypoints();
   }

   private void clearCurrentServerWaypoints() {
      this.ensureLoaded();
      String srv = this.currentServerKey();
      this.waypoints.removeIf(wp -> srv.equalsIgnoreCase(wp.server));
      this.saveWaypoints();
   }

   private void ensureLoaded() {
      if (this.waypointsLoaded) {
         return;
      }
      this.waypointsLoaded = true;
      if (!WAYPOINT_FILE.exists()) {
         return;
      }
      try (FileReader reader = new FileReader(WAYPOINT_FILE, StandardCharsets.UTF_8)) {
         Type type = new TypeToken<List<Waypoint>>() {}.getType();
         List<Waypoint> loaded = GSON.fromJson(reader, type);
         if (loaded != null) {
            this.waypoints.clear();
            this.waypoints.addAll(loaded);
         }
      } catch (Throwable ignored) {
      }
   }

   private void saveWaypoints() {
      try {
         File parent = WAYPOINT_FILE.getParentFile();
         if (parent != null && !parent.exists()) {
            //noinspection ResultOfMethodCallIgnored
            parent.mkdirs();
         }
         try (FileWriter writer = new FileWriter(WAYPOINT_FILE, StandardCharsets.UTF_8)) {
            GSON.toJson(this.waypoints, writer);
         }
      } catch (Throwable ignored) {
      }
   }

   public static final class Waypoint {
      public String name;
      public double x;
      public double y;
      public double z;
      public String server;
      public String dimension;
      public int color;

      public Waypoint() {
      }

      public Waypoint(String name, double x, double y, double z, String server, String dimension, int color) {
         this.name = name;
         this.x = x;
         this.y = y;
         this.z = z;
         this.server = server;
         this.dimension = dimension;
         this.color = color;
      }
   }
}
