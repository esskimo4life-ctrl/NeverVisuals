package dev.nevervisuals.implement.features.modules.cosmetics;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.MultiSelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 3D dangling weapon charms (swords, axes, bow, crossbow, mace, trident) with spring-pendulum physics.
 */
public class WeaponCharms extends Module {
   public enum WeaponType {
      SWORD, AXE, BOW, CROSSBOW, MACE, TRIDENT
   }

   public static final String[] CHARM_NAMES = {
      "Капибара", "Дракончик", "Лягушонок", "Осьминожка", "Клубничка",
      "Медвежонок", "Онигири", "Слаймик", "Пряник", "Ёлочный шар"
   };

   public final SelectSetting charm = new SelectSetting("setting.weaponcharms.charm.name", "setting.weaponcharms.charm.desc")
      .value(CHARM_NAMES)
      .selected("Дракончик");

   public final MultiSelectSetting weapons = new MultiSelectSetting("setting.weaponcharms.weapons.name", "setting.weaponcharms.weapons.desc")
      .value("Мечи", "Топоры", "Лук", "Арбалет", "Булава", "Трезубец")
      .selected("Мечи", "Топоры", "Лук", "Арбалет", "Булава", "Трезубец");

   public final ValueSetting scale = new ValueSetting("setting.weaponcharms.scale.name", "setting.weaponcharms.scale.desc")
      .setValue(1.0F)
      .range(0.5F, 1.8F);

   public final ValueSetting offsetY = new ValueSetting("Высота", "Тонкая настройка высоты брелка на оружии")
      .setValue(0.0F)
      .range(-0.25F, 0.25F);

   public final BooleanSetting swingPhysics = new BooleanSetting("setting.weaponcharms.physics.name", "setting.weaponcharms.physics.desc")
      .setValue(true);

   public final BooleanSetting showChain = new BooleanSetting("setting.weaponcharms.chain.name", "setting.weaponcharms.chain.desc")
      .setValue(true);

   public final BooleanSetting showOffhand = new BooleanSetting("setting.weaponcharms.offhand.name", "setting.weaponcharms.offhand.desc")
      .setValue(true);

   public final BooleanSetting showThirdPerson = new BooleanSetting("setting.weaponcharms.thirdperson.name", "setting.weaponcharms.thirdperson.desc")
      .setValue(true);

   public final BooleanSetting showOnFriends = new BooleanSetting("setting.weaponcharms.friends.name", "setting.weaponcharms.friends.desc")
      .setValue(true);

   public final BooleanSetting showOnOthers = new BooleanSetting("setting.weaponcharms.others.name", "setting.weaponcharms.others.desc")
      .setValue(false);

   public static WeaponCharms getInstance() {
      return Instance.get(WeaponCharms.class);
   }

   public WeaponCharms() {
      super("module.weaponcharms.name", ModuleCategory.COSMETICS);
      this.setup(this.charm, this.weapons, this.scale, this.offsetY, this.swingPhysics, this.showChain, this.showOffhand,
         this.showThirdPerson, this.showOnFriends, this.showOnOthers);
   }

   public WeaponType matchesWeapon(ItemStack stack) {
      if (stack == null || stack.isEmpty()) {
         return null;
      }
      Item item = stack.getItem();
      if (isSword(item)) {
         return this.weapons.isSelected("Мечи") ? WeaponType.SWORD : null;
      }
      if (isAxe(item)) {
         return this.weapons.isSelected("Топоры") ? WeaponType.AXE : null;
      }
      if (item instanceof BowItem || item == Items.BOW) {
         return this.weapons.isSelected("Лук") ? WeaponType.BOW : null;
      }
      if (item instanceof CrossbowItem || item == Items.CROSSBOW) {
         return this.weapons.isSelected("Арбалет") ? WeaponType.CROSSBOW : null;
      }
      if (item == Items.MACE) {
         return this.weapons.isSelected("Булава") ? WeaponType.MACE : null;
      }
      if (item == Items.TRIDENT) {
         return this.weapons.isSelected("Трезубец") ? WeaponType.TRIDENT : null;
      }
      return null;
   }

   private static boolean isSword(Item item) {
      return item == Items.NETHERITE_SWORD
         || item == Items.DIAMOND_SWORD
         || item == Items.IRON_SWORD
         || item == Items.GOLDEN_SWORD
         || item == Items.STONE_SWORD
         || item == Items.WOODEN_SWORD;
   }

   private static boolean isAxe(Item item) {
      return item == Items.NETHERITE_AXE
         || item == Items.DIAMOND_AXE
         || item == Items.IRON_AXE
         || item == Items.GOLDEN_AXE
         || item == Items.STONE_AXE
         || item == Items.WOODEN_AXE;
   }
}
