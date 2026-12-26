package dev.nevervisuals.implement.features.modules.visuals;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public class HitRange extends Module {
   public static volatile Player nearestTarget;
   public static volatile Vec3 playerPos = Vec3.ZERO;

   public final ValueSetting radius = new ValueSetting("setting.hitrange.radius.name", "setting.hitrange.radius.desc")
      .setValue(3.0F)
      .range(1.0F, 6.0F);
   public final SelectSetting renderMode = new SelectSetting("setting.hitrange.mode.name", "setting.hitrange.mode.desc")
      .value("Thick", "Line", "Disc")
      .selected("Thick");
   public final ValueSetting thickness = new ValueSetting("setting.hitrange.thickness.name", "setting.hitrange.thickness.desc")
      .setValue(0.15F)
      .range(0.02F, 0.6F)
      .visible(() -> this.renderMode.isSelected("Thick"));
   public final ValueSetting height = new ValueSetting("setting.hitrange.height.name", "setting.hitrange.height.desc")
      .setValue(0.0F)
      .range(-0.5F, 2.0F);
   public final BooleanSetting nearestOnly = new BooleanSetting("setting.hitrange.nearestonly.name", "setting.hitrange.nearestonly.desc")
      .setValue(false);
   public final BooleanSetting showSelf = new BooleanSetting("setting.hitrange.showself.name", "setting.hitrange.showself.desc")
      .setValue(true);
   public final BooleanSetting randomColors = new BooleanSetting("setting.hitrange.randomcolors.name", "setting.hitrange.randomcolors.desc")
      .setValue(false);
   public final BooleanSetting colorWhenInRange = new BooleanSetting("setting.hitrange.colorinrange.name", "setting.hitrange.colorinrange.desc")
      .setValue(true)
      .visible(() -> !this.randomColors.isValue());
   public final ColorSetting color = new ColorSetting("setting.hitrange.color.name", "setting.hitrange.color.desc")
      .setColor(0x80FF0000)
      .visible(() -> !this.randomColors.isValue());
   public final ColorSetting inRangeColor = new ColorSetting("setting.hitrange.inrangecolor.name", "setting.hitrange.inrangecolor.desc")
      .setColor(0x8000FF00)
      .visible(() -> !this.randomColors.isValue() && this.colorWhenInRange.isValue());
   public final ValueSetting circleSegments = new ValueSetting("setting.hitrange.segments.name", "setting.hitrange.segments.desc")
      .setValue(60.0F)
      .range(16.0F, 120.0F);
   public final ValueSetting maxDistance = new ValueSetting("setting.hitrange.maxdist.name", "setting.hitrange.maxdist.desc")
      .setValue(100.0F)
      .range(10.0F, 200.0F);
   public final ValueSetting maxSearchDistance = new ValueSetting("setting.hitrange.searchdist.name", "setting.hitrange.searchdist.desc")
      .setValue(50.0F)
      .range(5.0F, 150.0F);

   public static HitRange getInstance() {
      return Instance.get(HitRange.class);
   }

   public HitRange() {
      super("module.hitrange.name", ModuleCategory.VISUALS);
      GroupSetting generalGroup = new GroupSetting("group.hitrange.general.name", "group.hitrange.general.desc", false)
         .settings(this.radius, this.renderMode, this.thickness, this.height, this.nearestOnly, this.showSelf);
      GroupSetting colorsGroup = new GroupSetting("group.hitrange.colors.name", "group.hitrange.colors.desc", false)
         .settings(this.randomColors, this.colorWhenInRange, this.color, this.inRangeColor);
      GroupSetting advancedGroup = new GroupSetting("group.hitrange.advanced.name", "group.hitrange.advanced.desc", true)
         .settings(this.circleSegments, this.maxDistance, this.maxSearchDistance);
      this.setup(generalGroup, colorsGroup, advancedGroup);
   }

   @Override
   public void deactivate() {
      super.deactivate();
      nearestTarget = null;
   }
}
