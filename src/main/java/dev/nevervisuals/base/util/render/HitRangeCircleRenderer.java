package dev.nevervisuals.base.util.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.nevervisuals.implement.features.modules.visuals.HitRange;
import dev.nevervisuals.mixins.accessor.RenderTypeAccessor;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class HitRangeCircleRenderer {
   private static final RenderType LINES = makeType(RenderPipelines.LINES, "hitrange_lines");
   private static final RenderType QUADS = makeType(RenderPipelines.DEBUG_QUADS, "hitrange_quads");
   private static final Int2ObjectMap<RenderType> PLAYER_TRIANGLE_FANS = new Int2ObjectOpenHashMap<>();
   private static final List<Angle> ANGLES = new ArrayList<>();

   private static float lastRadius = -1.0F;
   private static String lastMode = "";
   private static float lastThickness = -1.0F;
   private static int lastSegments = -1;

   private HitRangeCircleRenderer() {
   }

   public static RenderType getCurrentType(HitRange mod, AvatarRenderState state) {
      String mode = mod.renderMode.getSelected();
      return switch (mode) {
         case "Line" -> LINES;
         case "Disc" -> PLAYER_TRIANGLE_FANS.computeIfAbsent(state.id, id -> makeType(RenderPipelines.DEBUG_TRIANGLE_FAN, "hitrange_disc_" + id));
         default -> QUADS;
      };
   }

   public static void drawCircle(HitRange mod, PoseStack.Pose pose, VertexConsumer vc, AvatarRenderState state) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null || mod == null || !mod.isEnabled()) {
         return;
      }

      ensureAngles(mod);
      if (ANGLES.isEmpty()) {
         return;
      }

      Vec3 targetPos = new Vec3(state.x, state.y, state.z);
      int argb = mod.color.getColor();
      if (mod.randomColors.isValue()) {
         String name = state.scoreText == null ? String.valueOf(state.id) : state.scoreText.getString();
         argb = name.hashCode() | 0xFF000000;
      } else if (mod.colorWhenInRange.isValue() && state.id != player.getId() && targetPos.closerThan(player.position(), mod.radius.getValue())) {
         argb = mod.inRangeColor.getColor();
      }

      float y = (state.isDiscrete ? 0.125F : 0.0F) + mod.height.getValue();
      String mode = mod.renderMode.getSelected();
      Matrix4f m = pose.pose();

      switch (mode) {
         case "Line" -> {
            int count = ANGLES.size();
            for (int i = 0; i < count; i++) {
               Angle a = ANGLES.get(i);
               Angle b = ANGLES.get((i + 1) % count);
               float nx = b.dx - a.dx;
               float nz = b.dz - a.dz;
               float len = Mth.sqrt(nx * nx + nz * nz);
               if (len > 1.0E-5F) {
                  nx /= len;
                  nz /= len;
               } else {
                  nx = 1.0F;
                  nz = 0.0F;
               }
               vc.addVertex(m, a.dx, y, a.dz).setColor(argb).setNormal(pose, nx, 0.0F, nz).setLineWidth(2.0F);
               vc.addVertex(m, b.dx, y, b.dz).setColor(argb).setNormal(pose, nx, 0.0F, nz).setLineWidth(2.0F);
            }
         }
         case "Disc" -> {
            vc.addVertex(m, 0.0F, y, 0.0F).setColor(argb);
            for (Angle a : ANGLES) {
               vc.addVertex(m, a.dx, y, a.dz).setColor(argb);
            }
            Angle first = ANGLES.getFirst();
            vc.addVertex(m, first.dx, y, first.dz).setColor(argb);
         }
         default -> {
            for (int i = 0; i < ANGLES.size(); i += 2) {
               int nextInner = (i + 2) % ANGLES.size();
               int nextOuter = (i + 3) % ANGLES.size();
               Angle i0 = ANGLES.get(i);
               Angle o0 = ANGLES.get(i + 1);
               Angle i1 = ANGLES.get(nextInner);
               Angle o1 = ANGLES.get(nextOuter);

               vc.addVertex(m, i0.dx, y, i0.dz).setColor(argb);
               vc.addVertex(m, o0.dx, y, o0.dz).setColor(argb);
               vc.addVertex(m, o1.dx, y, o1.dz).setColor(argb);
               vc.addVertex(m, i1.dx, y, i1.dz).setColor(argb);
            }
         }
      }
   }

   private static void ensureAngles(HitRange mod) {
      float radius = mod.radius.getValue();
      String mode = mod.renderMode.getSelected();
      float thick = mod.thickness.getValue();
      int segs = Math.max(8, mod.circleSegments.getInt());

      if (radius == lastRadius && thick == lastThickness && segs == lastSegments && mode.equals(lastMode) && !ANGLES.isEmpty()) {
         return;
      }

      lastRadius = radius;
      lastMode = mode;
      lastThickness = thick;
      lastSegments = segs;
      ANGLES.clear();

      if ("Thick".equals(mode)) {
         float rIn = Math.max(0.05F, radius - thick * 0.5F);
         float rOut = rIn + thick;
         for (int i = 0; i < segs; i++) {
            double rad = (Math.PI * 2.0) * i / segs;
            float s = Mth.sin(rad);
            float c = Mth.cos(rad);
            ANGLES.add(new Angle(rIn * s, rIn * c));
            ANGLES.add(new Angle(rOut * s, rOut * c));
         }
      } else {
         for (int i = 0; i < segs; i++) {
            double rad = (Math.PI * 2.0) * i / segs;
            ANGLES.add(new Angle(radius * Mth.sin(rad), radius * Mth.cos(rad)));
         }
      }
   }

   private static RenderType makeType(RenderPipeline pipeline, String id) {
      RenderSetup setup = RenderSetup.builder(pipeline)
         .useLightmap()
         .useOverlay()
         .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
         .createRenderSetup();
      return RenderTypeAccessor.of(id, setup);
   }

   private record Angle(float dx, float dz) {
   }
}
