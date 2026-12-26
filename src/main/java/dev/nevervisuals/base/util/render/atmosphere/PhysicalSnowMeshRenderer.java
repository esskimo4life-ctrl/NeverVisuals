package dev.nevervisuals.base.util.render.atmosphere;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.nevervisuals.implement.features.modules.world.Atmosphere;
import dev.nevervisuals.mixins.accessor.RenderTypeAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Renders 3D depth-writing physical snow blanket, beveled snow overhang skirts, and kicked-up snow clumps.
 */
public final class PhysicalSnowMeshRenderer {
   public static final int MESH_RADIUS = 18;
   private static final int NEAR_SUBDIV_RADIUS = 11;

   private static final RenderPipeline SNOW_BLANKET_PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
      .withLocation(Identifier.parse("nevervisuals:pipeline/physical_snow_blanket"))
      .withVertexShader("core/position_color")
      .withFragmentShader("core/position_color")
      .withBlend(BlendFunction.TRANSLUCENT)
      .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
      .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
      .withDepthWrite(true)
      .withCull(false)
      .build();

   private static final RenderPipeline SNOW_CLUMPS_PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
      .withLocation(Identifier.parse("nevervisuals:pipeline/physical_snow_clumps"))
      .withVertexShader("core/position_color")
      .withFragmentShader("core/position_color")
      .withBlend(BlendFunction.TRANSLUCENT)
      .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
      .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
      .withDepthWrite(false)
      .withCull(false)
      .build();

   private static final RenderType SNOW_BLANKET_TYPE = RenderTypeAccessor.of(
      "nevervisuals_physical_snow_blanket",
      RenderSetup.builder(SNOW_BLANKET_PIPELINE).sortOnUpload().createRenderSetup()
   );

   private static final RenderType SNOW_CLUMPS_TYPE = RenderTypeAccessor.of(
      "nevervisuals_physical_snow_clumps",
      RenderSetup.builder(SNOW_CLUMPS_PIPELINE).sortOnUpload().createRenderSetup()
   );

   private PhysicalSnowMeshRenderer() {
   }

   public static void submitWorld(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos) {
      Minecraft mc = Minecraft.getInstance();
      Atmosphere mod = Atmosphere.getInstance();
      ClientLevel level = mc.level;
      if (mod == null || !mod.isEnabled() || mod.currentMode() != Atmosphere.Mode.SNOW || level == null) {
         return;
      }
      SnowFieldSimulation field = AtmospherePostPipeline.snowField();
      if (field == null || !field.isActive()) {
         return;
      }
      float maxThick = 0.045F + 0.145F * (mod.snowDepth.getValue() / 100.0F);
      if (maxThick <= 0.01F) {
         return;
      }

      int camBx = Mth.floor(camPos.x);
      int camBz = Mth.floor(camPos.z);
      BlockPos.MutableBlockPos lightPos = new BlockPos.MutableBlockPos();

      collector.submitCustomGeometry(poseStack, SNOW_BLANKET_TYPE, (pose, vc) -> {
         Matrix4f mat = pose.pose();
         for (int dz = -MESH_RADIUS; dz <= MESH_RADIUS; dz++) {
            int wz = camBz + dz;
            for (int dx = -MESH_RADIUS; dx <= MESH_RADIUS; dx++) {
               int wx = camBx + dx;
               double dist = Math.hypot(dx, dz);
               if (dist > MESH_RADIUS || !field.blockCanHoldSnow(wx, wz)) {
                  continue;
               }
               float surfY = field.blockSurfaceY(wx, wz);
               if (surfY <= -4000.0F) {
                  continue;
               }
               float distFade = 1.0F - smooth(14.5F, (float) MESH_RADIUS, (float) dist);
               float localThick = maxThick * distFade;
               if (localThick <= 0.004F) {
                  continue;
               }

               lightPos.set(wx, Mth.floor(surfY) + 1, wz);
               int skyLight = level.getBrightness(LightLayer.SKY, lightPos);
               int blockLight = level.getBrightness(LightLayer.BLOCK, lightPos);
               float skyBright = Math.max(0.45F, 0.45F + 0.55F * Math.max(skyLight - level.getSkyDarken(), blockLight) / 15.0F);
               float alpha = Mth.clamp(distFade * 0.96F, 0.0F, 0.96F);

               int subdiv = dist <= NEAR_SUBDIV_RADIUS ? 2 : 1;
               double step = 1.0 / subdiv;
               double relY = surfY - camPos.y + 0.004;

               for (int sz = 0; sz < subdiv; sz++) {
                  double z0 = wz + sz * step;
                  double z1 = z0 + step;
                  for (int sx = 0; sx < subdiv; sx++) {
                     double x0 = wx + sx * step;
                     double x1 = x0 + step;
                     double h00 = field.sampleWorldHeightMeters(x0, z0, localThick);
                     double h10 = field.sampleWorldHeightMeters(x1, z0, localThick);
                     double h11 = field.sampleWorldHeightMeters(x1, z1, localThick);
                     double h01 = field.sampleWorldHeightMeters(x0, z1, localThick);

                     int c00 = shadeSnowVertex(field, x0, z0, h00, localThick, skyBright, alpha);
                     int c10 = shadeSnowVertex(field, x1, z0, h10, localThick, skyBright, alpha);
                     int c11 = shadeSnowVertex(field, x1, z1, h11, localThick, skyBright, alpha);
                     int c01 = shadeSnowVertex(field, x0, z1, h01, localThick, skyBright, alpha);

                     vtx(mat, vc, x0 - camPos.x, relY + h00, z0 - camPos.z, c00);
                     vtx(mat, vc, x0 - camPos.x, relY + h01, z1 - camPos.z, c01);
                     vtx(mat, vc, x1 - camPos.x, relY + h11, z1 - camPos.z, c11);
                     vtx(mat, vc, x1 - camPos.x, relY + h10, z0 - camPos.z, c10);
                  }
               }

               // 3D beveled snow overhang skirts on exposed block ledges
               emitSkirtIfExposed(mat, vc, field, camPos, wx, wz, surfY, localThick, skyBright, alpha);
            }
         }
      });

      // Physical kicked-up snow clumps
      if (mod.snowPhysics.isValue()) {
         SnowFieldSimulation.Clump[] clumps = field.clumps();
         collector.submitCustomGeometry(poseStack, SNOW_CLUMPS_TYPE, (pose, vc) -> {
            Matrix4f mat = pose.pose();
            for (SnowFieldSimulation.Clump c : clumps) {
               if (!c.active) {
                  continue;
               }
               float fade = 1.0F - smooth(0.55F, 1.0F, c.age / c.maxAge);
               if (fade <= 0.02F) {
                  continue;
               }
               double rx = c.x - camPos.x;
               double ry = c.y - camPos.y;
               double rz = c.z - camPos.z;
               if (rx * rx + ry * ry + rz * rz > 26.0 * 26.0) {
                  continue;
               }
               emitClumpCube(mat, vc, rx, ry, rz, c.size * (0.65F + 0.35F * fade), fade);
            }
         });
      }
   }

   private static void emitSkirtIfExposed(
      Matrix4f mat, VertexConsumer vc, SnowFieldSimulation field, Vec3 camPos,
      int wx, int wz, float surfY, float localThick, float skyBright, float alpha
   ) {
      double relY = surfY - camPos.y + 0.004;
      double x0 = wx - camPos.x;
      double x1 = x0 + 1.0;
      double z0 = wz - camPos.z;
      double z1 = z0 + 1.0;

      int topCol = rgbAlpha(0.90F * skyBright, 0.94F * skyBright, 0.99F * skyBright, alpha);
      int botCol = rgbAlpha(0.76F * skyBright, 0.83F * skyBright, 0.92F * skyBright, alpha);

      if (needsSkirt(field, wx - 1, wz, surfY)) {
         double h0 = field.sampleWorldHeightMeters(wx + 0.05, wz + 0.05, localThick);
         double h1 = field.sampleWorldHeightMeters(wx + 0.05, wz + 0.95, localThick);
         vtx(mat, vc, x0, relY + h0, z0, topCol);
         vtx(mat, vc, x0, relY - 0.015, z0, botCol);
         vtx(mat, vc, x0, relY - 0.015, z1, botCol);
         vtx(mat, vc, x0, relY + h1, z1, topCol);
      }
      if (needsSkirt(field, wx + 1, wz, surfY)) {
         double h0 = field.sampleWorldHeightMeters(wx + 0.95, wz + 0.05, localThick);
         double h1 = field.sampleWorldHeightMeters(wx + 0.95, wz + 0.95, localThick);
         vtx(mat, vc, x1, relY + h1, z1, topCol);
         vtx(mat, vc, x1, relY - 0.015, z1, botCol);
         vtx(mat, vc, x1, relY - 0.015, z0, botCol);
         vtx(mat, vc, x1, relY + h0, z0, topCol);
      }
      if (needsSkirt(field, wx, wz - 1, surfY)) {
         double h0 = field.sampleWorldHeightMeters(wx + 0.05, wz + 0.05, localThick);
         double h1 = field.sampleWorldHeightMeters(wx + 0.95, wz + 0.05, localThick);
         vtx(mat, vc, x1, relY + h1, z0, topCol);
         vtx(mat, vc, x1, relY - 0.015, z0, botCol);
         vtx(mat, vc, x0, relY - 0.015, z0, botCol);
         vtx(mat, vc, x0, relY + h0, z0, topCol);
      }
      if (needsSkirt(field, wx, wz + 1, surfY)) {
         double h0 = field.sampleWorldHeightMeters(wx + 0.05, wz + 0.95, localThick);
         double h1 = field.sampleWorldHeightMeters(wx + 0.95, wz + 0.95, localThick);
         vtx(mat, vc, x0, relY + h0, z1, topCol);
         vtx(mat, vc, x0, relY - 0.015, z1, botCol);
         vtx(mat, vc, x1, relY - 0.015, z1, botCol);
         vtx(mat, vc, x1, relY + h1, z1, topCol);
      }
   }

   private static boolean needsSkirt(SnowFieldSimulation field, int nx, int nz, float surfY) {
      if (!field.blockCanHoldSnow(nx, nz)) {
         return true;
      }
      return field.blockSurfaceY(nx, nz) < surfY - 0.08F;
   }

   private static int shadeSnowVertex(
      SnowFieldSimulation field, double wx, double wz, double h, float localThick, float skyBright, float alpha
   ) {
      double eps = 0.25;
      double hx = field.sampleWorldHeightMeters(wx + eps, wz, localThick) - field.sampleWorldHeightMeters(wx - eps, wz, localThick);
      double hz = field.sampleWorldHeightMeters(wx, wz + eps, localThick) - field.sampleWorldHeightMeters(wx, wz - eps, localThick);
      double nx = -hx * 1.4;
      double nz = -hz * 1.4;
      double inv = 1.0 / Math.sqrt(nx * nx + 1.0 + nz * nz);
      double sunDot = Math.max(0.0, (nx * 0.35 + 0.88 + nz * 0.30) * inv);
      float fp = field.sampleFootprint(wx, wz);

      // Footprint depression gets crisp cool-blue ambient occlusion; sunlit ridges shine bright white
      float shade = (float) (0.76 + 0.24 * sunDot) * skyBright * (1.0F - 0.28F * fp);
      float r = Mth.clamp(0.89F * shade - 0.05F * fp, 0.0F, 1.0F);
      float g = Mth.clamp(0.94F * shade - 0.02F * fp, 0.0F, 1.0F);
      float b = Mth.clamp(1.00F * shade + 0.02F * fp, 0.0F, 1.0F);
      float heightFade = Mth.clamp((float) (h / Math.max(localThick * 0.15, 0.01)), 0.45F, 1.0F);
      return rgbAlpha(r, g, b, alpha * heightFade);
   }

   private static void emitClumpCube(Matrix4f mat, VertexConsumer vc, double cx, double cy, double cz, float s, float alpha) {
      int top = rgbAlpha(0.98F, 0.99F, 1.0F, alpha * 0.92F);
      int side = rgbAlpha(0.84F, 0.90F, 0.98F, alpha * 0.88F);
      vtx(mat, vc, cx - s, cy + s, cz - s, top);
      vtx(mat, vc, cx - s, cy + s, cz + s, top);
      vtx(mat, vc, cx + s, cy + s, cz + s, top);
      vtx(mat, vc, cx + s, cy + s, cz - s, top);

      vtx(mat, vc, cx - s, cy - s, cz + s, side);
      vtx(mat, vc, cx + s, cy - s, cz + s, side);
      vtx(mat, vc, cx + s, cy + s, cz + s, top);
      vtx(mat, vc, cx - s, cy + s, cz + s, top);

      vtx(mat, vc, cx + s, cy - s, cz - s, side);
      vtx(mat, vc, cx - s, cy - s, cz - s, side);
      vtx(mat, vc, cx - s, cy + s, cz - s, top);
      vtx(mat, vc, cx + s, cy + s, cz - s, top);

      vtx(mat, vc, cx - s, cy - s, cz - s, side);
      vtx(mat, vc, cx - s, cy - s, cz + s, side);
      vtx(mat, vc, cx - s, cy + s, cz + s, top);
      vtx(mat, vc, cx - s, cy + s, cz - s, top);

      vtx(mat, vc, cx + s, cy - s, cz + s, side);
      vtx(mat, vc, cx + s, cy - s, cz - s, side);
      vtx(mat, vc, cx + s, cy + s, cz - s, top);
      vtx(mat, vc, cx + s, cy + s, cz + s, top);
   }

   private static void vtx(Matrix4f mat, VertexConsumer vc, double x, double y, double z, int argb) {
      vc.addVertex(mat, (float) x, (float) y, (float) z)
         .setColor((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF);
   }

   private static int rgbAlpha(float r, float g, float b, float a) {
      int ir = Mth.clamp(Math.round(r * 255.0F), 0, 255);
      int ig = Mth.clamp(Math.round(g * 255.0F), 0, 255);
      int ib = Mth.clamp(Math.round(b * 255.0F), 0, 255);
      int ia = Mth.clamp(Math.round(a * 255.0F), 0, 255);
      return (ia << 24) | (ir << 16) | (ig << 8) | ib;
   }

   private static float smooth(float a, float b, float x) {
      float t = Mth.clamp((x - a) / (b - a), 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }
}
