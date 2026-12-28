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
 * Local Emotion playback manager with smooth fade-in / fade-out blending & camera restore.
 */
public final class EmotionManager {
   private static final File WHEEL_FILE = new File("./NeverVisuals/files/emotes_wheel.json");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final List<String> WHEEL_SLOTS = new ArrayList<>();
   private static final float FADE_IN_SEC = 0.18F;
   private static final float FADE_OUT_SEC = 0.22F;

   private static EmoteAnimation activeAnim = null;
   private static long startTimeMs = 0L;
   private static CameraType savedCamera = null;
   private static boolean wheelLoaded = false;

   private EmotionManager() {
   }

   public static void play(String id, boolean switchThirdPerson) {
      EmoteAnimation anim = AnimationLoader.get(id);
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

   public static EmoteAnimation getActive() {
      return activeAnim;
   }

   public static long getElapsedMs() {
      return activeAnim == null ? 0L : Math.max(0L, System.currentTimeMillis() - startTimeMs);
   }

   public static float getCurrentSeconds() {
      if (activeAnim == null) {
         return 0.0F;
      }
      float sec = (System.currentTimeMillis() - startTimeMs) / 1000.0F;
      if (!activeAnim.isLoop && activeAnim.length > 0.0F && sec >= activeAnim.length) {
         stop();
         return 0.0F;
      }
      return sec;
   }

   public static float getCurrentWeight(float elapsedSec) {
      EmoteAnimation anim = activeAnim;
      if (anim == null) return 0.0F;
      float w = Math.min(1.0F, elapsedSec / FADE_IN_SEC);
      if (!anim.isLoop && anim.length > FADE_OUT_SEC) {
         float left = anim.length - elapsedSec;
         if (left < FADE_OUT_SEC) {
            w = Math.min(w, Math.max(0.0F, left / FADE_OUT_SEC));
         }
      }
      // Smoothstep easing for natural blend
      return w * w * (3.0F - 2.0F * w);
   }

   public static List<String> getWheelSlots() {
      if (!wheelLoaded) {
         loadWheel();
      }
      return WHEEL_SLOTS;
   }

   public static void setWheelSlot(int index, String id) {
      if (!wheelLoaded) loadWheel();
      if (index < 0 || index >= 8) return;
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
