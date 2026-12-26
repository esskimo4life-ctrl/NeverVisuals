package dev.nevervisuals.mixins;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.core.Main;

@Mixin(ChatScreen.class)
public class ChatScreenMixin extends Screen implements QuickImports {
   @Unique
   List<AbstractDraggable> draggable = Main.getInstance().getDraggableRepository().draggable();

   protected ChatScreenMixin() {
      super(Component.empty());
   }

   @Inject(method = "render", at = @At("HEAD"))
   private void onRender(GuiGraphics context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
      AbstractDraggable active = null;
      AbstractDraggable hovered = null;

      for (AbstractDraggable drag : this.draggable) {
         if (drag.canDraw(drag)) {
            if (drag.isDragging() || drag.isResizing()) {
               active = drag;
            } else if (drag.isCanDrag() && mouseX >= drag.getRenderX() && mouseX <= drag.getRenderX() + drag.getRenderWidth()
               && mouseY >= drag.getRenderY() && mouseY <= drag.getRenderY() + drag.getRenderHeight()) {
               hovered = drag;
            }
         }
      }

      if (active != null) {
         active.render(context, mouseX, mouseY, delta);
      } else if (hovered != null) {
         float rx = hovered.getRenderX();
         float ry = hovered.getRenderY();
         float rw = hovered.getRenderWidth();
         float rh = hovered.getRenderHeight();
         int hl = 0x9900F0FF;
         dev.nevervisuals.base.util.render.Render2DUtil.drawQuad(rx - 0.5F, ry - 0.5F, rw + 1.0F, 1.0F, hl);
         dev.nevervisuals.base.util.render.Render2DUtil.drawQuad(rx - 0.5F, ry + rh - 0.5F, rw + 1.0F, 1.0F, hl);
         dev.nevervisuals.base.util.render.Render2DUtil.drawQuad(rx - 0.5F, ry, 1.0F, rh, hl);
         dev.nevervisuals.base.util.render.Render2DUtil.drawQuad(rx + rw - 0.5F, ry, 1.0F, rh, hl);
      }
   }

   @Inject(method = "mouseClicked", at = @At("TAIL"))
   private void onMouseClicked(MouseButtonEvent click, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
      for (int i = this.draggable.size() - 1; i >= 0; i--) {
         AbstractDraggable drag = this.draggable.get(i);
         if (drag.canDraw(drag) && drag.mouseClicked(click.x(), click.y(), click.button())) {
            break;
         }
      }
   }

   public boolean mouseReleased(MouseButtonEvent click) {
      for (AbstractDraggable drag : this.draggable) {
         drag.mouseReleased(click.x(), click.y(), click.button());
      }

      return super.mouseReleased(click);
   }
}
