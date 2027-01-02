package dev.nevervisuals.implement.features.modules.client;

import com.mojang.blaze3d.textures.FilterMode;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.base.util.render.compat.GuiTextureRenderer;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import java.util.Locale;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Obsidian NeverVisuals connecting / loading screen replacing vanilla dirt & panorama backdrops.
 * Includes animated orbiting neon rings, drifting ambient particles, server IP pill,
 * smooth indeterminate loading bar, elapsed timer, and an in-GUI preview button.
 */
public class NeverConnectingScreen extends Module {
   private static final int PARTICLE_COUNT = 26;

   public final BooleanSetting animatedRings = new BooleanSetting("Кольца и пульсация", "Анимированные неоновые орбиты вокруг логотипа")
      .setValue(true);

   public final BooleanSetting showParticles = new BooleanSetting("Частицы фона", "Мягкие плавающие частицы на обсидиановом фоне")
      .setValue(true);

   public final BooleanSetting showTimer = new BooleanSetting("Таймер подключения", "Показывать время ожидания подключения")
      .setValue(true);

   public final BooleanSetting showServerIp = new BooleanSetting("Адрес сервера", "Показывать название и IP сервера в карточке")
      .setValue(true);

   private final Particle[] particles = new Particle[PARTICLE_COUNT];
   private Screen trackedScreen;
   private long startNs = 0L;

   public static NeverConnectingScreen getInstance() {
      return Instance.get(NeverConnectingScreen.class);
   }

   public NeverConnectingScreen() {
      super("NeverConnectingScreen", ModuleCategory.CLIENT);
      Random r = new Random(0xC0FFEE12L);
      for (int i = 0; i < PARTICLE_COUNT; i++) {
         this.particles[i] = new Particle(
            r.nextFloat(),
            r.nextFloat(),
            0.015F + r.nextFloat() * 0.032F,
            1.4F + r.nextFloat() * 2.4F,
            r.nextFloat() * 6.283185F,
            0.25F + r.nextFloat() * 0.55F
         );
      }
      ButtonSetting previewBtn = new ButtonSetting("Предпросмотр", "Открывает демо-экран подключения NeverVisuals")
         .onClick(() -> {
            Screen parent = mc.screen;
            mc.setScreen(new PreviewScreen(this, parent));
         });
      this.setup(this.animatedRings, this.showParticles, this.showTimer, this.showServerIp, previewBtn);
   }

   public static boolean isTargetScreen(Screen screen) {
      return screen instanceof ConnectScreen
         || screen instanceof ProgressScreen
         || screen instanceof LevelLoadingScreen
         || screen instanceof GenericMessageScreen
         || screen instanceof PreviewScreen;
   }

   public void renderBackdrop(Screen screen, GuiGraphics context) {
      if (mc != null && mc.gameRenderer instanceof dev.nevervisuals.base.util.render.compat.GuiRenderFlusher flusher) {
         flusher.never$flushExtractedGui();
      }
      long now = System.nanoTime();
      if (this.trackedScreen != screen) {
         this.trackedScreen = screen;
         this.startNs = now;
      }
      float elapsedSec = (now - this.startNs) / 1_000_000_000.0F;
      float fade = Mth.clamp(elapsedSec / 0.35F, 0.0F, 1.0F);

      int sw = context.guiWidth();
      int sh = context.guiHeight();
      float cx = sw * 0.5F;
      float cy = sh * 0.5F;
      var matrix = context.pose();
      int accent = HudStyleRenderer.getAccentColor();
      int accent2 = HudStyleRenderer.getAccentColorSecondary();

      // Deep obsidian midnight backdrop
      int topCol = 0xFF06070C;
      int botR = Math.min(255, 8 + (((accent >> 16) & 0xFF) / 16));
      int botG = Math.min(255, 9 + (((accent >> 8) & 0xFF) / 16));
      int botB = Math.min(255, 16 + ((accent & 0xFF) / 12));
      int botCol = (0xFF << 24) | (botR << 16) | (botG << 8) | botB;
      // Draw immediate GL gradient (never deferred fillGradient which flushes ON TOP of GL draws!)
      rectangle.render(
         ShapeProperties.create(matrix, 0.0F, 0.0F, sw, sh)
            .color(botCol, topCol, botCol, topCol)
            .build()
      );

      // Subtle breathing radial accent aura
      float pulse = 0.85F + 0.15F * (float)Math.sin(elapsedSec * 2.1F);
      float auraR = 135.0F * pulse;
      rectangle.render(
         ShapeProperties.create(matrix, cx - auraR, cy - 28.0F - auraR, auraR * 2.0F, auraR * 2.0F)
            .round(auraR)
            .softness(0.95F)
            .color(UiPalette.withAlpha(accent, 0.14F * fade))
            .build()
      );

      // Soft drifting ambient particles
      if (this.showParticles.isValue()) {
         for (Particle p : this.particles) {
            float py = ((p.y - elapsedSec * p.speed) % 1.0F + 1.0F) % 1.0F;
            float px = p.x + (float)Math.sin(elapsedSec * 0.9F + p.phase) * 0.015F;
            float twinkle = 0.65F + 0.35F * (float)Math.sin(elapsedSec * 2.4F + p.phase);
            int col = UiPalette.withAlpha(accent, p.alpha * twinkle * 0.45F * fade);
            rectangle.render(
               ShapeProperties.create(matrix, px * sw, py * sh, p.size, p.size)
                  .round(p.size * 0.5F)
                  .color(col)
                  .build()
            );
         }
      }

      // Position card cleanly above vanilla status/cancel buttons on ConnectScreen
      float cardW = 248.0F;
      float cardH = 124.0F;
      float cardX = cx - cardW * 0.5F;
      float cardY = Math.max(20.0F, cy - cardH * 0.5F - 32.0F);

      rectangle.render(
         ShapeProperties.create(matrix, cardX - 1.2F, cardY - 1.2F, cardW + 2.4F, cardH + 2.4F)
            .round(15.2F)
            .color(UiPalette.withAlpha(accent, 0.45F * fade))
            .build()
      );
      rectangle.render(
         ShapeProperties.create(matrix, cardX, cardY, cardW, cardH)
            .round(14.0F)
            .color(UiPalette.withAlpha(0xFF0B0D16, 0.90F * fade))
            .build()
      );
      // Shimmer accent top rim
      rectangle.render(
         ShapeProperties.create(matrix, cardX + 20.0F, cardY, cardW - 40.0F, 1.5F)
            .round(0.75F)
            .color(
               UiPalette.withAlpha(accent, 0.9F * fade),
               UiPalette.withAlpha(accent2, 0.9F * fade),
               UiPalette.withAlpha(accent2, 0.9F * fade),
               UiPalette.withAlpha(accent, 0.9F * fade)
            )
            .build()
      );

      // Animated orbiting rings + official NeverVisuals logo
      float logoCenterY = cardY + 38.0F;
      if (this.animatedRings.isValue()) {
         float r1 = 23.0F + 2.5F * (float)Math.sin(elapsedSec * 2.8F);
         rectangle.render(
            ShapeProperties.create(matrix, cx - r1, logoCenterY - r1, r1 * 2.0F, r1 * 2.0F)
               .round(r1)
               .color(UiPalette.withAlpha(accent, 0.14F * fade))
               .build()
         );
         // 3 orbiting neon dots
         for (int i = 0; i < 3; i++) {
            double ang = elapsedSec * 2.6 + i * (Math.PI * 2.0 / 3.0);
            float ox = cx + (float)Math.cos(ang) * 26.0F;
            float oy = logoCenterY + (float)Math.sin(ang) * 26.0F;
            rectangle.render(
               ShapeProperties.create(matrix, ox - 2.2F, oy - 2.2F, 4.4F, 4.4F)
                  .round(2.2F)
                  .color(UiPalette.withAlpha(i == 0 ? 0xFFFFFFFF : accent, 0.88F * fade))
                  .build()
            );
         }
      }

      float logoSize = 36.0F;
      GuiTextureRenderer.draw(
         matrix, UiIcons.NEVER_LOGO, cx - logoSize * 0.5F, logoCenterY - logoSize * 0.5F, logoSize, logoSize,
         0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(0xFFFFFFFF, fade), 0.0F, FilterMode.LINEAR
      );

      FontRenderer titleFont = Fonts.getSize(11, Fonts.Type.SF_BOLD);
      FontRenderer subFont = Fonts.getSize(9, Fonts.Type.INTER_DEFAULT);

      if (this.showServerIp.isValue()) {
         String label;
         if (screen instanceof PreviewScreen) {
            label = "demo.nevervisuals.gg";
         } else {
            ServerData srv = mc.getCurrentServer();
            if (srv != null && srv.ip != null && !srv.ip.isEmpty()) {
               label = srv.ip;
            } else if (screen instanceof LevelLoadingScreen) {
               label = "Загрузка мира";
            } else if (screen instanceof GenericMessageScreen) {
               label = "Подождите...";
            } else {
               label = "Подключение к серверу";
            }
         }
         float pw = Math.min(cardW - 24.0F, Math.max(92.0F, subFont.getStringWidth(label) + 18.0F));
         float px = cx - pw * 0.5F;
         float py = cardY + 72.0F;
         rectangle.render(ShapeProperties.create(matrix, px, py, pw, 15.0F).round(5.0F).color(UiPalette.withAlpha(0xFFFFFFFF, 0.08F * fade)).build());
         subFont.drawCenteredInRow(matrix, label, px, py, pw, 15.0F, UiPalette.withAlpha(0xFFEBEAF2, fade));
      }

      // Smooth indeterminate neon progress bar
      float barW = cardW - 36.0F;
      float barX = cx - barW * 0.5F;
      float barY = cardY + 95.0F;
      rectangle.render(ShapeProperties.create(matrix, barX, barY, barW, 3.0F).round(1.5F).color(UiPalette.withAlpha(0xFFFFFFFF, 0.12F * fade)).build());
      float segW = barW * 0.36F;
      float wave = ((elapsedSec * 0.72F) % 1.0F);
      float sx = barX + (barW - segW) * (0.5F - 0.5F * (float)Math.cos(wave * Math.PI * 2.0F));
      rectangle.render(
         ShapeProperties.create(matrix, sx, barY, segW, 3.0F)
            .round(1.5F)
            .color(
               UiPalette.withAlpha(accent, fade),
               UiPalette.withAlpha(accent2, fade),
               UiPalette.withAlpha(accent2, fade),
               UiPalette.withAlpha(accent, fade)
            )
            .build()
      );

      // Footer row: elapsed timer + version pill
      if (this.showTimer.isValue()) {
         int mins = (int)(elapsedSec / 60.0F);
         float secs = elapsedSec % 60.0F;
         String timer = String.format(Locale.ROOT, "%02d:%04.1f", mins, secs);
         subFont.drawLeftInRow(matrix, timer, barX, cardY + 102.0F, 14.0F, UiPalette.withAlpha(0xFF9EA2B8, fade));
      }
      String verText = "NeverVisuals 1.1.47";
      titleFont.drawLeftInRow(matrix, verText, barX + barW - titleFont.getStringWidth(verText), cardY + 102.0F, 14.0F, UiPalette.withAlpha(accent, 0.85F * fade));

      if (screen instanceof PreviewScreen) {
         subFont.drawCenteredInRow(matrix, "Нажмите ЛКМ или ESC, чтобы закрыть предпросмотр", 0.0F, cardY + cardH + 14.0F, sw, 14.0F, UiPalette.withAlpha(0xFFA7ABC2, fade));
      }
   }

   private record Particle(float x, float y, float speed, float size, float phase, float alpha) {
   }

   public static final class PreviewScreen extends Screen {
      private final NeverConnectingScreen module;
      private final Screen parent;

      public PreviewScreen(NeverConnectingScreen module, Screen parent) {
         super(Component.literal("NeverVisuals Connecting Preview"));
         this.module = module;
         this.parent = parent;
      }

      @Override
      public boolean isPauseScreen() {
         return false;
      }

      @Override
      public void renderBackground(GuiGraphics context, int mouseX, int mouseY, float delta) {
         // Rendered inside render() to avoid double draw per frame
      }

      @Override
      public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
         this.module.renderBackdrop(this, context);
      }

      @Override
      public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
         this.onClose();
         return true;
      }

      @Override
      public void onClose() {
         if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
         }
      }
   }
}
