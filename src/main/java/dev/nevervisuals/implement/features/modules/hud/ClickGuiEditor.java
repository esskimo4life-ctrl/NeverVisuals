package dev.nevervisuals.implement.features.modules.hud;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.menu.MenuScreen;

public final class ClickGuiEditor extends Module {
   // Decor & Effects group
   public final SelectSetting guiParticles = new SelectSetting("setting.clickguieditor.particles.name", "setting.clickguieditor.particles.desc")
      .value("Выкл", "Снег", "Сакура", "Искры", "Светлячки", "Звёзды")
      .selected("Снег");

   public final SelectSetting garlandMode = new SelectSetting("setting.clickguieditor.garland.name", "setting.clickguieditor.garland.desc")
      .value("Выкл", "Классика", "Волна", "Бегущие огни", "Неон", "Зима", "Радуга")
      .selected("Волна");

   public final BooleanSetting garlandPhysics = new BooleanSetting("setting.clickguieditor.garlandphysics.name", "setting.clickguieditor.garlandphysics.desc")
      .setValue(true)
      .visible(this::isGarlandEnabled);

   public final ButtonSetting resetGarland = new ButtonSetting("setting.clickguieditor.resetgarland.name", "setting.clickguieditor.resetgarland.desc")
      .setButtonName("Сбросить")
      .onClick(() -> MenuScreen.INSTANCE.resetGarland())
      .visible(this::isGarlandEnabled);

   public final ValueSetting backdropDim = new ValueSetting("setting.clickguieditor.dim.name", "setting.clickguieditor.dim.desc")
      .setValue(0.35F)
      .range(0.0F, 0.85F);

   // Window group
   public final ValueSetting guiScale = new ValueSetting("setting.clickguieditor.scale.name", "setting.clickguieditor.scale.desc")
      .setValue(0.90F)
      .range(0.70F, 1.15F);

   public final ValueSetting animSpeed = new ValueSetting("setting.clickguieditor.animspeed.name", "setting.clickguieditor.animspeed.desc")
      .setValue(1.0F)
      .range(0.5F, 2.0F);

   public final ButtonSetting resetPos = new ButtonSetting("setting.clickguieditor.resetpos.name", "setting.clickguieditor.resetpos.desc")
      .setButtonName("Сбросить")
      .onClick(() -> MenuScreen.INSTANCE.resetClickGuiPosition());

   public ClickGuiEditor() {
      super("module.clickguieditor.name", ModuleCategory.HUD, true, false);
      this.state = true;
      GroupSetting decorGroup = new GroupSetting("group.clickguieditor.decor.name", "group.clickguieditor.decor.desc", true)
         .settings(this.guiParticles, this.garlandMode, this.garlandPhysics, this.resetGarland, this.backdropDim);
      GroupSetting windowGroup = new GroupSetting("group.clickguieditor.window.name", "group.clickguieditor.window.desc", true)
         .settings(this.guiScale, this.animSpeed, this.resetPos);
      this.setup(decorGroup, windowGroup);
   }

   public static ClickGuiEditor getInstance() {
      return Instance.get(ClickGuiEditor.class);
   }

   public String getEffectiveParticles() {
      return this.isEnabled() ? this.guiParticles.getSelected() : "Выкл";
   }

   public String getGarlandMode() {
      return this.isEnabled() ? this.garlandMode.getSelected() : "Выкл";
   }

   public boolean isGarlandEnabled() {
      return this.isEnabled() && !"Выкл".equals(this.garlandMode.getSelected());
   }

   public boolean isGarlandPhysicsEnabled() {
      return this.isGarlandEnabled() && this.garlandPhysics.isValue();
   }

   public float getBackdropDim() {
      return this.isEnabled() ? this.backdropDim.getValue() : 0.35F;
   }

   public float getMenuScale() {
      return this.isEnabled() ? this.guiScale.getValue() : 0.90F;
   }

   public float getAnimSpeed() {
      return this.isEnabled() ? this.animSpeed.getValue() : 1.0F;
   }
}
