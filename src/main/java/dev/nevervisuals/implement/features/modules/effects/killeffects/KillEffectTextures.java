package dev.nevervisuals.implement.features.modules.effects.killeffects;

import net.minecraft.resources.Identifier;

final class KillEffectTextures {
   static final Identifier ICE_CRYSTAL = id("ice_crystal.png");
   static final Identifier FROST_GROUND = id("frost_ground.png");
   static final Identifier PIANO_WOOD = id("piano_wood.png");
   static final Identifier PIANO_KEYS = id("piano_keys.png");
   static final Identifier SCORCHED_GROUND = id("scorched_ground.png");
   static final Identifier ACCRETION_DISK = id("accretion_disk.png");
   static final Identifier FLAME_PLUME = id("flame_plume.png");
   static final Identifier SHOCKWAVE_RING = id("shockwave_ring.png");
   static final Identifier SPIRIT_WINGS = id("spirit_wings.png");
   static final Identifier SPIRIT_HALO = id("spirit_halo.png");

   private KillEffectTextures() {
   }

   private static Identifier id(String name) {
      return Identifier.fromNamespaceAndPath("nevervisuals", "textures/effect/" + name);
   }
}
