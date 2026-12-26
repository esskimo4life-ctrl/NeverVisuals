package dev.nevervisuals.implement.features.modules.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.ProjectionUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.mixins.accessor.RenderTypeAccessor;

public class Trajectories extends Module {
   private static final RenderType LINES_TYPE = RenderTypeAccessor.of(
      "never_trajectories_lines",
      RenderSetup.builder(RenderPipelines.LINES)
         .useLightmap()
         .useOverlay()
         .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
         .createRenderSetup()
   );

   private static final RenderType QUADS_TYPE = RenderTypeAccessor.of(
      "never_trajectories_quads",
      RenderSetup.builder(RenderPipelines.DEBUG_QUADS)
         .useLightmap()
         .useOverlay()
         .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
         .createRenderSetup()
   );

   private record ProjectileSpec(double speed, double gravity, double drag, double waterDrag, float pitchOffset, int maxTicks) {
   }

   public final SelectSetting colorMode = new SelectSetting("setting.trajectories.colormode.name", "setting.trajectories.colormode.desc")
      .value("Sync", "Custom")
      .selected("Sync");

   public final ColorSetting color = new ColorSetting("setting.trajectories.color.name", "setting.trajectories.color.desc")
      .setColor(0xFF8B5CF6)
      .visible(() -> this.colorMode.isSelected("Custom"));

   public final ColorSetting hitEntityColor = new ColorSetting("setting.trajectories.hitentitycolor.name", "setting.trajectories.hitentitycolor.desc")
      .setColor(0xFFFF4D6D);

   public final BooleanSetting showLandingRing = new BooleanSetting("setting.trajectories.ring.name", "setting.trajectories.ring.desc")
      .setValue(true);

   public final BooleanSetting showLandingInfo = new BooleanSetting("setting.trajectories.landinginfo.name", "setting.trajectories.landinginfo.desc")
      .setValue(true);

   public final BooleanSetting showOffhand = new BooleanSetting("setting.trajectories.offhand.name", "setting.trajectories.offhand.desc")
      .setValue(true);

   public final ValueSetting lineWidth = new ValueSetting("setting.trajectories.linewidth.name", "setting.trajectories.linewidth.desc")
      .setValue(2.5F)
      .range(1.0F, 5.0F);

   private volatile Vec3 lastLandingPos;
   private volatile float lastDistance;
   private volatile float lastFlightSeconds;
   private volatile boolean lastHitEntity;
   private volatile boolean lastIsWindCharge;
   private volatile int lastRgb;
   private volatile long lastFrameMs;

   public Trajectories() {
      super("module.trajectories.name", ModuleCategory.VISUALS);
      this.setup(this.colorMode, this.color, this.hitEntityColor, this.showLandingRing, this.showLandingInfo, this.showOffhand, this.lineWidth);
   }

   public static Trajectories getInstance() {
      return Instance.get(Trajectories.class);
   }

   private ProjectileSpec resolveSpec(LocalPlayer player, ItemStack stack) {
      if (stack == null || stack.isEmpty()) {
         return null;
      }
      Item item = stack.getItem();
      if (item == Items.ENDER_PEARL || item == Items.SNOWBALL || item == Items.EGG) {
         return new ProjectileSpec(1.5, 0.03, 0.99, 0.8, 0.0F, 160);
      }
      if (item == Items.SPLASH_POTION || item == Items.LINGERING_POTION) {
         return new ProjectileSpec(0.5, 0.05, 0.99, 0.8, -20.0F, 120);
      }
      if (item == Items.EXPERIENCE_BOTTLE) {
         return new ProjectileSpec(0.7, 0.07, 0.99, 0.8, -20.0F, 120);
      }
      if (item == Items.WIND_CHARGE) {
         return new ProjectileSpec(1.5, 0.0, 1.0, 1.0, 0.0F, 80);
      }
      if (item == Items.BOW) {
         float power;
         if (player.isUsingItem() && player.getUseItem() == stack) {
            int used = stack.getUseDuration(player) - player.getUseItemRemainingTicks();
            power = BowItem.getPowerForTime(used);
         } else {
            power = 1.0F;
         }
         if (power < 0.1F) {
            return null;
         }
         return new ProjectileSpec(power * 3.0, 0.05, 0.99, 0.6, 0.0F, 180);
      }
      if (item == Items.CROSSBOW) {
         if (!CrossbowItem.isCharged(stack)) {
            return null;
         }
         return new ProjectileSpec(3.15, 0.05, 0.99, 0.6, 0.0F, 180);
      }
      if (item == Items.TRIDENT) {
         return new ProjectileSpec(2.5, 0.05, 0.99, 0.99, 0.0F, 160);
      }
      return null;
   }

   public void submitWorld(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos) {
      LocalPlayer player = mc.player;
      Level level = mc.level;
      if (player == null || level == null) {
         return;
      }

      InteractionHand hand = InteractionHand.MAIN_HAND;
      ItemStack stack = player.getMainHandItem();
      ProjectileSpec spec = this.resolveSpec(player, stack);
      if (spec == null && this.showOffhand.isValue()) {
         hand = InteractionHand.OFF_HAND;
         stack = player.getOffhandItem();
         spec = this.resolveSpec(player, stack);
      }
      if (spec == null) {
         this.lastLandingPos = null;
         return;
      }

      float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
      float yaw = Mth.lerp(partial, player.yRotO, player.getYRot());
      float pitch = Mth.lerp(partial, player.xRotO, player.getXRot());
      double yawRad = Math.toRadians(yaw);
      double pitchRad = Math.toRadians(pitch);
      double shootPitchRad = Math.toRadians(pitch + spec.pitchOffset());

      double handSign = player.getMainArm() == HumanoidArm.RIGHT ? 1.0 : -1.0;
      if (hand == InteractionHand.OFF_HAND) {
         handSign = -handSign;
      }

      double eyeX = Mth.lerp(partial, player.xo, player.getX()) - Math.cos(yawRad) * 0.16 * handSign;
      double eyeY = Mth.lerp(partial, player.yo, player.getY()) + player.getEyeHeight() - 0.10;
      double eyeZ = Mth.lerp(partial, player.zo, player.getZ()) - Math.sin(yawRad) * 0.16 * handSign;

      double cosP = Math.cos(shootPitchRad);
      double vx = -Math.sin(yawRad) * cosP * spec.speed();
      double vy = -Math.sin(shootPitchRad) * spec.speed();
      double vz = Math.cos(yawRad) * cosP * spec.speed();

      Vec3 pos = new Vec3(eyeX, eyeY, eyeZ);
      Vec3 vel = new Vec3(vx, vy, vz);
      // Use unused pitchRad only as safeguard? Keep clean:
      if (Double.isNaN(pitchRad)) {
         return;
      }

      List<Vec3> points = new ArrayList<>(spec.maxTicks() + 1);
      points.add(pos.subtract(camPos));

      boolean hasHit = false;
      boolean hitEntity = false;
      Direction hitFace = Direction.UP;
      Vec3 hitWorldPos = pos;
      int hitTick = 0;

      for (int i = 0; i < spec.maxTicks(); i++) {
         Vec3 next = pos.add(vel);
         BlockHitResult blockHit = level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
         Vec3 segmentEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : next;

         AABB searchBox = new AABB(pos, segmentEnd).inflate(0.35);
         EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
            level,
            player,
            pos,
            segmentEnd,
            searchBox,
            e -> !e.isSpectator() && e.isPickable() && e != player,
            0.3F
         );

         if (entityHit != null) {
            hitWorldPos = entityHit.getLocation();
            points.add(hitWorldPos.subtract(camPos));
            hasHit = true;
            hitEntity = true;
            hitFace = Direction.UP;
            hitTick = i + 1;
            break;
         }

         if (blockHit.getType() != HitResult.Type.MISS) {
            hitWorldPos = blockHit.getLocation();
            points.add(hitWorldPos.subtract(camPos));
            hasHit = true;
            hitEntity = false;
            hitFace = blockHit.getDirection();
            hitTick = i + 1;
            break;
         }

         pos = next;
         points.add(pos.subtract(camPos));

         boolean inWater = level.getFluidState(BlockPos.containing(pos)).is(FluidTags.WATER);
         double d = inWater ? spec.waterDrag() : spec.drag();
         vel = vel.scale(d).add(0.0, -spec.gravity(), 0.0);
      }

      if (points.size() < 2) {
         return;
      }

      boolean isWindCharge = stack.getItem() == Items.WIND_CHARGE;
      int baseRgb = (hitEntity
         ? this.hitEntityColor.getColor()
         : (this.colorMode.isSelected("Custom") ? this.color.getColor() : ColorUtil.getClientColor())) & 0xFFFFFF;
      float width = this.lineWidth.getValue();

      if (hasHit) {
         this.lastLandingPos = hitWorldPos;
         this.lastDistance = (float)player.position().distanceTo(hitWorldPos);
         this.lastFlightSeconds = hitTick / 20.0F;
         this.lastHitEntity = hitEntity;
         this.lastIsWindCharge = isWindCharge;
         this.lastRgb = baseRgb;
         this.lastFrameMs = System.currentTimeMillis();
      } else {
         this.lastLandingPos = null;
      }

      collector.submitCustomGeometry(poseStack, LINES_TYPE, (pose, vc) -> {
         Matrix4f mat = pose.pose();
         int segCount = points.size() - 1;
         for (int i = 0; i < segCount; i++) {
            Vec3 a = points.get(i);
            Vec3 b = points.get(i + 1);
            float fadeIn = Math.min(1.0F, (i + 1) / 3.0F);
            int alpha = Math.round(fadeIn * 235.0F) & 0xFF;
            int argb = (alpha << 24) | baseRgb;

            float nx = (float)(b.x - a.x);
            float ny = (float)(b.y - a.y);
            float nz = (float)(b.z - a.z);
            float len = Mth.sqrt(nx * nx + ny * ny + nz * nz);
            if (len > 1.0E-5F) {
               nx /= len;
               ny /= len;
               nz /= len;
            } else {
               nx = 0.0F;
               ny = 1.0F;
               nz = 0.0F;
            }

            vc.addVertex(mat, (float)a.x, (float)a.y, (float)a.z).setColor(argb).setNormal(pose, nx, ny, nz).setLineWidth(width);
            vc.addVertex(mat, (float)b.x, (float)b.y, (float)b.z).setColor(argb).setNormal(pose, nx, ny, nz).setLineWidth(width);
         }
      });

      if (hasHit && this.showLandingRing.isValue()) {
         final Vec3 ringCenter = hitWorldPos.subtract(camPos);
         final Direction face = hitFace;
         final boolean onEntity = hitEntity;
         final boolean windBlast = isWindCharge;
         collector.submitCustomGeometry(poseStack, QUADS_TYPE, (pose, vc) -> {
            drawLandingRing(pose.pose(), vc, ringCenter, face, onEntity, windBlast, baseRgb);
         });
      }
   }

   @EventHandler
   public void onDraw(DrawEvent event) {
      if (!this.isEnabled() || !this.showLandingInfo.isValue() || mc.player == null) {
         return;
      }
      Vec3 landing = this.lastLandingPos;
      if (landing == null || System.currentTimeMillis() - this.lastFrameMs > 120L) {
         return;
      }
      Vec3 screen = ProjectionUtil.worldSpaceToScreenSpace(landing.add(0.0, 0.45, 0.0));
      if (screen.z <= 0.0 || screen.z >= 1.0) {
         return;
      }
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      if (screen.x < -20.0 || screen.x > sw + 20.0 || screen.y < -20.0 || screen.y > sh + 20.0) {
         return;
      }

      String main = String.format(Locale.US, "%.1fм · %.2fс", this.lastDistance, this.lastFlightSeconds);
      String suffix = this.lastHitEntity ? " · ЦЕЛЬ" : (this.lastIsWindCharge ? " · ВЗРЫВ" : "");
      FontRenderer font = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
      float mainW = font.getStringWidth(main);
      float sufW = suffix.isEmpty() ? 0.0F : font.getStringWidth(suffix);
      float pillW = mainW + sufW + 10.0F;
      float pillH = 15.0F;
      float px = Math.clamp((float)screen.x - pillW * 0.5F, 4.0F, sw - pillW - 4.0F);
      float py = Math.clamp((float)screen.y - pillH - 4.0F, 4.0F, sh - pillH - 4.0F);

      int accent = 0xFF000000 | this.lastRgb;
      var matrix = event.getDrawContext().pose();
      rectangle.render(
         ShapeProperties.create(matrix, px, py, pillW, pillH)
            .round(4.5F)
            .thickness(0.7F)
            .outlineColor(ColorUtil.multAlpha(accent, 0.65F))
            .color(0xD80D0F16)
            .build()
      );
      font.drawLeftInRow(matrix, main, px + 5.0F, py, pillH, 0xFFF5F7FB);
      if (!suffix.isEmpty()) {
         font.drawLeftInRow(matrix, suffix, px + 5.0F + mainW, py, pillH, this.lastHitEntity ? 0xFFFF6B81 : 0xFF7DD3FC);
      }
   }

   private static void drawLandingRing(Matrix4f mat, VertexConsumer vc, Vec3 center, Direction face, boolean onEntity, boolean windBlast, int rgb) {
      float nx = onEntity ? 0.0F : face.getStepX();
      float ny = onEntity ? 1.0F : face.getStepY();
      float nz = onEntity ? 0.0F : face.getStepZ();

      // Build two orthonormal tangent vectors in the ring plane
      float tx, ty, tz;
      float bx, by, bz;
      if (Math.abs(ny) > 0.5F) {
         tx = 1.0F;
         ty = 0.0F;
         tz = 0.0F;
         bx = 0.0F;
         by = 0.0F;
         bz = 1.0F;
      } else if (Math.abs(nx) > 0.5F) {
         tx = 0.0F;
         ty = 0.0F;
         tz = 1.0F;
         bx = 0.0F;
         by = 1.0F;
         bz = 0.0F;
      } else {
         tx = 1.0F;
         ty = 0.0F;
         tz = 0.0F;
         bx = 0.0F;
         by = 1.0F;
         bz = 0.0F;
      }

      float cx = (float)center.x + nx * 0.02F;
      float cy = (float)center.y + ny * 0.02F;
      float cz = (float)center.z + nz * 0.02F;

      float pulse = 0.5F + 0.5F * Mth.sin((System.currentTimeMillis() % 60000L) * 0.006F);
      float outerR = 0.38F + 0.04F * pulse;
      float innerR = 0.28F;
      int ringColor = (Math.round((0.55F + 0.35F * pulse) * 255.0F) << 24) | rgb;
      int coreColor = (Math.round((0.30F + 0.25F * pulse) * 255.0F) << 24) | rgb;
      int segs = 32;

      for (int i = 0; i < segs; i++) {
         double a0 = (Math.PI * 2.0) * i / segs;
         double a1 = (Math.PI * 2.0) * (i + 1) / segs;
         float c0 = Mth.cos(a0);
         float s0 = Mth.sin(a0);
         float c1 = Mth.cos(a1);
         float s1 = Mth.sin(a1);

         addQuadRingSeg(mat, vc, cx, cy, cz, tx, ty, tz, bx, by, bz, c0, s0, c1, s1, innerR, outerR, ringColor);
         addQuadRingSeg(mat, vc, cx, cy, cz, tx, ty, tz, bx, by, bz, c0, s0, c1, s1, 0.02F, 0.14F, coreColor);
         if (windBlast) {
            int blastCol = (Math.round((0.36F + 0.18F * pulse) * 255.0F) << 24) | 0xBAE6FD;
            addQuadRingSeg(mat, vc, cx, cy, cz, tx, ty, tz, bx, by, bz, c0, s0, c1, s1, 1.12F, 1.22F, blastCol);
         }
      }
   }

   private static void addQuadRingSeg(
      Matrix4f mat,
      VertexConsumer vc,
      float cx,
      float cy,
      float cz,
      float tx,
      float ty,
      float tz,
      float bx,
      float by,
      float bz,
      float c0,
      float s0,
      float c1,
      float s1,
      float rIn,
      float rOut,
      int argb
   ) {
      float ix0 = cx + (tx * c0 + bx * s0) * rIn;
      float iy0 = cy + (ty * c0 + by * s0) * rIn;
      float iz0 = cz + (tz * c0 + bz * s0) * rIn;

      float ox0 = cx + (tx * c0 + bx * s0) * rOut;
      float oy0 = cy + (ty * c0 + by * s0) * rOut;
      float oz0 = cz + (tz * c0 + bz * s0) * rOut;

      float ox1 = cx + (tx * c1 + bx * s1) * rOut;
      float oy1 = cy + (ty * c1 + by * s1) * rOut;
      float oz1 = cz + (tz * c1 + bz * s1) * rOut;

      float ix1 = cx + (tx * c1 + bx * s1) * rIn;
      float iy1 = cy + (ty * c1 + by * s1) * rIn;
      float iz1 = cz + (tz * c1 + bz * s1) * rIn;

      vc.addVertex(mat, ix0, iy0, iz0).setColor(argb);
      vc.addVertex(mat, ox0, oy0, oz0).setColor(argb);
      vc.addVertex(mat, ox1, oy1, oz1).setColor(argb);
      vc.addVertex(mat, ix1, iy1, iz1).setColor(argb);
   }
}
