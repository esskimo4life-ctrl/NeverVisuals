package dev.nevervisuals.implement.features.draggables;

import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix3x2fStack;

/**
 * Unified modern Combat Stats HUD (identical layout across Static & Liquid Glass).
 */
public class CombatInfo extends AbstractDraggable {
   private record StatRow(String label, String value, int valueColor) {
   }

   private final List<StatRow> rows = new ArrayList<>(6);

   public CombatInfo() {
      super("CombatInfo", 12, 200, 142, 84, true);
   }

   @Override
   public void tick() {
      this.rows.clear();
      dev.nevervisuals.implement.features.modules.hud.CombatInfo mod = dev.nevervisuals.implement.features.modules.hud.CombatInfo.getInstance();
      if (mod == null) {
         return;
      }
      int txt = HudStyleRenderer.getTextColor();
      int acc = HudStyleRenderer.getAccentColor();

      if (mod.metrics.isSelected("K/D")) {
         this.rows.add(new StatRow("Kills / Deaths", mod.getKills() + " / " + mod.getDeaths() + String.format(Locale.US, " (%.2f)", mod.getKdRatio()), acc));
      }
      if (mod.metrics.isSelected("Streak")) {
         this.rows.add(new StatRow("Streak", mod.getStreak() + " (Best " + mod.getBestStreak() + ")", acc));
      }
      if (mod.metrics.isSelected("Hits/Crits")) {
         this.rows.add(new StatRow("Hits / Crits", mod.getHits() + " / " + mod.getCrits() + " (" + mod.getCritPercent() + "%)", txt));
      }
      if (mod.metrics.isSelected("Damage")) {
         this.rows.add(new StatRow("Damage", String.format(Locale.US, "%.1f HP", mod.getDamageDealt()), txt));
      }
      if (mod.metrics.isSelected("Session Time")) {
         this.rows.add(new StatRow("Session", mod.getSessionDuration(), HudStyleRenderer.getSubTextColor()));
      }
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      dev.nevervisuals.implement.features.modules.hud.CombatInfo mod = dev.nevervisuals.implement.features.modules.hud.CombatInfo.getInstance();
      if (mod == null || this.rows.isEmpty()) {
         return;
      }
      Matrix3x2fStack matrix = context.pose();
      FontRenderer labelFont = Fonts.getSize(10, Fonts.Type.INTER_DEFAULT);
      FontRenderer valFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);

      boolean showHeader = mod.showHeader.isValue();
      float headerH = showHeader ? HudStyleRenderer.getFramedHeaderHeight() : 0.0F;
      float rowH = 14.5F;
      float rowGap = 2.0F;
      float maxL = 0.0F;
      float maxV = 0.0F;
      for (StatRow row : this.rows) {
         maxL = Math.max(maxL, labelFont.getStringWidth(row.label));
         maxV = Math.max(maxV, valFont.getStringWidth(row.value));
      }
      float w = Math.max(136.0F, 22.0F + maxL + 14.0F + maxV);
      float topPad = showHeader ? headerH + 4.5F : 5.0F;
      float h = topPad + this.rows.size() * rowH + Math.max(0, this.rows.size() - 1) * rowGap + 5.0F;
      this.setWidth(Math.round(w));
      this.setHeight(Math.round(h));

      float x = this.getX();
      float y = this.getY();
      if (showHeader) {
         HudStyleRenderer.drawFramedPanel(
            matrix, x, y, w, h,
            "Combat Stats",
            mod.getSessionDuration(),
            UiIcons.ICON_INFO
         );
      } else {
         HudStyleRenderer.drawPanel(matrix, x, y, w, h, HudStyleRenderer.getDefaultRound());
      }

      float cardInset = 5.0F;
      float cardW = w - cardInset * 2.0F;
      float cy = y + topPad;
      for (StatRow row : this.rows) {
         HudStyleRenderer.drawSubCard(matrix, x + cardInset, cy, cardW, rowH, 4.5F);
         labelFont.drawLeftInRow(matrix, row.label, x + cardInset + 5.5F, cy, rowH, HudStyleRenderer.getSubTextColor());
         float vw = valFont.getStringWidth(row.value);
         valFont.drawLeftInRow(matrix, row.value, x + cardInset + cardW - 5.5F - vw, cy, rowH, row.valueColor);
         cy += rowH + rowGap;
      }
   }
}
