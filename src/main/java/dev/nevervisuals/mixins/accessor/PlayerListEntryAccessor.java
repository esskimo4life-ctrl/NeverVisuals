package dev.nevervisuals.mixins.accessor;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PlayerInfo.class)
public interface PlayerListEntryAccessor {
   @Accessor("profile")
   GameProfile getProfile();
}
