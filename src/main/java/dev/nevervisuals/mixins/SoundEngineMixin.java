package dev.nevervisuals.mixins;

import java.util.Map;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.ChannelAccess.ChannelHandle;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundEngine.PlayResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nevervisuals.implement.features.modules.world.DynamicSurroundings;

@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
   @Shadow
   @Final
   private Map<SoundInstance, ChannelHandle> instanceToChannel;
   @Shadow
   @Final
   private ChannelAccess channelAccess;

   @Inject(method = "tickInGameSound", at = @At("RETURN"))
   private void never$dynamicSoundTick(CallbackInfo ci) {
      DynamicSurroundings ds = DynamicSurroundings.getInstance();
      if (ds != null) {
         ds.onSoundTick(this.instanceToChannel, this.channelAccess);
      }
   }

   @Inject(method = "play", at = @At("RETURN"))
   private void never$dynamicSoundPlay(SoundInstance soundInstance, CallbackInfoReturnable<PlayResult> cir) {
      DynamicSurroundings ds = DynamicSurroundings.getInstance();
      if (ds != null) {
         ds.onSoundStarted(soundInstance, this.instanceToChannel.get(soundInstance));
      }
   }
}
