package dev.nevervisuals.implement.features.modules.cosmetics.figura;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Gallery screen for the 17 bundled Figura avatars (auto-extracted to figura/avatars/).
 */
public class FiguraScreen extends Screen {
   private final Screen parent;
   private final FiguraManager mgr = FiguraManager.getInstance();

   public FiguraScreen(Screen parent) {
      super(Component.literal("Figura Avatars (17)"));
      this.parent = parent;
      this.mgr.init();
   }

   @Override
   protected void init() {
      this.clearWidgets();
      int cx = this.width / 2;
      List<FiguraManager.AvatarEntry> list = this.mgr.getAvatars();
      String equipped = this.mgr.getEquippedAvatarId();

      for (int i = 0; i < list.size() && i < 18; i++) {
         FiguraManager.AvatarEntry e = list.get(i);
         int col = i % 3;
         int row = i / 3;
         int bx = cx - 165 + col * 112;
         int by = 48 + row * 24;
         boolean isEq = e.id().equalsIgnoreCase(equipped);
         String label = (isEq ? "§a✓ " : "") + (e.name().length() > 13 ? e.name().substring(0, 12) + "…" : e.name());
         this.addRenderableWidget(Button.builder(Component.literal(label), b -> {
            if (isEq) mgr.clearAvatar();
            else mgr.equipAvatar(e.id());
            init();
         }).bounds(bx, by, 108, 20).build());
      }

      int botY = this.height - 30;
      this.addRenderableWidget(Button.builder(Component.literal("Обновить"), b -> {
         mgr.scanAvatars();
         init();
      }).bounds(cx - 125, botY, 76, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Снять"), b -> {
         mgr.clearAvatar();
         init();
      }).bounds(cx - 43, botY, 64, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Закрыть"), b -> this.onClose())
         .bounds(cx + 27, botY, 80, 20).build());
   }

   @Override
   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      g.fill(0, 0, this.width, this.height, 0xBB0A0B10);
      int cx = this.width / 2;
      g.drawCenteredString(this.font, "§bFigura Avatars §7(" + this.mgr.getAvatars().size() + " шт. в figura/avatars)", cx, 14, 0xFFF4F4F7);
      if (!this.mgr.isFiguraApiAvailable()) {
         g.drawCenteredString(this.font, "§eУстановите мод Figura для 3D отображения в игре (17 аватаров уже распакованы)", cx, 29, 0xFFFFD166);
      } else {
         g.drawCenteredString(this.font, "§aFigura API подключён • Выбран: " + (this.mgr.getEquippedAvatarId().isEmpty() ? "нет" : this.mgr.getEquippedAvatarId()), cx, 29, 0xFF7BE88C);
      }
      super.render(g, mouseX, mouseY, partialTick);
   }

   @Override
   public void onClose() {
      if (this.minecraft != null) this.minecraft.setScreen(this.parent);
   }
}
