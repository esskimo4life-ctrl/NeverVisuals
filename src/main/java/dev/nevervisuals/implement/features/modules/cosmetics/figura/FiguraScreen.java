package dev.nevervisuals.implement.features.modules.cosmetics.figura;

import com.mojang.blaze3d.textures.FilterMode;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.render.compat.GuiTextureRenderer;
import dev.nevervisuals.implement.features.modules.cosmetics.Figura;
import dev.nevervisuals.implement.menu.styled.NeverStyledScreen;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Theme-synced 3D Avatar Gallery (16 native Blockbench .bbmodel avatars with thumbnails).
 */
public class FiguraScreen extends NeverStyledScreen {
   private final FiguraManager mgr = FiguraManager.getInstance();
   private float scroll = 0.0F;
   private float maxScroll = 0.0F;

   public FiguraScreen(Screen parent) {
      super(parent, "Figura Avatars");
      this.mgr.init();
   }

   @Override
   protected void renderStyled(GuiGraphics g, UiPalette p, int mouseX, int mouseY, float partialTick) {
      this.computeWindow(540.0F, 340.0F);
      Object m = g.pose();
      List<FiguraManager.AvatarEntry> list = this.mgr.getAvatars();
      String equipped = this.mgr.getEquippedAvatarId();
      BbModelAvatar active = this.mgr.getActiveBbModel();
      String sub = active != null
         ? "Надет 3D аватар: " + active.id + " (" + active.totalQuads + " полигонов)"
         : "Встроенный 3D рендер · " + list.size() + " моделей готово";
      this.drawWindowShell(m, p, "3D Модели (Figura)", sub, UiIcons.NEVER_LOGO);

      float pad = 10.0F;
      float ix = this.winX + pad;
      float innerW = this.winW - pad * 2.0F;
      float gridY = this.winY + 46.0F;
      float footerH = 30.0F;
      float viewH = (this.winY + this.winH - footerH - 4.0F) - gridY;

      int cols = 3;
      float gap = 7.0F;
      float cardW = (innerW - gap * (cols - 1)) / cols;
      float cardH = 54.0F;
      int rows = (list.size() + cols - 1) / cols;
      this.maxScroll = Math.max(0.0F, rows * (cardH + gap) - viewH + 4.0F);
      this.scroll = Mth.clamp(this.scroll, 0.0F, this.maxScroll);

      FontRenderer nameF = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      FontRenderer subF = Fonts.getSize(9, Fonts.Type.INTER_DEFAULT);
      FontRenderer badgeF = Fonts.getSize(8, Fonts.Type.INTER_BOLD);

      this.pushScissor(m, ix - 1.0F, gridY, innerW + 2.0F, viewH);
      for (int i = 0; i < list.size(); i++) {
         FiguraManager.AvatarEntry e = list.get(i);
         int col = i % cols;
         int row = i / cols;
         float cx = ix + col * (cardW + gap);
         float cy = gridY + row * (cardH + gap) - this.scroll;
         if (cy + cardH < gridY - 4.0F || cy > gridY + viewH + 4.0F) {
            continue;
         }
         boolean isEq = e.id().equalsIgnoreCase(equipped);
         boolean hov = this.isHovered(cx, cy, cardW, cardH) && mouseY >= gridY && mouseY <= gridY + viewH;
         p.drawCard(m, cx, cy, cardW, cardH, isEq, hov);

         // Avatar thumbnail square
         float th = 40.0F;
         float tx = cx + 7.0F;
         float ty = cy + (cardH - th) * 0.5F;
         rectangle.render(
            ShapeProperties.create(m, tx, ty, th, th)
               .round(7.0F)
               .thickness(0.65F)
               .outlineColor(isEq ? p.accent : p.ctrlBorder)
               .color(0x38000000)
               .build()
         );
         Identifier thumb = this.mgr.getThumbnail(e);
         if (thumb != null) {
            GuiTextureRenderer.draw(m, thumb, tx + 1.0F, ty + 1.0F, th - 2.0F, th - 2.0F, 0, 0, 1, 1, 0xFFFFFFFF, 6.0F, FilterMode.LINEAR);
         } else {
            UiPalette.drawIcon(m, UiIcons.NEVER_LOGO, tx + 11.0F, ty + 11.0F, 18.0F, 18.0F, p.accent);
         }

         float infoX = tx + th + 8.0F;
         float infoW = Math.max(20.0F, cardW - th - 22.0F);
         nameF.drawStringWithScroll(m, e.name(), infoX, cy + 10.0F, infoW, isEq ? p.accent : p.textPrimary);
         subF.drawStringWithScroll(m, e.author(), infoX, cy + 23.0F, infoW, p.textMuted);

         String badge = isEq ? "НАДЕТ" : (e.hasBbModel() ? "3D READY" : "PACK");
         int badgeCol = isEq ? p.accent : (e.hasBbModel() ? 0xFF4ADE80 : p.textMuted);
         float bw = badgeF.getStringWidth(badge) + 8.0F;
         rectangle.render(
            ShapeProperties.create(m, infoX, cy + 35.0F, bw, 11.5F)
               .round(3.5F)
               .color(UiPalette.withAlpha(badgeCol, 0.20F))
               .build()
         );
         badgeF.drawCenteredInRow(m, badge, infoX, cy + 35.0F, bw, 11.5F, badgeCol);

         if (mouseY >= gridY && mouseY <= gridY + viewH) {
            this.registerHit(cx, cy, cardW, cardH, () -> {
               if (isEq) {
                  this.mgr.clearAvatar();
               } else {
                  Figura mod = Figura.getInstance();
                  if (mod != null && !mod.isEnabled()) {
                     mod.setState(true);
                  }
                  this.mgr.equipAvatar(e.id());
               }
            });
         }
      }
      this.popScissor();

      // Footer bar
      float fy = this.winY + this.winH - footerH;
      rectangle.render(ShapeProperties.create(m, ix, fy, innerW, 0.65F).color(p.divider).build());
      float by = fy + 6.0F;
      this.drawPillButton(m, p, ix, by, 80.0F, 19.0F, "Обновить", false, false, this.mgr::scanAvatars);
      this.drawPillButton(m, p, ix + 86.0F, by, 72.0F, 19.0F, "Снять", false, true, this.mgr::clearAvatar);
      this.drawPillButton(m, p, ix + innerW - 76.0F, by, 76.0F, 19.0F, "Готово", true, false, this::onClose);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double hx, double vy) {
      this.scroll = Mth.clamp(this.scroll - (float)vy * 28.0F, 0.0F, this.maxScroll);
      return true;
   }
}
