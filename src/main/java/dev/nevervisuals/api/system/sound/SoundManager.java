package dev.nevervisuals.api.system.sound;

import lombok.Generated;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import dev.nevervisuals.base.QuickImports;

public final class SoundManager implements QuickImports {
   public static SoundEvent OPEN_GUI = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:gui_open"));
   public static SoundEvent CLOSE_GUI = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:gui_close"));
   public static SoundEvent ENABLE_MODULE = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:module_enable"));
   public static SoundEvent DISABLE_MODULE = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:module_disable"));
   public static SoundEvent TURN_ON = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:turn_on_click"));
   public static SoundEvent TURN_OFF = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:turn_off_click"));
   public static SoundEvent CLICK = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:click"));
   public static SoundEvent CHANGE_CATEGORY = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:change_category"));
   public static SoundEvent SLIDER_STEP = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:slider_step"));
   public static SoundEvent TRINKET_8BIT = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:8bit"));
   public static SoundEvent TRINKET_GLASS = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:glass"));
   public static SoundEvent TRINKET_DRUM_BASS = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:drum_bass"));
   public static SoundEvent TRINKET_AIMBOOSTER = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:aimbooster_hit"));
   public static SoundEvent TRINKET_PLASTIC = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:plastic_ball"));
   public static SoundEvent TRINKET_BLIP = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:blip"));
   public static SoundEvent TRINKET_POP = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:pop"));
   public static SoundEvent TRINKET_BELL = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:bell"));
   public static SoundEvent TRINKET_BONK = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:bonk"));
   public static SoundEvent TRINKET_BUBBLE = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:bubble"));
   public static SoundEvent TRINKET_GET = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:get"));
   public static SoundEvent TRINKET_MAGIC_POK = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:magic_pok"));
   public static SoundEvent TRINKET_OFF = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:off"));
   public static SoundEvent TRINKET_ON = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:on"));
   public static SoundEvent TRINKET_SQUISH = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:squish"));
   public static SoundEvent KILL_ABMISS = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:kill_sounds/abmiss"));
   public static SoundEvent KILL_CRITOW = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:kill_sounds/critow"));
   public static SoundEvent KILL_FINAL_BLINK = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:kill_sounds/final_blink"));
   public static SoundEvent KILL_FINAL_POK = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:kill_sounds/final_pok"));
   public static SoundEvent KILL_NEPTUNE = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:kill_sounds/neptune"));
   public static SoundEvent KILL_RUST_HEADSHOT = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:kill_sounds/rust_headshot"));
   public static SoundEvent KILL_WHII = SoundEvent.createVariableRangeEvent(Identifier.parse("minecraft:kill_sounds/whii"));
   public static SoundEvent KILL_PRISON_CLOSE = SoundEvent.createVariableRangeEvent(Identifier.parse("nevervisuals:kill_prison_close"));
   public static SoundEvent KILL_PRISON_OPEN = SoundEvent.createVariableRangeEvent(Identifier.parse("nevervisuals:kill_prison_open"));
   public static SoundEvent KILL_SEVER = SoundEvent.createVariableRangeEvent(Identifier.parse("nevervisuals:kill_sever"));
   public static SoundEvent KILL_SHAHED_LEFT = SoundEvent.createVariableRangeEvent(Identifier.parse("nevervisuals:kill_shahed_left"));
   public static SoundEvent KILL_SHAHED_RIGHT = SoundEvent.createVariableRangeEvent(Identifier.parse("nevervisuals:kill_shahed_right"));

   public static void init() {
      Registry.register(BuiltInRegistries.SOUND_EVENT, OPEN_GUI.location(), OPEN_GUI);
      Registry.register(BuiltInRegistries.SOUND_EVENT, CLOSE_GUI.location(), CLOSE_GUI);
      Registry.register(BuiltInRegistries.SOUND_EVENT, ENABLE_MODULE.location(), ENABLE_MODULE);
      Registry.register(BuiltInRegistries.SOUND_EVENT, DISABLE_MODULE.location(), DISABLE_MODULE);
      Registry.register(BuiltInRegistries.SOUND_EVENT, TURN_ON.location(), TURN_ON);
      Registry.register(BuiltInRegistries.SOUND_EVENT, TURN_OFF.location(), TURN_OFF);
      Registry.register(BuiltInRegistries.SOUND_EVENT, CLICK.location(), CLICK);
      Registry.register(BuiltInRegistries.SOUND_EVENT, CHANGE_CATEGORY.location(), CHANGE_CATEGORY);
      Registry.register(BuiltInRegistries.SOUND_EVENT, SLIDER_STEP.location(), SLIDER_STEP);
      Registry.register(BuiltInRegistries.SOUND_EVENT, TRINKET_8BIT.location(), TRINKET_8BIT);
      Registry.register(BuiltInRegistries.SOUND_EVENT, TRINKET_GLASS.location(), TRINKET_GLASS);
      Registry.register(BuiltInRegistries.SOUND_EVENT, TRINKET_DRUM_BASS.location(), TRINKET_DRUM_BASS);
      Registry.register(BuiltInRegistries.SOUND_EVENT, TRINKET_AIMBOOSTER.location(), TRINKET_AIMBOOSTER);
      Registry.register(BuiltInRegistries.SOUND_EVENT, TRINKET_PLASTIC.location(), TRINKET_PLASTIC);
      Registry.register(BuiltInRegistries.SOUND_EVENT, TRINKET_BLIP.location(), TRINKET_BLIP);
      Registry.register(BuiltInRegistries.SOUND_EVENT, TRINKET_POP.location(), TRINKET_POP);
      Registry.register(BuiltInRegistries.SOUND_EVENT, TRINKET_BELL.location(), TRINKET_BELL);
      Registry.register(BuiltInRegistries.SOUND_EVENT, TRINKET_BONK.location(), TRINKET_BONK);
      Registry.register(BuiltInRegistries.SOUND_EVENT, TRINKET_BUBBLE.location(), TRINKET_BUBBLE);
      Registry.register(BuiltInRegistries.SOUND_EVENT, TRINKET_GET.location(), TRINKET_GET);
      Registry.register(BuiltInRegistries.SOUND_EVENT, TRINKET_MAGIC_POK.location(), TRINKET_MAGIC_POK);
      Registry.register(BuiltInRegistries.SOUND_EVENT, TRINKET_OFF.location(), TRINKET_OFF);
      Registry.register(BuiltInRegistries.SOUND_EVENT, TRINKET_ON.location(), TRINKET_ON);
      Registry.register(BuiltInRegistries.SOUND_EVENT, TRINKET_SQUISH.location(), TRINKET_SQUISH);
      Registry.register(BuiltInRegistries.SOUND_EVENT, KILL_ABMISS.location(), KILL_ABMISS);
      Registry.register(BuiltInRegistries.SOUND_EVENT, KILL_CRITOW.location(), KILL_CRITOW);
      Registry.register(BuiltInRegistries.SOUND_EVENT, KILL_FINAL_BLINK.location(), KILL_FINAL_BLINK);
      Registry.register(BuiltInRegistries.SOUND_EVENT, KILL_FINAL_POK.location(), KILL_FINAL_POK);
      Registry.register(BuiltInRegistries.SOUND_EVENT, KILL_NEPTUNE.location(), KILL_NEPTUNE);
      Registry.register(BuiltInRegistries.SOUND_EVENT, KILL_RUST_HEADSHOT.location(), KILL_RUST_HEADSHOT);
      Registry.register(BuiltInRegistries.SOUND_EVENT, KILL_WHII.location(), KILL_WHII);
      Registry.register(BuiltInRegistries.SOUND_EVENT, KILL_PRISON_CLOSE.location(), KILL_PRISON_CLOSE);
      Registry.register(BuiltInRegistries.SOUND_EVENT, KILL_PRISON_OPEN.location(), KILL_PRISON_OPEN);
      Registry.register(BuiltInRegistries.SOUND_EVENT, KILL_SEVER.location(), KILL_SEVER);
      Registry.register(BuiltInRegistries.SOUND_EVENT, KILL_SHAHED_LEFT.location(), KILL_SHAHED_LEFT);
      Registry.register(BuiltInRegistries.SOUND_EVENT, KILL_SHAHED_RIGHT.location(), KILL_SHAHED_RIGHT);
   }

   public static void playSound(SoundEvent sound) {
      playSound(sound, 1.0F, 1.0F);
   }

   public static void playSound(SoundEvent sound, float volume, float pitch) {
      if (mc != null && sound != null && mc.getSoundManager() != null) {
         float safeVolume = Math.max(0.0F, Math.min(1.0F, volume));
         float safePitch = Math.max(0.01F, pitch);
         Runnable playback = () -> mc.getSoundManager().play(
            new SimpleSoundInstance(
               sound.location(),
               SoundSource.MASTER,
               safeVolume,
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
            playback.run();
         } else {
            mc.execute(playback);
         }
      }
   }

   @Generated
   private SoundManager() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
