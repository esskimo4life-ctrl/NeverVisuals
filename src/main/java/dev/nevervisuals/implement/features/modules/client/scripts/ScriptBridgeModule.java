package dev.nevervisuals.implement.features.modules.client.scripts;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.ModuleProvider;
import dev.nevervisuals.api.feature.module.setting.Setting;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.implement.menu.MenuScreen;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;

/**
 * Exposes every built-in Lua preset and every AI-created / custom Lua script
 * directly as a real module card inside ClickGUI's "Прочее" (CLIENT) category.
 */
public final class ScriptBridgeModule extends Module {
   private record SettingBinding(ScriptSetting scriptSetting, Setting uiSetting) {}

   private final String scriptId;
   private final ScriptPresets.Preset preset;
   private ScriptInstance instance;
   private final List<SettingBinding> bindings = new ArrayList<>();
   private boolean syncing = false;

   public ScriptBridgeModule(String scriptId, ScriptPresets.Preset preset, ScriptInstance instance) {
      super("script_" + scriptId, ModuleCategory.SCRIPTS);
      this.scriptId = scriptId;
      this.preset = preset;
      this.instance = instance;
      this.rebuildSettings();
      if (instance != null) {
         this.setStateSilent(instance.enabled);
      }
   }

   public String getScriptId() {
      return this.scriptId;
   }

   public ScriptPresets.Preset getPreset() {
      return this.preset;
   }

   public ScriptInstance getInstance() {
      return this.instance;
   }

   @Override
   public void setState(boolean state) {
      // Allow toggling/downloading built-in scripts even outside a world (Main Menu)
      super.setStateSilent(state);
      if (state) {
         this.activate();
      } else {
         this.deactivate();
      }
   }

   @Override
   public String getVisibleName() {
      if (this.instance != null && this.instance.name != null && !this.instance.name.isBlank()
         && !this.instance.name.equalsIgnoreCase(this.scriptId)) {
         return this.instance.name;
      }
      if (this.preset != null) {
         return this.preset.title();
      }
      return this.scriptId.replace('_', ' ');
   }

   @Override
   public String getDescription() {
      if (this.instance != null) {
         String base = (this.instance.description != null && !this.instance.description.isBlank())
            ? this.instance.description
            : ("Lua-скрипт • " + this.instance.author);
         if (this.instance.lastError != null) {
            return "Ошибка: " + this.instance.lastError;
         }
         return base;
      }
      if (this.preset != null) {
         return this.preset.subtitle() + " • Нажмите «Скачать»";
      }
      return "Пользовательский Lua-скрипт";
   }

   @Override
   public void activate() {
      if (this.syncing) return;
      this.syncing = true;
      try {
         if (this.instance == null && this.preset != null) {
            // Auto-download & enable when user toggles a built-in preset ON directly in Прочее
            ScriptManager.getInstance().installPreset(this.preset, true);
            return;
         }
         if (this.instance != null) {
            ScriptManager.getInstance().setEnabled(this.instance, true);
         }
      } finally {
         this.syncing = false;
      }
   }

   @Override
   public void deactivate() {
      if (this.syncing) return;
      this.syncing = true;
      try {
         if (this.instance != null) {
            ScriptManager.getInstance().setEnabled(this.instance, false);
         }
      } finally {
         this.syncing = false;
      }
   }

   private void downloadAndEnable() {
      if (this.preset == null) return;
      ScriptManager.getInstance().installPreset(this.preset, true);
   }

   public void bindInstance(ScriptInstance next, boolean forceRebuild) {
      boolean changed = forceRebuild || this.instance != next;
      this.instance = next;
      if (changed) {
         this.rebuildSettings();
      }
      this.syncing = true;
      try {
         this.setStateSilent(next != null && next.enabled);
      } finally {
         this.syncing = false;
      }
   }

   public void rebuildSettings() {
      this.bindings.clear();
      this.settings().clear();
      List<Setting> built = new ArrayList<>();

      if (this.instance == null) {
         // Not yet installed built-in preset -> 1-click "Скачать" button
         built.add(
            new ButtonSetting("setting.script.download.name", "setting.script.download.desc")
               .setButtonName("Скачать")
               .onClick(this::downloadAndEnable)
         );
      } else {
         for (ScriptSetting ss : this.instance.settings) {
            Setting ui = switch (ss.type) {
               case SLIDER -> new ValueSetting(ss.name, ss.name)
                  .range((float)ss.min, (float)ss.max)
                  .setValue((float)ss.numValue);
               case TOGGLE -> new BooleanSetting(ss.name, ss.name)
                  .setValue(ss.boolValue);
               case MODE -> {
                  String[] opts = ss.modes.isEmpty() ? new String[]{"Default"} : ss.modes.toArray(String[]::new);
                  SelectSetting sel = new SelectSetting(ss.name, ss.name).value(opts);
                  sel.selected(ss.modeValue);
                  yield sel;
               }
               case COLOR -> new ColorSetting(ss.name, ss.name)
                  .value(ss.colorValue);
            };
            ui.literal();
            this.bindings.add(new SettingBinding(ss, ui));
            built.add(ui);
         }

         built.add(
            new ButtonSetting("setting.script.reload.name", "setting.script.reload.desc")
               .setButtonName("Обновить")
               .onClick(() -> {
                  if (this.instance != null) {
                     ScriptManager.getInstance().loadOrReloadScript(this.instance.fileName, this.instance.sourceCode, this.instance.enabled);
                  }
               })
         );
         built.add(
            new ButtonSetting("setting.script.delete.name", "setting.script.delete.desc")
               .setButtonName("Удалить")
               .onClick(() -> {
                  if (this.instance != null) {
                     ScriptManager.getInstance().deleteScript(this.instance);
                  }
               })
         );
      }

      this.setup(built.toArray(Setting[]::new));
   }

   /**
    * Pushes any edits made inside ClickGUI "Прочее" into the live Lua ScriptSetting values.
    * Returns true if at least one setting changed and state.json should be saved.
    */
   public boolean syncSettingsToScript() {
      if (this.instance == null || this.bindings.isEmpty()) {
         return false;
      }
      boolean dirty = false;
      for (SettingBinding b : this.bindings) {
         ScriptSetting ss = b.scriptSetting;
         Setting ui = b.uiSetting;
         switch (ss.type) {
            case SLIDER -> {
               if (ui instanceof ValueSetting vs) {
                  double val = vs.getValue();
                  // Snap to step & compare post-clamp value so state.json isn't rewritten 20x/sec!
                  double step = ss.step > 0.0 ? ss.step : 0.01;
                  double snapped = Math.max(ss.min, Math.min(ss.max, Math.round(val / step) * step));
                  if (Math.abs(snapped - ss.numValue) > Math.max(1.0E-4, step * 0.25)) {
                     ss.setNumClamped(snapped);
                     vs.setValue((float)ss.numValue);
                     dirty = true;
                  }
               }
            }
            case TOGGLE -> {
               if (ui instanceof BooleanSetting bs && bs.isValue() != ss.boolValue) {
                  ss.boolValue = bs.isValue();
                  dirty = true;
               }
            }
            case MODE -> {
               if (ui instanceof SelectSetting sel) {
                  String chosen = sel.getSelected();
                  if (chosen != null && !chosen.equals(ss.modeValue) && ss.modes.contains(chosen)) {
                     ss.modeValue = chosen;
                     dirty = true;
                  }
               }
            }
            case COLOR -> {
               if (ui instanceof ColorSetting cs) {
                  int col = cs.getColor();
                  if (col != ss.colorValue) {
                     ss.colorValue = col;
                     dirty = true;
                  }
               }
            }
         }
      }
      return dirty;
   }

   // =========================================================================
   //  Static registration & live synchronization with ModuleProvider
   // =========================================================================

   public static void registerPresets(List<Module> target) {
      if (target == null) return;
      for (ScriptPresets.Preset preset : ScriptPresets.ALL) {
         if (findIn(target, preset.id()) == null) {
            target.add(new ScriptBridgeModule(preset.id(), preset, null));
         }
      }
   }

   public static void syncAll() {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && !mc.isSameThread()) {
         mc.execute(ScriptBridgeModule::syncAllNow);
         return;
      }
      syncAllNow();
   }

   public static void syncAllNow() {
      ModuleProvider provider = ModuleProvider.getInstance();
      if (provider == null) return;
      List<Module> modules = provider.getModules();
      ScriptManager mgr = ScriptManager.getInstance();
      List<ScriptInstance> liveScripts = mgr.getScripts();

      Set<String> presetIds = new HashSet<>();
      for (ScriptPresets.Preset preset : ScriptPresets.ALL) {
         presetIds.add(preset.id().toLowerCase(java.util.Locale.ROOT));
         ScriptBridgeModule bridge = findIn(modules, preset.id());
         ScriptInstance live = mgr.findScript(preset.id());
         if (live == null) {
            live = mgr.findScript(preset.fileName());
         }
         if (bridge == null) {
            bridge = new ScriptBridgeModule(preset.id(), preset, live);
            modules.add(bridge);
         } else {
            bridge.bindInstance(live, false);
         }
      }

      Set<String> liveIds = new HashSet<>();
      for (ScriptInstance s : liveScripts) {
         String low = s.id.toLowerCase(java.util.Locale.ROOT);
         liveIds.add(low);
         ScriptBridgeModule bridge = findIn(modules, s.id);
         if (bridge == null) {
            modules.add(new ScriptBridgeModule(s.id, null, s));
         } else {
            bridge.bindInstance(s, false);
         }
      }

      // Remove deleted non-preset custom scripts from Прочее
      modules.removeIf(m -> m instanceof ScriptBridgeModule sb
         && sb.preset == null
         && !presetIds.contains(sb.scriptId.toLowerCase(java.util.Locale.ROOT))
         && !liveIds.contains(sb.scriptId.toLowerCase(java.util.Locale.ROOT)));

      if (MenuScreen.INSTANCE != null) {
         MenuScreen.INSTANCE.refreshModules();
      }
   }

   public static boolean pushAllSettingsToScripts() {
      ModuleProvider provider = ModuleProvider.getInstance();
      if (provider == null) return false;
      boolean dirty = false;
      for (Module m : provider.getModules()) {
         if (m instanceof ScriptBridgeModule sb && sb.syncSettingsToScript()) {
            dirty = true;
         }
      }
      return dirty;
   }

   private static ScriptBridgeModule findIn(List<Module> modules, String id) {
      if (id == null) return null;
      for (Module m : modules) {
         if (m instanceof ScriptBridgeModule sb && sb.scriptId.equalsIgnoreCase(id)) {
            return sb;
         }
      }
      return null;
   }
}
