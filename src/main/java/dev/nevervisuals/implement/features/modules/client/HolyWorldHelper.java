package dev.nevervisuals.implement.features.modules.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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

public class HolyWorldHelper extends Module {
   private final BooleanSetting itemZones = new BooleanSetting("setting.hwhelper.zones.name", "setting.hwhelper.zones.desc").setValue(true);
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
   private final ValueSetting snowRadius = new ValueSetting("setting.hwhelper.snow.name", "setting.hwhelper.snow.desc")
      .setValue(3.0F)
      .range(1.0F, 10.0F)
      .visible(this.itemZones::isValue);
   private final ValueSetting dustRadius = new ValueSetting("setting.hwhelper.dust.name", "setting.hwhelper.dust.desc")
      .setValue(10.0F)
      .range(2.0F, 20.0F)
      .visible(this.itemZones::isValue);

   private final BooleanSetting onlyNamedBinds = new BooleanSetting("setting.hwhelper.onlynamedbinds.name", "setting.hwhelper.onlynamedbinds.desc")
      .setValue(true);
   private final BindSetting bindTrap = new BindSetting("setting.hwhelper.bindtrap.name", "setting.hwhelper.bindtrap.desc");
   private final BindSetting bindExplosiveTrap = new BindSetting("setting.hwhelper.bindexplosive.name", "setting.hwhelper.bindexplosive.desc");
   private final BindSetting bindStan = new BindSetting("setting.hwhelper.bindstan.name", "setting.hwhelper.bindstan.desc");
   private final BindSetting bindSnowball = new BindSetting("setting.hwhelper.bindsnowball.name", "setting.hwhelper.bindsnowball.desc");
   private final BindSetting bindDust = new BindSetting("setting.hwhelper.binddust.name", "setting.hwhelper.binddust.desc");
   private final BindSetting bindPlast = new BindSetting("setting.hwhelper.bindplast.name", "setting.hwhelper.bindplast.desc");
   private final BindSetting bindDisorient = new BindSetting("setting.hwhelper.binddisorient.name", "setting.hwhelper.binddisorient.desc");
   private final BindSetting bindGodAura = new BindSetting("setting.hwhelper.bindgodaura.name", "setting.hwhelper.bindgodaura.desc");

   private final QuickUseState quickUseState = new QuickUseState();
   private final List<QuickBind> quickBinds = new ArrayList<>();

   public static HolyWorldHelper getInstance() {
      return Instance.get(HolyWorldHelper.class);
   }

   public HolyWorldHelper() {
      super("module.holyworldhelper.name", ModuleCategory.CLIENT);
      this.icon(dev.nevervisuals.implement.menu.styled.UiIcons.SERVER_HOLYWORLD);
      GroupSetting zoneGroup = new GroupSetting("group.hwhelper.zones.name", "group.hwhelper.zones.desc", false)
         .settings(this.itemZones, this.onlyNamedItems, this.stanRadius, this.trapRadius, this.explosiveTrapRadius, this.snowRadius, this.dustRadius);
      GroupSetting bindGroup = new GroupSetting("group.hwhelper.binds.name", "group.hwhelper.binds.desc", false)
         .settings(
            this.onlyNamedBinds,
            this.bindTrap,
            this.bindExplosiveTrap,
            this.bindStan,
            this.bindSnowball,
            this.bindDust,
            this.bindPlast,
            this.bindDisorient,
            this.bindGodAura
         );
      this.setup(zoneGroup, bindGroup);

      // Strictly hotbar-only (slots 0..8 via ServerHelperUtil.findHotbarSlot)
      this.quickBinds.add(new QuickBind(
         this.bindTrap,
         "Трапка",
         s -> ServerHelperUtil.matchesItem(s, Items.POPPED_CHORUS_FRUIT, this.onlyNamedBinds.isValue())
            || ServerHelperUtil.matchesItem(s, Items.NETHERITE_SCRAP, this.onlyNamedBinds.isValue())
      ));
      this.quickBinds.add(new QuickBind(
         this.bindExplosiveTrap,
         "Взрывная трапка",
         s -> ServerHelperUtil.matchesItem(s, Items.FIRE_CHARGE, this.onlyNamedBinds.isValue())
      ));
      this.quickBinds.add(new QuickBind(
         this.bindStan,
         "Стан",
         s -> ServerHelperUtil.matchesItem(s, Items.NETHER_STAR, this.onlyNamedBinds.isValue())
      ));
      this.quickBinds.add(new QuickBind(
         this.bindSnowball,
         "Снежок заморозки",
         s -> ServerHelperUtil.matchesItem(s, Items.SNOWBALL, this.onlyNamedBinds.isValue())
      ));
      this.quickBinds.add(new QuickBind(
         this.bindDust,
         "Явная пыль",
         s -> ServerHelperUtil.matchesItem(s, Items.SUGAR, this.onlyNamedBinds.isValue())
      ));
      this.quickBinds.add(new QuickBind(
         this.bindPlast,
         "Пласт",
         s -> ServerHelperUtil.matchesItem(s, Items.DRIED_KELP, this.onlyNamedBinds.isValue())
      ));
      this.quickBinds.add(new QuickBind(
         this.bindDisorient,
         "Дезориентация",
         s -> ServerHelperUtil.matchesItem(s, Items.ENDER_EYE, this.onlyNamedBinds.isValue())
      ));
      this.quickBinds.add(new QuickBind(
         this.bindGodAura,
         "Божья аура",
         s -> ServerHelperUtil.matchesItem(s, Items.PHANTOM_MEMBRANE, this.onlyNamedBinds.isValue())
      ));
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
            if (ServerHelperUtil.matchesItem(held, Items.NETHER_STAR, namedOnly)) {
               // Full 30x30x30 Stun cube (±15 blocks around activation point)
               double r = this.stanRadius.getValue();
               ServerHelperUtil.drawZoneBox(pose, center, r, r, r, 0xFFEF4444);
            } else if (ServerHelperUtil.matchesItem(held, Items.POPPED_CHORUS_FRUIT, namedOnly)
               || ServerHelperUtil.matchesItem(held, Items.NETHERITE_SCRAP, namedOnly)) {
               // Full block-aligned 5x5x5 Trap cage (cy-1 .. cy+4)
               int rx = Math.max(1, Math.round(this.trapRadius.getValue() - 0.5F));
               ServerHelperUtil.drawBlockAlignedBox(pose, center, rx, 1, 4, rx, 0xFFA855F7);
            } else if (ServerHelperUtil.matchesItem(held, Items.FIRE_CHARGE, namedOnly)) {
               // Full 7x6x7 Explosive Trap zone + inner 3-block blast damage box
               int rx = Math.max(2, Math.round(this.explosiveTrapRadius.getValue() - 0.5F));
               ServerHelperUtil.drawBlockAlignedBox(pose, center, rx, 1, 5, rx, 0xFFFB923C);
               ServerHelperUtil.drawZoneBox(pose, center, 3.0, 1.0, 4.0, 0xFFFF5A36);
            } else if (ServerHelperUtil.matchesItem(held, Items.SNOWBALL, namedOnly)) {
               ServerHelperUtil.drawSnowballPreview(pose, mc.player, mc.level, this.snowRadius.getValue(), 4.0, 0xFF38BDF8);
            } else if (ServerHelperUtil.matchesItem(held, Items.SUGAR, namedOnly)) {
               ServerHelperUtil.drawZoneBox(pose, center, this.dustRadius.getValue(), 1.0, 6.0, 0xFF38BDF8);
            } else if (ServerHelperUtil.matchesItem(held, Items.DRIED_KELP, namedOnly)) {
               ServerHelperUtil.drawZoneBox(pose, center, 2.5, 1.0, 4.0, 0xFF22C55E);
            } else if (ServerHelperUtil.matchesItem(held, Items.ENDER_EYE, namedOnly)) {
               ServerHelperUtil.drawZoneBox(pose, center, 10.0, 1.0, 6.0, 0xFF8B5CF6);
            } else if (ServerHelperUtil.matchesItem(held, Items.PHANTOM_MEMBRANE, namedOnly)) {
               ServerHelperUtil.drawZoneBox(pose, center, 2.0, 1.0, 3.0, 0xFFFACC15);
            }
         }
      }
   }

   private record QuickBind(BindSetting bind, String name, Predicate<ItemStack> matcher) {
   }
}
