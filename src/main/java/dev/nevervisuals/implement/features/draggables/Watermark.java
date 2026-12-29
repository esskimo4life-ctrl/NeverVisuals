package dev.nevervisuals.implement.features.draggables;

import java.lang.management.ManagementFactory;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.other.StringUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.menu.styled.UiIcons;

/**
 * Unified 1:1 obsidian pill Watermark with NeverVisuals logo & branding.
 */
public class Watermark extends AbstractDraggable {
   private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

   private record Part(String text, boolean accent) {
   }

   private final List<Part> mainParts = new ArrayList<>();
   private String coordsText = "";
   private boolean showIcon = true;
   private int cpuTickCounter = 0;
   private long cachedCpuLoad = 0L;

   public Watermark() {
      super("Watermark", 10, 10, 160, 21, true);
   }

   @Override
   public void tick() {
      dev.nevervisuals.implement.features.modules.hud.Watermark mod = dev.nevervisuals.implement.features.modules.hud.Watermark.getInstance();
      this.mainParts.clear();
      this.coordsText = "";
      if (mod == null) {
         return;
      }
      var flags = mod.watermarkComponents;
      this.showIcon = flags.isSelected("Icon");
      if (flags.isSelected("Client Name")) {
         this.mainParts.add(new Part(UiIcons.BRAND, false)); // "Never Visuals"
      }
      if (flags.isSelected("User") && mc.getUser() != null) {
         this.mainParts.add(new Part(mc.getUser().getName(), false));
      }
      if (flags.isSelected("Role")) {
         this.mainParts.add(new Part(StringUtil.getUserRole(), true));
      }
      if (flags.isSelected("FPS")) {
         this.mainParts.add(new Part(Math.max(0, mc.getFps()) + " FPS", false));
      }
      if (flags.isSelected("Ping")) {
         this.mainParts.add(new Part(resolvePing() + " ms", false));
      }
      if (flags.isSelected("Speed") && mc.player != null) {
         double speed = Math.hypot(mc.player.getX() - mc.player.xo, mc.player.getZ() - mc.player.zo) * 20.0;
         this.mainParts.add(new Part(String.format(java.util.Locale.ROOT, "%.1f bps", speed), false));
      }
      if (flags.isSelected("Time")) {
         this.mainParts.add(new Part(LocalTime.now().format(TIME_FMT), false));
      }
      if (flags.isSelected("Server IP")) {
         String ip = mc.isLocalServer() ? "Local" : (mc.getCurrentServer() != null ? mc.getCurrentServer().ip : LocalTime.now().format(TIME_FMT));
         this.mainParts.add(new Part(ip, false));
      }
      if (flags.isSelected("Memory")) {
         long usedMb = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024L * 1024L);
         this.mainParts.add(new Part(usedMb + " MB", false));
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
         this.mainParts.add(new Part(this.cachedCpuLoad + "%", false));
      }
      if (flags.isSelected("Coords") && mc.player != null) {
         var pos = mc.player.blockPosition();
         this.coordsText = "X " + pos.getX() + "  Y " + pos.getY() + "  Z " + pos.getZ();
      }
   }

   private int resolvePing() {
      if (mc.getConnection() != null && mc.player != null) {
         PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
         return info != null ? Math.max(0, info.getLatency()) : 0;
      }
      return 0;
   }

   @Override
   public void drawDraggable(GuiGraphics e) {
      var mod = dev.nevervisuals.implement.features.modules.hud.Watermark.getInstance();
      boolean bg = mod == null || mod.showBackground.isValue();
      boolean editing = PlayerIntersectionUtil.isChatOrMenu(mc.screen);
      FontRenderer font = Fonts.getSize(12, Fonts.Type.INTER_BOLD);
      FontRenderer sepFont = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);
      String sep = "  •  ";
      float sepW = sepFont.getStringWidth(sep);

      float pillH = 21.0F;
      float padL = 8.5F;
      float padR = editing ? 20.0F : 9.5F;
      float logoSize = 12.0F;

      float contentW = 0.0F;
      if (this.showIcon) {
         contentW += logoSize + (this.mainParts.isEmpty() ? 0.0F : 6.0F);
      }
      for (int i = 0; i < this.mainParts.size(); i++) {
         if (i > 0) {
            contentW += sepW;
         }
         contentW += font.getStringWidth(this.mainParts.get(i).text());
      }
      float mainW = Math.max(this.showIcon || !this.mainParts.isEmpty() ? 24.0F : 0.0F, padL + contentW + padR);

      float coordsW = 0.0F;
      if (!this.coordsText.isEmpty()) {
         coordsW = 24.0F + font.getStringWidth(this.coordsText);
      }

      float totalW = Math.max(mainW, coordsW);
      float totalH = !this.coordsText.isEmpty() && mainW > 0.0F ? (pillH * 2.0F + 4.0F) : pillH;
      this.setWidth((int) Math.ceil(totalW));
      this.setHeight((int) Math.ceil(totalH));

      Object matrix = e.pose();
      float x = this.getX();
      float y = this.getY();
      int accent = HudStyleRenderer.getAccentColor();
      int textCol = HudStyleRenderer.getTextColor();
      int sepCol = 0xFF5B5F6B;

      if (mainW > 0.0F) {
         if (bg) {
            HudStyleRenderer.drawPanel(matrix, x, y, mainW, pillH, pillH * 0.5F);
         }
         float cx = x + padL;
         if (this.showIcon) {
            float iy = y + (pillH - logoSize) * 0.5F;
            HudStyleRenderer.drawIcon(matrix, UiIcons.NEVER_LOGO, cx, iy, logoSize, logoSize, accent);
            if (dev.nevervisuals.implement.features.modules.hud.ClickGuiEditor.isSantaHatEnabled()) {
               dev.nevervisuals.implement.menu.styled.ClickGuiDecorRenderer.renderSantaHat(matrix, cx, iy, logoSize);
            }
            cx += logoSize + (this.mainParts.isEmpty() ? 0.0F : 6.0F);
         }
         for (int i = 0; i < this.mainParts.size(); i++) {
            if (i > 0) {
               sepFont.drawLeftInRow(matrix, sep, cx, y, pillH, sepCol);
               cx += sepW;
            }
            Part part = this.mainParts.get(i);
            font.drawLeftInRow(matrix, part.text(), cx, y, pillH, part.accent() ? accent : textCol);
            cx += font.getStringWidth(part.text());
         }
         if (editing) {
            HudStyleRenderer.drawDragHandle(matrix, x + mainW - 10.5F, y + pillH * 0.5F);
         }
      }

      if (!this.coordsText.isEmpty()) {
         float cy = mainW > 0.0F ? y + pillH + 4.0F : y;
         if (bg) {
            HudStyleRenderer.drawPanel(matrix, x, cy, coordsW, pillH, pillH * 0.5F);
         }
         HudStyleRenderer.drawIcon(matrix, UiIcons.HUD_COORDS, x + 8.0F, cy + (pillH - 8.5F) * 0.5F, 8.5F, 8.5F, accent);
         font.drawLeftInRow(matrix, this.coordsText, x + 20.0F, cy, pillH, textCol);
      }
   }
}
