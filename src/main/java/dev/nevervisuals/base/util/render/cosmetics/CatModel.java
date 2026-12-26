package dev.nevervisuals.base.util.render.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;

import com.mojang.math.Axis;
import java.util.ArrayList;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import static java.lang.Math.*;

final class CatModel {
   private static final Identifier WHITE = Identifier.fromNamespaceAndPath("nevervisuals","textures/ui/avatars/white.png");
   private static final int[] FUR={0x99949B,0x656C7E,0xFFEFDC,0xE38A39,0xC39358,0x92897D};
   private static final int[] INK={0x514E56,0x414553,0x201F25,0xAD5020,0x42291D,0x443C37};
   private static final int[] IRIS={0xBFC693,0xE88B24,0xC2D491,0xAC7330,0xBD8041,0xB2D285};
   private static final CatModel[] MODELS = new CatModel[FUR.length];
   static { for(int i=0;i<MODELS.length;i++) MODELS[i]=new CatModel(i); }
   private final Part head=new Part(), torso=new Part(), tail=new Part(), foot=new Part();
   private final float tilt;

   private CatModel(int i) {
      int fur=FUR[i], dark=INK[i], cream=i==5 ? 0xFFF8EB : i==1 ? 0x8992A4 : i==0 ? 0xCBC5C6 : 0xFFF1DC;
      tilt=i==5 ? -13 : i==2 ? 8 : 0;
      torso.ball(0,8,0,5.6,5.4,8,0,fur);
      torso.ball(0,8,5,4.6,5,3.8,0,cream);
      if(i==2) {
         torso.ball(-2,9,-3,3.9,4.7,4.7,0,dark);
         torso.ball(3,8,1,3,5,4,0,0xDB8339);
      }
      for(int s : new int[]{-1,1}) {
         if(i==4) {
            for(int n=0;n<12;n++) {
               double y=(n%3-1)*2.6, z=(n/3-1.5)*3+(n%2)*.6;
               torso.ball(s*5.5*sqrt(1-y*y/30-z*z/64),8+y,z,.53,.86,1.1,s*22,dark);
            }
         } else if(i!=1 && i!=2) {
            for(int k=-1;k<=1;k++) torso.ball(s*4.62,10,k*3,1,2.35,.58,s*20,dark);
         }
      }
      foot.ball(0,0,0,1.75,3,1.78,0,fur);
      foot.ball(0,-2,0.4,1.86,1.2,2,0,cream);
      tail.ball(0,3,-1,1.32,4,1.32,0,fur);
      tail.ball(0,7,-1,1.26,1.95,1.26,0,dark);
      head.ball(0,0,0,7,5.85,5.5,0,fur);
      for(int s : new int[]{-1,1}) {
         int ear=i==2 ? dark : fur;
         if(i==0) {
            head.ball(s*6.7,-.7,0,1.9,6.1,1.8,s*18,fur);
            head.ball(s*6.9,-1,.94,1.12,4.9,1,s*18,0xB8A4AA);
         } else if(i==4) {
            head.ball(s*4.6,6.2,0,1.95,4.65,1.65,-s*19,fur);
            head.ball(s*4.7,6.4,1,1.17,3.6,.86,-s*19,0x915941);
         } else {
            boolean fold=i==1 || i==5;
            head.ball(s*(i==3?5.6:5),4,0,i==3?3.95:3,fold?1.24:i==3?1.37:1.95,2,s*(fold?-17:i==3?18:32),ear);
            head.ball(s*5.5,4.1,1,1.8,fold?.62:1.14,1.2,s*(fold?-17:32),i==1?dark:0xBC8170);
         }
         if(i==2) {
            head.ball(s*3.3,1.4,2.1,3.55,4.1,3.05,0,dark);
            if(s==1) head.ball(3.4,4.65,1,2.1,1.1,2,0,0xDC8C44);
         } else if(i!=1) {
            for(int k=0;k<2;k++) head.ball(s*5,-.6-k,3.5,1.47,.28,.61,s*18,dark);
            head.ball(s*1.45,3.67,3.87,.52,1.64,.55,-s*16,dark);
         }
         head.ball(s*1.24,-1.68,4.69,2,1.58,1.14,0,cream);
         double r=i==2 || i==5 ? 2.23 : i==4 ? 1.52 : 1.65;
         double x=s*2.94, y=.64+(i==5?s*.34:0), z=i==2?5.08:4.83;
         head.ball(x,y,z,r,r,.71,0,0x211E22);
         head.ball(x,y,z+.24,r*.88,r*.88,.61,0,IRIS[i]);
         double pupil=i==5?.46:i==1?.62:i==2?.71:.76;
         head.ball(x+(i==5?s*.36:0),y,z+.51,r*pupil,r*.79,.49,0,0x100F14);
         head.ball(x-.42,y+.53,z+.96,.31,.31,.15,0,0xFFFFFF);
         for(int k=0;k<2;k++) head.ball(s*4.32,-1.84-k*.62,5.29,2.83,.064,.08,s*(5-k*12),0xEEE4D6);
      }
      head.ball(0,-1.09,5.87,.81,.52,.44,0,i==1||i==4 ? 0x27212A : 0xC97572);
   }

   static void submit(PoseStack p, SubmitNodeCollector q, CosmeticStyleData data, float yaw, float gait, float speed, int light) {
      CatModel cat=MODELS[Math.max(0,java.util.Arrays.asList(PetWalker.NAMES).indexOf(data.style()))];
      float scale=data.size()*(data.baby()?.029F:.041F);
      float clock=(System.nanoTime()%60000000000L)*1e-9F;
      p.pushPose();
      p.mulPose(Axis.YP.rotationDegrees(-yaw));
      p.scale(scale,scale,scale);
      float stride=(float)sin(gait)*speed;
      for(int side=-1;side<=1;side+=2) for(int end=-1;end<=1;end+=2) {
         float swing=stride*side*end;
         p.pushPose();
         p.translate(side*2.8,3.2+max(0,swing),end*4.35+swing*1.8);
         p.mulPose(Axis.XP.rotationDegrees(-swing*24));
         cat.foot.draw(p,q,light);
         p.popPose();
      }
      p.translate(0,abs(stride)*.55,0);
      cat.torso.draw(p,q,light);
      p.pushPose();
      p.translate(0,8,-6);
      p.mulPose(Axis.ZP.rotationDegrees(24*(float)sin(clock*3)));
      p.mulPose(Axis.XP.rotationDegrees(-28));
      cat.tail.draw(p,q,light);
      p.popPose();
      p.translate(0,13+.22*sin(clock*3),6);
      p.mulPose(Axis.ZP.rotationDegrees(cat.tilt+2*(float)sin(clock*2)));
      p.mulPose(Axis.YP.rotationDegrees(11*(1-speed)*(float)sin(clock*1.7)));
      cat.head.draw(p,q,light);
      p.popPose();
   }

   private record Vertex(float x,float y,float z,float nx,float ny,float nz,int color) {}
   private static final class Part {
      private final ArrayList<Vertex> mesh=new ArrayList<>();
      void ball(double x,double y,double z,double a,double b,double c,double angle,int color) {
         int n=max(a,max(b,c))>4?16:8;
         double co=cos(toRadians(angle)),si=sin(toRadians(angle));
         Vertex[][] grid=new Vertex[n/2+1][n];
         for(int j=0;j<=n/2;j++) for(int k=0;k<n;k++) {
            double lat=PI*(2.0*j/n-.5), lon=2*PI*k/n;
            double u=sin(lon)*cos(lat),v=sin(lat),w=cos(lon)*cos(lat);
            double nx=u/a,ny=v/b,nz=w/c,len=sqrt(nx*nx+ny*ny+nz*nz);
            grid[j][k]=new Vertex((float)(x+co*u*a-si*v*b),(float)(y+si*u*a+co*v*b),(float)(z+w*c),
               (float)((co*nx-si*ny)/len),(float)((si*nx+co*ny)/len),(float)(nz/len),0xFF000000|color);
         }
         for(int j=0;j<n/2;j++) for(int k=0;k<n;k++) {
            int next=(k+1)%n;
            mesh.add(grid[j][k]); mesh.add(grid[j][next]); mesh.add(grid[j+1][next]); mesh.add(grid[j+1][k]);
         }
      }
      void draw(PoseStack pose,SubmitNodeCollector q,int light) {
         q.submitCustomGeometry(pose,RenderTypes.entityCutout(WHITE),(p,vc)->{
            for(Vertex v:mesh) vc.addVertex(p,v.x,v.y,v.z).setColor(v.color).setUv(.5F,.5F)
               .setOverlay(655360).setLight(light).setNormal(p,v.nx,v.ny,v.nz);
         });
      }
   }
}
