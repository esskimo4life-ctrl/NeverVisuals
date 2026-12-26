package dev.nevervisuals.base.util.render.entitymask;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import dev.nevervisuals.base.util.color.ColorUtil;

public final class HurtUtil {
   private static final int HURT_COLOR = 0xFFFF5255;
   private static final float HURT_TICKS = 10.0F;

   private HurtUtil() {
   }

   public static float factor(Entity entity) {
      return entity instanceof LivingEntity living && living.hurtTime > 0 ? Mth.clamp(living.hurtTime / HURT_TICKS, 0.0F, 1.0F) : 0.0F;
   }

   public static float easedFactor(Entity entity) {
      float f = factor(entity);
      return 1.0F - (1.0F - f) * (1.0F - f);
   }

   public static int blend(int baseColor, float factor, float alpha) {
      factor = Mth.clamp(factor, 0.0F, 1.0F);
      int normal = ColorUtil.multAlpha(baseColor, alpha);
      if (factor <= 0.0F) {
         return normal;
      }

      int hurt = ColorUtil.multAlpha(HURT_COLOR, alpha);
      return ColorUtil.overCol(normal, hurt, factor);
   }
}
