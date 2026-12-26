package dev.nevervisuals.implement.files;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import lombok.Generated;
import dev.nevervisuals.api.file.ClientFile;
import dev.nevervisuals.api.file.SafeFileUtil;
import dev.nevervisuals.api.file.exception.FileLoadException;
import dev.nevervisuals.api.file.exception.FileSaveException;
import dev.nevervisuals.base.util.logger.LoggerUtil;

public class MenuBindFile extends ClientFile {
   private int menuKey = 344;

   public MenuBindFile() {
      super("menuBind");
   }

   @Override
   public void saveToFile(File path) throws FileSaveException {
      this.saveToFile(path, this.getName());
   }

   @Override
   public void loadFromFile(File path) throws FileLoadException {
      this.loadFromFile(path, this.getName());
   }

   @Override
   public void saveToFile(File path, String fileName) throws FileSaveException {
      File file = new File(path, fileName);

      try {
         SafeFileUtil.atomicWrite(file, writer -> writer.write(String.valueOf(this.menuKey)));
      } catch (IOException e) {
         throw new FileSaveException("Failed to save menu key to file", e);
      }

      super.saveToFile(path, fileName);
   }

   @Override
   public void loadFromFile(File path, String fileName) throws FileLoadException {
      File file = new File(path, fileName);
      if (!file.exists()) {
         this.menuKey = 344;
      } else {
         if (!SafeFileUtil.isFileValid(file)) {
            LoggerUtil.warn("MenuBind file corrupted, attempting backup restore...");
            if (!SafeFileUtil.restoreFromBackup(file)) {
               LoggerUtil.warn("No valid backup, defaulting to GLFW_KEY_RIGHT_SHIFT");
               this.menuKey = 344;
               return;
            }
         }

         try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line = reader.readLine();
            if (line != null && !line.trim().isEmpty()) {
               try {
                  this.menuKey = Integer.parseInt(line.trim());
               } catch (NumberFormatException e) {
                  this.menuKey = 344;
               }
            } else {
               this.menuKey = 344;
            }
         } catch (IOException e) {
            throw new FileLoadException("Failed to load menu key from file", e);
         }

         super.loadFromFile(path, fileName);
      }
   }

   @Generated
   public void setMenuKey(int menuKey) {
      this.menuKey = menuKey;
   }

   @Generated
   public int getMenuKey() {
      return this.menuKey;
   }
}
