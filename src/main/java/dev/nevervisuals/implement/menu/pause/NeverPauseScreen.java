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
import net.minecraft.resources.Identifier;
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

/**
 * Compact obsidian-black ESC pause menu matching the ClickGUI & HUD aesthetic.
 */
public final class NeverPauseScreen extends Screen implements QuickImports {
   private static final float CARD_W = 236.0F;
   private static final float CARD_H = 218.0F;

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
      this.openAnim = UiAnim.approach(this.openAnim, 1.0F, dt, 16.0F);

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

      Matrix3x2fStack stack = context.pose();
      MathUtil.setAlpha(ease, () -> {
         rectangle.render(ShapeProperties.create(stack, 0.0F, 0.0F, sw, sh).color(0x9E050609).build());
         if (editor != null) {
            this.decor.renderParticles(stack, sw, sh, dt, p, editor.getEffectiveParticles());
         }
      });

      float popScale = this.totalScale * (0.95F + 0.05F * ease);
      stack.pushMatrix();
      stack.translate(this.pivotX, this.pivotY);
      stack.scale(popScale, popScale);
      stack.translate(-this.pivotX, -this.pivotY);

      MathUtil.setAlpha(ease, () -> {
         Object matrix = context.pose();
         float x = (sw - CARD_W) * 0.5F;
         float y = (sh - CARD_H) * 0.5F;

         // Soft drop shadow + main obsidian card
         rectangle.render(
            ShapeProperties.create(matrix, x - 3.0F, y - 1.5F, CARD_W + 6.0F, CARD_H + 6.0F)
               .round(14.0F)
               .softness(1.2F)
               .color(0x66000000)
               .build()
         );
         rectangle.render(
            ShapeProperties.create(matrix, x, y, CARD_W, CARD_H)
               .round(12.0F)
               .thickness(0.85F)
               .outlineColor(0xFF1F2028)
               .color(0xFA0D0E12)
               .build()
         );

         // Elevated top header strip
         float headerH = 38.0F;
         rectangle.render(
            ShapeProperties.create(matrix, x + 0.85F, y + 0.85F, CARD_W - 1.7F, headerH - 0.85F)
               .round(11.2F, 11.2F, 0.0F, 0.0F)
               .color(0xFF111218)
               .build()
         );
         rectangle.render(
            ShapeProperties.create(matrix, x + 0.85F, y + headerH, CARD_W - 1.7F, 0.7F)
               .color(0xFF1C1D24)
               .build()
         );

         float pad = 12.0F;
         float tileS = 20.0F;
         float tileX = x + pad;
         float tileY = y + (headerH - tileS) * 0.5F;
         rectangle.render(
            ShapeProperties.create(matrix, tileX, tileY, tileS, tileS)
               .round(6.0F)
               .thickness(0.65F)
               .outlineColor(UiPalette.withAlpha(p.accent, 0.38F))
               .color(UiPalette.lerp(0xFF14151B, p.accent, 0.14F))
               .build()
         );
         UiPalette.drawIcon(matrix, UiIcons.NEVER_LOGO, tileX + 3.5F, tileY + 3.5F, 13.0F, 13.0F, p.accent);
         if (ClickGuiEditor.isSantaHatEnabled()) {
            ClickGuiDecorRenderer.renderSantaHat(matrix, tileX + 3.5F, tileY + 3.5F, 13.0F);
         }

         FontRenderer brandFont = Fonts.getSize(12, Fonts.Type.INTER_BOLD);
         float bx = tileX + tileS + 7.0F;
         String first = "Never ";
         brandFont.drawLeftInRow(matrix, first, bx, y, headerH, p.textPrimary);
         brandFont.drawLeftInRow(matrix, "Visuals", bx + brandFont.getStringWidth(first), y, headerH, p.accent);

         // Compact status badge pill on right of header
         String badgeText = this.buildStatusTag();
         FontRenderer tagFont = Fonts.getSize(9, Fonts.Type.INTER_BOLD);
         float tagW = Math.min(82.0F, tagFont.getStringWidth(badgeText) + 17.0F);
         float tagH = 16.0F;
         float tagX = x + CARD_W - pad - tagW;
         float tagY = y + (headerH - tagH) * 0.5F;
         rectangle.render(
            ShapeProperties.create(matrix, tagX, tagY, tagW, tagH)
               .round(5.0F)
               .thickness(0.6F)
               .outlineColor(0xFF232530)
               .color(0xFF171820)
               .build()
         );
         rectangle.render(
            ShapeProperties.create(matrix, tagX + 5.5F, tagY + (tagH - 4.0F) * 0.5F, 4.0F, 4.0F)
               .round(2.0F)
               .color(p.accent)
               .build()
         );
         tagFont.drawLeftInRow(matrix, badgeText, tagX + 12.5F, tagY, tagH, 0xFF9EA2B0);

         float bw = CARD_W - pad * 2.0F;
         float gap = 6.0F;
         float halfW = (bw - gap) * 0.5F;
         float bh = 23.0F;
         float curY = y + headerH + 11.0F;

         // Primary solid accent Resume button
         this.drawButton(matrix, p, x + pad, curY, bw, 25.0F, "Вернуться в игру", null, ACT_RESUME, mx, my, true, false);
         curY += 25.0F + gap + 2.0F;

         // Row 1: Client quick actions
         this.drawButton(matrix, p, x + pad, curY, halfW, bh, "ClickGUI", UiIcons.OUTLINE_LAYERS, ACT_CLICKGUI, mx, my, false, false);
         this.drawButton(matrix, p, x + pad + halfW + gap, curY, halfW, bh, "StyleHub", UiIcons.OUTLINE_SPARKS, ACT_STYLEHUB, mx, my, false, false);
         curY += bh + gap;

         // Row 2: Options & Advancements
         this.drawButton(matrix, p, x + pad, curY, halfW, bh, "Настройки", UiIcons.FIGMA_GEAR, ACT_OPTIONS, mx, my, false, false);
         this.drawButton(matrix, p, x + pad + halfW + gap, curY, halfW, bh, "Достижения", UiIcons.MENU_STAR, ACT_ADVANCEMENTS, mx, my, false, false);
         curY += bh + gap;

         // Row 3: Stats & LAN / Servers
         boolean canShareLan = mc.hasSingleplayerServer() && mc.getSingleplayerServer() != null && !mc.getSingleplayerServer().isPublished();
         this.drawButton(matrix, p, x + pad, curY, halfW, bh, "Статистика", UiIcons.OUTLINE_DASHBOARD, ACT_STATS, mx, my, false, false);
         this.drawButton(matrix, p, x + pad + halfW + gap, curY, halfW, bh, canShareLan ? "Для сети" : "Серверы", UiIcons.OUTLINE_SERVER, ACT_LAN_OR_SERVERS, mx, my, false, false);
         curY += bh + 9.0F;

         // Hairline divider before disconnect
         rectangle.render(ShapeProperties.create(matrix, x + pad, curY, bw, 0.7F).color(0xFF1B1C23).build());
         curY += 9.0F;

         // Bottom danger disconnect button
         String quitLabel = mc.isLocalServer() ? "Сохранить и выйти" : "Отключиться";
         this.drawButton(matrix, p, x + pad, curY, bw, bh, quitLabel, UiIcons.OUTLINE_CLOSE, ACT_DISCONNECT, mx, my, false, true);
      });

      stack.popMatrix();
      super.render(context, mouseX, mouseY, delta);
   }

   private void drawButton(
      Object matrix,
      UiPalette p,
      float x,
      float y,
      float w,
      float h,
      String label,
      Identifier icon,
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
      int iconCol;
      if (danger) {
         fill = hov ? 0xFF28141A : 0xFF181014;
         border = hov ? 0xFFEF4444 : 0xFF3A1D24;
         textCol = hov ? 0xFFFFFFFF : 0xFFFF6B73;
         iconCol = hov ? 0xFFFFFFFF : 0xFFFF6B73;
      } else if (primary) {
         fill = hov ? UiPalette.lerp(p.accent, 0xFFFFFFFF, 0.14F) : p.accent;
         border = fill;
         textCol = UiPalette.contrastText(p.accent);
         iconCol = textCol;
      } else {
         fill = hov ? 0xFF1B1D26 : 0xFF14151B;
         border = hov ? UiPalette.withAlpha(p.accent, 0.70F) : 0xFF21232D;
         textCol = hov ? 0xFFFFFFFF : 0xFFD8DAE3;
         iconCol = hov ? p.accent : 0xFF6B6F7D;
      }

      rectangle.render(
         ShapeProperties.create(matrix, x, y, w, h)
            .round(7.0F)
            .thickness(0.75F)
            .outlineColor(border)
            .color(fill)
            .build()
      );

      FontRenderer f = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      if (icon != null) {
         float iconSize = 9.5F;
         float textW = f.getStringWidth(label);
         float totalW = iconSize + 5.5F + textW;
         float startX = x + (w - totalW) * 0.5F;
         UiPalette.drawIcon(matrix, icon, startX, y + (h - iconSize) * 0.5F, iconSize, iconSize, iconCol);
         f.drawLeftInRow(matrix, label, startX + iconSize + 5.5F, y, h, textCol);
      } else {
         f.drawCenteredInRow(matrix, label, x, y, w, h, textCol);
      }
      this.hits.add(hit);
   }

   private String buildStatusTag() {
      ServerData server = mc.getCurrentServer();
      if (server != null) {
         if (mc.player != null && mc.getConnection() != null) {
            PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            if (info != null && info.getLatency() > 0) {
               return info.getLatency() + "ms";
            }
         }
         return "Онлайн";
      }
      if (mc.getSingleplayerServer() != null) {
         return "Мир";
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
