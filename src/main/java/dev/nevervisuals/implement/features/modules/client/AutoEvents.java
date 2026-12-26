package dev.nevervisuals.implement.features.modules.client;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.chat.ReceiveChatMessageEvent;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.event.events.world.PlayerLeaveWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.ProjectionUtil;
import dev.nevervisuals.base.util.render.WaypointVisuals;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class AutoEvents extends Module {
   private final ValueSetting minutes = new ValueSetting("setting.autoevents.time.name","setting.autoevents.time.desc").setValue(10).range(1,30);
   private final BooleanSetting beam = new BooleanSetting("setting.autoevents.beam.name","setting.autoevents.beam.desc").setValue(true);
   private final BooleanSetting edges = new BooleanSetting("setting.autoevents.edges.name","setting.autoevents.edges.desc").setValue(true);
   private final BooleanSetting alerts = new BooleanSetting("setting.autoevents.alerts.name","setting.autoevents.alerts.desc").setValue(true);
   private final EventParser parser = new EventParser();
   private record Mark(EventParser.Point point, Vec3 pos, long start, long end) {}
   private final List<Mark> marks = new ArrayList<>();
   private Object level;

   public static AutoEvents current;
   public void timers(java.util.function.BiConsumer<String,String> row) {
      long now=System.currentTimeMillis();
      int n=0;
      for(Mark mark:marks) {
         long end=mark.point.phaseEnd()>now ? mark.point.phaseEnd() : mark.end;
         if(end<=now) continue;
         long left=(end-now+999)/1000;
         row.accept(mark.point.title(),left/60+":"+(left%60<10?"0":"")+left%60);
         if(++n==4) break;
      }
   }

   public AutoEvents() {
      super("module.autoevents.name", ModuleCategory.CLIENT);
      current=this;
      setup(minutes,beam,edges,alerts);
      setStateSilent(true);
   }

   @Override
   public java.util.List<net.minecraft.resources.Identifier> getMenuIcons() {
      return java.util.List.of(dev.nevervisuals.implement.menu.styled.UiIcons.SERVER_FUNTIME, dev.nevervisuals.implement.menu.styled.UiIcons.SERVER_HOLYWORLD, dev.nevervisuals.implement.menu.styled.UiIcons.SERVER_REALLYWORLD);
   }

   @Override
   public Identifier getIcon() {
      var server = mc.getCurrentServer();
      String ip = server == null || server.ip == null ? "" : server.ip.toLowerCase(Locale.ROOT);
      if (ip.contains("holyworld")) return UiIcons.SERVER_HOLYWORLD;
      if (ip.contains("reallyworld")) return UiIcons.SERVER_REALLYWORLD;
      if (ip.contains("funtime") || ip.contains("spookytime")) return UiIcons.SERVER_FUNTIME;
      return UiIcons.HUD_COORDS;
   }

   @Override public void deactivate() {
      marks.clear();
      parser.clear();
      level = null;
   }

   @EventHandler public void leave(PlayerLeaveWorldEvent event) { deactivate(); }

   private boolean ready(long now) {
      if (level != mc.level) {
         deactivate();
         level = mc.level;
      }
      marks.removeIf(m -> now >= m.end);
      return isEnabled() && mc.player != null && mc.level != null;
   }

   @EventHandler public void message(ReceiveChatMessageEvent event) {
      if (!event.isAnnouncement() || !mc.isSameThread() || event.getMessage() == null) return;
      long now = System.currentTimeMillis();
      if (!ready(now)) return;
      int count = 0;
      for (var p : parser.accept(event.getMessage().getString(), now)) {
         Vec3 pos = new Vec3(p.x() + 0.5, p.y() == null ? 70 : p.y() + 0.5, p.z() + 0.5);
         boolean refresh = marks.removeIf(m -> m.point.x() == p.x() && m.point.z() == p.z() && m.point.title().equals(p.title()));
         long end = p.removal() ? p.phaseEnd() : Math.max(p.phaseEnd(), now + Math.round(minutes.getValue() * 60000));
         if (marks.size() >= 32) marks.remove(0);
         marks.add(new Mark(p,pos,now,end));
         if (!refresh) count++;
      }
      if (count > 0 && alerts.isValue()) {
         var p = marks.getLast().point;
         ServerHelperUtil.notifyShort(count > 1 ? "Ивенты  +" + count : p.title() + "  ·  " + p.x() + "  " + p.z());
      }
   }

   @EventHandler public void world(WorldRenderEvent event) {
      long now = System.currentTimeMillis();
      if (!ready(now) || !beam.isValue()) return;
      var stack = event.getStack().last();
      for (var m : marks) {
         WaypointVisuals.drawWorldBeacon(stack, m.pos, m.point.color(), 64.0F, now);
      }
   }

   private record Card(float x,float y,float w) {
      boolean overlaps(Card b) {
         return Math.abs(y-b.y) < 34 && x < b.x + b.w + 4 && x + w + 4 > b.x;
      }
   }

   @EventHandler public void draw(DrawEvent event) {
      long now = System.currentTimeMillis();
      if (!ready(now) || marks.isEmpty()) return;
      var ctx = event.getDrawContext();
      int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
      Vec3 player = mc.player.position();
      var sorted = new ArrayList<>(marks);
      sorted.sort(Comparator.comparingDouble(m -> m.pos.distanceToSqr(player)));
      List<Card> placed = new ArrayList<>();
      for (Mark m : sorted) {
         var p = m.point;
         Vec3 screen = ProjectionUtil.worldSpaceToScreenSpace(m.pos.add(0,3.2,0));
         boolean off = screen.z <= 0 || screen.z >= 1 || screen.x < 4 || screen.x > sw - 4 || screen.y < 4 || screen.y > sh - 4;
         if (off && !edges.isValue()) continue;
         double dx = m.pos.x - player.x, dz = m.pos.z - player.z;
         float angle = (float)(Math.atan2(-dx,dz) - Math.toRadians(mc.gameRenderer.getMainCamera().yRot()));
         long until = p.phaseEnd() > now ? p.phaseEnd() : m.end;
         long seconds = (until - now + 999) / 1000;
         String timer = (p.phaseEnd() <= now ? "~" : "") + seconds/60 + ":" + (seconds%60 < 10 ? "0" : "") + seconds%60;
         long distance = Math.round(p.y() == null ? Math.hypot(dx,dz) : player.distanceTo(m.pos));
         String subline = distance + "м · " + timer;
         String badge = p.removal() ? "УДАЛ." : "ИВЕНТ";
         float h = 30.0F;
         float w = Math.min(sw - 28.0F, WaypointVisuals.measureCardWidth(p.title(), badge, subline));
         if (w < 48 || sh < 44) break;
         float x = off
            ? (Math.sin(angle) < 0 ? 14.0F : sw - w - 14.0F)
            : Math.clamp((float)screen.x - w * 0.5F, 6.0F, sw - w - 6.0F);
         float y = off
            ? Math.clamp(sh * 0.5F - h * 0.5F, 6.0F, sh - h - 8.0F)
            : Math.clamp((float)screen.y - h - 6.0F, 6.0F, sh - h - 10.0F);
         Card slot = null;
         for (int i=0; i<=placed.size()*2; i++) {
            float yy = y + ((i+1)/2) * (i%2 == 1 ? -34.0F : 34.0F);
            if (yy < 4 || yy > sh - h - 8) continue;
            Card candidate = new Card(x,yy,w);
            if (placed.stream().noneMatch(candidate::overlaps)) { slot = candidate; break; }
         }
         if (slot == null) continue;
         placed.add(slot);
         int color = p.color();
         ItemStack icon = WaypointVisuals.resolveEventItem(p.title());
         float ratio = Math.max(0.0F, Math.min(1.0F, (float)(until - now) / Math.max(1L, until - m.start)));
         int subCol = seconds <= 15 ? 0xFFFF8A70 : ColorUtil.replAlpha(ColorUtil.lighter(color, 2), 0.96F);
         WaypointVisuals.drawMarkerCard(
            ctx, slot.x, slot.y, w, h, color, icon, p.title(), badge, subline, subCol, ratio, off, angle, !off
         );
      }
   }
}
