package dev.nevervisuals.implement.menu.styled;

import net.minecraft.resources.Identifier;
import dev.nevervisuals.api.feature.module.Category;
import dev.nevervisuals.api.feature.module.ModuleCategory;

/**
 * Shared Never Visuals brand logo and monochrome UI/HUD icons for Never Visuals.
 */
public final class UiIcons {
   private UiIcons() {
   }

   public static final String BRAND = "Never Visuals";
   public static final Identifier NEVER_LOGO = Identifier.parse("textures/never_logo_flat.png");
   public static final Identifier SANTA_HAT = Identifier.fromNamespaceAndPath("nevervisuals", "textures/ui/santa_hat.png");

   // Clean 28x28 white monochrome HUD icons (assets/nevervisuals/textures/ui/hud/*.png)
   public static final Identifier HUD_USER = hud("hud_user");
   public static final Identifier HUD_ROLE = hud("hud_role");
   public static final Identifier HUD_FPS = hud("hud_fps");
   public static final Identifier HUD_PING = hud("hud_ping");
   public static final Identifier HUD_SERVER = hud("hud_server");
   public static final Identifier HUD_RAM = hud("hud_ram");
   public static final Identifier HUD_CPU = hud("hud_cpu");
   public static final Identifier HUD_TIME = hud("hud_time");
   public static final Identifier HUD_COORDS = hud("hud_coords");
   public static final Identifier HUD_OVERWORLD = hud("hud_overworld");
   public static final Identifier HUD_NETHER = hud("hud_nether");
   public static final Identifier HUD_SPEED = hud("hud_speed");
   public static final Identifier HUD_TPS = hud("hud_tps");
   public static final Identifier HUD_POTIONS = hud("hud_potions");
   public static final Identifier HUD_COOLDOWNS = hud("hud_cooldowns");
   public static final Identifier HUD_KEYBINDS = hud("hud_keybinds");
   public static final Identifier HUD_INVENTORY = hud("hud_inventory");
   public static final Identifier HUD_CHECK = hud("hud_check");
   public static final Identifier HUD_STAFF = hud("hud_staff");
   public static final Identifier HUD_ENVIRONMENT = hud("hud_environment");

   // ClickGUI icons (assets/nevervisuals/textures/ui/menu/*.png)
   public static final Identifier MENU_BINDKEY = menu("bindkey");
   public static final Identifier MENU_CHECK = menu("check");
   public static final Identifier MENU_CHEV = menu("chev");
   public static final Identifier MENU_CHEVRIGHT = menu("chevright");
   public static final Identifier MENU_PICKER = menu("picker");
   public static final Identifier MENU_SEARCH = menu("search");
   public static final Identifier FIGMA_GEAR = menu("figma_gear");
   public static final Identifier FIGMA_SEARCH = menu("figma_search");
   public static final Identifier FIGMA_CHEV = menu("figma_chev");
   public static final Identifier FIGMA_CHEV_RIGHT = menu("figma_chev_right");
   public static final Identifier MENU_CAT_VISUALS = menu("nav_visuals");
   public static final Identifier MENU_CAT_EFFECTS = menu("nav_effects");
   public static final Identifier MENU_CAT_HUD = menu("nav_hud");
   public static final Identifier MENU_CAT_WORLD = menu("nav_world");
   public static final Identifier MENU_CAT_COSMETICS = menu("nav_cosmetics");
   public static final Identifier MENU_CAT_CLIENT = menu("nav_client");
   public static final Identifier MENU_STAR = menu("nav_star");

   private static Identifier hud(String name) {
      return Identifier.fromNamespaceAndPath("nevervisuals", "textures/ui/hud/" + name + ".png");
   }

   // Server logos (assets/nevervisuals/textures/ui/servers/*.png), drawn untinted
   public static final Identifier SERVER_FUNTIME = server("funtime");
   public static final Identifier SERVER_HOLYWORLD = server("holyworld");
   public static final Identifier SERVER_REALLYWORLD = server("reallyworld");

   private static Identifier server(String name) {
      return Identifier.fromNamespaceAndPath("nevervisuals", "textures/ui/servers/" + name + ".png");
   }

   private static Identifier menu(String name) {
      return Identifier.fromNamespaceAndPath("nevervisuals", "textures/ui/menu/" + name + ".png");
   }

   public static Identifier forCategoryMenu(Category cat) {
      if (cat == ModuleCategory.VISUALS) {
         return MENU_CAT_VISUALS;
      }
      if (cat == ModuleCategory.EFFECTS) {
         return MENU_CAT_EFFECTS;
      }
      if (cat == ModuleCategory.HUD) {
         return MENU_CAT_HUD;
      }
      if (cat == ModuleCategory.WORLD) {
         return MENU_CAT_WORLD;
      }
      if (cat == ModuleCategory.COSMETICS) {
         return MENU_CAT_COSMETICS;
      }
      return MENU_CAT_CLIENT;
   }

   // Navigation icons (assets/nevervisuals/textures/ui/nav/*.png)
   public static final Identifier NAV_COMBAT = nav("combat");
   public static final Identifier NAV_MOVEMENT = nav("movement");
   public static final Identifier NAV_RENDER = nav("render");
   public static final Identifier NAV_PLAYER = nav("player");
   public static final Identifier NAV_MISC = nav("misc");
   public static final Identifier NAV_KEYBOARD = nav("keyboard");
   public static final Identifier NAV_LIST = nav("list");
   public static final Identifier NAV_PAINT = nav("paint");
   public static final Identifier NAV_PROFILE = nav("profile");
   public static final Identifier NAV_FPS = nav("fps");
   public static final Identifier NAV_PING = nav("ping");
   public static final Identifier NAV_TYPETEXT = nav("typetext");
   public static final Identifier NAV_BUTTON = nav("button");

   // General & outline UI icons (assets/nevervisuals/textures/ui/icons/*.png)
   public static final Identifier ICON_PLAYER = icon("player");
   public static final Identifier ICON_COMPUTER = icon("computer");
   public static final Identifier ICON_WIFI = icon("wifi");
   public static final Identifier ICON_TIME = icon("time");
   public static final Identifier ICON_VISUALS = icon("visuals");
   public static final Identifier ICON_MOVEMENT = icon("movement");
   public static final Identifier ICON_MISC = icon("misc");
   public static final Identifier ICON_TARGET = icon("target");
   public static final Identifier ICON_INFO = icon("info");
   public static final Identifier ICON_SUCCESS = icon("success");
   public static final Identifier ICON_WARNING = icon("warning");
   public static final Identifier ICON_CLOUD = icon("cloud");
   public static final Identifier ICON_FRAME = icon("frame");

   public static final Identifier OUTLINE_SEARCH = icon("searchoutline");
   public static final Identifier OUTLINE_KEYS = icon("keysoutline");
   public static final Identifier OUTLINE_CLOCK = icon("clockoutline");
   public static final Identifier OUTLINE_SETTINGS = icon("settingsoutline");
   public static final Identifier OUTLINE_COLLAPSE = icon("sidebarcollapseoutline");
   public static final Identifier OUTLINE_SPARKS = icon("sparksoutline");
   public static final Identifier OUTLINE_BRUSH = icon("brush2line");
   public static final Identifier OUTLINE_BACKPACK = icon("backpackline");
   public static final Identifier OUTLINE_LAYERS = icon("layersoutline");
   public static final Identifier OUTLINE_MONITOR = icon("monitoroutline");
   public static final Identifier OUTLINE_SERVER = icon("server2line");
   public static final Identifier OUTLINE_DASHBOARD = icon("dashboard3line");
   public static final Identifier OUTLINE_DOG = icon("dogline");
   public static final Identifier OUTLINE_HAT = icon("chefhatline");
   public static final Identifier OUTLINE_CHECK = icon("checkoutline");
   public static final Identifier OUTLINE_CLOSE = icon("xoutline");

   private static Identifier nav(String name) {
      return Identifier.fromNamespaceAndPath("nevervisuals", "textures/ui/nav/" + name + ".png");
   }

   private static Identifier icon(String name) {
      return Identifier.fromNamespaceAndPath("nevervisuals", "textures/ui/icons/" + name + ".png");
   }

   public static Identifier forCategoryNav(Category cat) {
      if (cat == ModuleCategory.VISUALS) {
         return NAV_RENDER;
      }
      if (cat == ModuleCategory.EFFECTS) {
         return NAV_COMBAT;
      }
      if (cat == ModuleCategory.HUD) {
         return NAV_PAINT;
      }
      if (cat == ModuleCategory.WORLD) {
         return NAV_MOVEMENT;
      }
      if (cat == ModuleCategory.COSMETICS) {
         return NAV_PLAYER;
      }
      if (cat == ModuleCategory.CLIENT) {
         return NAV_MISC;
      }
      return NAV_LIST;
   }

   public static Identifier forCategoryIcon(Category cat) {
      if (cat == ModuleCategory.VISUALS) {
         return ICON_VISUALS;
      }
      if (cat == ModuleCategory.EFFECTS) {
         return OUTLINE_SPARKS;
      }
      if (cat == ModuleCategory.HUD) {
         return OUTLINE_DASHBOARD;
      }
      if (cat == ModuleCategory.WORLD) {
         return OUTLINE_LAYERS;
      }
      if (cat == ModuleCategory.COSMETICS) {
         return OUTLINE_HAT;
      }
      if (cat == ModuleCategory.CLIENT) {
         return OUTLINE_SETTINGS;
      }
      return ICON_INFO;
   }
}
