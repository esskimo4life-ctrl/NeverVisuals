package dev.nevervisuals.mixins;

import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nevervisuals.implement.features.modules.world.Time;

@Mixin(EnvironmentAttributeProbe.class)
public class EnvironmentAttributeProbeMixin {
   @Inject(method = "getValue", at = @At("RETURN"), cancellable = true)
   @SuppressWarnings("unchecked")
   private <Value> void never$overrideEnvironmentAttribute(EnvironmentAttribute<Value> attribute, float partialTick, CallbackInfoReturnable<Value> cir) {
      Time time = Time.getInstance();
      if (time == null || !time.isEnabled()) {
         return;
      }

      float angleDegrees = (time.getTimeSetting().getValue() / 24.0F * 360.0F + 270.0F) % 360.0F;
      if (attribute == EnvironmentAttributes.SUN_ANGLE || attribute == EnvironmentAttributes.STAR_ANGLE) {
         cir.setReturnValue((Value)Float.valueOf(angleDegrees));
      } else if (attribute == EnvironmentAttributes.MOON_ANGLE) {
         cir.setReturnValue((Value)Float.valueOf((angleDegrees + 180.0F) % 360.0F));
      }
   }
}
