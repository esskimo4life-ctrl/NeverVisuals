package dev.nevervisuals.base.util.sound;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.EXTEfx;
import dev.nevervisuals.base.util.logger.LoggerUtil;

public final class SoundEffectsProcessor {
   private static boolean failureReported;
   private static int slot;
   private static SoundEffectsProcessor.ReverbValues appliedReverb;
   private static int effect;
   private static long context;
   private static final Map<Integer, Integer> LOWPASS = new HashMap<>();
   private static boolean unsupported;
   private static final Set<Integer> ATTACHED = new HashSet<>();

   private SoundEffectsProcessor() {
   }

   public static void apply(int source, SoundEffectsProcessor.SourceValues sourceValues, SoundEffectsProcessor.ReverbValues reverbValues) {
      if (source <= 0 || !ready()) {
         return;
      }
      try {
         if (sourceValues.bypass() || (sourceValues.gain() >= 0.9999F && sourceValues.gainHF() >= 0.9999F && !sourceValues.reverb())) {
            detach(source);
            return;
         }
         if (!applyOnce(source, sourceValues, reverbValues)) {
            release();
            if (!applyOnce(source, sourceValues, reverbValues)) {
               if (!failureReported) {
                  failureReported = true;
                  LoggerUtil.warn("DynamicSurroundings: OpenAL EFX failed; keeping vanilla sound");
               }
               unsupported = true;
            }
         }
      } catch (Throwable t) {
         unsupported = true;
      }
   }

   public static void release() {
      try {
         if (ALC10.alcGetCurrentContext() == context && context != 0L) {
            for (int source : ATTACHED) {
               AL10.alSourcei(source, EXTEfx.AL_DIRECT_FILTER, 0);
               AL11.alSource3i(source, EXTEfx.AL_AUXILIARY_SEND_FILTER, 0, 0, 0);
            }
            ATTACHED.clear();
            AL10.alGetError();

            for (int filter : LOWPASS.values()) {
               if (filter > 0) {
                  EXTEfx.alDeleteFilters(filter);
               }
            }
            LOWPASS.clear();

            if (slot > 0) {
               EXTEfx.alAuxiliaryEffectSloti(slot, EXTEfx.AL_EFFECTSLOT_EFFECT, 0);
               EXTEfx.alDeleteAuxiliaryEffectSlots(slot);
            }
            if (effect > 0) {
               EXTEfx.alDeleteEffects(effect);
            }
            slot = 0;
            effect = 0;
            appliedReverb = null;
            AL10.alGetError();
            return;
         }
      } catch (Throwable ignored) {
      }
      LOWPASS.clear();
      ATTACHED.clear();
      slot = 0;
      effect = 0;
      appliedReverb = null;
   }

   public static void prune(Set<Integer> activeSources) {
      if (!ready()) {
         return;
      }
      try {
         ATTACHED.retainAll(activeSources);
         for (int source : new HashSet<>(LOWPASS.keySet())) {
            if (!activeSources.contains(source)) {
               ATTACHED.remove(source);
               Integer filter = LOWPASS.remove(source);
               if (filter != null && filter > 0) {
                  EXTEfx.alDeleteFilters(filter);
               }
            }
         }
      } catch (Throwable ignored) {
      }
   }

   private static boolean applyOnce(int source, SoundEffectsProcessor.SourceValues sourceValues, SoundEffectsProcessor.ReverbValues reverbValues) {
      int filter = 0;
      if (sourceValues.gain() < 0.9999F || sourceValues.gainHF() < 0.9999F) {
         filter = LOWPASS.computeIfAbsent(source, k -> {
            int f = EXTEfx.alGenFilters();
            if (f > 0) {
               EXTEfx.alFilteri(f, EXTEfx.AL_FILTER_TYPE, EXTEfx.AL_FILTER_LOWPASS);
            }
            return f;
         });
         if (filter <= 0) {
            return false;
         }
         EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAIN, clamp(sourceValues.gain(), 0.0F, 1.0F));
         EXTEfx.alFilterf(filter, EXTEfx.AL_LOWPASS_GAINHF, clamp(sourceValues.gainHF(), 0.0F, 1.0F));
      }

      if (sourceValues.reverb() && !configureReverb(reverbValues)) {
         return false;
      }

      AL10.alSourcei(source, EXTEfx.AL_DIRECT_FILTER, filter);
      AL11.alSource3i(source, EXTEfx.AL_AUXILIARY_SEND_FILTER, sourceValues.reverb() ? slot : 0, 0, filter);
      boolean ok = AL10.alGetError() == 0;
      if (ok) {
         ATTACHED.add(source);
      }
      return ok;
   }

   private static boolean configureReverb(SoundEffectsProcessor.ReverbValues rv) {
      if (!rv.enabled()) {
         return false;
      }
      if (effect == 0 || slot == 0) {
         effect = EXTEfx.alGenEffects();
         slot = EXTEfx.alGenAuxiliaryEffectSlots();
         if (effect <= 0 || slot <= 0) {
            return false;
         }
         appliedReverb = null;
      }
      if (rv.equals(appliedReverb)) {
         return true;
      }

      EXTEfx.alAuxiliaryEffectSlotf(slot, EXTEfx.AL_EFFECTSLOT_GAIN, 0.0F);
      EXTEfx.alEffecti(effect, EXTEfx.AL_EFFECT_TYPE, EXTEfx.AL_EFFECT_REVERB);
      EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_DENSITY, clamp(rv.density(), 0.0F, 1.0F));
      EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_DIFFUSION, clamp(rv.diffusion(), 0.0F, 1.0F));
      EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_GAIN, clamp(rv.gain(), 0.0F, 1.0F));
      EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_GAINHF, clamp(rv.gainHF(), 0.0F, 1.0F));
      EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_DECAY_TIME, clamp(rv.decayTime(), 0.1F, 20.0F));
      EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_DECAY_HFRATIO, clamp(rv.decayHFRatio(), 0.1F, 2.0F));
      EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_REFLECTIONS_GAIN, clamp(rv.reflectionsGain(), 0.0F, 3.16F));
      EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_REFLECTIONS_DELAY, clamp(rv.reflectionsDelay(), 0.0F, 0.3F));
      EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_LATE_REVERB_GAIN, clamp(rv.lateGain(), 0.0F, 10.0F));
      EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_LATE_REVERB_DELAY, clamp(rv.lateDelay(), 0.0F, 0.1F));
      EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_AIR_ABSORPTION_GAINHF, clamp(rv.airAbsorptionHF(), 0.892F, 1.0F));
      EXTEfx.alEffectf(effect, EXTEfx.AL_REVERB_ROOM_ROLLOFF_FACTOR, 0.0F);
      EXTEfx.alEffecti(effect, EXTEfx.AL_REVERB_DECAY_HFLIMIT, 1);
      EXTEfx.alAuxiliaryEffectSloti(slot, EXTEfx.AL_EFFECTSLOT_EFFECT, effect);
      EXTEfx.alAuxiliaryEffectSlotf(slot, EXTEfx.AL_EFFECTSLOT_GAIN, 1.0F);
      if (AL10.alGetError() != 0) {
         return false;
      }

      appliedReverb = rv;
      return true;
   }

   public static void detach(int source) {
      if (source <= 0 || !ready()) {
         return;
      }
      try {
         AL10.alSourcei(source, EXTEfx.AL_DIRECT_FILTER, 0);
         AL11.alSource3i(source, EXTEfx.AL_AUXILIARY_SEND_FILTER, 0, 0, 0);
         AL10.alGetError();
         ATTACHED.remove(source);
      } catch (Throwable ignored) {
      }
   }

   private static float clamp(float val, float min, float max) {
      return Math.max(min, Math.min(max, val));
   }

   private static boolean ready() {
      try {
         long current = ALC10.alcGetCurrentContext();
         if (current == 0L) {
            return false;
         }
         if (current != context) {
            LOWPASS.clear();
            ATTACHED.clear();
            slot = 0;
            effect = 0;
            appliedReverb = null;
            context = current;
            unsupported = false;
            failureReported = false;
            long device = ALC10.alcGetContextsDevice(current);
            if (device == 0L || !ALC10.alcIsExtensionPresent(device, "ALC_EXT_EFX")) {
               unsupported = true;
               LoggerUtil.warn("DynamicSurroundings: audio device does not support OpenAL EFX; keeping vanilla sound");
            }
         }
         return !unsupported;
      } catch (Throwable t) {
         unsupported = true;
         return false;
      }
   }

   public record ReverbValues(
      boolean enabled,
      float density,
      float diffusion,
      float gain,
      float gainHF,
      float decayTime,
      float decayHFRatio,
      float reflectionsGain,
      float reflectionsDelay,
      float lateGain,
      float lateDelay,
      float airAbsorptionHF
   ) {
      public static SoundEffectsProcessor.ReverbValues off() {
         return new SoundEffectsProcessor.ReverbValues(false, 0.2F, 0.6F, 0.15F, 0.8F, 0.1F, 0.7F, 0.0F, 0.0F, 0.0F, 0.0F, 0.99F);
      }
   }

   public record SourceValues(float gain, float gainHF, boolean reverb, boolean bypass) {
   }
}
