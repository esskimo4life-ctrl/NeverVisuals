package dev.nevervisuals.implement.features.modules.cosmetics.emotion;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/**
 * Local-only Emotion playback manager (no external Lexora server calls).
 */
public final class EmotionManager {
   private static final File WHEEL_FILE = new File("./NeverVisuals/files/emotes_wheel.json");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final List<String> WHEEL_SLOTS = new ArrayList<>();

   private static LexoraAnimation activeAnim = null;
   private static long startTimeMs = 0L;
   private static CameraType savedCamera = null;
   private static boolean wheelLoaded = false;

   private EmotionManager() {
   }

   public static void play(String id, boolean switchThirdPerson) {
      LexoraAnimation anim = AnimationLoader.get(id);
      if (anim == null) {
         return;
      }
      activeAnim = anim;
      startTimeMs = System.currentTimeMillis();
      Minecraft mc = Minecraft.getInstance();
      if (switchThirdPerson && mc.options != null && mc.options.getCameraType() == CameraType.FIRST_PERSON) {
         savedCamera = CameraType.FIRST_PERSON;
         mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
      }
   }

   public static void stop() {
      activeAnim = null;
      Minecraft mc = Minecraft.getInstance();
      if (savedCamera != null && mc.options != null) {
         mc.options.setCameraType(savedCamera);
         savedCamera = null;
      }
   }

   public static boolean isPlaying() {
      return activeAnim != null;
   }

   public static LexoraAnimation getActive() {
      return activeAnim;
   }

   public static float getCurrentTick() {
      if (activeAnim == null) {
         return 0.0F;
      }
      float ticks = (System.currentTimeMillis() - startTimeMs) / 50.0F;
      float len = Math.max(1.0F, activeAnim.endTick - activeAnim.beginTick);
      if (ticks >= len) {
         if (activeAnim.loop) {
            return activeAnim.beginTick + (ticks % len);
         }
         stop();
         return 0.0F;
      }
      return activeAnim.beginTick + ticks;
   }

   public static List<String> getWheelSlots() {
      if (!wheelLoaded) {
         loadWheel();
      }
      return WHEEL_SLOTS;
   }

   public static void setWheelSlot(int index, String id) {
      if (!wheelLoaded) loadWheel();
      while (WHEEL_SLOTS.size() <= index) {
         WHEEL_SLOTS.add("");
      }
      WHEEL_SLOTS.set(index, id == null ? "" : id);
      saveWheel();
   }

   private static void loadWheel() {
      wheelLoaded = true;
      WHEEL_SLOTS.clear();
      if (WHEEL_FILE.exists()) {
         try {
            JsonArray arr = JsonParser.parseString(Files.readString(WHEEL_FILE.toPath(), StandardCharsets.UTF_8)).getAsJsonArray();
            for (JsonElement el : arr) {
               WHEEL_SLOTS.add(el.getAsString());
            }
         } catch (Throwable ignored) {
         }
      }
      String[] defaults = {"wave_your_hand", "clap", "dab", "dance", "backflip", "hello", "facepalm", "think"};
      for (int i = 0; i < 8; i++) {
         if (i >= WHEEL_SLOTS.size()) {
            WHEEL_SLOTS.add(defaults[i]);
         }
      }
   }

   private static void saveWheel() {
      try {
         File parent = WHEEL_FILE.getParentFile();
         if (parent != null && !parent.exists()) parent.mkdirs();
         Files.writeString(WHEEL_FILE.toPath(), GSON.toJson(WHEEL_SLOTS), StandardCharsets.UTF_8);
      } catch (Throwable ignored) {
      }
   }
}
