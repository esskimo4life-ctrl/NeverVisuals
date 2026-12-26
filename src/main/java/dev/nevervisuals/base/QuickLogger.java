package dev.nevervisuals.base;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public interface QuickLogger {
   DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

   static Component getPrefix() {
      String timestamp = LocalDateTime.now().format(TIME_FORMATTER);
      MutableComponent timeText = Component.literal(timestamp);
      timeText.setStyle(timeText.getStyle().withColor(ChatFormatting.DARK_GRAY));
      MutableComponent brandText = Component.literal(" │ ");
      brandText.append(Component.literal("NEVER").withStyle(style -> style.withColor(ChatFormatting.AQUA).withBold(true)));
      brandText.append(Component.literal(" │ ").withStyle(style -> style.withColor(ChatFormatting.DARK_GRAY)));
      MutableComponent prefix = Component.literal("");
      prefix.append(timeText);
      prefix.append(brandText);
      return prefix;
   }

   default void logDirect(Component... components) {
      MutableComponent component = Component.literal("");
      component.append(getPrefix());
      Arrays.asList(components).forEach(component::append);
      if (Minecraft.getInstance().player != null) {
         Minecraft.getInstance().gui.getChat().addMessage(component);
      }
   }

   default void logDirect(String message, ChatFormatting color) {
      Stream.of(message.split("\n")).forEach(line -> {
         MutableComponent component = Component.literal(line.replace("\t", "    "));
         component.setStyle(component.getStyle().withColor(color));
         this.logDirect(component);
      });
   }

   default void logDirect(String message) {
      this.logDirect(message, ChatFormatting.GRAY);
   }
}
