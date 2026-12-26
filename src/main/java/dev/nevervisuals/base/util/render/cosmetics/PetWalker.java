package dev.nevervisuals.base.util.render.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class PetWalker {
   private static final Map<Integer, PetWalker.Walker> WALKERS = new HashMap<>();
   public static final String[] NAMES={"Котокрол","Серость","Куки","Рыжий","Тилкайо","Глупенький"};

   private PetWalker() {}
   public static void clear() { WALKERS.clear(); }

   public static void tick(Minecraft mc) {
      if (mc.level == null) {
         clear();
      } else {
         Iterator<Entry<Integer, PetWalker.Walker>> it = WALKERS.entrySet().iterator();

         while (it.hasNext()) {
            Entry<Integer, PetWalker.Walker> e = it.next();
            PetWalker.Walker w = e.getValue();
            if (++w.unseenTicks <= 100 && mc.level.getEntity(e.getKey()) instanceof Player player && w.level == mc.level) {
               step(w, player, mc.level);
            } else {
               it.remove();
            }
         }
      }
   }

   private static void step(PetWalker.Walker w, Player owner, ClientLevel level) {
      w.px = w.x;
      w.py = w.y;
      w.pz = w.z;
      w.pyaw = w.yaw;
      double bodyRad = Math.toRadians(owner.yBodyRot);
      double back = owner.isSprinting() ? 0.9 : 1.25;
      double side = 0.85;
      double fx = -Math.sin(bodyRad);
      double fz = Math.cos(bodyRad);
      double tx = owner.getX() - fx * back - fz * side;
      double tz = owner.getZ() - fz * back + fx * side;
      if (!w.placed) {
         w.x = tx;
         w.z = tz;
         w.y = ground(level, tx, owner.getY() + 1.0, tz, owner.getY());
         w.px = w.x;
         w.py = w.y;
         w.pz = w.z;
         w.yaw = owner.yBodyRot;
         w.pyaw = w.yaw;
         w.placed = true;
      }

      double dx = tx - w.x;
      double dz = tz - w.z;
      double dist = Math.sqrt(dx * dx + dz * dz);
      if (dist > 18.0 || Math.abs(owner.getY() - w.y) > 10.0) {
         w.x = tx;
         w.z = tz;
         w.y = ground(level, tx, owner.getY() + 1.0, tz, owner.getY());
         w.px = w.x;
         w.py = w.y;
         w.pz = w.z;
         w.vy = 0.0;
         dist = 0.0;
      }

      float want = dist < 0.4 ? 0.0F : (float)Mth.clamp((dist - 0.3) * 0.16, 0.06, 0.48);
      w.speed = w.speed + (want - w.speed) * (want > w.speed ? 0.35F : 0.5F);
      if (w.speed > 0.005F && dist > 1.0E-4) {
         double move = Math.min((double)w.speed, dist);
         w.x += dx / dist * move;
         w.z += dz / dist * move;
         float targetYaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
         w.yaw = w.yaw + Mth.clamp(Mth.wrapDegrees(targetYaw - w.yaw), -28.0F, 28.0F);
         w.idleTicks = 0;
      } else {
         w.speed = 0.0F;
         w.idleTicks++;
         w.yaw = w.yaw + Mth.clamp(Mth.wrapDegrees(owner.yBodyRot - w.yaw), -6.0F, 6.0F);
      }

      double floor = ground(level, w.x, w.y + 1.3, w.z, w.y);
      if (floor > w.y + 0.01) {
         if (floor - w.y <= 0.6) {
            w.y = floor;
            w.vy = 0.0;
         } else if (w.vy <= 0.0) {
            w.vy = 0.42;
         }
      }

      if (w.vy != 0.0 || w.y > floor + 0.01) {
         w.vy -= 0.08;
         w.vy *= 0.98;
         w.y = w.y + w.vy;
         if (w.y <= floor) {
            w.y = floor;
            w.vy = 0.0;
         }
      }

      w.previousGait=w.gait;
      w.gait+=Math.min(1.1F,w.speed*5);
   }

   private static double ground(ClientLevel level, double x, double fromY, double z, double refY) {
      int bx = Mth.floor(x);
      int bz = Mth.floor(z);
      int top = Mth.floor(fromY);
      int bottom = Mth.floor(refY) - 4;
      MutableBlockPos pos = new MutableBlockPos();

      for (int by = top; by >= bottom; by--) {
         pos.set(bx, by, bz);
         BlockState state = level.getBlockState(pos);
         if (!state.isAir()) {
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (!shape.isEmpty()) {
               double surface = by + shape.max(Axis.Y);
               if (surface <= fromY + 0.01) {
                  return surface;
               }
            }
         }
      }

      return refY;
   }

   public static void submitWorld(Player owner, CosmeticStyleData data, PoseStack poseStack, SubmitNodeCollector collector, Vec3 cam, float partial) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null) {
         Walker w=WALKERS.get(owner.getId());
         if (w==null || w.level!=mc.level) {
            w=new Walker(mc.level);
            WALKERS.put(owner.getId(),w);
            step(w,owner,mc.level);
         }
         w.unseenTicks = 0;
         if (w.placed) {
            double x = Mth.lerp(partial, w.px, w.x);
            double y = Mth.lerp(partial, w.py, w.y);
            double z = Mth.lerp(partial, w.pz, w.z);
            poseStack.pushPose();
            poseStack.setIdentity();
            poseStack.translate(x - cam.x, y - cam.y, z - cam.z);
            var pos=net.minecraft.core.BlockPos.containing(x,y+.3,z);
            int light=(mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,pos)<<4)
               | (mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY,pos)<<20);
            CatModel.submit(poseStack,collector,data,Mth.lerp(partial,w.pyaw,w.yaw),
               Mth.lerp(partial,w.previousGait,w.gait),Math.min(1,w.speed*6),light);
            poseStack.popPose();
         }
      }
   }

   public static void submitPreview(CosmeticStyleData data, PoseStack poseStack, SubmitNodeCollector collector) {
      poseStack.pushPose();
      poseStack.translate(-.78F,1.501F,.2F);
      poseStack.scale(-.9F,-.9F,.9F);
      CatModel.submit(poseStack,collector,data,180,0,0,15728880);
      poseStack.popPose();
   }

   private static final class Walker {
      final ClientLevel level;
      float gait,previousGait;
      double x;
      double y;
      double z;
      double px;
      double py;
      double pz;
      double vy;
      float yaw;
      float pyaw;
      float speed;
      int idleTicks;
      int unseenTicks;
      boolean placed;

      Walker(ClientLevel level) { this.level=level; }
   }
}
