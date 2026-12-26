package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.world.phys.Vec3;

record ShahedVisual(
   Vec3 origin,
   ShahedFlight flight,
   long startedAtNanos,
   double phase,
   boolean gray,
   double ambient,
   List<ShahedGround.Cell> ground,
   ShahedTargetVisual target,
   List<ShahedFragment.Path> debris,
   ShahedBlast blast
) {
   static final Vec3 LIGHT = new Vec3(0.3499999940395355, 0.8799999952316284, 0.30000001192092896).normalize();

   void submit(EffectRenderContext ctx, Vec3 cameraPos, long nowNanos) {
      long elapsedNanos = nowNanos - this.startedAtNanos;
      if (elapsedNanos < 0L || elapsedNanos >= ShahedTiming.END_NANOS) {
         return;
      }
      double elapsedSec = elapsedNanos * 1.0E-9;
      double postImpactSec = (elapsedNanos - ShahedTiming.IMPACT_NANOS) * 1.0E-9;
      ShahedFlight.Frame frame = this.flight.frame(elapsedNanos, this.phase);
      Vec3 relOrigin = this.origin.subtract(cameraPos);
      Ritual.impact(ctx,relOrigin.x,relOrigin.y,relOrigin.z,postImpactSec,0xFFAC54,KillEffectMode.SHAHED);
      if (this.target != null) {
         this.target.submit(ctx, relOrigin, frame, elapsedNanos);
      }
      int alpha = channel(ShahedTiming.appear(elapsedSec));
      if (alpha == 0) {
         return;
      }
      PoseStack matrices = ctx.poseStack();
      matrices.pushPose();
      try {
         matrices.translate(relOrigin.x, relOrigin.y, relOrigin.z);
         ctx.submitQuads((entry, vc) -> {
            if (postImpactSec < 0.0) {
               this.drawFaces(entry, vc, ShahedMesh.AIRFRAME, frame, null, relOrigin, alpha, postImpactSec);
               this.drawPropeller(entry, vc, frame, null, elapsedSec, alpha);
            } else {
               ShahedGround.render(this.ground, entry, vc, postImpactSec, this.ambient);
               for (ShahedFragment.Path path : this.debris) {
                  ShahedFragment frag = path.at(postImpactSec);
                  if (frag == null) {
                     continue;
                  }
                  this.drawFaces(entry, vc, path.mesh().faces(), frame, frag, relOrigin, alpha, postImpactSec);
                  if (path.piece() == 3) {
                     this.drawPropeller(entry, vc, frame, frag, elapsedSec, alpha);
                  }
               }
            }
         });
         this.blast.submit(ctx, relOrigin.scale(-1.0), postImpactSec);
      } finally {
         matrices.popPose();
      }
   }

   private void drawFaces(
      PoseStack.Pose entry,
      VertexConsumer vc,
      List<ShahedMesh.Face> faces,
      ShahedFlight.Frame frame,
      ShahedFragment frag,
      Vec3 relOrigin,
      int alpha,
      double postImpactSec
   ) {
      for (ShahedMesh.Face face : faces) {
         Vec3 center = transform(face.center(), frame, frag);
         Vec3 normal = frag == null ? frame.rotate(face.normal()) : frag.rotate(face.normal());
         Vec3 viewDir = relOrigin.add(center).scale(-1.0).normalize();
         int argb = face.paint().color(
            face.material(),
            face.piece(),
            face.center(),
            normal,
            viewDir,
            LIGHT,
            this.gray,
            this.ambient,
            alpha,
            postImpactSec,
            this.phase / (2.0 * Math.PI),
            face.edge()
         );
         vertex(entry, vc, transform(face.a(), frame, frag), argb);
         vertex(entry, vc, transform(face.b(), frame, frag), argb);
         vertex(entry, vc, transform(face.c(), frame, frag), argb);
         vertex(entry, vc, transform(face.d(), frame, frag), argb);
      }
   }

   private void drawPropeller(
      PoseStack.Pose entry,
      VertexConsumer vc,
      ShahedFlight.Frame frame,
      ShahedFragment frag,
      double elapsedSec,
      int alpha
   ) {
      int sectors = 48;
      double[] radii = new double[]{0.0, 0.4, 0.7, 0.86, 0.93, 0.97, 1.0};
      double angle = ShahedTiming.propAngle(elapsedSec);
      double blur = ShahedTiming.propBlur(elapsedSec);
      double shade = (this.gray ? 0.16 : 0.04) * (0.5 + 0.5 * this.ambient) * (frag == null ? 1.0 : 0.6);
      int rgb = rgb(shade, shade, shade);
      for (int i = 0; i < sectors; i++) {
         double a0 = angle + 2.0 * Math.PI * i / sectors;
         double a1 = angle + 2.0 * Math.PI * (i + 1) / sectors;
         for (int j = 1; j < radii.length; j++) {
            double r0 = radii[j - 1];
            double r1 = radii[j];
            int op00 = propOpacity(a0 - angle, r0, blur, alpha);
            int op01 = propOpacity(a0 - angle, r1, blur, alpha);
            int op10 = propOpacity(a1 - angle, r0, blur, alpha);
            int op11 = propOpacity(a1 - angle, r1, blur, alpha);
            if ((op00 | op01 | op10 | op11) == 0) {
               continue;
            }
            vertex(entry, vc, transform(propVertex(a0, r0), frame, frag), (op00 << 24) | rgb);
            vertex(entry, vc, transform(propVertex(a0, r1), frame, frag), (op01 << 24) | rgb);
            vertex(entry, vc, transform(propVertex(a1, r1), frame, frag), (op11 << 24) | rgb);
            vertex(entry, vc, transform(propVertex(a1, r0), frame, frag), (op10 << 24) | rgb);
         }
      }
   }

   private static int propOpacity(double relAngle, double r, double blur, int alpha) {
      double halfBlade = 0.36 - 0.23 * r;
      double sigma = Math.min(blur, Math.PI - halfBlade);
      double wrapped = relAngle - Math.PI * Math.floor((relAngle + sigma) / Math.PI);
      double edge = 0.02 + 0.1 * sigma / Math.PI;
      double blade = ShahedTiming.smooth(-sigma - edge, -sigma + edge, wrapped)
         * (1.0 - ShahedTiming.smooth(halfBlade - edge, halfBlade + edge, wrapped))
         * halfBlade
         / (halfBlade + sigma);
      blade *= 1.0 - ShahedTiming.smooth(0.93, 1.0, r);
      double tipRing = ShahedTiming.smooth(0.86, 0.93, r)
         * (1.0 - ShahedTiming.smooth(0.93, 0.99, r))
         * 0.22
         * sigma
         / Math.PI;
      return (int) Math.round(alpha * Math.clamp(Math.max(blade, tipRing) * (1.0 - 0.15 * sigma / Math.PI), 0.0, 1.0));
   }

   private static Vec3 propVertex(double angle, double r) {
      double radius = ShahedMesh.PROP_HUB + r * (ShahedMesh.PROP_RADIUS - ShahedMesh.PROP_HUB);
      return new Vec3(ShahedMesh.PROP_X, radius * Math.sin(angle), radius * Math.cos(angle));
   }

   private static Vec3 transform(Vec3 local, ShahedFlight.Frame frame, ShahedFragment frag) {
      return frag == null ? frame.position().add(frame.rotate(local)) : frag.transform(local);
   }

   static void vertex(PoseStack.Pose entry, VertexConsumer vc, Vec3 pos, int argb) {
      vc.addVertex(entry, (float) pos.x, (float) pos.y, (float) pos.z).setColor(argb);
   }

   static int rgb(double r, double g, double b) {
      return (channel(r) << 16) | (channel(g) << 8) | channel(b);
   }

   static int channel(double v) {
      return (int) Math.round(255.0 * Math.clamp(v, 0.0, 1.0));
   }
}
