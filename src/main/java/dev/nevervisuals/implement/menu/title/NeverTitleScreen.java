package dev.nevervisuals.implement.menu.title;

import com.mojang.blaze3d.textures.FilterMode;
import java.util.List;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.api.system.sound.SoundManager;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.render.compat.GuiRenderFlusher;
import dev.nevervisuals.base.util.render.compat.GuiTextureRenderer;
import dev.nevervisuals.implement.features.modules.client.AccountManager;
import dev.nevervisuals.implement.menu.styled.UiAnim;

public class NeverTitleScreen extends Screen implements QuickImports {
   private static final String URL_TELEGRAM = "https://t.me/NeverVisuais";
   private static final String URL_DISCORD = "https://discord.gg/Ut4s6p48bz";

   private static final Identifier LOGO_SCRIPT = mmTex("logo_script");
   private static final Identifier ICON_SINGLEPLAYER = mmTex("icon_singleplayer");
   private static final Identifier ICON_MULTIPLAYER = mmTex("icon_multiplayer");
   private static final Identifier ICON_ALTMANAGER = mmTex("icon_altmanager");
   private static final Identifier ICON_OPTIONS = mmTex("icon_options");
   private static final Identifier ICON_QUIT = mmTex("icon_quit");
   private static final Identifier ICON_TELEGRAM = mmTex("icon_telegram");
   private static final Identifier ICON_DISCORD = mmTex("icon_discord");
   private static final Identifier ICON_GALLERY = mmTex("icon_gallery");

   private static final String[] BTN_LABELS = {"Singleplayer", "Multiplayer", "Alt Manager", "Options", "Quit Game"};
   private static final Identifier[] BTN_ICONS = {
      ICON_SINGLEPLAYER, ICON_MULTIPLAYER, ICON_ALTMANAGER, ICON_OPTIONS, ICON_QUIT
   };

   private static final int PARTICLE_COUNT = 34;

   private static final class AmbientParticle {
      float x, y, vx, vy, size, alpha, phase;
   }

   private final AmbientParticle[] particles = new AmbientParticle[PARTICLE_COUNT];
   private final Random rng = new Random(20261225L);
   private boolean particlesSeeded = false;

   private MainMenuTheme activeTheme;
   private MainMenuTheme shownTheme;
   private MainMenuTheme prevTheme;
   private float bgFade = 1.0F;
   private float sideMix;

   private long lastNanos = 0L;
   private float openTime = 0.0F;
   private float parX = 0.0F;
   private float parY = 0.0F;

   private final float[] btnHover = new float[5];
   private final float[] btnPress = new float[5];
   private final float[] btnShimmer = new float[5];
   private final float[] socialHover = new float[2];
   private float pillHover = 0.0F;

   // Layout cache for hit testing
   private float uiScale = 1.0F;
   private float colX, colW, btnH, btnGap, btnStartY, btnRadius;
   private float socialY, socialSize, socialGap, tgX, dcX;
   private float pillX, pillY, pillW, pillH;

   // Gallery state
   private boolean galleryOpen = false;
   private float galleryAnim = 0.0F;
   private int galleryIdx = 0;
   private float carouselPos = 0.0F;
   private boolean draggingCarousel = false;
   private double dragStartX = 0.0;
   private float dragStartCarousel = 0.0F;
   private boolean dragMoved = false;
   private float cardBaseW, cardBaseH, galleryCenterY;
   private float prevArrowX, prevArrowY, nextArrowX, nextArrowY, arrowSize;
   private float selectBtnX, selectBtnY, selectBtnW, selectBtnH;
   private float dotsCenterY;

   // Built-in Alt Manager fallback modal (when IAS mod is absent)
   private boolean altModalOpen = false;
   private float altModalAnim = 0.0F;
   private String altInput = "";
   private boolean altInputFocused = false;
   private float altModalX, altModalY, altModalW, altModalH;

   public NeverTitleScreen() {
      super(Component.literal("Never Visuals"));
      this.activeTheme = MainMenuStore.getActive();
      this.shownTheme = this.activeTheme;
      this.prevTheme = this.activeTheme;
      this.sideMix = this.shownTheme.rightAligned ? 1.0F : 0.0F;
      this.galleryIdx = this.activeTheme.ordinal();
      this.carouselPos = this.galleryIdx;
      for (int i = 0; i < PARTICLE_COUNT; i++) {
         this.particles[i] = new AmbientParticle();
      }
   }

   private static Identifier mmTex(String name) {
      return Identifier.fromNamespaceAndPath("nevervisuals", "textures/mainmenu/" + name + ".png");
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public boolean shouldCloseOnEsc() {
      return false;
   }

   @Override
   public void renderBackground(GuiGraphics context, int mouseX, int mouseY, float delta) {
      // Suppress vanilla panorama and blur
   }

   private void previewTheme(MainMenuTheme target) {
      if (target == null || target == this.shownTheme) {
         return;
      }
      this.prevTheme = this.shownTheme;
      this.shownTheme = target;
      this.bgFade = 0.0F;
   }

   private void confirmTheme(MainMenuTheme target) {
      this.activeTheme = target;
      MainMenuStore.setActive(target);
      this.previewTheme(target);
      this.galleryOpen = false;
      SoundManager.playSound(SoundManager.ENABLE_MODULE);
   }

   @Override
   public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
      Fonts.init();
      ((GuiRenderFlusher)mc.gameRenderer).never$flushExtractedGui();

      long now = System.nanoTime();
      float dt = this.lastNanos == 0L ? 0.016F : Math.clamp((now - this.lastNanos) * 1.0E-9F, 0.001F, 0.05F);
      this.lastNanos = now;
      this.openTime += dt;

      float sw = Math.max(1.0F, window.getGuiScaledWidth());
      float sh = Math.max(1.0F, window.getGuiScaledHeight());
      this.uiScale = Mth.clamp(sh / 360.0F, 0.78F, 1.38F);

      // Smooth damped mouse parallax
      float targetParX = Mth.clamp((mouseX / sw) * 2.0F - 1.0F, -1.0F, 1.0F);
      float targetParY = Mth.clamp((mouseY / sh) * 2.0F - 1.0F, -1.0F, 1.0F);
      this.parX = UiAnim.approach(this.parX, targetParX, dt, 5.0F);
      this.parY = UiAnim.approach(this.parY, targetParY, dt, 5.0F);

      // Crossfade & side glide
      this.bgFade = Math.min(1.0F, this.bgFade + dt * 2.6F);
      float sideTarget = this.shownTheme.rightAligned ? 1.0F : 0.0F;
      this.sideMix = UiAnim.approach(this.sideMix, sideTarget, dt, 7.5F);

      // Gallery & modal animations
      this.galleryAnim = UiAnim.approach(this.galleryAnim, this.galleryOpen ? 1.0F : 0.0F, dt, this.galleryOpen ? 9.5F : 11.0F);
      if (Math.abs(this.galleryAnim - (this.galleryOpen ? 1.0F : 0.0F)) < 0.002F) {
         this.galleryAnim = this.galleryOpen ? 1.0F : 0.0F;
      }
      if (!this.draggingCarousel) {
         this.carouselPos = UiAnim.approach(this.carouselPos, this.galleryIdx, dt, 11.0F);
      }
      this.altModalAnim = UiAnim.approach(this.altModalAnim, this.altModalOpen ? 1.0F : 0.0F, dt, 11.0F);

      Matrix3x2fStack matrix = context.pose();

      // 1. Background cover-fill with crossfade + subtle zoom
      float fadeEase = UiAnim.outCubic(this.bgFade);
      this.drawCoverBackground(matrix, this.prevTheme.bgTex, sw, sh, 1.0F, 1.035F);
      if (this.shownTheme != this.prevTheme || fadeEase < 1.0F) {
         float zoom = 1.035F + (1.0F - fadeEase) * 0.025F;
         this.drawCoverBackground(matrix, this.shownTheme.bgTex, sw, sh, fadeEase, zoom);
      }

      // 2. Ambient theme-specific particles
      this.renderAmbientParticles(matrix, sw, sh, dt, this.shownTheme);

      // 3. Soft directional legibility glow behind the menu column
      this.computeLayout(sw, sh);
      float menuFadeOut = 1.0F - UiAnim.outCubic(this.galleryAnim) * 0.72F;
      MathUtil.setAlpha(menuFadeOut, () -> {
         this.renderMainMenuColumn(matrix, sw, sh, dt, mouseX, mouseY);
      });

      // 4. Bottom-center Gallery trigger pill (hidden smoothly when gallery opens)
      float pillVis = (1.0F - UiAnim.outCubic(this.galleryAnim)) * (1.0F - this.altModalAnim);
      if (pillVis > 0.01F) {
         this.renderGalleryPill(matrix, sw, sh, dt, mouseX, mouseY, pillVis);
      }

      // 5. Gallery Coverflow Overlay
      if (this.galleryAnim > 0.005F) {
         this.renderGalleryOverlay(matrix, sw, sh, dt, mouseX, mouseY);
      }

      // 6. Built-in Alt Manager Modal (fallback if IAS mod not installed)
      if (this.altModalAnim > 0.005F) {
         this.renderAltModal(matrix, sw, sh, mouseX, mouseY);
      }

      super.render(context, mouseX, mouseY, delta);
   }

   private void drawCoverBackground(Object matrix, Identifier tex, float sw, float sh, float alpha, float zoom) {
      if (alpha <= 0.004F) {
         return;
      }
      float imgAspect = 16.0F / 9.0F;
      float screenAspect = sw / sh;
      float uSpan = 1.0F;
      float vSpan = 1.0F;
      if (screenAspect > imgAspect) {
         vSpan = imgAspect / screenAspect;
      } else {
         uSpan = screenAspect / imgAspect;
      }
      float u0 = (1.0F - uSpan) * 0.5F;
      float v0 = (1.0F - vSpan) * 0.5F;
      float u1 = u0 + uSpan;
      float v1 = v0 + vSpan;

      float drawW = sw * zoom;
      float drawH = sh * zoom;
      float offX = -(drawW - sw) * 0.5F - this.parX * (drawW - sw) * 0.34F;
      float offY = -(drawH - sh) * 0.5F - this.parY * (drawH - sh) * 0.34F;
      int tint = (Math.clamp(Math.round(alpha * 255.0F), 0, 255) << 24) | 0x00FFFFFF;
      GuiTextureRenderer.draw(matrix, tex, offX, offY, drawW, drawH, u0, v0, u1, v1, tint, 0.0F, FilterMode.LINEAR);
   }

   private void computeLayout(float sw, float sh) {
      this.colW = 148.0F * this.uiScale;
      this.btnH = 22.0F * this.uiScale;
      this.btnGap = 6.2F * this.uiScale;
      this.btnRadius = 5.5F * this.uiScale;

      float leftX = sw * 0.072F;
      float rightX = sw * 0.928F - this.colW;
      this.colX = Mth.lerp(this.sideMix, leftX, rightX);

      float logoH = this.colW * 0.24F;
      float logoGap = 11.0F * this.uiScale;
      float buttonsH = BTN_LABELS.length * this.btnH + (BTN_LABELS.length - 1) * this.btnGap;
      this.socialSize = 21.0F * this.uiScale;
      this.socialGap = 10.0F * this.uiScale;
      float socialBlockGap = 11.0F * this.uiScale;
      float totalH = logoH + logoGap + buttonsH + socialBlockGap + this.socialSize;

      float topY = (sh - totalH) * 0.46F;
      this.btnStartY = topY + logoH + logoGap;
      this.socialY = this.btnStartY + buttonsH + socialBlockGap;
      float socialsTotalW = this.socialSize * 2.0F + this.socialGap;
      this.tgX = this.colX + (this.colW - socialsTotalW) * 0.5F;
      this.dcX = this.tgX + this.socialSize + this.socialGap;

      // Bottom-center pill
      FontRenderer pf = Fonts.getSize(Math.max(10, Math.round(11.5F * this.uiScale)), Fonts.Type.INTER_BOLD);
      float labelW = pf.getStringWidth("Темы меню");
      float badgeW = pf.getStringWidth(this.activeTheme.displayName) + 12.0F * this.uiScale;
      this.pillW = 24.0F * this.uiScale + labelW + 10.0F * this.uiScale + badgeW + 6.0F * this.uiScale;
      this.pillH = 22.0F * this.uiScale;
      this.pillX = (sw - this.pillW) * 0.5F;
      this.pillY = sh - this.pillH - 12.0F * this.uiScale;
   }

   private void renderMainMenuColumn(Object matrix, float sw, float sh, float dt, int mouseX, int mouseY) {
      MainMenuTheme t = this.shownTheme;
      float logoW = this.colW * 1.08F;
      float logoH = logoW * 0.222F;
      float logoX = this.colX + (this.colW - logoW) * 0.5F;
      float logoY = this.btnStartY - 11.0F * this.uiScale - logoH;

      // Subtle entrance slide + fade for logo
      float logoProg = UiAnim.outCubic(Math.clamp((this.openTime - 0.04F) / 0.48F, 0.0F, 1.0F));
      float logoSlide = (1.0F - logoProg) * (t.rightAligned ? 14.0F : -14.0F);
      float logoBob = Mth.sin(this.openTime * 1.4F) * 1.2F * this.uiScale;
      MathUtil.setAlpha(logoProg, () -> {
         GuiTextureRenderer.draw(
            matrix, LOGO_SCRIPT, logoX + logoSlide + 1.2F, logoY + logoBob + 1.5F, logoW, logoH, t.logoShadowColor, 0.0F, FilterMode.LINEAR
         );
         GuiTextureRenderer.draw(
            matrix, LOGO_SCRIPT, logoX + logoSlide, logoY + logoBob, logoW, logoH, t.logoColor, 0.0F, FilterMode.LINEAR
         );
      });

      FontRenderer btnFont = Fonts.getSize(Math.max(10, Math.round(12.5F * this.uiScale)), Fonts.Type.INTER_DEFAULT);
      boolean interactive = !this.galleryOpen && !this.altModalOpen;

      for (int i = 0; i < BTN_LABELS.length; i++) {
         float by = this.btnStartY + i * (this.btnH + this.btnGap);
         boolean hov = interactive && mouseX >= this.colX && mouseX <= this.colX + this.colW && mouseY >= by && mouseY <= by + this.btnH;
         float prevHov = this.btnHover[i];
         this.btnHover[i] = UiAnim.approach(this.btnHover[i], hov ? 1.0F : 0.0F, dt, 13.0F);
         this.btnPress[i] = UiAnim.approach(this.btnPress[i], 0.0F, dt, 14.0F);
         if (hov && prevHov < 0.08F) {
            this.btnShimmer[i] = -0.35F;
         }
         if (this.btnShimmer[i] < 1.4F && (hov || this.btnShimmer[i] > -0.34F)) {
            this.btnShimmer[i] += dt * 1.85F;
         }

         float entProg = UiAnim.outCubic(Math.clamp((this.openTime - (0.09F + i * 0.055F)) / 0.44F, 0.0F, 1.0F));
         float h = this.btnHover[i];
         float p = this.btnPress[i];
         float dir = this.sideMix > 0.5F ? -1.0F : 1.0F;
         float slideX = ((1.0F - entProg) * -18.0F * dir) + (h * 4.0F * this.uiScale * dir);
         float pressScale = 1.0F - p * 0.032F;

         float bx = this.colX + slideX;
         float cx = bx + this.colW * 0.5F;
         float cy = by + this.btnH * 0.5F;
         final int idx = i;

         MathUtil.setAlpha(entProg, () -> {
            Matrix3x2fStack st = (Matrix3x2fStack)matrix;
            st.pushMatrix();
            st.translate(cx, cy);
            st.scale(pressScale, pressScale);
            st.translate(-cx, -cy);

            boolean isQuit = idx == 4;
            int targetBg = isQuit ? ColorUtil.overCol(t.btnHoverBg, 0xCC5A1E24, 0.45F) : t.btnHoverBg;
            int targetBorder = isQuit ? 0xAAF87171 : t.btnHoverBorder;
            int bg = ColorUtil.overCol(t.btnBg, targetBg, h);
            if (p > 0.02F) {
               bg = ColorUtil.overCol(bg, t.btnPressBg, p * 0.7F);
            }
            int border = ColorUtil.overCol(t.btnBorder, targetBorder, h);

            // Soft drop shadow on hover / light theme
            if (t.lightTheme || h > 0.02F) {
               int shAlpha = Math.round((t.lightTheme ? 22 : 42) + h * 36);
               rectangle.render(
                  ShapeProperties.create(matrix, bx, by + 1.4F * this.uiScale, this.colW, this.btnH)
                     .round(this.btnRadius)
                     .color((shAlpha << 24))
                     .build()
               );
            }

            // Button glass fill + border
            rectangle.render(
               ShapeProperties.create(matrix, bx, by, this.colW, this.btnH)
                  .round(this.btnRadius)
                  .thickness(0.75F + h * 0.25F)
                  .outlineColor(border)
                  .color(bg)
                  .build()
            );

            // Left/Right glowing accent strip on hover
            if (h > 0.05F) {
               int stripCol = ColorUtil.multAlpha(isQuit ? 0xFFF87171 : t.accentColor, h * 0.85F);
               float stripH = this.btnH * (0.46F + 0.16F * h);
               float stripX = this.sideMix > 0.5F ? bx + this.colW - 2.6F * this.uiScale : bx + 1.2F * this.uiScale;
               rectangle.render(
                  ShapeProperties.create(matrix, stripX, by + (this.btnH - stripH) * 0.5F, 1.5F * this.uiScale, stripH)
                     .round(0.75F * this.uiScale)
                     .color(stripCol)
                     .build()
               );
            }

            // Smooth shimmer highlight sweep across button on hover
            if (this.btnShimmer[idx] > -0.3F && this.btnShimmer[idx] < 1.35F) {
               float shW = this.colW * 0.26F;
               float rawX = bx + this.btnShimmer[idx] * (this.colW + shW) - shW;
               float clX = Math.max(bx + 1.0F, rawX);
               float clR = Math.min(bx + this.colW - 1.0F, rawX + shW);
               if (clR > clX) {
                  int shCol = t.lightTheme ? 0x26FFFFFF : 0x1EFFFFFF;
                  rectangle.render(
                     ShapeProperties.create(matrix, clX, by + 1.0F, clR - clX, this.btnH - 2.0F)
                        .round(Math.max(1.0F, this.btnRadius - 1.0F))
                        .color(shCol)
                        .build()
                  );
               }
            }

            // Crisp icon with micro-scale on hover
            float iconBase = 10.5F * this.uiScale;
            float iconSz = iconBase * (1.0F + h * 0.12F);
            float iconX = bx + 10.5F * this.uiScale - (iconSz - iconBase) * 0.5F;
            float iconY = by + (this.btnH - iconSz) * 0.5F;
            int icCol = ColorUtil.overCol(t.iconColor, isQuit ? 0xFFFCA5A5 : t.accentColor, h * 0.85F);
            GuiTextureRenderer.draw(matrix, BTN_ICONS[idx], iconX, iconY, iconSz, iconSz, icCol, 0.0F, FilterMode.LINEAR);

            // Button label
            int txtCol = ColorUtil.overCol(t.textColor, isQuit ? 0xFFFFE4E6 : t.textColor, h * 0.5F);
            btnFont.drawLeftInRow(matrix, BTN_LABELS[idx], bx + 27.0F * this.uiScale, by, this.btnH, txtCol);
            st.popMatrix();
         });
      }

      // 2 Circular Social Buttons (Telegram + Discord)
      float socialProg = UiAnim.outCubic(Math.clamp((this.openTime - 0.36F) / 0.44F, 0.0F, 1.0F));
      float[] sxs = {this.tgX, this.dcX};
      Identifier[] sIcons = {ICON_TELEGRAM, ICON_DISCORD};
      int[] sGlows = {0xFF2AABEE, 0xFF5865F2};
      String[] sTips = {"Telegram", "Discord"};
      FontRenderer tipFont = Fonts.getSize(Math.max(9, Math.round(10.0F * this.uiScale)), Fonts.Type.INTER_BOLD);

      MathUtil.setAlpha(socialProg, () -> {
         for (int i = 0; i < 2; i++) {
            float sx = sxs[i];
            float sy = this.socialY + (1.0F - socialProg) * 10.0F;
            boolean hov = interactive && mouseX >= sx && mouseX <= sx + this.socialSize && mouseY >= this.socialY && mouseY <= this.socialY + this.socialSize;
            this.socialHover[i] = UiAnim.approach(this.socialHover[i], hov ? 1.0F : 0.0F, dt, 14.0F);
            float h = this.socialHover[i];
            float liftY = sy - h * 2.5F * this.uiScale;
            float rad = this.socialSize * 0.5F;
            float sc = 1.0F + h * 0.10F;
            float cx = sx + rad;
            float cy = liftY + rad;

            Matrix3x2fStack st = (Matrix3x2fStack)matrix;
            st.pushMatrix();
            st.translate(cx, cy);
            st.scale(sc, sc);
            st.translate(-cx, -cy);

            if (h > 0.03F) {
               rectangle.render(
                  ShapeProperties.create(matrix, sx - 2.0F, liftY - 2.0F, this.socialSize + 4.0F, this.socialSize + 4.0F)
                     .round(rad + 2.0F)
                     .color(ColorUtil.multAlpha(sGlows[i], h * 0.30F))
                     .build()
               );
            }
            int bg = ColorUtil.overCol(t.socialBg, t.socialHoverBg, h);
            int border = ColorUtil.overCol(t.socialBorder, sGlows[i], h * 0.9F);
            rectangle.render(
               ShapeProperties.create(matrix, sx, liftY, this.socialSize, this.socialSize)
                  .round(rad)
                  .thickness(0.85F)
                  .outlineColor(border)
                  .color(bg)
                  .build()
            );
            float icSz = this.socialSize * 0.52F;
            int icCol = ColorUtil.overCol(t.socialIconColor, 0xFFFFFFFF, h * (t.lightTheme ? 0.0F : 1.0F));
            if (t.lightTheme && h > 0.05F) {
               icCol = ColorUtil.overCol(t.socialIconColor, sGlows[i], h);
            }
            GuiTextureRenderer.draw(
               matrix, sIcons[i], sx + (this.socialSize - icSz) * 0.5F, liftY + (this.socialSize - icSz) * 0.5F, icSz, icSz, icCol, 0.0F, FilterMode.LINEAR
            );
            st.popMatrix();

            if (h > 0.08F) {
               int tipCol = ColorUtil.multAlpha(t.textColor, h * 0.92F);
               tipFont.drawCenteredInRow(matrix, sTips[i], sx - 16.0F, this.socialY + this.socialSize + 4.0F * this.uiScale, this.socialSize + 32.0F, 12.0F, tipCol);
            }
         }
      });
   }

   private void renderGalleryPill(Object matrix, float sw, float sh, float dt, int mouseX, int mouseY, float visAlpha) {
      MainMenuTheme t = this.shownTheme;
      boolean hov = !this.galleryOpen && !this.altModalOpen
         && mouseX >= this.pillX && mouseX <= this.pillX + this.pillW && mouseY >= this.pillY && mouseY <= this.pillY + this.pillH;
      this.pillHover = UiAnim.approach(this.pillHover, hov ? 1.0F : 0.0F, dt, 13.0F);
      float ent = UiAnim.outCubic(Math.clamp((this.openTime - 0.42F) / 0.42F, 0.0F, 1.0F));
      float h = this.pillHover;
      float slideY = (1.0F - ent * visAlpha) * 20.0F - h * 2.0F * this.uiScale;

      MathUtil.setAlpha(ent * visAlpha, () -> {
         float py = this.pillY + slideY;
         float r = this.pillH * 0.5F;
         if (t.lightTheme || h > 0.04F) {
            rectangle.render(
               ShapeProperties.create(matrix, this.pillX, py + 1.8F, this.pillW, this.pillH)
                  .round(r)
                  .color(ColorUtil.multAlpha(0xFF000000, t.lightTheme ? 0.14F : 0.25F + h * 0.18F))
                  .build()
            );
         }
         int bg = ColorUtil.overCol(t.btnBg, t.btnHoverBg, h);
         int border = ColorUtil.overCol(t.btnBorder, t.btnHoverBorder, h);
         rectangle.render(
            ShapeProperties.create(matrix, this.pillX, py, this.pillW, this.pillH)
               .round(r)
               .thickness(0.85F)
               .outlineColor(border)
               .color(bg)
               .build()
         );

         float icSz = 11.0F * this.uiScale;
         GuiTextureRenderer.draw(
            matrix, ICON_GALLERY, this.pillX + 9.0F * this.uiScale, py + (this.pillH - icSz) * 0.5F, icSz, icSz,
            ColorUtil.overCol(t.iconColor, t.accentColor, h), 0.0F, FilterMode.LINEAR
         );

         FontRenderer pf = Fonts.getSize(Math.max(10, Math.round(11.5F * this.uiScale)), Fonts.Type.INTER_BOLD);
         float labelX = this.pillX + 24.0F * this.uiScale;
         pf.drawLeftInRow(matrix, "Темы меню", labelX, py, this.pillH, t.textColor);

         float badgeW = pf.getStringWidth(this.activeTheme.displayName) + 12.0F * this.uiScale;
         float badgeH = this.pillH - 6.0F * this.uiScale;
         float badgeX = this.pillX + this.pillW - badgeW - 3.5F * this.uiScale;
         float badgeY = py + 3.0F * this.uiScale;
         rectangle.render(
            ShapeProperties.create(matrix, badgeX, badgeY, badgeW, badgeH)
               .round(badgeH * 0.5F)
               .color(ColorUtil.multAlpha(t.accentColor, t.lightTheme ? 0.14F : 0.22F))
               .build()
         );
         pf.drawCenteredInRow(matrix, this.activeTheme.displayName, badgeX, badgeY, badgeW, badgeH, t.lightTheme ? t.textColor : t.accentColor);
      });
   }

   private void renderGalleryOverlay(Object matrix, float sw, float sh, float dt, int mouseX, int mouseY) {
      float a = UiAnim.outCubic(this.galleryAnim);
      float flyOffset = (1.0F - a) * 145.0F * this.uiScale;

      // Soft bottom-heavy vignette so live full-screen preview remains visible above
      int scrimTop = ColorUtil.multAlpha(0xFF04060A, a * 0.22F);
      int scrimBot = ColorUtil.multAlpha(0xFF04060A, a * 0.78F);
      rectangle.render(ShapeProperties.create(matrix, 0.0F, 0.0F, sw, sh).color(scrimBot, scrimTop, scrimBot, scrimTop).build());

      MainMenuTheme[] themes = MainMenuTheme.values();
      this.cardBaseW = Math.min(sw * 0.31F, 198.0F * this.uiScale);
      this.cardBaseH = this.cardBaseW * (9.0F / 16.0F);
      float centerX = sw * 0.5F;
      this.galleryCenterY = sh - this.cardBaseH * 0.5F - 66.0F * this.uiScale + flyOffset;

      // Header label floating above carousel
      FontRenderer titleFont = Fonts.getSize(Math.max(12, Math.round(14.5F * this.uiScale)), Fonts.Type.INTER_BOLD);
      FontRenderer subFont = Fonts.getSize(Math.max(10, Math.round(10.5F * this.uiScale)), Fonts.Type.INTER_DEFAULT);
      float hdrY = this.galleryCenterY - this.cardBaseH * 0.5F - 30.0F * this.uiScale;
      MathUtil.setAlpha(a, () -> {
         titleFont.drawCenteredInRow(matrix, "Выберите стиль меню", 0.0F, hdrY, sw, 18.0F * this.uiScale, 0xFFFFFFFF);
         subFont.drawCenteredInRow(matrix, "Листайте колёсиком, свайпом или стрелками", 0.0F, hdrY + 14.0F * this.uiScale, sw, 14.0F * this.uiScale, 0xFFD0D6E2);
      });

      // Z-order: draw farthest cards first, focused center card last
      Integer[] order = new Integer[themes.length];
      for (int i = 0; i < themes.length; i++) order[i] = i;
      java.util.Arrays.sort(order, (i1, i2) -> Float.compare(Math.abs(i2 - this.carouselPos), Math.abs(i1 - this.carouselPos)));

      FontRenderer cardTitleFont = Fonts.getSize(Math.max(10, Math.round(12.0F * this.uiScale)), Fonts.Type.INTER_BOLD);
      FontRenderer cardSubFont = Fonts.getSize(Math.max(9, Math.round(9.5F * this.uiScale)), Fonts.Type.INTER_DEFAULT);

      MathUtil.setAlpha(a, () -> {
         for (int idx : order) {
            MainMenuTheme th = themes[idx];
            float d = idx - this.carouselPos;
            float absD = Math.abs(d);
            if (absD > 2.6F) continue;

            float scale = 1.0F / (1.0F + absD * 0.25F);
            float cw = this.cardBaseW * scale;
            float ch = this.cardBaseH * scale;
            float cx = centerX + d * (this.cardBaseW * 0.84F);
            float cy = this.galleryCenterY + absD * 10.0F * this.uiScale;
            float x = cx - cw * 0.5F;
            float y = cy - ch * 0.5F;
            float alphaCard = Math.clamp(1.0F - absD * 0.26F, 0.25F, 1.0F);
            boolean focused = idx == this.galleryIdx;
            boolean isSaved = th == this.activeTheme;

            // Shadow
            rectangle.render(
               ShapeProperties.create(matrix, x - 1.5F, y + 4.0F * this.uiScale, cw + 3.0F, ch + 3.0F)
                  .round(10.0F * scale)
                  .color(ColorUtil.multAlpha(0xFF000000, alphaCard * (focused ? 0.62F : 0.36F)))
                  .build()
            );

            // Outer glowing border for focused card
            int borderCol = focused
               ? th.accentColor
               : ColorUtil.multAlpha(0xFFFFFFFF, 0.24F * alphaCard);
            rectangle.render(
               ShapeProperties.create(matrix, x - 1.4F, y - 1.4F, cw + 2.8F, ch + 2.8F)
                  .round(10.5F * scale)
                  .color(borderCol)
                  .build()
            );

            // Crisp preview thumbnail with rounded corners
            int imgTint = (Math.clamp(Math.round(alphaCard * 255.0F), 0, 255) << 24) | 0x00FFFFFF;
            GuiTextureRenderer.draw(matrix, th.thumbTex, x, y, cw, ch, imgTint, 9.0F * scale, FilterMode.LINEAR);

            // Active saved badge in top-right of thumbnail
            if (isSaved) {
               String activeTxt = "Активна";
               float bw = cardSubFont.getStringWidth(activeTxt) + 10.0F * scale;
               float bh = 13.0F * scale;
               float bx = x + cw - bw - 6.0F * scale;
               float by = y + 6.0F * scale;
               rectangle.render(ShapeProperties.create(matrix, bx, by, bw, bh).round(bh * 0.5F).color(0xCC0D1117).build());
               cardSubFont.drawCenteredInRow(matrix, activeTxt, bx, by, bw, bh, 0xFF4ADE80);
            }

            // Bottom frosted caption strip inside thumbnail
            float capH = 26.0F * scale;
            rectangle.render(
               ShapeProperties.create(matrix, x, y + ch - capH, cw, capH)
                  .round(0.0F, 9.0F * scale, 0.0F, 9.0F * scale)
                  .color(ColorUtil.multAlpha(0xFF0A0D14, alphaCard * 0.78F))
                  .build()
            );
            cardTitleFont.drawLeftInRow(matrix, th.displayName, x + 8.0F * scale, y + ch - capH + 2.0F * scale, 13.0F * scale, ColorUtil.multAlpha(0xFFFFFFFF, alphaCard));
            cardSubFont.drawLeftInRow(matrix, th.subtitle, x + 8.0F * scale, y + ch - 12.0F * scale, 11.0F * scale, ColorUtil.multAlpha(0xFFD0D6E2, alphaCard * 0.9F));
         }

         // Left / Right chevron buttons flanking the center card
         this.arrowSize = 24.0F * this.uiScale;
         this.prevArrowX = centerX - this.cardBaseW * 0.5F - this.arrowSize - 12.0F * this.uiScale;
         this.nextArrowX = centerX + this.cardBaseW * 0.5F + 12.0F * this.uiScale;
         this.prevArrowY = this.galleryCenterY - this.arrowSize * 0.5F;
         this.nextArrowY = this.prevArrowY;

         drawArrowBtn(matrix, this.prevArrowX, this.prevArrowY, this.arrowSize, "‹", mouseX, mouseY, this.galleryIdx > 0);
         drawArrowBtn(matrix, this.nextArrowX, this.nextArrowY, this.arrowSize, "›", mouseX, mouseY, this.galleryIdx < themes.length - 1);

         // Pagination dots + Select button below center card
         float ctrlY = this.galleryCenterY + this.cardBaseH * 0.5F + 12.0F * this.uiScale;
         this.dotsCenterY = ctrlY + 4.0F * this.uiScale;
         float dotGap = 6.0F * this.uiScale;
         float totalDotsW = 0.0F;
         for (int i = 0; i < themes.length; i++) {
            float act = Math.clamp(1.0F - Math.abs(i - this.carouselPos), 0.0F, 1.0F);
            totalDotsW += (5.0F + 11.0F * act) * this.uiScale + (i + 1 < themes.length ? dotGap : 0.0F);
         }
         float dx = centerX - totalDotsW * 0.5F;
         for (int i = 0; i < themes.length; i++) {
            float act = Math.clamp(1.0F - Math.abs(i - this.carouselPos), 0.0F, 1.0F);
            float dw = (5.0F + 11.0F * act) * this.uiScale;
            float dh = 4.5F * this.uiScale;
            int col = ColorUtil.overCol(0x66FFFFFF, themes[this.galleryIdx].accentColor, act);
            rectangle.render(ShapeProperties.create(matrix, dx, this.dotsCenterY - dh * 0.5F, dw, dh).round(dh * 0.5F).color(col).build());
            dx += dw + dotGap;
         }

         this.selectBtnW = 98.0F * this.uiScale;
         this.selectBtnH = 22.0F * this.uiScale;
         this.selectBtnX = centerX - this.selectBtnW * 0.5F;
         this.selectBtnY = ctrlY + 13.0F * this.uiScale;
         boolean selHov = mouseX >= this.selectBtnX && mouseX <= this.selectBtnX + this.selectBtnW
            && mouseY >= this.selectBtnY && mouseY <= this.selectBtnY + this.selectBtnH;
         MainMenuTheme focusTheme = themes[this.galleryIdx];
         int btnFill = selHov ? focusTheme.accentColor : ColorUtil.multAlpha(focusTheme.accentColor, 0.85F);
         int btnTxt = focusTheme.lightTheme ? 0xFFFFFFFF : 0xFF0E1117;
         if (focusTheme == MainMenuTheme.CAT) {
            btnFill = selHov ? 0xFFFFFFFF : 0xE6F2F4F8;
            btnTxt = 0xFF1A1E26;
         }
         rectangle.render(
            ShapeProperties.create(matrix, this.selectBtnX, this.selectBtnY, this.selectBtnW, this.selectBtnH)
               .round(this.selectBtnH * 0.5F)
               .color(btnFill)
               .build()
         );
         String selLabel = focusTheme == this.activeTheme ? "Оставить" : "Выбрать";
         cardTitleFont.drawCenteredInRow(matrix, selLabel, this.selectBtnX, this.selectBtnY, this.selectBtnW, this.selectBtnH, btnTxt);
      });
   }

   private void drawArrowBtn(Object matrix, float x, float y, float size, String glyph, int mouseX, int mouseY, boolean enabled) {
      boolean hov = enabled && mouseX >= x && mouseX <= x + size && mouseY >= y && mouseY <= y + size;
      int bg = enabled ? (hov ? 0xD828303E : 0xB012161E) : 0x5512161E;
      int border = enabled ? (hov ? 0xAAFFFFFF : 0x44FFFFFF) : 0x1AFFFFFF;
      rectangle.render(ShapeProperties.create(matrix, x, y, size, size).round(size * 0.5F).thickness(0.8F).outlineColor(border).color(bg).build());
      Fonts.getSize(Math.max(14, Math.round(18.0F * this.uiScale)), Fonts.Type.INTER_BOLD)
         .drawCenteredInRow(matrix, glyph, x, y - 1.0F * this.uiScale, size, size, enabled ? 0xFFFFFFFF : 0x55FFFFFF);
   }

   private void renderAltModal(Object matrix, float sw, float sh, int mouseX, int mouseY) {
      float a = UiAnim.outCubic(this.altModalAnim);
      rectangle.render(ShapeProperties.create(matrix, 0.0F, 0.0F, sw, sh).color(ColorUtil.multAlpha(0xFF000000, a * 0.58F)).build());

      this.altModalW = 240.0F * this.uiScale;
      this.altModalH = 176.0F * this.uiScale;
      this.altModalX = (sw - this.altModalW) * 0.5F;
      this.altModalY = (sh - this.altModalH) * 0.5F + (1.0F - a) * 24.0F;

      MathUtil.setAlpha(a, () -> {
         rectangle.render(
            ShapeProperties.create(matrix, this.altModalX, this.altModalY, this.altModalW, this.altModalH)
               .round(12.0F)
               .thickness(0.9F)
               .outlineColor(0x38FFFFFF)
               .color(0xE812151C)
               .build()
         );
         FontRenderer tf = Fonts.getSize(Math.max(12, Math.round(13.5F * this.uiScale)), Fonts.Type.INTER_BOLD);
         FontRenderer sf = Fonts.getSize(Math.max(10, Math.round(11.0F * this.uiScale)), Fonts.Type.INTER_DEFAULT);
         tf.drawLeftInRow(matrix, "Alt Manager (Offline)", this.altModalX + 12.0F, this.altModalY + 8.0F, 18.0F, 0xFFFFFFFF);
         String curName = mc.getUser() != null ? mc.getUser().getName() : "Player";
         sf.drawLeftInRow(matrix, "Текущий: " + curName, this.altModalX + 12.0F, this.altModalY + 24.0F, 14.0F, 0xFFA6C8FF);

         // Close X
         sf.drawCenteredInRow(matrix, "×", this.altModalX + this.altModalW - 24.0F, this.altModalY + 8.0F, 16.0F, 16.0F, 0xFFD0D6E2);

         // Input box
         float ix = this.altModalX + 12.0F;
         float iy = this.altModalY + 44.0F;
         float iw = this.altModalW - 84.0F;
         float ih = 22.0F;
         rectangle.render(
            ShapeProperties.create(matrix, ix, iy, iw, ih)
               .round(6.0F)
               .thickness(0.8F)
               .outlineColor(this.altInputFocused ? 0xFFA6C8FF : 0x33FFFFFF)
               .color(0xAA0A0C12)
               .build()
         );
         String shown = this.altInput + (this.altInputFocused && (System.currentTimeMillis() / 500L) % 2L == 0L ? "|" : "");
         sf.drawLeftInRow(matrix, shown.isEmpty() ? "Введите ник..." : shown, ix + 7.0F, iy, ih, shown.isEmpty() ? 0xFF7B8394 : 0xFFFFFFFF);

         // Login button
         float lx = ix + iw + 6.0F;
         float lw = 54.0F;
         rectangle.render(ShapeProperties.create(matrix, lx, iy, lw, ih).round(6.0F).color(0xFF4F7DF3).build());
         sf.drawCenteredInRow(matrix, "Войти", lx, iy, lw, ih, 0xFFFFFFFF);

         // Saved accounts list
         List<AccountManager.AccountEntry> accounts = AccountManager.listAccounts();
         float ry = iy + ih + 10.0F;
         for (int i = 0; i < Math.min(4, accounts.size()); i++) {
            String uname = accounts.get(i).username();
            boolean rowHov = mouseX >= ix && mouseX <= this.altModalX + this.altModalW - 12.0F && mouseY >= ry && mouseY <= ry + 20.0F;
            rectangle.render(ShapeProperties.create(matrix, ix, ry, this.altModalW - 24.0F, 20.0F).round(5.0F).color(rowHov ? 0x33FFFFFF : 0x16FFFFFF).build());
            sf.drawLeftInRow(matrix, uname, ix + 8.0F, ry, 20.0F, uname.equalsIgnoreCase(curName) ? 0xFF4ADE80 : 0xFFE6EAF2);
            sf.drawCenteredInRow(matrix, "×", this.altModalX + this.altModalW - 30.0F, ry, 14.0F, 20.0F, 0xFFF87171);
            ry += 23.0F;
         }
         if (accounts.isEmpty()) {
            sf.drawCenteredInRow(matrix, "Сохранённых аккаунтов пока нет", ix, ry + 16.0F, this.altModalW - 24.0F, 18.0F, 0xFF8B93A4);
         }
      });
   }

   private void renderAmbientParticles(Object matrix, float sw, float sh, float dt, MainMenuTheme t) {
      if (!this.particlesSeeded) {
         this.particlesSeeded = true;
         for (AmbientParticle p : this.particles) {
            this.resetParticle(p, sw, sh, true);
         }
      }
      for (AmbientParticle p : this.particles) {
         p.phase += dt * 1.4F;
         switch (t.particleMode) {
            case SNOW -> {
               p.x += (p.vx * 0.4F + Mth.sin(p.phase) * 7.0F) * dt;
               p.y += (18.0F + p.vy * 18.0F) * dt;
            }
            case EMBERS -> {
               p.x += Mth.sin(p.phase) * 8.0F * dt;
               p.y -= (8.0F + p.vy * 10.0F) * dt;
            }
            case MIST -> {
               p.x += (6.0F + p.vx * 5.0F) * dt;
               p.y += Mth.sin(p.phase * 0.6F) * 3.0F * dt;
            }
            case PETALS -> {
               p.x += (5.0F + Mth.sin(p.phase) * 6.0F) * dt;
               p.y += (7.0F + p.vy * 6.0F) * dt;
            }
            case PIXELS -> {
               p.x += Mth.sin(p.phase * 0.8F) * 2.0F * dt;
               p.y -= (5.0F + p.vy * 6.0F) * dt;
            }
         }
         if (p.y > sh + 12.0F || p.y < -12.0F || p.x > sw + 12.0F || p.x < -12.0F) {
            this.resetParticle(p, sw, sh, false);
         }
         float twinkle = 0.55F + 0.45F * Mth.sin(p.phase * 2.2F);
         int rgb = switch (t.particleMode) {
            case EMBERS -> 0xFFFFD8A6;
            case MIST -> 0xFFC5D5CF;
            case SNOW -> 0xFFEBF3FF;
            case PETALS -> 0xFF94A3B8;
            case PIXELS -> 0xFFFFFFFF;
         };
         int argb = ColorUtil.multAlpha(rgb, p.alpha * twinkle);
         float round = t.particleMode == MainMenuTheme.ParticleMode.PIXELS ? 0.5F : p.size * 0.5F;
         rectangle.render(ShapeProperties.create(matrix, p.x, p.y, p.size, p.size).round(round).color(argb).build());
      }
   }

   private void resetParticle(AmbientParticle p, float sw, float sh, boolean randomPos) {
      p.phase = this.rng.nextFloat() * 6.283185F;
      p.size = 1.2F + this.rng.nextFloat() * 2.4F;
      p.alpha = 0.14F + this.rng.nextFloat() * 0.36F;
      p.vx = 0.4F + this.rng.nextFloat() * 1.4F;
      p.vy = 0.4F + this.rng.nextFloat() * 1.2F;
      p.x = this.rng.nextFloat() * sw;
      p.y = randomPos ? this.rng.nextFloat() * sh : (this.rng.nextBoolean() ? -6.0F : sh + 6.0F);
   }

   private void openAltManager() {
      try {
         Class<?> cls = Class.forName("ru.vidtu.ias.screen.AccountScreen");
         Screen screen = (Screen)cls.getConstructor(Screen.class).newInstance(this);
         mc.setScreen(screen);
         return;
      } catch (Throwable ignored) {
      }
      this.altModalOpen = true;
      this.altInputFocused = true;
   }

   private void openUrl(String url) {
      try {
         Util.getPlatform().openUri(url);
      } catch (Throwable ignored) {
      }
      SoundManager.playSound(SoundManager.OPEN_GUI);
   }

   private void setGalleryIndex(int idx) {
      MainMenuTheme[] themes = MainMenuTheme.values();
      int clamped = Math.clamp(idx, 0, themes.length - 1);
      if (clamped != this.galleryIdx) {
         this.galleryIdx = clamped;
         this.previewTheme(themes[clamped]);
      }
   }

   private void closeGalleryCancel() {
      this.galleryOpen = false;
      this.draggingCarousel = false;
      this.previewTheme(this.activeTheme);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
      double mx = click.x();
      double my = click.y();
      int button = click.button();

      if (this.altModalOpen) {
         if (button != 0) return true;
         // Close button
         if (mx >= this.altModalX + this.altModalW - 26 && mx <= this.altModalX + this.altModalW - 6 && my >= this.altModalY + 6 && my <= this.altModalY + 26) {
            this.altModalOpen = false;
            this.altInputFocused = false;
            return true;
         }
         float ix = this.altModalX + 12.0F;
         float iy = this.altModalY + 44.0F;
         float iw = this.altModalW - 84.0F;
         float ih = 22.0F;
         if (mx >= ix && mx <= ix + iw && my >= iy && my <= iy + ih) {
            this.altInputFocused = true;
            return true;
         }
         float lx = ix + iw + 6.0F;
         if (mx >= lx && mx <= lx + 54.0F && my >= iy && my <= iy + ih) {
            if (!this.altInput.isBlank()) {
               AccountManager.loginOffline(this.altInput.trim());
               this.altInput = "";
            }
            return true;
         }
         List<AccountManager.AccountEntry> accounts = AccountManager.listAccounts();
         float ry = iy + ih + 10.0F;
         for (int i = 0; i < Math.min(4, accounts.size()); i++) {
            String uname = accounts.get(i).username();
            if (mx >= this.altModalX + this.altModalW - 32.0F && mx <= this.altModalX + this.altModalW - 12.0F && my >= ry && my <= ry + 20.0F) {
               AccountManager.removeAccount(uname);
               return true;
            }
            if (mx >= ix && mx <= this.altModalX + this.altModalW - 32.0F && my >= ry && my <= ry + 20.0F) {
               AccountManager.loginOffline(uname);
               return true;
            }
            ry += 23.0F;
         }
         if (mx < this.altModalX || mx > this.altModalX + this.altModalW || my < this.altModalY || my > this.altModalY + this.altModalH) {
            this.altModalOpen = false;
            this.altInputFocused = false;
         }
         return true;
      }

      if (this.galleryOpen) {
         if (button != 0) return true;
         MainMenuTheme[] themes = MainMenuTheme.values();

         // Arrow buttons
         if (mx >= this.prevArrowX && mx <= this.prevArrowX + this.arrowSize && my >= this.prevArrowY && my <= this.prevArrowY + this.arrowSize) {
            this.setGalleryIndex(this.galleryIdx - 1);
            return true;
         }
         if (mx >= this.nextArrowX && mx <= this.nextArrowX + this.arrowSize && my >= this.nextArrowY && my <= this.nextArrowY + this.arrowSize) {
            this.setGalleryIndex(this.galleryIdx + 1);
            return true;
         }

         // Select button
         if (mx >= this.selectBtnX && mx <= this.selectBtnX + this.selectBtnW && my >= this.selectBtnY && my <= this.selectBtnY + this.selectBtnH) {
            this.confirmTheme(themes[this.galleryIdx]);
            return true;
         }

         // Cards: start drag or click
         float topBound = this.galleryCenterY - this.cardBaseH * 0.5F - 14.0F * this.uiScale;
         float botBound = this.galleryCenterY + this.cardBaseH * 0.5F + 14.0F * this.uiScale;
         if (my >= topBound && my <= botBound) {
            this.draggingCarousel = true;
            this.dragStartX = mx;
            this.dragStartCarousel = this.carouselPos;
            this.dragMoved = false;
            return true;
         }

         // Click outside upper area cancels
         if (my < topBound - 32.0F * this.uiScale) {
            this.closeGalleryCancel();
            return true;
         }
         return true;
      }

      if (button != 0) {
         return super.mouseClicked(click, doubleClick);
      }

      // Bottom-center gallery pill
      if (mx >= this.pillX && mx <= this.pillX + this.pillW && my >= this.pillY && my <= this.pillY + this.pillH) {
         this.galleryOpen = true;
         this.galleryIdx = this.activeTheme.ordinal();
         this.carouselPos = this.galleryIdx;
         SoundManager.playSound(SoundManager.OPEN_GUI);
         return true;
      }

      // Social buttons
      if (mx >= this.tgX && mx <= this.tgX + this.socialSize && my >= this.socialY && my <= this.socialY + this.socialSize) {
         this.openUrl(URL_TELEGRAM);
         return true;
      }
      if (mx >= this.dcX && mx <= this.dcX + this.socialSize && my >= this.socialY && my <= this.socialY + this.socialSize) {
         this.openUrl(URL_DISCORD);
         return true;
      }

      // 5 Main Buttons
      for (int i = 0; i < BTN_LABELS.length; i++) {
         float by = this.btnStartY + i * (this.btnH + this.btnGap);
         if (mx >= this.colX && mx <= this.colX + this.colW && my >= by && my <= by + this.btnH) {
            this.btnPress[i] = 1.0F;
            switch (i) {
               case 0 -> mc.setScreen(new SelectWorldScreen(this));
               case 1 -> mc.setScreen(new JoinMultiplayerScreen(this));
               case 2 -> this.openAltManager();
               case 3 -> mc.setScreen(new OptionsScreen(this, mc.options));
               case 4 -> mc.stop();
            }
            return true;
         }
      }

      return super.mouseClicked(click, doubleClick);
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent click, double deltaX, double deltaY) {
      if (this.draggingCarousel) {
         double dx = click.x() - this.dragStartX;
         if (Math.abs(dx) > 4.0) {
            this.dragMoved = true;
         }
         int maxIdx = MainMenuTheme.values().length - 1;
         float stepPx = Math.max(40.0F, this.cardBaseW * 0.84F);
         this.carouselPos = Math.clamp(this.dragStartCarousel - (float)dx / stepPx, -0.35F, maxIdx + 0.35F);
         int nearest = Math.clamp(Math.round(this.carouselPos), 0, maxIdx);
         if (nearest != this.galleryIdx) {
            this.setGalleryIndex(nearest);
         }
         return true;
      }
      return super.mouseDragged(click, deltaX, deltaY);
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent click) {
      if (this.draggingCarousel) {
         this.draggingCarousel = false;
         if (!this.dragMoved) {
            // Check which card was clicked
            float sw = Math.max(1.0F, window.getGuiScaledWidth());
            float centerX = sw * 0.5F;
            MainMenuTheme[] themes = MainMenuTheme.values();
            int hitIdx = -1;
            float bestDist = Float.MAX_VALUE;
            for (int i = 0; i < themes.length; i++) {
               float d = i - this.carouselPos;
               float scale = 1.0F / (1.0F + Math.abs(d) * 0.25F);
               float cw = this.cardBaseW * scale;
               float cx = centerX + d * (this.cardBaseW * 0.84F);
               if (click.x() >= cx - cw * 0.5F && click.x() <= cx + cw * 0.5F) {
                  float dist = Math.abs((float)click.x() - cx);
                  if (dist < bestDist) {
                     bestDist = dist;
                     hitIdx = i;
                  }
               }
            }
            if (hitIdx >= 0) {
               if (hitIdx == this.galleryIdx) {
                  this.confirmTheme(themes[hitIdx]);
               } else {
                  this.setGalleryIndex(hitIdx);
               }
            }
         }
         return true;
      }
      return super.mouseReleased(click);
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
      if (this.galleryOpen) {
         double delta = Math.abs(vertical) >= Math.abs(horizontal) ? -vertical : -horizontal;
         if (delta > 0.1) {
            this.setGalleryIndex(this.galleryIdx + 1);
         } else if (delta < -0.1) {
            this.setGalleryIndex(this.galleryIdx - 1);
         }
         return true;
      }
      return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
   }

   @Override
   public boolean keyPressed(KeyEvent input) {
      int key = input.input();
      if (this.altModalOpen) {
         if (key == GLFW.GLFW_KEY_ESCAPE) {
            this.altModalOpen = false;
            this.altInputFocused = false;
            return true;
         }
         if (this.altInputFocused) {
            if (key == GLFW.GLFW_KEY_ENTER && !this.altInput.isBlank()) {
               AccountManager.loginOffline(this.altInput.trim());
               this.altInput = "";
               return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE && !this.altInput.isEmpty()) {
               this.altInput = this.altInput.substring(0, this.altInput.length() - 1);
               return true;
            }
         }
         return true;
      }

      if (this.galleryOpen) {
         if (key == GLFW.GLFW_KEY_ESCAPE) {
            this.closeGalleryCancel();
            return true;
         }
         if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_A) {
            this.setGalleryIndex(this.galleryIdx - 1);
            return true;
         }
         if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_D) {
            this.setGalleryIndex(this.galleryIdx + 1);
            return true;
         }
         if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_SPACE) {
            this.confirmTheme(MainMenuTheme.values()[this.galleryIdx]);
            return true;
         }
         return true;
      }

      if (key == GLFW.GLFW_KEY_TAB) {
         this.galleryOpen = true;
         this.galleryIdx = this.activeTheme.ordinal();
         this.carouselPos = this.galleryIdx;
         SoundManager.playSound(SoundManager.OPEN_GUI);
         return true;
      }
      return super.keyPressed(input);
   }

   @Override
   public boolean charTyped(CharacterEvent input) {
      if (this.altModalOpen && this.altInputFocused && input.isAllowedChatCharacter()) {
         String s = input.codepointAsString();
         if (!s.isEmpty() && this.altInput.length() < 16) {
            this.altInput += s.charAt(0);
         }
         return true;
      }
      return super.charTyped(input);
   }
}
