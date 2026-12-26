package dev.nevervisuals.api.feature.module;

import dev.nevervisuals.api.system.font.msdf.MsdfFont;

public interface Category {
   String getIdentifier();

   String getLocalizationKey();

   String getLocalizedName();

   default int getIconCodepoint() {
      return -1;
   }

   default MsdfFont getIconFont() {
      return null;
   }

   default boolean hasIcon() {
      return this.getIconCodepoint() >= 0;
   }

   default boolean isHidden() {
      return false;
   }
}
