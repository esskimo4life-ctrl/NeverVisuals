package dev.nevervisuals.base.util.render.motionblur;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;

public final class MotionBlurCameraState {
   private final Matrix4f mvInverse = new Matrix4f();
   private final Matrix4f projInverse = new Matrix4f();
   private final Matrix4f prevModelView = new Matrix4f();
   private final Matrix4f prevProjection = new Matrix4f();
   private float dx;
   private float dy;
   private float dz;

   public void setFrame(Matrix4fc curModelView, Matrix4fc prevModelView, Matrix4fc curProj, Matrix4fc prevProj, float dx, float dy, float dz) {
      curModelView.invert(this.mvInverse);
      curProj.invert(this.projInverse);
      this.prevModelView.set(prevModelView);
      this.prevProjection.set(prevProj);
      this.dx = dx;
      this.dy = dy;
      this.dz = dz;
   }

   public Matrix4f getMvInverse() {
      return this.mvInverse;
   }

   public Matrix4f getProjInverse() {
      return this.projInverse;
   }

   public Matrix4f getPrevModelView() {
      return this.prevModelView;
   }

   public Matrix4f getPrevProjection() {
      return this.prevProjection;
   }

   public float getDx() {
      return this.dx;
   }

   public float getDy() {
      return this.dy;
   }

   public float getDz() {
      return this.dz;
   }
}
