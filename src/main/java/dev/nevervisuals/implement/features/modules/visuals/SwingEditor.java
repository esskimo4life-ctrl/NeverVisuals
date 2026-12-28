package dev.nevervisuals.implement.features.modules.visuals;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.item.SwingDurationEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.features.modules.visuals.swinganim.SwingAnimScreen;
import dev.nevervisuals.implement.features.modules.visuals.swinganim.SwingManager;

/**
 * Swing Editor module (dual-phase Bezier swing animation editor).
 */
public class SwingEditor extends Module {
   public final ButtonSetting openEditor = new ButtonSetting("setting.swingeditor.open.name", "setting.swingeditor.open.desc")
      .onClick(() -> {
         if (mc != null) {
            mc.setScreen(new SwingAnimScreen(mc.screen));
         }
      });
   public final SelectSetting preset = new SelectSetting("setting.swingeditor.preset.name", "setting.swingeditor.preset.desc")
      .value("Стандарт", "Под наклоном", "Боньк", "Вращение 360", "От себя")
      .selected("Стандарт")
      .onChange(name -> SwingManager.getInstance().applyByName(name));
   public final ValueSetting speed = new ValueSetting("setting.swingeditor.speed.name", "setting.swingeditor.speed.desc")
      .setValue(1.0F).range(0.5F, 5.0F);
   public final BooleanSetting swingBack = new BooleanSetting("setting.swingeditor.swingback.name", "setting.swingeditor.swingback.desc")
      .setValue(true);

   public static SwingEditor getInstance() {
      return Instance.get(SwingEditor.class);
   }

   public SwingEditor() {
      super("module.swingeditor.name", ModuleCategory.VISUALS);
      this.setup(this.openEditor, this.preset, this.speed, this.swingBack);
   }

   @EventHandler
   public void onSwingDuration(SwingDurationEvent event) {
      if (this.isEnabled()) {
         float spd = Math.max(0.5F, this.speed.getValue());
         event.setAnimation(Math.max(1.0F, 6.0F * (2.0F / spd)));
         event.cancel();
      }
   }
}
