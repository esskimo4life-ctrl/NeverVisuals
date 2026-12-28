package dev.nevervisuals.implement.features.modules.cosmetics.figura;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * Ported LexoraVisuals FiguraManager (bundles & extracts 17 avatars into figura/avatars/).
 * Uses reflection against external Figura mod API when installed.
 */
public final class FiguraManager {
   public record AvatarEntry(String id, String name, String author, Path folderPath) {
   }

   private static final FiguraManager INSTANCE = new FiguraManager();
   private static final File CONFIG_FILE = new File("./NeverVisuals/files/figura.json");
   public static final String[] BUNDLED_AVATARS = {
      "None", "Aria", "Cotton", "CustomStarhorn", "Hazel", "Howl Pendragon", "Kal'tsit",
      "Miku", "Mothi", "Peter Griffin", "Repo V2", "Spider man", "Starhorn",
      "Teto", "Vampire", "Wheelchair", "bacon", "hatsune_miku"
   };

   private final List<AvatarEntry> avatars = new ArrayList<>();
   private String equippedAvatarId = "";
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
      CompletableFuture.runAsync(this::scanAvatars);
   }

   public void onJoin() {
      if (this.equippedAvatarId != null && !this.equippedAvatarId.isEmpty() && this.isFiguraApiAvailable()) {
         Minecraft.getInstance().execute(() -> this.equipAvatar(this.equippedAvatarId));
      }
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
                  if (!Files.exists(out)) {
                     Files.copy(zis, out, StandardCopyOption.REPLACE_EXISTING);
                  }
               }
            }
         }
      } catch (Throwable ignored) {
      }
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
            String author = "Lexora Pack";
            Path meta = p.resolve("avatar.json");
            if (Files.exists(meta)) {
               try {
                  JsonObject obj = JsonParser.parseString(Files.readString(meta, StandardCharsets.UTF_8)).getAsJsonObject();
                  if (obj.has("name")) dispName = obj.get("name").getAsString();
                  if (obj.has("authors") && obj.get("authors").isJsonArray()) {
                     List<String> auth = new ArrayList<>();
                     for (JsonElement el : obj.getAsJsonArray("authors")) auth.add(el.getAsString());
                     if (!auth.isEmpty()) author = String.join(", ", auth);
                  }
               } catch (Throwable ignored) {
               }
            }
            list.add(new AvatarEntry(folderName, dispName, author, p));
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

   public String getEquippedAvatarId() {
      return this.equippedAvatarId;
   }

   public boolean equipAvatar(String id) {
      if (id == null || id.isBlank() || "None".equalsIgnoreCase(id)) {
         this.clearAvatar();
         return true;
      }
      this.init();
      AvatarEntry found = null;
      for (AvatarEntry e : this.getAvatars()) {
         if (e.id.equalsIgnoreCase(id) || e.name.equalsIgnoreCase(id)) {
            found = e;
            break;
         }
      }
      if (found == null) return false;
      this.equippedAvatarId = found.id;
      this.saveConfig();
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

   public void clearAvatar() {
      this.equippedAvatarId = "";
      this.saveConfig();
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
         if (o.has("equipped")) this.equippedAvatarId = o.get("equipped").getAsString();
      } catch (Throwable ignored) {
      }
   }
}
