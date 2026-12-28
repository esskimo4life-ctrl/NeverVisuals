package dev.nevervisuals.implement.features.modules.cosmetics.emotion;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class AnimationLoader {
   private static final Map<String, LexoraAnimation> CACHE = new ConcurrentHashMap<>();
   private static final String[] BONES = {"head", "torso", "body", "leftArm", "rightArm", "leftLeg", "rightLeg"};

   private AnimationLoader() {
   }

   public static LexoraAnimation get(String id) {
      if (id == null || id.isBlank()) {
         return null;
      }
      return CACHE.computeIfAbsent(id, AnimationLoader::load);
   }

   public static void invalidate(String id) {
      CACHE.remove(id);
   }

   private static LexoraAnimation load(String id) {
      // Check custom user emotes first
      File custom = new File("./NeverVisuals/emotes/" + id + ".json");
      if (custom.exists()) {
         try {
            return parse(id, Files.readString(custom.toPath(), StandardCharsets.UTF_8));
         } catch (Throwable ignored) {
         }
      }
      // Bundled resource
      try (InputStream is = AnimationLoader.class.getResourceAsStream("/assets/nevervisuals/animations/" + id + ".json")) {
         if (is == null) {
            return null;
         }
         try (InputStreamReader r = new InputStreamReader(is, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
            return parseObject(id, root);
         }
      } catch (Throwable ignored) {
         return null;
      }
   }

   public static LexoraAnimation parse(String id, String json) {
      return parseObject(id, JsonParser.parseString(json).getAsJsonObject());
   }

   private static LexoraAnimation parseObject(String id, JsonObject root) {
      JsonObject emote = root.has("emote") ? root.getAsJsonObject("emote") : root;
      boolean loop = emote.has("isLoop") && Boolean.parseBoolean(emote.get("isLoop").getAsString());
      int begin = emote.has("beginTick") ? emote.get("beginTick").getAsInt() : 0;
      int end = emote.has("endTick") ? emote.get("endTick").getAsInt() : 40;
      int ret = emote.has("returnTick") ? emote.get("returnTick").getAsInt() : 0;
      boolean deg = emote.has("degrees") && emote.get("degrees").getAsBoolean();
      LexoraAnimation anim = new LexoraAnimation(id, loop, begin, end, ret, deg);

      if (emote.has("moves") && emote.get("moves").isJsonArray()) {
         JsonArray moves = emote.getAsJsonArray("moves");
         for (JsonElement el : moves) {
            if (!el.isJsonObject()) continue;
            JsonObject mv = el.getAsJsonObject();
            int tick = mv.has("tick") ? mv.get("tick").getAsInt() : 0;
            for (String b : BONES) {
               if (!mv.has(b) || !mv.get(b).isJsonObject()) continue;
               JsonObject bo = mv.getAsJsonObject(b);
               String normBone = "torso".equals(b) ? "body" : b;
               boolean hasRot = bo.has("pitch") || bo.has("yaw") || bo.has("roll");
               boolean hasPos = bo.has("x") || bo.has("y") || bo.has("z");
               float pitch = bo.has("pitch") ? bo.get("pitch").getAsFloat() : 0.0F;
               float yaw = bo.has("yaw") ? bo.get("yaw").getAsFloat() : 0.0F;
               float roll = bo.has("roll") ? bo.get("roll").getAsFloat() : 0.0F;
               float x = bo.has("x") ? bo.get("x").getAsFloat() : 0.0F;
               float y = bo.has("y") ? bo.get("y").getAsFloat() : 0.0F;
               float z = bo.has("z") ? bo.get("z").getAsFloat() : 0.0F;
               anim.addMove(new LexoraAnimation.Move(tick, normBone, pitch, yaw, roll, x, y, z, hasRot, hasPos));
            }
         }
      }
      for (List<LexoraAnimation.Move> list : anim.boneTracks.values()) {
         list.sort(Comparator.comparingInt(LexoraAnimation.Move::tick));
      }
      return anim;
   }
}
