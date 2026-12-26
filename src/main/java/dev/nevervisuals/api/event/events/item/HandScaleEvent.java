package dev.nevervisuals.api.event.events.item;

import com.mojang.blaze3d.vertex.PoseStack;
import lombok.Generated;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import dev.nevervisuals.api.event.events.Event;

public class HandScaleEvent implements Event {
   private final PoseStack matrices;
   private final ItemStack stack;
   private final InteractionHand hand;
   private float scale = 1.0F;

   public HandScaleEvent(PoseStack matrices, ItemStack stack, InteractionHand hand) {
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
   public float getScale() {
      return this.scale;
   }

   @Generated
   public void setScale(float scale) {
      this.scale = scale;
   }
}
