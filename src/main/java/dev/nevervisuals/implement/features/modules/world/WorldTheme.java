package dev.nevervisuals.implement.features.modules.world;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.world.PlayerLeaveWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.world.WorldThemeVisuals;

public class WorldTheme extends Module {
   public final SelectSetting preset = new SelectSetting("setting.worldtheme.preset.name", "setting.worldtheme.preset.desc")
      .value("Sakura", "Autumn", "Frost", "Mystic", "Emerald", "Sunset")
      .selected("Sakura");
   public final ValueSetting intensity = new ValueSetting("setting.worldtheme.intensity.name", "setting.worldtheme.intensity.desc")
      .setValue(0.85F)
      .range(0.1F, 1.0F);
   public final BooleanSetting plants = new BooleanSetting("setting.worldtheme.plants.name", "setting.worldtheme.plants.desc").setValue(true);
   public final BooleanSetting water = new BooleanSetting("setting.worldtheme.water.name", "setting.worldtheme.water.desc").setValue(true);
   public final BooleanSetting lighting = new BooleanSetting("setting.worldtheme.lighting.name", "setting.worldtheme.lighting.desc").setValue(true);
   public final BooleanSetting sky = new BooleanSetting("setting.worldtheme.sky.name", "setting.worldtheme.sky.desc").setValue(true);

   // Lexora World Customizer controls
   public final BooleanSetting customSky = new BooleanSetting("setting.worldtheme.customsky.name", "setting.worldtheme.customsky.desc").setValue(false);
   public final SelectSetting skyType = new SelectSetting("setting.worldtheme.skytype.name", "setting.worldtheme.skytype.desc")
      .value("Standard", "Water", "Caustic", "Thunder", "Pulsar")
      .selected("Standard")
      .visible(this.customSky::isValue);
   public final SelectSetting skyColorMode = new SelectSetting("setting.worldtheme.skycolormode.name", "setting.worldtheme.skycolormode.desc")
      .value("Theme", "Custom")
      .selected("Theme")
      .visible(this.customSky::isValue);
   public final dev.nevervisuals.api.feature.module.setting.implement.ColorSetting skyColor1 =
      new dev.nevervisuals.api.feature.module.setting.implement.ColorSetting("setting.worldtheme.skycolor.name", "setting.worldtheme.skycolor.desc")
         .value(0xFF4F8BFF)
         .visible(() -> this.customSky.isValue() && this.skyColorMode.isSelected("Custom"));
   public final ValueSetting skySpeed = new ValueSetting("setting.worldtheme.skyspeed.name", "setting.worldtheme.skyspeed.desc")
      .setValue(1.0F).range(0.1F, 3.0F)
      .visible(this.customSky::isValue);
   public final ValueSetting skyScale = new ValueSetting("setting.worldtheme.skyscale.name", "setting.worldtheme.skyscale.desc")
      .setValue(5.0F).range(1.0F, 12.0F)
      .visible(this.customSky::isValue);
   public final BooleanSetting overrideTime = new BooleanSetting("setting.worldtheme.overridetime.name", "setting.worldtheme.overridetime.desc").setValue(false);
   public final ValueSetting customTime = new ValueSetting("setting.worldtheme.customtime.name", "setting.worldtheme.customtime.desc")
      .setValue(18000.0F).range(0.0F, 24000.0F)
      .visible(this.overrideTime::isValue);
   public final BooleanSetting overrideFog = new BooleanSetting("setting.worldtheme.overridefog.name", "setting.worldtheme.overridefog.desc").setValue(false);
   public final dev.nevervisuals.api.feature.module.setting.implement.ColorSetting customFogColor =
      new dev.nevervisuals.api.feature.module.setting.implement.ColorSetting("setting.worldtheme.customfog.name", "setting.worldtheme.customfog.desc")
         .value(0xFF283458)
         .visible(this.overrideFog::isValue);

   public int getEffectiveSkyColor() {
      return this.skyColorMode.isSelected("Custom")
         ? this.skyColor1.getColor()
         : dev.nevervisuals.base.util.color.ColorUtil.getClientColor();
   }

   private String appliedKey = "";
   private String pendingKey = "";
   private int stableTicks;

   public static WorldTheme getInstance() {
      return Instance.get(WorldTheme.class);
   }

   public WorldTheme() {
      super("module.worldtheme.name", ModuleCategory.WORLD);
      this.setup(this.preset, this.intensity, this.plants, this.water, this.lighting, this.sky,
         this.customSky, this.skyType, this.skyColorMode, this.skyColor1, this.skySpeed, this.skyScale,
         this.overrideTime, this.customTime, this.overrideFog, this.customFogColor);
   }

   @Override
   public void activate() {
      this.publish();
      super.activate();
   }

   @Override
   public void deactivate() {
      WorldThemeVisuals.setTheme(null);
      this.appliedKey = "";
      this.pendingKey = "";
      rebuildChunks();
      super.deactivate();
   }

   @EventHandler
   public void onWorldLeave(PlayerLeaveWorldEvent e) {
      if (!this.isEnabled()) {
         WorldThemeVisuals.setTheme(null);
      }
      this.appliedKey = "";
      this.pendingKey = "";
   }

   @EventHandler
   public void onTick(TickEvent e) {
      if (!this.isEnabled()) {
         return;
      }
      this.publish();
      String key = this.preset.getSelected()
         + ":"
         + Math.round(this.intensity.getValue() * 20.0F)
         + ":"
         + this.plants.isValue()
         + ":"
         + this.water.isValue();
      if (!key.equals(this.pendingKey)) {
         this.pendingKey = key;
         this.stableTicks = 0;
      } else if (!key.equals(this.appliedKey) && ++this.stableTicks >= 6) {
         this.appliedKey = key;
         rebuildChunks();
      }
   }

   private void publish() {
      Preset p = this.presetData();
      float[] one = new float[]{1.0F, 1.0F, 1.0F};
      boolean tintSky = this.sky.isValue();
      boolean tintLight = this.lighting.isValue();
      int fogColor = this.overrideFog.isValue() ? this.customFogColor.getColor() : (tintSky ? p.fog : 0);
      WorldThemeVisuals.setTheme(
         new WorldThemeVisuals.Theme(
            this.intensity.getValue(),
            p.grass,
            p.foliage,
            p.dryFoliage,
            p.water,
            fogColor,
            tintSky ? p.sky : one,
            tintLight ? p.skyLight : one,
            tintLight ? p.blockLight : one,
            this.plants.isValue(),
            this.water.isValue()
         )
      );
   }

   private static void rebuildChunks() {
      if (mc.level != null && mc.levelRenderer != null) {
         mc.levelRenderer.allChanged();
      }
   }

   private Preset presetData() {
      return switch (this.preset.getSelected()) {
         case "Autumn" -> new Preset(
            -3561914, -1940452, -4894690, -12812376, -999286,
            new float[]{1.06F, 0.9F, 0.72F},
            new float[]{1.0F, 0.9F, 0.74F},
            new float[]{1.0F, 0.78F, 0.5F}
         );
         case "Frost" -> new Preset(
            -2297870, -3610894, -4665124, -7350017, -2298886,
            new float[]{0.88F, 0.95F, 1.08F},
            new float[]{0.86F, 0.93F, 1.06F},
            new float[]{0.86F, 0.92F, 1.0F}
         );
         case "Mystic" -> new Preset(
            -12597080, -6529793, -8762676, -2859777, -9811288,
            new float[]{0.82F, 0.68F, 1.08F},
            new float[]{0.86F, 0.76F, 1.06F},
            new float[]{0.78F, 0.6F, 1.0F}
         );
         case "Emerald" -> new Preset(
            -11148437, -13643426, -12605366, -14491440, -4196896,
            new float[]{0.88F, 1.02F, 0.96F},
            new float[]{0.95F, 1.0F, 0.95F},
            new float[]{1.0F, 0.95F, 0.8F}
         );
         case "Sunset" -> new Preset(
            -1526694, -30132, -2068422, -34166, -19318,
            new float[]{1.08F, 0.78F, 0.68F},
            new float[]{1.0F, 0.82F, 0.66F},
            new float[]{1.0F, 0.72F, 0.46F}
         );
         default -> new Preset(
            -4857718, -743736, -1533256, -10497056, -470302,
            new float[]{1.0F, 0.86F, 0.94F},
            new float[]{1.0F, 0.9F, 0.95F},
            new float[]{1.0F, 0.86F, 0.9F}
         );
      };
   }

   private record Preset(int grass, int foliage, int dryFoliage, int water, int fog, float[] sky, float[] skyLight, float[] blockLight) {
   }
}
