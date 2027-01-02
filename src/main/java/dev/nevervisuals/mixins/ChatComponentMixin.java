package dev.nevervisuals.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.implement.features.modules.client.ChatHelper;
import dev.nevervisuals.implement.features.modules.visuals.SmoothChat;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.GuiMessageTag;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
   @Shadow @Final private List<GuiMessage> allMessages;
   @Shadow @Final private List<GuiMessage.Line> trimmedMessages;
   @Shadow private void refreshTrimmedMessages() {}
   @Shadow private int getLineHeight() { return 9; }

   @Unique private int never$preTrimmedSize = 0;

   @ModifyVariable(
      method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0
   )
   private Component modifyIncomingMessage(Component message) {
      if (message == null) {
         return null;
      }
      int repeat = SmoothChat.checkDuplicate(message.getString());
      Component working = message;
      if (repeat >= 2 && !this.allMessages.isEmpty()) {
         this.allMessages.remove(0);
         this.refreshTrimmedMessages();
         working = message.copy().append(Component.literal(" [x" + repeat + "]").withStyle(ChatFormatting.GRAY));
      }
      ChatHelper helper = ChatHelper.getInstance();
      return helper != null && helper.isEnabled() ? helper.transformMessage(working) : working;
   }

   @Inject(method = "addMessageToDisplayQueue", at = @At("HEAD"))
   private void never$beforeAddDisplay(GuiMessage message, CallbackInfo ci) {
      this.never$preTrimmedSize = this.trimmedMessages.size();
   }

   @Inject(method = "addMessageToDisplayQueue", at = @At("TAIL"))
   private void never$afterAddDisplay(GuiMessage message, CallbackInfo ci) {
      int added = this.trimmedMessages.size() - this.never$preTrimmedSize;
      if (added > 0) {
         int lh = this.getLineHeight();
         int limit = Math.min(added, this.trimmedMessages.size());
         for (int i = 0; i < limit; i++) {
            SmoothChat.markLineAdded(this.trimmedMessages.get(i).content(), lh);
         }
      }
   }

   @Inject(method = "scrollChat", at = @At("TAIL"))
   private void never$onScrollChat(int lines, CallbackInfo ci) {
      SmoothChat.onScroll(lines, this.getLineHeight());
   }

   @Inject(method = "clearMessages(Z)V", at = @At("HEAD"), cancellable = true)
   private void onClearMessages(boolean clearSentMsgHistory, CallbackInfo ci) {
      if (ChatHelper.shouldKeepHistory()) {
         ci.cancel();
         return;
      }
      SmoothChat.resetDuplicates();
   }

   @WrapOperation(
      method = "render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;IIIZZ)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/components/ChatComponent;render(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IIZ)V"
      )
   )
   private void never$wrapChatRender(
      ChatComponent instance,
      ChatComponent.ChatGraphicsAccess access,
      int height,
      int ticks,
      boolean focused,
      Operation<Void> original
   ) {
      SmoothChat mod = SmoothChat.getInstance();
      if (mod == null || !mod.isEnabled()) {
         original.call(new Object[]{instance, access, height, ticks, focused});
         return;
      }
      SmoothChat.tickFrame();
      final boolean styled = mod.styledBackdrop.isValue();
      final boolean slideLeft = mod.slideAnimation.isValue() && "Слева".equals(mod.slideStyle.getSelected());
      final boolean slideActive = mod.slideAnimation.isValue();
      final float vOff = SmoothChat.getVerticalOffset();
      final int accent = ColorUtil.getClientColor() & 0x00FFFFFF;

      ChatComponent.ChatGraphicsAccess wrapped = new ChatComponent.ChatGraphicsAccess() {
         @Override
         public void updatePose(Consumer<Matrix3x2f> updater) {
            access.updatePose(mat -> {
               updater.accept(mat);
               if (Math.abs(vOff) > 0.05F) {
                  mat.translate(0.0F, vOff);
               }
            });
         }

         @Override
         public void fill(int x1, int y1, int x2, int y2, int color) {
            if (styled && x1 == -4) {
               int alpha = (color >>> 24) & 0xFF;
               if (alpha > 0) {
                  int obsAlpha = Math.min(235, Math.round(alpha * 1.15F));
                  int obsBg = (obsAlpha << 24) | 0x0D0F16;
                  access.fill(x1, y1, x2, y2, obsBg);
                  int barAlpha = Math.min(255, Math.round(alpha * 1.85F));
                  access.fill(x1, y1, x1 + 2, y2, (barAlpha << 24) | accent);
                  return;
               }
            }
            access.fill(x1, y1, x2, y2, color);
         }

         @Override
         public boolean handleMessage(int y, float alpha, FormattedCharSequence text) {
            float ease = slideActive ? SmoothChat.getLineEase(text) : 1.0F;
            float drawAlpha = alpha * ease;
            if (slideLeft && ease < 0.999F) {
               float dx = -(1.0F - ease) * 26.0F;
               access.updatePose(m -> m.translate(dx, 0.0F));
               try {
                  return access.handleMessage(y, drawAlpha, text);
               } finally {
                  access.updatePose(m -> m.translate(-dx, 0.0F));
               }
            }
            return access.handleMessage(y, drawAlpha, text);
         }

         @Override
         public void handleTag(int x1, int y1, int x2, int y2, float alpha, GuiMessageTag tag) {
            access.handleTag(x1, y1, x2, y2, alpha, tag);
         }

         @Override
         public void handleTagIcon(int x, int y, boolean flag, GuiMessageTag tag, GuiMessageTag.Icon icon) {
            access.handleTagIcon(x, y, flag, tag, icon);
         }
      };

      original.call(new Object[]{instance, wrapped, height, ticks, focused});
   }
}
