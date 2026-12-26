package dev.nevervisuals.implement.features.modules.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.api.event.events.world.PlayerLeaveWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.Render3DUtil;
import dev.nevervisuals.implement.features.modules.client.Optimizations;

/**
 * Elytra flight ribbon trails rendered via SubmitNodeCollector.
 */
public class ElytraTrails extends Module {
   private static final Identifier STAR = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/spark.png");

   private final ValueSetting length = new ValueSetting("setting.elytratrails.length.name", "setting.elytratrails.length.desc")
      .setValue(0.9F)
      .range(0.3F, 2.5F);
   private final ValueSetting width = new ValueSetting("setting.elytratrails.width.name", "setting.elytratrails.width.desc")
      .setValue(0.38F)
      .range(0.12F, 0.70F);
   private final SelectSetting colorMode = new SelectSetting("setting.elytratrails.colormode.name", "setting.elytratrails.colormode.desc")
      .value("Sync", "Rainbow", "Custom")
      .selected("Sync");
   private final ColorSetting trailColor = new ColorSetting("setting.elytratrails.color.name", "setting.elytratrails.color.desc")
      .setColor(0xFF4CC9F0)
      .visible(() -> this.colorMode.isSelected("Custom"));
   private final BooleanSetting firstPerson = new BooleanSetting("setting.elytratrails.firstperson.name", "setting.elytratrails.firstperson.desc").setValue(false);
   private final BooleanSetting otherPlayers = new BooleanSetting("setting.elytratrails.others.name", "setting.elytratrails.others.desc").setValue(true);
   private final BooleanSetting sparkles = new BooleanSetting("setting.elytratrails.sparkles.name", "setting.elytratrails.sparkles.desc").setValue(true);

   private final Map<Integer, PlayerTrail> trails = new HashMap<>();
   private final List<Sparkle> sparkleList = new ArrayList<>();
   private final Random random = new Random();

   public static ElytraTrails getInstance() {
      return Instance.get(ElytraTrails.class);
   }

   public ElytraTrails() {
      super("module.elytratrails.name", ModuleCategory.EFFECTS);
      this.setup(this.length, this.width, this.colorMode, this.trailColor, this.firstPerson, this.otherPlayers, this.sparkles);
   }

   @Override
   public void deactivate() {
      this.trails.clear();
      this.sparkleList.clear();
      super.deactivate();
   }

   @EventHandler
   public void onWorldJoin(PlayerJoinWorldEvent event) {
      this.trails.clear();
      this.sparkleList.clear();
   }

   @EventHandler
   public void onWorldLeave(PlayerLeaveWorldEvent event) {
      this.trails.clear();
      this.sparkleList.clear();
   }

   public void submitWorld(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos) {
      if (!this.isEnabled() || mc.level == null || mc.player == null) {
         return;
      }

      long now = System.currentTimeMillis();
      long maxAgeMs = Math.round(this.length.getValue() * 1000.0F);
      float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
      boolean inFirstPerson = !mc.gameRenderer.getMainCamera().isDetached();

      for (Player p : mc.level.players()) {
         if (p != mc.player && !this.otherPlayers.isValue()) {
            continue;
         }
         PlayerTrail pt = this.trails.computeIfAbsent(p.getId(), ignored -> new PlayerTrail());
         if (p.isFallFlying()) {
            Vec3 base = MathUtil.interpolate(p);
            float yawRad = (float)Math.toRadians(Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot));
            double rightX = Math.cos(yawRad);
            double rightZ = Math.sin(yawRad);
            double backX = Math.sin(yawRad);
            double backZ = -Math.cos(yawRad);
            double centerY = base.y + p.getBbHeight() * 0.55;
            Vec3 leftWing = new Vec3(base.x - rightX * 0.42 + backX * 0.25, centerY, base.z - rightZ * 0.42 + backZ * 0.25);
            Vec3 rightWing = new Vec3(base.x + rightX * 0.42 + backX * 0.25, centerY, base.z + rightZ * 0.42 + backZ * 0.25);
            if (pt.left.isEmpty() || pt.left.getLast().pos.distanceToSqr(leftWing) > 0.0025) {
               pt.left.add(new TrailPt(leftWing, now));
               pt.right.add(new TrailPt(rightWing, now));
               if (this.sparkles.isValue() && this.sparkleList.size() < 60 && this.random.nextFloat() < 0.45F) {
                  Vec3 chosen = this.random.nextBoolean() ? leftWing : rightWing;
                  this.sparkleList.add(new Sparkle(
                     chosen.x + (this.random.nextDouble() - 0.5) * 0.16,
                     chosen.y + (this.random.nextDouble() - 0.5) * 0.16,
                     chosen.z + (this.random.nextDouble() - 0.5) * 0.16,
                     now
                  ));
               }
            }
         }
      }

      // Prune expired points & map entries
      Iterator<Map.Entry<Integer, PlayerTrail>> mapIt = this.trails.entrySet().iterator();
      List<float[]> ribbonQuads = new ArrayList<>();
      float halfW = this.width.getValue() * 0.5F;

      while (mapIt.hasNext()) {
         Map.Entry<Integer, PlayerTrail> entry = mapIt.next();
         PlayerTrail pt = entry.getValue();
         pt.left.removeIf(tp -> now - tp.time > maxAgeMs);
         pt.right.removeIf(tp -> now - tp.time > maxAgeMs);
         if (pt.left.isEmpty() && pt.right.isEmpty()) {
            mapIt.remove();
            continue;
         }
         if (entry.getKey() == mc.player.getId() && inFirstPerson && !this.firstPerson.isValue()) {
            continue;
         }
         this.appendRibbonQuads(pt.left, camPos, now, maxAgeMs, halfW, ribbonQuads, 0);
         this.appendRibbonQuads(pt.right, camPos, now, maxAgeMs, halfW, ribbonQuads, 180);
      }

      if (ribbonQuads.isEmpty()) {
         return;
      }

      final float[][] snapshot = ribbonQuads.toArray(new float[0][]);
      poseStack.pushPose();
      poseStack.setIdentity();
      collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, consumer) -> {
         Matrix4f mat = pose.pose();
         for (float[] q : snapshot) {
            // Emit double-sided (CCW + CW) so RenderTypes.lightning() backface culling never hides the ribbon
            consumer.addVertex(mat, q[0], q[1], q[2]).setColor(q[12], q[13], q[14], q[15]);
            consumer.addVertex(mat, q[3], q[4], q[5]).setColor(q[12], q[13], q[14], q[15]);
            consumer.addVertex(mat, q[6], q[7], q[8]).setColor(q[16], q[17], q[18], q[19]);
            consumer.addVertex(mat, q[9], q[10], q[11]).setColor(q[16], q[17], q[18], q[19]);

            consumer.addVertex(mat, q[9], q[10], q[11]).setColor(q[16], q[17], q[18], q[19]);
            consumer.addVertex(mat, q[6], q[7], q[8]).setColor(q[16], q[17], q[18], q[19]);
            consumer.addVertex(mat, q[3], q[4], q[5]).setColor(q[12], q[13], q[14], q[15]);
            consumer.addVertex(mat, q[0], q[1], q[2]).setColor(q[12], q[13], q[14], q[15]);
         }
      });
      poseStack.popPose();
   }

   private void appendRibbonQuads(
      List<TrailPt> pts, Vec3 camPos, long now, long maxAgeMs, float halfW, List<float[]> out, int phaseDeg
   ) {
      if (pts.size() < 2) {
         return;
      }
      for (int i = 0; i < pts.size() - 1; i++) {
         TrailPt p0 = pts.get(i);
         TrailPt p1 = pts.get(i + 1);
         float life0 = 1.0F - Math.min(1.0F, (float)(now - p0.time) / maxAgeMs);
         float life1 = 1.0F - Math.min(1.0F, (float)(now - p1.time) / maxAgeMs);
         if (life0 <= 0.01F && life1 <= 0.01F) {
            continue;
         }

         float x0 = (float)(p0.pos.x - camPos.x);
         float y0 = (float)(p0.pos.y - camPos.y);
         float z0 = (float)(p0.pos.z - camPos.z);
         float x1 = (float)(p1.pos.x - camPos.x);
         float y1 = (float)(p1.pos.y - camPos.y);
         float z1 = (float)(p1.pos.z - camPos.z);

         // Camera-facing ribbon normal via tangent x viewDir with straight-flight stabilization
         float tx = x1 - x0;
         float ty = y1 - y0;
         float tz = z1 - z0;
         float vx = (x0 + x1) * 0.5F;
         float vy = (y0 + y1) * 0.5F;
         float vz = (z0 + z1) * 0.5F;
         float sx = ty * vz - tz * vy;
         float sy = tz * vx - tx * vz;
         float sz = tx * vy - ty * vx;
         float len = (float)Math.sqrt(sx * sx + sy * sy + sz * sz);
         float tLen = (float)Math.sqrt(tx * tx + ty * ty + tz * tz);
         float vLen = (float)Math.sqrt(vx * vx + vy * vy + vz * vz);
         if (len < 0.08F * Math.max(1.0E-4F, tLen * vLen)) {
            // Fallback cross with world up (or X if vertical) so straight F5 flight never collapses
            float ux = Math.abs(ty) > 0.9F * Math.max(1.0E-4F, tLen) ? 1.0F : 0.0F;
            float uy = ux == 0.0F ? 1.0F : 0.0F;
            float fx = ty * 0.0F - tz * uy;
            float fy = tz * ux - tx * 0.0F;
            float fz = tx * uy - ty * ux;
            float fLen = (float)Math.sqrt(fx * fx + fy * fy + fz * fz);
            if (fLen > 1.0E-5F) {
               sx = fx / fLen;
               sy = fy / fLen;
               sz = fz / fLen;
            } else {
               sx = 1.0F;
               sy = 0.0F;
               sz = 0.0F;
            }
         } else {
            sx /= len;
            sy /= len;
            sz /= len;
         }

         float nvx = vLen > 1.0E-5F ? vx / vLen : 0.0F;
         float nvy = vLen > 1.0E-5F ? vy / vLen : 0.0F;
         float nvz = vLen > 1.0E-5F ? vz / vLen : 0.0F;

         float w0 = halfW * life0;
         float w1 = halfW * life1;
         int c0 = this.resolveColor(i * 12 + phaseDeg);
         int c1 = this.resolveColor((i + 1) * 12 + phaseDeg);
         float r0 = ((c0 >> 16) & 0xFF) / 255.0F;
         float g0 = ((c0 >> 8) & 0xFF) / 255.0F;
         float b0 = (c0 & 0xFF) / 255.0F;
         float r1 = ((c1 >> 16) & 0xFF) / 255.0F;
         float g1 = ((c1 >> 8) & 0xFF) / 255.0F;
         float b1 = (c1 & 0xFF) / 255.0F;

         // Soft outer aura ribbon (drawn slightly further back so inner layers never Z-fight)
         float aw0 = w0 * 1.5F;
         float aw1 = w1 * 1.5F;
         float axOff = nvx * 0.008F;
         float ayOff = nvy * 0.008F;
         float azOff = nvz * 0.008F;
         out.add(new float[]{
            x0 + axOff - sx * aw0, y0 + ayOff - sy * aw0, z0 + azOff - sz * aw0,
            x0 + axOff + sx * aw0, y0 + ayOff + sy * aw0, z0 + azOff + sz * aw0,
            x1 + axOff + sx * aw1, y1 + ayOff + sy * aw1, z1 + azOff + sz * aw1,
            x1 + axOff - sx * aw1, y1 + ayOff - sy * aw1, z1 + azOff - sz * aw1,
            r0, g0, b0, life0 * 0.38F,
            r1, g1, b1, life1 * 0.38F
         });

         // Main glow ribbon
         out.add(new float[]{
            x0 - sx * w0, y0 - sy * w0, z0 - sz * w0,
            x0 + sx * w0, y0 + sy * w0, z0 + sz * w0,
            x1 + sx * w1, y1 + sy * w1, z1 + sz * w1,
            x1 - sx * w1, y1 - sy * w1, z1 - sz * w1,
            r0, g0, b0, life0 * 0.85F,
            r1, g1, b1, life1 * 0.85F
         });

         // Bright inner core ribbon (offset slightly toward camera to avoid Z-fighting)
         float cw0 = w0 * 0.42F;
         float cw1 = w1 * 0.42F;
         float cxOff = -nvx * 0.012F;
         float cyOff = -nvy * 0.012F;
         float czOff = -nvz * 0.012F;
         out.add(new float[]{
            x0 + cxOff - sx * cw0, y0 + cyOff - sy * cw0, z0 + czOff - sz * cw0,
            x0 + cxOff + sx * cw0, y0 + cyOff + sy * cw0, z0 + czOff + sz * cw0,
            x1 + cxOff + sx * cw1, y1 + cyOff + sy * cw1, z1 + czOff + sz * cw1,
            x1 + cxOff - sx * cw1, y1 + cyOff - sy * cw1, z1 + czOff - sz * cw1,
            Math.min(1.0F, r0 + 0.55F), Math.min(1.0F, g0 + 0.55F), Math.min(1.0F, b0 + 0.55F), life0 * 0.98F,
            Math.min(1.0F, r1 + 0.55F), Math.min(1.0F, g1 + 0.55F), Math.min(1.0F, b1 + 0.55F), life1 * 0.98F
         });
      }
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent event) {
      if (!this.isEnabled() || !this.sparkles.isValue() || this.sparkleList.isEmpty() || mc.level == null) {
         return;
      }
      long now = System.currentTimeMillis();
      int col = this.resolveColor(0);
      Iterator<Sparkle> it = this.sparkleList.iterator();
      int maxDraw = Optimizations.scaleParticleCount(this.sparkleList.size());
      int drawn = 0;
      while (it.hasNext()) {
         Sparkle s = it.next();
         float age = (now - s.born) / 650.0F;
         if (age >= 1.0F) {
            it.remove();
            continue;
         }
         if (drawn++ < maxDraw) {
            Render3DUtil.drawBillboardAdditive(STAR, new Vec3(s.x, s.y, s.z), 0.14F * (1.0F - age * 0.5F), ColorUtil.multAlpha(col, 1.0F - age), true);
         }
      }
   }

   private int resolveColor(int offset) {
      if (this.colorMode.isSelected("Rainbow")) {
         return ColorUtil.rainbow(8, offset, 0.85F, 1.0F, 1.0F);
      }
      if (this.colorMode.isSelected("Custom")) {
         return this.trailColor.getColor();
      }
      return ColorUtil.getClientColorFade(offset);
   }

   private record TrailPt(Vec3 pos, long time) {
   }

   private record Sparkle(double x, double y, double z, long born) {
   }

   private static final class PlayerTrail {
      final List<TrailPt> left = new ArrayList<>();
      final List<TrailPt> right = new ArrayList<>();
   }
}
