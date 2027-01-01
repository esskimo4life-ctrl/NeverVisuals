package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.TerrainShard;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Renders REAL 1:1 3D kill effect geometry inside Studio3DStage by routing
 * EffectRenderContext's POS_COL streams straight into Studio's opaque & additive BufferBuilders.
 */
public final class StudioKillPreview {
   private static final List<TerrainShard> PREVIEW_SHARDS = buildShards();

   private StudioKillPreview() {
   }

   private static List<TerrainShard> buildShards() {
      Random rnd = new Random(1337L);
      List<TerrainShard> out = new ArrayList<>(48);
      for (int i = 0; i < 48; i++) {
         double a = (Math.PI * 2.0 * i / 48.0) + (rnd.nextDouble() - 0.5) * 0.3;
         double spd = 1.6 + rnd.nextDouble() * 3.0;
         out.add(new TerrainShard(
            Math.cos(a) * 0.25, 0.25 + rnd.nextDouble() * 0.4, Math.sin(a) * 0.25,
            Math.cos(a) * spd, 2.2 + rnd.nextDouble() * 3.2, Math.sin(a) * spd,
            0.05 + rnd.nextDouble() * 0.05, 0.05 + rnd.nextDouble() * 0.05, 0.05 + rnd.nextDouble() * 0.05,
            rnd.nextDouble() * 3.14, rnd.nextDouble() * 3.14, rnd.nextDouble() * 3.14,
            rnd.nextDouble() * 5.0, rnd.nextDouble() * 5.0, rnd.nextDouble() * 5.0,
            0xFFFFFF, rnd.nextDouble() * Math.PI * 2.0, (i % 3 == 0)
         ));
      }
      return out;
   }

   /**
    * Renders ONLY the opaque/translucent shaded 3D geometry pass OR the additive energy pass,
    * keeping proper depth-testing for solid 3D models inside Studio.
    */
   public static void render(
      KillEffectMode mode,
      BufferBuilder targetVb,
      boolean energyPass,
      double ox, double floor, double oz,
      double t, double sec, int primaryRgb
   ) {
      if (mode == null || targetVb == null) {
         return;
      }
      int rgb = primaryRgb == 0 ? mode.defaultColorRgb : (primaryRgb & 0xFFFFFF);
      double durSec = mode.durationNanos * 1.0E-9;
      double clampedT = Math.max(0.0, Math.min(1.0, t));
      double localSec = clampedT * durSec;

      PoseStack ps = new PoseStack();
      // Gently scale huge world scenes so they frame cleanly inside Studio viewport
      float scale = switch (mode) {
         case BUS, TRAIN -> 0.42F;
         case DRAGON_SWOOP -> 0.52F;
         case ORBITAL_STRIKE, DIVINE_WRATH -> 0.62F;
         case UFO -> 0.62F;
         case ANVIL_DROP -> 0.68F;
         case END_PORTAL -> 0.72F;
         case DARK_GRASP -> 0.78F;
         case COFFIN -> 0.76F;
         case GRAVE, TOILET -> 0.78F;
         default -> 0.75F;
      };
      ps.translate((float)ox, (float)floor, (float)oz);
      ps.scale(scale, scale, scale);

      StudioVertexSink sink = new StudioVertexSink(targetVb);
      EffectRenderContext ctx = new EffectRenderContext(
         ps,
         Vec3.ZERO,
         c -> { if (!energyPass) c.accept(ps.last(), sink); },
         c -> { if (!energyPass) c.accept(ps.last(), sink); },
         c -> { if (energyPass) c.accept(ps.last(), sink); },
         s -> {},
         (id, c) -> {},
         (id, c) -> {},
         (id, c) -> {}
      );

      // Try ExtraKillVisual first (covers 10 full 3D scenes 1:1!)
      if (ExtraKillVisual.render(mode, ctx, 0.0, 0.0, 0.0, clampedT, localSec, rgb, PREVIEW_SHARDS)) {
         return;
      }

      switch (mode) {
         case GRAVE -> GraveScene.render(ctx, 0.0, 0.0, 0.0, 0.35, clampedT, localSec, durSec, rgb, 1.0, null, PREVIEW_SHARDS);
         case TOILET -> ToiletScene.render(ctx, 0.0, 0.0, -ToiletScene.DIST_AHEAD, 0.0, clampedT, localSec, durSec, 1.0, null, PREVIEW_SHARDS);
         case BUS -> Van.draw(ctx, 0.0, 0.0, 1.8, 0.2, localSec, 1.0, rgb);
         case TRAIN -> TrainScene.render(ctx, 0.0, 0.0, 0.0, 0.25, clampedT, localSec, durSec, 1.0, null, PREVIEW_SHARDS);
         case SINGULARITY -> renderSingularityPreview(ctx, clampedT, localSec, rgb);
         case METEOR -> renderMeteorPreview(ctx, clampedT, localSec, rgb);
         case SLASH -> renderSlashPreview(ctx, clampedT, localSec, rgb);
         case FREEZE -> renderFreezePreview(ctx, clampedT, localSec);
         case PIANO -> renderPianoPreview(ctx, clampedT, localSec);
         case TORNADO -> renderTornadoPreview(ctx, clampedT, localSec, rgb);
         case SHAHED -> renderShahedPreview(ctx, clampedT, localSec);
         default -> renderGenericBurstPreview(ctx, clampedT, localSec, rgb);
      }
   }

   private static void renderSingularityPreview(EffectRenderContext ctx, double t, double sec, int rgb) {
      double cy = 1.45;
      double r = 0.62 * KillMeshHelper.easeOutBack(Math.min(1.0, t / 0.18));
      ctx.submitQuads((p, vc) ->
         KillMeshHelper.emitShadedSphere(p.pose(), vc, 0, cy, 0, r, 12, 20, 0x05020A, 1.0, false, 0, 0, 1.0)
      );
      ctx.submitEnergyQuads((p, vc) -> {
         Matrix4f m = p.pose();
         EffectModels.disk(m, vc, new Vec3(0, cy, 0), r, sec, 0.92, rgb);
         KillMeshHelper.emitTiltedRing(m, vc, 0, cy, 0, r * 1.15, r * 2.55, 32, rgb, 0.85, sec * 2.2, 0.34, 0.18);
         KillMeshHelper.emitTiltedRing(m, vc, 0, cy, 0, r * 1.05, r * 1.95, 28, 0xE9D5FF, 0.72, -sec * 3.0, 1.38, 0.0);
      });
   }

   private static void renderMeteorPreview(EffectRenderContext ctx, double t, double sec, int rgb) {
      double impactAt = 0.42;
      if (t < impactAt) {
         double u = t / impactAt;
         double mx = 1.8 * (1.0 - u), my = 0.7 + 5.2 * (1.0 - u * u), mz = 0.8 * (1.0 - u);
         ctx.submitQuads((p, vc) -> EffectModels.rock(p.pose(), vc, mx, my, mz, 0.68, 0.62, 0.56, sec * 2.0, sec * 1.4, 0.3, 0x4E362C, 1.0, 1.0, true));
         ctx.submitEnergyQuads((p, vc) -> {
            KillMeshHelper.emitTube(p.pose(), vc, new Vec3(mx - 0.15, my - 0.4, mz - 0.1), new Vec3(mx + 1.2, my + 2.6, mz + 0.6), 0.68, 0.12, 10, rgb, 0.65, false, 1.0);
            KillMeshHelper.emitShadedSphere(p.pose(), vc, mx, my - 0.2, mz, 0.56, 8, 10, 0xFFE08A, 0.72, false, 0, 0, 1.0);
         });
      } else {
         double u = (t - impactAt) / (1.0 - impactAt);
         float sf = (float)(1.0 - u);
         ctx.submitQuads((p, vc) -> {
            for (int b = 0; b < 8; b++) {
               double a = b * (Math.PI * 2.0 / 8.0);
               EffectModels.rock(p.pose(), vc, Math.cos(a) * 1.3, 0.18, Math.sin(a) * 1.3, 0.26, 0.16, 0.22, 0.2, a, 0.0, 0x2E2421, sf, 1.0, false);
            }
         });
         ctx.submitEnergyQuads((p, vc) -> {
            KillMeshHelper.emitFlatRing(p.pose(), vc, 0, 0.08, 0, 0.2, 1.6 + u * 2.2, 32, 0xFF5514, sf * 0.85, sec * 1.6);
            KillMeshHelper.emitShadedSphere(p.pose(), vc, 0, 0.4 + u * 1.4, 0, 0.5 + u * 0.8, 8, 10, 0xFFAA33, sf * 0.65, false, 0, 0, 1.0);
         });
      }
   }

   private static void renderSlashPreview(EffectRenderContext ctx, double t, double sec, int rgb) {
      double[] tilts = {0.48, -0.58, 0.14, 0.92, -0.88, 0.02};
      double[] yaws = {0.30, -0.65, 1.15, -1.25, 0.78, -0.18};
      ctx.submitEnergyQuads((p, vc) -> {
         Matrix4f m = p.pose();
         for (int k = 0; k < 6; k++) {
            double local = ((t * 1.5 - k * 0.08) % 1.0 + 1.0) % 1.0;
            if (local > 0.55) continue;
            double alpha = Math.sin((local / 0.55) * Math.PI);
            double cy = 0.65 + (k % 3) * 0.36;
            int col = k % 2 == 0 ? rgb : 0x67E8F9;
            double cY = Math.cos(yaws[k]), sY = Math.sin(yaws[k]), cT = Math.cos(tilts[k]), sT = Math.sin(tilts[k]);
            KillMeshHelper.emitBeam(m, vc, -1.5 * cY, cy - 1.5 * sT, -1.5 * sY, 1.5 * cY, cy + 1.5 * sT, 1.5 * sY, 0.045 * alpha, KillMeshHelper.argb(col, alpha * 0.92));
            KillMeshHelper.emitBeam(m, vc, -1.5 * cY, cy - 1.5 * sT, -1.5 * sY, 1.5 * cY, cy + 1.5 * sT, 1.5 * sY, 0.018 * alpha, KillMeshHelper.argb(0xFFFFFF, alpha));
         }
      });
   }

   private static void renderFreezePreview(EffectRenderContext ctx, double t, double sec) {
      float grow = (float)Math.min(1.0, t / 0.22);
      ctx.submitQuads((p, vc) -> {
         Matrix4f m = p.pose();
         KillMeshHelper.emitShadedBox(m, vc, 0, 1.05 * grow, 0, 0.52, 1.05 * grow, 0.52, 0, sec * 0.4, 0, 0x7CE8FF, 0.72, 24, 0.7, 0.3, 1.0);
         for (int i = 0; i < 6; i++) {
            double a = i * (Math.PI * 2.0 / 6.0) + sec * 0.2;
            KillMeshHelper.emitShadedBox(m, vc, Math.cos(a) * 0.65, 0.55 * grow, Math.sin(a) * 0.65, 0.14, 0.55 * grow, 0.14, Math.sin(a) * 0.3, a, Math.cos(a) * 0.3, 0xB8F0FF, 0.82, 24, 0.6, 0.25, 1.0);
         }
      });
   }

   private static void renderPianoPreview(EffectRenderContext ctx, double t, double sec) {
      double impactAt = 0.35;
      double y = t < impactAt ? 4.8 * (1.0 - (t / impactAt) * (t / impactAt)) : Math.max(0.0, Math.sin((t - impactAt) * 14.0) * 0.16 * (1.0 - t));
      ctx.submitQuads((p, vc) -> {
         Matrix4f m = p.pose();
         KillMeshHelper.emitShadedBox(m, vc, 0, y + 0.92, 0, 0.95, 0.26, 0.75, 0, 0.3, 0, 0x18181D, 1.0, 28, 0.6, 0.2, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, 0, y + 0.88, 0.78, 0.88, 0.08, 0.16, 0, 0.3, 0, 0xF8FAFC, 1.0, 20, 0.4, 0.2, 1.0);
         for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
               KillMeshHelper.emitShadedBox(m, vc, sx * 0.72, y + 0.36, sz * 0.52, 0.07, 0.36, 0.07, 0, 0.3, 0, 0x111216, 1.0, 14, 0.3, 0.1, 1.0);
            }
         }
      });
      if (t >= impactAt) {
         ctx.submitEnergyQuads((p, vc) -> {
            for (int n = 0; n < 5; n++) {
               double a = n * (Math.PI * 2.0 / 5.0) + sec * 1.4;
               double ny = 1.2 + ((t - impactAt) * 2.8 + n * 0.2) % 2.2;
               KillMeshHelper.emitShadedBox(p.pose(), vc, Math.cos(a) * 0.9, ny, Math.sin(a) * 0.9, 0.08, 0.08, 0.05, 0, a, 0.2, 0xFDE047, 0.9, 20, 0.5, 0.2, 1.0);
            }
         });
      }
   }

   private static void renderTornadoPreview(EffectRenderContext ctx, double t, double sec, int rgb) {
      ctx.submitEnergyQuads((p, vc) -> {
         Matrix4f m = p.pose();
         for (int k = 0; k < 10; k++) {
            double y = 0.2 + k * 0.38;
            double rad = 0.35 + k * 0.16;
            double sx = Math.sin(sec * 3.0 + k * 0.6) * 0.18;
            KillMeshHelper.emitFlatRing(m, vc, sx, y, 0, rad * 0.72, rad, 24, rgb, 0.55 + k * 0.03, sec * (4.0 - k * 0.25) + k);
         }
      });
   }

   private static void renderShahedPreview(EffectRenderContext ctx, double t, double sec) {
      double u = Math.min(1.0, t / 0.55);
      double y = 4.6 * (1.0 - u) + 0.5;
      double z = -3.8 * (1.0 - u);
      ctx.submitQuads((p, vc) -> {
         Matrix4f m = new Matrix4f(p.pose()).translate(0, (float)y, (float)z).rotateX(0.58F);
         // Iconic delta-wing Shahed silhouette
         KillMeshHelper.emitShadedBox(m, vc, 0, 0, 0, 0.14, 0.12, 1.15, 0, 0, 0, 0x6B7280, 1.0, 18, 0.4, 0.18, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, -0.58, 0, -0.35, 0.56, 0.04, 0.36, 0, 0.45, 0, 0x4B5563, 1.0, 16, 0.35, 0.15, 1.0);
         KillMeshHelper.emitShadedBox(m, vc, 0.58, 0, -0.35, 0.56, 0.04, 0.36, 0, -0.45, 0, 0x4B5563, 1.0, 16, 0.35, 0.15, 1.0);
      });
      if (t >= 0.52) {
         double st = (t - 0.52) / 0.48;
         ctx.submitEnergyQuads((p, vc) -> {
            KillMeshHelper.emitShadedSphere(p.pose(), vc, 0, 0.6 + st * 1.2, 0, 0.45 + st * 1.15, 8, 12, 0xFF7B24, (1.0 - st) * 0.85, false, 0, 0, 1.0);
            KillMeshHelper.emitFlatRing(p.pose(), vc, 0, 0.1, 0, 0.2, 0.6 + st * 2.8, 28, 0xFDE047, (1.0 - st) * 0.9, sec);
         });
      }
   }

   private static void renderGenericBurstPreview(EffectRenderContext ctx, double t, double sec, int rgb) {
      float fade = (float)Math.sin(t * Math.PI);
      ctx.submitEnergyQuads((p, vc) -> {
         Matrix4f m = p.pose();
         KillMeshHelper.emitFlatRing(m, vc, 0, 0.08, 0, 0.2, 0.4 + t * 2.2, 32, rgb, fade * 0.88, sec * 1.5);
         KillMeshHelper.emitTiltedRing(m, vc, 0, 1.1, 0, 0.55, 0.72, 24, rgb, fade * 0.80, sec * 2.6, 0.45, 0.2);
      });
   }

   private static final class StudioVertexSink implements VertexConsumer {
      private final BufferBuilder out;
      private float x, y, z;

      StudioVertexSink(BufferBuilder out) {
         this.out = out;
      }

      @Override
      public VertexConsumer addVertex(float x, float y, float z) {
         this.x = x; this.y = y; this.z = z;
         return this;
      }

      @Override
      public VertexConsumer setColor(int r, int g, int b, int a) {
         this.out.addVertex(this.x, this.y, this.z).setColor(r, g, b, a);
         return this;
      }

      @Override
      public VertexConsumer setColor(int argb) {
         this.out.addVertex(this.x, this.y, this.z).setColor(argb);
         return this;
      }

      @Override
      public VertexConsumer setUv(float u, float v) { return this; }

      @Override
      public VertexConsumer setUv1(int u, int v) { return this; }

      @Override
      public VertexConsumer setUv2(int u, int v) { return this; }

      @Override
      public VertexConsumer setNormal(float nx, float ny, float nz) { return this; }

      @Override
      public VertexConsumer setLineWidth(float width) { return this; }
   }
}
