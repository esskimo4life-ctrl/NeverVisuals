package dev.nevervisuals.implement.features.modules.cosmetics.emotion;

import com.mojang.blaze3d.textures.FilterMode;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.render.compat.GuiTextureRenderer;
import dev.nevervisuals.implement.features.modules.cosmetics.EmoteEditor;
import dev.nevervisuals.implement.menu.styled.NeverStyledScreen;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

/**
 * Theme-synced 8-slot radial emote wheel with PNG icons and center STOP disc.
 */
public class RadialMenuScreen extends NeverStyledScreen {
   public RadialMenuScreen(Screen parent) {
      super(parent, "Emote Wheel");
   }

   @Override
   protected void renderStyled(GuiGraphics g, UiPalette p, int mouseX, int mouseY, float partialTick) {
      Object m = g.pose();
      float cx = this.width * 0.5F;
      float cy = this.height * 0.5F;
      float r = Math.min(106.0F, Math.min(this.width, this.height) * 0.34F);

      // Subtle outer ring backdrop
      rectangle.render(
         ShapeProperties.create(m, cx - (r + 36.0F), cy - (r + 36.0F), (r + 36.0F) * 2.0F, (r + 36.0F) * 2.0F)
            .round(r + 36.0F)
            .thickness(0.85F)
            .outlineColor(UiPalette.withAlpha(p.accent, 0.25F))
            .color(UiPalette.withAlpha(0xFF0C0D12, 0.48F))
            .build()
      );

      FontRenderer titleF = Fonts.getSize(13, Fonts.Type.INTER_BOLD);
      String title = "Колесо эмоций";
      titleF.drawCenteredInRow(m, title, cx - 100.0F, cy - r - 64.0F, 200.0F, 18.0F, p.textPrimary);

      List<String> slots = EmotionManager.getWheelSlots();
      EmoteEditor mod = EmoteEditor.getInstance();
      boolean tp = mod == null || mod.thirdPersonOnEmote.isValue();
      FontRenderer slotF = Fonts.getSize(10, Fonts.Type.INTER_BOLD);

      for (int i = 0; i < Math.min(8, slots.size()); i++) {
         String id = slots.get(i);
         double ang = (i * Math.PI * 2.0) / 8.0 - Math.PI * 0.5;
         float bx = cx + (float)Math.cos(ang) * r - 44.0F;
         float by = cy + (float)Math.sin(ang) * r - 18.0F;
         float bw = 88.0F;
         float bh = 36.0F;
         boolean hov = this.isHovered(bx, by, bw, bh);
         boolean active = EmotionManager.isPlaying() && EmotionManager.getActive() != null && EmotionManager.getActive().id.equals(id);

         p.drawCard(m, bx, by, bw, bh, active, hov);
         if (id != null && !id.isEmpty()) {
            Identifier icon = Identifier.fromNamespaceAndPath("nevervisuals", "textures/emotes/" + id + ".png");
            GuiTextureRenderer.draw(m, icon, bx + 6.0F, by + 6.0F, 24.0F, 24.0F, 0, 0, 1, 1, 0xFFFFFFFF, 5.0F, FilterMode.LINEAR);
            String label = findName(id);
            slotF.drawStringWithScroll(m, label, bx + 34.0F, by + 13.0F, bw - 40.0F, hov || active ? p.accent : p.textPrimary);
         } else {
            slotF.drawCenteredInRow(m, "Пусто", bx, by, bw, bh, p.textMuted);
         }

         final String playId = id;
         this.registerHit(bx, by, bw, bh, () -> {
            if (playId != null && !playId.isEmpty()) {
               EmotionManager.play(playId, tp);
            }
            this.onClose();
         });
      }

      // Center STOP circle
      float stopD = 54.0F;
      float sx = cx - stopD * 0.5F;
      float sy = cy - stopD * 0.5F;
      boolean stopHov = Math.hypot(mouseX - cx, mouseY - cy) <= stopD * 0.5F;
      rectangle.render(
         ShapeProperties.create(m, sx, sy, stopD, stopD)
            .round(stopD * 0.5F)
            .thickness(1.0F)
            .outlineColor(stopHov ? 0xDDFF5A65 : UiPalette.withAlpha(p.accent, 0.45F))
            .color(stopHov ? 0x48FF4E5A : p.cardBg)
            .build()
      );
      UiPalette.drawIcon(m, UiIcons.OUTLINE_CLOSE, cx - 5.5F, cy - 11.0F, 11.0F, 11.0F, stopHov ? 0xFFFF8888 : p.textSecondary);
      Fonts.getSize(9, Fonts.Type.INTER_BOLD).drawCenteredInRow(m, "СТОП", sx, cy + 4.0F, stopD, 12.0F, stopHov ? 0xFFFFB2B8 : p.textSecondary);
      this.registerHit(sx, sy, stopD, stopD, () -> {
         EmotionManager.stop();
         this.onClose();
      });

      // Footer button to open full editor
      this.drawPillButton(m, p, cx - 56.0F, cy + r + 44.0F, 112.0F, 20.0F, "Открыть редактор", false, false, () -> {
         if (this.minecraft != null) this.minecraft.setScreen(new EmoteEditorScreen(this.parent));
      });
   }

   private static String findName(String id) {
      for (EmoteRegistry.EmoteEntry e : EmoteRegistry.getAll()) {
         if (e.id().equals(id)) {
            return e.name();
         }
      }
      return id;
   }
}
