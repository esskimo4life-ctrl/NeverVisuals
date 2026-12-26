package dev.nevervisuals.api.feature.draggable;

import java.util.ArrayList;
import java.util.List;
import dev.nevervisuals.implement.features.draggables.Armor;
import dev.nevervisuals.implement.features.draggables.CombatInfo;
import dev.nevervisuals.implement.features.draggables.CoolDowns;
import dev.nevervisuals.implement.features.draggables.HotBar;
import dev.nevervisuals.implement.features.draggables.Inventory;
import dev.nevervisuals.implement.features.draggables.Keystrokes;
import dev.nevervisuals.implement.features.draggables.Notifications;
import dev.nevervisuals.implement.features.draggables.NowPlaying;
import dev.nevervisuals.implement.features.draggables.PlayerInfo;
import dev.nevervisuals.implement.features.draggables.Potions;
import dev.nevervisuals.implement.features.draggables.ScoreBoard;
import dev.nevervisuals.implement.features.draggables.TargetHud;
import dev.nevervisuals.implement.features.draggables.Watermark;

public class DraggableRepository {
   private final List<AbstractDraggable> draggable = new ArrayList<>();
   private static DraggableRepository instance;

   public static DraggableRepository getInstance() {
      return instance;
   }

   public static void setInstance(DraggableRepository repo) {
      instance = repo;
   }

   public void setup() {
      this.register(
         new TargetHud(),
         new Potions(),
         new Armor(),
         new Watermark(),
         new Inventory(),
         new CoolDowns(),
         new Notifications(),
         new ScoreBoard(),
         new HotBar(),
         new PlayerInfo(),
         new Keystrokes(),
         new dev.nevervisuals.implement.features.draggables.Keybinds(),
         new dev.nevervisuals.implement.features.draggables.BetterNear(),
         new NowPlaying(),
         new CombatInfo(),
         new dev.nevervisuals.implement.features.draggables.CombatTimer(),
         new dev.nevervisuals.base.util.render.CompactHud.Panel("ActiveList"),
         new dev.nevervisuals.base.util.render.CompactHud.Panel("StaffList"),
         new dev.nevervisuals.base.util.render.CompactHud.Panel("EventList")
      );
   }

   public void applyDefaultHud() {
      var modules = dev.nevervisuals.api.feature.module.ModuleProvider.getInstance();
      if (modules == null) return;
      var theme = dev.nevervisuals.implement.features.modules.client.Theme.getInstance();
      theme.preset.setSelected("Pink");
      dev.nevervisuals.implement.features.modules.hud.Watermark.getInstance().useDefaultHud();
      var potions = dev.nevervisuals.implement.features.modules.hud.Potions.getInstance();
      potions.getShowHeader().setValue(true);
      potions.getRomanNumerals().setValue(true);
      potions.getColoredEffects().setValue(false);
      dev.nevervisuals.implement.features.modules.hud.CoolDowns.getInstance().getShowHeader().setValue(true);
      var bar = dev.nevervisuals.implement.features.modules.hud.HotBar.getInstance();
      bar.getShowBinds().setValue(false);
      bar.getStatusBarsMode().setSelected("Default");
      layoutDefaultHud(true);
   }

   private void layoutDefaultHud(boolean enable) {
      var modules = dev.nevervisuals.api.feature.module.ModuleProvider.getInstance();
      var window = net.minecraft.client.Minecraft.getInstance().getWindow();
      float scale = Math.max(0.5F, Math.min(window.getGuiScaledWidth() / 640F, window.getGuiScaledHeight() / 296F));
      for (String name : List.of("Watermark", "Keybinds", "BetterNear", "Potions", "CoolDowns", "Armor", "HotBar")) {
         AbstractDraggable widget = get(name);
         if (enable && !name.equals("BetterNear")) modules.get(name).setStateSilent(true);
         widget.setCustomScale(scale);
         widget.setNeverAnchor(true);
         widget.validPosition();
      }
   }

   public void resetAllPositions() {
      for (AbstractDraggable drag : this.draggable) {
         drag.resetPosition();
      }
      layoutDefaultHud(false);
      AbstractDraggable.triggerSave();
   }

   public void register(AbstractDraggable... module) {
      this.draggable.addAll(List.of(module));
   }

   public List<AbstractDraggable> draggable() {
      return this.draggable;
   }

   public <T extends AbstractDraggable> T get(String name) {
      for (AbstractDraggable module : this.draggable) {
         if (module.getName().equalsIgnoreCase(name)) {
            return (T)module;
         }
      }

      return null;
   }

   public <T extends AbstractDraggable> T get(Class<T> clazz) {
      for (AbstractDraggable module : this.draggable) {
         if (clazz.isAssignableFrom(module.getClass())) {
            return clazz.cast(module);
         }
      }

      return null;
   }
}
