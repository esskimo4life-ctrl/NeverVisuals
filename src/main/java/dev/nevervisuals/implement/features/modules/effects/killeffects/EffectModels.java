package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import static java.lang.Math.*;
import static dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.*;

final class EffectModels {
   private static final int BRASS=0xE7B65F;
   private static final int[] SIDES={-1,1};

   private static void quad(Matrix4f m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int bottom,int top) {
      vtx(m,v,a.x,a.y,a.z,bottom);
      vtx(m,v,b.x,b.y,b.z,bottom);
      vtx(m,v,c.x,c.y,c.z,top);
      vtx(m,v,d.x,d.y,d.z,top);
   }

   // The same cross section is used at both ends of adjacent strips.
   private static Vec3 ring(Vec3 center,double angle,double radius) {
      return center.add(radius*cos(angle),0,radius*sin(angle));
   }

   static void ice(Matrix4f m,VertexConsumer v,Vec3 base,double yaw,double w,double h,double alpha,int tint) {
      Vec3[] prev=null;
      for(int j=0;j<=4;j++) {
         Vec3[] row=new Vec3[12];
         for(int i=0;i<12;i++) {
            double a=yaw+Math.TAU*i/12;
            double ridge=sin(i*7.93);
            double r=w*(1+.09*ridge)*switch(j){case 0->1.29;case 3->.94;case 4->.13;default->1.16;};
            double y=switch(j){case 0->0;case 1->.22;case 2->.59;case 3->.91;default->1.14;};
            row[i]=ring(base.add(j==4?w*.27:0,h*(y+(j==0?0:.073*ridge)),0),a+j*.046,r);
         }
         if(prev!=null) for(int i=0;i<12;i++) {
            int k=(i+1)%12;
            int shade=mixRgb(tint,0xffffff,.21+.15*sin(i*4.7+j)+j*.09);
            int dark=argb(shade,alpha*.39), bright=argb(0xF2FDFF,alpha*.57);
            quad(m,v,prev[i],prev[k],row[k],row[k],dark,bright);
            quad(m,v,prev[i],row[k],row[i],row[i],dark,argb(shade,alpha*.61));
         }
         prev=row;
      }
   }

   static void bow(Matrix4f m,VertexConsumer v,Vec3 center,double yaw,double size,double sec,int rgb) {
      for(int s:SIDES) {
         Vec3 last=center;
         for(int i=1;i<=12;i++) {
            double a=Math.TAU*i/12;
            double x=s*.085*(1-cos(a))*size;
            Vec3 p=center.add(x*cos(yaw),.064*sin(a)*size,-x*sin(yaw)+.029*sin(2*a)*size);
            emitTube(m,v,last,p,.015*size,.015*size,5,rgb,1,true,1);
            last=p;
         }
         Vec3 prev=center,edge=center;
         for(int i=1;i<=14;i++) {
            double u=i/14.,a=sec*4+s*8*u, x=s*u*(.09+.055*sin(a))*size;
            Vec3 next=center.add(x*cos(yaw),-u*size*(s==1?.41:.32),-x*sin(yaw)+.045*u*cos(a));
            Vec3 tip=next.add(.036*size*cos(a),0,.036*size*sin(a));
            quad(m,v,prev,edge,tip,next,argb(rgb,1),argb(mixRgb(rgb,0xffffff,.35+.3*cos(a)),1));
            prev=next;
            edge=tip;
         }
      }
   }

   static void piano(Matrix4f view,VertexConsumer v,double x,double y,double z,double yaw,double sx,double sy,
                     double lid,double fade,double ambient,double sec) {
      Matrix4f m=new Matrix4f(view).translate((float)x,(float)y,(float)z).rotateY((float)yaw)
         .scale((float)sx,(float)sy,(float)sx);
      // Cross sections of the curved case. The lid rotates around its straight bass edge.
      Matrix4f cover=new Matrix4f(m).translate(-.74F,.87F,0).rotateZ((float)(.39+lid)).translate(.74F,-.87F,0);
      for(int i=0;i<24;i++) {
         double a=i/24., b=(i+1)/24.;
         double za=-.56+1.68*a,zb=-.56+1.68*b;
         double l0=left(a),l1=left(b),r0=right(a),r1=right(b);
         for(int layer=0;layer<2;layer++) {
            Matrix4f mat=layer==0?m:cover;
            double low=layer==0?.4:.87,high=layer==0?.84:.925;
            Vec3 p=new Vec3(l0,low,za),q=new Vec3(r0,low,za),r=new Vec3(r1,low,zb),s=new Vec3(l1,low,zb);
            Vec3 u=p.add(0,high-low,0),w=q.add(0,high-low,0),f=r.add(0,high-low,0),g=s.add(0,high-low,0);
            int dark=argb(0x100E16,fade),rim=argb(0x36343D,fade);
            int gloss=argb(mixRgb(0x18151F,0x68616C,pow(max(0,cos(i*.42)),5)*.68),fade);
            quad(mat,v,p,q,r,s,dark,dark);
            quad(mat,v,u,w,f,g,layer==0?argb(0x82542E,fade):gloss,layer==0?argb(0x946438,fade):gloss);
            quad(mat,v,p,s,g,u,dark,rim);
            quad(mat,v,q,r,f,w,dark,gloss);
            if(i==0) quad(mat,v,p,q,w,u,dark,rim);
            if(i==23) quad(mat,v,s,r,f,g,dark,rim);
            if(layer==0) {
               emitTube(m,v,u,g,.013,.013,5,BRASS,fade,true,ambient);
               emitTube(m,v,w,f,.013,.013,5,BRASS,fade,true,ambient);
            }
         }
      }
      for(int i=0;i<32;i++) {
         double u=i/31.,xx=-.61+1.22*u;
         emitTube(m,v,new Vec3(xx,.856,-.44),new Vec3(xx*.74-.15,.856,.88-.61*u),
            .004,.004,4,i%4==0?0xFFE6B1:BRASS,fade,true,ambient);
      }
      // A0 to C8. Raised accidentals sit in the gaps between natural keys.
      double pitch=1.26/52;
      double dt=max(0,sec-.952);
      for(int i=0;i<52;i++) {
         double xx=.63-(i+.5)*pitch;
         double bounce=.014*sin(45*dt+i*.5)*exp(-7*dt)*min(1,dt*42);
         emitShadedBox(m,v,xx,.506+bounce,-.722,pitch*.465,.019,.117,0,0,0,0xFFFAE9,fade,32,.18,.05,ambient);
         if(i<51 && i%7!=1 && i%7!=4)
            emitShadedBox(m,v,xx-.5*pitch,.54+bounce,-.671,.0078,.018,.068,0,0,0,0x16151A,fade,42,.18,.03,ambient);
      }
      for(int s:SIDES)
         emitTube(m,v,new Vec3(.103*s,.05,-.68),new Vec3(.103*s,.42,-.61),.014,.022,6,BRASS,fade,true,ambient);
      emitTube(m,v,new Vec3(.48,.855,0),new Vec3(.48,.87+1.22*tan(.39+lid),0),.013,.013,6,BRASS,fade,true,ambient);
   }

   private static double left(double u) { return -.74+.53*pow(u,9); }
   private static double right(double u) { return .74-.52*smooth(.28,.83,u)-.32*pow(u,10); }

   static void flames(Matrix4f m,VertexConsumer v,Vec3 base,double width,double height,double sec,double fade) {
      for(int i=0;i<9;i++) {
         double a=i*2.4+sec*1.65,phase=i*4.2+sec*10;
         double h=height*(.86+.24*sin(phase))*(1-.036*i)*fade;
         Vec3 prev=ring(base,a,width*(.35+.09*i));
         double r=.15*fade;
         for(int j=1;j<=7;j++) {
            double u=j/7.,angle=a+u*1.9+.28*sin(phase-u*6);
            Vec3 p=ring(base.add(0,h*u,0),angle,width*(.35+.09*i)*(1-.61*u)+.13*u*sin(phase-u*5));
            double next=.18*fade*pow(1-u,.73)*(1+.24*sin(phase-u*8));
            emitTube(m,v,prev,p,r,next,6,mixRgb(0xFFDC69,0xE3310C,u),fade*(.37-.21*u),false,1);
            prev=p;
            r=next;
         }
      }
   }

   static void lightning(Matrix4f m,VertexConsumer v,Vec3 base,double yaw,double t,double fade) {
      double grow=smooth(0,.14,t);
      int color=mixRgb(0xFFDB94,0x373342,smooth(.05,.57,t));
      for(int i=0;i<9;i++) {
         double a=yaw+i*2.4;
         Vec3 prev=base.add(0,.038,0);
         for(int j=1;j<=6;j++) {
            double u=j/6.;
            Vec3 p=ring(base.add(0,.043+grow*(.12+.21*sin(i*3.76))*sin(PI*u),0),
               a+.18*sin(i*7+j*4),grow*u*(1.17+.4*sin(i*4)));
            double r=.078*(1-u)+.008;
            emitTube(m,v,prev,p,r+.012,r,6,color,fade,true,1);
            if(j==2 || j==4) {
               Vec3 tip=ring(p.add(0,.24*grow*(1-u),0),a+1.12,.26*grow);
               emitTube(m,v,p,tip,r,.002,5,color,fade,true,1);
            }
            prev=p;
         }
      }
   }

   // Low-poly rocks use a fixed asymmetric hull, rotated as a single rigid object.
   private static final Vec3[] ROCK=new Vec3[14];
   static {
      for(int i=0;i<7;i++) {
         ROCK[i]=ring(new Vec3(0,-.56+.14*sin(i*2.3),0),i*Math.TAU/7,.83+.16*cos(i*2.9));
         ROCK[i+7]=ring(new Vec3(0,.57+.18*cos(i*5),0),i*Math.TAU/7+.37,.84+.19*sin(i*4.6));
      }
   }
   private static final Vec3 TOP=new Vec3(.18,1,-.11),BOTTOM=new Vec3(-.14,-1,.12);

   static void rock(Matrix4f view,VertexConsumer v,double x,double y,double z,double w,double h,double d,
                    double pitch,double yaw,double roll,int color,double fade,double ambient,boolean lava) {
      Matrix4f m=new Matrix4f(view).translate((float)x,(float)y,(float)z)
         .rotateYXZ((float)yaw,(float)pitch,(float)roll).scale((float)w,(float)h,(float)d);
      for(int i=0;i<7;i++) {
         int k=(i+1)%7;
         Vec3 a=ROCK[i],b=ROCK[k],c=ROCK[k+7],e=ROCK[i+7];
         double sun=.5+.5*cos(i*Math.TAU/7+yaw);
         int side=argb(mixRgb(0x110F17,color,(.47+.49*sun)*ambient),fade);
         int lit=argb(mixRgb(color,0xAA9180,.05+.26*sun),fade);
         quad(m,v,a,b,c,e,side,lit);
         quad(m,v,e,c,TOP,TOP,lit,side);
         quad(m,v,a,b,BOTTOM,BOTTOM,side,argb(0x231E22,fade));
         if(lava) {
            Vec3 middle=a.lerp(e,.49).add(b.subtract(a).scale(.14));
            emitTube(m,v,a,middle,.019,.036,5,0xFF6615,1,false,1);
            emitTube(m,v,middle,e,.036,.011,5,0xFFBA47,1,false,1);
            emitTube(m,v,e,c,.013,.021,5,0xFF7024,1,false,1);
         }
      }
   }

   static void funnel(Matrix4f m,VertexConsumer v,Vec3 base,double sec,double env,int tint) {
      int sides=18;
      Vec3[] last=null;
      for(int j=0;j<=24;j++) {
         double u=j/24.,r=(.24+pow(u,1.35)*1.68)*(.85+.15*env);
         Vec3 axis=base.add(.28*sin(sec*3.1+u*3.6)*sin(PI*u),.08+u*5.2,.24*cos(sec*2.6+u*3.1)*sin(PI*u));
         Vec3[] row=new Vec3[sides];
         for(int i=0;i<sides;i++) {
            double a=i*Math.TAU/sides+sec*3.4-u*7;
            row[i]=ring(axis,a,r*(1+.065*sin(i*Math.TAU/3+u*4)+.08*cos(3*a-sec*7)));
         }
         if(last!=null) for(int i=0;i<sides;i++) {
            int k=(i+1)%sides;
            double band=.5+.5*sin(i*Math.TAU/3);
            int col=mixRgb(0x353E4A,mixRgb(tint,0xDEE9F5,.73),.15+.39*u+.29*band);
            double opacity=env*(.29+.21*band)*(1-.6*smooth(.8,1,u));
            quad(m,v,last[i],last[k],row[k],row[i],argb(col,opacity),argb(col,opacity*.94));
         }
         last=row;
      }
   }

   static void blade(Matrix4f view,VertexConsumer v,double x,double y,double z,double yaw,double tilt,
                     double angle,double radius,double alpha,int tint) {
      Matrix4f m=new Matrix4f(view).translate((float)x,(float)y,(float)z)
         .rotateY((float)yaw).rotateX((float)tilt).rotateY((float)-angle);
      double start=radius*.22;
      emitTube(m,v,new Vec3(start-.34,0,0),new Vec3(start,0,0),.034,.038,8,0x231725,alpha,true,1);
      for(int i=0;i<7;i++) {
         double xx=start-.32+.045*i;
         emitTube(m,v,new Vec3(xx,0,0),new Vec3(xx+.015,0,0),.039,.039,8,tint,alpha,true,1);
      }
      emitTube(m,v,new Vec3(start-.025,0,0),new Vec3(start+.025,0,0),.13,.13,12,BRASS,alpha,true,1);
      for(int i=0;i<12;i++) {
         double a=i/12.,b=(i+1)/12.;
         Vec3 p=new Vec3(start+(radius-start)*a,0,.13*a*(a-1));
         Vec3 q=new Vec3(start+(radius-start)*b,0,.13*b*(b-1));
         double w=.072*(1-pow(a,9)),d=.072*(1-pow(b,9));
         for(int s:SIDES) {
            Vec3 spine=p.add(0,s*w*.4,0),end=q.add(0,s*d*.4,0);
            quad(m,v,p.add(0,0,-w),q.add(0,0,-d),end,spine,argb(0x516277,alpha),argb(0xC2D3F3,alpha));
            quad(m,v,spine,end,q.add(0,0,d),p.add(0,0,w),argb(0xBDCAD8,alpha),argb(0xFFFFFF,alpha));
         }
      }
   }

   static void glass(Matrix4f view,VertexConsumer v,SimPose p,TerrainShard s,double fade) {
      Matrix4f m=new Matrix4f(view).translate((float)p.x(),(float)p.y(),(float)p.z())
         .rotateYXZ((float)p.ry(),(float)p.rx(),(float)p.rz());
      double w=s.sx(),d=s.sz(),h=s.crystal()?s.sy():.014;
      Vec3 a=new Vec3(-w,-h,-d),b=new Vec3(w,-.6*h,-.38*d),c=new Vec3((s.phase()-.5)*w,h,d);
      Vec3 mid=new Vec3(0,-.21*h,.02*d),normal=b.subtract(a).cross(c.subtract(a)).normalize().scale(.014);
      int edge=argb(0xF7FDFF,fade*.92),face=argb(s.rgb(),fade*.51);
      for(int sign:SIDES) {
         Vec3 apex=mid.add(normal.scale(sign));
         quad(m,v,a,b,apex,apex,edge,face);
         quad(m,v,b,c,apex,apex,face,edge);
         quad(m,v,c,a,apex,apex,face,face);
      }
   }

   static void disk(Matrix4f view,VertexConsumer v,Vec3 center,double radius,double sec,double fade,int tint) {
      Matrix4f m=new Matrix4f(view).translate((float)center.x,(float)center.y,(float)center.z)
         .rotateZ(.20F).rotateX(.34F);
      for(int arm=0;arm<4;arm++) {
         Vec3 last=null,outer=null;
         for(int j=0;j<=48;j++) {
            double u=j/48.,a=arm*PI/2+sec*2.6+u*5.4;
            double r=radius*(1.04+2.43*u*u);
            double h=radius*(.28*cos(a*2+sec)*(1-u)+.06*sin(7*a));
            Vec3 p=new Vec3(r*cos(a),h,r*sin(a));
            double width=radius*(.045+.19*sin(u*PI));
            Vec3 q=p.add(width*cos(a),width*.48,width*sin(a));
            if(j>0) {
               double alpha=fade*(1-u)*.56;
               quad(m,v,last,p,q,outer,argb(mixRgb(0xFFF1CF,tint,u),alpha),argb(tint,alpha*.13));
            }
            last=p;
            outer=q;
         }
      }
   }
}
