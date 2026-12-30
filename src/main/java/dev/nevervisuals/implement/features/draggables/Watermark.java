package dev.nevervisuals.implement.features.draggables;

import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.base.util.other.StringUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import java.lang.management.ManagementFactory;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.Identifier;

/**
 * 1:1 two-row detached borderless pill Watermark synced to client Theme.
 * Keeps literal "Never Visuals" brand & NEVER_LOGO.
 */
public class Watermark extends AbstractDraggable {
   private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

   private record Pill(Identifier icon, String text) {
   }

   private final List<Pill> row1 = new ArrayList<>();
   private final List<Pill> row2 = new ArrayList<>();
   private int cpuTickCounter = 0;
   private long cachedCpuLoad = 0L;

   public Watermark() {
      super("Watermark", 10, 10, 220, 41, true);
   }

   @Override
   public void tick() {
      dev.nevervisuals.implement.features.modules.hud.Watermark mod = dev.nevervisuals.implement.features.modules.hud.Watermark.getInstance();
      this.row1.clear();
      this.row2.clear();
      if (mod == null) {
         return;
      }
      var flags = mod.watermarkComponents;
      boolean showIcon = flags.isSelected("Icon");
      boolean showName = flags.isSelected("Client Name");
      if (showIcon || showName) {
         this.row1.add(new Pill(showIcon ? UiIcons.NEVER_LOGO : null, showName ? "Never Visuals" : ""));
      }
      if (flags.isSelected("User") && mc.getUser() != null) {
         this.row1.add(new Pill(UiIcons.HUD_USER, mc.getUser().getName()));
      }
      if (flags.isSelected("Role")) {
         this.row1.add(new Pill(UiIcons.HUD_ROLE, StringUtil.getUserRole()));
      }
      if (flags.isSelected("FPS")) {
         this.row1.add(new Pill(UiIcons.HUD_FPS, Math.max(0, mc.getFps()) + " fps"));
      }
      if (flags.isSelected("Ping")) {
         this.row1.add(new Pill(UiIcons.HUD_PING, resolvePing() + " ms"));
      }
      if (flags.isSelected("Speed") && mc.player != null) {
         double speed = Math.hypot(mc.player.getX() - mc.player.xo, mc.player.getZ() - mc.player.zo) * 20.0;
         this.row1.add(new Pill(UiIcons.HUD_SPEED, String.format(Locale.ROOT, "%.1f bps", speed)));
      }
      if (flags.isSelected("Server IP")) {
         String ip = mc.isLocalServer() ? "Local" : (mc.getCurrentServer() != null ? mc.getCurrentServer().ip : "Singleplayer");
         this.row1.add(new Pill(UiIcons.HUD_SERVER, ip));
      }
      if (flags.isSelected("Memory")) {
         long usedMb = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024L * 1024L);
         this.row1.add(new Pill(UiIcons.HUD_RAM, usedMb + " MB"));
      }
      if (flags.isSelected("CPU")) {
         if (this.cpuTickCounter % 20 == 0) {
            try {
               var bean = ManagementFactory.getOperatingSystemMXBean();
               if (bean instanceof com.sun.management.OperatingSystemMXBean sun) {
                  this.cachedCpuLoad = Math.round(Math.max(0.0, sun.getProcessCpuLoad() * 100.0));
               }
            } catch (Throwable ignored) {
            }
         }
         this.cpuTickCounter++;
         this.row1.add(new Pill(UiIcons.HUD_CPU, this.cachedCpuLoad + "%"));
      }

      if (flags.isSelected("Time")) {
         this.row2.add(new Pill(UiIcons.HUD_TIME, LocalTime.now().format(TIME_FMT)));
      }
      if (flags.isSelected("Coords") && mc.player != null) {
         var pos = mc.player.blockPosition();
         this.row2.add(new Pill(UiIcons.HUD_COORDS, pos.getX() + " " + pos.getY() + " " + pos.getZ()));
      }
   }

   private int resolvePing() {
      if (mc.getConnection() != null && mc.player != null) {
         PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
         return info != null ? Math.max(0, info.getLatency()) : 0;
      }
      return 0;
   }

   private float pillWidth(Pill pill, FontRenderer font) {
      boolean hasIcon = pill.icon() != null;
      boolean hasText = pill.text() != null && !pill.text().isEmpty();
      float w = 13.0F;
      if (hasIcon) {
         w += 9.5F;
      }
      if (hasIcon && hasText) {
         w += 4.5F;
      }
      if (hasText) {
         w += font.getStringWidth(pill.text());
      }
      return w;
   }

   private float rowWidth(List<Pill> pills, FontRenderer font, float gap) {
      if (pills.isEmpty()) {
         return 0.0F;
      }
      float w = 0.0F;
      for (int i = 0; i < pills.size(); i++) {
         if (i > 0) {
            w += gap;
         }
         w += pillWidth(pills.get(i), font);
      }
      return w;
   }

   @Override
   public void drawDraggable(GuiGraphics e) {
      var mod = dev.nevervisuals.implement.features.modules.hud.Watermark.getInstance();
      boolean bg = mod == null || mod.showBackground.isValue();
      FontRenderer font = Fonts.getSize(11, Fonts.Type.SF_BOLD);

      float pillH = 18.5F;
      float gap = 4.0F;
      float rowGap = 3.5F;

      float w1 = rowWidth(this.row1, font, gap);
      float w2 = rowWidth(this.row2, font, gap);
      boolean has1 = !this.row1.isEmpty();
      boolean has2 = !this.row2.isEmpty();
      float totalW = Math.max(w1, w2);
      float totalH = (has1 && has2) ? (pillH * 2.0F + rowGap) : ((has1 || has2) ? pillH : 0.0F);
      this.setWidth((int)Math.ceil(Math.max(1.0F, totalW)));
      this.setHeight((int)Math.ceil(Math.max(1.0F, totalH)));

      Object matrix = e.pose();
      float x = this.getX();
      float y = this.getY();
      int accent = HudStyleRenderer.getAccentColor();
      int textCol = HudStyleRenderer.getTextColor();

      if (has1) {
         drawRow(matrix, this.row1, x + (totalW - w1) * 0.5F, y, pillH, gap, bg, font, accent, textCol);
      }
      if (has2) {
         float y2 = has1 ? y + pillH + rowGap : y;
         drawRow(matrix, this.row2, x + (totalW - w2) * 0.5F, y2, pillH, gap, bg, font, accent, textCol);
      }
   }

   private void drawRow(
      Object matrix,
      List<Pill> pills,
      float startX,
      float y,
      float h,
      float gap,
      boolean bg,
      FontRenderer font,
      int accent,
      int textCol
   ) {
      float cx = startX;
      for (int i = 0; i < pills.size(); i++) {
         Pill p = pills.get(i);
         float pw = pillWidth(p, font);
         if (bg) {
            HudStyleRenderer.drawPanel(matrix, cx, y, pw, h, 6.5F);
         }
         float tx = cx + 6.5F;
         if (p.icon() != null) {
            float icSz = p.icon() == UiIcons.NEVER_LOGO ? 10.0F : 9.0F;
            HudStyleRenderer.drawIcon(matrix, p.icon(), tx, y + (h - icSz) * 0.5F, icSz, icSz, accent);
            tx += 9.5F;
            if (p.text() != null && !p.text().isEmpty()) {
               tx += 4.5F;
            }
         }
         if (p.text() != null && !p.text().isEmpty()) {
            font.drawLeftInRow(matrix, p.text(), tx, y, h, textCol);
         }
         cx += pw + gap;
      }
   }
}
