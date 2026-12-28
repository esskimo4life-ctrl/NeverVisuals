package dev.nevervisuals.implement.features.modules.cosmetics.emotion;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.resources.Identifier;

public final class EmoteRegistry {
   public record EmoteEntry(String id, String name, Identifier icon, boolean custom) {
   }

   private static final List<EmoteEntry> EMOTES = new ArrayList<>();
   private static boolean loaded = false;

   private EmoteRegistry() {
   }

   public static List<EmoteEntry> getAll() {
      if (!loaded) {
         reload();
      }
      return Collections.unmodifiableList(EMOTES);
   }

   public static void reload() {
      loaded = true;
      EMOTES.clear();
      try (InputStream is = EmoteRegistry.class.getResourceAsStream("/assets/nevervisuals/emotes_list.json")) {
         if (is != null) {
            try (InputStreamReader r = new InputStreamReader(is, StandardCharsets.UTF_8)) {
               JsonArray arr = JsonParser.parseReader(r).getAsJsonArray();
               for (JsonElement el : arr) {
                  JsonObject obj = el.getAsJsonObject();
                  String id = obj.get("Id").getAsString();
                  String name = obj.has("Name") ? obj.get("Name").getAsString().replaceAll("§[0-9a-fk-or]", "") : id;
                  Identifier icon = Identifier.fromNamespaceAndPath("nevervisuals", "textures/emotes/" + id + ".png");
                  EMOTES.add(new EmoteEntry(id, name, icon, false));
               }
            }
         }
      } catch (Throwable ignored) {
      }
      // Scan custom user emotes
      File dir = new File("./NeverVisuals/emotes");
      if (dir.isDirectory()) {
         File[] files = dir.listFiles((d, n) -> n.endsWith(".json"));
         if (files != null) {
            for (File f : files) {
               String id = f.getName().substring(0, f.getName().length() - 5);
               EMOTES.add(0, new EmoteEntry(id, "★ " + id, null, true));
            }
         }
      }
   }
}
