package dev.nevervisuals.implement.features.modules.cosmetics.figura;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * FiguraManager — bundles & extracts 16 Blockbench avatars into figura/avatars/,
 * loads & renders them natively via BbModelLoader + FiguraAvatarLayer (no external mod required),
 * and also notifies external Figura mod API if installed.
 */
public final class FiguraManager {
   public record AvatarEntry(String id, String name, String author, Path folderPath, boolean hasBbModel) {
   }

   private static final FiguraManager INSTANCE = new FiguraManager();
   private static final File CONFIG_FILE = new File("./NeverVisuals/files/figura.json");
   private static final String PACK_VERSION_FILE = ".nevervisuals_pack_ver";
   private static final int PACK_VERSION = 2;
   public static final String[] BUNDLED_AVATARS = {
      "None", "Aria", "Cotton", "Hazel", "Howl Pendragon", "Kal'tsit",
      "Miku", "Mothi", "Peter Griffin", "Repo V2", "Spider man", "Starhorn",
      "Teto", "Vampire", "Wheelchair", "bacon", "hatsune_miku"
   };

   private final List<AvatarEntry> avatars = new ArrayList<>();
   private final Map<String, Identifier> thumbnailCache = new ConcurrentHashMap<>();
   private final Map<String, Boolean> thumbnailAttempted = new ConcurrentHashMap<>();
   private volatile String equippedAvatarId = "";
   private volatile BbModelAvatar activeBbModel = null;
   private volatile String loadingAvatarId = "";
   private boolean initialized = false;

   private FiguraManager() {
   }

   public static FiguraManager getInstance() {
      return INSTANCE;
   }

   public void init() {
      if (this.initialized) return;
      this.initialized = true;
      this.loadConfig();
      CompletableFuture.runAsync(() -> {
         this.scanAvatars();
         if (this.equippedAvatarId != null && !this.equippedAvatarId.isEmpty() && !"None".equalsIgnoreCase(this.equippedAvatarId)) {
            this.loadNativeAvatarOnRenderThread(this.equippedAvatarId);
         }
      });
   }

   public void onJoin() {
      if (this.equippedAvatarId != null && !this.equippedAvatarId.isEmpty() && !"None".equalsIgnoreCase(this.equippedAvatarId)) {
         Minecraft.getInstance().execute(() -> this.equipAvatar(this.equippedAvatarId));
      }
   }

   public BbModelAvatar getActiveBbModel() {
      return this.activeBbModel;
   }

   public boolean isModLoaded() {
      try {
         return FabricLoader.getInstance().isModLoaded("figura");
      } catch (Throwable ignored) {
         return false;
      }
   }

   public boolean isFiguraApiAvailable() {
      try {
         Class.forName("org.figuramc.figura.avatar.AvatarManager");
         return true;
      } catch (Throwable ignored) {
         return false;
      }
   }

   public Path getAvatarsDirectory() {
      Path gameDir;
      try {
         gameDir = FabricLoader.getInstance().getGameDir();
      } catch (Throwable ignored) {
         gameDir = Paths.get(".");
      }
      Path dir = gameDir.resolve("figura").resolve("avatars");
      try {
         Files.createDirectories(dir);
      } catch (Throwable ignored) {
      }
      return dir;
   }

   public synchronized void extractBundledAvatars() {
      Path targetDir = this.getAvatarsDirectory();
      Path marker = targetDir.resolve(PACK_VERSION_FILE);
      int currentVer = 0;
      if (Files.isRegularFile(marker)) {
         try {
            currentVer = Integer.parseInt(Files.readString(marker, StandardCharsets.UTF_8).trim());
         } catch (Throwable ignored) {
         }
      }
      boolean upgrade = currentVer < PACK_VERSION;

      if (upgrade) {
         deleteRecursive(targetDir.resolve("CustomStarhorn"));
      }

      try (InputStream in = FiguraManager.class.getResourceAsStream("/assets/nevervisuals/avatars.zip")) {
         if (in == null) return;
         try (ZipInputStream zis = new ZipInputStream(in)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
               String name = entry.getName().replace('\\', '/');
               if (name.contains("..")) continue;
               Path out = targetDir.resolve(name).normalize();
               if (!out.startsWith(targetDir)) continue;
               if (entry.isDirectory()) {
                  Files.createDirectories(out);
               } else {
                  Files.createDirectories(out.getParent());
                  String lower = name.toLowerCase(Locale.ROOT);
                  boolean refreshMeta = upgrade && (lower.endsWith("/avatar.png") || lower.endsWith("/avatar.json"));
                  if (refreshMeta || !Files.exists(out)) {
                     Files.copy(zis, out, StandardCopyOption.REPLACE_EXISTING);
                  }
               }
            }
         }
      } catch (Throwable ignored) {
      }

      if (upgrade) {
         this.clearThumbnailCache();
         try {
            Files.writeString(marker, Integer.toString(PACK_VERSION), StandardCharsets.UTF_8);
         } catch (Throwable ignored) {
         }
      }
   }

   private void clearThumbnailCache() {
      if (this.thumbnailCache.isEmpty() && this.thumbnailAttempted.isEmpty()) {
         return;
      }
      List<Identifier> toRelease = new ArrayList<>(this.thumbnailCache.values());
      this.thumbnailCache.clear();
      this.thumbnailAttempted.clear();
      if (!toRelease.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.getTextureManager() != null) {
            Runnable rel = () -> {
               for (Identifier id : toRelease) {
                  try {
                     mc.getTextureManager().release(id);
                  } catch (Throwable ignored) {
                  }
               }
            };
            if (mc.isSameThread()) rel.run();
            else mc.execute(rel);
         }
      }
   }

   private static void deleteRecursive(Path path) {
      if (path == null || !Files.exists(path)) {
         return;
      }
      try (var walk = Files.walk(path)) {
         walk.sorted(Comparator.reverseOrder()).forEach(p -> {
            try {
               Files.deleteIfExists(p);
            } catch (Throwable ignored) {
            }
         });
      } catch (Throwable ignored) {
      }
   }

   private static String cleanLabel(String s) {
      if (s == null) return "";
      return s
         .replaceAll("[§&][0-9a-fA-Fk-oK-OrR]", "")
         .replaceAll(":[a-zA-Z0-9_]+:", "")
         .replaceAll("\\s+", " ")
         .trim();
   }

   public synchronized void scanAvatars() {
      this.extractBundledAvatars();
      Path dir = this.getAvatarsDirectory();
      List<AvatarEntry> list = new ArrayList<>();
      try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
         for (Path p : stream) {
            if (!Files.isDirectory(p)) continue;
            String folderName = p.getFileName().toString();
            String dispName = folderName;
            String author = "NeverVisuals Pack";
            Path meta = p.resolve("avatar.json");
            if (Files.exists(meta)) {
               try {
                  JsonObject obj = JsonParser.parseString(Files.readString(meta, StandardCharsets.UTF_8)).getAsJsonObject();
                  if (obj.has("name")) {
                     String cleaned = cleanLabel(obj.get("name").getAsString());
                     if (!cleaned.isEmpty()) dispName = cleaned;
                  }
                  if (obj.has("authors") && obj.get("authors").isJsonArray()) {
                     List<String> auth = new ArrayList<>();
                     for (JsonElement el : obj.getAsJsonArray("authors")) {
                        String cleaned = cleanLabel(el.getAsString());
                        if (!cleaned.isEmpty()) auth.add(cleaned);
                     }
                     if (!auth.isEmpty()) author = String.join(", ", auth);
                  }
               } catch (Throwable ignored) {
               }
            }
            boolean hasBb = BbModelLoader.findPrimaryBbModel(p) != null;
            list.add(new AvatarEntry(folderName, dispName, author, p, hasBb));
         }
      } catch (Throwable ignored) {
      }
      list.sort(Comparator.comparing(a -> a.name.toLowerCase(Locale.ROOT)));
      this.avatars.clear();
      this.avatars.addAll(list);
   }

   public List<AvatarEntry> getAvatars() {
      if (this.avatars.isEmpty()) {
         this.scanAvatars();
      }
      return Collections.unmodifiableList(this.avatars);
   }

   public Identifier getThumbnail(AvatarEntry entry) {
      if (entry == null) return null;
      Identifier cached = this.thumbnailCache.get(entry.id);
      if (cached != null) return cached;
      if (this.thumbnailAttempted.putIfAbsent(entry.id, Boolean.TRUE) != null) {
         return null;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.getTextureManager() == null) return null;
      Path png = entry.folderPath.resolve("avatar.png");
      if (!Files.isRegularFile(png)) return null;
      try (InputStream is = Files.newInputStream(png)) {
         NativeImage img = NativeImage.read(is);
         String safe = entry.id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
         DynamicTexture dyn = new DynamicTexture(() -> "nevervisuals_figthumb_" + safe, img);
         Identifier id = Identifier.fromNamespaceAndPath("nevervisuals", "figura_thumb/" + safe);
         mc.getTextureManager().register(id, dyn);
         this.thumbnailCache.put(entry.id, id);
         return id;
      } catch (Throwable ignored) {
         return null;
      }
   }

   public String getEquippedAvatarId() {
      return this.equippedAvatarId;
   }

   public boolean equipAvatar(String id) {
      if (id == null || id.isBlank() || "None".equalsIgnoreCase(id)) {
         this.clearAvatar();
         return true;
      }
      if ("CustomStarhorn".equalsIgnoreCase(id)) {
         id = "Starhorn";
      }
      this.init();
      AvatarEntry found = findEntry(id);
      if (found == null) {
         this.scanAvatars();
         found = findEntry(id);
      }
      if (found == null) return false;
      this.equippedAvatarId = found.id;
      this.saveConfig();
      if (this.activeBbModel != null
         && this.activeBbModel.id.equalsIgnoreCase(found.id)
         && this.activeBbModel.totalQuads > 0) {
         return true;
      }
      this.loadNativeAvatarOnRenderThread(found.id);
      if (this.isFiguraApiAvailable()) {
         try {
            Class<?> cls = Class.forName("org.figuramc.figura.avatar.AvatarManager");
            Method m = cls.getMethod("loadLocalAvatar", Path.class);
            m.invoke(null, found.folderPath);
         } catch (Throwable ignored) {
         }
      }
      return true;
   }

   private AvatarEntry findEntry(String id) {
      for (AvatarEntry e : this.getAvatars()) {
         if (e.id.equalsIgnoreCase(id) || e.name.equalsIgnoreCase(id)) {
            return e;
         }
      }
      return null;
   }

   private void loadNativeAvatarOnRenderThread(String id) {
      AvatarEntry found = findEntry(id);
      if (found == null) return;
      this.loadingAvatarId = found.id;
      Minecraft mc = Minecraft.getInstance();
      if (mc == null) return;
      Runnable task = () -> {
         if (!found.id.equalsIgnoreCase(this.loadingAvatarId)) {
            return;
         }
         BbModelAvatar prev = this.activeBbModel;
         BbModelAvatar loaded = BbModelLoader.load(found.id, found.folderPath);
         if (loaded != null && loaded.totalQuads > 0) {
            this.activeBbModel = loaded;
            if (prev != null && prev != loaded) {
               prev.release();
            }
         } else if (loaded != null) {
            loaded.release();
         }
      };
      if (mc.isSameThread()) {
         task.run();
      } else {
         mc.execute(task);
      }
   }

   public void clearAvatar() {
      this.equippedAvatarId = "";
      this.loadingAvatarId = "";
      this.saveConfig();
      BbModelAvatar prev = this.activeBbModel;
      this.activeBbModel = null;
      if (prev != null) {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && !mc.isSameThread()) {
            mc.execute(prev::release);
         } else {
            prev.release();
         }
      }
      if (this.isFiguraApiAvailable()) {
         try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
               UUID uuid = mc.player.getUUID();
               Class<?> cls = Class.forName("org.figuramc.figura.avatar.AvatarManager");
               Method m = cls.getMethod("clearAvatars", UUID.class);
               m.invoke(null, uuid);
            }
         } catch (Throwable ignored) {
         }
      }
   }

   private void saveConfig() {
      try {
         File parent = CONFIG_FILE.getParentFile();
         if (parent != null && !parent.exists()) parent.mkdirs();
         JsonObject o = new JsonObject();
         o.addProperty("equipped", this.equippedAvatarId);
         Files.writeString(CONFIG_FILE.toPath(), o.toString(), StandardCharsets.UTF_8);
      } catch (Throwable ignored) {
      }
   }

   private void loadConfig() {
      if (!CONFIG_FILE.exists()) return;
      try {
         JsonObject o = JsonParser.parseString(Files.readString(CONFIG_FILE.toPath(), StandardCharsets.UTF_8)).getAsJsonObject();
         if (o.has("equipped")) {
            String eq = o.get("equipped").getAsString();
            if ("CustomStarhorn".equalsIgnoreCase(eq)) {
               eq = "Starhorn";
            }
            this.equippedAvatarId = eq;
         }
      } catch (Throwable ignored) {
      }
   }
}
