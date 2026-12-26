package dev.nevervisuals.implement.features.modules.hud;

import lombok.Generated;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.base.util.other.Instance;

public class TabList extends Module {
   private final SelectSetting friendColorMode = new SelectSetting("setting.tablist.friendcolormode.name", "setting.tablist.friendcolormode.desc")
      .value("Sync", "Custom")
      .selected("Sync");
   private final ColorSetting friendColor = new ColorSetting("setting.tablist.friendcolor.name", "setting.tablist.friendcolor.desc")
      .setColor(-1439773583)
      .visible(() -> this.friendColorMode.isSelected("Custom"));
   private final BooleanSetting extendedTab = new BooleanSetting("setting.tablist.extendedTab.name", "setting.tablist.extendedTab.desc").setValue(false);

   public static TabList getInstance() {
      return Instance.get(TabList.class);
   }

   public TabList() {
      super("module.tablist.name", ModuleCategory.HUD);
      GroupSetting friendsGroup = new GroupSetting("group.tablist.friends.name", "group.tablist.friends.desc", false)
         .settings(this.friendColorMode, this.friendColor);
      this.setup(friendsGroup, this.extendedTab);
   }

   public int getFriendBackgroundColor() {
      if (this.friendColorMode.isSelected("Custom")) {
         return this.friendColor.getColor();
      }
      return dev.nevervisuals.base.util.color.ColorUtil.multAlpha(dev.nevervisuals.base.util.render.HudStyleRenderer.getAccentColor(), 0.34F);
   }

   @Generated
   public SelectSetting getFriendColorMode() {
      return this.friendColorMode;
   }

   @Generated
   public ColorSetting getFriendColor() {
      return this.friendColor;
   }

   @Generated
   public BooleanSetting getExtendedTab() {
      return this.extendedTab;
   }
}
