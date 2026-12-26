package dev.nevervisuals.implement.features.modules.visuals;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.GameType;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.packet.PacketEvent;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.api.event.events.world.PlayerLeaveWorldEvent;
import dev.nevervisuals.base.util.render.TargetRenderer;
import dev.nevervisuals.implement.features.modules.effects.render.ParticleBatchRenderer;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.implement.menu.styled.UiIcons;

public class SeeInvisibles extends Module {
   private final SelectSetting style = new SelectSetting("setting.seeinvisibles.style.name", "setting.seeinvisibles.style.desc")
      .value("Кольцо", "Квадрат", "Призраки")
      .selected("Кольцо");

   private final Map<Integer, Long> deadEntities = new ConcurrentHashMap<>();

   public SeeInvisibles() {
      super("module.seeinvisibles.name", ModuleCategory.VISUALS);
      this.icon(UiIcons.SERVER_HOLYWORLD);
      this.setup(this.style);
   }

   @Override
   public void deactivate() {
      this.deadEntities.clear();
      super.deactivate();
   }

   @EventHandler
   public void onWorldJoin(PlayerJoinWorldEvent event) {
      this.deadEntities.clear();
   }

   @EventHandler
   public void onWorldLeave(PlayerLeaveWorldEvent event) {
      this.deadEntities.clear();
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (!this.isEnabled() || event.getType() != PacketEvent.Type.RECEIVE || mc.level == null) {
         return;
      }
      if (event.getPacket() instanceof ClientboundEntityEventPacket packet && packet.getEventId() == 3) {
         mc.execute(() -> {
            if (mc.level == null) return;
            Entity entity = packet.getEntity(mc.level);
            if (entity != null) {
               this.deadEntities.put(entity.getId(), System.currentTimeMillis() + 10_000L);
            }
         });
      } else if (event.getPacket() instanceof ClientboundRemoveEntitiesPacket packet) {
         for (int id : packet.getEntityIds()) {
            this.deadEntities.remove(id);
         }
      } else if (event.getPacket() instanceof ClientboundAddEntityPacket packet) {
         this.deadEntities.remove(packet.getId());
      }
   }

   public static boolean isHolyWorld() {
      ServerData server = mc.getCurrentServer();
      if (server == null || server.ip == null) {
         return false;
      }
      return matchesHost(server.ip);
   }

   static boolean matchesHost(String address) {
      String host = address.trim().toLowerCase(java.util.Locale.ROOT);
      int port = host.indexOf(':');
      if (port >= 0) {
         try {
            int number = Integer.parseInt(host.substring(port + 1));
            if (number < 1 || number > 65535) return false;
         } catch (NumberFormatException ignored) {
            return false;
         }
         host = host.substring(0, port);
      }
      if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
      return host.equals("holyworld.ru") || host.endsWith(".holyworld.ru")
         || host.equals("holyworld.me") || host.endsWith(".holyworld.me");
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (mc.level == null || mc.player == null || !isHolyWorld()) return;
      long now = System.currentTimeMillis();
      this.deadEntities.entrySet().removeIf(e -> e.getValue() <= now);
      TargetRender target = TargetRender.getInstance();
      if (!target.isEnabled()) {
         TargetRenderer.updateAnimations(target.getSpeedModifier());
      }
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent event) {
      if (mc.level == null || mc.player == null || !isHolyWorld()) return;

      long now = System.currentTimeMillis();
      var conn = mc.getConnection();
      TargetRender target = TargetRender.getInstance();
      float tickDelta = tickCounter.getGameTimeDeltaPartialTick(false);
      boolean needsFlush = false;
      for (var player : mc.level.players()) {
         if (player == mc.player
            || player.isRemoved()
            || !player.isAlive()
            || player.isDeadOrDying()
            || player.deathTime > 0
            || player.getHealth() <= 0.0F
            || player.getPose() == Pose.DYING
            || player.isSpectator()
            || !player.isInvisible()) {
            continue;
         }
         Long deadUntil = this.deadEntities.get(player.getId());
         if (deadUntil != null) {
            if (deadUntil > now) continue;
            this.deadEntities.remove(player.getId());
         }
         if (mc.level.getEntity(player.getId()) != player) {
            continue;
         }
         if (conn != null) {
            PlayerInfo info = conn.getPlayerInfo(player.getUUID());
            if (info == null || info.getGameMode() == GameType.SPECTATOR) {
               continue;
            }
         }

         float red = target.isRedEffectDisabled() ? 0.0F : Mth.clamp((player.hurtTime - tickDelta) / 10.0F, 0.0F, 1.0F);
         switch (this.style.getSelected()) {
            case "Квадрат" -> {
               TargetRenderer.drawSquare(player, 1.0F, red, target);
               needsFlush = true;
            }
            case "Призраки" -> {
               TargetRenderer.drawGhosts(player, 1.0F, red, target.getSpeedModifier(), target.getGhostsLength(),
                  target.getGhostsRadiusModifier(), target.getGhostsHeadSize(), target.getGhostsTailSize(),
                  target.getGhostsSubdivision(), target, false);
               needsFlush = true;
            }
            default -> TargetRenderer.drawCircle(event.getStack(), player, 1.0F, red, target);
         }
      }
      if (needsFlush) ParticleBatchRenderer.renderBatches();
   }
}
