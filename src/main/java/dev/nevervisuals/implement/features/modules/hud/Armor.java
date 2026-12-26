package dev.nevervisuals.implement.features.modules.hud;

import lombok.Generated;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class Armor extends Module {
   private final ValueSetting draggableScale = new ValueSetting("setting.armor.draggablescale.name", "setting.armor.draggablescale.desc")
      .setValue(0.85F)
      .range(0.5F, 1.8F);
   public final BooleanSetting showDurabilityBars = new BooleanSetting("setting.armor.bars.name", "setting.armor.bars.desc")
      .setValue(true);
   public final ValueSetting warnThreshold = new ValueSetting("setting.armor.warnthreshold.name", "setting.armor.warnthreshold.desc")
      .setValue(25.0F)
      .range(5.0F, 60.0F);
   public final BooleanSetting pulseWarning = new BooleanSetting("setting.armor.pulse.name", "setting.armor.pulse.desc")
      .setValue(true);
   public final BooleanSetting elytraFlightHud = new BooleanSetting("setting.armor.elytraflight.name", "setting.armor.elytraflight.desc")
      .setValue(true);

   public static Armor getInstance() {
      return Instance.get(Armor.class);
   }

   public Armor() {
      super("module.armor.name", ModuleCategory.HUD);
      this.setup(this.draggableScale, this.showDurabilityBars, this.warnThreshold, this.pulseWarning, this.elytraFlightHud);
   }

   @Generated
   public ValueSetting getDraggableScale() {
      return this.draggableScale;
   }
}
