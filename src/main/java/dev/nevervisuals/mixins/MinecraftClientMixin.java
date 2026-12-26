package dev.nevervisuals.mixins;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.main.GameConfig;
import net.minecraft.client.player.LocalPlayer;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.event.events.world.PlayerLeaveWorldEvent;
import dev.nevervisuals.api.file.exception.FileProcessingException;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.core.Main;

@Environment(EnvType.CLIENT)
@Mixin(Minecraft.class)
public abstract class MinecraftClientMixin implements QuickImports {
   @Shadow
   @Nullable
   public LocalPlayer player;

   @Inject(at = @At("TAIL"), method = "<init>")
   private void onInit(GameConfig args, CallbackInfo ci) {
      Fonts.init();
      Main.getInstance().getConfigManager().applyPendingLayout();
   }

   @Inject(at = @At("HEAD"), method = "close")
   private void stop(CallbackInfo ci) {
      if (Main.getInstance().isInitialized()) {
         if (Main.getInstance().getConfigManager() != null) {
            Main.getInstance().getConfigManager().flushPendingSave();
         }
         if (Main.getInstance().getActivityManager() != null) {
            Main.getInstance().getActivityManager().endSession();
         }

         try {
            Main.getInstance().getFileController().saveFiles();
         } catch (FileProcessingException e) {
            LoggerUtil.error("Error occurred while saving files: " + e.getMessage() + " " + e.getCause());
         } finally {
            Main.getInstance().getFileController().stopAutoSave();
         }
      }
   }

   @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;Z)V", at = @At("HEAD"))
   private void onDisconnect(Screen screen, boolean transferring, CallbackInfo ci) {
      if (this.player != null) {
         EventManager.callEvent(new PlayerLeaveWorldEvent());
      }
   }
}
