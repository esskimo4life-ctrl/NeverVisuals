package dev.nevervisuals.api.file;

import java.io.File;
import lombok.Generated;
import dev.nevervisuals.api.file.exception.FileLoadException;
import dev.nevervisuals.api.file.exception.FileSaveException;

public abstract class ClientFile {
   private final String name;

   public abstract void saveToFile(File var1) throws FileSaveException;

   public abstract void loadFromFile(File var1) throws FileLoadException;

   public void saveToFile(File path, String fileName) throws FileSaveException {
   }

   public void loadFromFile(File path, String fileName) throws FileLoadException {
   }

   @Generated
   public String getName() {
      return this.name;
   }

   @Generated
   public ClientFile(String name) {
      this.name = name;
   }
}
