package dev.nevervisuals.implement.features.modules.client.party;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.ProjectionUtil;
import dev.nevervisuals.base.util.render.Render3DUtil;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;

/**
 * Local-only Party Waypoint & Ping manager (ported from LexoraVisuals PartyWaypoint without external servers).
 */
public final class PartyWaypointManager implements QuickImports {
   public record Waypoint(String label, Vec3 pos, int color, long expireMs, boolean helpCallout) {
   }

   private static final List<Waypoint> WAYPOINTS = new CopyOnWriteArrayList<>();

   private PartyWaypointManager() {
   }

   public static void addPingAtLook(String label, int color, int durationSec) {
      if (mc.player == null || mc.level == null) {
         return;
      }
      HitResult hit = mc.player.pick(128.0, 0.0F, false);
      Vec3 pos = (hit != null && hit.getType() != HitResult.Type.MISS)
         ? hit.getLocation()
         : mc.player.getEyePosition().add(mc.player.getViewVector(1.0F).scale(24.0));
      addWaypoint(label, pos, color, durationSec, false);
   }

   public static void addHelpCallout(String label, int durationSec) {
      if (mc.player == null) {
         return;
      }
      addWaypoint(label, mc.player.position().add(0.0, 1.2, 0.0), 0xFFFF4D4D, durationSec, true);
   }

   public static void addWaypoint(String label, Vec3 pos, int color, int durationSec, boolean help) {
      long exp = System.currentTimeMillis() + Math.max(3, durationSec) * 1000L;
      WAYPOINTS.add(new Waypoint(label == null || label.isBlank() ? "Ping" : label.trim(), pos, color, exp, help));
      if (WAYPOINTS.size() > 16) {
         WAYPOINTS.removeFirst();
      }
   }

   public static void clearAll() {
      WAYPOINTS.clear();
   }

   public static List<Waypoint> getWaypoints() {
      long now = System.currentTimeMillis();
      WAYPOINTS.removeIf(w -> now >= w.expireMs());
      return WAYPOINTS;
   }

   public static void renderWorld(PoseStack stack) {
      if (mc.player == null || mc.level == null) {
         return;
      }
      long now = System.currentTimeMillis();
      WAYPOINTS.removeIf(w -> now >= w.expireMs());
      if (WAYPOINTS.isEmpty()) {
         return;
      }
      PoseStack.Pose pose = stack.last();
      for (Waypoint wp : WAYPOINTS) {
         float pulse = 0.65F + 0.35F * (float)Math.sin(now * (wp.helpCallout() ? 0.015 : 0.006));
         int col = ColorUtil.multAlpha(wp.color(), pulse);
         Vec3 base = wp.pos();
         Vec3 top = base.add(0.0, 28.0, 0.0);
         Render3DUtil.drawLine(pose, base, top, col, ColorUtil.multAlpha(wp.color(), 0.12F), 3.0F, false);
         // Ground ring marker
         double r = wp.helpCallout() ? 1.25 : 0.85;
         int segs = 20;
         for (int i = 0; i < segs; i++) {
            double a0 = (i * Math.PI * 2.0) / segs;
            double a1 = ((i + 1) * Math.PI * 2.0) / segs;
            Vec3 p0 = new Vec3(base.x + Math.cos(a0) * r, base.y + 0.08, base.z + Math.sin(a0) * r);
            Vec3 p1 = new Vec3(base.x + Math.cos(a1) * r, base.y + 0.08, base.z + Math.sin(a1) * r);
            Render3DUtil.drawLine(pose, p0, p1, col, col, 2.2F, false);
         }
      }
   }

   public static void renderHud(Matrix3x2fStack matrix) {
      if (mc.player == null) {
         return;
      }
      long now = System.currentTimeMillis();
      WAYPOINTS.removeIf(w -> now >= w.expireMs());
      if (WAYPOINTS.isEmpty()) {
         return;
      }
      FontRenderer font = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      for (Waypoint wp : WAYPOINTS) {
         Vec3 projected = ProjectionUtil.worldSpaceToScreenSpace(wp.pos().add(0.0, 1.3, 0.0));
         if (projected.z <= 0.0 || projected.z >= 1.0) {
            continue;
         }
         int dist = (int)Math.round(mc.player.position().distanceTo(wp.pos()));
         long secLeft = Math.max(0L, (wp.expireMs() - now + 999L) / 1000L);
         String tag = (wp.helpCallout() ? "[HELP] " : "[PING] ") + wp.label() + " • " + dist + "m (" + secLeft + "s)";
         float tw = font.getStringWidth(tag);
         float bx = (float)projected.x - (tw + 12.0F) * 0.5F;
         float by = (float)projected.y - 16.0F;
         rectangle.render(
            ShapeProperties.create(matrix, bx, by, tw + 12.0F, 15.0F)
               .round(4.5F)
               .thickness(1.0F)
               .outlineColor(ColorUtil.multAlpha(wp.color(), 0.88F))
               .color(0xDD0D1018)
               .build()
         );
         font.drawString(matrix, tag, bx + 6.0F, by + 3.5F, wp.color());
      }
   }
}
