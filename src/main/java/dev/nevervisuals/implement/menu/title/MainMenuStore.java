package dev.nevervisuals.implement.menu.title;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;

public final class MainMenuStore {
   private static MainMenuTheme cached;

   private MainMenuStore() {
   }

   private static File themeFile() {
      Minecraft mc = Minecraft.getInstance();
      File dir = new File(mc.gameDirectory, "NeverVisuals/files");
      if (!dir.exists()) {
         dir.mkdirs();
      }
      return new File(dir, "main_menu_theme.txt");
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
}
