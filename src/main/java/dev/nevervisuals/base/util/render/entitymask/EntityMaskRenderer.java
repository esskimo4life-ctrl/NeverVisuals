package dev.nevervisuals.base.util.render.entitymask;

public final class EntityMaskRenderer {
   private static volatile boolean suppressHitRange;

   private EntityMaskRenderer() {}

   public static boolean isSuppressHitRange() {
      return suppressHitRange;
   }

   public static void setSuppressHitRange(boolean suppress) {
      suppressHitRange = suppress;
   }
}
