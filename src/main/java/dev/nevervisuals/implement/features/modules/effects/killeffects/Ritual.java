package dev.nevervisuals.implement.features.modules.effects.killeffects;

import net.minecraft.resources.Identifier;
import static java.lang.Math.*;
import static dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.*;

final class Ritual {
   static final Identifier BLOOM = Identifier.parse("nevervisuals:textures/fx/bloom.png");
   static final Identifier SEAL = Identifier.parse("nevervisuals:textures/effect/seal.png");
   static final Identifier TAIJI = Identifier.parse("nevervisuals:textures/effect/taiji.png");

   static double lift(double t) { return smooth(.18,.68,t); }

   static void pillar(EffectRenderContext ctx,double x,double y,double z,int rgb,double opacity,double size) {
      if (opacity < .005) return;
      ctx.submitEnergyQuads((pose,vc)->{
         for (int i=0;i<6;i++) {
            double w=size*(.035+.024*i*i);
            emitBeam(pose.pose(),vc,x,y,z,x,y+45,z,w,argb(i==0?0xffffff:rgb,opacity*.93/(1+i*i)));
         }
      });
   }

   static void ascend(EffectRenderContext ctx,double x,double y,double z,double t,double height,int rgb,boolean motes) {
      double fade=smooth(0,.025,t)*(1-smooth(.81,1,t));
      double rise=lift(t)*height;
      double radius=3.45*smooth(0,.105,t);
      double flash=smooth(.22,.64,t)*(1-smooth(.73,.96,t));
      int warm=mixRgb(rgb,0xffffff,.57);
      pillar(ctx,x,y,z,rgb,fade,1.15+.09*sin(t*97));
      ctx.submitEmissiveTexture(SEAL,(pose,vc)->
         emitGroundDecal(pose,vc,x,y+.028,z,radius,t*2.2,warm,fade));
      ctx.submitEmissiveTexture(BLOOM,(pose,vc)->{
         emitGroundDecal(pose,vc,x,y+.021,z,radius*1.3,0,rgb,fade*.52);
         double r=.75+flash*5;
         emitBillboard(pose,vc,x,y+rise+1,z,r,r,0,warm,fade*(.35+.65*flash));
         emitBillboard(pose,vc,x,y+rise+1,z,r*1.85,.26,0,0xffffff,flash);
      });
      ctx.submitEnergyQuads((pose,vc)->{
         var m=pose.pose();
         double wave=fade*(1-smooth(.04,.22,t));
         emitFlatRing(m,vc,x,y+.04,z,radius*.94,radius,80,warm,wave,0);
         double spiral=fade*smooth(.1,.22,t)*(1-smooth(.63,.86,t));
         if(spiral>.01) {
            double top=1.8+rise;
            for(int i=0;i<128;i++) {
               double u=i/128., a=t*24+u*Math.TAU*3, b=a+Math.TAU*3/128;
               double r=.85+.25*sin(u*PI);
               emitBeam(m,vc,x+r*cos(a),y+u*top,z+r*sin(a),x+r*cos(b),y+(u+1./128)*top,
                  z+r*sin(b),.019,argb(warm,spiral));
            }
         }
         for(int i=0;i<32 && flash>.01;i++) {
            double a=i*2.4+t*2,r=flash*(3+i%6);
            emitBeam(m,vc,x,y+rise+1,z,x+r*cos(a),y+rise+1+r*sin(i*5.7),z+r*sin(a),
               .035+.018*(i%4),argb(warm,flash*.38));
         }
         if(motes) for(int i=0;i<94;i++) {
            double u=(i*.618034+t*(2+i%4))%1,a=i*2.4+t*7,r=.2+(i%11)*.17;
            emitDiamond(m,vc,x+r*cos(a),y+u*(height+3),z+r*sin(a),.013+.007*(i%4),.064,
               argb(warm,fade*sin(PI*u)));
         }
      });
   }

   static void impact(EffectRenderContext ctx,double x,double y,double z,double dt,int color,KillEffectMode mode) {
      if(dt<0 || dt>1.5 || mode==KillEffectMode.SAKURA) return;
      double u=dt/1.5;
      double fade=(1-smooth(.02,1,u));
      double radius=switch(mode) {
         case METEOR, SHAHED -> 4.4;
         case BALLOON, SLASH -> 1.2;
         case TORNADO -> 2.8;
         default -> 2.05;
      };
      int tint=switch(mode) {
         case PIANO -> 0xBC9165;
         case SHAHED, METEOR, BURN -> 0xFF923C;
         default -> color;
      };
      double r=radius*(1-exp(-5*u));
      ctx.submitEmissiveTexture(BLOOM,(pose,vc)->{
         emitGroundDecal(pose,vc,x,y+.018,z,.35+r,0,tint,.63*fade);
         if(mode!=KillEffectMode.BALLOON && mode!=KillEffectMode.TORNADO)
            emitBillboard(pose,vc,x,y+.38,z,radius*.8,.61,0,mixRgb(tint,0xffffff,.35),.57*exp(-13*u));
      });
      if(mode==KillEffectMode.BALLOON || mode==KillEffectMode.BURN || mode==KillEffectMode.TORNADO) return;
      ctx.submitTranslucentQuads((pose,vc)->{
         for(int i=0;i<32;i++) {
            double a=i*2.4,d=r*(.6+.43*((i*.618)%1)),h=dt*(1.8+(i%6)*.54)-4.9*dt*dt;
            if(h<=0) continue;
            double w=.012+.006*(i%4);
            emitDiamond(pose.pose(),vc,x+d*cos(a),y+h,z+d*sin(a),w,w*1.32,
               argb(mixRgb(tint,0xfff4d6,.46),fade*min(1,h*8)));
         }
      });
   }
}
