package dev.nevervisuals.implement.features.modules.visuals;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.MultiSelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.features.modules.visuals.swords.CustomSwordsCatalog;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Ported LexoraVisuals Custom Swords module (overrides sword item model via DataComponents.ITEM_MODEL).
 */
public class CustomSwords extends Module {
   private static final Map<String, Identifier> ID_CACHE = new ConcurrentHashMap<>();

   public final SelectSetting swordModel = new SelectSetting("setting.customswords.model.name", "setting.customswords.model.desc")
      .value(CustomSwordsCatalog.NAMES)
      .selected(CustomSwordsCatalog.NAMES.length > 0 ? CustomSwordsCatalog.NAMES[0] : "Pheonix Grace");

   public final MultiSelectSetting applyTo = new MultiSelectSetting("setting.customswords.applyto.name", "setting.customswords.applyto.desc")
      .value("Netherite", "Diamond", "Iron", "Gold", "Stone", "Wood")
      .selected("Netherite", "Diamond");

   public static CustomSwords getInstance() {
      return Instance.get(CustomSwords.class);
   }

   public CustomSwords() {
      super("module.customswords.name", ModuleCategory.VISUALS);
      this.setup(this.swordModel, this.applyTo);
   }

   public static ItemStack applyRenderCopy(ItemStack stack) {
      if (stack == null || stack.isEmpty()) {
         return stack;
      }
      CustomSwords mod = getInstance();
      if (mod == null || !mod.isEnabled()) {
         return stack;
      }
      Item item = stack.getItem();
      boolean match = (item == Items.NETHERITE_SWORD && mod.applyTo.isSelected("Netherite"))
         || (item == Items.DIAMOND_SWORD && mod.applyTo.isSelected("Diamond"))
         || (item == Items.IRON_SWORD && mod.applyTo.isSelected("Iron"))
         || (item == Items.GOLDEN_SWORD && mod.applyTo.isSelected("Gold"))
         || (item == Items.STONE_SWORD && mod.applyTo.isSelected("Stone"))
         || (item == Items.WOODEN_SWORD && mod.applyTo.isSelected("Wood"));
      if (!match) {
         return stack;
      }
      String slug = CustomSwordsCatalog.SWORDS.get(mod.swordModel.getSelected());
      if (slug == null || slug.isEmpty()) {
         return stack;
      }
      Identifier id = ID_CACHE.computeIfAbsent(slug, s -> Identifier.fromNamespaceAndPath("lexoraswords", s));
      ItemStack copy = stack.copy();
      copy.set(DataComponents.ITEM_MODEL, id);
      return copy;
   }
}
