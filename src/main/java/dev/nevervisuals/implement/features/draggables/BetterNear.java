package dev.nevervisuals.implement.features.draggables;

import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.feature.module.ModuleProvider;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.features.modules.cosmetics.FakePlayerEntity;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;

public final class BetterNear extends AbstractDraggable {
   private static final Identifier ARROW = Identifier.parse("textures/arrows/arrow_fill.png");
   private record Entry(Player entity, String name, double distance, String label, float bearing) {}
   private final ArrayList<Entry> players = new ArrayList<>();
   private String moreLabel = "";

   public BetterNear() {
      super("BetterNear", 8, 112, 110, 19, true);
      setNeverAnchor(true);
   }

   @Override
   public boolean visible() {
      return !players.isEmpty() || PlayerIntersectionUtil.isChatOrMenu(mc.screen);
   }

   private void refreshPlayers() {
      players.clear();
      moreLabel = "";
      if (mc.player == null || mc.level == null) return;
      var module = ModuleProvider.getInstance().get(dev.nevervisuals.implement.features.modules.hud.BetterNear.class);
      if (module == null || !module.isEnabled()) return;
      double radius = module.radius.getValue();
      double radiusSq = radius * radius;
      int limit = Math.max(1, module.maxPlayers.getInt());
      var conn = mc.getConnection();

      for (var player : mc.level.players()) {
         if (player == mc.player
            || player instanceof FakePlayerEntity
            || player.isRemoved()
            || player.isDeadOrDying()
            || player.deathTime > 0
            || player.getPose() == Pose.DYING
            || player.isSpectator()
            || player.isInvisible()
            || player.isInvisibleTo(mc.player)
            || player.hasEffect(MobEffects.INVISIBILITY)) {
            continue;
         }
         if (player.getUUID().version() == 2) {
            continue;
         }
         String name = player.getScoreboardName();
         if (name == null || name.isBlank() || name.indexOf('§') >= 0 || name.indexOf(' ') >= 0) {
            continue;
         }
         if (conn != null) {
            PlayerInfo info = conn.getPlayerInfo(player.getUUID());
            if (info != null && info.getGameMode() == GameType.SPECTATOR) {
               continue;
            }
         }
         double squared = mc.player.distanceToSqr(player);
         if (squared > radiusSq) continue;
         double distance = Math.sqrt(squared);
         long tenths = Math.round(distance * 10);
         double dx = player.getX() - mc.player.getX();
         double dz = player.getZ() - mc.player.getZ();
         float bearing = dx == 0 && dz == 0 ? Float.NaN : (float)Math.atan2(-dx, dz);
         players.add(new Entry(player, name, distance, tenths / 10 + "." + tenths % 10, bearing));
      }
      players.sort(Comparator.comparingDouble(Entry::distance).thenComparing(Entry::name));
      if (players.size() > limit) {
         moreLabel = (players.size() - limit) + " more...";
         players.subList(limit, players.size()).clear();
      }
   }

   @Override
   public void tick() {
      refreshPlayers();
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      var matrix = context.pose();
      var font = Fonts.getSize(14, Fonts.Type.INTER_DEFAULT);
      float width = 110;
      for (var row : players) width = Math.max(width, 36 + font.getStringWidth(row.name) + font.getStringWidth(row.label));
      setWidth((int)Math.ceil(width));
      int rows = players.size() + (moreLabel.isEmpty() ? 0 : 1);
      setHeight(rows == 0 ? 19 : 27 + 15 * rows);
      HudStyleRenderer.drawList(matrix, getX(), getY(), width, getHeight(), "Better Near", UiIcons.HUD_USER);
      float yaw = (float)Math.toRadians(mc.gameRenderer.getMainCamera().yRot());
      float y = getY() + 23;
      for (var row : players) {
         float bearing = row.bearing;
         if (mc.player != null && row.entity != null && !row.entity.isRemoved()) {
            double dx = row.entity.getX() - mc.player.getX();
            double dz = row.entity.getZ() - mc.player.getZ();
            bearing = dx == 0 && dz == 0 ? Float.NaN : (float)Math.atan2(-dx, dz);
         }
         if (Float.isFinite(bearing)) {
            matrix.pushMatrix();
            matrix.translate(getX() + 11F, y + 7.5F);
            matrix.rotate(bearing - yaw);
            HudStyleRenderer.drawIcon(matrix, ARROW, -5, -5, 10, 10, HudStyleRenderer.getAccentColor());
            matrix.popMatrix();
         }
         font.drawLeftInRow(matrix, row.name, getX() + 21, y, 15, HudStyleRenderer.getTextColor());
         font.drawLeftInRow(matrix, row.label, getX() + width - 7 - font.getStringWidth(row.label), y, 15, 0xFFB7ADB2);
         y += 15;
      }
      if (!moreLabel.isEmpty()) {
         font.drawCenteredInRow(matrix, moreLabel, getX(), y, width, 15, 0xFFB7ADB2);
      }
   }
}
