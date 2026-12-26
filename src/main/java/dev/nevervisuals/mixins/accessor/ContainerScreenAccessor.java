package dev.nevervisuals.mixins.accessor;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
   @Accessor("hoveredSlot")
   Slot never$getHoveredSlot();

   @Accessor("leftPos")
   int never$getLeftPos();

   @Accessor("topPos")
   int never$getTopPos();

   @Accessor("imageWidth")
   int never$getImageWidth();

   @Accessor("imageHeight")
   int never$getImageHeight();
}
