package dev.nevervisuals.implement.features.modules.cosmetics.figura;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Parses Blockbench (.bbmodel) avatar files (both legacy inline outliner and Blockbench 5.0 groups[])
 * and registers embedded PNG textures as DynamicTextures in Minecraft 1.21.11.
 */
public final class BbModelLoader {
   private static final Set<String> IGNORED_ROOT_NAMES = Set.of(
      "skull", "portrait", "firstpersonarm", "rightarm_fp", "leftarm_fp",
      "itemleek", "monst3r", "misc", "head_destroyed", "cola"
   );

   private BbModelLoader() {
   }

   public static Path findPrimaryBbModel(Path avatarDir) {
      if (avatarDir == null || !Files.isDirectory(avatarDir)) {
         return null;
      }
      Path direct = avatarDir.resolve("model.bbmodel");
      if (Files.isRegularFile(direct)) {
         return direct;
      }
      Path nested = avatarDir.resolve("models").resolve("model.bbmodel");
      if (Files.isRegularFile(nested)) {
         return nested;
      }
      try (Stream<Path> walk = Files.walk(avatarDir, 3)) {
         return walk
            .filter(p -> Files.isRegularFile(p) && p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".bbmodel"))
            .filter(p -> !p.getFileName().toString().toLowerCase(Locale.ROOT).contains("sword"))
            .findFirst()
            .orElse(null);
      } catch (Throwable ignored) {
         return null;
      }
   }

   public static BbModelAvatar load(String id, Path avatarDir) {
      Path bbFile = findPrimaryBbModel(avatarDir);
      if (bbFile == null) {
         return null;
      }
      try {
         String raw = Files.readString(bbFile, StandardCharsets.UTF_8);
         JsonObject root = JsonParser.parseString(raw).getAsJsonObject();

         int resW = 64;
         int resH = 64;
         if (root.has("resolution") && root.get("resolution").isJsonObject()) {
            JsonObject res = root.getAsJsonObject("resolution");
            if (res.has("width")) resW = Math.max(1, res.get("width").getAsInt());
            if (res.has("height")) resH = Math.max(1, res.get("height").getAsInt());
         }

         String safeId = id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
         if (safeId.isEmpty()) safeId = "avatar";

         // 1. Decode textures
         Minecraft mc = Minecraft.getInstance();
         JsonArray textures = root.has("textures") && root.get("textures").isJsonArray()
            ? root.getAsJsonArray("textures") : new JsonArray();
         float[] texUvW = new float[Math.max(1, textures.size())];
         float[] texUvH = new float[Math.max(1, textures.size())];
         texUvW[0] = resW;
         texUvH[0] = resH;

         BbModelAvatar avatar = new BbModelAvatar(id, 0);
         for (int i = 0; i < textures.size(); i++) {
            JsonObject t = textures.get(i).getAsJsonObject();
            float uw = t.has("uv_width") ? Math.max(1, t.get("uv_width").getAsFloat())
               : (t.has("width") ? Math.max(1, t.get("width").getAsFloat()) : resW);
            float uh = t.has("uv_height") ? Math.max(1, t.get("uv_height").getAsFloat())
               : (t.has("height") ? Math.max(1, t.get("height").getAsFloat()) : resH);
            texUvW[i] = uw;
            texUvH[i] = uh;

            NativeImage img = decodeTexture(t, bbFile.getParent());
            if (img == null) {
               img = new NativeImage(1, 1, false);
               img.setPixel(0, 0, 0xFFFFFFFF);
            }
            final String label = "nevervisuals_figura_" + safeId + "_" + i;
            DynamicTexture dyn = new DynamicTexture(() -> label, img);
            Identifier texId = Identifier.fromNamespaceAndPath("nevervisuals", "figura/" + safeId + "_" + i);
            mc.getTextureManager().register(texId, dyn);
            avatar.textureIds.add(texId);
            avatar.ownedTextures.add(dyn);
         }

         if (avatar.textureIds.isEmpty()) {
            NativeImage fallback = new NativeImage(1, 1, false);
            fallback.setPixel(0, 0, 0xFFFFFFFF);
            DynamicTexture dyn = new DynamicTexture(() -> "nevervisuals_figura_fallback", fallback);
            Identifier texId = Identifier.fromNamespaceAndPath("nevervisuals", "figura/" + safeId + "_fallback");
            mc.getTextureManager().register(texId, dyn);
            avatar.textureIds.add(texId);
            avatar.ownedTextures.add(dyn);
         }

         // 2. Index elements by UUID
         Map<String, JsonObject> elementsByUuid = new HashMap<>();
         if (root.has("elements") && root.get("elements").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("elements")) {
               if (!el.isJsonObject()) continue;
               JsonObject eo = el.getAsJsonObject();
               if (eo.has("uuid")) {
                  elementsByUuid.put(eo.get("uuid").getAsString(), eo);
               }
            }
         }

         // 3. Index Blockbench 5.0 top-level groups[] by UUID
         Map<String, JsonObject> groupsByUuid = new HashMap<>();
         if (root.has("groups") && root.get("groups").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("groups")) {
               if (!el.isJsonObject()) continue;
               JsonObject go = el.getAsJsonObject();
               if (go.has("uuid")) {
                  groupsByUuid.put(go.get("uuid").getAsString(), go);
               }
            }
         }

         // 4. Parse outliner tree into BbModelAvatar.Bone hierarchy
         int[] quadCounter = new int[]{0};
         if (root.has("outliner") && root.get("outliner").isJsonArray()) {
            for (JsonElement node : root.getAsJsonArray("outliner")) {
               if (node.isJsonObject()) {
                  BbModelAvatar.Bone b = parseGroupNode(
                     node.getAsJsonObject(), groupsByUuid, elementsByUuid,
                     texUvW, texUvH, resW, resH,
                     new Matrix4f(), new HashSet<>(), true, quadCounter
                  );
                  if (b != null) {
                     avatar.roots.add(b);
                  }
               } else if (node.isJsonPrimitive()) {
                  JsonObject elem = elementsByUuid.get(node.getAsString());
                  if (elem != null && (!elem.has("visibility") || elem.get("visibility").getAsBoolean())) {
                     BbModelAvatar.Bone holder = new BbModelAvatar.Bone("elem", BbModelAvatar.Slot.ROOT, false, 0, 0, 0);
                     addElementQuads(elem, holder, new Matrix4f(), texUvW, texUvH, resW, resH, quadCounter);
                     if (!holder.quads.isEmpty()) {
                        avatar.roots.add(holder);
                     }
                  }
               }
            }
         }

         BbModelAvatar finalAvatar = new BbModelAvatar(id, quadCounter[0]);
         finalAvatar.textureIds.addAll(avatar.textureIds);
         finalAvatar.ownedTextures.addAll(avatar.ownedTextures);
         finalAvatar.roots.addAll(avatar.roots);
         return finalAvatar;
      } catch (Throwable t) {
         LoggerUtil.warn("[NeverVisuals] Failed to load bbmodel '" + id + "': " + t.getMessage());
         return null;
      }
   }

   private static NativeImage decodeTexture(JsonObject texObj, Path modelDir) {
      if (texObj.has("source") && texObj.get("source").isJsonPrimitive()) {
         String src = texObj.get("source").getAsString();
         int comma = src.indexOf(',');
         if (src.startsWith("data:image") && comma > 0) {
            try {
               byte[] bytes = Base64.getDecoder().decode(src.substring(comma + 1).trim());
               return NativeImage.read(new ByteArrayInputStream(bytes));
            } catch (Throwable ignored) {
            }
         }
      }
      if (texObj.has("relative_path") && modelDir != null) {
         try {
            Path p = modelDir.resolve(texObj.get("relative_path").getAsString()).normalize();
            if (Files.isRegularFile(p)) {
               return NativeImage.read(Files.newInputStream(p));
            }
         } catch (Throwable ignored) {
         }
      }
      if (texObj.has("name") && modelDir != null) {
         try {
            String nm = texObj.get("name").getAsString();
            if (!nm.endsWith(".png")) nm += ".png";
            Path p = modelDir.resolve(nm);
            if (Files.isRegularFile(p)) {
               return NativeImage.read(Files.newInputStream(p));
            }
         } catch (Throwable ignored) {
         }
      }
      return null;
   }

   private static BbModelAvatar.Bone parseGroupNode(
      JsonObject node,
      Map<String, JsonObject> groupsByUuid,
      Map<String, JsonObject> elementsByUuid,
      float[] texUvW,
      float[] texUvH,
      int resW,
      int resH,
      Matrix4f parentBbMat,
      Set<BbModelAvatar.Slot> claimedSlots,
      boolean isTopLevel,
      int[] quadCounter
   ) {
      JsonObject meta = node;
      if (node.has("uuid")) {
         JsonObject g = groupsByUuid.get(node.get("uuid").getAsString());
         if (g != null && !node.has("name")) {
            meta = g;
         }
      }

      boolean visible = !meta.has("visibility") || meta.get("visibility").getAsBoolean();
      if (!visible) {
         return null;
      }

      String name = meta.has("name") ? meta.get("name").getAsString() : "";
      String low = name.trim().toLowerCase(Locale.ROOT);
      if (isTopLevel && IGNORED_ROOT_NAMES.contains(low)) {
         return null;
      }
      if (low.startsWith("item") && low.contains("pivot")) {
         return null;
      }

      float[] orig = readVec3(meta, "origin", 0.0F, 0.0F, 0.0F);
      float[] rot = readVec3(meta, "rotation", 0.0F, 0.0F, 0.0F);

      // Apply group's rest-pose rotation around its Blockbench origin
      Matrix4f myBbMat = new Matrix4f(parentBbMat);
      if (Math.abs(rot[0]) > 1.0E-4F || Math.abs(rot[1]) > 1.0E-4F || Math.abs(rot[2]) > 1.0E-4F) {
         myBbMat.translate(orig[0], orig[1], orig[2]);
         if (Math.abs(rot[2]) > 1.0E-4F) myBbMat.rotateZ((float)Math.toRadians(rot[2]));
         if (Math.abs(rot[1]) > 1.0E-4F) myBbMat.rotateY((float)Math.toRadians(rot[1]));
         if (Math.abs(rot[0]) > 1.0E-4F) myBbMat.rotateX((float)Math.toRadians(rot[0]));
         myBbMat.translate(-orig[0], -orig[1], -orig[2]);
      }

      BbModelAvatar.Slot slot = classifySlot(low);
      boolean isSlotRoot = false;
      if (slot != BbModelAvatar.Slot.ROOT && !claimedSlots.contains(slot)) {
         claimedSlots.add(slot);
         isSlotRoot = true;
      }

      BbModelAvatar.Bone bone = new BbModelAvatar.Bone(name, slot, isSlotRoot, orig[0], orig[1], orig[2]);

      if (node.has("children") && node.get("children").isJsonArray()) {
         for (JsonElement ch : node.getAsJsonArray("children")) {
            if (ch.isJsonPrimitive()) {
               JsonObject elem = elementsByUuid.get(ch.getAsString());
               if (elem != null && (!elem.has("visibility") || elem.get("visibility").getAsBoolean())) {
                  addElementQuads(elem, bone, myBbMat, texUvW, texUvH, resW, resH, quadCounter);
               }
            } else if (ch.isJsonObject()) {
               BbModelAvatar.Bone childBone = parseGroupNode(
                  ch.getAsJsonObject(), groupsByUuid, elementsByUuid,
                  texUvW, texUvH, resW, resH,
                  myBbMat, claimedSlots, false, quadCounter
               );
               if (childBone != null) {
                  bone.children.add(childBone);
               }
            }
         }
      }

      return (!bone.quads.isEmpty() || !bone.children.isEmpty()) ? bone : null;
   }

   private static BbModelAvatar.Slot classifySlot(String low) {
      if (low.equals("head")) return BbModelAvatar.Slot.HEAD;
      if (low.equals("body") || low.equals("torso") || low.equals("torsorot")) return BbModelAvatar.Slot.BODY;
      if (low.equals("leftarm") || low.equals("left_arm") || low.equals("arm_left")) return BbModelAvatar.Slot.LEFT_ARM;
      if (low.equals("rightarm") || low.equals("right_arm") || low.equals("arm_right")) return BbModelAvatar.Slot.RIGHT_ARM;
      if (low.equals("leftleg") || low.equals("left_leg") || low.equals("leg_left")) return BbModelAvatar.Slot.LEFT_LEG;
      if (low.equals("rightleg") || low.equals("right_leg") || low.equals("leg_right")) return BbModelAvatar.Slot.RIGHT_LEG;
      return BbModelAvatar.Slot.ROOT;
   }

   private static void addElementQuads(
      JsonObject elem,
      BbModelAvatar.Bone bone,
      Matrix4f groupBbMat,
      float[] texUvW,
      float[] texUvH,
      int resW,
      int resH,
      int[] quadCounter
   ) {
      if (!elem.has("from") || !elem.has("to") || !elem.has("faces")) {
         return;
      }
      float[] from = readVec3(elem, "from", 0, 0, 0);
      float[] to = readVec3(elem, "to", 0, 0, 0);
      float inf = elem.has("inflate") ? elem.get("inflate").getAsFloat() : 0.0F;
      float x0 = from[0] - inf;
      float y0 = from[1] - inf;
      float z0 = from[2] - inf;
      float x1 = to[0] + inf;
      float y1 = to[1] + inf;
      float z1 = to[2] + inf;

      Matrix4f elemMat = groupBbMat;
      if (elem.has("rotation") && elem.get("rotation").isJsonArray()) {
         float[] erot = readVec3(elem, "rotation", 0, 0, 0);
         if (Math.abs(erot[0]) > 1.0E-4F || Math.abs(erot[1]) > 1.0E-4F || Math.abs(erot[2]) > 1.0E-4F) {
            float[] eorig = readVec3(elem, "origin", (x0 + x1) * 0.5F, (y0 + y1) * 0.5F, (z0 + z1) * 0.5F);
            elemMat = new Matrix4f(groupBbMat);
            elemMat.translate(eorig[0], eorig[1], eorig[2]);
            if (Math.abs(erot[2]) > 1.0E-4F) elemMat.rotateZ((float)Math.toRadians(erot[2]));
            if (Math.abs(erot[1]) > 1.0E-4F) elemMat.rotateY((float)Math.toRadians(erot[1]));
            if (Math.abs(erot[0]) > 1.0E-4F) elemMat.rotateX((float)Math.toRadians(erot[0]));
            elemMat.translate(-eorig[0], -eorig[1], -eorig[2]);
         }
      }

      JsonObject faces = elem.getAsJsonObject("faces");
      String[] faceNames = {"north", "south", "east", "west", "up", "down"};
      for (String fn : faceNames) {
         if (!faces.has(fn) || !faces.get(fn).isJsonObject()) continue;
         JsonObject fd = faces.getAsJsonObject(fn);
         if (!fd.has("uv") || !fd.get("uv").isJsonArray()) continue;
         JsonArray uvArr = fd.getAsJsonArray("uv");
         if (uvArr.size() < 4) continue;

         int texIdx = 0;
         if (fd.has("texture") && fd.get("texture").isJsonPrimitive() && fd.get("texture").getAsJsonPrimitive().isNumber()) {
            texIdx = Math.max(0, Math.min(texUvW.length - 1, fd.get("texture").getAsInt()));
         }
         float uw = texUvW[texIdx] > 0 ? texUvW[texIdx] : resW;
         float uh = texUvH[texIdx] > 0 ? texUvH[texIdx] : resH;
         float u0 = uvArr.get(0).getAsFloat() / uw;
         float v0 = uvArr.get(1).getAsFloat() / uh;
         float u1 = uvArr.get(2).getAsFloat() / uw;
         float v1 = uvArr.get(3).getAsFloat() / uh;

         float[][] corners = switch (fn) {
            case "north" -> new float[][]{{x1, y1, z0}, {x0, y1, z0}, {x0, y0, z0}, {x1, y0, z0}};
            case "south" -> new float[][]{{x0, y1, z1}, {x1, y1, z1}, {x1, y0, z1}, {x0, y0, z1}};
            case "east" -> new float[][]{{x1, y1, z1}, {x1, y1, z0}, {x1, y0, z0}, {x1, y0, z1}};
            case "west" -> new float[][]{{x0, y1, z0}, {x0, y1, z1}, {x0, y0, z1}, {x0, y0, z0}};
            case "up" -> new float[][]{{x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}};
            default -> new float[][]{{x0, y0, z1}, {x1, y0, z1}, {x1, y0, z0}, {x0, y0, z0}};
         };
         float[] nrm = switch (fn) {
            case "north" -> new float[]{0, 0, -1};
            case "south" -> new float[]{0, 0, 1};
            case "east" -> new float[]{1, 0, 0};
            case "west" -> new float[]{-1, 0, 0};
            case "up" -> new float[]{0, 1, 0};
            default -> new float[]{0, -1, 0};
         };

         float[] us = {u0, u1, u1, u0};
         float[] vs = {v0, v0, v1, v1};
         int rotSteps = fd.has("rotation") ? ((fd.get("rotation").getAsInt() / 90) & 3) : 0;
         if (rotSteps != 0) {
            float[] ru = new float[4];
            float[] rv = new float[4];
            for (int k = 0; k < 4; k++) {
               ru[k] = us[(k + 4 - rotSteps) & 3];
               rv[k] = vs[(k + 4 - rotSteps) & 3];
            }
            us = ru;
            vs = rv;
         }

         float[] qx = new float[4];
         float[] qy = new float[4];
         float[] qz = new float[4];
         Vector4f tmp = new Vector4f();
         for (int k = 0; k < 4; k++) {
            tmp.set(corners[k][0], corners[k][1], corners[k][2], 1.0F).mul(elemMat);
            // Convert Blockbench (y-up, feet=0) -> MC PlayerModel (y-down, neck=0, proper Z-180 rotation)
            qx[k] = -tmp.x / 16.0F;
            qy[k] = (24.0F - tmp.y) / 16.0F;
            qz[k] = tmp.z / 16.0F;
         }
         Vector3f tn = elemMat.transformDirection(nrm[0], nrm[1], nrm[2], new Vector3f());
         tn.set(-tn.x, -tn.y, tn.z).normalize();

         bone.quads.add(new BbModelAvatar.Quad(texIdx, qx, qy, qz, us, vs, tn.x, tn.y, tn.z));
         quadCounter[0]++;
      }
   }

   private static float[] readVec3(JsonObject obj, String key, float dx, float dy, float dz) {
      if (obj.has(key) && obj.get(key).isJsonArray()) {
         JsonArray a = obj.getAsJsonArray(key);
         if (a.size() >= 3) {
            return new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()};
         }
      }
      return new float[]{dx, dy, dz};
   }
}
