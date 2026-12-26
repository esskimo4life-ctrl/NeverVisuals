package dev.nevervisuals.api.system.discord.callbacks;

import com.sun.jna.Callback;
import dev.nevervisuals.api.system.discord.utils.DiscordUser;

public interface ReadyCallback extends Callback {
   void apply(DiscordUser var1);
}
