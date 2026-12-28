package dev.nevervisuals.implement.features.draggables;

import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.base.util.render.LexoraHudStyle;
import dev.nevervisuals.implement.features.modules.hud.CombatTimer;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.joml.Matrix3x2fStack;

/**
 * Dynamic Island widget ported from LexoraVisuals (100% local, no external backend).
 */
public class DynamicIsland extends AbstractDraggable {
   private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
   private static String statusText = "";
   private static long statusUntilMs = 0L;
   private static int statusColor = 0xFF38BDF8;

   private float animWidth = 112.0F;
   private float animHeight = 20.0F;

   public DynamicIsland() {
      super("DynamicIsland", 0, 6, 120, 20, true);
   }

   public static void pushStatus(String text, long durationMs, int color) {
      statusText = text == null ? "" : text;
      statusUntilMs = System.currentTimeMillis() + Math.max(500L, durationMs);
      statusColor = color;
   }

   @Override
   public boolean visible() {
      return mc.player != null || PlayerIntersectionUtil.isChatOrMenu(mc.screen);
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      var mod = dev.nevervisuals.implement.features.modules.hud.DynamicIsland.getInstance();
      if (mod == null) {
         return;
      }

      long now = System.currentTimeMillis();
      boolean hasStatus = mod.showNotifications.isValue() && !statusText.isEmpty() && now < statusUntilMs;
      CombatTimer ct = CombatTimer.getInstance();
      boolean inPvp = mod.showPvpState.isValue() && ct != null && ct.isTimerActive();

      FontRenderer bold = Fonts.getSize(12, Fonts.Type.INTER_BOLD);
      FontRenderer reg = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);

      String center;
      int dotColor = LexoraHudStyle.getAccentColor();
      if (hasStatus) {
         center = statusText;
         dotColor = statusColor;
      } else if (inPvp) {
         center = String.format(Locale.ROOT, "PvP • %.1fs", ct.getRemainingSeconds());
         dotColor = 0xFFFF5A5A;
      } else {
         StringBuilder sb = new StringBuilder("Never Visuals");
         if (mod.showFps.isValue()) {
            sb.append("  •  ").append(Math.max(0, mc.getFps())).append(" fps");
         }
         if (mod.showPing.isValue()) {
            sb.append("  •  ").append(resolvePing()).append(" ms");
         }
         if (mod.showTime.isValue()) {
            sb.append("  •  ").append(LocalTime.now().format(TIME_FMT));
         }
         center = sb.toString();
      }

      float targetW = Math.max(96.0F, bold.getStringWidth(center) + 34.0F);
      float targetH = (hasStatus || inPvp) ? 22.0F : 19.0F;
      this.animWidth += (targetW - this.animWidth) * 0.22F;
      this.animHeight += (targetH - this.animHeight) * 0.22F;

      this.setWidth(Math.round(this.animWidth));
      this.setHeight(Math.round(this.animHeight));
      if (!this.isDragging()) {
         this.setX(Math.round((mc.getWindow().getGuiScaledWidth() - this.animWidth) * 0.5F));
      }

      Matrix3x2fStack matrix = context.pose();
      float x = this.getX();
      float y = this.getY();
      float w = this.animWidth;
      float h = this.animHeight;
      float round = h * 0.5F;

      if (LexoraHudStyle.active()) {
         LexoraHudStyle.drawPanel(matrix, x, y, w, h, round);
      } else {
         HudStyleRenderer.drawPanel(matrix, x, y, w, h, round);
      }

      // Soft pulsing status dot on left
      float pulse = 0.72F + 0.28F * (float)Math.sin(now * 0.006);
      float dotR = 3.0F;
      float dotX = x + 9.0F;
      float dotY = y + h * 0.5F;
      rectangle.render(
         ShapeProperties.create(matrix, dotX - dotR - 1.5F, dotY - dotR - 1.5F, (dotR + 1.5F) * 2.0F, (dotR + 1.5F) * 2.0F)
            .round(dotR + 1.5F)
            .color(ColorUtil.multAlpha(dotColor, 0.28F * pulse))
            .build()
      );
      rectangle.render(
         ShapeProperties.create(matrix, dotX - dotR, dotY - dotR, dotR * 2.0F, dotR * 2.0F)
            .round(dotR)
            .color(dotColor)
            .build()
      );

      // Right mini logo icon
      HudStyleRenderer.drawIcon(matrix, UiIcons.NEVER_LOGO, x + w - 16.0F, y + (h - 9.0F) * 0.5F, 9.0F, 9.0F, LexoraHudStyle.getAccentColor());

      int textCol = LexoraHudStyle.active() ? LexoraHudStyle.getTextColor() : HudStyleRenderer.getTextColor();
      (hasStatus || inPvp ? bold : reg).drawCenteredInRow(matrix, center, x + 16.0F, y, Math.max(20.0F, w - 34.0F), h, textCol);
   }

   private int resolvePing() {
      if (mc.getConnection() != null && mc.player != null) {
         PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
         return info != null ? Math.max(0, info.getLatency()) : 0;
      }
      return 0;
   }
}
