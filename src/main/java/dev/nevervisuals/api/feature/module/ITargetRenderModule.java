package dev.nevervisuals.api.feature.module;

import net.minecraft.resources.Identifier;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;

public interface ITargetRenderModule {
   int[] getCustomColors();

   boolean isOptimalAim();

   boolean isStaticMode();

   float getLegacySize();

   Identifier getGhostTexture();

   Identifier getLegacyTexture();

   SelectSetting getGhostsBlend();

   SelectSetting getGhostsTrajectory();

   ValueSetting getGhostsCount();

   float getCrystalsDistance();

   float getCrystalsSize();

   boolean isCrystalsGlow();

   float getCrystalsGlowSize();

   boolean isCrystalsHorizontal();

   default String getCircleStyle() {
      return "Wave";
   }

   default int getSoulsCount() {
      return 4;
   }

   default float getSoulsSize() {
      return 1.0F;
   }

   default float getSoulsSpeed() {
      return 1.0F;
   }

   default float getSoulsTrail() {
      return 1.0F;
   }

   default float getSpeedModifier() {
      return 1.0F;
   }

   default float getChainSpeed() {
      return 1.0F;
   }

   default float getLightningWidth() {
      return 1.0F;
   }

   default float getLightningSpeed() {
      return 1.0F;
   }

   default int getDotsCount() {
      return 22;
   }

   default float getDotsRadius() {
      return 0.85F;
   }

   default float getDotsSpeed() {
      return 1.8F;
   }

   default float getDotsSize() {
      return 0.22F;
   }
}
