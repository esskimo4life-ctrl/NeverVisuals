package dev.nevervisuals.base.trait;

import dev.nevervisuals.api.feature.module.setting.Setting;

@FunctionalInterface
public interface Setupable {
   void setup(Setting... var1);
}
