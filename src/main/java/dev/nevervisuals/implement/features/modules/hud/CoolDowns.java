package dev.nevervisuals.implement.features.modules.hud;

import lombok.Generated;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class CoolDowns extends Module {
   private final BooleanSetting showHeader = new BooleanSetting("setting.cooldowns.showheader.name", "setting.cooldowns.showheader.desc").setValue(true);
   private final BooleanSetting darkenHeader = new BooleanSetting("setting.cooldowns.darkenheader.name", "setting.cooldowns.darkenheader.desc")
      .setValue(true)
      .visible(this.showHeader::isValue);
   private final ValueSetting draggableScale = new ValueSetting("setting.cooldowns.draggablescale.name", "setting.cooldowns.draggablescale.desc")
      .setValue(0.85F)
      .range(0.5F, 1.8F);

   public static CoolDowns getInstance() {
      return Instance.get(CoolDowns.class);
   }

   public CoolDowns() {
      super("module.cooldowns.name", ModuleCategory.HUD);
      GroupSetting headerGroup = new GroupSetting("group.cooldowns.header.name", "group.cooldowns.header.desc", false)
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
