package dev.nevervisuals.implement.features.modules.client;

import java.util.List;
import lombok.Generated;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.color.ColorPalette;
import dev.nevervisuals.base.util.other.Instance;

public class Theme extends Module {
   public static final String[] PRESETS = new String[]{
      "Red", "Yellow", "Green", "Purple", "Blue", "Cyan", "White", "Pink", "Custom"
   };
   public final SelectSetting preset = new SelectSetting("setting.theme.preset.name", "setting.theme.preset.desc")
      .value(PRESETS)
      .selected("Pink")
      .onChange(this::applyPreset);

   public final SelectSetting surface = new SelectSetting("setting.theme.surface.name", "setting.theme.surface.desc")
      .value("Black")
      .selected("Black")
      .visible(() -> false);

   public final SelectSetting gradientMode = new SelectSetting("setting.theme.gradientmode.name", "setting.theme.gradientmode.desc")
      .value("Static")
      .selected("Static")
      .visible(() -> false);

   public final ColorSetting primaryColor = new ColorSetting("setting.theme.primary.name", "setting.theme.primary.desc")
      .setColor(0xFFE8A6BC)
      .visible(() -> this.preset.isSelected("Custom"));

   public final ColorSetting secondaryColor = new ColorSetting("setting.theme.secondary.name", "setting.theme.secondary.desc")
      .setColor(0xFFE8A6BC)
      .visible(() -> false);

   public final ValueSetting fadeSpeed = new ValueSetting("setting.theme.fadespeed.name", "setting.theme.fadespeed.desc")
      .setValue(1.0F)
      .range(0.2F, 4.0F)
      .visible(() -> false);

   public final SelectSetting avatar = new SelectSetting("Avatar", "Click GUI")
      .value("0","1","2","3","4","5","6","7","8","9","10","11").selected("0").visible(() -> false);

   private final ColorPalette livePalette = new ColorPalette() {
      @Override
      public int mainGuiColor() {
         return Theme.this.getSurfaceBg();
      }

      @Override
      public int guiRectColor() {
         return Theme.this.getSurfaceCard();
      }

      @Override
      public int guiRectColor2() {
         return Theme.this.getSurfaceCardActive();
      }

      @Override
      public int rectColor() {
         return Theme.this.getSurfaceCard();
      }

      @Override
      public int rectDarkerColor() {
         return Theme.this.getSurfaceSidebar();
      }

      @Override
      public int textColor() {
         return 0xFFF4F4F7;
      }

      @Override
      public int descriptionColor() {
         return 0xFFA6A6B2;
      }

      @Override
      public int blurRectColor() {
         return Theme.this.getSurfaceBg();
      }

      @Override
      public int outlineColor() {
         return Theme.this.getSurfaceBorder();
      }

      @Override
      public int friendColor() {
         return 0xFF34D399;
      }

      @Override
      public String getName() {
         return Theme.this.preset.getSelected();
      }

      @Override
      public boolean isDark() {
         return true;
      }
   };

   public static Theme getInstance() {
      return Instance.get(Theme.class);
   }

   @SuppressWarnings("deprecation")
   public Theme() {
      super("module.theme.name", ModuleCategory.CLIENT, false);
      GroupSetting colorGroup = new GroupSetting("group.theme.colors.name", "group.theme.colors.desc", false)
         .settings(this.preset, this.primaryColor, this.secondaryColor, this.gradientMode, this.surface, this.fadeSpeed);
      this.setup(colorGroup, avatar);
      this.applyPreset(this.preset.getSelected());
   }

   public void applyPreset(String presetName) {
      if (presetName == null || "Custom".equals(presetName)) {
         return;
      }
      int[] pair = presetColors(presetName);
      this.primaryColor.setColor(pair[0]);
      this.secondaryColor.setColor(pair[0]);
   }

   public static int[] presetColors(String presetName) {
      int col = switch (presetName == null ? "" : presetName) {
         case "Red" -> 0xFFEF4444;
         case "Yellow" -> 0xFFEAB308;
         case "Green" -> 0xFF22C55E;
         case "Blue" -> 0xFF3B82F6;
         case "Cyan" -> 0xFF06B6D4;
         case "White" -> 0xFFF4F4F7;
         case "Pink" -> 0xFFE8A6BC;
         default -> 0xFF8B5CF6; // Purple
      };
      return new int[]{col, col};
   }

   public void setCustomAccentColor(int color) {
      this.preset.setSelected("Custom");
      this.primaryColor.setColor(color);
      this.secondaryColor.setColor(color);
   }

   public int getPrimaryColor() {
      if (!this.preset.isSelected("Custom")) {
         return presetColors(this.preset.getSelected())[0];
      }
      return this.primaryColor.getColor();
   }

   public int getSecondaryColor() {
      return this.getPrimaryColor();
   }

   public int[] getClientColors() {
      return new int[]{this.getPrimaryColor()};
   }

   public float getFadeSpeed() {
      return this.fadeSpeed.getValue();
   }

   public boolean isBlurEnabled() {
      return false;
   }

   public String getSurfaceStyle() {
      return "Black";
   }

   public int getSurfaceBg() {
      return 0xF00A0B0E;
   }

   public int getSurfaceSidebar() {
      return 0xF20B0C10;
   }

   public int getSurfaceCard() {
      return 0xEA121318;
   }

   public int getSurfaceCardActive() {
      return 0xF2191B22;
   }

   public int getSurfaceBorder() {
      return 0x22FFFFFF;
   }

   public int getSurfaceControl() {
      return 0xE6171920;
   }

   @Generated
   public ColorPalette getCurrentPalette() {
      return this.livePalette;
   }
}
