package dev.nevervisuals.mixins;

import net.minecraft.util.StringDecomposer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.event.events.render.TextFactoryEvent;

@Mixin(StringDecomposer.class)
public class TextVisitFactoryMixin {
   @Unique
   private static String never$adjustText(String text) {
      if (text == null || text.isEmpty() || !EventManager.hasTextFactoryListeners()) {
         return text;
      }
      TextFactoryEvent event = new TextFactoryEvent(text);
      EventManager.callEvent(event);
      return event.getText();
   }

   @ModifyVariable(
      method = "iterate(Ljava/lang/String;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z",
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0
   )
   private static String never$adjustPlainText(String text) {
      return never$adjustText(text);
   }

   @ModifyVariable(
      method = "iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z",
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0
   )
   private static String never$adjustFormattedText(String text) {
      return never$adjustText(text);
   }
}
