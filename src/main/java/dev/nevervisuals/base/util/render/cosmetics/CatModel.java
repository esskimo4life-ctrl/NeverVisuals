package dev.nevervisuals.base.util.render.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import static java.lang.Math.*;

/**
 * Chunky Minecraft cubic/voxel 3D pet models for all 6 walking pets.
 * Exposes voxel box lists so both world rendering and NeverStudioScreen share identical geometry.
 */
public final class CatModel {
   private static final Identifier WHITE = Identifier.fromNamespaceAndPath("nevervisuals", "textures/ui/avatars/white.png");
   private static final int[] FUR   = {0xFF9E98A2, 0xFF6B7387, 0xFFFFF2E2, 0xFFE68C3A, 0xFFC7965A, 0xFF968C80};
   private static final int[] INK   = {0xFF524E59, 0xFF424756, 0xFF222028, 0xFFB05220, 0xFF42291C, 0xFF463E38};
   private static final int[] CREAM = {0xFFD5CECE, 0xFF8E97AA, 0xFFFFF5E6, 0xFFFFF0D8, 0xFFF7E7CE, 0xFFFFF8EB};
   private static final int[] IRIS  = {0xFFBDD08E, 0xFFF09226, 0xFFB8D48A, 0xFFB57830, 0xFFCA883E, 0xFFB0D482};
   private static final CatModel[] MODELS = new CatModel[FUR.length];

   static {
      for (int i = 0; i < MODELS.length; i++) {
         MODELS[i] = new CatModel(i);
      }
   }

   public record VoxelBox(float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
   }

   public record StudioPetData(
      List<VoxelBox> torso,
      List<VoxelBox> head,
      List<VoxelBox> tail,
      List<VoxelBox> foot,
      float tiltDeg
   ) {
   }

   private final Part head = new Part();
   private final Part torso = new Part();
   private final Part tail = new Part();
   private final Part foot = new Part();
   private final float tilt;

   private CatModel(int i) {
      int fur = FUR[i];
      int dark = INK[i];
      int cream = CREAM[i];
      int innerEar = (i == 1) ? dark : (i == 4 ? 0xFF965C43 : 0xFFC98B96);
      int nose = (i == 1 || i == 4) ? 0xFF252028 : 0xFFD9787E;
      int collar = switch (i) {
         case 0 -> 0xFFF472B6;
         case 1 -> 0xFF60A5FA;
         case 2 -> 0xFFEF4444;
         case 3 -> 0xFFFBBF24;
         case 4 -> 0xFF34D399;
         default -> 0xFFA78BFA;
      };
      this.tilt = (i == 5) ? -11.0F : (i == 2 ? 6.0F : 0.0F);

      // --- CHUNKY CUBIC TORSO (10 x 8 x 14 voxel units) ---
      this.torso.box(-5.0F, 4.0F, -7.0F, 5.0F, 12.0F, 7.0F, fur);
      // Cream chest fluff & belly plate
      this.torso.box(-4.0F, 4.5F, 5.2F, 4.0F, 11.2F, 7.8F, cream);
      this.torso.box(-3.6F, 3.6F, -4.5F, 3.6F, 4.4F, 5.5F, cream);
      // Cute cubic collar + gold bell voxel
      this.torso.box(-5.25F, 10.6F, 4.6F, 5.25F, 12.2F, 6.8F, collar);
      this.torso.box(-1.0F, 9.6F, 7.2F, 1.0F, 11.4F, 8.6F, 0xFFFFD155);

      // Unique per-pet voxel fur markings
      if (i == 2) {
         // Куки — calico patches
         this.torso.box(-5.2F, 7.5F, -6.2F, 1.2F, 12.3F, 0.8F, dark);
         this.torso.box(1.5F, 6.0F, -3.5F, 5.25F, 11.5F, 3.2F, 0xFFDC8236);
      } else if (i == 4) {
         // Тилкайо — ocelot/serval voxel spots
         this.torso.box(-5.2F, 8.2F, -5.0F, -4.8F, 10.2F, -3.0F, dark);
         this.torso.box(-5.2F, 6.4F, -1.0F, -4.8F, 8.4F, 1.2F, dark);
         this.torso.box(-5.2F, 8.8F, 2.0F, -4.8F, 10.6F, 3.8F, dark);
         this.torso.box(4.8F, 8.5F, -4.2F, 5.2F, 10.4F, -2.0F, dark);
         this.torso.box(4.8F, 6.2F, 0.2F, 5.2F, 8.2F, 2.4F, dark);
         this.torso.box(-2.0F, 11.8F, -4.5F, 2.0F, 12.3F, -2.5F, dark);
         this.torso.box(-1.8F, 11.8F, 0.2F, 1.8F, 12.3F, 2.2F, dark);
      } else if (i == 0 || i == 3 || i == 5) {
         // Crisp tabby back stripes
         for (int z : new int[]{-4, 0, 3}) {
            this.torso.box(-5.15F, 9.2F, z - 0.8F, 5.15F, 12.25F, z + 0.8F, dark);
         }
      }

      // --- CHUNKY CUBIC PAW (3.4 x 5.2 x 3.4) ---
      this.foot.box(-1.7F, -2.6F, -1.7F, 1.7F, 2.6F, 1.7F, fur);
      this.foot.box(-1.85F, -3.2F, -1.2F, 1.85F, -1.6F, 2.25F, cream);

      // --- 2-SEGMENT CUBIC TAIL ---
      this.tail.box(-1.4F, 0.0F, -1.4F, 1.4F, 5.6F, 1.4F, fur);
      this.tail.box(-1.3F, 5.4F, -1.3F, 1.3F, 8.6F, 1.3F, dark);
      this.tail.box(-1.1F, 8.4F, -1.1F, 1.1F, 9.6F, 1.1F, cream);

      // --- CHUNKY CUBIC HEAD (12 x 10 x 10 voxel units) ---
      this.head.box(-6.0F, -4.5F, -4.5F, 6.0F, 5.5F, 5.0F, fur);
      // Forehead tufts & markings
      if (i == 2) {
         this.head.box(-6.15F, 0.2F, -0.5F, -1.0F, 5.7F, 5.15F, dark);
         this.head.box(1.2F, 2.4F, 1.0F, 6.15F, 5.7F, 5.15F, 0xFFDC8236);
      } else if (i != 1) {
         this.head.box(-2.4F, 3.2F, 4.7F, -1.2F, 5.55F, 5.2F, dark);
         this.head.box(-0.6F, 2.6F, 4.7F, 0.6F, 5.55F, 5.2F, dark);
         this.head.box(1.2F, 3.2F, 4.7F, 2.4F, 5.55F, 5.2F, dark);
      }

      // Ears per pet style (all strictly chunky cubic/stepped voxels!)
      for (int s : new int[]{-1, 1}) {
         int earCol = (i == 2) ? dark : fur;
         if (i == 0) {
            // Котокрол — tall floppy cubic bunny ears
            float ex = s * 6.0F;
            float xMin = s < 0 ? ex - 2.6F : ex;
            float xMax = s < 0 ? ex : ex + 2.6F;
            this.head.box(xMin, 2.2F, -1.8F, xMax, 5.8F, 1.8F, earCol);
            this.head.box(xMin - s * 0.4F, -4.2F, -1.6F, xMax - s * 0.4F, 2.8F, 1.6F, earCol);
            float ixMin = s < 0 ? ex - 1.8F : ex + 0.2F;
            float ixMax = s < 0 ? ex - 0.2F : ex + 1.8F;
            this.head.box(ixMin, -3.2F, 1.2F, ixMax, 4.6F, 2.0F, innerEar);
         } else if (i == 4) {
            // Тилкайо — tall pointed stepped cubic serval ears
            float cx = s * 4.0F;
            this.head.box(cx - 2.0F, 5.5F, -1.5F, cx + 2.0F, 9.2F, 1.6F, earCol);
            this.head.box(cx - 1.3F, 9.2F, -1.2F, cx + 1.3F, 11.4F, 1.2F, dark);
            this.head.box(cx - 1.1F, 5.7F, 1.2F, cx + 1.1F, 9.0F, 1.85F, innerEar);
         } else if (i == 1 || i == 5) {
            // Серость & Глупенький — cute folded-down cubic Scottish-fold ears
            float cx = s * 4.6F;
            this.head.box(cx - 2.2F, 5.0F, -1.6F, cx + 2.2F, 6.8F, 2.2F, earCol);
            this.head.box(cx - 1.8F + s * 1.0F, 3.6F, 1.2F, cx + 1.8F + s * 1.0F, 5.8F, 3.4F, earCol);
         } else {
            // Куки & Рыжий — crisp stepped cubic cat ears
            float cx = s * 3.9F;
            this.head.box(cx - 2.0F, 5.5F, -1.4F, cx + 2.0F, 7.6F, 1.6F, earCol);
            this.head.box(cx - 1.2F, 7.6F, -1.1F, cx + 1.2F, 9.2F, 1.3F, earCol);
            this.head.box(cx - 1.0F, 5.7F, 1.2F, cx + 1.0F, 7.8F, 1.85F, innerEar);
         }

         // Blocky fluffy cheeks
         float chx = s * 4.6F;
         this.head.box(chx - 1.9F, -3.4F, 3.2F, chx + 1.9F, -0.4F, 5.25F, fur);

         // Muzzle puffs
         float mx = s * 1.35F;
         this.head.box(mx - 1.35F, -3.4F, 4.9F, mx + 1.35F, -1.1F, 6.25F, cream);

         // 3-layer pixel voxel eyes (dark outline -> colored iris -> pupil -> sparkle pixel)
         float ex = s * 2.95F;
         float ey = 0.7F + (i == 5 ? s * 0.45F : 0.0F);
         float eHalf = (i == 2 || i == 5) ? 1.8F : 1.5F;
         // Dark outline frame
         this.head.box(ex - eHalf, ey - eHalf, 4.85F, ex + eHalf, ey + eHalf, 5.25F, 0xFF1D1B22);
         // Colored iris
         float irHalf = eHalf * 0.78F;
         this.head.box(ex - irHalf, ey - irHalf, 5.05F, ex + irHalf, ey + irHalf, 5.4F, IRIS[i]);
         // Black pupil (derpy asymmetric offset for Глупенький)
         float pxOff = (i == 5) ? s * 0.38F : 0.0F;
         float puHalf = eHalf * 0.45F;
         this.head.box(ex - puHalf + pxOff, ey - irHalf * 0.85F, 5.22F, ex + puHalf + pxOff, ey + irHalf * 0.85F, 5.55F, 0xFF0E0D12);
         // White glint pixel
         this.head.box(ex - eHalf * 0.65F, ey + eHalf * 0.22F, 5.40F, ex - eHalf * 0.15F, ey + eHalf * 0.72F, 5.70F, 0xFFFFFFFF);

         // Tiny blocky whiskers
         this.head.box(s * 5.6F, -2.0F, 4.5F, s * 7.6F, -1.55F, 4.95F, 0xFFF0E8DC);
         this.head.box(s * 5.6F, -2.9F, 4.5F, s * 7.3F, -2.45F, 4.95F, 0xFFF0E8DC);
      }

      // Cute pixel nose
      this.head.box(-0.95F, -1.65F, 5.95F, 0.95F, -0.55F, 6.65F, nose);
   }

   public static StudioPetData getStudioData(String styleName) {
      int idx = Math.max(0, Arrays.asList(PetWalker.NAMES).indexOf(styleName));
      CatModel m = MODELS[idx];
      return new StudioPetData(m.torso.boxes, m.head.boxes, m.tail.boxes, m.foot.boxes, m.tilt);
   }

   static void submit(PoseStack p, SubmitNodeCollector q, CosmeticStyleData data, float yaw, float gait, float speed, int light) {
      CatModel cat = MODELS[Math.max(0, Arrays.asList(PetWalker.NAMES).indexOf(data.style()))];
      float scale = data.size() * (data.baby() ? 0.029F : 0.041F);
      float clock = (System.nanoTime() % 60_000_000_000L) * 1.0E-9F;
      p.pushPose();
      p.mulPose(Axis.YP.rotationDegrees(-yaw));
      p.scale(scale, scale, scale);
      float stride = (float)sin(gait) * speed;
      for (int side = -1; side <= 1; side += 2) {
         for (int end = -1; end <= 1; end += 2) {
            float swing = stride * side * end;
            p.pushPose();
            p.translate(side * 2.95F, 3.2F + max(0.0F, swing), end * 4.5F + swing * 1.8F);
            p.mulPose(Axis.XP.rotationDegrees(-swing * 24.0F));
            cat.foot.draw(p, q, light);
            p.popPose();
         }
      }
      p.translate(0.0F, abs(stride) * 0.55F, 0.0F);
      cat.torso.draw(p, q, light);
      p.pushPose();
      p.translate(0.0F, 9.2F, -6.4F);
      p.mulPose(Axis.ZP.rotationDegrees(22.0F * (float)sin(clock * 3.0F)));
      p.mulPose(Axis.XP.rotationDegrees(-30.0F));
      cat.tail.draw(p, q, light);
      p.popPose();
      p.translate(0.0F, 13.0F + 0.22F * (float)sin(clock * 3.0F), 6.0F);
      p.mulPose(Axis.ZP.rotationDegrees(cat.tilt + 2.0F * (float)sin(clock * 2.0F)));
      p.mulPose(Axis.YP.rotationDegrees(11.0F * (1.0F - speed) * (float)sin(clock * 1.7F)));
      cat.head.draw(p, q, light);
      p.popPose();
   }

   private static int shade(int argb, float factor) {
      int a = (argb >>> 24) & 0xFF;
      int r = Math.min(255, Math.round(((argb >> 16) & 0xFF) * factor));
      int g = Math.min(255, Math.round(((argb >> 8) & 0xFF) * factor));
      int b = Math.min(255, Math.round((argb & 0xFF) * factor));
      return (a << 24) | (r << 16) | (g << 8) | b;
   }

   private record Vertex(float x, float y, float z, float nx, float ny, float nz, int color) {
   }

   private static final class Part {
      private final List<VoxelBox> boxes = new ArrayList<>();
      private final List<Vertex> mesh = new ArrayList<>();

      void box(float x1, float y1, float z1, float x2, float y2, float z2, int color) {
         this.boxes.add(new VoxelBox(x1, y1, z1, x2, y2, z2, color));
         int cTop = shade(color, 1.00F);
         int cBot = shade(color, 0.62F);
         int cFB  = shade(color, 0.88F);
         int cLR  = shade(color, 0.80F);

         // +Y top
         this.quad(x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, 0, 1, 0, cTop);
         // -Y bottom
         this.quad(x1, y1, z2, x1, y1, z1, x2, y1, z1, x2, y1, z2, 0, -1, 0, cBot);
         // +Z front
         this.quad(x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, 0, 0, 1, cFB);
         // -Z back
         this.quad(x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1, 0, 0, -1, cFB);
         // +X right
         this.quad(x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2, 1, 0, 0, cLR);
         // -X left
         this.quad(x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, -1, 0, 0, cLR);
      }

      private void quad(
         float ax, float ay, float az, float bx, float by, float bz,
         float cx, float cy, float cz, float dx, float dy, float dz,
         float nx, float ny, float nz, int c
      ) {
         this.mesh.add(new Vertex(ax, ay, az, nx, ny, nz, c));
         this.mesh.add(new Vertex(bx, by, bz, nx, ny, nz, c));
         this.mesh.add(new Vertex(cx, cy, cz, nx, ny, nz, c));
         this.mesh.add(new Vertex(dx, dy, dz, nx, ny, nz, c));
      }

      void draw(PoseStack pose, SubmitNodeCollector q, int light) {
         q.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> {
            for (Vertex v : this.mesh) {
               vc.addVertex(p, v.x, v.y, v.z)
                  .setColor(v.color)
                  .setUv(0.5F, 0.5F)
                  .setOverlay(655360)
                  .setLight(light)
                  .setNormal(p, v.nx, v.ny, v.nz);
            }
         });
      }
   }
}
