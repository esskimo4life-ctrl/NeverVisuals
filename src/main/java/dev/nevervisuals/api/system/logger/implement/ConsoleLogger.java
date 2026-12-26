package dev.nevervisuals.api.system.logger.implement;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.apache.logging.log4j.LogManager;
import dev.nevervisuals.api.system.logger.Logger;

public class ConsoleLogger implements Logger {
   private final org.apache.logging.log4j.Logger logger = LogManager.getLogger("NeverVisuals");

   @Override
   public void log(Object message) {
      this.logger.info("{}[NeverVisuals]:{} {}", ChatFormatting.GRAY, ChatFormatting.RESET, message);
   }

   @Override
   public void minecraftLog(Component... components) {
   }
}
