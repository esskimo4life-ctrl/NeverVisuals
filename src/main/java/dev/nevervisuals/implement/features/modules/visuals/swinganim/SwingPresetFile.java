package dev.nevervisuals.implement.features.modules.visuals.swinganim;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.nio.charset.StandardCharsets;

public class SwingPresetFile {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private final String fileName;
   private final File file;

   public SwingPresetFile(String fileName) {
      this.fileName = fileName;
      File dir = new File("./NeverVisuals/presets/swings");
      if (!dir.exists()) {
         dir.mkdirs();
      }
      this.file = new File(dir, fileName + ".json");
   }

   public String getFileName() { return this.fileName; }
   public File getFile() { return this.file; }

   public void save(SwingManager m) {
      try {
         JsonObject root = new JsonObject();
         root.addProperty("speed", m.getSpeed());
         root.addProperty("swingBack", m.isSwingBack());
         root.addProperty("bStartX", m.bezierStartX);
         root.addProperty("bStartY", m.bezierStartY);
         root.addProperty("bEndX", m.bezierEndX);
         root.addProperty("bEndY", m.bezierEndY);
         root.add("start", writePhase(m.getStartPhase()));
         root.add("end", writePhase(m.getEndPhase()));
         try (FileWriter w = new FileWriter(this.file, StandardCharsets.UTF_8)) {
            GSON.toJson(root, w);
         }
      } catch (Throwable ignored) {
      }
   }

   public void load(SwingManager m) {
      if (!this.file.exists()) {
         return;
      }
      try (FileReader r = new FileReader(this.file, StandardCharsets.UTF_8)) {
         JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
         if (root.has("speed")) m.setSpeed(root.get("speed").getAsFloat());
         if (root.has("swingBack")) m.setSwingBack(root.get("swingBack").getAsBoolean());
         if (root.has("bStartX")) m.bezierStartX = root.get("bStartX").getAsFloat();
         if (root.has("bStartY")) m.bezierStartY = root.get("bStartY").getAsFloat();
         if (root.has("bEndX")) m.bezierEndX = root.get("bEndX").getAsFloat();
         if (root.has("bEndY")) m.bezierEndY = root.get("bEndY").getAsFloat();
         if (root.has("start")) readPhase(root.getAsJsonObject("start"), m.getStartPhase());
         if (root.has("end")) readPhase(root.getAsJsonObject("end"), m.getEndPhase());
         m.setCurrentPresetName(this.fileName);
      } catch (Throwable ignored) {
      }
   }

   private static JsonObject writePhase(SwingPhase p) {
      JsonObject o = new JsonObject();
      o.addProperty("ax", p.anchorX); o.addProperty("ay", p.anchorY); o.addProperty("az", p.anchorZ);
      o.addProperty("mx", p.moveX); o.addProperty("my", p.moveY); o.addProperty("mz", p.moveZ);
      o.addProperty("rx", p.rotateX); o.addProperty("ry", p.rotateY); o.addProperty("rz", p.rotateZ);
      return o;
   }

   private static void readPhase(JsonObject o, SwingPhase p) {
      if (o.has("ax")) p.anchorX = o.get("ax").getAsFloat();
      if (o.has("ay")) p.anchorY = o.get("ay").getAsFloat();
      if (o.has("az")) p.anchorZ = o.get("az").getAsFloat();
      if (o.has("mx")) p.moveX = o.get("mx").getAsFloat();
      if (o.has("my")) p.moveY = o.get("my").getAsFloat();
      if (o.has("mz")) p.moveZ = o.get("mz").getAsFloat();
      if (o.has("rx")) p.rotateX = o.get("rx").getAsFloat();
      if (o.has("ry")) p.rotateY = o.get("ry").getAsFloat();
      if (o.has("rz")) p.rotateZ = o.get("rz").getAsFloat();
   }
}
