package dev.nevervisuals.implement.features.modules.cosmetics.figura;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Native Blockbench (.bbmodel) 3D avatar representation rendered directly via SubmitNodeCollector.
 * Works on Fabric 1.21.11 / MobileGlues without requiring the external Figura mod.
 */
public final class BbModelAvatar {
   public enum Slot {
      ROOT, HEAD, BODY, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG
   }

   public record Quad(
      int texIndex,
      float[] x, float[] y, float[] z,
      float[] u, float[] v,
      float nx, float ny, float nz
   ) {
   }

   public static final class Bone {
      public final String name;
      public final Slot slot;
      public final boolean isSlotRoot;
      public final float originX;
      public final float originY;
      public final float originZ;
      public final List<Quad> quads = new ArrayList<>();
      public final List<Bone> children = new ArrayList<>();

      public Bone(String name, Slot slot, boolean isSlotRoot, float originX, float originY, float originZ) {
         this.name = name;
         this.slot = slot;
         this.isSlotRoot = isSlotRoot;
         this.originX = originX;
         this.originY = originY;
         this.originZ = originZ;
      }
   }

   public final String id;
   public final List<Identifier> textureIds = new ArrayList<>();
   public final List<DynamicTexture> ownedTextures = new ArrayList<>();
   public final List<Bone> roots = new ArrayList<>();
   public final int totalQuads;

   // Scratch buffers per-frame to avoid allocations on the render thread
   private final Map<Integer, List<BakedQuad>> frameBatches = new HashMap<>();

   private record BakedQuad(
      float x0, float y0, float z0, float u0, float v0,
      float x1, float y1, float z1, float u1, float v1,
      float x2, float y2, float z2, float u2, float v2,
      float x3, float y3, float z3, float u3, float v3,
      float nx, float ny, float nz
   ) {
   }

   public BbModelAvatar(String id, int totalQuads) {
      this.id = id;
      this.totalQuads = totalQuads;
   }

   public void render(
      PoseStack matrices,
      SubmitNodeCollector collector,
      PlayerModel model,
      int light,
      int overlay,
      int tint
   ) {
      if (this.textureIds.isEmpty() || this.roots.isEmpty()) {
         return;
      }

      // Reset frame batch lists without freeing capacity
      for (List<BakedQuad> list : this.frameBatches.values()) {
         list.clear();
      }

      Matrix4f baseMat = new Matrix4f();
      Matrix4f tempMat = new Matrix4f();
      Matrix3f normMat = new Matrix3f();
      Vector4f v4 = new Vector4f();
      Vector3f n3 = new Vector3f();

      for (Bone root : this.roots) {
         this.collectBone(root, baseMat, model, Slot.ROOT, tempMat, normMat, v4, n3);
      }

      for (Map.Entry<Integer, List<BakedQuad>> entry : this.frameBatches.entrySet()) {
         List<BakedQuad> list = entry.getValue();
         if (list.isEmpty()) {
            continue;
         }
         int texIdx = entry.getKey();
         if (texIdx < 0 || texIdx >= this.textureIds.size()) {
            texIdx = 0;
         }
         Identifier texId = this.textureIds.get(texIdx);
         // Snapshot array so deferred submitCustomGeometry renders exact pose for this frame
         final BakedQuad[] snapshot = list.toArray(new BakedQuad[0]);
         collector.submitCustomGeometry(matrices, RenderTypes.entityCutoutNoCull(texId), (pose, vc) -> {
            Matrix4f poseMat = pose.pose();
            Matrix3f poseNorm = pose.normal();
            float tx, ty, tz, nx, ny, nz;
            for (BakedQuad q : snapshot) {
               // Transform normal once per quad
               nx = poseNorm.m00() * q.nx + poseNorm.m10() * q.ny + poseNorm.m20() * q.nz;
               ny = poseNorm.m01() * q.nx + poseNorm.m11() * q.ny + poseNorm.m21() * q.nz;
               nz = poseNorm.m02() * q.nx + poseNorm.m12() * q.ny + poseNorm.m22() * q.nz;
               emitVertex(vc, poseMat, q.x0, q.y0, q.z0, q.u0, q.v0, tint, overlay, light, nx, ny, nz);
               emitVertex(vc, poseMat, q.x1, q.y1, q.z1, q.u1, q.v1, tint, overlay, light, nx, ny, nz);
               emitVertex(vc, poseMat, q.x2, q.y2, q.z2, q.u2, q.v2, tint, overlay, light, nx, ny, nz);
               emitVertex(vc, poseMat, q.x3, q.y3, q.z3, q.u3, q.v3, tint, overlay, light, nx, ny, nz);
            }
         });
      }
   }

   private static void emitVertex(
      VertexConsumer vc, Matrix4f mat,
      float x, float y, float z, float u, float v,
      int color, int overlay, int light,
      float nx, float ny, float nz
   ) {
      float vx = mat.m00() * x + mat.m10() * y + mat.m20() * z + mat.m30();
      float vy = mat.m01() * x + mat.m11() * y + mat.m21() * z + mat.m31();
      float vz = mat.m02() * x + mat.m12() * y + mat.m22() * z + mat.m32();
      vc.addVertex(vx, vy, vz, color, u, v, overlay, light, nx, ny, nz);
   }

   private void collectBone(
      Bone bone,
      Matrix4f parentMat,
      PlayerModel model,
      Slot inheritedSlot,
      Matrix4f tempMat,
      Matrix3f normMat,
      Vector4f v4,
      Vector3f n3
   ) {
      Matrix4f myMat = parentMat;
      Slot curSlot = inheritedSlot;

      if (bone.isSlotRoot && bone.slot != Slot.ROOT) {
         ModelPart part = partFor(model, bone.slot);
         if (part != null) {
            float dx = 0.0F, dy = 0.0F, dz = 0.0F;
            var init = part.getInitialPose();
            // For ROOT/BODY/HEAD/ARM/LEG apply delta translation and full rotation around bone pivot
            dx = (part.x - init.x()) / 16.0F;
            dy = (part.y - init.y()) / 16.0F;
            dz = (part.z - init.z()) / 16.0F;

            // Only apply body delta once; limbs follow their own vanilla rotations
            myMat = new Matrix4f(parentMat);
            float px = -bone.originX / 16.0F;
            float py = (24.0F - bone.originY) / 16.0F;
            float pz = bone.originZ / 16.0F;

            if (inheritedSlot == Slot.BODY && bone.slot != Slot.BODY) {
               // Inside torso hierarchy, keep limb rotation relative to torso
               myMat.translate(px, py, pz);
               float rx = part.xRot - model.body.xRot;
               float ry = part.yRot - model.body.yRot;
               float rz = part.zRot - model.body.zRot;
               if (Math.abs(rz) > 1.0E-4F) myMat.rotateZ(rz);
               if (Math.abs(ry) > 1.0E-4F) myMat.rotateY(ry);
               if (Math.abs(rx) > 1.0E-4F) myMat.rotateX(rx);
               myMat.translate(-px, -py, -pz);
            } else {
               myMat.translate(px + dx, py + dy, pz + dz);
               if (Math.abs(part.zRot) > 1.0E-4F) myMat.rotateZ(part.zRot);
               if (Math.abs(part.yRot) > 1.0E-4F) myMat.rotateY(part.yRot);
               if (Math.abs(part.xRot) > 1.0E-4F) myMat.rotateX(part.xRot);
               myMat.translate(-px, -py, -pz);
            }
            curSlot = bone.slot;
         }
      }

      if (!bone.quads.isEmpty()) {
         myMat.normal(normMat);
         for (Quad q : bone.quads) {
            v4.set(q.x[0], q.y[0], q.z[0], 1.0F).mul(myMat);
            float x0 = v4.x, y0 = v4.y, z0 = v4.z;
            v4.set(q.x[1], q.y[1], q.z[1], 1.0F).mul(myMat);
            float x1 = v4.x, y1 = v4.y, z1 = v4.z;
            v4.set(q.x[2], q.y[2], q.z[2], 1.0F).mul(myMat);
            float x2 = v4.x, y2 = v4.y, z2 = v4.z;
            v4.set(q.x[3], q.y[3], q.z[3], 1.0F).mul(myMat);
            float x3 = v4.x, y3 = v4.y, z3 = v4.z;
            n3.set(q.nx, q.ny, q.nz).mul(normMat).normalize();
            this.frameBatches
               .computeIfAbsent(q.texIndex, k -> new ArrayList<>(64))
               .add(new BakedQuad(
                  x0, y0, z0, q.u[0], q.v[0],
                  x1, y1, z1, q.u[1], q.v[1],
                  x2, y2, z2, q.u[2], q.v[2],
                  x3, y3, z3, q.u[3], q.v[3],
                  n3.x, n3.y, n3.z
               ));
         }
      }

      for (Bone child : bone.children) {
         this.collectBone(child, myMat, model, curSlot, tempMat, normMat, v4, n3);
      }
   }

   private static ModelPart partFor(PlayerModel model, Slot slot) {
      return switch (slot) {
         case HEAD -> model.head;
         case BODY -> model.body;
         case LEFT_ARM -> model.leftArm;
         case RIGHT_ARM -> model.rightArm;
         case LEFT_LEG -> model.leftLeg;
         case RIGHT_LEG -> model.rightLeg;
         default -> null;
      };
   }

   public void release() {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.getTextureManager() != null) {
         for (Identifier id : this.textureIds) {
            try {
               mc.getTextureManager().release(id);
            } catch (Throwable ignored) {
            }
         }
      }
      for (DynamicTexture tex : this.ownedTextures) {
         try {
            tex.close();
         } catch (Throwable ignored) {
         }
      }
      this.textureIds.clear();
      this.ownedTextures.clear();
   }
}
