package dev.nevervisuals.implement.features.modules.effects.killeffects;

import java.nio.ByteBuffer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class ShahedFireUniforms {
   static final int FIRE_SIZE = 416;
   static final int UP_SIZE = 80;

   private ShahedFireUniforms() {
   }

   static void fire(
      ByteBuffer buf,
      Matrix4f invViewProj,
      Vec3 camLocal,
      double resolutionScale,
      double t,
      ShahedVolume.FireParameters fp,
      boolean depthZeroToOne
   ) {
      buf.clear();
      matrix(buf, invViewProj);
      vec(buf, camLocal, resolutionScale);
      buf.putFloat((float) t);
      buf.putFloat((float) fp.seed());
      buf.putFloat((float) fp.ambient());
      buf.putFloat(depthZeroToOne ? 1.0F : 2.0F);
      vec(buf, ShahedVisual.LIGHT, 0.0);
      vec(buf, fp.wind(), 0.0);
      vec(buf, fp.boundCenter(), fp.boundRadius());
      buf.putFloat((float) fp.crater().x);
      buf.putFloat((float) fp.crater().z);
      buf.putFloat((float) fp.surgeBoundRadius());
      buf.putFloat((float) (fp.surgeHeight() * 3.5));
      vec(buf, fp.crater(), 0.0);
      vec(buf, fp.domeCenter(), fp.domeRadius());
      buf.putFloat((float) fp.domeDensity());
      buf.putFloat((float) fp.domeFire());
      buf.putFloat((float) fp.domeFlash());
      buf.putFloat(0.0F);
      vec(buf, fp.puffCenter(), fp.puffRadius());
      buf.putFloat((float) fp.puffDensity());
      buf.putFloat((float) fp.puffFire());
      buf.putFloat(0.0F);
      buf.putFloat(0.0F);
      buf.putFloat((float) fp.surgeFront());
      buf.putFloat((float) fp.surgeHeight());
      buf.putFloat((float) fp.surgeDensity());
      buf.putFloat((float) fp.surgeWidth());
      Vec3[] jetTips = fp.jetTips();
      double[] jetThickness = fp.jetThickness();
      for (int i = 0; i < 8; i++) {
         Vec3 tip = i < jetTips.length ? jetTips[i] : fp.crater();
         double thick = i < jetThickness.length ? jetThickness[i] : 1.0;
         vec(buf, tip, thick);
      }
      buf.putFloat((float) fp.jetRootRadius());
      buf.putFloat((float) fp.jetEndRadius());
      buf.putFloat((float) fp.jetDensity());
      buf.putFloat((float) fp.column());
      buf.putFloat((float) fp.erode());
      buf.putFloat(0.0F);
      buf.putFloat(0.0F);
      buf.putFloat(0.0F);
      buf.flip();
   }

   static void up(ByteBuffer buf, Matrix4f invViewProj, double resolutionScale, boolean depthZeroToOne) {
      buf.clear();
      matrix(buf, invViewProj);
      buf.putFloat((float) resolutionScale);
      buf.putFloat(depthZeroToOne ? 1.0F : 2.0F);
      buf.putFloat(0.0F);
      buf.putFloat(0.0F);
      buf.flip();
   }

   private static void matrix(ByteBuffer buf, Matrix4f m) {
      m.get(buf.position(), buf);
      buf.position(buf.position() + 64);
   }

   private static void vec(ByteBuffer buf, Vec3 v, double w) {
      buf.putFloat((float) v.x);
      buf.putFloat((float) v.y);
      buf.putFloat((float) v.z);
      buf.putFloat((float) w);
   }
}
