package dev.nevervisuals.mixins;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.implement.features.modules.client.ChatHelper;

@Mixin(ChatComponent.class)
public class ChatComponentMixin {
   @ModifyVariable(
      method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0
   )
   private Component modifyIncomingMessage(Component message) {
      ChatHelper helper = ChatHelper.getInstance();
      return helper != null && helper.isEnabled() ? helper.transformMessage(message) : message;
   }

   @Inject(method = "clearMessages(Z)V", at = @At("HEAD"), cancellable = true)
   private void onClearMessages(boolean clearSentMsgHistory, CallbackInfo ci) {
      if (ChatHelper.shouldKeepHistory()) {
         ci.cancel();
      }
   }
}
