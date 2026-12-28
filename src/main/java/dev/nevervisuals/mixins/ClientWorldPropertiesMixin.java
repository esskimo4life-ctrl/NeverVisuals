package dev.nevervisuals.mixins;

import net.minecraft.client.multiplayer.ClientLevel.ClientLevelData;
import net.minecraft.core.Holder;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.implement.features.modules.world.Time;

@Mixin(ClientLevelData.class)
public class ClientWorldPropertiesMixin implements QuickImports {
   @Inject(method = "getDayTime", at = @At("HEAD"), cancellable = true)
   public void setTimeOfDayHook(CallbackInfoReturnable<Long> cir) {
      var wt = dev.nevervisuals.implement.features.modules.world.WorldTheme.getInstance();
      if (wt != null && wt.isEnabled() && wt.overrideTime.isValue()) {
         cir.setReturnValue((long)wt.customTime.getInt());
         return;
      }
      Time time = Time.getInstance();
      if (time != null && time.isEnabled()) {
         cir.setReturnValue(time.getTimeSetting().getInt() * 1000L);
      }
   }
}
