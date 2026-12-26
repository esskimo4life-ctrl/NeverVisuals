package dev.nevervisuals.implement.features.modules.hud;

import lombok.Generated;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.MultiSelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class PlayerInfo extends Module {
   public final SelectSetting position = new SelectSetting("setting.playerinfo.position.name", "setting.playerinfo.position.desc")
      .value("Horizontal", "Vertical")
      .selected("Horizontal");
   public final BooleanSetting showBackground = new BooleanSetting("setting.playerinfo.showbackground.name", "setting.playerinfo.showbackground.desc")
      .setValue(true);
   public final MultiSelectSetting playerInfoComponents = new MultiSelectSetting("setting.playerinfo.components.name", "setting.playerinfo.components.desc")
      .value("BPS", "TPS", "XYZ")
      .selected("BPS", "TPS", "XYZ");
   public final ValueSetting draggableScale = new ValueSetting("setting.playerinfo.draggablescale.name", "setting.playerinfo.draggablescale.desc")
      .setValue(0.85F)
      .range(0.5F, 1.8F);

   public static PlayerInfo getInstance() {
      return Instance.get(PlayerInfo.class);
   }

   public PlayerInfo() {
      super("module.playerinfo.name", ModuleCategory.HUD);
      GroupSetting appearanceGroup = new GroupSetting("group.playerinfo.appearance.name", "group.playerinfo.appearance.desc", false)
         .settings(this.position, this.showBackground);
      this.setup(appearanceGroup, this.playerInfoComponents, this.draggableScale);
   }

   @Generated
   public SelectSetting getPosition() {
      return this.position;
   }


   @Generated
   public BooleanSetting getShowBackground() {
      return this.showBackground;
   }



   @Generated
   public MultiSelectSetting getPlayerInfoComponents() {
      return this.playerInfoComponents;
   }

   @Generated
   public ValueSetting getDraggableScale() {
      return this.draggableScale;
   }
}
