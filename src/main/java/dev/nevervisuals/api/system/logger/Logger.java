package dev.nevervisuals.api.system.logger;

import net.minecraft.network.chat.Component;

public interface Logger {
   void log(Object var1);

   void minecraftLog(Component... var1);
}
