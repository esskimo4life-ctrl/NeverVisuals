package dev.nevervisuals.implement.features.modules.hud;

import lombok.Generated;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class ScoreBoard extends Module {
   private final BooleanSetting showHeader = new BooleanSetting("setting.scoreboard.showheader.name", "setting.scoreboard.showheader.desc").setValue(true);
   private final BooleanSetting darkenHeader = new BooleanSetting("setting.scoreboard.darkenheader.name", "setting.scoreboard.darkenheader.desc")
      .setValue(true)
      .visible(this.showHeader::isValue);
   private final ValueSetting draggableScale = new ValueSetting("setting.scoreboard.draggablescale.name", "setting.scoreboard.draggablescale.desc")
      .setValue(0.85F)
      .range(0.5F, 1.8F);

   public static ScoreBoard getInstance() {
      return Instance.get(ScoreBoard.class);
   }

   public ScoreBoard() {
      super("module.scoreboard.name", ModuleCategory.HUD);
      GroupSetting headerGroup = new GroupSetting("group.scoreboard.header.name", "group.scoreboard.header.desc", false)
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
