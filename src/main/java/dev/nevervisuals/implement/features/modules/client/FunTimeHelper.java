package dev.nevervisuals.implement.features.modules.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BindSetting;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.features.modules.client.ServerHelperUtil.QuickUseState;

public class FunTimeHelper extends Module {
   private final BooleanSetting itemZones = new BooleanSetting("setting.fthelper.zones.name", "setting.fthelper.zones.desc").setValue(true);
   private final BooleanSetting onlyNamedItems = new BooleanSetting("setting.fthelper.onlynamed.name", "setting.fthelper.onlynamed.desc")
      .setValue(true)
      .visible(this.itemZones::isValue);
   private final ValueSetting trapSize = new ValueSetting("setting.fthelper.trapsize.name", "setting.fthelper.trapsize.desc")
      .setValue(2.5F)
      .range(1.5F, 5.0F)
      .visible(this.itemZones::isValue);
   private final ValueSetting disorientRadius = new ValueSetting("setting.fthelper.disorient.name", "setting.fthelper.disorient.desc")
      .setValue(10.0F)
      .range(2.0F, 20.0F)
      .visible(this.itemZones::isValue);
   private final ValueSetting dustRadius = new ValueSetting("setting.fthelper.dust.name", "setting.fthelper.dust.desc")
      .setValue(10.0F)
      .range(2.0F, 20.0F)
      .visible(this.itemZones::isValue);
   private final ValueSetting tornadoRadius = new ValueSetting("setting.fthelper.tornado.name", "setting.fthelper.tornado.desc")
      .setValue(10.0F)
      .range(2.0F, 20.0F)
      .visible(this.itemZones::isValue);
   private final ValueSetting auraRadius = new ValueSetting("setting.fthelper.aura.name", "setting.fthelper.aura.desc")
      .setValue(10.0F)
      .range(2.0F, 20.0F)
      .visible(this.itemZones::isValue);
   private final ValueSetting snowRadius = new ValueSetting("setting.fthelper.snow.name", "setting.fthelper.snow.desc")
      .setValue(7.0F)
      .range(2.0F, 20.0F)
      .visible(this.itemZones::isValue);

   private final BindSetting bindTrap = new BindSetting("setting.fthelper.bindtrap.name", "setting.fthelper.bindtrap.desc");
   private final BindSetting bindPlast = new BindSetting("setting.fthelper.bindplast.name", "setting.fthelper.bindplast.desc");
   private final BindSetting bindDisorient = new BindSetting("setting.fthelper.binddisorient.name", "setting.fthelper.binddisorient.desc");
   private final BindSetting bindDust = new BindSetting("setting.fthelper.binddust.name", "setting.fthelper.binddust.desc");
   private final BindSetting bindTornado = new BindSetting("setting.fthelper.bindtornado.name", "setting.fthelper.bindtornado.desc");
   private final BindSetting bindAura = new BindSetting("setting.fthelper.bindaura.name", "setting.fthelper.bindaura.desc");
   private final BindSetting bindSnowball = new BindSetting("setting.fthelper.bindsnowball.name", "setting.fthelper.bindsnowball.desc");
   private final BindSetting bindWindCharge = new BindSetting("setting.fthelper.bindwind.name", "setting.fthelper.bindwind.desc");

   private final QuickUseState quickUseState = new QuickUseState();
   private final List<QuickBind> quickBinds = new ArrayList<>();

   public static FunTimeHelper getInstance() {
      return Instance.get(FunTimeHelper.class);
   }

   public FunTimeHelper() {
      super("module.funtimehelper.name", ModuleCategory.CLIENT);
      this.icon(dev.nevervisuals.implement.menu.styled.UiIcons.SERVER_FUNTIME);
      GroupSetting zoneGroup = new GroupSetting("group.fthelper.zones.name", "group.fthelper.zones.desc", false)
         .settings(this.itemZones, this.onlyNamedItems, this.trapSize, this.disorientRadius, this.dustRadius, this.tornadoRadius, this.auraRadius, this.snowRadius);
      GroupSetting bindGroup = new GroupSetting("group.fthelper.binds.name", "group.fthelper.binds.desc", false)
         .settings(this.bindTrap, this.bindPlast, this.bindDisorient, this.bindDust, this.bindTornado, this.bindAura, this.bindSnowball, this.bindWindCharge);
      this.setup(zoneGroup, bindGroup);

      this.quickBinds.add(new QuickBind(this.bindTrap, "Трапка", s -> s.is(Items.NETHERITE_SCRAP)));
      this.quickBinds.add(new QuickBind(this.bindPlast, "Пласт", s -> s.is(Items.DRIED_KELP)));
      this.quickBinds.add(new QuickBind(this.bindDisorient, "Дезориентация", s -> s.is(Items.ENDER_EYE)));
      this.quickBinds.add(new QuickBind(this.bindDust, "Явная пыль", s -> s.is(Items.SUGAR)));
      this.quickBinds.add(new QuickBind(this.bindTornado, "Огненный смерч", s -> s.is(Items.FIRE_CHARGE)));
      this.quickBinds.add(new QuickBind(this.bindAura, "Божья аура", s -> s.is(Items.PHANTOM_MEMBRANE)));
      this.quickBinds.add(new QuickBind(this.bindSnowball, "Снежок заморозка", s -> s.is(Items.SNOWBALL)));
      this.quickBinds.add(new QuickBind(this.bindWindCharge, "Заряд ветра", s -> s.is(Items.WIND_CHARGE)));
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
      if (!this.isEnabled() || mc.player == null || mc.level == null) {
         return;
      }
      if (this.itemZones.isValue()) {
         ItemStack held = mc.player.getMainHandItem();
         if (held.isEmpty()) {
            held = mc.player.getOffhandItem();
         }
         boolean namedOnly = this.onlyNamedItems.isValue();
         if (!held.isEmpty()) {
            Vec3 center = mc.player.position();
            var pose = event.getStack().last();
            if (ServerHelperUtil.matchesItem(held, Items.NETHERITE_SCRAP, namedOnly)) {
               // Full block-aligned 5x5x5 Trap cage (cy-1 .. cy+4)
               int rx = Math.max(1, Math.round(this.trapSize.getValue() - 0.5F));
               ServerHelperUtil.drawBlockAlignedBox(pose, center, rx, 1, 4, rx, 0xFFFF5A5A);
            } else if (ServerHelperUtil.matchesItem(held, Items.DRIED_KELP, namedOnly)) {
               // Pitch-aware Plast placement preview
               float pitch = mc.player.getXRot();
               int cx = (int)Math.floor(center.x);
               int cy = (int)Math.floor(center.y);
               int cz = (int)Math.floor(center.z);
               AABB box;
               if (pitch > 45.0F) {
                  // Horizontal platform under feet (5x2x5)
                  box = new AABB(cx - 2, cy - 2, cz - 2, cx + 3, cy, cz + 3);
               } else if (pitch < -45.0F) {
                  // Horizontal roof above head (5x2x5)
                  box = new AABB(cx - 2, cy + 2, cz - 2, cx + 3, cy + 4, cz + 3);
               } else {
                  // Vertical wall 2 blocks ahead (5x5x2)
                  Direction dir = mc.player.getDirection();
                  int bx = cx + dir.getStepX() * 2;
                  int bz = cz + dir.getStepZ() * 2;
                  if (dir.getAxis() == Direction.Axis.X) {
                     int minX = dir.getStepX() > 0 ? bx : bx - 1;
                     box = new AABB(minX, cy - 1, bz - 2, minX + 2, cy + 4, bz + 3);
                  } else {
                     int minZ = dir.getStepZ() > 0 ? bz : bz - 1;
                     box = new AABB(bx - 2, cy - 1, minZ, bx + 3, cy + 4, minZ + 2);
                  }
               }
               ServerHelperUtil.drawFullBox(pose, box, 0xFF4ADE80);
            } else if (ServerHelperUtil.matchesItem(held, Items.ENDER_EYE, namedOnly)) {
               ServerHelperUtil.drawZoneBox(pose, center, this.disorientRadius.getValue(), 2.0, 6.0, 0xFFA855F7);
            } else if (ServerHelperUtil.matchesItem(held, Items.SUGAR, namedOnly)) {
               ServerHelperUtil.drawZoneBox(pose, center, this.dustRadius.getValue(), 2.0, 6.0, 0xFF38BDF8);
            } else if (ServerHelperUtil.matchesItem(held, Items.FIRE_CHARGE, namedOnly)) {
               ServerHelperUtil.drawZoneBox(pose, center, this.tornadoRadius.getValue(), 2.0, 6.0, 0xFFFB923C);
            } else if (ServerHelperUtil.matchesItem(held, Items.PHANTOM_MEMBRANE, namedOnly)) {
               ServerHelperUtil.drawZoneBox(pose, center, this.auraRadius.getValue(), 2.0, 6.0, 0xFFFACC15);
            } else if (ServerHelperUtil.matchesItem(held, Items.SNOWBALL, namedOnly)) {
               ServerHelperUtil.drawSnowballPreview(pose, mc.player, mc.level, this.snowRadius.getValue(), 6.0, 0xFF67E8F9);
            }
         }
      }
   }

   private record QuickBind(BindSetting bind, String name, Predicate<ItemStack> matcher) {
   }
}
