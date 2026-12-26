package dev.nevervisuals.api.event.events.block;

import lombok.Generated;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import dev.nevervisuals.api.event.events.callables.EventCancellable;

public class BlockInteractEvent extends EventCancellable {
   private final BlockPos blockPos;
   private final Direction side;
   private final InteractionHand hand;
   private final BlockHitResult hitResult;

   public BlockInteractEvent(BlockPos blockPos, Direction side, InteractionHand hand, BlockHitResult hitResult) {
      this.blockPos = blockPos;
      this.side = side;
      this.hand = hand;
      this.hitResult = hitResult;
   }

   @Generated
   public BlockPos getBlockPos() {
      return this.blockPos;
   }

   @Generated
   public Direction getSide() {
      return this.side;
   }

   @Generated
   public InteractionHand getHand() {
      return this.hand;
   }

   @Generated
   public BlockHitResult getHitResult() {
      return this.hitResult;
   }
}
