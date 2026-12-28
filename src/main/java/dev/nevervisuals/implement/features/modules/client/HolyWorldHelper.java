package dev.nevervisuals.implement.features.modules.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BindSetting;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.features.modules.client.ServerHelperUtil.QuickUseState;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class HolyWorldHelper extends Module {
   private static final int[][] BOX_FACES = {
      {0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}
   };
   private static final int[][] BOX_EDGES = {
      {0, 1}, {1, 3}, {3, 2}, {2, 0}, {4, 5}, {5, 7}, {7, 6}, {6, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}
   };

   private final BooleanSetting itemZones = new BooleanSetting("setting.hwhelper.zones.name", "setting.hwhelper.zones.desc").setValue(true);
   private final BooleanSetting showPreviewInfo = new BooleanSetting("setting.hwhelper.previewinfo.name", "setting.hwhelper.previewinfo.desc")
      .setValue(true)
      .visible(this.itemZones::isValue);
   private final BooleanSetting onlyNamedItems = new BooleanSetting("setting.hwhelper.onlynamed.name", "setting.hwhelper.onlynamed.desc")
      .setValue(false)
      .visible(this.itemZones::isValue);
   private final ValueSetting stanRadius = new ValueSetting("setting.hwhelper.stan.name", "setting.hwhelper.stan.desc")
      .setValue(15.0F)
      .range(4.0F, 25.0F)
      .visible(this.itemZones::isValue);
   private final ValueSetting trapRadius = new ValueSetting("setting.hwhelper.trap.name", "setting.hwhelper.trap.desc")
      .setValue(2.5F)
      .range(1.5F, 5.0F)
      .visible(this.itemZones::isValue);
   private final ValueSetting explosiveTrapRadius = new ValueSetting("setting.hwhelper.exptrap.name", "setting.hwhelper.exptrap.desc")
      .setValue(3.5F)
      .range(2.0F, 6.0F)
      .visible(this.itemZones::isValue);
   private final ValueSetting explosiveThingRadius = new ValueSetting("setting.hwhelper.expthing.name", "setting.hwhelper.expthing.desc")
      .setValue(4.0F)
      .range(2.0F, 10.0F)
      .visible(this.itemZones::isValue);
   private final ValueSetting snowRadius = new ValueSetting("setting.hwhelper.snow.name", "setting.hwhelper.snow.desc")
      .setValue(3.0F)
      .range(1.0F, 10.0F)
      .visible(this.itemZones::isValue);
   private final ValueSetting jackLanternRadius = new ValueSetting("setting.hwhelper.jacklantern.name", "setting.hwhelper.jacklantern.desc")
      .setValue(15.0F)
      .range(4.0F, 25.0F)
      .visible(this.itemZones::isValue);

   private final BooleanSetting onlyNamedBinds = new BooleanSetting("setting.hwhelper.onlynamedbinds.name", "setting.hwhelper.onlynamedbinds.desc")
      .setValue(true);
   private final BindSetting bindTrap = new BindSetting("setting.hwhelper.bindtrap.name", "setting.hwhelper.bindtrap.desc");
   private final BindSetting bindExplosiveTrap = new BindSetting("setting.hwhelper.bindexplosive.name", "setting.hwhelper.bindexplosive.desc");
   private final BindSetting bindStan = new BindSetting("setting.hwhelper.bindstan.name", "setting.hwhelper.bindstan.desc");
   private final BindSetting bindSnowball = new BindSetting("setting.hwhelper.bindsnowball.name", "setting.hwhelper.bindsnowball.desc");
   private final BindSetting bindJackLantern = new BindSetting("setting.hwhelper.bindjacklantern.name", "setting.hwhelper.bindjacklantern.desc");
   private final BindSetting bindExplosiveThing = new BindSetting("setting.hwhelper.bindexpthing.name", "setting.hwhelper.bindexpthing.desc");
   private final BindSetting bindSmoke = new BindSetting("setting.hwhelper.bindsmoke.name", "setting.hwhelper.bindsmoke.desc");
   private final BindSetting bindHum = new BindSetting("setting.hwhelper.bindhum.name", "setting.hwhelper.bindhum.desc");

   private final QuickUseState quickUseState = new QuickUseState();
   private final List<QuickBind> quickBinds = new ArrayList<>();

   private enum SpecialKind {
      STAN,
      EXPLOSIVE_TRAP,
      TRAP,
      EXPLOSIVE_THING,
      JACK_LANTERN,
      SNOWBALL,
      SMOKE,
      HUM
   }

   public static HolyWorldHelper getInstance() {
      return Instance.get(HolyWorldHelper.class);
   }

   public HolyWorldHelper() {
      super("module.holyworldhelper.name", ModuleCategory.CLIENT);
      this.icon(dev.nevervisuals.implement.menu.styled.UiIcons.SERVER_HOLYWORLD);
      GroupSetting zoneGroup = new GroupSetting("group.hwhelper.zones.name", "group.hwhelper.zones.desc", false)
         .settings(
            this.itemZones,
            this.showPreviewInfo,
            this.onlyNamedItems,
            this.stanRadius,
            this.trapRadius,
            this.explosiveTrapRadius,
            this.explosiveThingRadius,
            this.snowRadius,
            this.jackLanternRadius
         );
      GroupSetting bindGroup = new GroupSetting("group.hwhelper.binds.name", "group.hwhelper.binds.desc", false)
         .settings(
            this.onlyNamedBinds,
            this.bindTrap,
            this.bindExplosiveTrap,
            this.bindStan,
            this.bindSnowball,
            this.bindJackLantern,
            this.bindExplosiveThing,
            this.bindSmoke,
            this.bindHum
         );
      this.setup(zoneGroup, bindGroup);

      // Strictly hotbar-only (slots 0..8 via ServerHelperUtil.findHotbarSlot)
      this.quickBinds.add(new QuickBind(this.bindTrap, "Трапка", s -> isTrap(s, this.onlyNamedBinds.isValue())));
      this.quickBinds.add(new QuickBind(this.bindExplosiveTrap, "Взрывная трапка", s -> isExplosiveTrap(s, this.onlyNamedBinds.isValue())));
      this.quickBinds.add(new QuickBind(this.bindStan, "Стан", s -> isStan(s, this.onlyNamedBinds.isValue())));
      this.quickBinds.add(new QuickBind(this.bindSnowball, "Ком снега", s -> isSnowball(s, this.onlyNamedBinds.isValue())));
      this.quickBinds.add(new QuickBind(this.bindJackLantern, "Светильник Джейка", s -> isJackLantern(s, this.onlyNamedBinds.isValue())));
      this.quickBinds.add(new QuickBind(this.bindExplosiveThing, "Взрывная штучка", s -> isExplosiveThing(s, this.onlyNamedBinds.isValue())));
      this.quickBinds.add(new QuickBind(this.bindSmoke, "Дымовая шашка", HolyWorldHelper::isSmoke));
      this.quickBinds.add(new QuickBind(this.bindHum, "Прощальный гул", HolyWorldHelper::isHum));
   }

   private static boolean isExplosiveTrap(ItemStack s, boolean onlyNamed) {
      if (ServerHelperUtil.nameContains(s, "взрывн") && ServerHelperUtil.nameContains(s, "трапк")) {
         return true;
      }
      return !onlyNamed && s.is(Items.PRISMARINE_SHARD);
   }

   private static boolean isExplosiveThing(ItemStack s, boolean onlyNamed) {
      if (ServerHelperUtil.nameContains(s, "штуч")) {
         return true;
      }
      if (ServerHelperUtil.nameContains(s, "взрывн") && !ServerHelperUtil.nameContains(s, "трапк")) {
         return true;
      }
      return !onlyNamed && (s.is(Items.FIRE_CHARGE) || s.is(Items.FIREWORK_STAR));
   }

   private static boolean isTrap(ItemStack s, boolean onlyNamed) {
      if (ServerHelperUtil.nameContains(s, "трапк") && !ServerHelperUtil.nameContains(s, "взрывн")) {
         return true;
      }
      if (onlyNamed && ServerHelperUtil.matchesItem(s, Items.POPPED_CHORUS_FRUIT, true)
         && !ServerHelperUtil.nameContains(s, "взрывн", "штуч")) {
         return true;
      }
      return !onlyNamed && (s.is(Items.POPPED_CHORUS_FRUIT) || s.is(Items.NETHERITE_SCRAP));
   }

   private static boolean isStan(ItemStack s, boolean onlyNamed) {
      return ServerHelperUtil.nameContains(s, "стан") || ServerHelperUtil.matchesItem(s, Items.NETHER_STAR, onlyNamed);
   }

   private static boolean isSnowball(ItemStack s, boolean onlyNamed) {
      return ServerHelperUtil.nameContains(s, "ком снега", "снеж") || ServerHelperUtil.matchesItem(s, Items.SNOWBALL, onlyNamed);
   }

   private static boolean isJackLantern(ItemStack s, boolean onlyNamed) {
      if (ServerHelperUtil.nameContains(s, "светильник", "джейк", "джек")) {
         return true;
      }
      if (ServerHelperUtil.matchesItem(s, Items.JACK_O_LANTERN, onlyNamed)) {
         return true;
      }
      return !onlyNamed && s.is(Items.CARVED_PUMPKIN);
   }

   private static boolean isSmoke(ItemStack s) {
      return ServerHelperUtil.nameContains(s, "дымов", "шашк");
   }

   private static boolean isHum(ItemStack s) {
      return ServerHelperUtil.nameContains(s, "прощальн", "гул");
   }

   private static SpecialKind classify(ItemStack s, boolean namedOnly) {
      if (s == null || s.isEmpty()) {
         return null;
      }
      if (isStan(s, namedOnly)) return SpecialKind.STAN;
      if (isExplosiveTrap(s, namedOnly)) return SpecialKind.EXPLOSIVE_TRAP;
      if (isTrap(s, namedOnly)) return SpecialKind.TRAP;
      if (isExplosiveThing(s, namedOnly)) return SpecialKind.EXPLOSIVE_THING;
      if (isJackLantern(s, namedOnly)) return SpecialKind.JACK_LANTERN;
      if (isSnowball(s, namedOnly)) return SpecialKind.SNOWBALL;
      if (isSmoke(s)) return SpecialKind.SMOKE;
      if (isHum(s)) return SpecialKind.HUM;
      return null;
   }

   private SpecialKind resolveHeldSpecialItem(boolean namedOnly) {
      if (mc.player == null) {
         return null;
      }
      SpecialKind main = classify(mc.player.getMainHandItem(), namedOnly);
      if (main != null) {
         return main;
      }
      return classify(mc.player.getOffhandItem(), namedOnly);
   }

   private AABB buildTrapBox(Vec3 center) {
      int cx = (int)Math.floor(center.x);
      int cy = (int)Math.floor(center.y);
      int cz = (int)Math.floor(center.z);
      int rx = Math.max(1, Math.round(this.trapRadius.getValue() - 0.5F));
      return new AABB(cx - rx, cy - 1, cz - rx, cx + rx + 1, cy + 4, cz + rx + 1);
   }

   private AABB buildExplosiveTrapBox(Vec3 center) {
      int cx = (int)Math.floor(center.x);
      int cy = (int)Math.floor(center.y);
      int cz = (int)Math.floor(center.z);
      int rx = Math.max(2, Math.round(this.explosiveTrapRadius.getValue() - 0.5F));
      return new AABB(cx - rx, cy - 1, cz - rx, cx + rx + 1, cy + 5, cz + rx + 1);
   }

   private AABB buildStanBox(Vec3 center) {
      double r = this.stanRadius.getValue();
      return new AABB(center.x - r, center.y - r, center.z - r, center.x + r, center.y + r, center.z + r);
   }

   private AABB buildExplosiveThingBox(Vec3 center) {
      double r = this.explosiveThingRadius.getValue();
      return new AABB(center.x - r, center.y - 1.5, center.z - r, center.x + r, center.y + Math.min(r, 5.0), center.z + r);
   }

   private AABB buildJackLanternBox(Vec3 center) {
      double r = this.jackLanternRadius.getValue();
      return new AABB(center.x - r, center.y - 2.0, center.z - r, center.x + r, center.y + Math.min(r, 10.0), center.z + r);
   }

   @EventHandler
   public void onKey(KeyEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.level == null) {
         return;
      }
      for (QuickBind qb : this.quickBinds) {
         int key = qb.bind.getKey();
         if (key != -1 && event.isKeyDown(key)) {
            ServerHelperUtil.triggerQuickUse(mc.player, qb.matcher, qb.name, this.quickUseState);
            break;
         }
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.player == null) {
         return;
      }
      ServerHelperUtil.tickQuickRestore(mc.player, this.quickUseState);
   }

   /**
    * Reliable MC 1.21.11 / MobileGlues world preview renderer via SubmitNodeCollector.
    */
   public void submitWorld(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos) {
      if (!this.isEnabled() || mc.player == null || mc.level == null || !this.itemZones.isValue()) {
         return;
      }
      SpecialKind kind = this.resolveHeldSpecialItem(this.onlyNamedItems.isValue());
      if (kind == null) {
         return;
      }

      Vec3 center = mc.player.position();
      double floorY = Math.floor(center.y) + 0.04;

      poseStack.pushPose();
      poseStack.setIdentity();
      try {
         switch (kind) {
            case STAN -> {
               AABB box = this.buildStanBox(center);
               submitBoxAndRing(poseStack, collector, camPos, box, floorY, 0xFFEF4444, 0.08F, 0.72F, 0.0);
            }
            case EXPLOSIVE_TRAP -> {
               AABB box = this.buildExplosiveTrapBox(center);
               submitBoxAndRing(poseStack, collector, camPos, box, floorY, 0xFFFB923C, 0.14F, 0.85F, 3.0);
            }
            case TRAP -> {
               AABB box = this.buildTrapBox(center);
               submitBoxAndRing(poseStack, collector, camPos, box, floorY, 0xFFA855F7, 0.14F, 0.85F, 3.0);
            }
            case EXPLOSIVE_THING -> {
               AABB box = this.buildExplosiveThingBox(center);
               submitBoxAndRing(poseStack, collector, camPos, box, floorY, 0xFFFF453A, 0.12F, 0.82F, this.explosiveThingRadius.getValue());
            }
            case JACK_LANTERN -> {
               AABB box = this.buildJackLanternBox(center);
               submitBoxAndRing(poseStack, collector, camPos, box, floorY, 0xFFFF9F1C, 0.09F, 0.78F, this.jackLanternRadius.getValue());
            }
            case SMOKE -> {
               AABB box = new AABB(center.x - 4.0, center.y - 1.0, center.z - 4.0, center.x + 4.0, center.y + 4.0, center.z + 4.0);
               submitBoxAndRing(poseStack, collector, camPos, box, floorY, 0xFF94A3B8, 0.12F, 0.75F, 4.0);
            }
            case HUM -> {
               AABB box = new AABB(center.x - 8.0, center.y - 2.0, center.z - 8.0, center.x + 8.0, center.y + 5.0, center.z + 8.0);
               submitBoxAndRing(poseStack, collector, camPos, box, floorY, 0xFF60A5FA, 0.10F, 0.75F, 8.0);
            }
            case SNOWBALL -> this.submitSnowballPreview(poseStack, collector, camPos, 0xFF38BDF8);
         }
      } finally {
         poseStack.popPose();
      }
   }

   private void submitBoxAndRing(
      PoseStack poseStack,
      SubmitNodeCollector collector,
      Vec3 camPos,
      AABB box,
      double floorY,
      int color,
      float fillAlpha,
      float lineAlpha,
      double ringRadius
   ) {
      float r = ColorUtil.redf(color);
      float g = ColorUtil.greenf(color);
      float b = ColorUtil.bluef(color);
      double cx = box.getCenter().x;
      double cz = box.getCenter().z;

      collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, vc) -> {
         Matrix4f mat = pose.pose();
         float x0 = (float)(box.minX - camPos.x);
         float y0 = (float)(box.minY - camPos.y);
         float z0 = (float)(box.minZ - camPos.z);
         float x1 = (float)(box.maxX - camPos.x);
         float y1 = (float)(box.maxY - camPos.y);
         float z1 = (float)(box.maxZ - camPos.z);
         float[] xs = {x0, x1};
         float[] ys = {y0, y1};
         float[] zs = {z0, z1};
         for (int[] face : BOX_FACES) {
            for (int idx : face) {
               vc.addVertex(mat, xs[idx >> 2], ys[(idx >> 1) & 1], zs[idx & 1]).setColor(r, g, b, fillAlpha);
            }
         }
      });

      collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, vc) -> {
         Matrix4f mat = pose.pose();
         float x0 = (float)(box.minX - camPos.x);
         float y0 = (float)(box.minY - camPos.y);
         float z0 = (float)(box.minZ - camPos.z);
         float x1 = (float)(box.maxX - camPos.x);
         float y1 = (float)(box.maxY - camPos.y);
         float z1 = (float)(box.maxZ - camPos.z);
         float[] xs = {x0, x1};
         float[] ys = {y0, y1};
         float[] zs = {z0, z1};
         for (int[] edge : BOX_EDGES) {
            int a = edge[0];
            int c = edge[1];
            emitLine(vc, pose, mat,
               xs[a >> 2], ys[(a >> 1) & 1], zs[a & 1],
               xs[c >> 2], ys[(c >> 1) & 1], zs[c & 1],
               r, g, b, lineAlpha, 1.8F);
         }
         // Floor outline
         float fy = (float)(floorY - camPos.y);
         emitLine(vc, pose, mat, x0, fy, z0, x1, fy, z0, r, g, b, 0.95F, 2.4F);
         emitLine(vc, pose, mat, x1, fy, z0, x1, fy, z1, r, g, b, 0.95F, 2.4F);
         emitLine(vc, pose, mat, x1, fy, z1, x0, fy, z1, r, g, b, 0.95F, 2.4F);
         emitLine(vc, pose, mat, x0, fy, z1, x0, fy, z0, r, g, b, 0.95F, 2.4F);

         if (ringRadius > 0.5) {
            int segs = 36;
            float cr = Math.min(1.0F, r + 0.2F);
            float cg = Math.min(1.0F, g + 0.1F);
            float cb = Math.min(1.0F, b + 0.1F);
            for (int i = 0; i < segs; i++) {
               double a0 = (Math.PI * 2.0 * i) / segs;
               double a1 = (Math.PI * 2.0 * (i + 1)) / segs;
               emitLine(vc, pose, mat,
                  (float)(cx + Math.cos(a0) * ringRadius - camPos.x), fy + 0.02F, (float)(cz + Math.sin(a0) * ringRadius - camPos.z),
                  (float)(cx + Math.cos(a1) * ringRadius - camPos.x), fy + 0.02F, (float)(cz + Math.sin(a1) * ringRadius - camPos.z),
                  cr, cg, cb, 0.85F, 2.0F);
            }
         }
      });
   }

   private void submitSnowballPreview(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos, int color) {
      float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
      Vec3 pos = mc.player.getEyePosition(partial).add(0.0, -0.1, 0.0);
      Vec3 vel = mc.player.getViewVector(partial).normalize().scale(1.5);
      List<Vec3> path = new ArrayList<>(48);
      path.add(pos);
      Vec3 landing = pos;

      for (int i = 0; i < 80; i++) {
         Vec3 next = pos.add(vel);
         HitResult hit = mc.level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
         Vec3 segEnd = hit.getType() != HitResult.Type.MISS ? hit.getLocation() : next;
         path.add(segEnd);
         landing = segEnd;
         if (hit.getType() != HitResult.Type.MISS) {
            break;
         }
         pos = next;
         vel = vel.scale(0.99).add(0.0, -0.03, 0.0);
         if (pos.y < mc.level.getMinY() - 16) {
            break;
         }
      }

      float r = ColorUtil.redf(color);
      float g = ColorUtil.greenf(color);
      float b = ColorUtil.bluef(color);
      collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, vc) -> {
         Matrix4f mat = pose.pose();
         for (int i = 0; i + 1 < path.size(); i++) {
            Vec3 a = path.get(i);
            Vec3 c = path.get(i + 1);
            emitLine(vc, pose, mat,
               (float)(a.x - camPos.x), (float)(a.y - camPos.y), (float)(a.z - camPos.z),
               (float)(c.x - camPos.x), (float)(c.y - camPos.y), (float)(c.z - camPos.z),
               r, g, b, 0.90F, 2.0F);
         }
      });

      double rad = this.snowRadius.getValue();
      AABB impact = new AABB(landing.x - rad, landing.y - 1.0, landing.z - rad, landing.x + rad, landing.y + 3.0, landing.z + rad);
      this.submitBoxAndRing(poseStack, collector, camPos, impact, landing.y + 0.05, color, 0.12F, 0.85F, rad);
   }

   private static void emitLine(
      VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
      float ax, float ay, float az, float bx, float by, float bz,
      float r, float g, float b, float a, float width
   ) {
      float nx = bx - ax;
      float ny = by - ay;
      float nz = bz - az;
      vc.addVertex(mat, ax, ay, az).setColor(r, g, b, a).setNormal(pose, nx, ny, nz).setLineWidth(width);
      vc.addVertex(mat, bx, by, bz).setColor(r, g, b, a).setNormal(pose, nx, ny, nz).setLineWidth(width);
   }

   @EventHandler
   public void onDraw(DrawEvent event) {
      if (!this.isEnabled() || !this.itemZones.isValue() || !this.showPreviewInfo.isValue()
         || mc.player == null || mc.level == null || mc.screen != null) {
         return;
      }
      SpecialKind kind = this.resolveHeldSpecialItem(this.onlyNamedItems.isValue());
      if (kind == null) {
         return;
      }
      Vec3 center = mc.player.position();
      String text = null;
      int dotCol = 0xFFFFFFFF;

      switch (kind) {
         case STAN -> {
            AABB box = this.buildStanBox(center);
            int n = countPlayersInBox(box);
            int side = Math.round(this.stanRadius.getValue() * 2.0F);
            text = "Стан · " + side + "×" + side + "×" + side + " (±" + Math.round(this.stanRadius.getValue()) + "б) · 15с" + (n > 0 ? " · В зоне: " + n : "");
            dotCol = 0xFFEF4444;
         }
         case EXPLOSIVE_TRAP -> {
            AABB box = this.buildExplosiveTrapBox(center);
            int n = countPlayersInBox(box);
            text = "Взрывная трапка · " + formatBox(box) + " · Урон 3б" + (n > 0 ? " · В зоне: " + n : "");
            dotCol = 0xFFFB923C;
         }
         case TRAP -> {
            AABB box = this.buildTrapBox(center);
            int n = countPlayersInBox(box);
            text = "Трапка · " + formatBox(box) + " · Урон 3б" + (n > 0 ? " · В зоне: " + n : "");
            dotCol = 0xFFA855F7;
         }
         case EXPLOSIVE_THING -> {
            AABB box = this.buildExplosiveThingBox(center);
            int n = countPlayersInBox(box);
            int side = Math.round(this.explosiveThingRadius.getValue() * 2.0F);
            text = "Взрывная штучка · " + side + "×" + side + " (R " + Math.round(this.explosiveThingRadius.getValue()) + "б)" + (n > 0 ? " · В зоне: " + n : "");
            dotCol = 0xFFFF453A;
         }
         case JACK_LANTERN -> {
            AABB box = this.buildJackLanternBox(center);
            int total = countPlayersInBox(box);
            int noHelm = countNoHelmetInBox(box);
            text = "Светильник Джейка · R " + Math.round(this.jackLanternRadius.getValue()) + "б · 15с"
               + (total > 0 ? " · В зоне: " + total + (noHelm > 0 ? " (без шлема: " + noHelm + ")" : "") : "");
            dotCol = 0xFFFF9F1C;
         }
         case SMOKE -> {
            text = "Дымовая шашка · 8×8 (R 4б)";
            dotCol = 0xFF94A3B8;
         }
         case HUM -> {
            text = "Прощальный гул · 16×16 (R 8б)";
            dotCol = 0xFF60A5FA;
         }
         case SNOWBALL -> {
            var impact = ServerHelperUtil.computeSnowballImpact(mc.player, mc.level);
            if (impact != null) {
               text = "Ком снега · Дист. " + String.format(Locale.ROOT, "%.1fб", impact.distance())
                  + (impact.hitPlayerName() != null ? " · Цель: " + impact.hitPlayerName() : "");
               dotCol = 0xFF38BDF8;
            }
         }
      }

      if (text == null) {
         return;
      }
      GuiGraphics ctx = event.getDrawContext();
      var matrix = ctx.pose();
      FontRenderer font = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      float w = font.getStringWidth(text) + 22.0F;
      float h = 16.0F;
      float x = (mc.getWindow().getGuiScaledWidth() - w) * 0.5F;
      float y = mc.getWindow().getGuiScaledHeight() * 0.5F + 22.0F;
      HudStyleRenderer.drawPanel(matrix, x, y, w, h, 5.5F);
      rectangle.render(ShapeProperties.create(matrix, x + 6.5F, y + (h - 5.0F) * 0.5F, 5.0F, 5.0F).round(2.5F).color(dotCol).build());
      font.drawLeftInRow(matrix, text, x + 15.0F, y, h, HudStyleRenderer.getTextColor());
   }

   private static String formatBox(AABB box) {
      int dx = Math.max(1, (int)Math.round(box.getXsize()));
      int dy = Math.max(1, (int)Math.round(box.getYsize()));
      int dz = Math.max(1, (int)Math.round(box.getZsize()));
      return dx + "×" + dy + "×" + dz;
   }

   private static int countPlayersInBox(AABB box) {
      if (mc.level == null || mc.player == null) {
         return 0;
      }
      int count = 0;
      for (Player p : mc.level.players()) {
         if (p != mc.player && p.isAlive() && box.contains(p.position())) {
            count++;
         }
      }
      return count;
   }

   private static int countNoHelmetInBox(AABB box) {
      if (mc.level == null || mc.player == null) {
         return 0;
      }
      int count = 0;
      for (Player p : mc.level.players()) {
         if (p != mc.player && p.isAlive() && box.contains(p.position()) && p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
            count++;
         }
      }
      return count;
   }

   private record QuickBind(BindSetting bind, String name, Predicate<ItemStack> matcher) {
   }
}
