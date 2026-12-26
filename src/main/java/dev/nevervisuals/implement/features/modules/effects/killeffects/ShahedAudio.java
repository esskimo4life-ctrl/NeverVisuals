package dev.nevervisuals.implement.features.modules.effects.killeffects;

import java.util.List;
import java.util.Random;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

final class ShahedAudio {
   private final float volume;
   private final float flybyGain;
   private final List<Contact> contacts;
   private int nextContact = 0;

   ShahedAudio(Vec3 origin, Vec3 listenerPos, List<ShahedFragment.Path> debris, float volume) {
      this.volume = volume;
      this.flybyGain = 0.35F + 0.65F * EffectAudio.distanceGain(listenerPos, origin, 16.0, 90.0);
      this.contacts = volume <= 0.0F
         ? List.of()
         : ShahedFragment.contacts(debris).stream().map(c -> {
            ShahedDebris.Contact hit = c.hit();
            return new Contact(hit.time(), c.piece(), origin.add(hit.point()), (float) Math.clamp(hit.speed() / 12.0, 0.0, 1.0));
         }).toList();
   }

   void flyby(SoundEvent sound) {
      EffectAudio.playUi(sound, this.volume * this.flybyGain);
   }

   void tick(ClientLevel world, double postImpactSec, Random random) {
      while (this.nextContact < this.contacts.size() && this.contacts.get(this.nextContact).time <= postImpactSec) {
         this.impact(world, this.contacts.get(this.nextContact++), random);
      }
   }

   private void impact(ClientLevel world, Contact contact, Random random) {
      boolean isPiece3 = contact.piece == 3;
      boolean isPiece4Plus = contact.piece >= ShahedMesh.FIRST_SHARD;
      SoundEvent sound = isPiece3
         ? SoundEvents.IRON_GOLEM_HURT
         : (isPiece4Plus ? SoundEvents.NETHERITE_BLOCK_BREAK : SoundEvents.ANVIL_LAND);
      float gain = (isPiece3 || isPiece4Plus ? 0.35F : 0.7F) * (0.3F + 0.7F * contact.strength);
      float pitch = isPiece3
         ? 0.6F
         : (isPiece4Plus ? 1.3F + 0.3F * random.nextFloat() : 0.8F + 0.2F * random.nextFloat());
      Vec3 p = contact.position;
      EffectAudio.playSpatial(p, sound, this.volume, gain, pitch);
   }

   private record Contact(double time, int piece, Vec3 position, float strength) {
   }
}
