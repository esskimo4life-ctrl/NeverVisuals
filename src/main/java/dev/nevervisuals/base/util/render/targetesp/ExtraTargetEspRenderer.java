package dev.nevervisuals.base.util.render.targetesp;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.nevervisuals.api.feature.module.ITargetRenderModule;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.render.Render3DUtil;
import dev.nevervisuals.implement.features.modules.effects.render.ParticleBatchRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Extra TargetESP modes: Spirits, Rhombus, Round Rhombus, Skull.
 */
public final class ExtraTargetEspRenderer implements QuickImports {
   private static final Identifier RHOMBUS = Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/extra_rhombus.png");
   private static final Identifier ROUND_RHOMBUS = Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/extra_round_rhombus.png");
   private static final Identifier BLOOM = Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/extra_bloom.png");
   private static final Identifier SKULL_0 = Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/extra_skull_0.png");
   private static final Identifier SKULL_1 = Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/extra_skull_1.png");
   private static final Identifier SKULL_2 = Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/extra_skull_2.png");
   private static final PoseStack SCRATCH_STACK = new PoseStack();
   private static final Quaternionf SCRATCH_QUAT = new Quaternionf();
   private static final Quaternionf SCRATCH_ROT = new Quaternionf();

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
      if (entity == null || mc.gameRenderer == null) {
         return;
      }
      int[] custom = module.getCustomColors();
      int themeCol = (custom != null && custom.length > 0) ? custom[0] : ColorUtil.getClientColor();
      int col = redOnDamage && red > 0.01F ? ColorUtil.overCol(themeCol, 0xFFFF2222, Mth.clamp(red, 0.0F, 1.0F)) : themeCol;
      col = ColorUtil.multAlpha(col, Mth.clamp(alpha, 0.0F, 1.0F));

      Vec3 camPos = mc.gameRenderer.getMainCamera().position();
      Vec3 entityPos = MathUtil.interpolate(entity);
      double centerY = entityPos.y + entity.getBbHeight() * 0.52;
      double t = (System.currentTimeMillis() / 1000.0) * Math.max(0.1F, speed);

      if ("Spirits".equals(mode)) {
         int count = Math.max(1, Math.min(8, spiritsCount));
         int trail = 10;
         double radius = entity.getBbWidth() * 0.85 + 0.35;
         for (int i = 0; i < count; i++) {
            double phase = (Math.PI * 2.0 * i) / count;
            for (int k = trail; k >= 0; k--) {
               double kt = t - k * 0.065;
               double angle = kt * 2.4 + phase;
               double yOff = Math.sin(kt * 2.1 + phase * 1.5) * (entity.getBbHeight() * 0.38);
               Vec3 pos = new Vec3(
                  entityPos.x + Math.cos(angle) * radius,
                  centerY + yOff,
                  entityPos.z + Math.sin(angle) * radius
               );
               float fade = 1.0F - (float)k / (trail + 1.0F);
               float size = (0.12F + 0.20F * fade) * (0.8F + 0.2F * alpha);
               int pc = ColorUtil.multAlpha(col, fade * (k == 0 ? 0.95F : 0.45F));
               emitBillboard(pos, camPos, size, (float)(t * 35.0), BLOOM, pc);
            }
         }
         return;
      }

      Identifier tex = switch (mode) {
         case "Rhombus" -> RHOMBUS;
         case "Round Rhombus" -> ROUND_RHOMBUS;
         case "Skull" -> {
            int frame = (int)(System.currentTimeMillis() / 180L) % 3;
            yield frame == 0 ? SKULL_0 : (frame == 1 ? SKULL_1 : SKULL_2);
         }
         default -> RHOMBUS;
      };

      float pulse = 1.0F + 0.08F * (float)Math.sin(t * 4.0);
      float size = (float)Math.max(1.0, entity.getBbHeight() * 0.82) * pulse * alpha;
      float rot = "Skull".equals(mode) ? (float)Math.sin(t * 1.8) * 8.0F : (float)((t * 65.0) % 360.0);
      Vec3 targetCenter = new Vec3(entityPos.x, centerY, entityPos.z);

      emitBillboard(targetCenter, camPos, size * 1.25F, 0.0F, BLOOM, ColorUtil.multAlpha(col, 0.28F));
      emitBillboard(targetCenter, camPos, size, rot, tex, ColorUtil.multAlpha(col, 0.95F));
      if ("Rhombus".equals(mode) || "Round Rhombus".equals(mode)) {
         emitBillboard(targetCenter, camPos, size * 0.72F, -rot * 1.4F, tex, ColorUtil.multAlpha(0xFFFFFFFF, 0.55F * alpha));
      }
   }

   private static void emitBillboard(Vec3 worldPos, Vec3 camPos, float size, float rotDeg, Identifier tex, int color) {
      SCRATCH_STACK.pushPose();
      try {
         SCRATCH_STACK.setIdentity();
         SCRATCH_STACK.translate(worldPos.x - camPos.x, worldPos.y - camPos.y, worldPos.z - camPos.z);
         SCRATCH_QUAT.set(mc.gameRenderer.getMainCamera().rotation());
         SCRATCH_STACK.mulPose(SCRATCH_QUAT);
         if (Math.abs(rotDeg) > 0.01F) {
            SCRATCH_ROT.rotationZ((float)Math.toRadians(rotDeg));
            SCRATCH_STACK.mulPose(SCRATCH_ROT);
         }
         float a = ((color >> 24) & 0xFF) / 255.0F;
         ParticleBatchRenderer.queueTexturedParticle(SCRATCH_STACK, tex, size, a, color, false, null, null);
      } finally {
         SCRATCH_STACK.popPose();
      }
   }
}
