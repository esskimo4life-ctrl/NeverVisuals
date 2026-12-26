package dev.nevervisuals.api.system.font.msdf;

import com.google.gson.Gson;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

public final class ResourceProvider {
   private static final Gson GSON = new Gson();
   private static final Minecraft mc = Minecraft.getInstance();

   private ResourceProvider() {
   }

   public static <T> T fromJsonToInstance(Identifier identifier, Class<T> clazz) {
      return (T)GSON.fromJson(toString(identifier), clazz);
   }

   public static String toString(Identifier identifier) {
      ResourceManager rm = mc.getResourceManager();

      try {
         Optional<Resource> resource = rm.getResource(identifier);
         if (resource.isPresent()) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8))) {
               StringBuilder builder = new StringBuilder();

               String line;
               while ((line = reader.readLine()) != null) {
                  builder.append(line).append('\n');
               }

               return builder.toString();
            }
         }
      } catch (Exception e) {
         throw new RuntimeException("Failed to read resource: " + identifier, e);
      }

      throw new RuntimeException("Resource not found: " + identifier);
   }
}
