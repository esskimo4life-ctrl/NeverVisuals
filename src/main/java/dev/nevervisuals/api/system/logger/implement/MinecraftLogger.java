package dev.nevervisuals.api.system.logger.implement;

import java.util.Arrays;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import dev.nevervisuals.api.system.logger.Logger;
import dev.nevervisuals.base.QuickImports;

public class MinecraftLogger implements Logger, QuickImports {
   @Override
   public void log(Object message) {
   }

   @Override
   public void minecraftLog(Component... components) {
      if (mc.player != null) {
         MutableComponent component = Component.literal("");
         Arrays.asList(components).forEach(component::append);
         mc.gui.getChat().addMessage(component);
      }
   }
}
