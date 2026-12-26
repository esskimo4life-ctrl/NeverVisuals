package dev.nevervisuals.implement.features.modules.visuals.stylehub;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.Minecraft;

public final class StyleHubPackManager {
   private static final String PREFIX = "NeverVisuals-stylehub-";
   private static final int PACK_FORMAT = 75;
   private static final AtomicBoolean RELOADING = new AtomicBoolean(false);
   private static volatile String statusText = "";

   public static boolean isReloading() {
      return RELOADING.get();
   }

   public static String getStatusText() {
      return statusText;
   }

   public static void applyPacksAsync() {
      if (!RELOADING.compareAndSet(false, true)) {
         return;
      }
      statusText = "Подготовка пакетов...";
      Minecraft mc = Minecraft.getInstance();
      Path rpDir = mc.getResourcePackDirectory();
      StyleHubState st = StyleHubState.get();
      String dSkin = st.diamondArmorSkin;
      String nSkin = st.netheriteArmorSkin;
      int click = st.clickSoundPick;
      int glow = st.glowPick;

      CompletableFuture.supplyAsync(() -> {
         try {
            Files.createDirectories(rpDir);
            List<String> active = new ArrayList<>();
            if (StyleHubState.isValidArmorSkin(dSkin)) {
               active.add(buildArmorPack(rpDir, "diamond", dSkin));
            }
            if (StyleHubState.isValidArmorSkin(nSkin)) {
               active.add(buildArmorPack(rpDir, "netherite", nSkin));
            }
            if (click >= 0 && click < StyleHubCatalog.CLICK_SOUNDS.length) {
               active.add(buildClickPack(rpDir, click));
            }
            if (glow >= 0 && glow < StyleHubCatalog.GLOW_MODES.length) {
               active.add(buildGlowPack(rpDir, glow));
            }
            return active;
         } catch (Exception e) {
            statusText = "Ошибка: " + e.getMessage();
            RELOADING.set(false);
            return null;
         }
      }).thenAccept(activePacks -> {
         if (activePacks == null) {
            return;
         }
         mc.execute(() -> {
            try {
               statusText = "Применение ресурсов...";
               List<String> list = new ArrayList<>(mc.options.resourcePacks);
               list.removeIf(s -> s.startsWith("file/" + PREFIX));
               for (String name : activePacks) {
                  list.add("file/" + name);
               }
               mc.options.resourcePacks = list;
               mc.options.save();
               mc.getResourcePackRepository().reload();
               mc.getResourcePackRepository().setSelected(list);
               mc.reloadResourcePacks().whenComplete((v, err) -> {
                  statusText = err == null ? "Применено" : "Ошибка перезагрузки";
                  RELOADING.set(false);
               });
            } catch (Exception e) {
               statusText = "Ошибка: " + e.getMessage();
               RELOADING.set(false);
            }
         });
      });
   }

   private static String packMetaJson(String desc) {
      return "{\"pack\":{\"description\":\"" + desc + "\",\"min_format\":[" + PACK_FORMAT + ",0],\"max_format\":[" + PACK_FORMAT + ",0]}}";
   }

   private static String buildArmorPack(Path rpDir, String targetMaterial, String skinSpec) throws IOException {
      int colon = skinSpec.indexOf(':');
      String sourceMat = skinSpec.substring(0, colon);
      int sourceId = Integer.parseInt(skinSpec.substring(colon + 1));
      String name = PREFIX + "armor-" + targetMaterial + "-" + sourceMat + "-" + sourceId;
      Path root = rpDir.resolve(name);
      if (Files.isRegularFile(root.resolve("pack.mcmeta"))) {
         return name;
      }
      Path eq = root.resolve("assets/minecraft/textures/entity/equipment");
      Path p0 = eq.resolve("humanoid/" + targetMaterial + ".png");
      Path p1 = eq.resolve("humanoid_leggings/" + targetMaterial + ".png");
      Files.createDirectories(p0.getParent());
      Files.createDirectories(p1.getParent());
      copyResource("/assets/armorview/textures/" + sourceMat + "_" + sourceId + "_0.png", p0);
      copyResource("/assets/armorview/textures/" + sourceMat + "_" + sourceId + "_1.png", p1);
      Files.writeString(root.resolve("pack.mcmeta"), packMetaJson("NeverVisuals StyleHub Armor"), StandardCharsets.UTF_8);
      return name;
   }

   private static String buildClickPack(Path rpDir, int id) throws IOException {
      String name = PREFIX + "clicks-" + id;
      Path root = rpDir.resolve(name);
      if (Files.isRegularFile(root.resolve("pack.mcmeta"))) {
         return name;
      }
      Path soundsDir = root.resolve("assets/minecraft/sounds/random");
      Files.createDirectories(soundsDir);
      copyResource("/stylehub/clicks/" + id + "/click.ogg", soundsDir.resolve("click.ogg"));
      copyResource("/stylehub/clicks/" + id + "/click_stereo.ogg", soundsDir.resolve("click_stereo.ogg"));
      Files.writeString(root.resolve("pack.mcmeta"), packMetaJson("NeverVisuals StyleHub Clicks"), StandardCharsets.UTF_8);
      return name;
   }

   private static String buildGlowPack(Path rpDir, int id) throws IOException {
      String name = PREFIX + "glow-" + id;
      Path root = rpDir.resolve(name);
      if (Files.isRegularFile(root.resolve("pack.mcmeta"))) {
         return name;
      }
      Path postDir = root.resolve("assets/minecraft/shaders/post");
      Files.createDirectories(postDir);
      copyResource("/stylehub/glows/" + id + ".fsh", postDir.resolve("entity_sobel.fsh"));
      Files.writeString(root.resolve("pack.mcmeta"), packMetaJson("NeverVisuals StyleHub Glow"), StandardCharsets.UTF_8);
      return name;
   }

   private static void copyResource(String resourcePath, Path target) throws IOException {
      try (InputStream is = StyleHubPackManager.class.getResourceAsStream(resourcePath)) {
         if (is == null) {
            throw new IOException("Missing resource " + resourcePath);
         }
         Files.copy(is, target, StandardCopyOption.REPLACE_EXISTING);
      }
   }

   private StyleHubPackManager() {
   }
}
