package dev.nevervisuals.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.authlib.GameProfile;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.api.repository.client.OnlinePlayersManager;
import dev.nevervisuals.api.repository.friend.FriendUtils;
import dev.nevervisuals.base.util.render.BadgeRenderer;
import dev.nevervisuals.core.Main;
import dev.nevervisuals.implement.features.modules.hud.TabList;
import dev.nevervisuals.mixins.accessor.PlayerListEntryAccessor;

@Mixin(value = PlayerTabOverlay.class, priority = 10000)
public abstract class PlayerListHudMixin {
   @Unique
   private static final int ICON_WIDTH = 12;
   @Unique
   private final Map<String, PlayerInfo> nevervisuals$entryByText = new HashMap<>();
   @Unique
   private final Map<String, int[]> nevervisuals$friendBackgrounds = new HashMap<>();

   @Shadow
   public abstract Component getNameForDisplay(PlayerInfo var1);

   @ModifyVariable(
      method = "render(Lnet/minecraft/client/gui/GuiGraphics;ILnet/minecraft/world/scores/Scoreboard;Lnet/minecraft/world/scores/Objective;)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;getNameForDisplay(Lnet/minecraft/client/multiplayer/PlayerInfo;)Lnet/minecraft/network/chat/Component;",
         shift = Shift.BEFORE
      ),
      ordinal = 0
   )
   private PlayerInfo capturePlayerEntry(PlayerInfo playerListEntry) {
      Component playerName = this.getNameForDisplay(playerListEntry);
      if (playerName != null) {
         this.nevervisuals$entryByText.put(playerName.getString(), playerListEntry);
      }

      return playerListEntry;
   }

   @WrapOperation(
      method = "render(Lnet/minecraft/client/gui/GuiGraphics;ILnet/minecraft/world/scores/Scoreboard;Lnet/minecraft/world/scores/Objective;)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V", ordinal = 2)
   )
   private void captureFillCoordinates(GuiGraphics instance, int x1, int y1, int x2, int y2, int color, Operation<Void> original) {
      original.call(new Object[]{instance, x1, y1, x2, y2, color});
      int[] coords = new int[]{x1, y1, x2, y2};
      this.nevervisuals$friendBackgrounds.put("y_" + y1, coords);
   }

   @Inject(
      method = "render(Lnet/minecraft/client/gui/GuiGraphics;ILnet/minecraft/world/scores/Scoreboard;Lnet/minecraft/world/scores/Objective;)V",
      at = @At("HEAD")
   )
   private void clearFriendBackgrounds(CallbackInfo ci) {
      this.nevervisuals$friendBackgrounds.clear();
      this.nevervisuals$entryByText.clear();
   }

   @WrapOperation(
      method = "render(Lnet/minecraft/client/gui/GuiGraphics;ILnet/minecraft/world/scores/Scoreboard;Lnet/minecraft/world/scores/Objective;)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"
      )
   )
   private void wrapDrawText(GuiGraphics context, Font textRenderer, Component text, int x, int y, int color, Operation<Void> original) {
      String textString = text.getString();
      PlayerInfo entry = this.nevervisuals$entryByText.get(textString);
      if (entry != null) {
         GameProfile profile = ((PlayerListEntryAccessor)entry).getProfile();
         String realUsername = profile.name();
         TabList tabList = TabList.getInstance();
         if (tabList != null && tabList.isEnabled() && FriendUtils.isFriend(realUsername)) {
            int[] coords = this.nevervisuals$friendBackgrounds.get("y_" + y);
            if (coords != null) {
               int friendBgColor = tabList.getFriendBackgroundColor();
               context.fill(coords[0], coords[1], coords[2], coords[3], friendBgColor);
            }
         }

         if (OnlinePlayersManager.isPlayerOnline(realUsername)) {
            BufferSource vertexConsumers = net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource();
            BadgeRenderer.render2D(context.pose(), vertexConsumers, x, y, realUsername);
            vertexConsumers.endBatch();
            original.call(new Object[]{context, textRenderer, text, x + 12, y, color});
            return;
         }
      }

      original.call(new Object[]{context, textRenderer, text, x, y, color});
   }

   @WrapOperation(
      method = "render(Lnet/minecraft/client/gui/GuiGraphics;ILnet/minecraft/world/scores/Scoreboard;Lnet/minecraft/world/scores/Objective;)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;width(Lnet/minecraft/network/chat/FormattedText;)I")
   )
   private int expandTabWidthForBadges(Font textRenderer, FormattedText stringVisitable, Operation<Integer> original) {
      int width = (Integer)original.call(new Object[]{textRenderer, stringVisitable});
      if (stringVisitable instanceof Component text) {
         PlayerInfo entry = this.nevervisuals$entryByText.get(text.getString());
         if (entry == null) {
            return width;
         }

         String realUsername = ((PlayerListEntryAccessor)entry).getProfile().name();
         return OnlinePlayersManager.isPlayerOnline(realUsername) ? width + 12 : width;
      } else {
         return width;
      }
   }

   @ModifyConstant(constant = @Constant(longValue = 80L), method = "getPlayerInfos")
   private long modifyCount(long count) {
      return TabList.getInstance().getExtendedTab().isValue() ? 180L : 80L;
   }
}
