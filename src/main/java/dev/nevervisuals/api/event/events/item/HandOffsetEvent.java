package dev.nevervisuals.api.event.events.item;

import com.mojang.blaze3d.vertex.PoseStack;
import lombok.Generated;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import dev.nevervisuals.api.event.events.Event;

public class HandOffsetEvent implements Event {
   private PoseStack matrices;
   private ItemStack stack;
   private InteractionHand hand;

   @Generated
   public HandOffsetEvent(PoseStack matrices, ItemStack stack, InteractionHand hand) {
      this.matrices = matrices;
      this.stack = stack;
      this.hand = hand;
   }

   @Generated
   public PoseStack getMatrices() {
      return this.matrices;
   }

   @Generated
   public ItemStack getStack() {
      return this.stack;
   }

   @Generated
   public InteractionHand getHand() {
      return this.hand;
   }

   @Generated
   public void setMatrices(PoseStack matrices) {
      this.matrices = matrices;
   }

   @Generated
   public void setStack(ItemStack stack) {
      this.stack = stack;
   }

   @Generated
   public void setHand(InteractionHand hand) {
      this.hand = hand;
   }
}
