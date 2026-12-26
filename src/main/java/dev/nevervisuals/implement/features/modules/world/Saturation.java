package dev.nevervisuals.implement.features.modules.world;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;

public final class Saturation extends Module {
   public static Saturation instance;
   public final ValueSetting amount=new ValueSetting("Насыщенность", "100% — исходные цвета").setValue(150).range(0,250);
   public final ValueSetting vibrance=new ValueSetting("Сочность", "Усиление приглушённых цветов").setValue(30).range(0,100);
   public final ValueSetting brightness=new ValueSetting("Яркость", "Осветление и затемнение").setValue(20).range(-100,100);
   public final BooleanSetting full=new BooleanSetting("Весь экран", "Применять фильтр и к интерфейсу").setValue(false);

   public Saturation() {
      super("module.saturation.name", ModuleCategory.WORLD);
      setup(amount,vibrance,brightness,full);
      instance=this;
   }
}
