package dev.nevervisuals.implement.features.modules.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.EventAttack;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.api.event.events.world.PlayerLeaveWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;

/**
 * Expanding hit wave rings rendered via SubmitNodeCollector.
 */
public class HitWaves extends Module {
   private static final int MAX_WAVES = 5;
   private static final int MAX_BLOCKS_PER_WAVE = 600;
   private static final float BAND_THICKNESS = 1.0F;

   private final ValueSetting radius = new ValueSetting("setting.hitwaves.radius.name", "setting.hitwaves.radius.desc")
      .setValue(6.0F)
      .range(3.0F, 12.0F);
   private final ValueSetting speed = new ValueSetting("setting.hitwaves.speed.name", "setting.hitwaves.speed.desc")
      .setValue(7.5F)
      .range(2.0F, 15.0F);
   private final ValueSetting fillAlpha = new ValueSetting("setting.hitwaves.alpha.name", "setting.hitwaves.alpha.desc")
      .setValue(0.35F)
      .range(0.1F, 0.8F);
   private final BooleanSetting outline = new BooleanSetting("setting.hitwaves.outline.name", "setting.hitwaves.outline.desc")
      .setValue(true);
   private final SelectSetting colorMode = new SelectSetting("setting.hitwaves.colormode.name", "setting.hitwaves.colormode.desc")
      .value("Sync", "Custom")
      .selected("Sync");
   private final ColorSetting waveColor = new ColorSetting("setting.hitwaves.color.name", "setting.hitwaves.color.desc")
      .setColor(0xFF4CC9F0)
      .visible(() -> this.colorMode.isSelected("Custom"));

   private final List<Wave> waves = new ArrayList<>();

   public static HitWaves getInstance() {
      return Instance.get(HitWaves.class);
   }

   public HitWaves() {
      super("module.hitwaves.name", ModuleCategory.EFFECTS);
      this.setup(this.radius, this.speed, this.fillAlpha, this.outline, this.colorMode, this.waveColor);
   }

   @Override
   public void deactivate() {
      this.waves.clear();
      super.deactivate();
   }

   @EventHandler
   public void onWorldJoin(PlayerJoinWorldEvent event) {
      this.waves.clear();
   }

   @EventHandler
   public void onWorldLeave(PlayerLeaveWorldEvent event) {
      this.waves.clear();
   }

   @EventHandler
   public void onAttack(EventAttack event) {
      if (!this.isEnabled() || !event.isPre() || mc.level == null || !(event.getTarget() instanceof LivingEntity target)) {
         return;
      }
      Vec3 center = target.position();
      float r = this.radius.getValue();
      float spd = Math.max(0.5F, this.speed.getValue());
      List<BlockPos> blocks = collectSurfaceBlocks(center, r);
      if (blocks.isEmpty()) {
         return;
      }
      int col = this.colorMode.isSelected("Custom") ? this.waveColor.getColor() : ColorUtil.getClientColor();
      this.waves.add(new Wave(center, r, spd, r / spd, col, System.currentTimeMillis(), blocks));
      while (this.waves.size() > MAX_WAVES) {
         this.waves.removeFirst();
      }
   }

   private static List<BlockPos> collectSurfaceBlocks(Vec3 center, float radius) {
      List<BlockPos> out = new ArrayList<>();
      if (mc.level == null) {
         return out;
      }
      int ir = Mth.ceil(radius);
      int cx = Mth.floor(center.x);
      int cy = Mth.floor(center.y);
      int cz = Mth.floor(center.z);
      double rSq = radius * radius;
      BlockPos.MutableBlockPos belowPos = new BlockPos.MutableBlockPos();
      BlockPos.MutableBlockPos abovePos = new BlockPos.MutableBlockPos();

      for (int dx = -ir; dx <= ir && out.size() < MAX_BLOCKS_PER_WAVE; dx++) {
         for (int dz = -ir; dz <= ir && out.size() < MAX_BLOCKS_PER_WAVE; dz++) {
            double hSq = dx * dx + dz * dz;
            if (hSq > rSq) {
               continue;
            }
            for (int dy = 2; dy >= -3; dy--) {
               belowPos.set(cx + dx, cy + dy, cz + dz);
               abovePos.set(cx + dx, cy + dy + 1, cz + dz);
               BlockState below = mc.level.getBlockState(belowPos);
               BlockState above = mc.level.getBlockState(abovePos);
               if (!below.isAir() && above.isAir() && !below.getCollisionShape(mc.level, belowPos).isEmpty()) {
                  out.add(belowPos.immutable());
                  break;
               }
            }
         }
      }
      return out;
   }

   public void submitWorld(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos) {
      if (!this.isEnabled() || this.waves.isEmpty() || mc.level == null) {
         return;
      }

      long now = System.currentTimeMillis();
      float baseFill = this.fillAlpha.getValue();
      boolean drawOutline = this.outline.isValue();

      // Snapshot quad coordinates + colors (x, z, y, argb) and line outlines before lambda runs
      List<float[]> quads = new ArrayList<>();
      Iterator<Wave> it = this.waves.iterator();
      while (it.hasNext()) {
         Wave wave = it.next();
         float elapsed = (now - wave.startMs) / 1000.0F;
         if (elapsed > wave.durationSec) {
            it.remove();
            continue;
         }
         float currentR = Math.min(elapsed * wave.speed, wave.radius);
         float endFadeWindow = Math.max(wave.durationSec * 0.35F, 0.01F);
         float endFade = Mth.clamp((wave.durationSec - elapsed) / endFadeWindow, 0.0F, 1.0F);
         int r = (wave.color >> 16) & 0xFF;
         int g = (wave.color >> 8) & 0xFF;
         int b = wave.color & 0xFF;

         for (BlockPos pos : wave.blocks) {
            double bx = pos.getX() + 0.5;
            double by = pos.getY() + 1.004;
            double bz = pos.getZ() + 0.5;
            float dist = (float)Math.sqrt(wave.center.distanceToSqr(bx, pos.getY() + 0.5, bz));
            if (dist > wave.radius) {
               continue;
            }
            float delta = Math.abs(dist - currentR);
            if (delta > BAND_THICKNESS) {
               continue;
            }
            float bandAlpha = (1.0F - delta / BAND_THICKNESS) * endFade;
            if (bandAlpha <= 0.02F) {
               continue;
            }
            float a = Mth.clamp(bandAlpha * baseFill, 0.0F, 0.95F);
            quads.add(new float[]{
               (float)(pos.getX() - camPos.x),
               (float)(by - camPos.y),
               (float)(pos.getZ() - camPos.z),
               r / 255.0F, g / 255.0F, b / 255.0F, a,
               bandAlpha
            });
         }
      }

      if (quads.isEmpty()) {
         return;
      }

      final float[][] snapshot = quads.toArray(new float[0][]);
      poseStack.pushPose();
      poseStack.setIdentity();
      collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, consumer) -> {
         Matrix4f mat = pose.pose();
         for (float[] q : snapshot) {
            float x0 = q[0];
            float y = q[1];
            float z0 = q[2];
            float x1 = x0 + 1.0F;
            float z1 = z0 + 1.0F;
            float r = q[3];
            float g = q[4];
            float b = q[5];
            float a = q[6];
            consumer.addVertex(mat, x0, y, z0).setColor(r, g, b, a);
            consumer.addVertex(mat, x0, y, z1).setColor(r, g, b, a);
            consumer.addVertex(mat, x1, y, z1).setColor(r, g, b, a);
            consumer.addVertex(mat, x1, y, z0).setColor(r, g, b, a);

            if (drawOutline) {
               float rimA = Mth.clamp(q[7] * 0.85F, 0.0F, 1.0F);
               float t = 0.02F;
               float oy = y + 0.002F;
               emitQuad(consumer, mat, x0, oy, z0, x1, oy, z0 + t, r, g, b, rimA);
               emitQuad(consumer, mat, x0, oy, z1 - t, x1, oy, z1, r, g, b, rimA);
               emitQuad(consumer, mat, x0, oy, z0 + t, x0 + t, oy, z1 - t, r, g, b, rimA);
               emitQuad(consumer, mat, x1 - t, oy, z0 + t, x1, oy, z1 - t, r, g, b, rimA);
            }
         }
      });
      poseStack.popPose();
   }

   private static void emitQuad(
      VertexConsumer vc, Matrix4f mat,
      float x0, float y0, float z0, float x1, float y1, float z1,
      float r, float g, float b, float a
   ) {
      vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a);
      vc.addVertex(mat, x0, y1, z1).setColor(r, g, b, a);
      vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
      vc.addVertex(mat, x1, y0, z0).setColor(r, g, b, a);
   }

   private record Wave(Vec3 center, float radius, float speed, float durationSec, int color, long startMs, List<BlockPos> blocks) {
   }
}
