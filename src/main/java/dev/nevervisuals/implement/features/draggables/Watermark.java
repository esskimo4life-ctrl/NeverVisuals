package dev.nevervisuals.implement.features.draggables;
import dev.nevervisuals.base.util.render.ModernHudStyle;

import java.lang.management.ManagementFactory;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.Identifier;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.base.util.other.StringUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.menu.styled.UiIcons;

public class Watermark extends AbstractDraggable {
   private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

   private record Segment(Identifier icon, String value, String unit) {
   }

   private final List<Segment> segments = new ArrayList<>();
   private final List<Segment> details = new ArrayList<>();
   private int cpuTickCounter = 0;
   private long cachedCpuLoad = 0L;

   public Watermark() {
      super("Watermark", 10, 10, 140, 23, true);
   }

   @Override
   public void tick() {
      dev.nevervisuals.implement.features.modules.hud.Watermark mod = dev.nevervisuals.implement.features.modules.hud.Watermark.getInstance();
      segments.clear();
      details.clear();
      var flags = mod.watermarkComponents;
      boolean icon = flags.isSelected("Icon");
      boolean modern = ModernHudStyle.active();
      if (modern) {
         if (icon || flags.isSelected("Client Name")) {
            segments.add(new Segment(UiIcons.NEVER_LOGO, "", ""));
         }
      } else if (icon || flags.isSelected("Client Name")) {
         segments.add(new Segment(icon ? UiIcons.NEVER_LOGO : null, flags.isSelected("Client Name") ? UiIcons.BRAND : "", ""));
      }
      if (!ModernHudStyle.active() && flags.isSelected("Time"))
         details.add(new Segment(UiIcons.HUD_TIME, LocalTime.now().format(TIME_FMT), ""));
      if (flags.isSelected("Coords") && mc.player != null) {
         var pos = mc.player.blockPosition();
         details.add(new Segment(UiIcons.HUD_COORDS, (ModernHudStyle.active() ? "X "+pos.getX()+"  Y "+pos.getY()+"  Z "+pos.getZ() : pos.getX() + " " + pos.getY() + " " + pos.getZ()), ""));
      }
      if (mod.watermarkComponents.isSelected("User") && mc.getUser() != null) {
         this.segments.add(new Segment(UiIcons.HUD_USER, mc.getUser().getName(), ""));
      }
      if (mod.watermarkComponents.isSelected("Role")) {
         this.segments.add(new Segment(UiIcons.HUD_ROLE, StringUtil.getUserRole(), ""));
      }
      if (mod.watermarkComponents.isSelected("FPS")) {
         this.segments.add(new Segment(UiIcons.HUD_FPS, String.valueOf(Math.max(0, mc.getFps())), " fps"));
      }
      if (mod.watermarkComponents.isSelected("Ping")) {
         this.segments.add(new Segment(UiIcons.HUD_PING, String.valueOf(resolvePing()), " ms"));
      }
      if (flags.isSelected("Speed") && mc.player != null) {
         double speed = Math.hypot(mc.player.getX() - mc.player.xo, mc.player.getZ() - mc.player.zo) * 20;
         (ModernHudStyle.active() ? details : segments).add(new Segment(UiIcons.HUD_SPEED, String.format(java.util.Locale.ROOT, "%.2f", speed), " bps"));
      }
      if (ModernHudStyle.active() && flags.isSelected("Time"))
         segments.add(new Segment(UiIcons.HUD_TIME, LocalTime.now().format(TIME_FMT), ""));
      if (mod.watermarkComponents.isSelected("Server IP")) {
         String ip = mc.isLocalServer() ? "Local" : (mc.getCurrentServer() != null ? mc.getCurrentServer().ip : LocalTime.now().format(TIME_FMT));
         this.segments.add(new Segment(UiIcons.HUD_SERVER, ip, ""));
      }
      if (mod.watermarkComponents.isSelected("Memory")) {
         long usedMb = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024L * 1024L);
         this.segments.add(new Segment(UiIcons.HUD_RAM, String.valueOf(usedMb), " MB"));
      }
      if (mod.watermarkComponents.isSelected("CPU")) {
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
         this.segments.add(new Segment(UiIcons.HUD_CPU, this.cachedCpuLoad + "%", ""));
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
      var font = Fonts.getSize(14, Fonts.Type.INTER_DEFAULT);
      boolean bg = dev.nevervisuals.implement.features.modules.hud.Watermark.getInstance().showBackground.isValue();
      float first = measure(segments, font);
      float second = measure(details, font);
      setWidth((int)Math.ceil(Math.max(first, second)));
      setHeight(first > 0 && second > 0 ? 41 : 19);
      drawRow(e.pose(), segments, font, first, getY(), bg);
      drawRow(e.pose(), details, font, second, getY() + (first > 0 ? 22 : 0), bg);
   }

   private static float width(Segment item, FontRenderer font) {
      if (ModernHudStyle.active() && item.icon == UiIcons.NEVER_LOGO && item.value.isEmpty() && item.unit.isEmpty()) {
         return 19.0F;
      }
      return 13 + (item.icon == null ? 0 : item.icon == UiIcons.NEVER_LOGO ? 17 : 12) + font.getStringWidth(item.value + item.unit);
   }

   private static float measure(List<Segment> row, FontRenderer font) {
      float result = -4;
      for (var item : row) result += width(item, font) + 4;
      return Math.max(0, result);
   }

   private void drawRow(Object matrix, List<Segment> row, FontRenderer font, float size, float y, boolean bg) {
      boolean modern = ModernHudStyle.active();
      float x = modern ? getX() : getX() + (getWidth() - size) / 2;
      boolean logoOnly = modern && !row.isEmpty() && row.getFirst().icon == UiIcons.NEVER_LOGO && row.getFirst().value.isEmpty();
      if (modern && bg && size > 0) {
         if (logoOnly) {
            HudStyleRenderer.drawPanel(matrix, x, y, 19.0F, 19.0F);
            float infoW = size - 23.0F;
            if (infoW > 1.0F) {
               HudStyleRenderer.drawPanel(matrix, x + 23.0F, y, infoW, 19.0F);
            }
         } else {
            HudStyleRenderer.drawPanel(matrix, x, y, size, 19.0F);
         }
      }
      int accent = HudStyleRenderer.getAccentColor();
      for (var item : row) {
         float w = width(item, font);
         if (bg && !modern) HudStyleRenderer.drawPanel(matrix, x, y, w, 19);
         if (logoOnly && item.icon == UiIcons.NEVER_LOGO && item.value.isEmpty()) {
            float side = 12.0F;
            float iconX = x + (19.0F - side) * 0.5F;
            float iconY = y + (19.0F - side) * 0.5F;
            HudStyleRenderer.drawIcon(matrix, item.icon, iconX, iconY, side, side, accent);
            if (dev.nevervisuals.implement.features.modules.hud.ClickGuiEditor.isSantaHatEnabled()) {
               dev.nevervisuals.implement.menu.styled.ClickGuiDecorRenderer.renderSantaHat(matrix, iconX, iconY, side);
            }
            x += w + 4.0F;
            continue;
         }
         float tx = x + 6.5F;
         if (item.icon != null) {
            float side = item.icon == UiIcons.NEVER_LOGO ? 12 : 7;
            float iconY = y + (19 - side) / 2;
            HudStyleRenderer.drawIcon(matrix, item.icon, tx, iconY, side, side, accent);
            if (item.icon == UiIcons.NEVER_LOGO && dev.nevervisuals.implement.features.modules.hud.ClickGuiEditor.isSantaHatEnabled()) {
               dev.nevervisuals.implement.menu.styled.ClickGuiDecorRenderer.renderSantaHat(matrix, tx, iconY, side);
            }
            tx += side + 5;
         }
         font.drawLeftInRow(matrix, item.value, tx, y, 19, item.value.equals(UiIcons.BRAND) ? accent : HudStyleRenderer.getTextColor());
         font.drawLeftInRow(matrix, item.unit, tx + font.getStringWidth(item.value), y, 19, HudStyleRenderer.getSubTextColor());
         x += w + 4;
      }
   }
}
