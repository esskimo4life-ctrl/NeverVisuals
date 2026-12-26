package dev.nevervisuals.base.util.render.targetesp;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.nevervisuals.api.feature.module.ITargetRenderModule;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.render.TargetRenderer;
import dev.nevervisuals.base.util.render.compat.GLCompat;
import net.minecraft.client.Camera;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * TargetESP Chains, GhostV3, and Dots render modes.
 */
public final class TargetEspExtrasRenderer implements QuickImports {
   private static final Identifier CHAIN_TEX = Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/chain.png");
   private static final Identifier BLOOM_TEX = Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/bloom.png");
   private static final PoseStack SCRATCH_STACK = new PoseStack();

   private static final long DOTS_START_NANOS = System.nanoTime();
   private static double ghostOrbit = 0.0;
   private static long lastGhostOrbitNanos = 0L;

   private TargetEspExtrasRenderer() {
   }

   public static void drawChains(PoseStack matrix, LivingEntity target, float animation, float red, ITargetRenderModule module) {
      if (animation <= 0.01F || target == null) {
         return;
      }

      Camera camera = mc.gameRenderer.getMainCamera();
      Vec3 camPos = camera != null ? camera.position() : Vec3.ZERO;
      double height = target.getBbHeight();
      Vec3 targetPos = MathUtil.interpolate(target);
      double baseX = targetPos.x - camPos.x;
      double baseY = targetPos.y - 0.5 + height * 0.5 - camPos.y;
      double baseZ = targetPos.z - camPos.z;

      float chainSpeed = Math.max(0.3F, module.getChainSpeed());
      float anim = (System.currentTimeMillis() % 360000L) * 0.15F * chainSpeed;
      float sinAnim = Mth.sin((float) Math.toRadians(anim));
      float angleA = 20.0F * Math.min(1.0F + sinAnim, 1.0F);
      float angleB = 20.0F * (Math.min(1.0F + sinAnim, 2.0F) - 1.0F);
      float baseRadius = target.getBbWidth() * 1.5F;

      GLCompat.enableBlend();
      GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
      GLCompat.disableCull();
      GLCompat.depthMask(false);
      GLCompat.disableDepthTest();
      GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
      GLCompat.setShaderTexture(0, CHAIN_TEX);

      int espRgb = TargetRenderer.getGradientColor(0, red, module);
      int col = ColorUtil.multAlpha(espRgb, animation);
      int r = (col >> 16) & 0xFF;
      int g = (col >> 8) & 0xFF;
      int b = col & 0xFF;
      int a = (col >>> 24) & 0xFF;

      for (int ring = 0; ring < 2; ring++) {
         float ringAppear = ring == 0 ? animation : animation * 0.9F;
         float radiusScale = 1.2F - 0.5F * ringAppear;
         float centerShiftX = (ring == 0 ? angleA : -angleA) / 100.0F;
         float centerShiftZ = (ring == 0 ? -angleB : angleB) / 100.0F;

         SCRATCH_STACK.setIdentity();
         SCRATCH_STACK.mulPose(matrix.last().pose());
         SCRATCH_STACK.translate(baseX, baseY, baseZ);
         SCRATCH_STACK.mulPose(Axis.ZP.rotationDegrees(ring == 0 ? angleA : -angleA));
         SCRATCH_STACK.mulPose(Axis.XP.rotationDegrees(ring == 0 ? angleB : -angleB));

         Matrix4f mat = SCRATCH_STACK.last().pose();
         BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

         for (int deg = 0; deg < 360; deg += 18) {
            float rad0 = (float) Math.toRadians(deg - 18 + anim * 0.5F);
            float rad1 = (float) Math.toRadians(deg + anim * 0.5F);
            float x0 = centerShiftX + Mth.sin(rad0) * baseRadius * radiusScale;
            float z0 = centerShiftZ + Mth.cos(rad0) * baseRadius * radiusScale;
            float x1 = centerShiftX + Mth.sin(rad1) * baseRadius * radiusScale;
            float z1 = centerShiftZ + Mth.cos(rad1) * baseRadius * radiusScale;
            int seg = (deg / 18) % 5;
            float u0 = seg * 0.2F;
            float u1 = (seg + 1) * 0.2F;

            buffer.addVertex(mat, x0, 0.0F, z0).setUv(u0, 0.0F).setColor(r, g, b, a);
            buffer.addVertex(mat, x1, 0.0F, z1).setUv(u1, 0.0F).setColor(r, g, b, a);
            buffer.addVertex(mat, x1, 1.0F, z1).setUv(u1, 0.99F).setColor(r, g, b, a);
            buffer.addVertex(mat, x0, 1.0F, z0).setUv(u0, 0.99F).setColor(r, g, b, a);
         }

         MeshData mesh = buffer.build();
         if (mesh != null) {
            BufferRenderer.drawWithGlobalProgram(mesh);
         }
      }

      GLCompat.enableDepthTest();
      GLCompat.enableCull();
      GLCompat.defaultBlendFunc();
      GLCompat.depthMask(true);
   }

   public static void drawGhostV3(LivingEntity target, float animation, float red, ITargetRenderModule module) {
      if (animation <= 0.01F || target == null) {
         return;
      }
      Camera camera = mc.gameRenderer.getMainCamera();
      if (camera == null) {
         return;
      }

      long nowNanos = System.nanoTime();
      double dt = lastGhostOrbitNanos == 0L ? 0.016 : Math.min(0.05, (nowNanos - lastGhostOrbitNanos) * 1.0E-9);
      lastGhostOrbitNanos = nowNanos;
      ghostOrbit += dt * 2.5 * Math.max(0.5, module.getSpeedModifier());

      Vec3 base = MathUtil.interpolate(target);
      double radius = Math.max(0.36, target.getBbWidth() * 0.8);
      double spanY = Math.max(0.5, target.getBbHeight() - 0.24);
      int baseRgb = TargetRenderer.getGradientColor(0, red, module);

      GLCompat.enableBlend();
      GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
      GLCompat.disableCull();
      GLCompat.depthMask(false);
      GLCompat.disableDepthTest();
      GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
      GLCompat.setShaderTexture(0, BLOOM_TEX);

      BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
      for (int trail = 0; trail < 3; trail++) {
         double trailPhase = trail * 2.0943951023931953; // 2*PI/3
         for (int i = 17; i >= 0; i -= 2) {
            double ang = ghostOrbit + trailPhase - i * 0.045;
            double px = base.x + Math.cos(ang) * radius;
            double pz = base.z + Math.sin(ang) * radius;
            // Synchronous Y wave across all 3 ghosts
            double py = base.y + 0.12 + (Math.sin((ghostOrbit - i * 0.045) * 0.45) + 1.0) * 0.5 * spanY;

            float alpha = animation * (1.0F - i / 18.0F) * 0.6F;
            float size = (0.075F + (17 - i) * 0.005F) * 1.35F * animation;

            emitBillboard(buffer, camera, px, py, pz, size * 2.3F, ColorUtil.multAlpha(baseRgb, alpha * 0.35F));
            emitBillboard(buffer, camera, px, py, pz, size, ColorUtil.multAlpha(baseRgb, alpha * 0.90F));
         }
      }

      MeshData mesh = buffer.build();
      if (mesh != null) {
         BufferRenderer.drawWithGlobalProgram(mesh);
      }

      GLCompat.enableDepthTest();
      GLCompat.enableCull();
      GLCompat.defaultBlendFunc();
      GLCompat.depthMask(true);
   }

   public static void drawDots(LivingEntity target, float animation, float red, ITargetRenderModule module) {
      if (animation <= 0.01F || target == null) {
         return;
      }
      Camera camera = mc.gameRenderer.getMainCamera();
      if (camera == null) {
         return;
      }

      Vec3 base = MathUtil.interpolate(target);
      double height = target.getBbHeight();
      int count = Mth.clamp(module.getDotsCount(), 5, 32);
      double radius = module.getDotsRadius();
      double speed = module.getDotsSpeed();
      float dotSize = module.getDotsSize();
      double t = (System.nanoTime() - DOTS_START_NANOS) * 1.0E-9 * speed;
      int baseRgb = TargetRenderer.getGradientColor(0, red, module);

      GLCompat.enableBlend();
      GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
      GLCompat.disableCull();
      GLCompat.depthMask(false);
      GLCompat.disableDepthTest();
      GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
      GLCompat.setShaderTexture(0, BLOOM_TEX);

      BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
      for (int i = 0; i < count; i++) {
         double ang = t * (0.85 + 0.3 * Math.sin(i * 12.3)) + i * ((Math.PI * 2.0) / count) * 1.6;
         double r = radius * (0.65 + 0.45 * Math.abs(Math.sin(i * 29.7 + 1.1)));
         double y = base.y + 0.08 + (i / (double) count) * (height + 0.2) + Math.sin(t * 2.2 + i * 3.7) * 0.14;
         double x = base.x + Math.cos(ang) * r;
         double z = base.z + Math.sin(ang) * r;

         float pulse = 0.8F + 0.35F * (float) Math.sin(t * 3.0 + i * 5.1);
         float sz = dotSize * pulse * animation;
         float alpha = animation * (0.6F + 0.4F * (float) Math.cos(t * 2.2 + i * 2.9));

         // 3 stacked billboards per dot: outer halo, mid glow, pure white hot core
         emitBillboard(buffer, camera, x, y, z, sz * 3.6F, ColorUtil.multAlpha(baseRgb, alpha * 0.25F));
         emitBillboard(buffer, camera, x, y, z, sz * 1.8F, ColorUtil.multAlpha(baseRgb, alpha * 0.75F));
         emitBillboard(buffer, camera, x, y, z, sz * 0.65F, ColorUtil.multAlpha(0xFFFFFFFF, alpha * 0.98F));
      }

      MeshData mesh = buffer.build();
      if (mesh != null) {
         BufferRenderer.drawWithGlobalProgram(mesh);
      }

      GLCompat.enableDepthTest();
      GLCompat.enableCull();
      GLCompat.defaultBlendFunc();
      GLCompat.depthMask(true);
   }

   private static void emitBillboard(BufferBuilder buffer, Camera camera, double wx, double wy, double wz, float size, int argb) {
      int a = (argb >>> 24) & 0xFF;
      if (a <= 0 || size <= 1.0E-4F) {
         return;
      }
      int r = (argb >> 16) & 0xFF;
      int g = (argb >> 8) & 0xFF;
      int b = argb & 0xFF;

      Vec3 rel = new Vec3(wx, wy, wz).subtract(camera.position());
      SCRATCH_STACK.setIdentity();
      SCRATCH_STACK.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
      SCRATCH_STACK.mulPose(Axis.YP.rotationDegrees(camera.yRot() + 180.0F));
      SCRATCH_STACK.translate(rel.x, rel.y, rel.z);
      SCRATCH_STACK.mulPose(Axis.YP.rotationDegrees(-camera.yRot()));
      SCRATCH_STACK.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
      Matrix4f m = SCRATCH_STACK.last().pose();

      float half = size * 0.5F;
      buffer.addVertex(m, -half, half, 0.0F).setUv(0.0F, 1.0F).setColor(r, g, b, a);
      buffer.addVertex(m, half, half, 0.0F).setUv(1.0F, 1.0F).setColor(r, g, b, a);
      buffer.addVertex(m, half, -half, 0.0F).setUv(1.0F, 0.0F).setColor(r, g, b, a);
      buffer.addVertex(m, -half, -half, 0.0F).setUv(0.0F, 0.0F).setColor(r, g, b, a);
   }
}
