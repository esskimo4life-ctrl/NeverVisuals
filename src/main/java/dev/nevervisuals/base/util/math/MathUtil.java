package dev.nevervisuals.base.util.math;

import com.mojang.blaze3d.vertex.PoseStack;
import lombok.Generated;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import org.joml.Vector3d;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.render.compat.GLCompat;

public final class MathUtil implements QuickImports {
   public static double PI2 = Math.PI * 2;

   public static boolean isHovered(double mouseX, double mouseY, double x, double y, double width, double height) {
      return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
   }

   public static Vec3 closestPointToBox(AABB box) {
      Vec3 eye = mc.player.getEyePosition(mc.getDeltaTracker().getGameTimeDeltaPartialTick(true));
      return new Vec3(
         Math.min(Math.max(eye.x, box.minX), box.maxX), Math.min(Math.max(eye.y, box.minY), box.maxY), Math.min(Math.max(eye.z, box.minZ), box.maxZ)
      );
   }

   public static Vec3 closestPointToEntity(Entity entity) {
      Vec3 eye = mc.player.getEyePosition(mc.getDeltaTracker().getGameTimeDeltaPartialTick(true));
      AABB prevBox = entity.getBoundingBox().move(entity.xo - entity.getX(), entity.yo - entity.getY(), entity.zo - entity.getZ());
      AABB currentBox = entity.getBoundingBox();
      double prevX = Math.min(Math.max(eye.x, prevBox.minX), prevBox.maxX);
      double prevY = Math.min(Math.max(eye.y, prevBox.minY), prevBox.maxY);
      double prevZ = Math.min(Math.max(eye.z, prevBox.minZ), prevBox.maxZ);
      double curX = Math.min(Math.max(eye.x, currentBox.minX), currentBox.maxX);
      double curY = Math.min(Math.max(eye.y, currentBox.minY), currentBox.maxY);
      double curZ = Math.min(Math.max(eye.z, currentBox.minZ), currentBox.maxZ);
      return new Vec3(interpolate(prevX, curX), interpolate(prevY, curY), interpolate(prevZ, curZ));
   }

   public static void scale(PoseStack stack, float x, float y, float scale, Runnable data) {
      if (scale != 1.0F) {
         float scaleFactor = 0.5F + scale / 2.0F;
         stack.pushPose();
         stack.translate(x, y, 0.0F);
         stack.scale(scaleFactor, scaleFactor, 1.0F);
         stack.translate(-x, -y, 0.0F);
         setAlpha(scale, data);
         stack.popPose();
      } else {
         data.run();
      }
   }

   public static void scale(PoseStack stack, float x, float y, float scaleX, float scaleY, Runnable data) {
      float sumScale = scaleX * scaleY;
      if (sumScale != 1.0F) {
         stack.pushPose();
         stack.translate(x, y, 0.0F);
         stack.scale(scaleX, scaleY, 1.0F);
         stack.translate(-x, -y, 0.0F);
         setAlpha(sumScale, data);
         stack.popPose();
      } else {
         data.run();
      }
   }

   public static void scale(Matrix3x2fStack stack, float x, float y, float scale, Runnable data) {
      if (scale != 1.0F) {
         float scaleFactor = 0.5F + scale / 2.0F;
         stack.pushMatrix();
         stack.translate(x, y);
         stack.scale(scaleFactor, scaleFactor);
         stack.translate(-x, -y);
         setAlpha(scale, data);
         stack.popMatrix();
      } else {
         data.run();
      }
   }

   public static void scale(Matrix3x2fStack stack, float x, float y, float scaleX, float scaleY, Runnable data) {
      float sumScale = scaleX * scaleY;
      if (sumScale != 1.0F) {
         stack.pushMatrix();
         stack.translate(x, y);
         stack.scale(scaleX, scaleY);
         stack.translate(-x, -y);
         setAlpha(sumScale, data);
         stack.popMatrix();
      } else {
         data.run();
      }
   }

   public static float blinking(double speed, float f) {
      float red = (float)(System.currentTimeMillis() % speed / (speed / f));
      if (red > f / 2.0F) {
         red = f - red;
      }

      return red;
   }

   public static float textScrolling(float textWidth) {
      int speed = (int)(textWidth * 75.0F);
      return (float)Mth.clamp(System.currentTimeMillis() % speed * Math.PI / speed, 0.0, 1.0) * textWidth;
   }

   public static void setAlpha(float alpha, Runnable data) {
      setColor(1.0F, 1.0F, 1.0F, alpha, data);
   }

   public static void setColor(float red, float green, float blue, float alpha, Runnable data) {
      GLCompat.setShaderColor(Mth.clamp(red, 0.0F, 1.0F), Mth.clamp(green, 0.0F, 1.0F), Mth.clamp(blue, 0.0F, 1.0F), Mth.clamp(alpha, 0.0F, 1.0F));
      data.run();
      GLCompat.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
   }

   public static double round(double num, double increment) {
      double rounded = Math.round(num / increment) * increment;
      return Math.round(rounded * 100.0) / 100.0;
   }

   public static int floorNearestMulN(int x, int n) {
      return n * (int)Math.floor((double)x / n);
   }

   public static int getRed(int hex) {
      return hex >> 16 & 0xFF;
   }

   public static int getGreen(int hex) {
      return hex >> 8 & 0xFF;
   }

   public static int getBlue(int hex) {
      return hex & 0xFF;
   }

   public static int getAlpha(int hex) {
      return hex >> 24 & 0xFF;
   }

   public static int applyOpacity(int color, float opacity) {
      return ARGB.color((int)(getAlpha(color) * opacity / 255.0F), getRed(color), getGreen(color), getBlue(color));
   }

   public static Vec3 cosSin(int i, int size, double width) {
      int index = Math.min(i, size);
      float cos = (float)(Math.cos(index * PI2 / size) * width);
      float sin = (float)(-Math.sin(index * PI2 / size) * width);
      return new Vec3(cos, 0.0, sin);
   }

   public static double absSinAnimation(double input) {
      return Math.abs(1.0 + Math.sin(input)) / 2.0;
   }

   public static Vector3d interpolate(Vector3d prevPos, Vector3d pos) {
      return new Vector3d(interpolate(prevPos.x, pos.x), interpolate(prevPos.y, pos.y), interpolate(prevPos.z, pos.z));
   }

   public static Vec3 interpolate(Vec3 prevPos, Vec3 pos) {
      return new Vec3(interpolate(prevPos.x, pos.x), interpolate(prevPos.y, pos.y), interpolate(prevPos.z, pos.z));
   }

   public static Vec3 interpolate(Entity entity) {
      return entity == null
         ? Vec3.ZERO
         : new Vec3(interpolate(entity.xo, entity.getX()), interpolate(entity.yo, entity.getY()), interpolate(entity.zo, entity.getZ()));
   }

   public static float interpolate(float prev, float orig) {
      return Mth.lerp(tickCounter.getGameTimeDeltaPartialTick(false), prev, orig);
   }

   public static double interpolate(double prev, double orig) {
      return Mth.lerp(tickCounter.getGameTimeDeltaPartialTick(false), prev, orig);
   }

   public static float interpolateSmooth(double smooth, float prev, float orig) {
      return (float)Mth.lerp(tickCounter.getGameTimeDeltaTicks() / smooth, prev, orig);
   }

   public static double interpolateSmooth(double smooth, double prev, double orig) {
      return Mth.lerp(tickCounter.getGameTimeDeltaTicks() / smooth, prev, orig);
   }

   @Generated
   private MathUtil() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
