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
 * Extra TargetESP modes: Spirits, Rhombus, Round Rhombus, Skull.
 * Uses direct centered camera-space billboards with proper depth, blending, and upright UVs.
 */
public final class ExtraTargetEspRenderer implements QuickImports {
   private static final Identifier RHOMBUS = Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/extra_rhombus.png");
   private static final Identifier ROUND_RHOMBUS = Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/extra_round_rhombus.png");
   private static final Identifier BLOOM = Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/extra_bloom.png");
   private static final Identifier SKULL_0 = Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/extra_skull_0.png");
   private static final Identifier SKULL_1 = Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/extra_skull_1.png");
   private static final Identifier SKULL_2 = Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/extra_skull_2.png");
   private static final PoseStack SCRATCH_STACK = new PoseStack();

   private ExtraTargetEspRenderer() {
   }

   public static void render(
      PoseStack stack,
      LivingEntity entity,
      float alpha,
      float red,
      ITargetRenderModule module,
      String mode,
      float speed,
      int spiritsCount,
      boolean redOnDamage
   ) {
      if (entity == null || alpha <= 0.01F || mc.gameRenderer == null) {
         return;
      }
      Camera camera = mc.gameRenderer.getMainCamera();
      if (camera == null) {
         return;
      }

      float effectiveRed = redOnDamage ? Mth.clamp(red, 0.0F, 1.0F) : 0.0F;
      float clampedAlpha = Mth.clamp(alpha, 0.0F, 1.0F);
      boolean visible = mc.player != null && mc.player.hasLineOfSight(entity);

      Vec3 camPos = camera.position();
      Vec3 entityPos = MathUtil.interpolate(entity);
      double centerY = entityPos.y + entity.getBbHeight() * 0.52;
      double t = (System.currentTimeMillis() / 1000.0) * Math.max(0.1F, speed);

      GLCompat.enableBlend();
      GLCompat.disableCull();
      GLCompat.depthMask(false);
      if (visible) {
         GLCompat.disableDepthTest();
      } else {
         GLCompat.enableDepthTest();
      }
      GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

      try {
         if ("Spirits".equals(mode)) {
            renderSpirits(camera, camPos, entity, entityPos, centerY, t, clampedAlpha, effectiveRed, spiritsCount, module);
            return;
         }

         Vec3 targetCenter = new Vec3(entityPos.x, centerY, entityPos.z);
         float pulse = (1.0F + 0.06F * (float)Math.sin(t * 4.0)) * (1.0F + effectiveRed * 0.16F);
         float baseSize = (float)Math.max(0.95, entity.getBbHeight() * 0.85) * pulse * (0.45F + 0.55F * clampedAlpha);

         int c0 = ColorUtil.multAlpha(TargetRenderer.getGradientColor(0, effectiveRed, module), clampedAlpha);
         int c1 = ColorUtil.multAlpha(TargetRenderer.getGradientColor(22, effectiveRed, module), clampedAlpha);
         int c2 = ColorUtil.multAlpha(TargetRenderer.getGradientColor(45, effectiveRed, module), clampedAlpha);
         int c3 = ColorUtil.multAlpha(TargetRenderer.getGradientColor(67, effectiveRed, module), clampedAlpha);

         if ("Skull".equals(mode)) {
            float maxHp = Math.max(1.0F, entity.getMaxHealth());
            float hpRatio = Mth.clamp(entity.getHealth() / maxHp, 0.0F, 1.0F);
            Identifier skullTex = (hpRatio <= 0.35F || effectiveRed > 0.35F) ? SKULL_2 : (hpRatio <= 0.70F ? SKULL_1 : SKULL_0);
            float sway = (float)Math.sin(t * 1.8) * 6.0F;

            // Subtle colored additive glow behind the skull
            GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
            GLCompat.setShaderTexture(0, BLOOM);
            BufferBuilder glowBuf = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            int glowCol = ColorUtil.multAlpha(c0, 0.35F);
            emitBillboard(glowBuf, camera, camPos, targetCenter, baseSize * 0.72F, baseSize * 0.72F, 0.0F, glowCol, glowCol, glowCol, glowCol);
            flush(glowBuf);

            // Normal alpha blending keeps the skull's black eyes, outline, and cracks crisp
            GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
            GLCompat.setShaderTexture(0, skullTex);
            BufferBuilder skullBuf = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            int skullTint = ColorUtil.multAlpha(ColorUtil.overCol(0xFFFFFFFF, c0, 0.35F), 0.96F * clampedAlpha);
            float halfW = baseSize * 0.38F;
            float halfH = baseSize * 0.50F;
            emitBillboard(skullBuf, camera, camPos, targetCenter, halfW, halfH, sway, skullTint, skullTint, skullTint, skullTint);
            flush(skullBuf);
            return;
         }

         Identifier markerTex = "Round Rhombus".equals(mode) ? ROUND_RHOMBUS : RHOMBUS;
         float rot = (float)((t * 62.0) % 360.0) + effectiveRed * 35.0F;

         GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);

         // Outer soft glow
         GLCompat.setShaderTexture(0, BLOOM);
         BufferBuilder glowBuf = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
         int glowCol = ColorUtil.multAlpha(c0, 0.30F);
         emitBillboard(glowBuf, camera, camPos, targetCenter, baseSize * 0.68F, baseSize * 0.68F, 0.0F, glowCol, glowCol, glowCol, glowCol);
         flush(glowBuf);

         // Outer rotating marker + inner counter-rotating accent
         GLCompat.setShaderTexture(0, markerTex);
         BufferBuilder markerBuf = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
         float outerHalf = baseSize * 0.52F;
         emitBillboard(markerBuf, camera, camPos, targetCenter, outerHalf, outerHalf, rot, c0, c1, c2, c3);
         float innerHalf = outerHalf * 0.68F;
         int whiteAccent = ColorUtil.multAlpha(0xFFFFFFFF, 0.60F * clampedAlpha);
         emitBillboard(markerBuf, camera, camPos, targetCenter, innerHalf, innerHalf, -rot * 1.35F, whiteAccent, c1, whiteAccent, c3);
         flush(markerBuf);
      } finally {
         GLCompat.enableDepthTest();
         GLCompat.enableCull();
         GLCompat.defaultBlendFunc();
         GLCompat.depthMask(true);
      }
   }

   private static void renderSpirits(
      Camera camera,
      Vec3 camPos,
      LivingEntity entity,
      Vec3 entityPos,
      double centerY,
      double t,
      float alpha,
      float red,
      int spiritsCount,
      ITargetRenderModule module
   ) {
      int count = Mth.clamp(spiritsCount, 1, 8);
      int trail = 12;
      double radius = entity.getBbWidth() * 0.85 + 0.32;
      double ampY = entity.getBbHeight() * 0.38;

      GLCompat.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
      GLCompat.setShaderTexture(0, BLOOM);
      BufferBuilder buf = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

      for (int i = 0; i < count; i++) {
         double phase = (Math.PI * 2.0 * i) / count;
         int baseCol = TargetRenderer.getGradientColor(i * 18, red, module);
         for (int k = trail; k >= 0; k--) {
            double kt = t - k * 0.055;
            double angle = kt * 2.5 + phase;
            double yOff = Math.sin(kt * 2.1 + phase * 1.5) * ampY;
            Vec3 pos = new Vec3(
               entityPos.x + Math.cos(angle) * radius,
               centerY + yOff,
               entityPos.z + Math.sin(angle) * radius
            );
            float fade = 1.0F - (float)k / (trail + 1.0F);
            float half = (0.065F + 0.145F * fade) * (0.75F + 0.25F * alpha);
            int haloCol = ColorUtil.multAlpha(baseCol, fade * fade * alpha * (k == 0 ? 0.85F : 0.45F));
            emitBillboard(buf, camera, camPos, pos, half * 1.55F, half * 1.55F, 0.0F, haloCol, haloCol, haloCol, haloCol);
            if (k <= 3) {
               int coreCol = ColorUtil.multAlpha(0xFFFFFFFF, fade * alpha * (k == 0 ? 0.92F : 0.45F));
               emitBillboard(buf, camera, camPos, pos, half * 0.65F, half * 0.65F, 0.0F, coreCol, coreCol, coreCol, coreCol);
            }
         }
      }

      flush(buf);
   }

   private static void emitBillboard(
      BufferBuilder buffer,
      Camera camera,
      Vec3 camPos,
      Vec3 worldPos,
      float halfW,
      float halfH,
      float rotDeg,
      int cTL,
      int cTR,
      int cBR,
      int cBL
   ) {
      if (halfW <= 1.0E-4F || halfH <= 1.0E-4F) {
         return;
      }
      Vec3 rel = worldPos.subtract(camPos);
      SCRATCH_STACK.setIdentity();
      SCRATCH_STACK.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
      SCRATCH_STACK.mulPose(Axis.YP.rotationDegrees(camera.yRot() + 180.0F));
      SCRATCH_STACK.translate(rel.x, rel.y, rel.z);
      SCRATCH_STACK.mulPose(Axis.YP.rotationDegrees(-camera.yRot()));
      SCRATCH_STACK.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
      if (Math.abs(rotDeg) > 0.01F) {
         SCRATCH_STACK.mulPose(Axis.ZP.rotationDegrees(rotDeg));
      }
      Matrix4f m = SCRATCH_STACK.last().pose();

      // Upright UVs: +halfH is top (v=0), -halfH is bottom (v=1)
      buffer.addVertex(m, -halfW, halfH, 0.0F).setUv(0.0F, 0.0F).setColor(cTL);
      buffer.addVertex(m, halfW, halfH, 0.0F).setUv(1.0F, 0.0F).setColor(cTR);
      buffer.addVertex(m, halfW, -halfH, 0.0F).setUv(1.0F, 1.0F).setColor(cBR);
      buffer.addVertex(m, -halfW, -halfH, 0.0F).setUv(0.0F, 1.0F).setColor(cBL);
   }

   private static void flush(BufferBuilder buffer) {
      MeshData mesh = buffer.build();
      if (mesh != null) {
         BufferRenderer.drawWithGlobalProgram(mesh);
      }
   }
}
