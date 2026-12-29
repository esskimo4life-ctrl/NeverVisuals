package dev.nevervisuals.implement.features.modules.hud;

import lombok.Generated;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class Inventory extends Module {
   private final BooleanSetting showHeader = new BooleanSetting("setting.inventory.showheader.name", "setting.inventory.showheader.desc").setValue(false);
   private final BooleanSetting darkenHeader = new BooleanSetting("setting.inventory.darkenheader.name", "setting.inventory.darkenheader.desc")
      .setValue(true)
      .visible(this.showHeader::isValue);
   private final ValueSetting draggableScale = new ValueSetting("setting.inventory.draggablescale.name", "setting.inventory.draggablescale.desc")
      .setValue(0.85F)
      .range(0.5F, 1.8F);

   public static Inventory getInstance() {
      return Instance.get(Inventory.class);
   }

   public Inventory() {
      super("module.inventory.name", ModuleCategory.HUD);
      GroupSetting headerGroup = new GroupSetting("group.inventory.header.name", "group.inventory.header.desc", false)
         .settings(this.showHeader, this.darkenHeader);
      this.setup(headerGroup, this.draggableScale);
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
   public ValueSetting getDraggableScale() {
      return this.draggableScale;
   }
}
