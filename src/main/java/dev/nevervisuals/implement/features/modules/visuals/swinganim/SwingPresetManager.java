package dev.nevervisuals.implement.features.modules.visuals.swinganim;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class SwingPresetManager {
   private final List<SwingPresetFile> presetFiles = new ArrayList<>();
   private SwingPresetFile current = null;

   public void scanPresetDirectory() {
      this.presetFiles.clear();
      File dir = new File("./NeverVisuals/presets/swings");
      if (!dir.exists()) {
         dir.mkdirs();
      }
      File[] files = dir.listFiles((d, name) -> name.endsWith(".json"));
      if (files != null) {
         for (File f : files) {
            String n = f.getName();
            this.presetFiles.add(new SwingPresetFile(n.substring(0, n.length() - 5)));
         }
      }
   }

   public List<SwingPresetFile> getPresetFiles() { return this.presetFiles; }

   public SwingPresetFile createPreset(String name, SwingManager manager) {
      SwingPresetFile f = new SwingPresetFile(name);
      f.save(manager);
      if (this.getPreset(name) == null) {
         this.presetFiles.add(f);
      }
      this.current = f;
      return f;
   }

   public void deletePreset(String name) {
      SwingPresetFile f = this.getPreset(name);
      if (f != null) {
         f.getFile().delete();
         this.presetFiles.remove(f);
         if (this.current == f) this.current = null;
      }
   }

   public SwingPresetFile getPreset(String name) {
      for (SwingPresetFile f : this.presetFiles) {
         if (f.getFileName().equalsIgnoreCase(name)) return f;
      }
      return null;
   }

   public SwingPresetFile getCurrent() { return this.current; }
   public void setCurrent(SwingPresetFile current) { this.current = current; }
}
