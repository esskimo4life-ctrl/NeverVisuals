package dev.nevervisuals.implement.features.modules.hud;

import lombok.Generated;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class Potions extends Module {
   private final BooleanSetting showHeader = new BooleanSetting("setting.potions.showheader.name", "setting.potions.showheader.desc").setValue(true);
   private final BooleanSetting darkenHeader = new BooleanSetting("setting.potions.darkenheader.name", "setting.potions.darkenheader.desc")
      .setValue(true)
      .visible(this.showHeader::isValue);
   private final BooleanSetting romanNumerals = new BooleanSetting("setting.potions.romannumerals.name", "setting.potions.romannumerals.desc").setValue(true);
   private final BooleanSetting coloredEffects = new BooleanSetting("setting.potions.coloredeffects.name", "setting.potions.coloredeffects.desc")
      .setValue(false);
   private final ValueSetting draggableScale = new ValueSetting("setting.potions.draggablescale.name", "setting.potions.draggablescale.desc")
      .setValue(0.85F)
      .range(0.5F, 1.8F);

   public static Potions getInstance() {
      return Instance.get(Potions.class);
   }

   public Potions() {
      super("module.potions.name", ModuleCategory.HUD);
      GroupSetting headerGroup = new GroupSetting("group.potions.header.name", "group.potions.header.desc", false).settings(this.showHeader, this.darkenHeader);
      this.setup(headerGroup, this.romanNumerals, this.coloredEffects, this.draggableScale);
   }

   @Generated
   public BooleanSetting getShowHeader() {
      return this.showHeader;
   }

   @Generated
   public BooleanSetting getDarkenHeader() {
      return this.darkenHeader;
   }

   @Generated
   public BooleanSetting getRomanNumerals() {
      return this.romanNumerals;
   }

   @Generated
   public BooleanSetting getColoredEffects() {
      return this.coloredEffects;
   }

   @Generated
   public ValueSetting getDraggableScale() {
      return this.draggableScale;
   }
}
