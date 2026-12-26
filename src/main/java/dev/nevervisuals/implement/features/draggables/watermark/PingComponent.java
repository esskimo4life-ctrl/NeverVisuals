package dev.nevervisuals.implement.features.draggables.watermark;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;

public class PingComponent implements WatermarkComponent, QuickImports {
   private int ping = 0;
   private float smoothedWidth = 0.0F;

   @Override
   public void tick() {
      if (mc.player != null && mc.getConnection() != null) {
         ClientPacketListener networkHandler = mc.getConnection();
         PlayerInfo playerEntry = networkHandler.getPlayerInfo(mc.player.getUUID());
         if (playerEntry != null) {
            this.ping = playerEntry.getLatency();
         }
      }
   }

   @Override
   public float render(Object matrix, float x, float y, float height, FontRenderer font) {
      String pingText = this.ping + " ms";
      float iconSize = 8.0F;
      float iconOffset = this.shouldShowIcons() ? iconSize + 2.0F : 0.0F;
      float yIconOffset = 4.0F;
      float xIconOffset = -1.0F;
      if (this.shouldShowIcons()) {
         image.setIcon(61452).render(ShapeProperties.create(matrix, x + xIconOffset, y + yIconOffset, iconSize, iconSize).color(this.getIconColor()).build());
      }

      font.drawString(matrix, pingText, x + iconOffset, y + 6.5F, ColorUtil.getText());
      return iconOffset + font.getStringWidth(pingText);
   }

   @Override
   public float getWidth(FontRenderer font, float height) {
      int digitCount = String.valueOf(this.ping).length();
      String widestPing = "8".repeat(digitCount) + " ms";
      float iconSize = 8.0F;
      float iconOffset = this.shouldShowIcons() ? iconSize + 2.0F : 0.0F;
      return iconOffset + font.getStringWidth(widestPing);
   }

   @Override
   public float getSmoothedWidth(FontRenderer font, float height) {
      return this.getWidth(font, height);
   }

   @Override
   public String getName() {
      return "Ping";
   }
}
