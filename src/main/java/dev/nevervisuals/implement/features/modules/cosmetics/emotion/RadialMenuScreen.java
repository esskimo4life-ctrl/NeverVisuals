package dev.nevervisuals.implement.features.modules.cosmetics.emotion;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * 8-slot quick radial emote wheel (ported from LexoraVisuals RadialMenuScreen).
 */
public class RadialMenuScreen extends Screen {
   private final Screen parent;

   public RadialMenuScreen(Screen parent) {
      super(Component.literal("Emote Wheel"));
      this.parent = parent;
   }

   @Override
   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      g.fill(0, 0, this.width, this.height, 0x880A0B10);
      int cx = this.width / 2;
      int cy = this.height / 2;
      int r = Math.min(92, Math.min(this.width, this.height) / 3);
      List<String> slots = EmotionManager.getWheelSlots();

      g.drawCenteredString(this.font, "Выберите эмоцию (центр — стоп)", cx, cy - r - 28, 0xFFF4F4F7);
      for (int i = 0; i < Math.min(8, slots.size()); i++) {
         double ang = (i * Math.PI * 2.0) / 8.0 - Math.PI * 0.5;
         int bx = cx + (int)Math.round(Math.cos(ang) * r) - 42;
         int by = cy + (int)Math.round(Math.sin(ang) * r) - 10;
         boolean hov = mouseX >= bx && mouseX <= bx + 84 && mouseY >= by && mouseY <= by + 20;
         g.fill(bx, by, bx + 84, by + 20, hov ? 0xDD2A3550 : 0xCC12141E);
         g.drawCenteredString(this.font, slots.get(i), bx + 42, by + 6, hov ? 0xFF38BDF8 : 0xFFE2E6F0);
      }
      boolean stopHov = Math.hypot(mouseX - cx, mouseY - cy) < 26;
      g.fill(cx - 24, cy - 10, cx + 24, cy + 10, stopHov ? 0xDD7A2028 : 0xCC1A1C28);
      g.drawCenteredString(this.font, "STOP", cx, cy - 4, 0xFFFFFFFF);
      super.render(g, mouseX, mouseY, partialTick);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      int cx = this.width / 2;
      int cy = this.height / 2;
      int r = Math.min(92, Math.min(this.width, this.height) / 3);
      if (Math.hypot(event.x() - cx, event.y() - cy) < 26) {
         EmotionManager.stop();
         this.onClose();
         return true;
      }
      List<String> slots = EmotionManager.getWheelSlots();
      for (int i = 0; i < Math.min(8, slots.size()); i++) {
         double ang = (i * Math.PI * 2.0) / 8.0 - Math.PI * 0.5;
         int bx = cx + (int)Math.round(Math.cos(ang) * r) - 42;
         int by = cy + (int)Math.round(Math.sin(ang) * r) - 10;
         if (event.x() >= bx && event.x() <= bx + 84 && event.y() >= by && event.y() <= by + 20) {
            EmotionManager.play(slots.get(i), true);
            this.onClose();
            return true;
         }
      }
      return super.mouseClicked(event, doubleClick);
   }

   @Override
   public void onClose() {
      if (this.minecraft != null) this.minecraft.setScreen(this.parent);
   }
}
