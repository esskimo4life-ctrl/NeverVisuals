package dev.nevervisuals.implement.features.modules.effects.killeffects;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

final class EffectAudio {
   private EffectAudio() {
   }

   static float distanceGain(Vec3 a, Vec3 b, double minDist, double maxDist) {
      return (float) Math.clamp(1.0 - (a.distanceTo(b) - minDist) / (maxDist - minDist), 0.0, 1.0);
   }

   static void playUi(SoundEvent sound, float volume) {
      playUi(sound, volume, 1.0F);
   }

   static void playUi(SoundEvent sound, float volume, float pitch) {
      if (sound != null && volume > 0.005F) {
         Minecraft mc = Minecraft.getInstance();
         if (mc == null || mc.getSoundManager() == null) {
            return;
         }
         float safeVol = Math.clamp(volume, 0.0F, 1.0F);
         float safePitch = Math.clamp(pitch, 0.1F, 2.5F);
         Runnable task = () -> mc.getSoundManager().play(
            new SimpleSoundInstance(
               sound.location(),
               SoundSource.MASTER,
               safeVol,
               safePitch,
               SoundInstance.createUnseededRandom(),
               false,
               0,
               SoundInstance.Attenuation.NONE,
               0.0,
               0.0,
               0.0,
               true
            )
         );
         if (mc.isSameThread()) {
            task.run();
         } else {
            mc.execute(task);
         }
      }
   }

   static void playSpatial(Vec3 origin, SoundEvent sound, float baseVolume, float gain, float pitch) {
      if (sound == null || baseVolume <= 0.0F || gain <= 0.0F) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      float distGain = 1.0F;
      if (mc != null && mc.gameRenderer != null && mc.gameRenderer.getMainCamera().isInitialized() && origin != null) {
         Vec3 cam = mc.gameRenderer.getMainCamera().position();
         distGain = 0.70F + 0.30F * distanceGain(cam, origin, 4.0, 42.0);
      }
      playUi(sound, baseVolume * gain * distGain, pitch);
   }
}
