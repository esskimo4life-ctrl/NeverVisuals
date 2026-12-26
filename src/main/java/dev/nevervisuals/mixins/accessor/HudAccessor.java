package dev.nevervisuals.mixins.accessor;

import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Gui.class)
public interface HudAccessor {
   @Accessor("toolHighlightTimer")
   int getToolHighlightTimer();

   @Accessor("lastToolHighlight")
   ItemStack getLastToolHighlight();

   @Accessor("overlayMessageTime")
   int getOverlayMessageTime();

   @Accessor("overlayMessageString")
   Component getOverlayMessageString();
}
