package dev.nevervisuals.implement.features.draggables;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.animation.Animation;
import dev.nevervisuals.api.system.animation.Direction;
import dev.nevervisuals.api.system.animation.implement.DecelerateAnimation;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.base.util.world.ServerUtil;
import dev.nevervisuals.implement.menu.styled.UiIcons;

/**
 * Unified telemetry PlayerInfo HUD (identical geometry across Static & Liquid Glass).
 */
public class PlayerInfo extends AbstractDraggable {
   private record Row(String label, String value, Identifier icon) {
   }

   private final List<Row> rows = new ArrayList<>();
   private final Animation chatHideAnimation = new DecelerateAnimation().setMs(250).setValue(1.0);
   private Vec3 lastPos;
   private float bpsValue;
   private float tpsValue = 20.0F;
   private boolean isVertical = false;
   private boolean showBg = true;

   public PlayerInfo() {
      super("PlayerInfo", 5, 0, 110, 21, true);
   }

   @Override
   public void tick() {
      dev.nevervisuals.implement.features.modules.hud.PlayerInfo mod = dev.nevervisuals.implement.features.modules.hud.PlayerInfo.getInstance();
      this.isVertical = mod.position.isSelected("Vertical");
      this.showBg = mod.getShowBackground().isValue();

      if (mc.player != null) {
         Vec3 pos = mc.player.position();
         if (this.lastPos != null) {
            double d = pos.distanceTo(this.lastPos) * 20.0;
            this.bpsValue = d > 200.0 ? 0.0F : (float)d;
         }
         this.lastPos = pos;
      } else {
         this.lastPos = null;
      }
      this.tpsValue = MathUtil.interpolate(this.tpsValue, ServerUtil.TPS);

      this.rows.clear();
      if (mc.player != null && mc.level != null) {
         double px = mc.player.getX();
         double py = mc.player.getY();
         double pz = mc.player.getZ();
         if (mod.playerInfoComponents.isSelected("XYZ")) {
            this.rows.add(new Row("XYZ", String.format(Locale.ROOT, "%.0f %.0f %.0f", Math.floor(px), Math.floor(py), Math.floor(pz)), UiIcons.HUD_COORDS));
            if (mc.level.dimension() == Level.NETHER) {
               this.rows.add(new Row("Over", String.format(Locale.ROOT, "%.0f %.0f", Math.floor(px * 8.0), Math.floor(pz * 8.0)), UiIcons.HUD_OVERWORLD));
            } else if (mc.level.dimension() == Level.OVERWORLD) {
               this.rows.add(new Row("Nether", String.format(Locale.ROOT, "%.0f %.0f", Math.floor(px / 8.0), Math.floor(pz / 8.0)), UiIcons.HUD_NETHER));
            }
         }
         if (mod.playerInfoComponents.isSelected("BPS")) {
            this.rows.add(new Row("Speed", String.format(Locale.ROOT, "%.2f b/s", this.bpsValue), UiIcons.HUD_SPEED));
         }
         if (mod.playerInfoComponents.isSelected("TPS")) {
            this.rows.add(new Row("TPS", String.format(Locale.ROOT, "%.1f", this.tpsValue), UiIcons.HUD_TPS));
         }
      }
   }

   @Override
   public void drawDraggable(GuiGraphics e) {
      if (this.rows.isEmpty()) {
         return;
      }
      Matrix3x2fStack matrix = e.pose();
      boolean chatOpen = PlayerIntersectionUtil.isChat(mc.screen);
      this.chatHideAnimation.setDirection(chatOpen ? Direction.BACKWARDS : Direction.FORWARDS);
      float alpha = this.isVertical ? this.chatHideAnimation.getOutput().floatValue() : 1.0F;
      if (alpha < 0.02F) {
         return;
      }

      FontRenderer small = Fonts.getSize(10, Fonts.Type.INTER_DEFAULT);
      FontRenderer reg = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      int acc = HudStyleRenderer.getAccentColor();

      MathUtil.setAlpha(alpha, () -> {
         if (this.isVertical) {
            float labelW = 0.0F;
            float valW = 0.0F;
            for (Row r : this.rows) {
               labelW = Math.max(labelW, small.getStringWidth(r.label));
               valW = Math.max(valW, reg.getStringWidth(r.value));
            }
            float w = Math.max(108.0F, 28.0F + labelW + 12.0F + valW);
            float rowH = 14.5F;
            float h = 6.0F + this.rows.size() * rowH + 3.0F;
            this.setWidth(Math.round(w));
            this.setHeight(Math.round(h));
            if (this.getY() <= 0) {
               this.setY(Math.max(4, window.getGuiScaledHeight() - Math.round(h) - 6));
            }
            float x = this.getX();
            float y = this.getY();
            if (this.showBg) {
               HudStyleRenderer.drawPanel(matrix, x, y, w, h, HudStyleRenderer.getDefaultRound());
            }
            float cy = y + 4.5F;
            for (Row r : this.rows) {
               HudStyleRenderer.drawSubCard(matrix, x + 5.0F, cy + 0.5F, w - 10.0F, rowH - 1.5F, 4.5F);
               HudStyleRenderer.drawIcon(matrix, r.icon, x + 8.5F, cy + (rowH - 8.5F) * 0.5F, 8.5F, 8.5F, acc);
               small.drawLeftInRow(matrix, r.label, x + 20.0F, cy, rowH, HudStyleRenderer.getSubTextColor());
               float vw = reg.getStringWidth(r.value);
               reg.drawLeftInRow(matrix, r.value, x + w - 9.0F - vw, cy, rowH, HudStyleRenderer.getTextColor());
               cy += rowH;
            }
         } else {
            float outerPad = 4.5F;
            float gap = 3.5F;
            float subH = 15.0F;
            float subPad = 5.5F;
            float h = 21.0F;
            float w = outerPad * 2.0F;
            for (int i = 0; i < this.rows.size(); i++) {
               Row r = this.rows.get(i);
               if (i > 0) {
                  w += gap;
               }
               w += subPad * 2.0F + 11.5F + small.getStringWidth(r.label + " ") + reg.getStringWidth(r.value);
            }
            this.setWidth(Math.round(w));
            this.setHeight(Math.round(h));
            if (this.getY() <= 0) {
               this.setY(Math.max(4, window.getGuiScaledHeight() - Math.round(h) - 6));
            }
            float x = this.getX();
            float y = this.getY();
            if (this.showBg) {
               HudStyleRenderer.drawPanel(matrix, x, y, w, h, h * 0.5F);
            }
            float cx = x + outerPad;
            float subY = y + (h - subH) * 0.5F;
            for (int i = 0; i < this.rows.size(); i++) {
               Row r = this.rows.get(i);
               if (i > 0) {
                  cx += gap;
               }
               float lw = small.getStringWidth(r.label + " ");
               float cw = subPad * 2.0F + 11.5F + lw + reg.getStringWidth(r.value);
               HudStyleRenderer.drawSubCard(matrix, cx, subY, cw, subH, 6.5F);
               HudStyleRenderer.drawIcon(matrix, r.icon, cx + subPad, subY + (subH - 8.5F) * 0.5F, 8.5F, 8.5F, acc);
               small.drawLeftInRow(matrix, r.label, cx + subPad + 11.5F, subY, subH, HudStyleRenderer.getSubTextColor());
               reg.drawLeftInRow(matrix, r.value, cx + subPad + 11.5F + lw, subY, subH, HudStyleRenderer.getTextColor());
               cx += cw;
            }
         }
      });
   }
}
