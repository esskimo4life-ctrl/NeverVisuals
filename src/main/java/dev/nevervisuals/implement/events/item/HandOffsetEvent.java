package dev.nevervisuals.implement.events.item;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

@Deprecated
public class HandOffsetEvent extends dev.nevervisuals.api.event.events.item.HandOffsetEvent {
   public HandOffsetEvent(PoseStack matrices, ItemStack stack, InteractionHand hand) {
      super(matrices, stack, hand);
   }
}
