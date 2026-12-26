package dev.nevervisuals.implement.features.modules.world;

import lombok.Generated;
import net.minecraft.client.renderer.fog.FogData;
import org.joml.Vector4f;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.render.FogEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;

public class Fog extends Module {
   public final SelectSetting mode = new SelectSetting("setting.worldtweaks.fogmode.name", "setting.worldtweaks.fogmode.desc")
      .value("Distance", "Blocks", "None")
      .selected("Distance");
   public final ValueSetting startRatio = new ValueSetting("setting.worldtweaks.fogstartratio.name", "setting.worldtweaks.fogstartratio.desc")
      .setValue(0.35F)
      .range(0.0F, 1.5F)
      .visible(() -> this.mode.isSelected("Distance"));
   public final ValueSetting endRatio = new ValueSetting("setting.worldtweaks.fogendratio.name", "setting.worldtweaks.fogendratio.desc")
      .setValue(1.0F)
      .range(0.05F, 2.0F)
      .visible(() -> this.mode.isSelected("Distance"));
   public final ValueSetting startDistanceSetting = new ValueSetting("setting.worldtweaks.fogstart.name", "setting.worldtweaks.fogstart.desc")
      .setValue(16.0F)
      .range(0.0F, 512.0F)
      .visible(() -> this.mode.isSelected("Blocks"));
   private final ValueSetting distanceSetting = new ValueSetting("setting.worldtweaks.fogdistance.name", "setting.worldtweaks.fogdistance.desc")
      .setValue(96.0F)
      .range(4.0F, 1024.0F)
      .visible(() -> this.mode.isSelected("Blocks"));
   public final BooleanSetting fogSky = new BooleanSetting("setting.worldtweaks.fogsky.name", "setting.worldtweaks.fogsky.desc")
      .setValue(true)
      .visible(() -> !this.mode.isSelected("None"));
   public final SelectSetting colorMode = new SelectSetting("setting.worldtweaks.fogcolormode.name", "setting.worldtweaks.fogcolormode.desc")
      .value("Theme", "Custom", "Sky")
      .selected("Theme");
   private final ColorSetting fogColor = new ColorSetting("setting.worldtweaks.fogcolor.name", "setting.worldtweaks.fogcolor.desc")
      .setColor(0xFFC7A8FF)
      .visible(() -> this.colorMode.isSelected("Custom"));
   public final ValueSetting fogAlpha = new ValueSetting("setting.worldtweaks.fogalpha.name", "setting.worldtweaks.fogalpha.desc")
      .setValue(0.85F)
      .range(0.0F, 1.0F)
      .visible(() -> !this.colorMode.isSelected("Sky"));
   public final BooleanSetting followLight = new BooleanSetting("setting.worldtweaks.followlight.name", "setting.worldtweaks.followlight.desc")
      .setValue(true)
      .visible(() -> !this.colorMode.isSelected("Sky"));
   public final BooleanSetting smoothChanges = new BooleanSetting("setting.worldtweaks.smooth.name", "setting.worldtweaks.smooth.desc")
      .setValue(true);
   public final BooleanSetting fogBlur = new BooleanSetting("setting.worldtweaks.fogblur.name", "setting.worldtweaks.fogblur.desc")
      .setValue(false);
   public final ValueSetting blurStrength = new ValueSetting("setting.worldtweaks.fogblurstrength.name", "setting.worldtweaks.fogblurstrength.desc")
      .setValue(6.0F)
      .range(1.0F, 20.0F)
      .visible(this.fogBlur::isValue);
   public final ValueSetting blurDistance = new ValueSetting("setting.worldtweaks.fogblurdist.name", "setting.worldtweaks.fogblurdist.desc")
      .setValue(48.0F)
      .range(8.0F, 192.0F)
      .visible(this.fogBlur::isValue);
   public final BooleanSetting blurTint = new BooleanSetting("setting.worldtweaks.fogblurtint.name", "setting.worldtweaks.fogblurtint.desc")
      .setValue(false)
      .visible(this.fogBlur::isValue);
   public final BooleanSetting affectFluids = new BooleanSetting("setting.worldtweaks.fluids.name", "setting.worldtweaks.fluids.desc")
      .setValue(false);
   public final BooleanSetting clearBlindness = new BooleanSetting("setting.worldtweaks.clearblindness.name", "setting.worldtweaks.clearblindness.desc")
      .setValue(true);
   public final ValueSetting volumetricDensity = new ValueSetting("setting.worldtweaks.volumetricdensity.name", "setting.worldtweaks.volumetricdensity.desc")
      .setValue(0.65F)
      .range(0.1F, 2.0F)
      .visible(() -> false);
   public final ValueSetting volumetricHeight = new ValueSetting("setting.worldtweaks.volumetricheight.name", "setting.worldtweaks.volumetricheight.desc")
      .setValue(42.0F)
      .range(8.0F, 120.0F)
      .visible(() -> false);

   private float curStart = Float.NaN;
   private float curEnd;
   private float curSky;
   private float curCloud;
   private float weight;
   private long lastNanos;
   private String lastMode = "";

   public static Fog getInstance() {
      return Instance.get(Fog.class);
   }

   public Fog() {
      super("module.fog.name", ModuleCategory.WORLD);
      GroupSetting fogGroup = new GroupSetting("group.worldtweaks.fog.name", "group.worldtweaks.fog.desc", false)
         .settings(
            this.mode,
            this.startRatio,
            this.endRatio,
            this.startDistanceSetting,
            this.distanceSetting,
            this.fogSky,
            this.colorMode,
            this.fogColor,
            this.fogAlpha,
            this.followLight,
            this.smoothChanges,
            this.fogBlur,
            this.blurStrength,
            this.blurDistance,
            this.blurTint,
            this.affectFluids,
            this.clearBlindness
         );
      this.setup(fogGroup);
   }

   @Override
   public void activate() {
      super.activate();
      this.curStart = Float.NaN;
      this.weight = 1.0F;
      this.lastNanos = 0L;
   }

   @Override
   public void deactivate() {
      super.deactivate();
      this.curStart = Float.NaN;
      this.weight = 0.0F;
      this.lastNanos = 0L;
   }

   public boolean usesVolumetricFog() {
      return false;
   }

   public boolean usesFogBlur() {
      return this.isEnabled() && this.fogBlur.isValue();
   }

   @EventHandler
   public void onFog(FogEvent e) {
      if (!this.isEnabled()) {
         return;
      }

      e.setAffectFluids(this.affectFluids.isValue());
      e.setAffectStatus(this.clearBlindness.isValue());
      if (this.mode.isSelected("None")) {
         e.setDisableFog(true);
         e.setStart(4096.0F);
         e.setDistance(8192.0F);
         e.setSkyEnd(8192.0F);
         e.setCloudEnd(8192.0F);
         e.setHasColor(false);
         e.cancel();
         return;
      }

      float rd = mc.options != null ? mc.options.getEffectiveRenderDistance() * 16.0F : 128.0F;
      float start;
      float end;
      if (this.mode.isSelected("Distance")) {
         start = rd * this.startRatio.getValue();
         end = Math.max(rd * this.endRatio.getValue(), start + 1.0F);
      } else {
         start = this.startDistanceSetting.getValue();
         end = Math.max(this.distanceSetting.getValue(), start + 1.0F);
      }

      if (!this.colorMode.isSelected("Sky")) {
         e.setColor(this.getEffectiveFogColor());
         e.setHasColor(true);
      } else {
         e.setHasColor(false);
      }
      e.setStart(start);
      e.setDistance(end);
      e.setSkyEnd(this.fogSky.isValue() ? end : Math.max(end * 1.35F, rd));
      e.setCloudEnd(this.fogSky.isValue() ? end * 1.5F : Math.max(end * 1.5F, rd * 1.2F));
      e.setSyncSky(false);
      e.cancel();
   }

   public void applyToFogData(FogData fog, Vector4f fogColor, float renderDistance) {
      if (fog == null) {
         return;
      }

      String currentMode = this.mode.getSelected();
      if (!currentMode.equals(this.lastMode)) {
         this.lastMode = currentMode;
         this.curStart = Float.NaN;
         this.weight = this.isEnabled() ? 1.0F : 0.0F;
      }

      long now = System.nanoTime();
      float dt = this.lastNanos == 0L ? 0.0F : Math.min(0.25F, (float)(now - this.lastNanos) / 1.0E9F);
      this.lastNanos = now;
      boolean smooth = this.smoothChanges.isValue();
      float k = smooth ? 1.0F - (float)Math.exp(-dt * 7.0F) : 1.0F;
      float wantWeight = this.isEnabled() ? 1.0F : 0.0F;
      this.weight += (wantWeight - this.weight) * (smooth ? k : 1.0F);
      if (Math.abs(this.weight - wantWeight) < 0.002F) {
         this.weight = wantWeight;
      }

      if (!this.isEnabled() && this.weight <= 0.0F && Float.isNaN(this.curStart)) {
         return;
      }

      if ((this.isEnabled() || this.weight > 0.0F) && !this.mode.isSelected("None") && !this.colorMode.isSelected("Sky") && fogColor != null) {
         int argb = this.getBaseFogRgb();
         float amount = this.fogAlpha.getValue() * this.weight;
         if (amount > 0.0F) {
            Vector4f c = fogColor;
            float r = (argb >> 16 & 0xFF) / 255.0F;
            float g = (argb >> 8 & 0xFF) / 255.0F;
            float b = (argb & 0xFF) / 255.0F;
            if (this.followLight.isValue()) {
               float vanillaLum = c.x * 0.299F + c.y * 0.587F + c.z * 0.114F;
               float targetLum = Math.max(0.05F, r * 0.299F + g * 0.587F + b * 0.114F);
               float scale = Math.min(1.6F, Math.max(0.08F, vanillaLum / targetLum));
               r *= scale;
               g *= scale;
               b *= scale;
            }
            c.set(
               lerp(c.x, Math.min(1.0F, r), amount),
               lerp(c.y, Math.min(1.0F, g), amount),
               lerp(c.z, Math.min(1.0F, b), amount),
               c.w
            );
         }
      }

      float vStart = fog.renderDistanceStart;
      float vEnd = fog.renderDistanceEnd;
      float vSky = fog.skyEnd;
      float vCloud = fog.cloudEnd;
      float tStart;
      float tEnd;
      if (!this.isEnabled()) {
         tStart = vStart;
         tEnd = vEnd;
      } else if (this.mode.isSelected("None")) {
         tStart = Math.max(vEnd, renderDistance) * 8.0F + 4096.0F;
         tEnd = tStart + 1024.0F;
      } else if (this.mode.isSelected("Blocks")) {
         tStart = this.startDistanceSetting.getValue();
         tEnd = this.distanceSetting.getValue();
      } else {
         tStart = renderDistance * this.startRatio.getValue();
         tEnd = renderDistance * this.endRatio.getValue();
      }

      tEnd = Math.max(tEnd, tStart + 1.0F);
      boolean applySky = this.isEnabled() && !this.mode.isSelected("None") && this.fogSky.isValue();
      float tSky = applySky ? Math.min(vSky, tEnd) : (this.isEnabled() && this.mode.isSelected("None") ? Math.max(vSky, tEnd) : vSky);
      float tCloud = applySky ? Math.min(vCloud, tEnd * 1.5F) : (this.isEnabled() && this.mode.isSelected("None") ? Math.max(vCloud, tEnd) : vCloud);

      if (!smooth || Float.isNaN(this.curStart)) {
         this.curStart = smooth ? vStart : tStart;
         this.curEnd = smooth ? vEnd : tEnd;
         this.curSky = smooth ? vSky : tSky;
         this.curCloud = smooth ? vCloud : tCloud;
      }

      if (smooth) {
         this.curStart = ease(this.curStart, tStart, k);
         this.curEnd = ease(this.curEnd, tEnd, k);
         this.curSky = ease(this.curSky, tSky, k);
         this.curCloud = ease(this.curCloud, tCloud, k);
      }

      boolean settled = this.curStart == tStart && this.curEnd == tEnd && this.curSky == tSky && this.curCloud == tCloud;
      if (!this.isEnabled() && this.weight <= 0.0F && settled) {
         this.curStart = Float.NaN;
         this.curEnd = 0.0F;
         this.curSky = 0.0F;
         this.curCloud = 0.0F;
         return;
      }

      float start = this.curStart;
      float end = Math.max(this.curEnd, start + 1.0F);
      fog.renderDistanceStart = start;
      fog.renderDistanceEnd = end;
      if (this.isEnabled()) {
         if (this.mode.isSelected("None")) {
            fog.environmentalStart = start;
            fog.environmentalEnd = end;
         } else {
            fog.environmentalStart = Math.min(fog.environmentalStart, start);
            fog.environmentalEnd = Math.min(fog.environmentalEnd, end);
         }
      }
      fog.skyEnd = this.curSky;
      fog.cloudEnd = this.curCloud;
   }

   public int getBaseFogRgb() {
      return this.colorMode.isSelected("Custom") ? this.fogColor.getColor() : ColorUtil.getClientColor();
   }

   public int getEffectiveFogColor() {
      return ColorUtil.replAlpha(this.getBaseFogRgb(), this.fogAlpha.getValue());
   }

   private static float ease(float from, float to, float k) {
      if (!Float.isNaN(from) && !Float.isInfinite(from)) {
         if (from > 0.0F && to > 0.0F && Math.max(from, to) / Math.min(from, to) > 4.0F) {
            double lf = Math.log(from);
            double lt = Math.log(to);
            float v = (float)Math.exp(lf + (lt - lf) * k);
            return Math.abs(v - to) < 0.05F ? to : v;
         }
         float v = from + (to - from) * k;
         return Math.abs(v - to) < 0.02F ? to : v;
      }
      return to;
   }

   private static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   @Generated
   public ValueSetting getDistanceSetting() {
      return this.distanceSetting;
   }

   @Generated
   public ColorSetting getFogColor() {
      return this.fogColor;
   }
}
