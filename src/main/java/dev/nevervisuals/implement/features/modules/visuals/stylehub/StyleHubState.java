package dev.nevervisuals.implement.features.modules.visuals.stylehub;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;

public final class StyleHubState {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final int MAX_PRESETS = 16;
   private static StyleHubState instance;

   public static final class Preset {
      public String name = "Пресет";
      public int swordPick = -1;
      public int diamondSwordPick = -1;
      public int netheriteSwordPick = -1;
      public int macePick = -1;
      public int applePick = -1;
      public int inventoryPick = -1;
      public int skyId = -1;
      public int diamondArmorPick = -1;
      public int netheriteArmorPick = -1;
      public String diamondArmorSkin = "";
      public String netheriteArmorSkin = "";
      public int clickSoundPick = -1;
      public int glowPick = -1;
      public Map<String, String> talismanStyles = new LinkedHashMap<>();
      public Map<String, String> sphereStyles = new LinkedHashMap<>();

      public int activeCount() {
         int count = 0;
         if (this.diamondSwordPick >= 0 || this.netheriteSwordPick >= 0 || this.swordPick >= 0) count++;
         if (this.macePick >= 0) count++;
         if (this.applePick >= 0) count++;
         if (this.inventoryPick >= 0) count++;
         if (this.skyId >= 0) count++;
         if (!isBlank(this.diamondArmorSkin) || this.diamondArmorPick >= 1) count++;
         if (!isBlank(this.netheriteArmorSkin) || this.netheriteArmorPick >= 1) count++;
         if (this.clickSoundPick >= 0) count++;
         if (this.glowPick >= 0) count++;
         if (this.talismanStyles != null && !this.talismanStyles.isEmpty()) count++;
         if (this.sphereStyles != null && !this.sphereStyles.isEmpty()) count++;
         return count;
      }

      public String summary() {
         List<String> parts = new ArrayList<>();
         if (this.diamondSwordPick >= 0 || this.netheriteSwordPick >= 0 || this.swordPick >= 0) parts.add("Меч");
         if (this.macePick >= 0) parts.add("Булава");
         if (this.applePick >= 0) parts.add("Чарка");
         if (!isBlank(this.diamondArmorSkin) || !isBlank(this.netheriteArmorSkin) || this.diamondArmorPick >= 1 || this.netheriteArmorPick >= 1) parts.add("Броня");
         if (this.skyId >= 0) parts.add("Небо");
         if (this.inventoryPick >= 0) parts.add("Инв.");
         if (this.clickSoundPick >= 0) parts.add("Клики");
         if (this.glowPick >= 0) parts.add("Свеч.");
         if (this.talismanStyles != null && !this.talismanStyles.isEmpty()) {
            parts.add("Тал.(" + this.talismanStyles.size() + ")");
         }
         if (this.sphereStyles != null && !this.sphereStyles.isEmpty()) {
            parts.add("Сф.(" + this.sphereStyles.size() + ")");
         }
         return parts.isEmpty() ? "По умолчанию" : String.join(" · ", parts);
      }

      private void copyFrom(StyleHubState state) {
         this.swordPick = state.swordPick;
         this.diamondSwordPick = state.diamondSwordPick;
         this.netheriteSwordPick = state.netheriteSwordPick;
         this.macePick = state.macePick;
         this.applePick = state.applePick;
         this.inventoryPick = state.inventoryPick;
         this.skyId = state.skyId;
         this.diamondArmorPick = state.diamondArmorPick;
         this.netheriteArmorPick = state.netheriteArmorPick;
         this.diamondArmorSkin = state.diamondArmorSkin;
         this.netheriteArmorSkin = state.netheriteArmorSkin;
         this.clickSoundPick = state.clickSoundPick;
         this.glowPick = state.glowPick;
         this.talismanStyles = new LinkedHashMap<>(state.talismanStyles);
         this.sphereStyles = new LinkedHashMap<>(state.sphereStyles);
      }
   }

   public int swordPick = -1;
   public int diamondSwordPick = -1;
   public int netheriteSwordPick = -1;
   public int macePick = -1;
   public int applePick = -1;
   public int inventoryPick = -1;
   public int skyId = -1;
   public int diamondArmorPick = -1;
   public int netheriteArmorPick = -1;
   public String diamondArmorSkin = "";
   public String netheriteArmorSkin = "";
   public int clickSoundPick = -1;
   public int glowPick = -1;
   public Map<String, String> talismanStyles = new LinkedHashMap<>();
   public Map<String, String> sphereStyles = new LinkedHashMap<>();
   public Set<String> favorites = new LinkedHashSet<>();
   public List<Preset> presets = new ArrayList<>();

   public static synchronized StyleHubState get() {
      if (instance == null) {
         instance = load();
      }
      return instance;
   }

   private static Path configPath() {
      return FabricLoader.getInstance().getConfigDir().resolve("nevervisuals").resolve("stylehub.json");
   }

   private static StyleHubState load() {
      Path p = configPath();
      if (Files.isRegularFile(p)) {
         try {
            StyleHubState loaded = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), StyleHubState.class);
            if (loaded != null) {
               if (loaded.talismanStyles == null) loaded.talismanStyles = new LinkedHashMap<>();
               if (loaded.sphereStyles == null) loaded.sphereStyles = new LinkedHashMap<>();
               if (loaded.favorites == null) loaded.favorites = new LinkedHashSet<>();
               if (loaded.presets == null) loaded.presets = new ArrayList<>();
               if (loaded.diamondArmorSkin == null) loaded.diamondArmorSkin = "";
               if (loaded.netheriteArmorSkin == null) loaded.netheriteArmorSkin = "";
               for (Preset pr : loaded.presets) {
                  if (pr.talismanStyles == null) pr.talismanStyles = new LinkedHashMap<>();
                  if (pr.sphereStyles == null) pr.sphereStyles = new LinkedHashMap<>();
                  if (pr.diamondArmorSkin == null) pr.diamondArmorSkin = "";
                  if (pr.netheriteArmorSkin == null) pr.netheriteArmorSkin = "";
                  if (pr.name == null || pr.name.isBlank()) pr.name = "Пресет";
               }
               loaded.clampAll();
               return loaded;
            }
         } catch (Exception ignored) {
         }
      }
      return new StyleHubState();
   }

   private static boolean isBlank(String s) {
      return s == null || s.isBlank();
   }

   public static boolean isValidArmorSkin(String skin) {
      if (isBlank(skin)) {
         return false;
      }
      int colon = skin.indexOf(':');
      if (colon <= 0 || colon >= skin.length() - 1) {
         return false;
      }
      String mat = skin.substring(0, colon);
      int id;
      try {
         id = Integer.parseInt(skin.substring(colon + 1));
      } catch (NumberFormatException ignored) {
         return false;
      }
      if ("diamond".equals(mat)) {
         return id >= 1 && id <= StyleHubCatalog.DIAMOND_ARMOR_COUNT;
      }
      if ("netherite".equals(mat)) {
         return id >= 1 && id <= StyleHubCatalog.NETHERITE_ARMOR_COUNT;
      }
      return false;
   }

   public static String formatArmorSkinShort(String skin) {
      if (!isValidArmorSkin(skin)) {
         return "—";
      }
      int colon = skin.indexOf(':');
      String mat = skin.substring(0, colon);
      String id = skin.substring(colon + 1);
      return ("diamond".equals(mat) ? "А#" : "Н#") + id;
   }

   private void syncLegacyFields() {
      this.swordPick = this.diamondSwordPick == this.netheriteSwordPick
         ? this.diamondSwordPick
         : Math.max(this.diamondSwordPick, this.netheriteSwordPick);
      this.diamondArmorPick = extractOwnArmorId(this.diamondArmorSkin, "diamond");
      this.netheriteArmorPick = extractOwnArmorId(this.netheriteArmorSkin, "netherite");
   }

   private static int extractOwnArmorId(String skin, String expectedMat) {
      if (!isValidArmorSkin(skin)) {
         return -1;
      }
      int colon = skin.indexOf(':');
      if (!expectedMat.equals(skin.substring(0, colon))) {
         return -1;
      }
      return Integer.parseInt(skin.substring(colon + 1));
   }

   public void setSwordPickForTarget(int targetMode, int pick) {
      if (pick < -1 || pick >= StyleHubCatalog.SWORDS.length) {
         return;
      }
      if (targetMode == 0) {
         if (this.diamondSwordPick == pick && this.netheriteSwordPick == pick) {
            this.diamondSwordPick = -1;
            this.netheriteSwordPick = -1;
         } else {
            this.diamondSwordPick = pick;
            this.netheriteSwordPick = pick;
         }
      } else if (targetMode == 1) {
         this.diamondSwordPick = this.diamondSwordPick == pick ? -1 : pick;
      } else if (targetMode == 2) {
         this.netheriteSwordPick = this.netheriteSwordPick == pick ? -1 : pick;
      }
      this.syncLegacyFields();
      this.saveAsync();
   }

   public void setArmorSkinForTarget(int targetMode, String skin) {
      String clean = isValidArmorSkin(skin) ? skin : "";
      if (targetMode == 0) {
         if (!clean.isEmpty() && clean.equals(this.diamondArmorSkin) && clean.equals(this.netheriteArmorSkin)) {
            this.diamondArmorSkin = "";
            this.netheriteArmorSkin = "";
         } else {
            this.diamondArmorSkin = clean;
            this.netheriteArmorSkin = clean;
         }
      } else if (targetMode == 1) {
         this.diamondArmorSkin = (!clean.isEmpty() && clean.equals(this.diamondArmorSkin)) ? "" : clean;
      } else if (targetMode == 2) {
         this.netheriteArmorSkin = (!clean.isEmpty() && clean.equals(this.netheriteArmorSkin)) ? "" : clean;
      }
      this.syncLegacyFields();
      this.saveAsync();
   }

   private void clampAll() {
      if (swordPick < -1 || swordPick >= StyleHubCatalog.SWORDS.length) swordPick = -1;
      if (diamondSwordPick < -1 || diamondSwordPick >= StyleHubCatalog.SWORDS.length) diamondSwordPick = -1;
      if (netheriteSwordPick < -1 || netheriteSwordPick >= StyleHubCatalog.SWORDS.length) netheriteSwordPick = -1;
      if (diamondSwordPick == -1 && netheriteSwordPick == -1 && swordPick >= 0) {
         diamondSwordPick = swordPick;
         netheriteSwordPick = swordPick;
      }
      if (macePick < -1 || macePick >= StyleHubCatalog.MACES.length) macePick = -1;
      if (applePick < -1 || applePick >= StyleHubCatalog.APPLES.length) applePick = -1;
      if (inventoryPick < -1 || inventoryPick >= StyleHubCatalog.INVENTORIES.length) inventoryPick = -1;
      if (diamondArmorPick < 0 || diamondArmorPick > StyleHubCatalog.DIAMOND_ARMOR_COUNT) diamondArmorPick = -1;
      if (netheriteArmorPick < 0 || netheriteArmorPick > StyleHubCatalog.NETHERITE_ARMOR_COUNT) netheriteArmorPick = -1;
      if (diamondArmorSkin == null) diamondArmorSkin = "";
      if (netheriteArmorSkin == null) netheriteArmorSkin = "";
      if (diamondArmorSkin.isEmpty() && diamondArmorPick >= 1) diamondArmorSkin = "diamond:" + diamondArmorPick;
      if (netheriteArmorSkin.isEmpty() && netheriteArmorPick >= 1) netheriteArmorSkin = "netherite:" + netheriteArmorPick;
      if (!isValidArmorSkin(diamondArmorSkin)) diamondArmorSkin = "";
      if (!isValidArmorSkin(netheriteArmorSkin)) netheriteArmorSkin = "";
      if (clickSoundPick < -1 || clickSoundPick >= StyleHubCatalog.CLICK_SOUNDS.length) clickSoundPick = -1;
      if (glowPick < -1 || glowPick >= StyleHubCatalog.GLOW_MODES.length) glowPick = -1;
      if (skyId >= 0) {
         boolean found = false;
         for (StyleHubCatalog.SkyEntry sk : StyleHubCatalog.SKIES) {
            if (sk.id() == skyId) {
               found = true;
               break;
            }
         }
         if (!found) skyId = -1;
      }
      this.syncLegacyFields();
   }

   public void saveAsync() {
      final String json;
      synchronized (this) {
         json = GSON.toJson(this);
      }
      CompletableFuture.runAsync(() -> {
         try {
            Path p = configPath();
            Files.createDirectories(p.getParent());
            Files.writeString(p, json, StandardCharsets.UTF_8);
         } catch (IOException ignored) {
         }
      });
   }

   public String getTalismanStyle(StyleHubCatalog.TalismanType type) {
      return this.talismanStyles.get(type.id);
   }

   public void setTalismanStyle(StyleHubCatalog.TalismanType type, String styleId) {
      if (styleId == null || styleId.isEmpty()) {
         this.talismanStyles.remove(type.id);
      } else {
         this.talismanStyles.put(type.id, styleId);
      }
      this.saveAsync();
   }

   public void applyTalismanStyleToAll(String styleId) {
      if (styleId == null || styleId.isEmpty()) {
         this.talismanStyles.clear();
      } else {
         for (StyleHubCatalog.TalismanType t : StyleHubCatalog.TalismanType.values()) {
            this.talismanStyles.put(t.id, styleId);
         }
      }
      this.saveAsync();
   }

   public String getSphereStyle(StyleHubCatalog.SphereType type) {
      return this.sphereStyles.get(type.id);
   }

   public void setSphereStyle(StyleHubCatalog.SphereType type, String styleId) {
      if (styleId == null || styleId.isEmpty()) {
         this.sphereStyles.remove(type.id);
      } else {
         this.sphereStyles.put(type.id, styleId);
      }
      this.saveAsync();
   }

   public void applySphereStyleToAll(String styleId) {
      if (styleId == null || styleId.isEmpty()) {
         this.sphereStyles.clear();
      } else {
         for (StyleHubCatalog.SphereType s : StyleHubCatalog.SphereType.values()) {
            this.sphereStyles.put(s.id, styleId);
         }
      }
      this.saveAsync();
   }

   public boolean isFavorite(String key) {
      return key != null && this.favorites.contains(key);
   }

   public void toggleFavorite(String key) {
      if (key == null || key.isEmpty()) {
         return;
      }
      if (!this.favorites.remove(key)) {
         this.favorites.add(key);
      }
      this.saveAsync();
   }

   public Preset saveCurrentAsPreset(String rawName) {
      String name = rawName == null ? "" : rawName.trim();
      if (name.isEmpty()) {
         name = "Пресет #" + (this.presets.size() + 1);
      }
      if (name.length() > 20) {
         name = name.substring(0, 20);
      }
      for (Preset existing : this.presets) {
         if (existing.name != null && existing.name.equalsIgnoreCase(name)) {
            existing.name = name;
            existing.copyFrom(this);
            this.saveAsync();
            return existing;
         }
      }
      if (this.presets.size() >= MAX_PRESETS) {
         this.presets.remove(this.presets.size() - 1);
      }
      Preset preset = new Preset();
      preset.name = name;
      preset.copyFrom(this);
      this.presets.add(0, preset);
      this.saveAsync();
      return preset;
   }

   public void overwritePreset(int index) {
      if (index < 0 || index >= this.presets.size()) {
         return;
      }
      this.presets.get(index).copyFrom(this);
      this.saveAsync();
   }

   public boolean applyPreset(int index) {
      if (index < 0 || index >= this.presets.size()) {
         return false;
      }
      Preset pr = this.presets.get(index);
      String nextDSkin = !isBlank(pr.diamondArmorSkin) ? pr.diamondArmorSkin : (pr.diamondArmorPick >= 1 ? "diamond:" + pr.diamondArmorPick : "");
      String nextNSkin = !isBlank(pr.netheriteArmorSkin) ? pr.netheriteArmorSkin : (pr.netheriteArmorPick >= 1 ? "netherite:" + pr.netheriteArmorPick : "");
      int nextDSword = pr.diamondSwordPick;
      int nextNSword = pr.netheriteSwordPick;
      if (nextDSword == -1 && nextNSword == -1 && pr.swordPick >= 0) {
         nextDSword = pr.swordPick;
         nextNSword = pr.swordPick;
      }

      boolean packChanged = !this.diamondArmorSkin.equals(nextDSkin)
         || !this.netheriteArmorSkin.equals(nextNSkin)
         || this.clickSoundPick != pr.clickSoundPick
         || this.glowPick != pr.glowPick;

      this.swordPick = pr.swordPick;
      this.diamondSwordPick = nextDSword;
      this.netheriteSwordPick = nextNSword;
      this.macePick = pr.macePick;
      this.applePick = pr.applePick;
      this.inventoryPick = pr.inventoryPick;
      this.skyId = pr.skyId;
      this.diamondArmorPick = pr.diamondArmorPick;
      this.netheriteArmorPick = pr.netheriteArmorPick;
      this.diamondArmorSkin = nextDSkin;
      this.netheriteArmorSkin = nextNSkin;
      this.clickSoundPick = pr.clickSoundPick;
      this.glowPick = pr.glowPick;
      this.talismanStyles = new LinkedHashMap<>(pr.talismanStyles != null ? pr.talismanStyles : Map.of());
      this.sphereStyles = new LinkedHashMap<>(pr.sphereStyles != null ? pr.sphereStyles : Map.of());
      this.clampAll();
      this.saveAsync();
      return packChanged;
   }

   public void deletePreset(int index) {
      if (index < 0 || index >= this.presets.size()) {
         return;
      }
      this.presets.remove(index);
      this.saveAsync();
   }
}
