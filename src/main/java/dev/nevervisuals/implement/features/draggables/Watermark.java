package dev.nevervisuals.implement.features.draggables;

import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.other.StringUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import java.lang.management.ManagementFactory;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;

/**
 * Clean NeverHud-style segmented top watermark synced to client Theme.
 * Keeps literal "Never Visuals" brand & NEVER_LOGO.
 */
public class Watermark extends AbstractDraggable {
   private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

   private record Part(String text, boolean accent, boolean brand) {
   }

   private final List<Part> leftParts = new ArrayList<>();
   private final List<Part> centerParts = new ArrayList<>();
   private final List<Part> rightParts = new ArrayList<>();
   private String coordsText = "";
   private boolean showIcon = true;
   private int cpuTickCounter = 0;
   private long cachedCpuLoad = 0L;

   public Watermark() {
      super("Watermark", 10, 10, 168, 21, true);
   }

   @Override
   public void tick() {
      dev.nevervisuals.implement.features.modules.hud.Watermark mod = dev.nevervisuals.implement.features.modules.hud.Watermark.getInstance();
      this.leftParts.clear();
      this.centerParts.clear();
      this.rightParts.clear();
      this.coordsText = "";
      if (mod == null) {
         return;
      }
      var flags = mod.watermarkComponents;
      this.showIcon = flags.isSelected("Icon");
      if (flags.isSelected("FPS")) {
         this.leftParts.add(new Part(Math.max(0, mc.getFps()) + " FPS", true, false));
      }
      if (flags.isSelected("Client Name")) {
         this.centerParts.add(new Part(UiIcons.BRAND, false, true)); // "Never Visuals"
      }
      if (flags.isSelected("User") && mc.getUser() != null) {
         this.centerParts.add(new Part(mc.getUser().getName(), false, false));
      }
      if (flags.isSelected("Role")) {
         this.centerParts.add(new Part(StringUtil.getUserRole(), true, false));
      }
      if (flags.isSelected("Ping")) {
         this.rightParts.add(new Part(resolvePing() + " ms", false, false));
      }
      if (flags.isSelected("Speed") && mc.player != null) {
         double speed = Math.hypot(mc.player.getX() - mc.player.xo, mc.player.getZ() - mc.player.zo) * 20.0;
         this.rightParts.add(new Part(String.format(java.util.Locale.ROOT, "%.1f bps", speed), false, false));
      }
      if (flags.isSelected("Time")) {
         this.rightParts.add(new Part(LocalTime.now().format(TIME_FMT), false, false));
      }
      if (flags.isSelected("Server IP")) {
         String ip = mc.isLocalServer() ? "Local" : (mc.getCurrentServer() != null ? mc.getCurrentServer().ip : LocalTime.now().format(TIME_FMT));
         this.rightParts.add(new Part(ip, false, false));
      }
      if (flags.isSelected("Memory")) {
         long usedMb = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024L * 1024L);
         this.rightParts.add(new Part(usedMb + " MB", false, false));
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
         this.rightParts.add(new Part(this.cachedCpuLoad + "%", false, false));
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

   private float measureSegment(List<Part> parts, FontRenderer font, FontRenderer sepFont, float sepW) {
      float w = 0.0F;
      for (int i = 0; i < parts.size(); i++) {
         if (i > 0) {
            w += sepW;
         }
         w += font.getStringWidth(parts.get(i).text());
      }
      return w;
   }

   @Override
   public void drawDraggable(GuiGraphics e) {
      var mod = dev.nevervisuals.implement.features.modules.hud.Watermark.getInstance();
      boolean bg = mod == null || mod.showBackground.isValue();
      boolean editing = PlayerIntersectionUtil.isChatOrMenu(mc.screen);
      FontRenderer font = Fonts.getSize(11, Fonts.Type.SF_BOLD);
      FontRenderer sepFont = Fonts.getSize(10, Fonts.Type.INTER_DEFAULT);
      String sep = "  ·  ";
      float sepW = sepFont.getStringWidth(sep);

      float pillH = 20.0F;
      float padX = 8.5F;
      float padR = editing ? 19.0F : padX;
      float logoSize = 11.5F;
      float divGap = 11.0F;

      boolean hasLeft = !this.leftParts.isEmpty();
      boolean hasCenter = this.showIcon || !this.centerParts.isEmpty();
      boolean hasRight = !this.rightParts.isEmpty();

      float leftW = hasLeft ? measureSegment(this.leftParts, font, sepFont, sepW) : 0.0F;
      float centerW = (this.showIcon ? logoSize + (this.centerParts.isEmpty() ? 0.0F : 5.5F) : 0.0F) + measureSegment(this.centerParts, font, sepFont, sepW);
      float rightW = hasRight ? measureSegment(this.rightParts, font, sepFont, sepW) : 0.0F;

      int segCount = (hasLeft ? 1 : 0) + (hasCenter ? 1 : 0) + (hasRight ? 1 : 0);
      float mainW = segCount > 0 ? padX + leftW + centerW + rightW + Math.max(0, segCount - 1) * divGap + padR : 0.0F;

      float coordsW = this.coordsText.isEmpty() ? 0.0F : 23.0F + font.getStringWidth(this.coordsText);
      float totalW = Math.max(mainW, coordsW);
      float totalH = !this.coordsText.isEmpty() && mainW > 0.0F ? (pillH * 2.0F + 4.0F) : pillH;
      this.setWidth((int)Math.ceil(totalW));
      this.setHeight((int)Math.ceil(totalH));

      Object matrix = e.pose();
      float x = this.getX();
      float y = this.getY();
      int accent = HudStyleRenderer.getAccentColor();
      int textCol = HudStyleRenderer.getTextColor();
      int sepCol = 0xFF6B6879;

      if (mainW > 0.0F) {
         if (bg) {
            HudStyleRenderer.drawPanel(matrix, x, y, mainW, pillH, 7.5F);
         }
         float cx = x + padX;
         boolean drewAny = false;

         if (hasLeft) {
            cx = drawParts(matrix, this.leftParts, cx, y, pillH, font, sepFont, sep, sepW, accent, textCol, sepCol);
            drewAny = true;
         }
         if (hasCenter) {
            if (drewAny) {
               HudStyleRenderer.drawVerticalSeparator(matrix, cx + divGap * 0.5F - 0.35F, y + 5.0F, pillH - 10.0F);
               cx += divGap;
            }
            if (this.showIcon) {
               HudStyleRenderer.drawIcon(matrix, UiIcons.NEVER_LOGO, cx, y + (pillH - logoSize) * 0.5F, logoSize, logoSize, accent);
               cx += logoSize + (this.centerParts.isEmpty() ? 0.0F : 5.5F);
            }
            cx = drawParts(matrix, this.centerParts, cx, y, pillH, font, sepFont, sep, sepW, accent, textCol, sepCol);
            drewAny = true;
         }
         if (hasRight) {
            if (drewAny) {
               HudStyleRenderer.drawVerticalSeparator(matrix, cx + divGap * 0.5F - 0.35F, y + 5.0F, pillH - 10.0F);
               cx += divGap;
            }
            drawParts(matrix, this.rightParts, cx, y, pillH, font, sepFont, sep, sepW, accent, textCol, sepCol);
         }
         if (editing) {
            HudStyleRenderer.drawDragHandle(matrix, x + mainW - 10.0F, y + pillH * 0.5F);
         }
      }

      if (!this.coordsText.isEmpty()) {
         float cy = mainW > 0.0F ? y + pillH + 4.0F : y;
         if (bg) {
            HudStyleRenderer.drawPanel(matrix, x, cy, coordsW, pillH, 7.5F);
         }
         HudStyleRenderer.drawIcon(matrix, UiIcons.HUD_COORDS, x + 7.5F, cy + (pillH - 8.5F) * 0.5F, 8.5F, 8.5F, accent);
         font.drawLeftInRow(matrix, this.coordsText, x + 19.5F, cy, pillH, textCol);
      }
   }

   private static float drawParts(
      Object matrix,
      List<Part> parts,
      float cx,
      float y,
      float h,
      FontRenderer font,
      FontRenderer sepFont,
      String sep,
      float sepW,
      int accent,
      int textCol,
      int sepCol
   ) {
      for (int i = 0; i < parts.size(); i++) {
         if (i > 0) {
            sepFont.drawLeftInRow(matrix, sep, cx, y, h, sepCol);
            cx += sepW;
         }
         Part part = parts.get(i);
         font.drawLeftInRow(matrix, part.text(), cx, y, h, part.accent() ? accent : textCol);
         cx += font.getStringWidth(part.text());
      }
      return cx;
   }
}
