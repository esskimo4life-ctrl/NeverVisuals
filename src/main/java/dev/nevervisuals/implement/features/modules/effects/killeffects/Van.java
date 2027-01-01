package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import static java.lang.Math.*;
import static dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.*;

final class Van {
   private final Matrix4f mat;
   private final VertexConsumer vc;
   private final double light,alpha;
   private final int paint;
   private static final int RUBBER=0x202023, GLASS=0x334554, STEEL=0xA19F8B;
   private static final int[] SIDES={-1,1};

   private Van(Matrix4f mat,VertexConsumer vc,double light,double alpha,int paint) {
      this.mat=mat;
      this.vc=vc;
      this.light=light;
      this.alpha=alpha;
      this.paint=paint;
   }

   static double boarding(double sec) { return smooth(2.96,4.03,sec); }

   static void draw(EffectRenderContext ctx,double x,double y,double z,double yaw,double sec,double light,int paint) {
      double approach=max(0,1-sec/1.04), leave=max(0,sec-5.19);
      double travel=-9*approach*approach+7*leave*leave;
      double opacity=smooth(0,.16,sec)*(1-smooth(6.04,6.5,sec));
      double door=smooth(1.18,1.65,sec)-smooth(4.61,5.09,sec);
      double bob=.042*sin(17*(sec-1))*exp(-5*abs(sec-1))+.016*sin(23*sec)*min(1,abs(travel));
      ctx.submitQuads((pose,vc)->{
         Matrix4f local=new Matrix4f(pose.pose()).translate((float)x,(float)y,(float)z).rotateY((float)yaw);
         Matrix4f car=new Matrix4f(local).translate((float)travel,(float)bob,-2.18F);
         Van van=new Van(car,vc,light,opacity,paint);
         van.body(door,travel);
         for(int side:SIDES) {
            double step=smooth(side<0?1.42:1.84,side<0?2.44:2.78,sec);
            double back=smooth(3.15,side<0?4.32:4.59,sec);
            double walk=step-back;
            if(walk<=.005) continue;
            double px=side*(.31+.49*walk);
            double pz=-2.02+2.08*walk;
            double stride=sin(12*sec)*sin(PI*walk);
            Matrix4f actor=new Matrix4f(local).translate((float)px,(float)(.54*(1-walk)+.06*abs(stride)),(float)pz)
               .rotateY((float)(-side*walk*1.26));
            new Van(actor,vc,light,1,paint).guard(stride,smooth(2.5,2.91,sec)*(1-back));
         }
      });
      ctx.submitEnergyQuads((pose, vc) -> {
         Matrix4f local = new Matrix4f(pose.pose()).translate((float)x, (float)y, (float)z).rotateY((float)yaw);
         Matrix4f car = new Matrix4f(local).translate((float)travel, (float)bob, -2.18F);
         // Volumetric amber-white headlight beams projecting forward (+X)
         for (int s : SIDES) {
            emitTube(car, vc, new Vec3(2.62, 1.15, s * 0.79), new Vec3(6.2, 0.52, s * 1.18), 0.18, 0.78, 10, 0xFFF3BF, 0.22 * opacity, false, 1.0);
            // Red tail / brake light glow
            emitShadedSphere(car, vc, -2.62, 1.13, s * 0.89, 0.24, 6, 8, 0xEF4444, 0.42 * opacity, false, 0, 0, 1.0);
         }
         // Flashing red & blue roof strobe beacon bar
         boolean strobeLeft = ((int)(sec * 12.0) & 1) == 0;
         emitShadedBox(car, vc, 1.15, 2.52, -0.32, 0.12, 0.08, 0.24, 0, 0, 0, strobeLeft ? 0xFF2840 : 0x450A0A, opacity * 0.96, 20, 0.5, 0.2, 1.0);
         emitShadedBox(car, vc, 1.15, 2.52, 0.32, 0.12, 0.08, 0.24, 0, 0, 0, strobeLeft ? 0x0C4A6E : 0x38BDF8, opacity * 0.96, 20, 0.5, 0.2, 1.0);
         emitShadedSphere(car, vc, 1.15, 2.54, strobeLeft ? -0.32 : 0.32, 0.52, 6, 10, strobeLeft ? 0xFF2840 : 0x38BDF8, 0.32 * opacity, false, 0, 0, 1.0);
         // Exhaust smoke puffs while arriving / accelerating away
         if (abs(travel) > 0.25) {
            for (int e = 0; e < 3; e++) {
               double ep = (sec * 3.0 + e * 0.33) % 1.0;
               emitShadedSphere(car, vc, -2.75 - ep * 1.4, 0.34 + ep * 0.45, -0.68, 0.14 + ep * 0.24, 5, 7, 0x64748B, (1.0 - ep) * 0.28 * opacity, false, 0, 0, 1.0);
            }
         }
      });
      ctx.submitTexture(Ritual.BLOOM,(pose,vc)->{
         double cx=x+travel*cos(yaw)-2.18*sin(yaw),cz=z-travel*sin(yaw)-2.18*cos(yaw);
         for(int i=-1;i<=1;i++)
            emitGroundDecal(pose,vc,cx+i*1.36*cos(yaw),y+.018,cz-i*1.36*sin(yaw),1.8,-yaw,0x080808,.75*opacity);
      });
   }

   private void box(double x,double y,double z,double w,double h,double d,int color) {
      part(x,y,z,w,h,d,color,0,0);
   }

   private void part(double x,double y,double z,double w,double h,double d,int color,double pitch,double roll) {
      emitShadedBox(mat,vc,x,y,z,w*.5,h*.5,d*.5,pitch,0,roll,color,alpha,18,.14,.07,light);
   }

   private void body(double door,double travel) {
      box(0,.48,0,5.1,.28,2.02,RUBBER);
      box(-.53,2.38,0,4.11,.15,2.06,paint);
      box(-2.5,1.47,0,.13,1.8,2,paint);
      box(-.55,1.46,-.97,3.95,1.8,.1,paint);
      box(-1.59,1.46,.96,1.92,1.8,.11,paint);
      box(.96,1.46,.96,.62,1.8,.11,paint);
      box(0,1.45,-.84,1.48,1.72,.09,0x24251D);
      box(1.83,.96,0,1.48,.86,2,paint);
      box(1.51,1.44,0,.17,1.72,1.92,RUBBER);
      part(1.84,1.84,0,.11,1.19,1.93,GLASS,0,.56);
      box(2.56,.52,0,.22,.26,2.12,RUBBER);
      box(2.59,1.05,0,.06,.51,1.12,RUBBER);
      for(int j=0;j<4;j++) box(2.63,.89+j*.1,0,.05,.025,1.05,STEEL);
      for(int s:SIDES) {
         box(2.59,1.15,s*.79,.07,.26,.35,0xFFF3BF);
         box(-2.57,1.13,s*.89,.07,.43,.15,0xCD3222);
         box(1.41,1.85,s*.99,.55,.84,.05,GLASS);
         part(1.85,1.84,s*.98,.1,1.19,.1,paint,0,.56);
         box(1.62,1.66,s*1.13,.21,.26,.22,RUBBER);
         box(-.05,.6,s*1.023,4.83,.09,.06,RUBBER);
         wheel(-1.77,s,travel);
         wheel(1.78,s,travel);
      }
      double slide=-door*1.39;
      box(slide,1.46,1.06,1.33,1.8,.09,paint);
      // Overlapping olive, sand and dark patches stay attached to the sliding panel.
      for(int i=0;i<122;i++) {
         double u=(i*.618034)%1,v=(i*.414214)%1;
         double px=-2.39+3.48*u,py=.75+1.42*v;
         boolean moving=abs(px)<.67;
         if(moving && abs(px)>.54 || !moving && abs(px)<.81) continue;
         int color=mixRgb(paint,i%3==0?0xDCD1A0:i%3==1?0x41472D:0x272C23,.48);
         part(px+(moving?slide:0),py,(moving?1.11:1.02)+.001*(i%7),.19+.05*(i%3),.11+.046*(i%4),.012,color,0,sin(i)*.5);
      }
      box(slide+.47,1.35,1.15,.23,.055,.06,RUBBER);
      box(slide,2.29,1.13,1.36,.045,.045,RUBBER);
      // ТЦК
      double a=slide-.42;
      box(a,2.09,1.15,.33,.071,.03,0x11110F);
      box(a,1.89,1.15,.074,.42,.03,0x11110F);
      for(int s:SIDES) box(slide+s*.13,1.9,1.15,.072,.45,.03,0x11110F);
      box(slide,1.7,1.15,.39,.07,.03,0x11110F);
      box(slide+.17,1.64,1.15,.066,.14,.03,0x11110F);
      box(slide+.29,1.9,1.15,.07,.45,.03,0x11110F);
      for(int s:SIDES) part(slide+.42,1.9+s*.111,1.15,.072,.31,.03,0x11110F,0,-s*.78);
   }

   private void wheel(double x,int s,double travel) {
      Vec3 center=new Vec3(x,.43,s*1.09);
      emitTube(mat,vc,center.add(0,0,-s*.3),center,.43,.43,20,RUBBER,alpha,true,light);
      emitTube(mat,vc,center,center.add(0,0,s*.012),.43,.003,20,RUBBER,alpha,true,light);
      emitTube(mat,vc,center.add(0,0,s*.02),center.add(0,0,s*.04),.296,.001,20,STEEL,alpha,true,light);
      for(int i=0;i<8;i++) {
         double a=i*PI/4-travel/.43;
         part(x+.2*cos(a),.43+.2*sin(a),s*1.13,.068,.085,.016,RUBBER,0,a);
      }
      box(x,.43,s*1.137,.13,.13,.03,0x494941);
   }

   private void guard(double stride,double reach) {
      box(0,1.01,0,.51,.69,.32,paint);
      box(0,1.04,.15,.49,.49,.13,0x404632);
      box(0,.75,0,.55,.11,.38,RUBBER);
      box(0,1.57,0,.47,.46,.45,0x34372A);
      box(0,1.6,.227,.38,.087,.022,0x141512);
      box(0,1.76,0,.54,.21,.53,paint);
      for(int s:SIDES) {
         double angle=s*stride*.63;
         part(s*.135,.38,-.31*sin(angle),.249,.65,.25,paint,angle,0);
         box(s*.135,.11+.15*abs(angle),-.61*sin(angle)+.035,.25,.21,.33,RUBBER);
         double arm=1.36*reach-angle*.72;
         part(s*.353,1.3-.32*cos(arm),.32*sin(arm),.19,.66,.22,paint,-arm,0);
         box(s*.353,1.3-.63*cos(arm),.63*sin(arm),.19,.18,.2,0x303228);
      }
   }
}
