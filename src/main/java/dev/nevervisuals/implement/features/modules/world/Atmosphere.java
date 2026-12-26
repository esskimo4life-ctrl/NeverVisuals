package dev.nevervisuals.implement.features.modules.world;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.atmosphere.AtmospherePostPipeline;
import lombok.Generated;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.util.Mth;

/**
 * Atmosphere volumetric shader module.
 */
public class Atmosphere extends Module {
   public enum Mode {
      DAWN("Dawn"),
      DUST("Dust"),
      SNOW("Snow"),
      EMBERS("Embers"),
      JAPAN("Japan"),
      AUTUMN("Autumn"),
      STORM("Storm"),
      NIGHT("Night"),
      AURORA("Aurora"),
      BLOOD_MOON("Blood Moon"),
      SUNSET("Sunset"),
      MISTY_FOREST("Misty Forest");

      public final String label;

      Mode(String label) {
         this.label = label;
      }

      public static Mode fromLabel(String label) {
         for (Mode m : values()) {
            if (m.label.equals(label)) {
               return m;
            }
         }
         return DAWN;
      }
   }

   public record VisualState(
      int mode,
      float[] skyTop,
      float[] skyHorizon,
      float[] fogCool,
      float[] fogWarm,
      float[] sunColor,
      float[] sunDirection,
      float density,
      float scatterHeight,
      float godRays,
      float softness,
      float amount,
      float speed,
      float haze,
      float grade,
      float vignette
   ) {
   }

   private record Palette(int top, int horizon, int fog, int warm, int light, float rays, float elevation) {
   }

   private static final Palette JAPAN = new Palette(0x302466, 0xD980C1, 0x777CB0, 0xD49CCE, 0xFFE1F4, 0.45F, 0.09F);
   private static final Palette AUTUMN = new Palette(0x5988BA, 0xF7CE86, 0xA99981, 0xFFBE68, 0xFFE4A1, 0.64F, 0.14F);
   private static final Palette STORM = new Palette(0x152033, 0x3D526A, 0x3B4C5D, 0x667A89, 0xCFDFF8, 0.0F, 0.21F);
   private static final Palette NIGHT = new Palette(0x080D37, 0x2E468B, 0x374674, 0x686BA4, 0xB2CCFF, 0.14F, 0.29F);
   private static final Palette AURORA = new Palette(0x040B1C, 0x164E56, 0x1A3D4D, 0x2CE6A8, 0x9EF5DF, 0.08F, 0.26F);
   private static final Palette BLOOD_MOON = new Palette(0x0E0308, 0x52101A, 0x3A1018, 0xA8242C, 0xFF5A52, 0.18F, 0.28F);
   private static final Palette SUNSET = new Palette(0x28366B, 0xF47842, 0x7A5778, 0xFFB057, 0xFFD07A, 0.85F, 0.085F);
   private static final Palette MISTY_FOREST = new Palette(0x1D3330, 0x608578, 0x456159, 0x8BA88E, 0xC6DEC4, 0.22F, 0.18F);

   public final SelectSetting mode = new SelectSetting("setting.atmosphere.mode.name", "setting.atmosphere.mode.desc")
      .value("Dawn", "Dust", "Snow", "Embers", "Japan", "Autumn", "Storm", "Night", "Aurora", "Blood Moon", "Sunset", "Misty Forest")
      .selected("Dawn");

   public final ColorSetting dawnColor = new ColorSetting("setting.atmosphere.dawncolor.name", "setting.atmosphere.dawncolor.desc")
      .setColor(0xFFFFAD7A)
      .visible(() -> this.mode.isSelected("Dawn"));

   public final ValueSetting density = new ValueSetting("setting.atmosphere.density.name", "setting.atmosphere.density.desc")
      .setValue(0.35F)
      .range(0.05F, 0.80F)
      .visible(() -> this.mode.isSelected("Dawn"));

   public final ValueSetting scatterHeight = new ValueSetting("setting.atmosphere.scatterheight.name", "setting.atmosphere.scatterheight.desc")
      .setValue(76.0F)
      .range(60.0F, 120.0F)
      .visible(() -> this.mode.isSelected("Dawn"));

   public final ValueSetting godRays = new ValueSetting("setting.atmosphere.rays.name", "setting.atmosphere.rays.desc")
      .setValue(75.0F)
      .range(0.0F, 100.0F)
      .visible(() -> this.mode.isSelected("Dawn") || this.mode.isSelected("Japan") || this.mode.isSelected("Autumn") || this.mode.isSelected("Sunset"));

   public final ValueSetting snowCover = new ValueSetting("setting.atmosphere.snowcover.name", "setting.atmosphere.snowcover.desc")
      .setValue(85.0F)
      .range(0.0F, 100.0F)
      .visible(() -> this.mode.isSelected("Snow"));

   public final ValueSetting snowDepth = new ValueSetting("setting.atmosphere.snowdepth.name", "setting.atmosphere.snowdepth.desc")
      .setValue(72.0F)
      .range(0.0F, 100.0F)
      .visible(() -> this.mode.isSelected("Snow"));

   public final BooleanSetting snowFootprints = new BooleanSetting("setting.atmosphere.snowfootprints.name", "setting.atmosphere.snowfootprints.desc")
      .setValue(true)
      .visible(() -> this.mode.isSelected("Snow"));

   public final BooleanSetting snowPhysics = new BooleanSetting("setting.atmosphere.snowphysics.name", "setting.atmosphere.snowphysics.desc")
      .setValue(true)
      .visible(() -> this.mode.isSelected("Snow"));

   public final ValueSetting groundLitter = new ValueSetting("setting.atmosphere.groundlitter.name", "setting.atmosphere.groundlitter.desc")
      .setValue(72.0F)
      .range(0.0F, 100.0F)
      .visible(() -> this.mode.isSelected("Japan") || this.mode.isSelected("Autumn"));

   public final ValueSetting particles = new ValueSetting("setting.atmosphere.particles.name", "setting.atmosphere.particles.desc")
      .setValue(50.0F)
      .range(0.0F, 100.0F)
      .visible(() -> !this.mode.isSelected("Dawn") && !this.mode.isSelected("Night"));

   public final ValueSetting speed = new ValueSetting("setting.atmosphere.speed.name", "setting.atmosphere.speed.desc")
      .setValue(100.0F)
      .range(10.0F, 300.0F)
      .visible(() -> !this.mode.isSelected("Dawn") && !this.mode.isSelected("Night"));

   public final ValueSetting gusts = new ValueSetting("setting.atmosphere.gusts.name", "setting.atmosphere.gusts.desc")
      .setValue(65.0F)
      .range(0.0F, 100.0F)
      .visible(() -> this.mode.isSelected("Dust") || this.mode.isSelected("Storm"));

   public final ValueSetting haze = new ValueSetting("setting.atmosphere.haze.name", "setting.atmosphere.haze.desc")
      .setValue(50.0F)
      .range(0.0F, 100.0F)
      .visible(() -> !this.mode.isSelected("Dawn"));

   public final ValueSetting clouds = new ValueSetting("setting.atmosphere.clouds.name", "setting.atmosphere.clouds.desc")
      .setValue(70.0F)
      .range(0.0F, 100.0F);

   public final ValueSetting softness = new ValueSetting("setting.atmosphere.softness.name", "setting.atmosphere.softness.desc")
      .setValue(60.0F)
      .range(0.0F, 100.0F);

   public final ValueSetting bloom = new ValueSetting("setting.atmosphere.bloom.name", "setting.atmosphere.bloom.desc")
      .setValue(45.0F)
      .range(0.0F, 100.0F);

   public final ValueSetting lighting = new ValueSetting("setting.atmosphere.lighting.name", "setting.atmosphere.lighting.desc")
      .setValue(62.0F)
      .range(0.0F, 100.0F);

   public final ValueSetting grade = new ValueSetting("setting.atmosphere.grade.name", "setting.atmosphere.grade.desc")
      .setValue(70.0F)
      .range(0.0F, 100.0F)
      .visible(() -> !this.mode.isSelected("Dawn"));

   public final ValueSetting vignette = new ValueSetting("setting.atmosphere.vignette.name", "setting.atmosphere.vignette.desc")
      .setValue(40.0F)
      .range(0.0F, 100.0F)
      .visible(() -> !this.mode.isSelected("Dawn"));

   public static Atmosphere getInstance() {
      return Instance.get(Atmosphere.class);
   }

   public Atmosphere() {
      super("module.atmosphere.name", ModuleCategory.WORLD);
      GroupSetting modeGroup = new GroupSetting("group.atmosphere.mode.name", "group.atmosphere.mode.desc", false)
         .settings(
            this.mode,
            this.dawnColor,
            this.density,
            this.scatterHeight,
            this.godRays,
            this.snowCover,
            this.snowDepth,
            this.snowFootprints,
            this.snowPhysics,
            this.groundLitter,
            this.particles,
            this.speed,
            this.gusts,
            this.haze
         );
      GroupSetting imageGroup = new GroupSetting("group.atmosphere.image.name", "group.atmosphere.image.desc", false)
         .settings(this.clouds, this.softness, this.bloom, this.lighting, this.grade, this.vignette);
      this.setup(modeGroup, imageGroup);
   }

   @Override
   public void activate() {
      super.activate();
      AtmospherePostPipeline.resetOnWorldChange();
   }

   @Override
   public void deactivate() {
      super.deactivate();
      AtmospherePostPipeline.release();
   }

   public Mode currentMode() {
      return Mode.fromLabel(this.mode.getSelected());
   }

   public void applyTerrainFogColor(FogData fogData, org.joml.Vector4f fogColor, float renderDistanceBlocks) {
      if (fogData == null || fogColor == null || !this.isEnabled()) {
         return;
      }
      Mode current = this.currentMode();
      if (mc.level == null) {
         return;
      }
      if (!AtmospherePostPipeline.canRenderOpenSky(mc) || !AtmospherePostPipeline.isPipelineReady()) {
         return;
      }
      if (!normalTerrainFog(fogData, fogColor, renderDistanceBlocks)) {
         return;
      }
      float startFactor = renderDistanceBlocks < 112.0F
         ? Mth.lerp(Mth.clamp((renderDistanceBlocks - 32.0F) / 80.0F, 0.0F, 1.0F), 0.44F, 0.72F)
         : 0.72F;
      fogData.renderDistanceStart = Math.min(fogData.renderDistanceStart, renderDistanceBlocks * startFactor);
      VisualState state = this.parameters(mc.level.getDayTime());
      float[] color = current == Mode.DAWN ? state.fogWarm() : (current == Mode.JAPAN ? state.skyHorizon() : state.fogCool());
      float brightness = switch (current) {
         case SNOW -> 0.72F;
         case DAWN -> 0.77F;
         default -> 1.0F;
      };
      fogColor.set(color[0] * brightness, color[1] * brightness, color[2] * brightness, fogColor.w);
   }

   public static boolean normalTerrainFog(FogData fogData, org.joml.Vector4f fogColor, float renderDistanceBlocks) {
      return fogData != null
         && fogData.renderDistanceEnd > 0.0F
         && Math.abs(fogData.renderDistanceEnd - renderDistanceBlocks) <= Math.max(16.0F, renderDistanceBlocks * 0.25F)
         && fogData.renderDistanceStart > 0.0F
         && fogData.renderDistanceStart < fogData.renderDistanceEnd
         && fogColor != null
         && fogColor.w > 0.0F;
   }

   public VisualState parameters(long worldTime) {
      Mode current = this.currentMode();
      int index = current.ordinal();
      if (current == Mode.DAWN) {
         int argb = this.dawnColor.getColor();
         float[] warm = new float[]{(argb >> 16 & 0xFF) / 255.0F, (argb >> 8 & 0xFF) / 255.0F, (argb & 0xFF) / 255.0F};
         return new VisualState(
            0,
            mixLms(new float[]{0.16F, 0.19F, 0.38F}, warm, 0.14F),
            scaled(warm, 1.12F, 0.88F, 0.62F),
            new float[]{0.56F, 0.62F, 0.8F},
            mixLms(warm, new float[]{0.95F, 0.55F, 0.63F}, 0.42F),
            scaled(warm, 1.08F, 0.94F, 0.72F),
            sunDirection(worldTime, 0.11F),
            this.density.getValue(),
            this.scatterHeight.getValue(),
            this.godRays.getValue() / 100.0F,
            this.softness.getValue() / 100.0F,
            0.0F,
            1.0F,
            0.0F,
            0.0F,
            0.0F
         );
      }

      Palette palette = switch (current) {
         case JAPAN -> JAPAN;
         case AUTUMN -> AUTUMN;
         case STORM -> STORM;
         case NIGHT -> NIGHT;
         case AURORA -> AURORA;
         case BLOOD_MOON -> BLOOD_MOON;
         case SUNSET -> SUNSET;
         case MISTY_FOREST -> MISTY_FOREST;
         default -> null;
      };
      if (palette != null) {
         float[] direction = current == Mode.JAPAN ? sunAtEast(palette.elevation)
            : current == Mode.SUNSET ? new float[]{-0.96F, 0.14F, 0.24F}
            : sunDirection(worldTime, palette.elevation);
         return new VisualState(
            index,
            rgb(palette.top),
            rgb(palette.horizon),
            rgb(palette.fog),
            rgb(palette.warm),
            rgb(palette.light),
            direction,
            0.0F,
            76.0F,
            (this.godRays.getValue() / 100.0F) * palette.rays,
            this.softness.getValue() / 100.0F,
            current == Mode.NIGHT ? 0.0F : this.particles.getValue() / 100.0F,
            this.speed.getValue() / 100.0F,
            this.haze.getValue() / 100.0F,
            this.grade.getValue() / 100.0F,
            this.vignette.getValue() / 100.0F
         );
      }

      int p = index - 1;
      return new VisualState(
         index,
         NativePalettes.rgb(p, 4),
         NativePalettes.rgb(p, 0x10),
         NativePalettes.rgb(p, 0x28),
         NativePalettes.rgb(p, 0x34),
         NativePalettes.rgb(p, 0x4C),
         sunDirection(worldTime, NativePalettes.value(p, 0x88)),
         0.0F,
         76.0F,
         NativePalettes.sunEnabled(p) ? NativePalettes.value(p, 0x68) : 0.0F,
         this.softness.getValue() / 100.0F,
         this.particles.getValue() / 100.0F,
         this.speed.getValue() / 100.0F,
         (this.haze.getValue() / 100.0F) * NativePalettes.value(p, 0x8C) * 2.0F,
         this.grade.getValue() / 100.0F,
         this.vignette.getValue() / 100.0F
      );
   }

   private static float[] rgb(int color) {
      return new float[]{(color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F};
   }

   private static float[] sunAtEast(float elevation) {
      return new float[]{(float)Math.cos(elevation), (float)Math.sin(elevation), 0.0F};
   }

   public static float[] sunDirection(long worldTime, float elevation) {
      double cycle = Math.floorMod(worldTime, 24000L) / 24000.0 - 0.25;
      cycle -= Math.floor(cycle);
      double angle = (2.0 * cycle + 0.5 - Math.cos(cycle * Math.PI) * 0.5) / 3.0 * 2.0 * Math.PI;
      float sign = -(float)Math.sin((float)angle) < 0.0F ? -1.0F : 1.0F;
      return new float[]{sign * (float)Math.cos(elevation), (float)Math.sin(elevation), 0.0F};
   }

   public static float[] mixLms(float[] a, float[] b, float weight) {
      float[] x = toLms(a);
      float[] y = toLms(b);
      float t = clamp(weight, 0.0F, 1.0F);
      for (int i = 0; i < 3; i++) {
         float value = x[i] + (y[i] - x[i]) * t;
         x[i] = value * value * value;
      }
      return new float[]{
         srgb(4.0767417F * x[0] - 3.3077116F * x[1] + 0.23096994F * x[2]),
         srgb(-1.268438F * x[0] + 2.6097574F * x[1] - 0.34131938F * x[2]),
         srgb(-0.0041960864F * x[0] - 0.70341861F * x[1] + 1.7076147F * x[2])
      };
   }

   private static float[] toLms(float[] color) {
      float r = linear(color[0]);
      float g = linear(color[1]);
      float b = linear(color[2]);
      return new float[]{
         (float)Math.cbrt(0.41222147F * r + 0.53633255F * g + 0.051445995F * b),
         (float)Math.cbrt(0.2119035F * r + 0.6806995F * g + 0.10739696F * b),
         (float)Math.cbrt(0.08830246F * r + 0.28171885F * g + 0.6299787F * b)
      };
   }

   private static float linear(float v) {
      return v <= 0.04045F ? v / 12.92F : (float)Math.pow((v + 0.055F) / 1.055F, 2.4);
   }

   private static float srgb(float v) {
      v = clamp(v, 0.0F, 1.0F);
      return v <= 0.0031308F ? v * 12.92F : (float)(1.055 * Math.pow(v, 1.0 / 2.4) - 0.055);
   }

   private static float[] scaled(float[] a, float r, float g, float b) {
      return new float[]{clamp(a[0] * r, 0.0F, 1.0F), clamp(a[1] * g, 0.0F, 1.0F), clamp(a[2] * b, 0.0F, 1.0F)};
   }

   public static float clamp(float v, float low, float high) {
      return Float.isNaN(v) ? low : Math.max(low, Math.min(high, v));
   }

   private static final class NativePalettes {
      private static final int[][] WORDS = new int[][]{
         {
            0x00000000, 0x3F000000, 0x3F23D70A, 0x3F6147AE, 0x3F570A3D, 0x3F4CCCCD, 0x3F333333, 0x3F800000, 0x3F6E147B,
            0x3F400000, 0x3F666666, 0x3F570A3D, 0x3F3851EC, 0x3F800000, 0x3F733333, 0x3F5C28F6, 0x3E99999A, 0x3E851EB8,
            0x3E75C28F, 0x3F800000, 0x3F75C28F, 0x3F6147AE, 0x3F828F5C, 0x3F866666, 0x3F733333, 0x00000000, 0x3F666666,
            0x3E99999A, 0x3EB33333, 0x3E19999A, 0x00000000, 0x3F800000, 0x3F800000, 0x3F800000, 0x3ED70A3D, 0x3EB33333,
            0x00000001, 0x3E99999A, 0x3E6B851F, 0x3E051EB8, 0x3F59999A, 0x3F333333, 0x00000000
         },
         {
            0x00000001, 0x3F19999A, 0x3F2B851F, 0x3F47AE14, 0x3F5C28F6, 0x3F6147AE, 0x3F6E147B, 0x00000000, 0x00000000,
            0x00000000, 0x3F570A3D, 0x3F6147AE, 0x3F70A3D7, 0x3F800000, 0x3F800000, 0x3F800000, 0x3E6147AE, 0x3E8F5C29,
            0x3ECCCCCD, 0x3F733333, 0x3F7851EC, 0x3F800000, 0x3F800000, 0x3F733333, 0x3F400000, 0x00000000, 0x00000000,
            0x00000000, 0x3F666666, 0x00000000, 0x00000000, 0x3F800000, 0x3F800000, 0x3F800000, 0x00000000, 0x3F0CCCCD,
            0x00000000, 0x3E23D70A, 0x3E3851EC, 0x3E75C28F, 0x3F800000, 0x3F266666, 0x3F800000
         },
         {
            0x00000002, 0x3D75C28F, 0x3D23D70A, 0x3D23D70A, 0x3F0CCCCD, 0x3E6147AE, 0x3DA3D70A, 0x3F800000, 0x3F000000,
            0x3E4CCCCD, 0x3E8F5C29, 0x3E23D70A, 0x3DCCCCCD, 0x3F800000, 0x3F0CCCCD, 0x3E3851EC, 0x3E23D70A, 0x3D75C28F,
            0x3D23D70A, 0x3F800000, 0x3F1EB852, 0x3E99999A, 0x3F4CCCCD, 0x3F99999A, 0x3F800000, 0x3CA3D70A, 0x3EB33333,
            0x3F19999A, 0x3F800000, 0x3ECCCCCD, 0x3F333333, 0x3F800000, 0x3F19999A, 0x3E99999A, 0x3DF5C28F, 0x3F19999A,
            0x00000001, 0x3E99999A, 0x3DF5C28F, 0x3D23D70A, 0x3F333333, 0x3F333333, 0x00000000
         }
      };

      private static float value(int palette, int byteOffset) {
         return Float.intBitsToFloat(WORDS[palette][byteOffset / 4]);
      }

      private static float[] rgb(int palette, int byteOffset) {
         return new float[]{value(palette, byteOffset), value(palette, byteOffset + 4), value(palette, byteOffset + 8)};
      }

      private static boolean sunEnabled(int palette) {
         return WORDS[palette][0x90 / 4] != 0;
      }
   }

   @Generated
   public SelectSetting getMode() {
      return this.mode;
   }
}
