package dev.nevervisuals.implement.features.modules.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BindSetting;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.features.modules.client.ServerHelperUtil.QuickUseState;

public class HolyWorldHelper extends Module {
   private final BooleanSetting itemZones = new BooleanSetting("setting.hwhelper.zones.name", "setting.hwhelper.zones.desc").setValue(true);
   private final BooleanSetting showPreviewInfo = new BooleanSetting("setting.hwhelper.previewinfo.name", "setting.hwhelper.previewinfo.desc")
      .setValue(true)
      .visible(this.itemZones::isValue);
   private final BooleanSetting onlyNamedItems = new BooleanSetting("setting.hwhelper.onlynamed.name", "setting.hwhelper.onlynamed.desc")
      .setValue(true)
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

   private final QuickUseState quickUseState = new QuickUseState();
   private final List<QuickBind> quickBinds = new ArrayList<>();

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
            this.bindExplosiveThing
         );
      this.setup(zoneGroup, bindGroup);

      // Strictly hotbar-only (slots 0..8 via ServerHelperUtil.findHotbarSlot)
      this.quickBinds.add(new QuickBind(
         this.bindTrap,
         "Трапка",
         s -> isTrap(s, this.onlyNamedBinds.isValue())
      ));
      this.quickBinds.add(new QuickBind(
         this.bindExplosiveTrap,
         "Взрывная трапка",
         s -> isExplosiveTrap(s, this.onlyNamedBinds.isValue())
      ));
      this.quickBinds.add(new QuickBind(
         this.bindStan,
         "Стан",
         s -> isStan(s, this.onlyNamedBinds.isValue())
      ));
      this.quickBinds.add(new QuickBind(
         this.bindSnowball,
         "Ком снега",
         s -> isSnowball(s, this.onlyNamedBinds.isValue())
      ));
      this.quickBinds.add(new QuickBind(
         this.bindJackLantern,
         "Светильник Джейка",
         s -> isJackLantern(s, this.onlyNamedBinds.isValue())
      ));
      this.quickBinds.add(new QuickBind(
         this.bindExplosiveThing,
         "Взрывная штучка",
         s -> isExplosiveThing(s, this.onlyNamedBinds.isValue())
      ));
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

   @EventHandler
   public void onWorldRender(WorldRenderEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.level == null || !this.itemZones.isValue()) {
         return;
      }
      ItemStack held = mc.player.getMainHandItem();
      if (held.isEmpty()) {
         held = mc.player.getOffhandItem();
      }
      if (held.isEmpty()) {
         return;
      }
      boolean namedOnly = this.onlyNamedItems.isValue();
      Vec3 center = mc.player.position();
      double floorY = Math.floor(center.y) + 0.03;
      var pose = event.getStack().last();

      if (isStan(held, namedOnly)) {
         AABB box = this.buildStanBox(center);
         ServerHelperUtil.drawFullBox(pose, box, 0xFFEF4444);
         ServerHelperUtil.drawFloorGridOutline(pose, box, floorY, 0xFFEF4444);
      } else if (isExplosiveTrap(held, namedOnly)) {
         AABB box = this.buildExplosiveTrapBox(center);
         ServerHelperUtil.drawFullBox(pose, box, 0xFFFB923C);
         ServerHelperUtil.drawFloorGridOutline(pose, box, floorY, 0xFFFB923C);
         ServerHelperUtil.drawZoneBox(pose, center, 3.0, 1.0, 4.0, 0xFFFF5A36);
      } else if (isTrap(held, namedOnly)) {
         AABB box = this.buildTrapBox(center);
         ServerHelperUtil.drawFullBox(pose, box, 0xFFA855F7);
         ServerHelperUtil.drawFloorGridOutline(pose, box, floorY, 0xFFA855F7);
      } else if (isExplosiveThing(held, namedOnly)) {
         AABB box = this.buildExplosiveThingBox(center);
         ServerHelperUtil.drawFullBox(pose, box, 0xFFFF453A);
         ServerHelperUtil.drawFloorGridOutline(pose, box, floorY, 0xFFFF453A);
      } else if (isJackLantern(held, namedOnly)) {
         AABB box = this.buildJackLanternBox(center);
         ServerHelperUtil.drawFullBox(pose, box, 0xFFFF9F1C);
         ServerHelperUtil.drawFloorGridOutline(pose, box, floorY, 0xFFFF9F1C);
      } else if (isSnowball(held, namedOnly)) {
         ServerHelperUtil.drawSnowballPreview(pose, mc.player, mc.level, this.snowRadius.getValue(), 4.0, 0xFF38BDF8);
      }
   }

   @EventHandler
   public void onDraw(DrawEvent event) {
      if (!this.isEnabled() || !this.itemZones.isValue() || !this.showPreviewInfo.isValue()
         || mc.player == null || mc.level == null || mc.screen != null) {
         return;
      }
      ItemStack held = mc.player.getMainHandItem();
      if (held.isEmpty()) {
         held = mc.player.getOffhandItem();
      }
      if (held.isEmpty()) {
         return;
      }
      boolean namedOnly = this.onlyNamedItems.isValue();
      Vec3 center = mc.player.position();
      String text = null;
      int dotCol = 0xFFFFFFFF;

      if (isStan(held, namedOnly)) {
         AABB box = this.buildStanBox(center);
         int n = countPlayersInBox(box);
         int side = Math.round(this.stanRadius.getValue() * 2.0F);
         text = "Стан · " + side + "×" + side + "×" + side + " (±" + Math.round(this.stanRadius.getValue()) + "б) · 15с" + (n > 0 ? " · В зоне: " + n : "");
         dotCol = 0xFFEF4444;
      } else if (isExplosiveTrap(held, namedOnly)) {
         AABB box = this.buildExplosiveTrapBox(center);
         int n = countPlayersInBox(box);
         text = "Взрывная трапка · " + formatBox(box) + " · Урон 3б" + (n > 0 ? " · В зоне: " + n : "");
         dotCol = 0xFFFB923C;
      } else if (isTrap(held, namedOnly)) {
         AABB box = this.buildTrapBox(center);
         int n = countPlayersInBox(box);
         text = "Трапка · " + formatBox(box) + " · Урон 3б" + (n > 0 ? " · В зоне: " + n : "");
         dotCol = 0xFFA855F7;
      } else if (isExplosiveThing(held, namedOnly)) {
         AABB box = this.buildExplosiveThingBox(center);
         int n = countPlayersInBox(box);
         int side = Math.round(this.explosiveThingRadius.getValue() * 2.0F);
         text = "Взрывная штучка · " + side + "×" + side + " (R " + Math.round(this.explosiveThingRadius.getValue()) + "б)" + (n > 0 ? " · В зоне: " + n : "");
         dotCol = 0xFFFF453A;
      } else if (isJackLantern(held, namedOnly)) {
         AABB box = this.buildJackLanternBox(center);
         int total = countPlayersInBox(box);
         int noHelm = countNoHelmetInBox(box);
         text = "Светильник Джейка · R " + Math.round(this.jackLanternRadius.getValue()) + "б · 15с"
            + (total > 0 ? " · В зоне: " + total + (noHelm > 0 ? " (без шлема: " + noHelm + ")" : "") : "");
         dotCol = 0xFFFF9F1C;
      } else if (isSnowball(held, namedOnly)) {
         var impact = ServerHelperUtil.computeSnowballImpact(mc.player, mc.level);
         if (impact != null) {
            text = "Ком снега · Дист. " + String.format(Locale.ROOT, "%.1fб", impact.distance())
               + (impact.hitPlayerName() != null ? " · Цель: " + impact.hitPlayerName() : "");
            dotCol = 0xFF38BDF8;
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
