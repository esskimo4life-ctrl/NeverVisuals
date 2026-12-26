package dev.nevervisuals.implement.features.modules.effects.killeffects;

import java.util.Arrays;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

final class ShahedScar {
   private static int nextId = Integer.MIN_VALUE;
   private final List<ShahedGround.Contact> contacts;
   private final int firstId;
   private final int[] stages;

   ShahedScar(List<ShahedGround.Contact> contacts) {
      this.contacts = contacts;
      this.firstId = nextId;
      nextId += contacts.size();
      this.stages = new int[contacts.size()];
      Arrays.fill(this.stages, -1);
   }

   void tick(ClientLevel world, double postImpactSec) {
      float fade = (float) ShahedTiming.smooth(7.4, 8.7, postImpactSec);
      double radius = 4.8 * ShahedTiming.smooth(0.0, 0.5, postImpactSec + 0.05);
      for (int i = 0; i < this.contacts.size(); i++) {
         ShahedGround.Contact contact = this.contacts.get(i);
         BlockPos pos = contact.block();
         if (this.stages[i] < 0 && contact.distance() > radius) {
            continue;
         }
         int stage = (fade >= 1.0F || world.getBlockState(pos) != contact.state())
            ? -1
            : (int) Math.ceil(contact.stage() * (1.0F - fade));
         if (this.stages[i] == stage) {
            continue;
         }
         world.destroyBlockProgress(this.firstId + i, pos, stage);
         this.stages[i] = stage;
      }
   }

   void clear(ClientLevel world) {
      for (int i = 0; i < this.contacts.size(); i++) {
         if (this.stages[i] == -1) {
            continue;
         }
         world.destroyBlockProgress(this.firstId + i, this.contacts.get(i).block(), -1);
         this.stages[i] = -1;
      }
   }
}
