package dev.nevervisuals.implement.features.draggables;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.render.ModernHudStyle;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.menu.styled.UiIcons;

public class CombatTimer extends AbstractDraggable {
   public CombatTimer() {
      super("CombatTimer", 260, 14, 132, 28, true);
   }

   @Override
   public boolean visible() {
      dev.nevervisuals.implement.features.modules.hud.CombatTimer mod = dev.nevervisuals.implement.features.modules.hud.CombatTimer.getInstance();
      return (mod != null && mod.isTimerActive()) || PlayerIntersectionUtil.isChatOrMenu(mc.screen);
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      dev.nevervisuals.implement.features.modules.hud.CombatTimer mod = dev.nevervisuals.implement.features.modules.hud.CombatTimer.getInstance();
      boolean active = mod != null && mod.isTimerActive();
      float rem = active ? mod.getRemainingSeconds() : 18.4F;
      float progress = active ? mod.getProgress() : 0.62F;

      int barColor = rem <= 3.0F ? 0xFF4ADE80 : (rem <= 10.0F ? 0xFFFFB84D : 0xFFFF5A5A);
      boolean compact = ModernHudStyle.active();
      float w = compact ? 124.0F : 132.0F;
      float h = compact ? 26.0F : 28.0F;
      this.setWidth(Math.round(w));
      this.setHeight(Math.round(h));

      Matrix3x2fStack matrix = context.pose();
      float x = this.getX();
      float y = this.getY();
      HudStyleRenderer.drawPanel(matrix, x, y, w, h, HudStyleRenderer.getDefaultRound());

      // Left icon chip
      float chipSize = compact ? 15.0F : 16.0F;
      float chipX = x + 6.0F;
      float chipY = y + (h - chipSize) * 0.5F;
      rectangle.render(
         ShapeProperties.create(matrix, chipX, chipY, chipSize, chipSize)
            .round(4.5F)
            .color(ColorUtil.multAlpha(barColor, 0.22F))
            .build()
      );
      float icoSize = chipSize - 6.0F;
      HudStyleRenderer.drawIcon(matrix, UiIcons.NAV_COMBAT, chipX + 3.0F, chipY + 3.0F, icoSize, icoSize, barColor);

      float tx = chipX + chipSize + 6.5F;
      float right = x + w - 7.0F;
      float contentW = Math.max(20.0F, right - tx);

      FontRenderer titleFont = Fonts.getSize(compact ? 11 : 12, Fonts.Type.INTER_BOLD);
      FontRenderer timeFont = Fonts.getSize(compact ? 11 : 12, Fonts.Type.INTER_BOLD);
      String title = compact ? "КТ" : "Режим боя";
      String timeLabel = String.format(Locale.US, "%.1fс", Math.max(0.0F, rem));
      float rowY = y + (compact ? 4.5F : 5.0F);
      titleFont.drawLeftInRow(matrix, title, tx, rowY, 10.0F, HudStyleRenderer.getTextColor());
      float timeW = timeFont.getStringWidth(timeLabel);
      timeFont.drawLeftInRow(matrix, timeLabel, right - timeW, rowY, 10.0F, barColor);

      // Bottom progress bar
      float barH = 3.6F;
      float barY = y + h - barH - (compact ? 5.0F : 5.5F);
      float barR = barH * 0.5F;
      rectangle.render(ShapeProperties.create(matrix, tx, barY, contentW, barH).round(barR).color(ModernHudStyle.BAR_TRACK).build());
      float fillW = contentW * Mth.clamp(progress, 0.0F, 1.0F);
      if (fillW > 0.5F) {
         rectangle.render(ShapeProperties.create(matrix, tx, barY, Math.max(barH, fillW), barH).round(barR).color(barColor).build());
      }
   }
}
