package dev.nevervisuals.implement.features.draggables;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;

public class ScoreBoard extends AbstractDraggable {
   private static final Comparator<PlayerScoreEntry> SCOREBOARD_ENTRY_COMPARATOR = Comparator.comparing(PlayerScoreEntry::value)
      .reversed()
      .thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER);
   private final List<PlayerScoreEntry> scoreboardEntries = new ArrayList<>();
   private Objective objective;
   private MutableComponent cachedText = Component.empty().copy();
   private Component cachedMainText = Component.empty();
   private boolean cachedShowHeader = false;
   private boolean cachedDarkenHeader = false;

   public ScoreBoard() {
      super("ScoreBoard", 10, 100, 100, 120, true);
   }

   @Override
   public boolean visible() {
      return !this.scoreboardEntries.isEmpty();
   }

   @Override
   public void tick() {
      if (mc.level == null) {
         this.objective = null;
         this.scoreboardEntries.clear();
      } else {
         this.objective = mc.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
         if (this.objective == null) {
            this.scoreboardEntries.clear();
         } else {
            this.scoreboardEntries.clear();
            this.scoreboardEntries.addAll(mc.level.getScoreboard().listPlayerScores(this.objective));
            this.scoreboardEntries.sort(SCOREBOARD_ENTRY_COMPARATOR);
            this.cachedText = Component.empty().copy();

            for (PlayerScoreEntry entry : this.scoreboardEntries) {
               this.cachedText.append(PlayerTeam.formatNameForTeam(mc.level.getScoreboard().getPlayersTeam(entry.owner()), entry.ownerName())).append("\n");
            }

            this.cachedMainText = this.objective.getDisplayName();
            dev.nevervisuals.implement.features.modules.hud.ScoreBoard scoreboardModule = dev.nevervisuals.implement.features.modules.hud.ScoreBoard.getInstance();
            this.cachedShowHeader = scoreboardModule.getShowHeader().isValue();
            this.cachedDarkenHeader = scoreboardModule.getDarkenHeader().isValue();
         }
      }
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      Matrix3x2fStack matrix = context.pose();
      FontRenderer font = Fonts.getSize(16);
      MutableComponent text = this.cachedText;
      Component mainText = this.cachedMainText;
      float headerHeight = 14.0F;
      int padding = 3;
      boolean showHeader = this.cachedShowHeader;
      int prevWidth = this.getWidth();
      float titleW = showHeader ? font.getStringWidth(mainText) + padding * 2 + 4.0F : 0.0F;
      int width = (int)Math.max(Math.max(font.getStringWidth(text) + padding * 2 + 1.0F, titleW), 100.0F);
      float contentHeight = font.getStringHeight(text) + padding;
      float totalHeight = showHeader ? headerHeight + contentHeight : contentHeight;
      if (prevWidth > 0 && this.getX() > mc.getWindow().getGuiScaledWidth() / 2) {
         this.setX(this.getX() + prevWidth - width);
      }

      this.setWidth(width);
      this.setHeight((int)totalHeight);
      HudStyleRenderer.drawPanel(matrix, this.getX(), this.getY(), width, totalHeight, HudStyleRenderer.getDefaultRound());
      if (showHeader) {
         HudStyleRenderer.drawHeaderBar(matrix, this.getX(), this.getY(), width, headerHeight);
         HudStyleRenderer.drawSeparator(matrix, this.getX() + 5.0F, this.getY() + headerHeight, width - 10.0F);
         font.drawCenteredInRow(matrix, mainText, this.getX(), this.getY(), width, headerHeight, HudStyleRenderer.getTextColor());
      }

      int offsetText = showHeader ? (int)(headerHeight + padding) : padding;
      font.drawText(matrix, text, this.getX() + padding, this.getY() + offsetText);
   }
}
