package dev.nevervisuals.implement.features.modules.hud;

import java.util.ArrayList;
import java.util.List;
import lombok.Generated;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.MultiSelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class Watermark extends Module {
   private static Watermark current;
   public final SelectSetting layout = new SelectSetting("Режим HUD", "Стиль и оформление HUD виджетов")
      .value("Never", "Lexora")
      .selected("Lexora");
   public final SelectSetting lexoraHudStyle = new SelectSetting("setting.watermark.lexorastyle.name", "setting.watermark.lexorastyle.desc")
      .value("Classic", "Neo-Glass")
      .selected("Neo-Glass")
      .visible(() -> this.layout.isSelected("Lexora"));
   public final BooleanSetting lexoraHudBlur = new BooleanSetting("setting.watermark.lexorablur.name", "setting.watermark.lexorablur.desc")
      .setValue(true)
      .visible(() -> this.layout.isSelected("Lexora"));
   public final BooleanSetting lexoraDarkTheme = new BooleanSetting("setting.watermark.lexoradark.name", "setting.watermark.lexoradark.desc")
      .setValue(true)
      .visible(() -> this.layout.isSelected("Lexora"));

   public static boolean isLexoraHud() {
      return current != null && current.layout.isSelected("Lexora");
   }

   public final BooleanSetting showBackground = new BooleanSetting("setting.watermark.showbackground.name", "setting.watermark.showbackground.desc")
      .setValue(true);
   private final MultiSelectSetting clientInfo = new MultiSelectSetting("setting.watermark.clientinfo.name", "setting.watermark.clientinfo.desc")
      .value("Icon", "Client Name", "Role", "User")
      .selected("Icon", "Client Name");
   private final MultiSelectSetting systemInfo = new MultiSelectSetting("setting.watermark.systeminfo.name", "setting.watermark.systeminfo.desc")
      .value("FPS", "Server IP", "Ping", "Memory", "CPU", "Speed", "Time", "Coords")
      .selected("FPS", "Ping", "Speed", "Time", "Coords");
   public final MultiSelectSetting watermarkComponents = new Watermark.CombinedMultiSelectSetting();
   public final ValueSetting draggableScale = new ValueSetting("setting.watermark.draggablescale.name", "setting.watermark.draggablescale.desc")
      .setValue(0.85F)
      .range(0.5F, 1.8F);

   public void useDefaultHud() {
      clientInfo.setSelected(new ArrayList<>(List.of("Icon", "Client Name")));
      systemInfo.setSelected(new ArrayList<>(List.of("FPS", "Ping", "Speed", "Time", "Coords")));
      showBackground.setValue(true);
   }

   public static Watermark getInstance() {
      return Instance.get(Watermark.class);
   }

   public Watermark() {
      super("module.watermark.name", ModuleCategory.HUD);
      GroupSetting appearanceGroup = new GroupSetting("group.watermark.appearance.name", "group.watermark.appearance.desc", false)
         .settings(this.showBackground);
      current = this;
      var preset = new dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting(
         "Включить Lexora HUD", "Переключает на стиль Lexora и включает все основные виджеты").onClick(() -> {
            layout.setSelected("Lexora");
            useDefaultHud();
            var provider = dev.nevervisuals.api.feature.module.ModuleProvider.getInstance();
            for (String key : List.of("Watermark", "Potions", "Keybinds", "CoolDowns", "Notifications", "Inventory",
               "Armor", "HotBar", "TargetHud", "ScoreBoard", "DynamicIsland")) {
               var module = provider.get(key);
               if (module != null) module.setState(true);
            }
         });
      this.setup(layout, lexoraHudStyle, lexoraHudBlur, lexoraDarkTheme, preset, appearanceGroup, this.clientInfo, this.systemInfo, this.draggableScale);
   }

   @Generated
   public BooleanSetting getShowBackground() {
      return this.showBackground;
   }

   @Generated
   public MultiSelectSetting getWatermarkComponents() {
      return this.watermarkComponents;
   }

   @Generated
   public ValueSetting getDraggableScale() {
      return this.draggableScale;
   }

   private class CombinedMultiSelectSetting extends MultiSelectSetting {
      public CombinedMultiSelectSetting() {
         super("", "");
      }

      @Override
      public List<String> getSelected() {
         List<String> combined = new ArrayList<>();
         combined.addAll(Watermark.this.clientInfo.getSelected());
         combined.addAll(Watermark.this.systemInfo.getSelected());
         return combined;
      }

      @Override
      public boolean isSelected(String value) {
         return Watermark.this.clientInfo.isSelected(value) || Watermark.this.systemInfo.isSelected(value);
      }
   }
}
