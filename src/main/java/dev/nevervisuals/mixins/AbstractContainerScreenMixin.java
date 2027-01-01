package dev.nevervisuals.mixins;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.implement.features.modules.client.AuctionHelper;
import dev.nevervisuals.implement.features.modules.client.AuctionPrices;
import dev.nevervisuals.implement.features.modules.client.ItemScroller;
import dev.nevervisuals.implement.features.modules.visuals.SmoothUI;
import dev.nevervisuals.mixins.accessor.ContainerScreenAccessor;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
   @Shadow
   protected Slot hoveredSlot;
   @Shadow
   protected int leftPos;
   @Shadow
   protected int topPos;
   @Shadow
   protected int imageWidth;

   @Unique
   private long never$lastScroll;

   @Shadow
   protected abstract void slotClicked(Slot slot, int slotId, int mouseButton, ClickType containerInput);

   @Inject(
      method = "renderSlot(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/inventory/Slot;II)V",
      at = @At("HEAD")
   )
   private void onExtractSlot(GuiGraphics context, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
      SmoothUI smoothUI = SmoothUI.getInstance();
      if (smoothUI != null && smoothUI.isEnabled()) {
         smoothUI.onRenderSlot((AbstractContainerScreen<?>)(Object)this, context, slot, slot.x, slot.y);
      }
      AuctionHelper helper = AuctionHelper.getInstance();
      if (helper != null && helper.isEnabled()) {
         helper.renderSlotHighlight((AbstractContainerScreen<?>)(Object)this, context, slot, slot.x, slot.y);
      }
   }

   @Inject(method = "getTooltipFromContainerItem", at = @At("RETURN"), cancellable = true)
   private void never$auctionPricesTooltip(ItemStack stack, CallbackInfoReturnable<List<Component>> cir) {
      List<Component> current = cir.getReturnValue();
      boolean changed = false;
      AuctionPrices prices = AuctionPrices.getInstance();
      if (prices != null && prices.isEnabled()) {
         List<Component> updated = prices.decorateTooltip((AbstractContainerScreen<?>)(Object)this, stack, current);
         if (updated != current) {
            current = updated;
            changed = true;
         }
      }
      AuctionHelper helper = AuctionHelper.getInstance();
      if (helper != null && helper.isEnabled()) {
         List<Component> updated = helper.decorateTooltip((AbstractContainerScreen<?>)(Object)this, stack, current);
         if (updated != current) {
            current = updated;
            changed = true;
         }
      }
      if (changed) {
         cir.setReturnValue(current);
      }
   }

   @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
   private void never$auctionQuickSearch(MouseButtonEvent mouseButtonEvent, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
      if (mouseButtonEvent.button() == 2 && this.hoveredSlot != null) {
         AuctionHelper helper = AuctionHelper.getInstance();
         if (helper != null && helper.tryQuickSearch(this.hoveredSlot)) {
            cir.setReturnValue(true);
         }
      }
   }

   @Inject(method = "render", at = @At("RETURN"))
   private void never$scrollItems(GuiGraphics context, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
      AbstractContainerScreen<?> self = (AbstractContainerScreen<?>)(Object)this;
      SmoothUI smoothUI = SmoothUI.getInstance();
      if (smoothUI != null) {
         smoothUI.onRenderContainerEnd(
            self,
            context,
            this.leftPos,
            this.topPos,
            this.imageWidth,
            ((ContainerScreenAccessor)self).never$getImageHeight(),
            mouseX,
            mouseY
         );
      }
      AuctionHelper helper = AuctionHelper.getInstance();
      if (helper != null && helper.isEnabled()) {
         helper.renderBestBanner(self, context, this.leftPos, this.topPos, this.imageWidth);
      }
      AuctionPrices prices = AuctionPrices.getInstance();
      if (prices != null && prices.isEnabled()) {
         prices.scanScreen((AbstractContainerScreen<?>)(Object)this);
      }
      ItemScroller scroller = ItemScroller.getInstance();
      if (scroller == null || !scroller.isEnabled() || this.hoveredSlot == null || !this.hoveredSlot.hasItem()) {
         return;
      }
      long windowHandle = Minecraft.getInstance().getWindow().handle();
      if (GLFW.glfwGetMouseButton(windowHandle, 0) == 1
         && (GLFW.glfwGetKey(windowHandle, 340) == 1 || GLFW.glfwGetKey(windowHandle, 344) == 1)) {
         long delayMs = Math.round(scroller.delay.getValue() * 10.0F);
         long now = System.currentTimeMillis();
         if (now - this.never$lastScroll >= delayMs) {
            this.slotClicked(this.hoveredSlot, this.hoveredSlot.index, 0, ClickType.QUICK_MOVE);
            this.never$lastScroll = now;
         }
      }
   }

   @Inject(method = "mouseDragged", at = @At("HEAD"))
   private void never$dragItems(MouseButtonEvent mouseButtonEvent, double dragX, double dragY, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
      ItemScroller scroller = ItemScroller.getInstance();
      if (scroller != null && scroller.isEnabled() && mouseButtonEvent.button() == 0 && mouseButtonEvent.hasShiftDown()) {
         AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>)(Object)this;
         double x = mouseButtonEvent.x() - this.leftPos;
         double y = mouseButtonEvent.y() - this.topPos;
         Slot hovered = null;
         for (Slot slot : screen.getMenu().slots) {
            if (slot.isActive() && x >= slot.x - 1 && x < slot.x + 17 && y >= slot.y - 1 && y < slot.y + 17) {
               hovered = slot;
               break;
            }
         }
         if (hovered != null && hovered.hasItem()) {
            long delayMs = Math.round(scroller.delay.getValue() * 10.0F);
            long now = System.currentTimeMillis();
            if (now - this.never$lastScroll >= delayMs) {
               this.slotClicked(hovered, hovered.index, 0, ClickType.QUICK_MOVE);
               this.never$lastScroll = now;
            }
            cir.setReturnValue(true);
         }
      }
   }
}
