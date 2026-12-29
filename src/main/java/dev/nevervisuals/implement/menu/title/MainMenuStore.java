package dev.nevervisuals.implement.menu.title;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;

public final class MainMenuStore {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static MainMenuTheme cached;
   private static MainMenuLayout cachedLayout;
   private static Boolean cachedNewMode;
   private static String cachedNewBiome;

   private MainMenuStore() {
   }

   private static File storeDir() {
      Minecraft mc = Minecraft.getInstance();
      File dir = new File(mc.gameDirectory, "NeverVisuals/files");
      if (!dir.exists()) {
         dir.mkdirs();
      }
      return dir;
   }

   private static File themeFile() {
      return new File(storeDir(), "main_menu_theme.txt");
   }

   private static File layoutFile() {
      return new File(storeDir(), "main_menu_layout.json");
   }

   private static File modeFile() {
      return new File(storeDir(), "main_menu_mode.txt");
   }

   private static File biomeFile() {
      return new File(storeDir(), "main_menu_biome.txt");
   }

   public static boolean isNewMode() {
      if (cachedNewMode == null) {
         cachedNewMode = loadNewMode();
      }
      return cachedNewMode;
   }

   public static void setNewMode(boolean isNew) {
      cachedNewMode = isNew;
      try {
         Files.writeString(modeFile().toPath(), isNew ? "new" : "old", StandardCharsets.UTF_8);
      } catch (Exception ignored) {
      }
   }

   public static String getNewBiome() {
      if (cachedNewBiome == null) {
         cachedNewBiome = loadNewBiome();
      }
      return cachedNewBiome;
   }

   public static void setNewBiome(String biomeId) {
      if (biomeId == null || biomeId.isBlank()) {
         return;
      }
      cachedNewBiome = biomeId.trim().toLowerCase(java.util.Locale.ROOT);
      try {
         Files.writeString(biomeFile().toPath(), cachedNewBiome, StandardCharsets.UTF_8);
      } catch (Exception ignored) {
      }
   }

   public static MainMenuTheme getActive() {
      if (cached == null) {
         cached = load();
      }
      return cached;
   }

   public static void setActive(MainMenuTheme theme) {
      if (theme == null) {
         return;
      }
      cached = theme;
      try {
         Files.writeString(themeFile().toPath(), theme.id, StandardCharsets.UTF_8);
      } catch (Exception ignored) {
      }
   }

   public static MainMenuLayout getLayout() {
      if (cachedLayout == null) {
         cachedLayout = loadLayout();
      }
      return cachedLayout;
   }

   public static void saveLayout(MainMenuLayout layout) {
      if (layout == null) {
         return;
      }
      cachedLayout = layout;
      try {
         Files.writeString(layoutFile().toPath(), GSON.toJson(layout), StandardCharsets.UTF_8);
      } catch (Exception ignored) {
      }
   }

   private static boolean loadNewMode() {
      try {
         File f = modeFile();
         if (f.isFile()) {
            String raw = Files.readString(f.toPath(), StandardCharsets.UTF_8).trim().toLowerCase(java.util.Locale.ROOT);
            if ("old".equals(raw)) {
               return false;
            }
            if ("new".equals(raw)) {
               return true;
            }
         }
      } catch (Exception ignored) {
      }
      return true;
   }

   private static String loadNewBiome() {
      try {
         File f = biomeFile();
         if (f.isFile()) {
            String raw = Files.readString(f.toPath(), StandardCharsets.UTF_8).trim().toLowerCase(java.util.Locale.ROOT);
            if (!raw.isEmpty()) {
               return raw;
            }
         }
      } catch (Exception ignored) {
      }
      return "winter";
   }

   private static MainMenuTheme load() {
      try {
         File f = themeFile();
         if (f.isFile()) {
            String raw = Files.readString(f.toPath(), StandardCharsets.UTF_8).trim();
            return MainMenuTheme.byId(raw);
         }
      } catch (Exception ignored) {
      }
      return MainMenuTheme.SUNSET;
   }

   private static MainMenuLayout loadLayout() {
      try {
         File f = layoutFile();
         if (f.isFile()) {
            String raw = Files.readString(f.toPath(), StandardCharsets.UTF_8);
            MainMenuLayout parsed = GSON.fromJson(raw, MainMenuLayout.class);
            if (parsed != null) {
               if (parsed.elements == null) {
                  parsed.elements = new java.util.LinkedHashMap<>();
               }
               if (parsed.preset == null) {
                  parsed.preset = MainMenuLayout.LayoutPreset.AUTO.name();
               }
               for (MainMenuLayout.ElementTransform t : parsed.elements.values()) {
                  if (t != null) {
                     t.clamp();
                  }
               }
               return parsed;
            }
         }
      } catch (Exception ignored) {
      }
      return new MainMenuLayout();
   }
}
