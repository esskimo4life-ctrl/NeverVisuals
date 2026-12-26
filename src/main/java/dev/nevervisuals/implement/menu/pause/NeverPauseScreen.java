package dev.nevervisuals.implement.menu.pause;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ShareToLanScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.api.system.sound.SoundManager;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.render.compat.GuiRenderFlusher;
import dev.nevervisuals.implement.features.modules.hud.ClickGuiEditor;
import dev.nevervisuals.implement.features.modules.visuals.stylehub.StyleHubScreen;
import dev.nevervisuals.implement.menu.MenuScreen;
import dev.nevervisuals.implement.menu.styled.ClickGuiDecorRenderer;
import dev.nevervisuals.implement.menu.styled.UiAnim;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import dev.nevervisuals.implement.menu.styled.UiPalette;

public final class NeverPauseScreen extends Screen implements QuickImports {
   private static final float CARD_W = 276.0F;
   private static final float CARD_H = 264.0F;

   private static final int ACT_RESUME = 1;
   private static final int ACT_CLICKGUI = 2;
   private static final int ACT_STYLEHUB = 3;
   private static final int ACT_OPTIONS = 4;
   private static final int ACT_ADVANCEMENTS = 5;
   private static final int ACT_STATS = 6;
   private static final int ACT_LAN_OR_SERVERS = 7;
   private static final int ACT_DISCONNECT = 8;

   private record BtnHit(float x, float y, float w, float h, int action) {
      boolean contains(double mx, double my) {
         return mx >= this.x && mx <= this.x + this.w && my >= this.y && my <= this.y + this.h;
      }
   }

   private final ClickGuiDecorRenderer decor = new ClickGuiDecorRenderer();
   private final List<BtnHit> hits = new ArrayList<>();
   private float openAnim = 0.0F;
   private long lastNanos = 0L;
   private float pivotX, pivotY, totalScale = 1.0F;

   public NeverPauseScreen() {
      super(Component.literal("Pause"));
   }

   @Override
   public boolean isPauseScreen() {
      return true;
   }

   private double[] toCanvas(double rawX, double rawY) {
      return new double[]{
         this.pivotX + (rawX - this.pivotX) / this.totalScale,
         this.pivotY + (rawY - this.pivotY) / this.totalScale
      };
   }

   @Override
   public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
      long now = System.nanoTime();
      float rawDt = this.lastNanos == 0L ? 0.016F : Math.clamp((now - this.lastNanos) * 1.0E-9F, 0.001F, 0.05F);
      this.lastNanos = now;
      ClickGuiEditor editor = ClickGuiEditor.getInstance();
      float dt = Math.clamp(rawDt * (editor != null ? editor.getAnimSpeed() : 1.0F), 0.001F, 0.08F);
      this.openAnim = UiAnim.approach(this.openAnim, 1.0F, dt, 15.0F);

      float sw = Math.max(1.0F, window.getGuiScaledWidth());
      float sh = Math.max(1.0F, window.getGuiScaledHeight());
      float baseScale = Math.min(1.0F, Math.min((sw - 24.0F) / CARD_W, (sh - 24.0F) / CARD_H));
      this.totalScale = baseScale;
      this.pivotX = sw * 0.5F;
      this.pivotY = sh * 0.5F;

      double[] local = this.toCanvas(mouseX, mouseY);
      double mx = local[0];
      double my = local[1];
      this.hits.clear();

      UiPalette p = UiPalette.current();
      float ease = UiAnim.outCubic(this.openAnim);

      ((GuiRenderFlusher) mc.gameRenderer).never$flushExtractedGui();
      blur.setupMenu();

      Matrix3x2fStack stack = context.pose();
      MathUtil.setAlpha(ease, () -> {
         rectangle.render(ShapeProperties.create(stack, 0.0F, 0.0F, sw, sh).color(UiPalette.withAlpha(0xFF000000, 0.42F)).build());
         if (editor != null) {
            this.decor.renderParticles(stack, sw, sh, dt, p, editor.getEffectiveParticles());
         }
      });

      float popScale = this.totalScale * (0.94F + 0.06F * ease);
      stack.pushMatrix();
      stack.translate(this.pivotX, this.pivotY);
      stack.scale(popScale, popScale);
      stack.translate(-this.pivotX, -this.pivotY);

      MathUtil.setAlpha(ease, () -> {
         Object matrix = context.pose();
         float x = (sw - CARD_W) * 0.5F;
         float y = (sh - CARD_H) * 0.5F;

         // Soft drop shadow + main glass card
         rectangle.render(
            ShapeProperties.create(matrix, x - 3.0F, y - 2.0F, CARD_W + 6.0F, CARD_H + 6.0F)
               .round(16.0F)
               .color(0x55000000)
               .build()
         );
         rectangle.render(
            ShapeProperties.create(matrix, x, y, CARD_W, CARD_H)
               .round(14.0F)
               .thickness(0.9F)
               .outlineColor(0x22FFFFFF)
               .color(p.windowBgTop)
               .build()
         );

         // Header with Never Visuals brand tile and live world/server status
         float pad = 16.0F;
         float logoX = x + pad;
         float logoY = y + 16.0F;
         p.drawControl(matrix, logoX, logoY, 32.0F, 32.0F, 9.0F, true);
         UiPalette.drawIcon(matrix, UiIcons.NEVER_LOGO, logoX + 5.0F, logoY + 5.0F, 22.0F, 22.0F, p.accent);
         if (ClickGuiEditor.isSantaHatEnabled()) {
            ClickGuiDecorRenderer.renderSantaHat(matrix, logoX + 5.0F, logoY + 5.0F, 22.0F);
         }

         FontRenderer titleFont = Fonts.getSize(17, Fonts.Type.INTER_BOLD);
         FontRenderer subFont = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);
         titleFont.drawLeftInRow(matrix, UiIcons.BRAND, logoX + 42.0F, logoY + 1.0F, 16.0F, p.textPrimary);
         subFont.drawStringWithScroll(matrix, this.buildSubtitle(), logoX + 42.0F, logoY + 19.0F, CARD_W - pad * 2.0F - 46.0F, p.textMuted);

         float sepY = y + 60.0F;
         rectangle.render(ShapeProperties.create(matrix, x + pad, sepY, CARD_W - pad * 2.0F, 0.8F).color(p.divider).build());

         float bw = CARD_W - pad * 2.0F;
         float halfW = (bw - 8.0F) * 0.5F;
         float bh = 30.0F;
         float curY = sepY + 12.0F;

         // Primary resume button
         this.drawButton(matrix, p, x + pad, curY, bw, 32.0F, "Вернуться в игру", ACT_RESUME, mx, my, true, false);
         curY += 40.0F;

         // Client quick buttons
         this.drawButton(matrix, p, x + pad, curY, halfW, bh, "ClickGUI", ACT_CLICKGUI, mx, my, false, false);
         this.drawButton(matrix, p, x + pad + halfW + 8.0F, curY, halfW, bh, "StyleHub", ACT_STYLEHUB, mx, my, false, false);
         curY += 37.0F;

         // Game row 1
         this.drawButton(matrix, p, x + pad, curY, halfW, bh, "Настройки", ACT_OPTIONS, mx, my, false, false);
         this.drawButton(matrix, p, x + pad + halfW + 8.0F, curY, halfW, bh, "Достижения", ACT_ADVANCEMENTS, mx, my, false, false);
         curY += 37.0F;

         // Game row 2
         boolean canShareLan = mc.hasSingleplayerServer() && mc.getSingleplayerServer() != null && !mc.getSingleplayerServer().isPublished();
         this.drawButton(matrix, p, x + pad, curY, halfW, bh, "Статистика", ACT_STATS, mx, my, false, false);
         this.drawButton(matrix, p, x + pad + halfW + 8.0F, curY, halfW, bh, canShareLan ? "Открыть для сети" : "Серверы", ACT_LAN_OR_SERVERS, mx, my, false, false);
         curY += 42.0F;

         // Danger disconnect button
         String quitLabel = mc.isLocalServer() ? "Сохранить и выйти" : "Отключиться";
         this.drawButton(matrix, p, x + pad, curY, bw, 30.0F, quitLabel, ACT_DISCONNECT, mx, my, false, true);
      });

      stack.popMatrix();
      super.render(context, mouseX, mouseY, delta);
      blur.endMenu();
   }

   private void drawButton(
      Object matrix,
      UiPalette p,
      float x,
      float y,
      float w,
      float h,
      String label,
      int action,
      double mx,
      double my,
      boolean primary,
      boolean danger
   ) {
      BtnHit hit = new BtnHit(x, y, w, h, action);
      boolean hov = hit.contains(mx, my);
      int fill;
      int border;
      int textCol;
      if (danger) {
         fill = hov ? 0x45FF4D4D : 0x24FF4D4D;
         border = hov ? 0xCCFF6B6B : 0x66FF4D4D;
         textCol = hov ? 0xFFFFFFFF : 0xFFFF8A8A;
      } else if (primary) {
         fill = hov ? UiPalette.withAlpha(p.accent, 0.42F) : UiPalette.withAlpha(p.accent, 0.28F);
         border = hov ? UiPalette.withAlpha(p.accent, 0.96F) : UiPalette.withAlpha(p.accent, 0.68F);
         textCol = 0xFFFFFFFF;
      } else {
         fill = hov ? 0x28FFFFFF : 0x16FFFFFF;
         border = hov ? UiPalette.withAlpha(p.accent, 0.72F) : 0x22FFFFFF;
         textCol = hov ? p.accent : p.textPrimary;
      }

      rectangle.render(
         ShapeProperties.create(matrix, x, y, w, h)
            .round(8.0F)
            .thickness(0.8F)
            .outlineColor(border)
            .color(fill)
            .build()
      );
      Fonts.getSize(12, Fonts.Type.INTER_BOLD).drawCenteredInRow(matrix, label, x, y, w, h, textCol);
      this.hits.add(hit);
   }

   private String buildSubtitle() {
      ServerData server = mc.getCurrentServer();
      if (server != null && server.ip != null) {
         int ping = -1;
         if (mc.player != null && mc.getConnection() != null) {
            PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            if (info != null) {
               ping = info.getLatency();
            }
         }
         return ping > 0 ? (server.ip + " · " + ping + "ms") : server.ip;
      }
      if (mc.getSingleplayerServer() != null) {
         String worldName = mc.getSingleplayerServer().getWorldData().getLevelName();
         return "Одиночный мир · " + worldName;
      }
      return "Пауза";
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
      if (click.button() != 0) {
         return super.mouseClicked(click, doubleClick);
      }
      double[] local = this.toCanvas(click.x(), click.y());
      double mx = local[0];
      double my = local[1];
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         BtnHit h = this.hits.get(i);
         if (!h.contains(mx, my)) {
            continue;
         }
         SoundManager.playSound(SoundManager.CLICK);
         switch (h.action) {
            case ACT_RESUME -> mc.setScreen(null);
            case ACT_CLICKGUI -> mc.setScreen(MenuScreen.INSTANCE);
            case ACT_STYLEHUB -> StyleHubScreen.openStandalone();
            case ACT_OPTIONS -> mc.setScreen(new OptionsScreen(this, mc.options));
            case ACT_ADVANCEMENTS -> {
               if (mc.player != null) {
                  mc.setScreen(new AdvancementsScreen(mc.player.connection.getAdvancements(), this));
               }
            }
            case ACT_STATS -> {
               if (mc.player != null) {
                  mc.setScreen(new StatsScreen(this, mc.player.getStats()));
               }
            }
            case ACT_LAN_OR_SERVERS -> {
               boolean canShareLan = mc.hasSingleplayerServer() && mc.getSingleplayerServer() != null && !mc.getSingleplayerServer().isPublished();
               mc.setScreen(canShareLan ? new ShareToLanScreen(this) : new JoinMultiplayerScreen(this));
            }
            case ACT_DISCONNECT -> mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
         }
         return true;
      }
      return super.mouseClicked(click, doubleClick);
   }

   @Override
   public boolean keyPressed(KeyEvent keyInput) {
      if (keyInput.input() == GLFW.GLFW_KEY_ESCAPE) {
         mc.setScreen(null);
         return true;
      }
      return super.keyPressed(keyInput);
   }
}
