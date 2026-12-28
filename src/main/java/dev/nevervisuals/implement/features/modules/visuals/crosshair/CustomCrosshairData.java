package dev.nevervisuals.implement.features.modules.visuals.crosshair;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Ported from LexoraVisuals CustomCrosshairData (21x21 custom pixel crosshair editor matrix).
 */
public final class CustomCrosshairData {
   public static final int GRID_SIZE = 21;
   public static final boolean[][] MATRIX = new boolean[GRID_SIZE][GRID_SIZE];
   private static final File FILE = new File("./NeverVisuals/files/custom_crosshair.txt");
   private static boolean loaded = false;

   private CustomCrosshairData() {
   }

   public static void loadDefault() {
      clear();
      int c = GRID_SIZE / 2;
      for (int i = 2; i <= 6; i++) {
         MATRIX[c - i][c] = true;
         MATRIX[c + i][c] = true;
         MATRIX[c][c - i] = true;
         MATRIX[c][c + i] = true;
      }
   }

   public static void loadDot() {
      clear();
      int c = GRID_SIZE / 2;
      MATRIX[c][c] = true;
      MATRIX[c - 1][c] = true;
      MATRIX[c + 1][c] = true;
      MATRIX[c][c - 1] = true;
      MATRIX[c][c + 1] = true;
   }

   public static void loadCorners() {
      clear();
      int c = GRID_SIZE / 2;
      int d = 4;
      MATRIX[c - d][c - d] = true;
      MATRIX[c - d + 1][c - d] = true;
      MATRIX[c - d][c - d + 1] = true;
      MATRIX[c - d][c + d] = true;
      MATRIX[c - d + 1][c + d] = true;
      MATRIX[c - d][c + d - 1] = true;
      MATRIX[c + d][c - d] = true;
      MATRIX[c + d - 1][c - d] = true;
      MATRIX[c + d][c - d + 1] = true;
      MATRIX[c + d][c + d] = true;
      MATRIX[c + d - 1][c + d] = true;
      MATRIX[c + d][c + d - 1] = true;
   }

   public static void clear() {
      for (int y = 0; y < GRID_SIZE; y++) {
         for (int x = 0; x < GRID_SIZE; x++) {
            MATRIX[y][x] = false;
         }
      }
   }

   public static void load() {
      if (loaded) {
         return;
      }
      loaded = true;
      if (!FILE.exists()) {
         loadDefault();
         return;
      }
      try {
         String text = Files.readString(FILE.toPath(), StandardCharsets.UTF_8);
         String[] rows = text.split("\\r?\\n");
         clear();
         for (int y = 0; y < Math.min(GRID_SIZE, rows.length); y++) {
            String row = rows[y];
            for (int x = 0; x < Math.min(GRID_SIZE, row.length()); x++) {
               MATRIX[y][x] = row.charAt(x) == '1';
            }
         }
      } catch (Throwable ignored) {
         loadDefault();
      }
   }

   public static void save() {
      try {
         File parent = FILE.getParentFile();
         if (parent != null && !parent.exists()) {
            parent.mkdirs();
         }
         StringBuilder sb = new StringBuilder();
         for (int y = 0; y < GRID_SIZE; y++) {
            for (int x = 0; x < GRID_SIZE; x++) {
               sb.append(MATRIX[y][x] ? '1' : '0');
            }
            sb.append('\n');
         }
         Files.writeString(FILE.toPath(), sb.toString(), StandardCharsets.UTF_8);
      } catch (Throwable ignored) {
      }
   }
}
