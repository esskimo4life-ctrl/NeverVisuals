package dev.nevervisuals.api.file;

import java.util.ArrayList;
import java.util.List;
import lombok.Generated;
import dev.nevervisuals.api.file.impl.CurrentLanguageFile;
import dev.nevervisuals.api.file.impl.FriendFile;
import dev.nevervisuals.core.Main;

public class FileRepository {
   private final List<ClientFile> clientFiles = new ArrayList<>();

   public void setup(Main main) {
      this.register(new FriendFile(), new CurrentLanguageFile());
   }

   public void register(ClientFile... clientFIle) {
      this.clientFiles.addAll(List.of(clientFIle));
   }

   @Generated
   public List<ClientFile> getClientFiles() {
      return this.clientFiles;
   }
}
