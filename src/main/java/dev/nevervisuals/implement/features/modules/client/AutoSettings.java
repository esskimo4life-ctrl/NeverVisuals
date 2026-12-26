package dev.nevervisuals.implement.features.modules.client;

import java.util.Locale;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.opengl.GL11;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.notification.NotificationService;
import dev.nevervisuals.base.util.other.Instance;

/**
 * Automatically tunes Minecraft graphics presets based on hardware and live FPS calibration,
 * detects manual changes (switches to Custom), and restores original settings on disable.
 */
public final class AutoSettings extends Module {
   public final SelectSetting preset = new SelectSetting("setting.autosettings.preset.name", "setting.autosettings.preset.desc")
      .value("Low", "Medium", "High", "Custom")
      .selected("Medium");
   public final ButtonSetting recalibrate = new ButtonSetting("setting.autosettings.recalibrate.name", "setting.autosettings.recalibrate.desc")
      .setButtonName("Подобрать")
      .onClick(this::startAutoCalibration);

   private OptionsSnapshot snapshot;
   private String lastAppliedPreset = "";
   private String lastObservedPreset = "Medium";
   private boolean calibrating = false;
   private int calibrationTicks = 0;
   private long fpsSum = 0L;
   private int fpsSamples = 0;
   private int driftCheckTicks = 0;
   private boolean applying = false;

   public static AutoSettings getInstance() {
      return Instance.get(AutoSettings.class);
   }

   public AutoSettings() {
      super("module.autosettings.name", ModuleCategory.CLIENT);
      this.setup(this.preset, this.recalibrate);
   }

   @Override
   public void activate() {
      super.activate();
      if (mc.options == null) {
         return;
      }
      if (this.snapshot == null) {
         this.snapshot = OptionsSnapshot.capture(mc.options);
      }
      String initial = detectHardwarePreset();
      this.applyPreset(initial, true);
      this.beginCalibration();
      notifyMsg("AutoSettings: Замер FPS, играйте дальше, прорисовка может обновиться (" + initial + ")");
   }

   @Override
   public void deactivate() {
      this.calibrating = false;
      this.calibrationTicks = 0;
      if (this.snapshot != null && mc.options != null) {
         this.applying = true;
         try {
            this.snapshot.restore(mc.options);
         } finally {
            this.applying = false;
         }
         this.snapshot = null;
      }
      this.lastAppliedPreset = "";
      this.lastObservedPreset = this.preset.getSelected();
      super.deactivate();
   }

   public void startAutoCalibration() {
      if (mc.options == null) {
         return;
      }
      if (!this.isEnabled()) {
         this.setState(true);
         return;
      }
      if (this.snapshot == null) {
         this.snapshot = OptionsSnapshot.capture(mc.options);
      }
      String initial = detectHardwarePreset();
      this.applyPreset(initial, true);
      this.beginCalibration();
      notifyMsg("AutoSettings: Замер FPS запущен (пресет " + initial + ")");
   }

   private void beginCalibration() {
      this.calibrating = true;
      this.calibrationTicks = 0;
      this.fpsSum = 0L;
      this.fpsSamples = 0;
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.options == null) {
         return;
      }

      String selected = this.preset.getSelected();
      if (!selected.equals(this.lastObservedPreset)) {
         this.lastObservedPreset = selected;
         if (!"Custom".equals(selected)) {
            this.calibrating = false;
            this.applyPreset(selected, true);
            notifyMsg("AutoSettings: Пресет " + selected);
         }
         return;
      }

      if (this.calibrating) {
         if (mc.level != null && mc.player != null && mc.screen == null) {
            int fps = mc.getFps();
            if (fps > 0) {
               this.fpsSum += fps;
               this.fpsSamples++;
            }
            this.calibrationTicks++;
            if (this.calibrationTicks >= 100 && this.fpsSamples > 10) {
               this.calibrating = false;
               int avgFps = (int)Math.round((double)this.fpsSum / this.fpsSamples);
               int targetHz = detectMonitorRefreshRate();
               String cur = this.lastAppliedPreset.isEmpty() ? this.preset.getSelected() : this.lastAppliedPreset;
               String next = cur;
               if (avgFps < targetHz * 0.90) {
                  next = stepDown(cur);
               } else if (avgFps > targetHz * 1.25) {
                  next = stepUp(cur);
               }
               if (!next.equals(cur)) {
                  this.applyPreset(next, true);
                  notifyMsg("AutoSettings: " + cur + " → " + next + " (" + avgFps + " FPS / " + targetHz + " Гц)");
               } else {
                  notifyMsg("AutoSettings: " + cur + " · " + avgFps + " FPS");
               }
            }
         }
         return;
      }

      // Periodically check if player changed Minecraft Video Settings manually
      if (!this.applying && !"Custom".equals(selected) && !this.lastAppliedPreset.isEmpty()) {
         this.driftCheckTicks++;
         if (this.driftCheckTicks >= 20) {
            this.driftCheckTicks = 0;
            if (!matchesPreset(mc.options, this.lastAppliedPreset)) {
               this.preset.setSelected("Custom");
               this.lastObservedPreset = "Custom";
            }
         }
      }
   }

   private void applyPreset(String name, boolean save) {
      if (mc.options == null || "Custom".equals(name)) {
         return;
      }
      PresetSpec spec = PresetSpec.forName(name);
      this.applying = true;
      try {
         Options o = mc.options;
         o.framerateLimit().set(260);
         o.enableVsync().set(false);
         o.renderDistance().set(spec.renderDistance);
         o.simulationDistance().set(spec.simulationDistance);
         o.entityDistanceScaling().set(spec.entityDistance);
         o.cloudStatus().set(spec.clouds);
         o.particles().set(spec.particles);
         o.ambientOcclusion().set(spec.ao);
         o.entityShadows().set(spec.entityShadows);
         o.mipmapLevels().set(spec.mipmapLevels);
         o.biomeBlendRadius().set(spec.biomeBlend);
         o.menuBackgroundBlurriness().set(spec.blur);
         Optimizations opt = Optimizations.getInstance();
         if (opt != null) {
            opt.setStateSilent(spec.enableOptimizations);
         }
         if (save) {
            o.save();
         }
         this.lastAppliedPreset = name;
         this.preset.setSelected(name);
         this.lastObservedPreset = name;
         this.driftCheckTicks = 0;
      } finally {
         this.applying = false;
      }
   }

   private static boolean matchesPreset(Options o, String name) {
      PresetSpec spec = PresetSpec.forName(name);
      return o.renderDistance().get() == spec.renderDistance
         && o.simulationDistance().get() == spec.simulationDistance
         && Math.abs(o.entityDistanceScaling().get() - spec.entityDistance) < 0.01
         && o.cloudStatus().get() == spec.clouds
         && o.particles().get() == spec.particles
         && o.ambientOcclusion().get() == spec.ao
         && o.entityShadows().get() == spec.entityShadows
         && o.mipmapLevels().get() == spec.mipmapLevels
         && o.biomeBlendRadius().get() == spec.biomeBlend
         && o.menuBackgroundBlurriness().get() == spec.blur
         && !o.enableVsync().get();
   }

   private static String stepDown(String preset) {
      return switch (preset) {
         case "High" -> "Medium";
         case "Medium" -> "Low";
         default -> "Low";
      };
   }

   private static String stepUp(String preset) {
      return switch (preset) {
         case "Low" -> "Medium";
         case "Medium" -> "High";
         default -> "High";
      };
   }

   private static String detectHardwarePreset() {
      int score = 0;
      int cores = Runtime.getRuntime().availableProcessors();
      long maxMemMb = Runtime.getRuntime().maxMemory() / (1024L * 1024L);
      if (cores >= 8) score += 2;
      else if (cores >= 4) score += 1;
      if (maxMemMb >= 4096L) score += 2;
      else if (maxMemMb >= 2048L) score += 1;
      try {
         String renderer = GL11.glGetString(GL11.GL_RENDERER);
         if (renderer != null) {
            String low = renderer.toLowerCase(Locale.ROOT);
            if (low.contains("rtx") || low.contains("rx 6") || low.contains("rx 7") || low.contains("rx 9")
               || low.contains("apple m") || low.contains("gtx 1080") || low.contains("gtx 1660")) {
               score += 2;
            } else if (low.contains("mali") || low.contains("adreno") || low.contains("intel(r) hd")
               || low.contains("intel hd") || low.contains("llvmpipe") || low.contains("swiftshader")
               || low.contains("zink") || low.contains("virgl")) {
               score -= 1;
            }
         }
      } catch (Throwable ignored) {
      }
      if (score >= 5) return "High";
      if (score >= 2) return "Medium";
      return "Low";
   }

   private static int detectMonitorRefreshRate() {
      try {
         long monitor = GLFW.glfwGetPrimaryMonitor();
         if (monitor != 0L) {
            GLFWVidMode mode = GLFW.glfwGetVideoMode(monitor);
            if (mode != null && mode.refreshRate() > 0) {
               return Math.clamp(mode.refreshRate(), 60, 240);
            }
         }
      } catch (Throwable ignored) {
      }
      return 60;
   }

   private static void notifyMsg(String msg) {
      NotificationService ns = NotificationService.getInstance();
      if (ns != null) {
         ns.show(msg, 3000L);
      }
   }

   private record PresetSpec(
      int renderDistance,
      int simulationDistance,
      double entityDistance,
      CloudStatus clouds,
      ParticleStatus particles,
      boolean ao,
      boolean entityShadows,
      int mipmapLevels,
      int biomeBlend,
      int blur,
      boolean enableOptimizations
   ) {
      static PresetSpec forName(String name) {
         return switch (name) {
            case "Low" -> new PresetSpec(6, 5, 0.5, CloudStatus.OFF, ParticleStatus.MINIMAL, false, false, 0, 0, 0, true);
            case "High" -> new PresetSpec(16, 12, 1.0, CloudStatus.FANCY, ParticleStatus.ALL, true, true, 4, 2, 5, false);
            default -> new PresetSpec(10, 8, 0.75, CloudStatus.FAST, ParticleStatus.DECREASED, true, false, 2, 1, 2, true);
         };
      }
   }

   private static final class OptionsSnapshot {
      final int renderDistance;
      final int simulationDistance;
      final double entityDistanceScaling;
      final int framerateLimit;
      final boolean enableVsync;
      final CloudStatus cloudStatus;
      final int cloudRange;
      final boolean ambientOcclusion;
      final int menuBackgroundBlurriness;
      final int mipmapLevels;
      final int biomeBlendRadius;
      final boolean entityShadows;
      final ParticleStatus particles;
      final boolean optimizationsEnabled;

      OptionsSnapshot(Options o, boolean optEnabled) {
         this.renderDistance = o.renderDistance().get();
         this.simulationDistance = o.simulationDistance().get();
         this.entityDistanceScaling = o.entityDistanceScaling().get();
         this.framerateLimit = o.framerateLimit().get();
         this.enableVsync = o.enableVsync().get();
         this.cloudStatus = o.cloudStatus().get();
         this.cloudRange = o.cloudRange().get();
         this.ambientOcclusion = o.ambientOcclusion().get();
         this.menuBackgroundBlurriness = o.menuBackgroundBlurriness().get();
         this.mipmapLevels = o.mipmapLevels().get();
         this.biomeBlendRadius = o.biomeBlendRadius().get();
         this.entityShadows = o.entityShadows().get();
         this.particles = o.particles().get();
         this.optimizationsEnabled = optEnabled;
      }

      static OptionsSnapshot capture(Options o) {
         Optimizations opt = Optimizations.getInstance();
         return new OptionsSnapshot(o, opt != null && opt.isEnabled());
      }

      void restore(Options o) {
         o.renderDistance().set(this.renderDistance);
         o.simulationDistance().set(this.simulationDistance);
         o.entityDistanceScaling().set(this.entityDistanceScaling);
         o.framerateLimit().set(this.framerateLimit);
         o.enableVsync().set(this.enableVsync);
         o.cloudStatus().set(this.cloudStatus);
         o.cloudRange().set(this.cloudRange);
         o.ambientOcclusion().set(this.ambientOcclusion);
         o.menuBackgroundBlurriness().set(this.menuBackgroundBlurriness);
         o.mipmapLevels().set(this.mipmapLevels);
         o.biomeBlendRadius().set(this.biomeBlendRadius);
         o.entityShadows().set(this.entityShadows);
         o.particles().set(this.particles);
         o.save();
         Optimizations opt = Optimizations.getInstance();
         if (opt != null) {
            opt.setStateSilent(this.optimizationsEnabled);
         }
      }
   }
}
