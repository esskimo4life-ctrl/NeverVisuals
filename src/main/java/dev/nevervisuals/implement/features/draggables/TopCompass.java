package dev.nevervisuals.implement.features.draggables;

import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.repository.friend.FriendUtils;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager.LiteEvent;
import dev.nevervisuals.implement.features.modules.hud.NeverMinimap.Waypoint;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * Sleek obsidian top direction compass bar displaying cardinal/intercardinal directions,
 * exact bearing degrees, waypoints, death marker, friends (auto-hidden on HW/FT),
 * and an optional compact active HolyWorld event chip.
 */
public final class TopCompass extends AbstractDraggable {
   private static final float FOV_HALF_DEG = 85.0F;
   private static final String[] CARDINALS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

   public TopCompass() {
      super("TopCompass", 212, 8, 216, 28, true);
   }

   @Override
   public boolean visible() {
      var mod = dev.nevervisuals.implement.features.modules.hud.TopCompass.getInstance();
      return mod != null && mod.isEnabled() && ((mc.player != null && mc.level != null) || PlayerIntersectionUtil.isChatOrMenu(mc.screen));
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      var mod = dev.nevervisuals.implement.features.modules.hud.TopCompass.getInstance();
      if (mod == null) {
         return;
      }

      var matrix = context.pose();
      float w = Mth.clamp(mod.compassWidth.getValue(), 140.0F, 320.0F);
      float barH = 22.0F;
      float degH = mod.showDegrees.isValue() ? 12.0F : 0.0F;

      LiteEvent activeEvent = null;
      if (mod.showEvents.isValue()) {
         var snap = HolyWorldApiManager.getInstance().getSnapshot();
         if (snap != null && !snap.events().isEmpty()) {
            activeEvent = snap.events().getFirst();
         }
      }
      float evH = activeEvent != null ? 13.0F : 0.0F;
      float totalH = barH + (degH > 0.0F ? degH + 2.0F : 0.0F) + (evH > 0.0F ? evH + 2.5F : 0.0F);

      this.setWidth((int)Math.ceil(w));
      this.setHeight((int)Math.ceil(totalH));

      float x = this.getX();
      float y = this.getY();
      float cx = x + w * 0.5F;
      int accent = HudStyleRenderer.getAccentColor();

      // Obsidian compass bar + subtle accent rim
      rectangle.render(
         ShapeProperties.create(matrix, x - 0.8F, y - 0.8F, w + 1.6F, barH + 1.6F)
            .round(7.8F)
            .color(UiPalette.withAlpha(accent, 0.36F))
            .build()
      );
      rectangle.render(
         ShapeProperties.create(matrix, x, y, w, barH)
            .round(7.0F)
            .color(0xD90A0C14)
            .build()
      );
      rectangle.render(
         ShapeProperties.create(matrix, x + 16.0F, y, w - 32.0F, 1.2F)
            .round(0.6F)
            .color(UiPalette.withAlpha(accent, 0.72F))
            .build()
      );

      float yaw = mc.player != null ? mc.player.getYRot() : 180.0F;
      // Exact MC bearing: 0=N (-Z), 90=E (+X), 180=S (+Z), 270=W (-X)
      float bearing = ((yaw + 180.0F) % 360.0F + 360.0F) % 360.0F;
      float pxPerDeg = (w * 0.5F - 8.0F) / FOV_HALF_DEG;

      // 15-degree tick marks
      for (int deg = 0; deg < 360; deg += 15) {
         float delta = Mth.wrapDegrees(deg - bearing);
         if (Math.abs(delta) > FOV_HALF_DEG) {
            continue;
         }
         float edgeFade = Mth.clamp(1.0F - (Math.abs(delta) / FOV_HALF_DEG) * 0.85F, 0.0F, 1.0F);
         boolean major = (deg % 45) == 0;
         float tx = cx + delta * pxPerDeg;
         float th = major ? 5.0F : 3.0F;
         rectangle.render(
            ShapeProperties.create(matrix, tx - 0.35F, y + barH - th - 1.5F, 0.7F, th)
               .color(UiPalette.withAlpha(major ? 0xFFFFFFFF : 0xFF9EA2B8, (major ? 0.58F : 0.28F) * edgeFade))
               .build()
         );
      }

      // Cardinal & intercardinal labels
      FontRenderer mainFont = Fonts.getSize(10, Fonts.Type.SF_BOLD);
      FontRenderer subFont = Fonts.getSize(8, Fonts.Type.INTER_DEFAULT);
      for (int i = 0; i < 8; i++) {
         float target = i * 45.0F;
         float delta = Mth.wrapDegrees(target - bearing);
         if (Math.abs(delta) > FOV_HALF_DEG - 4.0F) {
            continue;
         }
         float edgeFade = Mth.clamp((FOV_HALF_DEG - Math.abs(delta)) / 24.0F, 0.0F, 1.0F);
         float lx = cx + delta * pxPerDeg;
         boolean isCardinal = (i % 2) == 0;
         String label = CARDINALS[i];
         int col = (i == 0) ? accent : (isCardinal ? 0xFFFFFFFF : 0xFFA7ABC2);
         FontRenderer f = isCardinal ? mainFont : subFont;
         f.drawCenteredInRow(matrix, label, lx - 10.0F, y + 2.5F, 20.0F, 13.0F, UiPalette.withAlpha(col, edgeFade));
      }

      if (mc.player != null && mc.level != null) {
         double px = mc.player.getX();
         double pz = mc.player.getZ();

         // Waypoints from NeverMinimap
         if (mod.showWaypoints.isValue()) {
            var mm = dev.nevervisuals.implement.features.modules.hud.NeverMinimap.getInstance();
            if (mm != null) {
               List<Waypoint> wps = mm.getCurrentWaypoints();
               for (Waypoint wp : wps) {
                  float mx = markerX(cx, pxPerDeg, bearing, wp.x - px, wp.z - pz, w * 0.5F - 7.0F);
                  rectangle.render(ShapeProperties.create(matrix, mx - 2.6F, y + barH - 6.8F, 5.2F, 5.2F).round(1.4F).color(0xDD0A0C14).build());
                  rectangle.render(ShapeProperties.create(matrix, mx - 1.8F, y + barH - 6.0F, 3.6F, 3.6F).round(1.0F).color(wp.color).build());
               }
            }
         }

         // Death point from NeverMinimap
         if (mod.showDeathPoint.isValue()) {
            var mm = dev.nevervisuals.implement.features.modules.hud.NeverMinimap.getInstance();
            if (mm != null && mm.hasDeathInCurrentDim()) {
               float mx = markerX(cx, pxPerDeg, bearing, mm.getDeathX() - px, mm.getDeathZ() - pz, w * 0.5F - 7.0F);
               rectangle.render(ShapeProperties.create(matrix, mx - 4.0F, y + 3.0F, 8.0F, 8.0F).round(4.0F).color(0xDD22080E).build());
               subFont.drawCenteredInRow(matrix, "X", mx - 4.0F, y + 3.0F, 8.0F, 8.0F, 0xFFFF4D6D);
            }
         }

         // Friends (STRICTLY hidden on FunTime / HolyWorld when HW/FT Safe is enabled!)
         if (mod.showFriends.isValue() && mod.isFriendsAllowed()) {
            for (Player p : mc.level.players()) {
               if (p == mc.player || !p.isAlive() || !FriendUtils.isFriend(p)) {
                  continue;
               }
               float delta = Mth.wrapDegrees(targetBearing(p.getX() - px, p.getZ() - pz) - bearing);
               if (Math.abs(delta) > FOV_HALF_DEG - 4.0F) {
                  continue;
               }
               float mx = cx + delta * pxPerDeg;
               rectangle.render(ShapeProperties.create(matrix, mx - 2.6F, y + barH - 6.8F, 5.2F, 5.2F).round(2.6F).color(0xDD0A0C14).build());
               rectangle.render(ShapeProperties.create(matrix, mx - 1.7F, y + barH - 5.9F, 3.4F, 3.4F).round(1.7F).color(accent).build());
            }
         }
      }

      // Center indicator pin
      rectangle.render(ShapeProperties.create(matrix, cx - 0.9F, y + 0.5F, 1.8F, 6.0F).round(0.9F).color(accent).build());
      rectangle.render(ShapeProperties.create(matrix, cx - 0.9F, y + barH - 3.5F, 1.8F, 3.0F).round(0.9F).color(0xFFFFFFFF).build());

      float nextY = y + barH + 2.0F;
      if (mod.showDegrees.isValue()) {
         int cardIdx = Math.round(bearing / 45.0F) % 8;
         String degText = String.format(Locale.ROOT, "%03d° %s", Math.round(bearing) % 360, CARDINALS[cardIdx]);
         float pw = subFont.getStringWidth(degText) + 12.0F;
         float px = cx - pw * 0.5F;
         rectangle.render(ShapeProperties.create(matrix, px, nextY, pw, degH).round(4.0F).color(0xD90A0C14).build());
         subFont.drawCenteredInRow(matrix, degText, px, nextY, pw, degH, 0xFFEBEAF2);
         nextY += degH + 2.5F;
      }

      if (activeEvent != null) {
         String evText = activeEvent.displayName() + " • " + activeEvent.shortServer();
         float ew = Math.min(w, subFont.getStringWidth(evText) + 16.0F);
         float ex = cx - ew * 0.5F;
         rectangle.render(ShapeProperties.create(matrix, ex, nextY, ew, evH).round(4.0F).color(0xD90C0E17).build());
         rectangle.render(ShapeProperties.create(matrix, ex + 4.0F, nextY + 4.5F, 4.0F, 4.0F).round(2.0F).color(activeEvent.rarity().color).build());
         subFont.drawCenteredInRow(matrix, evText, ex + 6.0F, nextY, ew - 8.0F, evH, 0xFFE6E8F0);
      }
   }

   private static float targetBearing(double dx, double dz) {
      return (float)((Math.toDegrees(Math.atan2(dx, -dz)) + 360.0) % 360.0);
   }

   private static float markerX(float cx, float pxPerDeg, float bearing, double dx, double dz, float halfLimit) {
      float delta = Mth.wrapDegrees(targetBearing(dx, dz) - bearing);
      float sx = delta * pxPerDeg;
      return cx + Mth.clamp(sx, -halfLimit, halfLimit);
   }
}
