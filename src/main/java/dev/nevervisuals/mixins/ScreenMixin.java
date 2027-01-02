package dev.nevervisuals.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.implement.features.modules.client.NeverConnectingScreen;
import dev.nevervisuals.implement.features.modules.effects.SprayWheelScreen;
import dev.nevervisuals.implement.features.modules.visuals.ShulkerViewer;
import dev.nevervisuals.implement.features.modules.visuals.SmoothUI;
import dev.nevervisuals.implement.menu.MenuScreen;
import dev.nevervisuals.implement.menu.pause.NeverPauseScreen;
import dev.nevervisuals.implement.menu.title.NeverTitleScreen;
import dev.nevervisuals.mixins.accessor.ContainerScreenAccessor;

@Mixin(Screen.class)
public class ScreenMixin {
   @WrapOperation(
      method = "renderWithTooltipAndSubtitles",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/screens/Screen;renderBackground(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"
      )
   )
   private void never$interceptRenderBackground(Screen instance, GuiGraphics context, int mouseX, int mouseY, float delta, Operation<Void> original) {
      if (instance instanceof MenuScreen || instance instanceof NeverTitleScreen || instance instanceof NeverPauseScreen || instance instanceof SprayWheelScreen) {
         return;
      }
      NeverConnectingScreen conn = NeverConnectingScreen.getInstance();
      if (conn != null && conn.isEnabled() && NeverConnectingScreen.isTargetScreen(instance)) {
         conn.renderBackdrop(instance, context);
         return;
      }
      original.call(new Object[]{instance, context, mouseX, mouseY, delta});
   }

   @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
   private void settingsForMenuScreen(GuiGraphics context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
      Screen self = (Screen)(Object)this;
      if (self instanceof MenuScreen || self instanceof NeverTitleScreen || self instanceof NeverPauseScreen || self instanceof SprayWheelScreen) {
         ci.cancel();
         return;
      }
      NeverConnectingScreen conn = NeverConnectingScreen.getInstance();
      if (conn != null && conn.isEnabled() && NeverConnectingScreen.isTargetScreen(self)) {
         conn.renderBackdrop(self, context);
         ci.cancel();
         return;
      }
      SmoothUI smoothUI = SmoothUI.getInstance();
      if (smoothUI != null && smoothUI.isEnabled()) {
         smoothUI.onRenderBackgroundHead(self, context, mouseX, mouseY, delta, ci);
      }
   }

   @Inject(method = "renderWithTooltipAndSubtitles", at = @At("RETURN"))
   private void never$renderShulkerPreview(GuiGraphics context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
      Screen self = (Screen)(Object)this;
      SmoothUI smoothUI = SmoothUI.getInstance();
      if (smoothUI != null) {
         smoothUI.onRenderScreenEnd(self, context);
      }
      if (self instanceof AbstractContainerScreen<?> container) {
         Slot hovered = ((ContainerScreenAccessor)container).never$getHoveredSlot();
         if (hovered != null && hovered.hasItem()) {
            ShulkerViewer viewer = ShulkerViewer.getInstance();
            if (viewer != null) {
               viewer.renderPreview(context, hovered.getItem(), mouseX, mouseY);
            }
         }
      }
   }
}
