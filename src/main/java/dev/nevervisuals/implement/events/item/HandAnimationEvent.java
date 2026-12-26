package dev.nevervisuals.implement.events.item;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.InteractionHand;

@Deprecated
public class HandAnimationEvent extends dev.nevervisuals.api.event.events.item.HandAnimationEvent {
   public HandAnimationEvent(PoseStack matrices, InteractionHand hand, float swingProgress) {
      super(matrices, hand, swingProgress);
   }
}
