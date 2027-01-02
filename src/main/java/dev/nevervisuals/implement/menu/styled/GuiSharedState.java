package dev.nevervisuals.implement.menu.styled;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import dev.nevervisuals.api.feature.module.Category;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.Setting;
import dev.nevervisuals.core.Main;
import dev.nevervisuals.implement.features.modules.client.AccountManager;
import dev.nevervisuals.implement.features.modules.client.ClickFriend;
import dev.nevervisuals.implement.features.modules.client.CommandSystem;
import dev.nevervisuals.implement.features.modules.client.KeyBind;
import dev.nevervisuals.implement.features.modules.client.Language;
import dev.nevervisuals.implement.features.modules.client.MacroManager;
import dev.nevervisuals.implement.features.modules.client.Optimizations;
import dev.nevervisuals.implement.features.modules.client.Party;
import dev.nevervisuals.implement.features.modules.client.Theme;
import dev.nevervisuals.implement.features.modules.world.Gps;

/**
 * Persistent UI state shared across ClickGUI (tabs, settings view, search, scroll, bindings).
 */
public final class GuiSharedState {
   public enum TabKind {
      CATEGORY, THEMES, CONFIGS, FRIENDS, FAVORITES
   }

   public record NavTab(String id, String label, TabKind kind, Category category) {
   }

   public final SettingWidgets widgets = new SettingWidgets();
   public final SubPages subPages = new SubPages(this.widgets);
   public final UiAnim.Registry anims = new UiAnim.Registry();

   public String activeTabId = "cat:visuals";
   public String searchText = "";
   public boolean searchFocused = false;
   public boolean settingsOpen = false;
   public String activeSettingsTab = "general";

   public final Map<String, Float> scrollTargets = new HashMap<>();
   public final Map<String, Float> scrollValues = new HashMap<>();
   public final Set<Module> favoriteModules = new HashSet<>();

   public float panelOffsetX = 0.0F;
   public float panelOffsetY = 0.0F;

   public static boolean isClientSettingsModule(Module m) {
      return m instanceof Theme
         || m instanceof Language
         || m instanceof KeyBind
         || m instanceof CommandSystem
         || m instanceof Optimizations
         || m instanceof AccountManager
         || m instanceof MacroManager
         || m instanceof Party
         || m instanceof ClickFriend
         || m instanceof Gps;
   }

   public static boolean isGeneralSettingsModule(Module m) {
      return isClientSettingsModule(m) && !(m instanceof Theme) && !(m instanceof Gps) && !(m instanceof MacroManager);
   }

   public List<NavTab> buildTabs(boolean includeFavorites) {
      List<NavTab> tabs = new ArrayList<>();
      if (includeFavorites) {
         tabs.add(new NavTab("fav", "Избранное", TabKind.FAVORITES, null));
      }
      for (ModuleCategory cat : ModuleCategory.values()) {
         if (cat != ModuleCategory.PERSONAL_INFO && cat != ModuleCategory.HOME && cat != ModuleCategory.SEARCH) {
            tabs.add(new NavTab("cat:" + cat.getIdentifier(), cat.getLocalizedName(), TabKind.CATEGORY, cat));
         }
      }
      if (Main.getInstance().getModuleProvider() != null) {
         java.util.Set<String> seenCustom = new java.util.HashSet<>();
         for (Module m : Main.getInstance().getModuleProvider().getModules()) {
            Category c = m.getCategory();
            if (c != null && !(c instanceof ModuleCategory) && seenCustom.add(c.getIdentifier())) {
               tabs.add(new NavTab("cat:" + c.getIdentifier(), c.getLocalizedName(), TabKind.CATEGORY, c));
            }
         }
      }
      return tabs;
   }

   public int countActiveModules(NavTab tab) {
      if (Main.getInstance().getModuleProvider() == null || tab == null) {
         return 0;
      }
      int count = 0;
      for (Module m : Main.getInstance().getModuleProvider().getModules()) {
         if (!m.isEnabled() || !m.isVisible()) {
            continue;
         }
         if (tab.kind() == TabKind.FAVORITES) {
            if (this.favoriteModules.contains(m)) {
               count++;
            }
         } else if (tab.category() != null && m.getCategory().equals(tab.category()) && !isClientSettingsModule(m)) {
            count++;
         }
      }
      return count;
   }

   public NavTab resolveActiveTab(List<NavTab> tabs) {
      for (NavTab tab : tabs) {
         if (tab.id().equals(this.activeTabId)) {
            return tab;
         }
      }
      return tabs.getFirst();
   }

   public List<Module> collectModules(NavTab active) {
      List<Module> result = new ArrayList<>();
      if (Main.getInstance().getModuleProvider() == null) {
         return result;
      }
      String q = this.searchText.trim().toLowerCase(Locale.ROOT);
      List<Module> starts = new ArrayList<>();
      List<Module> contains = new ArrayList<>();
      for (Module m : Main.getInstance().getModuleProvider().getModules()) {
         if (!m.isVisible()) {
            continue;
         }
         if (!q.isEmpty()) {
            String n = m.getVisibleName() != null ? m.getVisibleName().toLowerCase(Locale.ROOT) : "";
            String raw = m.getIdentifier() != null ? m.getIdentifier().toLowerCase(Locale.ROOT) : "";
            String d = m.getDescription() != null ? m.getDescription().toLowerCase(Locale.ROOT) : "";
            if (n.startsWith(q) || raw.startsWith(q)) {
               starts.add(m);
            } else if (n.contains(q) || raw.contains(q) || d.contains(q)) {
               contains.add(m);
            }
         } else if (active.kind() == TabKind.FAVORITES) {
            if (this.favoriteModules.contains(m)) {
               result.add(m);
            }
         } else if (active.category() != null && m.getCategory().equals(active.category()) && !isClientSettingsModule(m)) {
            result.add(m);
         }
      }
      if (!q.isEmpty()) {
         result.addAll(starts);
         result.addAll(contains);
      } else {
         result.sort((a, b) -> {
            String na = a.getVisibleName() != null ? a.getVisibleName() : "";
            String nb = b.getVisibleName() != null ? b.getVisibleName() : "";
            return na.compareToIgnoreCase(nb);
         });
      }
      return result;
   }

   public List<Module> collectGeneralSettingsModules() {
      List<Module> result = new ArrayList<>();
      if (Main.getInstance().getModuleProvider() == null) {
         return result;
      }
      for (Module m : Main.getInstance().getModuleProvider().getModules()) {
         if (m.isVisible() && isGeneralSettingsModule(m)) {
            result.add(m);
         }
      }
      result.sort((a, b) -> {
         String na = a.getVisibleName() != null ? a.getVisibleName() : "";
         String nb = b.getVisibleName() != null ? b.getVisibleName() : "";
         return na.compareToIgnoreCase(nb);
      });
      return result;
   }

   public boolean hasSettings(Module module) {
      if (module == null || module.settings() == null) {
         return false;
      }
      for (Setting s : module.settings()) {
         if (s.isVisible()) {
            return true;
         }
      }
      return false;
   }

   public void updateScrolls(float dt) {
      for (Map.Entry<String, Float> e : this.scrollTargets.entrySet()) {
         String k = e.getKey();
         float target = e.getValue();
         float cur = this.scrollValues.getOrDefault(k, target);
         float next = UiAnim.approach(cur, target, dt, 18.0F);
         if (Math.abs(next - target) < 0.1F) {
            next = target;
         }
         this.scrollValues.put(k, next);
      }
   }

   public void addScroll(String key, float wheelDelta, float maxScroll) {
      float cur = this.scrollTargets.getOrDefault(key, this.scrollValues.getOrDefault(key, 0.0F));
      float next = Math.max(0.0F, Math.min(maxScroll, cur - wheelDelta));
      this.scrollTargets.put(key, next);
   }

   public void clampScroll(String key, float maxScroll) {
      float cur = this.scrollTargets.getOrDefault(key, 0.0F);
      if (cur > maxScroll) {
         this.scrollTargets.put(key, Math.max(0.0F, maxScroll));
      }
   }
}
