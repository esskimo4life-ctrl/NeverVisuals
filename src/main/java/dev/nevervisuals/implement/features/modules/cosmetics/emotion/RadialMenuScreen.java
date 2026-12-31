package dev.nevervisuals.implement.features.modules.cosmetics.emotion;

import com.mojang.blaze3d.textures.FilterMode;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.render.compat.GuiTextureRenderer;
import dev.nevervisuals.implement.features.modules.cosmetics.EmoteEditor;
import dev.nevervisuals.implement.menu.styled.NeverStyledScreen;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/**
 * Responsive theme-synced 8-slot radial emote wheel with PNG icons, 1-8 hotkeys, and center STOP disc.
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
      float minDim = Math.min(this.width, this.height);
      float r = Mth.clamp(minDim * 0.34F, 72.0F, 112.0F);
      float bw = Mth.clamp(r * 0.78F, 64.0F, 88.0F);
      float bh = Mth.clamp(r * 0.30F, 26.0F, 34.0F);
      float bgRad = r + Math.max(bw * 0.5F, bh * 0.5F) * 0.65F;

      // Subtle outer ring backdrop
      rectangle.render(
         ShapeProperties.create(m, cx - bgRad, cy - bgRad, bgRad * 2.0F, bgRad * 2.0F)
            .round(bgRad)
            .thickness(0.85F)
            .outlineColor(UiPalette.withAlpha(p.accent, 0.25F))
            .color(UiPalette.withAlpha(0xFF0C0D12, 0.52F))
            .build()
      );

      FontRenderer titleF = Fonts.getSize(13, Fonts.Type.INTER_BOLD);
      float titleY = Math.max(8.0F, cy - r - bh * 0.5F - 24.0F);
      titleF.drawCenteredInRow(m, "Колесо эмоций (1–8)", cx - 120.0F, titleY, 240.0F, 18.0F, p.textPrimary);

      List<String> slots = EmotionManager.getWheelSlots();
      EmoteEditor mod = EmoteEditor.getInstance();
      boolean tp = mod == null || mod.thirdPersonOnEmote.isValue();
      FontRenderer slotF = Fonts.getSize(9, Fonts.Type.INTER_BOLD);
      FontRenderer numF = Fonts.getSize(8, Fonts.Type.INTER_BOLD);

      for (int i = 0; i < 8; i++) {
         String id = i < slots.size() ? slots.get(i) : "";
         double ang = (i * Math.PI * 2.0) / 8.0 - Math.PI * 0.5;
         float bx = cx + (float)Math.cos(ang) * r - bw * 0.5F;
         float by = cy + (float)Math.sin(ang) * r - bh * 0.5F;
         boolean hov = this.isHovered(bx, by, bw, bh);
         boolean active = EmotionManager.isPlaying() && EmotionManager.getActive() != null && EmotionManager.getActive().id.equals(id);

         p.drawCard(m, bx, by, bw, bh, active, hov);

         // Compact slot number badge (1..8)
         rectangle.render(
            ShapeProperties.create(m, bx - 3.0F, by - 3.0F, 11.0F, 11.0F)
               .round(3.5F)
               .color(active || hov ? p.accent : 0xCC181A22)
               .build()
         );
         numF.drawCenteredInRow(m, String.valueOf(i + 1), bx - 3.0F, by - 3.0F, 11.0F, 11.0F, active || hov ? UiPalette.contrastText(p.accent) : 0xFFE2E2EE);

         if (id != null && !id.isEmpty()) {
            float icS = Math.max(16.0F, bh - 10.0F);
            Identifier icon = Identifier.fromNamespaceAndPath("nevervisuals", "textures/emotes/" + id + ".png");
            GuiTextureRenderer.draw(m, icon, bx + 5.0F, by + (bh - icS) * 0.5F, icS, icS, 0, 0, 1, 1, 0xFFFFFFFF, 4.0F, FilterMode.LINEAR);
            String label = findName(id);
            slotF.drawStringWithScroll(m, label, bx + 8.0F + icS, by + (bh - 9.0F) * 0.5F, Math.max(16.0F, bw - icS - 13.0F), hov || active ? p.accent : p.textPrimary);
         } else {
            slotF.drawCenteredInRow(m, "Пусто", bx + 6.0F, by, bw - 8.0F, bh, p.textMuted);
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
      float stopD = Mth.clamp(r * 0.48F, 42.0F, 54.0F);
      float sx = cx - stopD * 0.5F;
      float sy = cy - stopD * 0.5F;
      boolean stopHov = Math.hypot(mouseX - cx, mouseY - cy) <= stopD * 0.5F;
      rectangle.render(
         ShapeProperties.create(m, sx, sy, stopD, stopD)
            .round(stopD * 0.5F)
            .thickness(1.0F)
            .outlineColor(stopHov ? 0xDDFF5A65 : ColorUtil.multAlpha(p.accent, 0.45F))
            .color(stopHov ? 0x48FF4E5A : p.cardBg)
            .build()
      );
      UiPalette.drawIcon(m, UiIcons.OUTLINE_CLOSE, cx - 5.0F, cy - 10.0F, 10.0F, 10.0F, stopHov ? 0xFFFF8888 : p.textSecondary);
      Fonts.getSize(8, Fonts.Type.INTER_BOLD).drawCenteredInRow(m, "СТОП", sx, cy + 3.5F, stopD, 11.0F, stopHov ? 0xFFFFB2B8 : p.textSecondary);
      this.registerHit(sx, sy, stopD, stopD, () -> {
         EmotionManager.stop();
         this.onClose();
      });

      // Footer button clamped cleanly inside screen bounds
      float footerY = Math.min(this.height - 26.0F, cy + r + bh * 0.5F + 10.0F);
      this.drawPillButton(m, p, cx - 58.0F, footerY, 116.0F, 20.0F, "Открыть редактор", false, false, () -> {
         if (this.minecraft != null) this.minecraft.setScreen(new EmoteEditorScreen(this.parent));
      });
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      int code = event.input();
      if (code >= GLFW.GLFW_KEY_1 && code <= GLFW.GLFW_KEY_8) {
         int idx = code - GLFW.GLFW_KEY_1;
         List<String> slots = EmotionManager.getWheelSlots();
         if (idx < slots.size()) {
            String id = slots.get(idx);
            if (id != null && !id.isEmpty()) {
               EmoteEditor mod = EmoteEditor.getInstance();
               EmotionManager.play(id, mod == null || mod.thirdPersonOnEmote.isValue());
            }
         }
         this.onClose();
         return true;
      }
      return super.keyPressed(event);
   }

   private static String findName(String id) {
      for (EmoteRegistry.EmoteEntry e : EmoteRegistry.getAll()) {
         if (e.id().equals(id)) {
            return e.name().replaceAll("\\s*\\([^)]*\\)\\s*", " ").trim();
         }
      }
      return id;
   }
}
