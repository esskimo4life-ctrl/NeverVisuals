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
