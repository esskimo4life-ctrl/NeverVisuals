package dev.nevervisuals.base.util.world;

import java.util.Objects;
import lombok.Generated;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.util.Mth;
import dev.nevervisuals.api.event.events.packet.PacketEvent;
import dev.nevervisuals.base.QuickImports;

public final class ServerUtil implements QuickImports {
   public static String server = "Vanilla";
   public static float TPS = 20.0F;
   public static long timestamp;

   public static void packet(PacketEvent e) {
      if (Objects.requireNonNull(e.getPacket()) instanceof ClientboundSetTimePacket) {
         long nanoTime = System.nanoTime();
         float maxTPS = 20.0F;
         float rawTPS = maxTPS * (1.0E9F / (float)(nanoTime - timestamp));
         TPS = Mth.clamp(rawTPS, 0.0F, maxTPS);
         timestamp = nanoTime;
      }
   }

   @Generated
   private ServerUtil() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
