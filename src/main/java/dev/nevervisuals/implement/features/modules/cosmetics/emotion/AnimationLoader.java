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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads both Emotecraft JSON (sparse per-channel timelines) and Bedrock JSON animation formats.
 */
public final class AnimationLoader {
   private static final Map<String, EmoteAnimation> CACHE = new ConcurrentHashMap<>();

   private AnimationLoader() {
   }

   public static EmoteAnimation get(String id) {
      if (id == null || id.isBlank() || "none".equalsIgnoreCase(id)) {
         return null;
      }
      return CACHE.computeIfAbsent(id, AnimationLoader::load);
   }

   public static void invalidate(String id) {
      if (id != null) {
         CACHE.remove(id);
      }
   }

   private static EmoteAnimation load(String id) {
      String fileName = switch (id) {
         case "wave", "friendly_wave" -> "friendly_wave.json";
         case "bow", "respectful_bow" -> "respectful_bow.json";
         default -> id.endsWith(".json") ? id : id + ".json";
      };

      // Check custom user emotes first
      File custom = new File("./NeverVisuals/emotes/" + fileName);
      if (custom.exists()) {
         try {
            return parseObject(id, JsonParser.parseString(Files.readString(custom.toPath(), StandardCharsets.UTF_8)).getAsJsonObject());
         } catch (Throwable ignored) {
         }
      }

      // Bundled resource
      try (InputStream is = AnimationLoader.class.getResourceAsStream("/assets/nevervisuals/animations/" + fileName)) {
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

   public static EmoteAnimation parse(String id, String json) {
      return parseObject(id, JsonParser.parseString(json).getAsJsonObject());
   }

   private static EmoteAnimation parseObject(String id, JsonObject root) {
      if (root.has("animations") && root.get("animations").isJsonObject()) {
         return parseBedrock(id, root);
      }
      if (root.has("emote") && root.get("emote").isJsonObject()) {
         return parseEmotecraft(id, root);
      }
      return null;
   }

   private static EmoteAnimation parseBedrock(String id, JsonObject root) {
      JsonObject animationsNode = root.getAsJsonObject("animations");
      if (animationsNode == null || animationsNode.entrySet().isEmpty()) {
         return null;
      }
      String animKey = animationsNode.keySet().iterator().next();
      JsonObject animData = animationsNode.getAsJsonObject(animKey);
      EmoteAnimation anim = new EmoteAnimation(id);
      anim.isEmotecraft = false;
      anim.length = animData.has("animation_length") ? animData.get("animation_length").getAsFloat() : 2.0F;
      if (animData.has("loop")) {
         JsonElement le = animData.get("loop");
         if (le.isJsonPrimitive()) {
            anim.isLoop = le.getAsJsonPrimitive().isBoolean()
               ? le.getAsBoolean()
               : "true".equalsIgnoreCase(le.getAsString());
         }
      }
      String low = id.toLowerCase(Locale.ROOT);
      anim.isMovement = low.equals("run") || low.startsWith("gait");
      anim.isDance = low.contains("dance");
      if (anim.isMovement || anim.isDance) {
         anim.isLoop = true;
      }
      if (animData.has("bones") && animData.get("bones").isJsonObject()) {
         JsonObject bonesNode = animData.getAsJsonObject("bones");
         for (String boneName : bonesNode.keySet()) {
            JsonObject boneData = bonesNode.getAsJsonObject(boneName);
            EmoteAnimation.BoneAnimation ba = new EmoteAnimation.BoneAnimation();
            ba.rotationKeyframes = parseBedrockChannel(boneData, "rotation", false, boneName);
            ba.positionKeyframes = parseBedrockChannel(boneData, "position", true, boneName);
            if (!ba.rotationKeyframes.isEmpty() || !ba.positionKeyframes.isEmpty()) {
               anim.bones.put(boneName, ba);
            }
         }
      }
      return anim;
   }

   private static List<EmoteAnimation.Keyframe> parseBedrockChannel(JsonObject boneData, String channelName, boolean isPos, String boneName) {
      TreeMap<Float, EmoteAnimation.Keyframe> sorted = new TreeMap<>();
      if (boneData.has(channelName) && boneData.get(channelName).isJsonObject()) {
         JsonObject ch = boneData.getAsJsonObject(channelName);
         for (String timeStr : ch.keySet()) {
            float time;
            try {
               time = Float.parseFloat(timeStr);
            } catch (NumberFormatException ignored) {
               continue;
            }
            JsonArray vec = getVectorArray(ch.get(timeStr));
            if (vec == null || vec.size() < 3) continue;
            float x = vec.get(0).getAsFloat();
            float y = vec.get(1).getAsFloat();
            float z = vec.get(2).getAsFloat();
            if (isPos) {
               sorted.put(time, new EmoteAnimation.Keyframe(time, -x, -y, z, "LINEAR"));
            } else {
               boolean isLeg = boneName.equalsIgnoreCase("right_leg") || boneName.equalsIgnoreCase("left_leg");
               // Bedrock legs are unparented in EmoteAnimation: keep original roll sign so counter-tilt stays upright
               sorted.put(time, isLeg
                  ? new EmoteAnimation.Keyframe(time, x, -y, z, "LINEAR")
                  : new EmoteAnimation.Keyframe(time, x, y, z, "LINEAR"));
            }
         }
      }
      return new ArrayList<>(sorted.values());
   }

   private static JsonArray getVectorArray(JsonElement el) {
      if (el.isJsonObject() && el.getAsJsonObject().has("vector")) {
         return el.getAsJsonObject().getAsJsonArray("vector");
      }
      return el.isJsonArray() ? el.getAsJsonArray() : null;
   }

   private static EmoteAnimation parseEmotecraft(String id, JsonObject root) {
      JsonObject emoteObj = root.getAsJsonObject("emote");
      boolean isDegrees = emoteObj.has("degrees") && emoteObj.get("degrees").isJsonPrimitive()
         && (emoteObj.get("degrees").getAsBoolean() || "true".equalsIgnoreCase(emoteObj.get("degrees").getAsString()));

      String low = id.toLowerCase(Locale.ROOT);
      String fallbackName = "";
      if (root.has("name") && root.get("name").isJsonObject() && root.getAsJsonObject("name").has("fallback")) {
         fallbackName = root.getAsJsonObject("name").get("fallback").getAsString().toLowerCase(Locale.ROOT);
      }

      boolean isMovement = low.equals("run") || low.equals("crawl") || low.equals("sneak_around") || low.equals("swim")
         || low.startsWith("gait") || fallbackName.contains("передвижение") || fallbackName.contains("движение");
      boolean isDance = low.contains("dance") || low.equals("forge") || low.equals("twerk") || low.equals("tverk")
         || low.equals("floss") || low.equals("hype") || low.equals("tumbler") || low.contains("electro");

      boolean isLoop = isMovement || isDance
         || (emoteObj.has("isLoop") && emoteObj.get("isLoop").isJsonPrimitive()
         && ("true".equalsIgnoreCase(emoteObj.get("isLoop").getAsString())
            || "returnToTick".equalsIgnoreCase(emoteObj.get("isLoop").getAsString())));

      float returnTime = emoteObj.has("returnTick") ? emoteObj.get("returnTick").getAsFloat() * 0.05F : 0.0F;

      float maxMoveTick = 0.0F;
      if (emoteObj.has("moves") && emoteObj.get("moves").isJsonArray()) {
         for (JsonElement me : emoteObj.getAsJsonArray("moves")) {
            if (me.isJsonObject() && me.getAsJsonObject().has("tick")) {
               maxMoveTick = Math.max(maxMoveTick, me.getAsJsonObject().get("tick").getAsFloat());
            }
         }
      }
      float declaredTick = emoteObj.has("stopTick")
         ? emoteObj.get("stopTick").getAsFloat()
         : (emoteObj.has("endTick") ? emoteObj.get("endTick").getAsFloat() : 0.0F);
      float finalTicks = Math.max(declaredTick, maxMoveTick);
      if (finalTicks <= 0.0F) finalTicks = 40.0F;
      float lengthSec = finalTicks * 0.05F;

      EmoteAnimation anim = new EmoteAnimation(id);
      anim.isEmotecraft = true;
      anim.length = lengthSec;
      anim.isLoop = isLoop;
      anim.isMovement = isMovement;
      anim.isDance = isDance;
      anim.returnTime = returnTime;

      Map<String, BoneTimeline> timelines = new HashMap<>();
      boolean limbUsesPixelCoords = false;
      boolean isV3PixelTorso = false;
      if (emoteObj.has("moves") && emoteObj.get("moves").isJsonArray()) {
         // Pass 1: Distinguish limb pixel coords vs Emotecraft v3 separate pixel-space torso (e.g. twerk, club_penguin_dance)
         for (JsonElement me : emoteObj.getAsJsonArray("moves")) {
            if (!me.isJsonObject()) continue;
            JsonObject move = me.getAsJsonObject();
            boolean hasBody = move.has("body") && move.get("body").isJsonObject();
            boolean hasTorso = move.has("torso") && move.get("torso").isJsonObject();
            float headY = 0.0F;
            boolean hasHeadY = false;
            if (move.has("head") && move.get("head").isJsonObject() && move.getAsJsonObject("head").has("y")) {
               headY = move.getAsJsonObject("head").get("y").getAsFloat();
               hasHeadY = true;
            }
            for (String key : move.keySet()) {
               if (key.equals("tick") || key.equals("easing") || key.equals("turn")) continue;
               JsonElement be = move.get(key);
               if (!be.isJsonObject()) continue;
               JsonObject bo = be.getAsJsonObject();
               if (key.equals("rightArm") || key.equals("leftArm") || key.equals("rightLeg") || key.equals("leftLeg")) {
                  if (bo.has("y") && Math.abs(bo.get("y").getAsFloat()) > 3.5F) limbUsesPixelCoords = true;
                  if (bo.has("x") && Math.abs(bo.get("x").getAsFloat()) > 3.5F) limbUsesPixelCoords = true;
               } else if (key.equals("torso")) {
                  float tx = bo.has("x") ? bo.get("x").getAsFloat() : 0.0F;
                  float ty = bo.has("y") ? bo.get("y").getAsFloat() : 0.0F;
                  float tz = bo.has("z") ? bo.get("z").getAsFloat() : 0.0F;
                  if (hasBody || Math.abs(tx) > 2.5F || Math.abs(ty) > 2.5F || Math.abs(tz) > 2.5F
                     || (hasHeadY && Math.abs(ty) > 0.5F && Math.abs(ty - headY) < 0.05F)) {
                     isV3PixelTorso = true;
                  }
               }
            }
         }
         anim.usesPixelCoords = limbUsesPixelCoords;
         anim.v3SeparateTorso = isV3PixelTorso;

         // Pass 2: Parse all bones with exact S = diag(-1, -1, +1) root transform for Emotecraft v2!
         // S * Rx(p) * S = Rx(-p), S * Ry(y) * S = Ry(-y), S * Rz(r) * S = Rz(+r)
         // S * [x, y, z]^T = [-x, -y, +z]^T
         for (JsonElement me : emoteObj.getAsJsonArray("moves")) {
            if (!me.isJsonObject()) continue;
            JsonObject move = me.getAsJsonObject();
            if (!move.has("tick")) continue;
            float time = move.get("tick").getAsFloat() * 0.05F;
            String easing = move.has("easing") ? move.get("easing").getAsString() : "LINEAR";

            float rootPitch = 0.0F, rootYaw = 0.0F, rootRoll = 0.0F;
            float rootX = 0.0F, rootY = 0.0F, rootZ = 0.0F;
            boolean hasRootBody = move.has("body") && move.get("body").isJsonObject();
            boolean hasTorso = move.has("torso") && move.get("torso").isJsonObject();
            if (hasRootBody) {
               JsonObject bObj = move.getAsJsonObject("body");
               if (bObj.has("pitch")) {
                  rootPitch = bObj.get("pitch").getAsFloat();
                  if (!isDegrees) rootPitch = (float)Math.toDegrees(rootPitch);
               }
               if (bObj.has("yaw")) {
                  rootYaw = bObj.get("yaw").getAsFloat();
                  if (!isDegrees) rootYaw = (float)Math.toDegrees(rootYaw);
               }
               if (bObj.has("roll")) {
                  rootRoll = bObj.get("roll").getAsFloat();
                  if (!isDegrees) rootRoll = (float)Math.toDegrees(rootRoll);
               }
               if (bObj.has("x")) {
                  float raw = bObj.get("x").getAsFloat();
                  rootX = isV3PixelTorso ? raw : raw * 16.0F;
               }
               if (bObj.has("y")) {
                  float raw = bObj.get("y").getAsFloat();
                  rootY = isV3PixelTorso ? raw : raw * 16.0F;
               }
               if (bObj.has("z")) {
                  float raw = bObj.get("z").getAsFloat();
                  rootZ = isV3PixelTorso ? raw : raw * 16.0F;
               }
               // Commit root body directly if no v2 torso override
               if (!hasTorso || isV3PixelTorso) {
                  BoneTimeline btl = timelines.computeIfAbsent("body", k -> new BoneTimeline());
                  if (bObj.has("pitch")) btl.pitch.put(time, new ChannelEntry(-rootPitch, easing));
                  if (bObj.has("yaw")) btl.yaw.put(time, new ChannelEntry(-rootYaw, easing));
                  if (bObj.has("roll")) btl.roll.put(time, new ChannelEntry(rootRoll, easing));
                  if (bObj.has("x")) btl.x.put(time, new ChannelEntry(clampPos(-rootX), easing));
                  if (bObj.has("y")) btl.y.put(time, new ChannelEntry(clampPos(-rootY), easing));
                  if (bObj.has("z")) btl.z.put(time, new ChannelEntry(clampPos(rootZ), easing));
               }
            }

            for (String key : move.keySet()) {
               if (key.equals("tick") || key.equals("easing") || key.equals("turn") || key.equals("body")) {
                  continue;
               }
               JsonElement be = move.get(key);
               if (!be.isJsonObject()) continue;
               // In v3 pixel-torso format, keep "torso" as its own unparented chest bone
               if (isV3PixelTorso && key.equals("torso")) {
                  JsonObject bo = be.getAsJsonObject();
                  BoneTimeline tl = timelines.computeIfAbsent("torso_v3", k -> new BoneTimeline());
                  if (bo.has("pitch")) {
                     float val = bo.get("pitch").getAsFloat();
                     if (!isDegrees) val = (float)Math.toDegrees(val);
                     tl.pitch.put(time, new ChannelEntry(val, easing));
                  }
                  if (bo.has("yaw")) {
                     float val = bo.get("yaw").getAsFloat();
                     if (!isDegrees) val = (float)Math.toDegrees(val);
                     tl.yaw.put(time, new ChannelEntry(val, easing));
                  }
                  if (bo.has("roll")) {
                     float val = bo.get("roll").getAsFloat();
                     if (!isDegrees) val = (float)Math.toDegrees(val);
                     tl.roll.put(time, new ChannelEntry(val, easing));
                  }
                  if (bo.has("x")) tl.x.put(time, new ChannelEntry(clampPos(bo.get("x").getAsFloat()), easing));
                  if (bo.has("y")) tl.y.put(time, new ChannelEntry(clampPos(bo.get("y").getAsFloat()), easing));
                  if (bo.has("z")) tl.z.put(time, new ChannelEntry(clampPos(bo.get("z").getAsFloat()), easing));
                  continue;
               }
               String targetBone = mapBoneName(key);
               if (targetBone == null) continue;
               JsonObject bo = be.getAsJsonObject();
               BoneTimeline tl = timelines.computeIfAbsent(targetBone, k -> new BoneTimeline());
               boolean isBody = targetBone.equals("body");

               if (bo.has("pitch")) {
                  float val = bo.get("pitch").getAsFloat();
                  if (!isDegrees) val = (float)Math.toDegrees(val);
                  if (isBody) val = -(val + rootPitch);
                  tl.pitch.put(time, new ChannelEntry(val, easing));
               } else if (isBody && hasRootBody && rootPitch != 0.0F) {
                  tl.pitch.put(time, new ChannelEntry(-rootPitch, easing));
               }
               if (bo.has("yaw")) {
                  float val = bo.get("yaw").getAsFloat();
                  if (!isDegrees) val = (float)Math.toDegrees(val);
                  if (isBody) val = -(val + rootYaw);
                  tl.yaw.put(time, new ChannelEntry(val, easing));
               } else if (isBody && hasRootBody && rootYaw != 0.0F) {
                  tl.yaw.put(time, new ChannelEntry(-rootYaw, easing));
               }
               if (bo.has("roll")) {
                  float val = bo.get("roll").getAsFloat();
                  if (!isDegrees) val = (float)Math.toDegrees(val);
                  if (isBody) val += rootRoll;
                  tl.roll.put(time, new ChannelEntry(val, easing));
               } else if (isBody && hasRootBody && rootRoll != 0.0F) {
                  tl.roll.put(time, new ChannelEntry(rootRoll, easing));
               }
               if (bo.has("bend")) {
                  float val = bo.get("bend").getAsFloat();
                  if (isDegrees) val = (float)Math.toRadians(val);
                  tl.bend.put(time, new ChannelEntry(val, easing));
               }

               float defX = defaultX(targetBone);
               float defY = defaultY(targetBone);
               float defZ = defaultZ(targetBone);

               if (bo.has("x")) {
                  float val = bo.get("x").getAsFloat();
                  if (isBody) {
                     // Emotecraft v2 torso translation is ALWAYS in blocks (*16) and reflected along X
                     val = -(val * 16.0F + rootX);
                  } else {
                     val = limbUsesPixelCoords ? (val - defX) : val * 16.0F;
                  }
                  tl.x.put(time, new ChannelEntry(clampPos(val), easing));
               } else if (isBody && hasRootBody && rootX != 0.0F) {
                  tl.x.put(time, new ChannelEntry(clampPos(-rootX), easing));
               }
               if (bo.has("y")) {
                  float val = bo.get("y").getAsFloat();
                  if (isBody) {
                     // Emotecraft v2 torso translation is ALWAYS in blocks (*16) and reflected along Y
                     val = -(val * 16.0F + rootY);
                  } else {
                     val = limbUsesPixelCoords ? (val - defY) : -(val * 16.0F);
                  }
                  tl.y.put(time, new ChannelEntry(clampPos(val), easing));
               } else if (isBody && hasRootBody && rootY != 0.0F) {
                  tl.y.put(time, new ChannelEntry(clampPos(-rootY), easing));
               }
               if (bo.has("z")) {
                  float val = bo.get("z").getAsFloat();
                  if (isBody) {
                     // Emotecraft v2 torso translation is ALWAYS in blocks (*16)
                     val = (val * 16.0F) + rootZ;
                  } else {
                     val = limbUsesPixelCoords ? (val - defZ) : val * 16.0F;
                  }
                  tl.z.put(time, new ChannelEntry(clampPos(val), easing));
               } else if (isBody && hasRootBody && rootZ != 0.0F) {
                  tl.z.put(time, new ChannelEntry(clampPos(rootZ), easing));
               }
            }
         }
      }

      for (Map.Entry<String, BoneTimeline> e : timelines.entrySet()) {
         String boneName = e.getKey();
         BoneTimeline tl = e.getValue();
         Set<Float> times = new TreeSet<>();
         times.add(0.0F);
         times.add(lengthSec);
         times.addAll(tl.pitch.keySet());
         times.addAll(tl.yaw.keySet());
         times.addAll(tl.roll.keySet());
         times.addAll(tl.bend.keySet());
         times.addAll(tl.x.keySet());
         times.addAll(tl.y.keySet());
         times.addAll(tl.z.keySet());

         EmoteAnimation.BoneAnimation ba = new EmoteAnimation.BoneAnimation();
         for (float t : times) {
            ChannelEntry p = sample(tl.pitch, t, 0.0F, true);
            ChannelEntry yw = sample(tl.yaw, t, 0.0F, true);
            ChannelEntry r = sample(tl.roll, t, 0.0F, true);
            ChannelEntry b = sample(tl.bend, t, 0.0F, false);
            ChannelEntry px = sample(tl.x, t, 0.0F, false);
            ChannelEntry py = sample(tl.y, t, 0.0F, false);
            ChannelEntry pz = sample(tl.z, t, 0.0F, false);
            ba.rotXKeyframes.add(new EmoteAnimation.ScalarKeyframe(t, p.val, p.easing));
            ba.rotYKeyframes.add(new EmoteAnimation.ScalarKeyframe(t, yw.val, yw.easing));
            ba.rotZKeyframes.add(new EmoteAnimation.ScalarKeyframe(t, r.val, r.easing));
            ba.posXKeyframes.add(new EmoteAnimation.ScalarKeyframe(t, px.val, px.easing));
            ba.posYKeyframes.add(new EmoteAnimation.ScalarKeyframe(t, py.val, py.easing));
            ba.posZKeyframes.add(new EmoteAnimation.ScalarKeyframe(t, pz.val, pz.easing));
            ba.rotationKeyframes.add(new EmoteAnimation.Keyframe(t, p.val, yw.val, r.val, p.easing));
            ba.bendKeyframes.add(new EmoteAnimation.Keyframe(t, b.val, 0.0F, 0.0F, b.easing));
            ba.positionKeyframes.add(new EmoteAnimation.Keyframe(t, px.val, py.val, pz.val, px.easing));
         }
         anim.bones.put(boneName, ba);
      }

      return anim;
   }

   private static float clampPos(float v) {
      if (!Float.isFinite(v)) return 0.0F;
      return Math.max(-36.0F, Math.min(36.0F, v));
   }

   private static ChannelEntry sample(TreeMap<Float, ChannelEntry> ch, float t, float def, boolean angle) {
      if (ch.isEmpty()) return new ChannelEntry(def, "LINEAR");
      ChannelEntry exact = ch.get(t);
      if (exact != null) return exact;
      Float fk = ch.floorKey(t);
      Float ck = ch.ceilingKey(t);
      if (fk == null) {
         // Interpolate smoothly from neutral rest pose (0) at t=0 up to first keyframe!
         if (t <= 0.0F || ck <= 0.0F) {
            return new ChannelEntry(def, "LINEAR");
         }
         ChannelEntry cv = ch.get(ck);
         float d = t / ck;
         float ed = EmoteAnimation.applyEasing(cv.easing, d);
         return new ChannelEntry(def + (cv.val - def) * ed, cv.easing);
      }
      if (ck == null) return ch.get(fk);
      ChannelEntry fv = ch.get(fk);
      ChannelEntry cv = ch.get(ck);
      float d = (t - fk) / (ck - fk);
      // Emotecraft stores easing curve on the destination keyframe
      float ed = EmoteAnimation.applyEasing(cv.easing, d);
      float v = fv.val + (cv.val - fv.val) * ed;
      return new ChannelEntry(v, cv.easing);
   }

   private static String mapBoneName(String name) {
      return switch (name) {
         case "torso", "body" -> "body";
         case "head" -> "head";
         case "rightArm" -> "right_arm";
         case "leftArm" -> "left_arm";
         case "rightLeg" -> "right_leg";
         case "leftLeg" -> "left_leg";
         default -> null;
      };
   }

   private static float defaultX(String bone) {
      return switch (bone) {
         case "right_arm" -> -5.0F;
         case "left_arm" -> 5.0F;
         case "right_leg" -> -1.9F;
         case "left_leg" -> 1.9F;
         default -> 0.0F;
      };
   }

   private static float defaultY(String bone) {
      return switch (bone) {
         case "right_arm", "left_arm" -> 2.0F;
         case "right_leg", "left_leg" -> 12.0F;
         default -> 0.0F;
      };
   }

   private static float defaultZ(String bone) {
      return switch (bone) {
         case "right_leg" -> 0.1F;
         case "left_leg" -> -0.1F;
         default -> 0.0F;
      };
   }

   private static final class BoneTimeline {
      final TreeMap<Float, ChannelEntry> pitch = new TreeMap<>();
      final TreeMap<Float, ChannelEntry> yaw = new TreeMap<>();
      final TreeMap<Float, ChannelEntry> roll = new TreeMap<>();
      final TreeMap<Float, ChannelEntry> bend = new TreeMap<>();
      final TreeMap<Float, ChannelEntry> x = new TreeMap<>();
      final TreeMap<Float, ChannelEntry> y = new TreeMap<>();
      final TreeMap<Float, ChannelEntry> z = new TreeMap<>();
   }

   private record ChannelEntry(float val, String easing) {
   }
}
