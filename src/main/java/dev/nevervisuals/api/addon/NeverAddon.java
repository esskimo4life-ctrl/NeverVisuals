package dev.nevervisuals.api.addon;

import dev.nevervisuals.api.NeverAPI;

public interface NeverAddon {
   String getId();

   String getName();

   String getVersion();

   void onInitialize(NeverAPI api);

   default void onDisable() {
   }
}
