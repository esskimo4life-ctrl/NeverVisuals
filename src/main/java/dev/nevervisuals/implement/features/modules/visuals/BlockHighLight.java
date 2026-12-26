package dev.nevervisuals.implement.features.modules.visuals;

import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.Render3DUtil;

public class BlockHighLight extends Module {
   public final SelectSetting mode = new SelectSetting("setting.blockhighlight.mode.name", "setting.blockhighlight.mode.desc")
      .value("Dual Glow", "Pulse", "Corners", "Rainbow", "Static", "Box3D", "Cubes", "Focus", "BlockOverlay")
      .selected("Dual Glow");
   public final BooleanSetting smooth = new BooleanSetting("setting.blockhighlight.smooth.name", "setting.blockhighlight.smooth.desc").setValue(true);
   public final BooleanSetting outline = new BooleanSetting("setting.blockhighlight.outline.name", "setting.blockhighlight.outline.desc").setValue(true);
   public final BooleanSetting fill = new BooleanSetting("setting.blockhighlight.fill.name", "setting.blockhighlight.fill.desc").setValue(true);
   public final ValueSetting lineWidth = new ValueSetting("setting.blockhighlight.width.name", "setting.blockhighlight.width.desc")
      .setValue(2.0F)
      .range(1.0F, 5.0F);
   public final BooleanSetting useClientColor = new BooleanSetting("setting.blockhighlight.clientcolor.name", "setting.blockhighlight.clientcolor.desc")
      .setValue(true);
   public final ColorSetting color = new ColorSetting("setting.blockhighlight.color.name", "setting.blockhighlight.color.desc")
      .value(0xFF60A5FA)
      .visible(() -> !this.useClientColor.isValue() && !this.mode.isSelected("Rainbow"));

   private double curMinX, curMinY, curMinZ, curMaxX, curMaxY, curMaxZ;
   private boolean hasPos;
   private long lastNanos;

   public static BlockHighLight getInstance() {
      return Instance.get(BlockHighLight.class);
   }

   public BlockHighLight() {
      super("module.blockhighlight.name", ModuleCategory.VISUALS);
      this.setup(this.mode, this.smooth, this.outline, this.fill, this.lineWidth, this.useClientColor, this.color);
   }

   @Override
   public void deactivate() {
      this.hasPos = false;
      super.deactivate();
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent e) {
      if (!this.isEnabled() || mc.level == null) {
         return;
      }

      String style = this.mode.getSelected();
      int c = this.mode.isSelected("Rainbow")
         ? ColorUtil.rainbow(8, 0, 0.85F, 1.0F, 1.0F)
         : (this.useClientColor.isValue() ? ColorUtil.getClientColor() : this.color.getColor());
      float width = this.lineWidth.getValue();
      boolean doOutline = this.outline.isValue();
      boolean doFill = this.fill.isValue();
      Pose entry = e.getStack().last();

      if (style.equals("Cubes")) {
         this.hasPos = false;
         if (mc.player == null || mc.options.getCameraType().isFirstPerson()) {
            return;
         }
         Vec3 base = MathUtil.interpolate(mc.player).add(0.0, 1.1, 0.0);
         double t = System.currentTimeMillis() / 420.0;
         for (int i = 0; i < 4; i++) {
            double a = t + i * Math.PI * 0.5;
            Vec3 pos = base.add(Math.cos(a) * 1.1, Math.sin(t * 1.6 + i) * 0.35, Math.sin(a) * 1.1);
            AABB cube = new AABB(pos.x - 0.1, pos.y - 0.1, pos.z - 0.1, pos.x + 0.1, pos.y + 0.1, pos.z + 0.1);
            Render3DUtil.drawBox(entry, cube, c, width, doOutline, doFill, true);
         }
         return;
      }

      if (!(mc.hitResult instanceof BlockHitResult result) || result.getType() != Type.BLOCK) {
         this.hasPos = false;
         return;
      }

      BlockPos pos = result.getBlockPos();
      VoxelShape shape = mc.level.getBlockState(pos).getShape(mc.level, pos);

      if (style.equals("Box3D") || style.equals("Focus") || style.equals("BlockOverlay")) {
         this.hasPos = false;
         List<AABB> aabbs = shape.isEmpty() ? List.of(new AABB(0, 0, 0, 1, 1, 1)) : shape.toAabbs();
         double pulse = style.equals("Focus") ? 0.015 * Math.sin(System.currentTimeMillis() / 180.0) : 0.0;
         int drawColor = style.equals("BlockOverlay") ? ColorUtil.multAlpha(c, 0.85F) : c;
         for (AABB local : aabbs) {
            AABB box = local.move(pos).inflate(0.004 + pulse);
            Render3DUtil.drawBox(entry, box, drawColor, width, doOutline, doFill, true);
         }
         return;
      }

      AABB rawBounds = shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds();
      AABB shapeBounds = rawBounds.move(pos).inflate(0.002);
      long now = System.nanoTime();
      float dt = this.lastNanos == 0L ? 0.016F : Math.min(0.1F, (float)(now - this.lastNanos) / 1.0E9F);
      this.lastNanos = now;

      AABB drawBox;
      if (!this.smooth.isValue() || !this.hasPos) {
         this.curMinX = shapeBounds.minX;
         this.curMinY = shapeBounds.minY;
         this.curMinZ = shapeBounds.minZ;
         this.curMaxX = shapeBounds.maxX;
         this.curMaxY = shapeBounds.maxY;
         this.curMaxZ = shapeBounds.maxZ;
         this.hasPos = true;
         drawBox = shapeBounds;
      } else {
         float k = 1.0F - (float)Math.exp(-dt * 20.0F);
         this.curMinX += (shapeBounds.minX - this.curMinX) * k;
         this.curMinY += (shapeBounds.minY - this.curMinY) * k;
         this.curMinZ += (shapeBounds.minZ - this.curMinZ) * k;
         this.curMaxX += (shapeBounds.maxX - this.curMaxX) * k;
         this.curMaxY += (shapeBounds.maxY - this.curMaxY) * k;
         this.curMaxZ += (shapeBounds.maxZ - this.curMaxZ) * k;
         drawBox = new AABB(this.curMinX, this.curMinY, this.curMinZ, this.curMaxX, this.curMaxY, this.curMaxZ);
      }

      double time = System.currentTimeMillis() * 0.004;
      switch (style) {
         case "Pulse" -> {
            float pulse = 0.55F + 0.45F * (float)Math.sin(time);
            int pCol = ColorUtil.multAlpha(c, pulse);
            Render3DUtil.drawBox(entry, drawBox, pCol, width, doOutline, doFill, true);
         }
         case "Corners" -> {
            if (doFill) {
               Render3DUtil.drawBox(entry, drawBox, ColorUtil.multAlpha(c, 0.25F), width, false, true, true);
            }
            if (doOutline) {
               drawCorners(entry, drawBox, c, width);
            }
         }
         case "Dual Glow" -> {
            int c1 = ColorUtil.fade(8, 0, c, ColorUtil.getClientColorFade(180));
            if (doFill) {
               Render3DUtil.drawBox(entry, drawBox, ColorUtil.multAlpha(c1, 0.28F), width, false, true, true);
            }
            if (doOutline) {
               Render3DUtil.drawBox(entry, drawBox.inflate(0.004), ColorUtil.multAlpha(c1, 0.35F), width + 2.0F, true, false, true);
               Render3DUtil.drawBox(entry, drawBox, ColorUtil.replAlpha(c1, 1.0F), width, true, false, true);
            }
         }
         default -> Render3DUtil.drawBox(entry, drawBox, c, width, doOutline, doFill, true);
      }
   }

   private static void drawCorners(Pose entry, AABB box, int color, float width) {
      double dx = (box.maxX - box.minX) * 0.28;
      double dy = (box.maxY - box.minY) * 0.28;
      double dz = (box.maxZ - box.minZ) * 0.28;
      int solid = ColorUtil.replAlpha(color, 1.0F);
      for (int ix = 0; ix < 2; ix++) {
         double x = ix == 0 ? box.minX : box.maxX;
         double sx = ix == 0 ? dx : -dx;
         for (int iy = 0; iy < 2; iy++) {
            double y = iy == 0 ? box.minY : box.maxY;
            double sy = iy == 0 ? dy : -dy;
            for (int iz = 0; iz < 2; iz++) {
               double z = iz == 0 ? box.minZ : box.maxZ;
               double sz = iz == 0 ? dz : -dz;
               Vec3 corner = new Vec3(x, y, z);
               Render3DUtil.drawLine(entry, corner, corner.add(sx, 0, 0), solid, solid, width, true);
               Render3DUtil.drawLine(entry, corner, corner.add(0, sy, 0), solid, solid, width, true);
               Render3DUtil.drawLine(entry, corner, corner.add(0, 0, sz), solid, solid, width, true);
            }
         }
      }
   }
}
