package dev.nevervisuals.base.util.render.world;

import java.awt.Color;
import net.minecraft.client.renderer.state.SkyRenderState;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import dev.nevervisuals.base.util.color.ColorUtil;

public final class WorldThemeVisuals {
   public static final int GRASS = 0;
   public static final int FOLIAGE = 1;
   public static final int DRY_FOLIAGE = 2;
   public static final int WATER = 3;

   private static volatile Theme theme;
   private static float lastLightKey;

   private WorldThemeVisuals() {
   }

   public static void setTheme(Theme value) {
      theme = value;
   }

   public static Theme theme() {
      return theme;
   }

   public static int tint(int kind, int vanilla) {
      Theme t = theme;
      if (t == null) {
         return vanilla;
      }

      int target;
      switch (kind) {
         case GRASS -> {
            if (!t.recolorPlants) return vanilla;
            target = t.grass;
         }
         case FOLIAGE -> {
            if (!t.recolorPlants) return vanilla;
            target = t.foliage;
         }
         case DRY_FOLIAGE -> {
            if (!t.recolorPlants) return vanilla;
            target = t.dryFoliage;
         }
         default -> {
            if (!t.recolorWater) return vanilla;
            target = t.water;
         }
      }

      return recolor(vanilla, target, t.intensity);
   }

   private static int recolor(int vanilla, int target, float amount) {
      float[] v = Color.RGBtoHSB(vanilla >> 16 & 0xFF, vanilla >> 8 & 0xFF, vanilla & 0xFF, null);
      float[] t = Color.RGBtoHSB(target >> 16 & 0xFF, target >> 8 & 0xFF, target & 0xFF, null);
      float brightness = t[2] * (0.85F + 0.3F * v[2]);
      int themed = Color.HSBtoRGB(t[0], t[1], Math.min(1.0F, brightness)) & 0xFFFFFF;
      int mixed = ColorUtil.overCol(0xFF000000 | (vanilla & 0xFFFFFF), 0xFF000000 | themed, amount);
      return (vanilla & 0xFF000000) | (mixed & 0xFFFFFF);
   }

   public static void tintSky(SkyRenderState state) {
      Theme t = theme;
      if (t == null || state == null) {
         return;
      }

      float k = t.intensity;
      state.skyColor = multiplyRgb(state.skyColor, lerp(1.0F, t.skyTint[0], k), lerp(1.0F, t.skyTint[1], k), lerp(1.0F, t.skyTint[2], k));
      state.sunriseAndSunsetColor = multiplyRgb(
         state.sunriseAndSunsetColor,
         lerp(1.0F, t.skyTint[0], k),
         lerp(1.0F, t.skyTint[1], k),
         lerp(1.0F, t.skyTint[2], k)
      );
   }

   public static boolean pollLightmapUpdateNeeded() {
      Theme t = theme;
      float key = t == null ? 0.0F : t.intensity * 31.0F + t.skyLight[0] * 7.0F + t.skyLight[2] * 3.0F + t.blockLight[1];
      if (key != lastLightKey) {
         lastLightKey = key;
         return true;
      }
      return false;
   }

   public static Vector3fc tintSkyLightColor(Vector3fc color) {
      Theme t = theme;
      if (t == null || color == null) {
         return color;
      }
      float k = t.intensity;
      return new Vector3f(
         color.x() * lerp(1.0F, t.skyLight[0], k),
         color.y() * lerp(1.0F, t.skyLight[1], k),
         color.z() * lerp(1.0F, t.skyLight[2], k)
      );
   }

   public static Vector3fc tintAmbientColor(Vector3fc color) {
      Theme t = theme;
      if (t == null || color == null) {
         return color;
      }
      float k = t.intensity;
      return new Vector3f(
         color.x() * lerp(1.0F, t.skyLight[0], k * 0.5F),
         color.y() * lerp(1.0F, t.skyLight[1], k * 0.5F),
         color.z() * lerp(1.0F, t.skyLight[2], k * 0.5F)
      );
   }

   private static int multiplyRgb(int argb, float mr, float mg, float mb) {
      int a = argb >>> 24 & 0xFF;
      int r = Math.min(255, Math.max(0, Math.round((argb >> 16 & 0xFF) * mr)));
      int g = Math.min(255, Math.max(0, Math.round((argb >> 8 & 0xFF) * mg)));
      int b = Math.min(255, Math.max(0, Math.round((argb & 0xFF) * mb)));
      return (a << 24) | (r << 16) | (g << 8) | b;
   }

   private static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   public record Theme(
      float intensity,
      int grass,
      int foliage,
      int dryFoliage,
      int water,
      int fog,
      float[] skyTint,
      float[] skyLight,
      float[] blockLight,
      boolean recolorPlants,
      boolean recolorWater
   ) {
   }
}
