package dev.nevervisuals.implement.menu.title;

import com.mojang.blaze3d.textures.FilterMode;
import java.util.EnumMap;
import java.util.List;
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
import dev.nevervisuals.implement.menu.title.MainMenuLayout.ElementTransform;
import dev.nevervisuals.implement.menu.title.MainMenuLayout.LayoutPreset;
import dev.nevervisuals.implement.menu.title.MainMenuLayout.MenuElementId;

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
   private static final MenuElementId[] ALL_ELEMENTS = MenuElementId.values();

   private static final float[] SLIDER_MIN = {0.45F, 0.55F, 0.60F, -180.0F, 0.0F, 0.25F};
   private static final float[] SLIDER_MAX = {2.20F, 2.00F, 2.00F, 180.0F, 2.20F, 1.00F};
   private static final String[] SLIDER_LABELS = {"Размер", "Ширина", "Высота", "Поворот", "Скругл.", "Прозр."};

   private MainMenuTheme activeTheme;
   private MainMenuTheme shownTheme;
   private MainMenuTheme prevTheme;
   private float bgFade = 1.0F;

   private MainMenuLayout layout;
   private final float[] animCx = new float[ALL_ELEMENTS.length];
   private final float[] animCy = new float[ALL_ELEMENTS.length];
   private boolean animInitialized = false;
   private final EnumMap<MenuElementId, ElementTransform> activeTransforms = new EnumMap<>(MenuElementId.class);

   private long lastNanos = 0L;
   private float openTime = 0.0F;
   private float parX = 0.0F;
   private float parY = 0.0F;
   private float sw = 640.0F;
   private float sh = 360.0F;
   private float uiScale = 1.0F;

   private final float[] btnHover = new float[5];
   private final float[] btnPress = new float[5];
   private final float[] btnShimmer = new float[5];
   private final float[] socialHover = new float[2];
   private float pillHover = 0.0F;
   private float editPillHover = 0.0F;

   // Bottom dual pills
   private float themePillX, themePillY, themePillW, themePillH;
   private float editPillX, editPillY, editPillW, editPillH;

   // Top-right New / Old main menu mode toggle
   private final NewMainMenuRenderer newMenu = new NewMainMenuRenderer();
   private boolean newMode = MainMenuStore.isNewMode();
   private float modePillX, modePillY, modePillW, modePillH;

   // Gallery state
   private boolean galleryOpen = false;
   private boolean galleryOpenedOnce = false;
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

   // Editor state
   private enum DragMode {
      NONE, MOVE, SCALE_CORNER, SCALE_WIDTH, SCALE_HEIGHT, ROTATE, SLIDER
   }

   private boolean editorOpen = false;
   private float editorAnim = 0.0F;
   private MenuElementId selectedElement = MenuElementId.BTN_SINGLEPLAYER;
   private MenuElementId hoveredEditorElement = null;
   private boolean editorGroupMode = false;
   private DragMode dragMode = DragMode.NONE;
   private int activeSlider = -1;
   private float dragMouseStartX, dragMouseStartY;
   private float dragStartCx, dragStartCy;
   private float dragStartDist = 1.0F;
   private float dragStartAngleRad = 0.0F;
   private ElementTransform dragStartTransform;
   private final EnumMap<MenuElementId, ElementTransform> dragGroupSnapshot = new EnumMap<>(MenuElementId.class);
   private float groupCx, groupCy;
   private Float snapLineX = null;
   private Float snapLineY = null;

   // Cached editor UI hitboxes
   private static final class HitRect {
      float x, y, w, h;
      void set(float x, float y, float w, float h) {
         this.x = x; this.y = y; this.w = w; this.h = h;
      }
      boolean contains(double mx, double my) {
         return mx >= this.x && mx <= this.x + this.w && my >= this.y && my <= this.y + this.h;
      }
   }

   private final HitRect topBarRect = new HitRect();
   private final HitRect[] presetChipRects = new HitRect[LayoutPreset.values().length];
   private final HitRect groupChipRect = new HitRect();
   private final HitRect snapChipRect = new HitRect();
   private final HitRect resetChipRect = new HitRect();
   private final HitRect doneChipRect = new HitRect();

   private final HitRect inspectorRect = new HitRect();
   private final HitRect inspPrevRect = new HitRect();
   private final HitRect inspNextRect = new HitRect();
   private final HitRect inspZeroRotRect = new HitRect();
   private final HitRect inspVisibleRect = new HitRect();
   private final HitRect[] sliderRects = new HitRect[6];
   private final HitRect[] sliderTrackRects = new HitRect[6];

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
      this.layout = MainMenuStore.getLayout();
      this.galleryIdx = this.activeTheme.ordinal();
      this.carouselPos = this.galleryIdx;
      for (int i = 0; i < this.presetChipRects.length; i++) {
         this.presetChipRects[i] = new HitRect();
      }
      for (int i = 0; i < this.sliderRects.length; i++) {
         this.sliderRects[i] = new HitRect();
         this.sliderTrackRects[i] = new HitRect();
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

   @Override
   public void removed() {
      super.removed();
      try {
         if (mc != null && mc.getTextureManager() != null) {
            if (this.shownTheme != null) {
               mc.getTextureManager().release(this.shownTheme.bgTex);
            }
            if (this.prevTheme != null && this.prevTheme != this.shownTheme) {
               mc.getTextureManager().release(this.prevTheme.bgTex);
            }
            if (this.galleryOpenedOnce) {
               for (MainMenuTheme t : MainMenuTheme.values()) {
                  mc.getTextureManager().release(t.thumbTex);
               }
            }
         }
      } catch (Throwable ignored) {
      }
   }

   private void previewTheme(MainMenuTheme target) {
      if (target == null || target == this.shownTheme) {
         return;
      }
      if (this.prevTheme != this.shownTheme && this.prevTheme != target) {
         releaseTextureQuietly(this.prevTheme.bgTex);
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

   private void releaseTextureQuietly(Identifier id) {
      try {
         if (id != null && mc != null && mc.getTextureManager() != null) {
            mc.getTextureManager().release(id);
         }
      } catch (Throwable ignored) {
      }
   }

   private float baseWidth(MenuElementId id) {
      if (id == MenuElementId.LOGO) {
         return 148.0F * this.uiScale * 1.08F;
      }
      if (id.isSocial()) {
         return 21.0F * this.uiScale;
      }
      return 148.0F * this.uiScale;
   }

   private float baseHeight(MenuElementId id) {
      if (id == MenuElementId.LOGO) {
         return this.baseWidth(id) * 0.222F;
      }
      if (id.isSocial()) {
         return 21.0F * this.uiScale;
      }
      return 22.0F * this.uiScale;
   }

   private void syncTransforms(float dt) {
      this.activeTransforms.clear();
      if (!this.layout.customModified) {
         EnumMap<MenuElementId, ElementTransform> presetMap = MainMenuLayout.computePreset(
            this.layout.getPresetEnum(), this.shownTheme, this.sw, this.sh, this.uiScale
         );
         this.activeTransforms.putAll(presetMap);
      } else {
         for (MenuElementId id : ALL_ELEMENTS) {
            this.activeTransforms.put(id, this.layout.getOrCompute(id, this.shownTheme, this.sw, this.sh, this.uiScale));
         }
      }

      boolean snap = !this.animInitialized || this.dragMode != DragMode.NONE || this.editorOpen;
      for (MenuElementId id : ALL_ELEMENTS) {
         int idx = id.ordinal();
         ElementTransform tr = this.activeTransforms.get(id);
         float targetX = tr.nx * this.sw;
         float targetY = tr.ny * this.sh;
         if (snap) {
            this.animCx[idx] = targetX;
            this.animCy[idx] = targetY;
         } else {
            this.animCx[idx] = UiAnim.approach(this.animCx[idx], targetX, dt, 9.5F);
            this.animCy[idx] = UiAnim.approach(this.animCy[idx], targetY, dt, 9.5F);
         }
      }
      this.animInitialized = true;
   }

   private float elemCx(MenuElementId id) {
      return this.animCx[id.ordinal()];
   }

   private float elemCy(MenuElementId id) {
      return this.animCy[id.ordinal()];
   }

   private float elemW(MenuElementId id, ElementTransform tr) {
      return this.baseWidth(id) * tr.widthMul;
   }

   private float elemH(MenuElementId id, ElementTransform tr) {
      return this.baseHeight(id) * tr.heightMul;
   }

   private boolean hitTestElement(MenuElementId id, float mx, float my, boolean includeHidden) {
      ElementTransform tr = this.activeTransforms.get(id);
      if (tr == null) return false;
      if (!includeHidden && !tr.visible) return false;
      float cx = this.elemCx(id);
      float cy = this.elemCy(id);
      float bw = this.elemW(id, tr);
      float bh = this.elemH(id, tr);
      float dx = mx - cx;
      float dy = my - cy;
      if (Math.abs(tr.rotation) > 0.01F) {
         float rad = (float)Math.toRadians(-tr.rotation);
         float cos = Mth.cos(rad);
         float sin = Mth.sin(rad);
         float rx = dx * cos - dy * sin;
         float ry = dx * sin + dy * cos;
         dx = rx;
         dy = ry;
      }
      float sc = Math.max(0.1F, tr.scale);
      float lx = dx / sc;
      float ly = dy / sc;
      return Math.abs(lx) <= bw * 0.5F && Math.abs(ly) <= bh * 0.5F;
   }

   @Override
   public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
      Fonts.init();
      ((GuiRenderFlusher)mc.gameRenderer).never$flushExtractedGui();

      long now = System.nanoTime();
      float dt = this.lastNanos == 0L ? 0.016F : Math.clamp((now - this.lastNanos) * 1.0E-9F, 0.001F, 0.05F);
      this.lastNanos = now;
      this.openTime += dt;

      this.sw = Math.max(1.0F, window.getGuiScaledWidth());
      this.sh = Math.max(1.0F, window.getGuiScaledHeight());
      this.uiScale = Mth.clamp(this.sh / 360.0F, 0.78F, 1.38F);

      if (this.newMode) {
         this.newMenu.render(context, this, this.sw, this.sh, dt, mouseX, mouseY);
         this.renderModeTogglePill(context.pose(), mouseX, mouseY);
         super.render(context, mouseX, mouseY, delta);
         return;
      }

      // Smooth damped mouse parallax (dampened slightly while editing for precision)
      float parStrength = this.editorOpen ? 0.0F : 1.0F;
      float targetParX = Mth.clamp((mouseX / this.sw) * 2.0F - 1.0F, -1.0F, 1.0F) * parStrength;
      float targetParY = Mth.clamp((mouseY / this.sh) * 2.0F - 1.0F, -1.0F, 1.0F) * parStrength;
      this.parX = UiAnim.approach(this.parX, targetParX, dt, 5.0F);
      this.parY = UiAnim.approach(this.parY, targetParY, dt, 5.0F);

      // Crossfade & release old 4K background texture once fade completes
      if (this.bgFade < 1.0F) {
         this.bgFade = Math.min(1.0F, this.bgFade + dt * 2.6F);
         if (this.bgFade >= 1.0F && this.prevTheme != this.shownTheme) {
            releaseTextureQuietly(this.prevTheme.bgTex);
            this.prevTheme = this.shownTheme;
         }
      }

      // Gallery, editor & modal animations
      this.galleryAnim = UiAnim.approach(this.galleryAnim, this.galleryOpen ? 1.0F : 0.0F, dt, this.galleryOpen ? 9.5F : 11.0F);
      if (Math.abs(this.galleryAnim - (this.galleryOpen ? 1.0F : 0.0F)) < 0.002F) {
         this.galleryAnim = this.galleryOpen ? 1.0F : 0.0F;
      }
      if (!this.draggingCarousel) {
         this.carouselPos = UiAnim.approach(this.carouselPos, this.galleryIdx, dt, 11.0F);
      }
      this.editorAnim = UiAnim.approach(this.editorAnim, this.editorOpen ? 1.0F : 0.0F, dt, this.editorOpen ? 10.5F : 12.0F);
      if (Math.abs(this.editorAnim - (this.editorOpen ? 1.0F : 0.0F)) < 0.002F) {
         this.editorAnim = this.editorOpen ? 1.0F : 0.0F;
      }
      this.altModalAnim = UiAnim.approach(this.altModalAnim, this.altModalOpen ? 1.0F : 0.0F, dt, 11.0F);

      this.syncTransforms(dt);
      this.computePillsLayout();

      Matrix3x2fStack matrix = context.pose();

      // 1. 4K Background cover-fill with crossfade + subtle zoom
      float fadeEase = UiAnim.outCubic(this.bgFade);
      this.drawCoverBackground(matrix, this.prevTheme.bgTex, this.sw, this.sh, 1.0F, 1.035F);
      if (this.shownTheme != this.prevTheme || fadeEase < 1.0F) {
         float zoom = 1.035F + (1.0F - fadeEase) * 0.025F;
         this.drawCoverBackground(matrix, this.shownTheme.bgTex, this.sw, this.sh, fadeEase, zoom);
      }

      // 2. Transform-driven main menu elements (NO particles)
      float menuFadeOut = 1.0F - UiAnim.outCubic(this.galleryAnim) * 0.72F;
      MathUtil.setAlpha(menuFadeOut, () -> {
         this.renderMainMenuElements(matrix, dt, mouseX, mouseY);
      });

      // 3. Bottom-center dual pills ("Темы меню" + "Редактор")
      float pillVis = (1.0F - UiAnim.outCubic(this.galleryAnim))
         * (1.0F - UiAnim.outCubic(this.editorAnim))
         * (1.0F - this.altModalAnim);
      if (pillVis > 0.01F) {
         this.renderBottomPills(matrix, dt, mouseX, mouseY, pillVis);
      }

      // 4. Editor Overlay & Gizmos
      if (this.editorAnim > 0.005F) {
         this.renderEditorOverlay(matrix, mouseX, mouseY);
      }

      // 5. Gallery Coverflow Overlay
      if (this.galleryAnim > 0.005F) {
         this.renderGalleryOverlay(matrix, this.sw, this.sh, dt, mouseX, mouseY);
      }

      // 6. Built-in Alt Manager Modal (fallback if IAS mod not installed)
      if (this.altModalAnim > 0.005F) {
         this.renderAltModal(matrix, this.sw, this.sh, mouseX, mouseY);
      }

      if (!this.editorOpen && !this.galleryOpen && !this.altModalOpen) {
         this.renderModeTogglePill(matrix, mouseX, mouseY);
      }

      super.render(context, mouseX, mouseY, delta);
   }

   private void renderModeTogglePill(Object matrix, int mouseX, int mouseY) {
      this.modePillW = 68.0F;
      this.modePillH = 20.0F;
      this.modePillX = this.sw - this.modePillW - 12.0F;
      this.modePillY = 10.0F;
      var pal = dev.nevervisuals.implement.menu.styled.UiPalette.current();
      rectangle.render(
         ShapeProperties.create(matrix, this.modePillX, this.modePillY, this.modePillW, this.modePillH)
            .round(7.0F)
            .thickness(0.75F)
            .outlineColor(0xFF242632)
            .color(0xEE0E0F14)
            .build()
      );
      float halfW = (this.modePillW - 4.0F) * 0.5F;
      float iy = this.modePillY + 2.0F;
      float ih = this.modePillH - 4.0F;
      FontRenderer f = Fonts.getSize(9, Fonts.Type.INTER_BOLD);
      // Left: New
      float nx = this.modePillX + 2.0F;
      if (this.newMode) {
         rectangle.render(ShapeProperties.create(matrix, nx, iy, halfW, ih).round(5.0F).color(pal.accent).build());
      }
      f.drawCenteredInRow(matrix, "New", nx, iy, halfW, ih, this.newMode ? dev.nevervisuals.implement.menu.styled.UiPalette.contrastText(pal.accent) : 0xFF8C8F9B);
      // Right: Old
      float ox = nx + halfW;
      if (!this.newMode) {
         rectangle.render(ShapeProperties.create(matrix, ox, iy, halfW, ih).round(5.0F).color(pal.accent).build());
      }
      f.drawCenteredInRow(matrix, "Old", ox, iy, halfW, ih, !this.newMode ? dev.nevervisuals.implement.menu.styled.UiPalette.contrastText(pal.accent) : 0xFF8C8F9B);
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

   private void computePillsLayout() {
      FontRenderer pf = Fonts.getSize(Math.max(10, Math.round(11.5F * this.uiScale)), Fonts.Type.INTER_BOLD);
      float labelW = pf.getStringWidth("Темы меню");
      float badgeW = pf.getStringWidth(this.activeTheme.displayName) + 12.0F * this.uiScale;
      this.themePillW = 24.0F * this.uiScale + labelW + 10.0F * this.uiScale + badgeW + 6.0F * this.uiScale;
      this.themePillH = 22.0F * this.uiScale;

      float editLabelW = pf.getStringWidth("Редактор");
      this.editPillW = 24.0F * this.uiScale + editLabelW + 12.0F * this.uiScale;
      this.editPillH = this.themePillH;

      float gap = 8.0F * this.uiScale;
      float totalW = this.themePillW + gap + this.editPillW;
      this.themePillX = (this.sw - totalW) * 0.5F;
      this.themePillY = this.sh - this.themePillH - 12.0F * this.uiScale;
      this.editPillX = this.themePillX + this.themePillW + gap;
      this.editPillY = this.themePillY;
   }

   private void renderMainMenuElements(Object matrix, float dt, int mouseX, int mouseY) {
      MainMenuTheme t = this.shownTheme;
      boolean interactive = !this.galleryOpen && !this.altModalOpen && !this.editorOpen;
      FontRenderer btnFont = Fonts.getSize(Math.max(10, Math.round(12.5F * this.uiScale)), Fonts.Type.INTER_DEFAULT);
      FontRenderer tipFont = Fonts.getSize(Math.max(9, Math.round(10.0F * this.uiScale)), Fonts.Type.INTER_BOLD);
      float dir = t.defaultAlign == MainMenuTheme.DefaultAlign.RIGHT ? -1.0F : 1.0F;

      if (this.editorOpen && this.dragMode == DragMode.NONE) {
         this.hoveredEditorElement = null;
         for (int i = ALL_ELEMENTS.length - 1; i >= 0; i--) {
            MenuElementId id = ALL_ELEMENTS[i];
            if (!this.isMouseOverEditorChrome(mouseX, mouseY) && this.hitTestElement(id, mouseX, mouseY, true)) {
               this.hoveredEditorElement = id;
               break;
            }
         }
      } else if (!this.editorOpen) {
         this.hoveredEditorElement = null;
      }

      // 1. Logo
      {
         MenuElementId id = MenuElementId.LOGO;
         ElementTransform tr = this.activeTransforms.get(id);
         if (tr.visible || this.editorOpen) {
            float cx = this.elemCx(id);
            float cy = this.elemCy(id);
            float bw = this.elemW(id, tr);
            float bh = this.elemH(id, tr);
            float visAlpha = tr.visible ? tr.alpha : 0.24F;
            float logoProg = this.editorOpen ? 1.0F : UiAnim.outCubic(Math.clamp((this.openTime - 0.04F) / 0.48F, 0.0F, 1.0F));
            float logoSlide = this.editorOpen ? 0.0F : (1.0F - logoProg) * (t.defaultAlign == MainMenuTheme.DefaultAlign.RIGHT ? 14.0F : -14.0F);
            float logoBob = this.editorOpen ? 0.0F : Mth.sin(this.openTime * 1.4F) * 1.2F * this.uiScale;

            MathUtil.setAlpha(logoProg * visAlpha, () -> {
               Matrix3x2fStack st = (Matrix3x2fStack)matrix;
               st.pushMatrix();
               st.translate(cx, cy);
               if (Math.abs(tr.rotation) > 0.01F) {
                  st.rotate((float)Math.toRadians(tr.rotation));
               }
               st.scale(tr.scale, tr.scale);
               st.translate(-cx, -cy);
               float lx = cx - bw * 0.5F + logoSlide;
               float ly = cy - bh * 0.5F + logoBob;
               GuiTextureRenderer.draw(matrix, LOGO_SCRIPT, lx + 1.2F, ly + 1.5F, bw, bh, t.logoShadowColor, 0.0F, FilterMode.LINEAR);
               GuiTextureRenderer.draw(matrix, LOGO_SCRIPT, lx, ly, bw, bh, t.logoColor, 0.0F, FilterMode.LINEAR);
               st.popMatrix();
            });
         }
      }

      // 2. Five main buttons
      for (int i = 0; i < 5; i++) {
         MenuElementId id = ALL_ELEMENTS[1 + i];
         ElementTransform tr = this.activeTransforms.get(id);
         if (!tr.visible && !this.editorOpen) {
            this.btnHover[i] = 0.0F;
            continue;
         }
         float cx = this.elemCx(id);
         float cy = this.elemCy(id);
         float bw = this.elemW(id, tr);
         float bh = this.elemH(id, tr);

         boolean hov = interactive && this.hitTestElement(id, mouseX, mouseY, false);
         float prevHov = this.btnHover[i];
         this.btnHover[i] = UiAnim.approach(this.btnHover[i], hov ? 1.0F : 0.0F, dt, 13.0F);
         this.btnPress[i] = UiAnim.approach(this.btnPress[i], 0.0F, dt, 14.0F);
         if (hov && prevHov < 0.08F) {
            this.btnShimmer[i] = -0.35F;
         }
         if (this.btnShimmer[i] < 1.4F && (hov || this.btnShimmer[i] > -0.34F)) {
            this.btnShimmer[i] += dt * 1.85F;
         }

         float entProg = this.editorOpen ? 1.0F : UiAnim.outCubic(Math.clamp((this.openTime - (0.09F + i * 0.055F)) / 0.44F, 0.0F, 1.0F));
         float h = this.editorOpen ? 0.0F : this.btnHover[i];
         float p = this.editorOpen ? 0.0F : this.btnPress[i];
         float slideX = this.editorOpen ? 0.0F : (((1.0F - entProg) * -18.0F * dir) + (h * 4.0F * this.uiScale * dir));
         float pressScale = 1.0F - p * 0.032F;
         float visAlpha = tr.visible ? tr.alpha : 0.24F;
         final int idx = i;

         MathUtil.setAlpha(entProg * visAlpha, () -> {
            Matrix3x2fStack st = (Matrix3x2fStack)matrix;
            st.pushMatrix();
            st.translate(cx + slideX, cy);
            if (Math.abs(tr.rotation) > 0.01F) {
               st.rotate((float)Math.toRadians(tr.rotation));
            }
            st.scale(tr.scale * pressScale, tr.scale * pressScale);
            st.translate(-cx, -cy);

            float bx = cx - bw * 0.5F;
            float by = cy - bh * 0.5F;
            float rad = Math.min(bh * 0.5F, 5.5F * this.uiScale * tr.radiusMul);

            boolean isQuit = idx == 4;
            int targetBg = isQuit ? ColorUtil.overCol(t.btnHoverBg, 0xCC5A1E24, 0.45F) : t.btnHoverBg;
            int targetBorder = isQuit ? 0xAAF87171 : t.btnHoverBorder;
            int bg = ColorUtil.overCol(t.btnBg, targetBg, h);
            if (p > 0.02F) {
               bg = ColorUtil.overCol(bg, t.btnPressBg, p * 0.7F);
            }
            int border = ColorUtil.overCol(t.btnBorder, targetBorder, h);

            if (t.lightTheme || h > 0.02F) {
               int shAlpha = Math.round((t.lightTheme ? 22 : 42) + h * 36);
               rectangle.render(
                  ShapeProperties.create(matrix, bx, by + 1.4F * this.uiScale, bw, bh)
                     .round(rad)
                     .color(shAlpha << 24)
                     .build()
               );
            }

            rectangle.render(
               ShapeProperties.create(matrix, bx, by, bw, bh)
                  .round(rad)
                  .thickness(0.75F + h * 0.25F)
                  .outlineColor(border)
                  .color(bg)
                  .build()
            );

            if (h > 0.05F) {
               int stripCol = ColorUtil.multAlpha(isQuit ? 0xFFF87171 : t.accentColor, h * 0.85F);
               float stripH = bh * (0.46F + 0.16F * h);
               float stripX = t.defaultAlign == MainMenuTheme.DefaultAlign.RIGHT ? bx + bw - 2.6F * this.uiScale : bx + 1.2F * this.uiScale;
               rectangle.render(
                  ShapeProperties.create(matrix, stripX, by + (bh - stripH) * 0.5F, 1.5F * this.uiScale, stripH)
                     .round(0.75F * this.uiScale)
                     .color(stripCol)
                     .build()
               );
            }

            if (!this.editorOpen && this.btnShimmer[idx] > -0.3F && this.btnShimmer[idx] < 1.35F) {
               float shW = bw * 0.26F;
               float rawX = bx + this.btnShimmer[idx] * (bw + shW) - shW;
               float clX = Math.max(bx + 1.0F, rawX);
               float clR = Math.min(bx + bw - 1.0F, rawX + shW);
               if (clR > clX) {
                  int shCol = t.lightTheme ? 0x26FFFFFF : 0x1EFFFFFF;
                  rectangle.render(
                     ShapeProperties.create(matrix, clX, by + 1.0F, clR - clX, bh - 2.0F)
                        .round(Math.max(0.5F, rad - 1.0F))
                        .color(shCol)
                        .build()
                  );
               }
            }

            float iconBase = Math.min(bh * 0.55F, 10.5F * this.uiScale);
            float iconSz = iconBase * (1.0F + h * 0.12F);
            float iconX = bx + Math.min(bw * 0.16F, 10.5F * this.uiScale) - (iconSz - iconBase) * 0.5F;
            float iconY = by + (bh - iconSz) * 0.5F;
            int icCol = ColorUtil.overCol(t.iconColor, isQuit ? 0xFFFCA5A5 : t.accentColor, h * 0.85F);
            GuiTextureRenderer.draw(matrix, BTN_ICONS[idx], iconX, iconY, iconSz, iconSz, icCol, 0.0F, FilterMode.LINEAR);

            int txtCol = ColorUtil.overCol(t.textColor, isQuit ? 0xFFFFE4E6 : t.textColor, h * 0.5F);
            float labelX = bx + Math.min(bw * 0.28F, 27.0F * this.uiScale);
            btnFont.drawLeftInRow(matrix, BTN_LABELS[idx], labelX, by, bh, txtCol);
            st.popMatrix();
         });
      }

      // 3. Social buttons (Telegram & Discord)
      float socialProg = this.editorOpen ? 1.0F : UiAnim.outCubic(Math.clamp((this.openTime - 0.36F) / 0.44F, 0.0F, 1.0F));
      MenuElementId[] socialIds = {MenuElementId.SOCIAL_TELEGRAM, MenuElementId.SOCIAL_DISCORD};
      Identifier[] sIcons = {ICON_TELEGRAM, ICON_DISCORD};
      int[] sGlows = {0xFF2AABEE, 0xFF5865F2};
      String[] sTips = {"Telegram", "Discord"};

      for (int i = 0; i < 2; i++) {
         MenuElementId id = socialIds[i];
         ElementTransform tr = this.activeTransforms.get(id);
         if (!tr.visible && !this.editorOpen) {
            this.socialHover[i] = 0.0F;
            continue;
         }
         float cx = this.elemCx(id);
         float cy = this.elemCy(id);
         float bw = this.elemW(id, tr);
         float bh = this.elemH(id, tr);
         boolean hov = interactive && this.hitTestElement(id, mouseX, mouseY, false);
         this.socialHover[i] = UiAnim.approach(this.socialHover[i], hov ? 1.0F : 0.0F, dt, 14.0F);
         float h = this.editorOpen ? 0.0F : this.socialHover[i];
         float entLift = this.editorOpen ? 0.0F : (1.0F - socialProg) * 10.0F;
         float liftY = entLift - h * 2.5F * this.uiScale;
         float sc = tr.scale * (1.0F + h * 0.10F);
         float visAlpha = tr.visible ? tr.alpha : 0.24F;
         final int idx = i;

         MathUtil.setAlpha(socialProg * visAlpha, () -> {
            Matrix3x2fStack st = (Matrix3x2fStack)matrix;
            st.pushMatrix();
            st.translate(cx, cy + liftY);
            if (Math.abs(tr.rotation) > 0.01F) {
               st.rotate((float)Math.toRadians(tr.rotation));
            }
            st.scale(sc, sc);
            st.translate(-cx, -cy);

            float sx = cx - bw * 0.5F;
            float sy = cy - bh * 0.5F;
            float rad = Math.min(Math.min(bw, bh) * 0.5F, Math.min(bw, bh) * 0.5F * tr.radiusMul);

            if (h > 0.03F) {
               rectangle.render(
                  ShapeProperties.create(matrix, sx - 2.0F, sy - 2.0F, bw + 4.0F, bh + 4.0F)
                     .round(rad + 2.0F)
                     .color(ColorUtil.multAlpha(sGlows[idx], h * 0.30F))
                     .build()
               );
            }
            int bg = ColorUtil.overCol(t.socialBg, t.socialHoverBg, h);
            int border = ColorUtil.overCol(t.socialBorder, sGlows[idx], h * 0.9F);
            rectangle.render(
               ShapeProperties.create(matrix, sx, sy, bw, bh)
                  .round(rad)
                  .thickness(0.85F)
                  .outlineColor(border)
                  .color(bg)
                  .build()
            );
            float icSz = Math.min(bw, bh) * 0.52F;
            int icCol = ColorUtil.overCol(t.socialIconColor, 0xFFFFFFFF, h * (t.lightTheme ? 0.0F : 1.0F));
            if (t.lightTheme && h > 0.05F) {
               icCol = ColorUtil.overCol(t.socialIconColor, sGlows[idx], h);
            }
            GuiTextureRenderer.draw(
               matrix, sIcons[idx], sx + (bw - icSz) * 0.5F, sy + (bh - icSz) * 0.5F, icSz, icSz, icCol, 0.0F, FilterMode.LINEAR
            );
            st.popMatrix();

            if (!this.editorOpen && h > 0.08F) {
               int tipCol = ColorUtil.multAlpha(t.textColor, h * 0.92F);
               tipFont.drawCenteredInRow(matrix, sTips[idx], cx - 26.0F, cy + bh * tr.scale * 0.5F + 4.0F * this.uiScale, 52.0F, 12.0F, tipCol);
            }
         });
      }
   }

   private void renderBottomPills(Object matrix, float dt, int mouseX, int mouseY, float visAlpha) {
      MainMenuTheme t = this.shownTheme;
      boolean interactive = !this.galleryOpen && !this.editorOpen && !this.altModalOpen;
      boolean themeHov = interactive
         && mouseX >= this.themePillX && mouseX <= this.themePillX + this.themePillW
         && mouseY >= this.themePillY && mouseY <= this.themePillY + this.themePillH;
      boolean editHov = interactive
         && mouseX >= this.editPillX && mouseX <= this.editPillX + this.editPillW
         && mouseY >= this.editPillY && mouseY <= this.editPillY + this.editPillH;

      this.pillHover = UiAnim.approach(this.pillHover, themeHov ? 1.0F : 0.0F, dt, 13.0F);
      this.editPillHover = UiAnim.approach(this.editPillHover, editHov ? 1.0F : 0.0F, dt, 13.0F);
      float ent = UiAnim.outCubic(Math.clamp((this.openTime - 0.42F) / 0.42F, 0.0F, 1.0F));
      FontRenderer pf = Fonts.getSize(Math.max(10, Math.round(11.5F * this.uiScale)), Fonts.Type.INTER_BOLD);

      MathUtil.setAlpha(ent * visAlpha, () -> {
         // 1. Themes pill
         float h1 = this.pillHover;
         float py1 = this.themePillY + (1.0F - ent * visAlpha) * 20.0F - h1 * 2.0F * this.uiScale;
         float r = this.themePillH * 0.5F;
         if (t.lightTheme || h1 > 0.04F) {
            rectangle.render(
               ShapeProperties.create(matrix, this.themePillX, py1 + 1.8F, this.themePillW, this.themePillH)
                  .round(r)
                  .color(ColorUtil.multAlpha(0xFF000000, t.lightTheme ? 0.14F : 0.25F + h1 * 0.18F))
                  .build()
            );
         }
         rectangle.render(
            ShapeProperties.create(matrix, this.themePillX, py1, this.themePillW, this.themePillH)
               .round(r)
               .thickness(0.85F)
               .outlineColor(ColorUtil.overCol(t.btnBorder, t.btnHoverBorder, h1))
               .color(ColorUtil.overCol(t.btnBg, t.btnHoverBg, h1))
               .build()
         );
         float icSz = 11.0F * this.uiScale;
         GuiTextureRenderer.draw(
            matrix, ICON_GALLERY, this.themePillX + 9.0F * this.uiScale, py1 + (this.themePillH - icSz) * 0.5F, icSz, icSz,
            ColorUtil.overCol(t.iconColor, t.accentColor, h1), 0.0F, FilterMode.LINEAR
         );
         pf.drawLeftInRow(matrix, "Темы меню", this.themePillX + 24.0F * this.uiScale, py1, this.themePillH, t.textColor);
         float badgeW = pf.getStringWidth(this.activeTheme.displayName) + 12.0F * this.uiScale;
         float badgeH = this.themePillH - 6.0F * this.uiScale;
         float badgeX = this.themePillX + this.themePillW - badgeW - 3.5F * this.uiScale;
         float badgeY = py1 + 3.0F * this.uiScale;
         rectangle.render(
            ShapeProperties.create(matrix, badgeX, badgeY, badgeW, badgeH)
               .round(badgeH * 0.5F)
               .color(ColorUtil.multAlpha(t.accentColor, t.lightTheme ? 0.14F : 0.22F))
               .build()
         );
         pf.drawCenteredInRow(matrix, this.activeTheme.displayName, badgeX, badgeY, badgeW, badgeH, t.lightTheme ? t.textColor : t.accentColor);

         // 2. Editor pill
         float h2 = this.editPillHover;
         float py2 = this.editPillY + (1.0F - ent * visAlpha) * 20.0F - h2 * 2.0F * this.uiScale;
         if (t.lightTheme || h2 > 0.04F) {
            rectangle.render(
               ShapeProperties.create(matrix, this.editPillX, py2 + 1.8F, this.editPillW, this.editPillH)
                  .round(r)
                  .color(ColorUtil.multAlpha(0xFF000000, t.lightTheme ? 0.14F : 0.25F + h2 * 0.18F))
                  .build()
            );
         }
         rectangle.render(
            ShapeProperties.create(matrix, this.editPillX, py2, this.editPillW, this.editPillH)
               .round(r)
               .thickness(0.85F)
               .outlineColor(ColorUtil.overCol(t.btnBorder, t.btnHoverBorder, h2))
               .color(ColorUtil.overCol(t.btnBg, t.btnHoverBg, h2))
               .build()
         );
         // Crisp 3-bar slider vector icon
         int iconCol = ColorUtil.overCol(t.iconColor, t.accentColor, h2);
         float ix = this.editPillX + 10.0F * this.uiScale;
         float iy = py2 + (this.editPillH - 9.0F * this.uiScale) * 0.5F;
         float barW = 9.5F * this.uiScale;
         float barH = 1.2F * this.uiScale;
         float[] knobFrac = {0.28F, 0.72F, 0.45F};
         for (int b = 0; b < 3; b++) {
            float by = iy + b * 3.8F * this.uiScale;
            rectangle.render(ShapeProperties.create(matrix, ix, by, barW, barH).round(barH * 0.5F).color(ColorUtil.multAlpha(iconCol, 0.65F)).build());
            float kx = ix + knobFrac[b] * (barW - 2.6F * this.uiScale);
            rectangle.render(ShapeProperties.create(matrix, kx, by - 0.85F * this.uiScale, 2.8F * this.uiScale, 2.8F * this.uiScale).round(1.4F * this.uiScale).color(iconCol).build());
         }
         pf.drawLeftInRow(matrix, "Редактор", this.editPillX + 24.0F * this.uiScale, py2, this.editPillH, t.textColor);
      });
   }

   // ============================= EDITOR MODE =============================

   private void openEditor() {
      this.layout.ensureMaterialized(this.shownTheme, this.sw, this.sh, this.uiScale);
      this.editorOpen = true;
      this.galleryOpen = false;
      this.altModalOpen = false;
      this.dragMode = DragMode.NONE;
      this.snapLineX = null;
      this.snapLineY = null;
      SoundManager.playSound(SoundManager.OPEN_GUI);
   }

   private void closeEditor() {
      this.editorOpen = false;
      this.dragMode = DragMode.NONE;
      this.snapLineX = null;
      this.snapLineY = null;
      MainMenuStore.saveLayout(this.layout);
      SoundManager.playSound(SoundManager.DISABLE_MODULE);
   }

   private boolean isMouseOverEditorChrome(double mx, double my) {
      return this.topBarRect.contains(mx, my) || this.inspectorRect.contains(mx, my);
   }

   private float[] groupBounds() {
      float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
      for (MenuElementId id : ALL_ELEMENTS) {
         ElementTransform tr = this.activeTransforms.get(id);
         if (tr == null) continue;
         float cx = this.elemCx(id);
         float cy = this.elemCy(id);
         float hw = this.elemW(id, tr) * tr.scale * 0.5F;
         float hh = this.elemH(id, tr) * tr.scale * 0.5F;
         float rad = (float)Math.toRadians(tr.rotation);
         float cos = Math.abs(Mth.cos(rad));
         float sin = Math.abs(Mth.sin(rad));
         float ex = hw * cos + hh * sin;
         float ey = hw * sin + hh * cos;
         minX = Math.min(minX, cx - ex);
         maxX = Math.max(maxX, cx + ex);
         minY = Math.min(minY, cy - ey);
         maxY = Math.max(maxY, cy + ey);
      }
      if (minX > maxX) {
         return new float[]{this.sw * 0.5F - 40, this.sh * 0.5F - 40, 80, 80};
      }
      return new float[]{minX - 6.0F * this.uiScale, minY - 6.0F * this.uiScale, (maxX - minX) + 12.0F * this.uiScale, (maxY - minY) + 12.0F * this.uiScale};
   }

   private float[] localToScreen(float cx, float cy, float rotDeg, float lx, float ly) {
      float rad = (float)Math.toRadians(rotDeg);
      float cos = Mth.cos(rad);
      float sin = Mth.sin(rad);
      return new float[]{cx + lx * cos - ly * sin, cy + lx * sin + ly * cos};
   }

   private void renderEditorOverlay(Object matrix, int mouseX, int mouseY) {
      float a = UiAnim.outCubic(this.editorAnim);
      int accent = this.shownTheme.accentColor == 0xFF1C2026 ? 0xFF60A5FA : this.shownTheme.accentColor;
      FontRenderer chipFont = Fonts.getSize(Math.max(9, Math.round(10.0F * this.uiScale)), Fonts.Type.INTER_BOLD);
      FontRenderer tinyFont = Fonts.getSize(Math.max(8, Math.round(9.0F * this.uiScale)), Fonts.Type.INTER_BOLD);

      MathUtil.setAlpha(a, () -> {
         // 1. Subtle snap guides while dragging
         if (this.snapLineX != null) {
            rectangle.render(
               ShapeProperties.create(matrix, this.snapLineX - 0.5F, 0.0F, 1.0F, this.sh)
                  .color(ColorUtil.multAlpha(accent, 0.72F))
                  .build()
            );
         }
         if (this.snapLineY != null) {
            rectangle.render(
               ShapeProperties.create(matrix, 0.0F, this.snapLineY - 0.5F, this.sw, 1.0F)
                  .color(ColorUtil.multAlpha(accent, 0.72F))
                  .build()
            );
         }

         // 2. Hover outline on non-selected element
         if (!this.editorGroupMode && this.hoveredEditorElement != null && this.hoveredEditorElement != this.selectedElement) {
            ElementTransform htr = this.activeTransforms.get(this.hoveredEditorElement);
            if (htr != null) {
               float cx = this.elemCx(this.hoveredEditorElement);
               float cy = this.elemCy(this.hoveredEditorElement);
               float bw = this.elemW(this.hoveredEditorElement, htr);
               float bh = this.elemH(this.hoveredEditorElement, htr);
               Matrix3x2fStack st = (Matrix3x2fStack)matrix;
               st.pushMatrix();
               st.translate(cx, cy);
               if (Math.abs(htr.rotation) > 0.01F) st.rotate((float)Math.toRadians(htr.rotation));
               st.scale(htr.scale, htr.scale);
               st.translate(-cx, -cy);
               rectangle.render(
                  ShapeProperties.create(matrix, cx - bw * 0.5F - 2.0F, cy - bh * 0.5F - 2.0F, bw + 4.0F, bh + 4.0F)
                     .round(4.0F)
                     .thickness(0.85F)
                     .outlineColor(0x88FFFFFF)
                     .color(0x00000000)
                     .build()
               );
               st.popMatrix();
            }
         }

         // 3. Selection box + gizmos
         float handleR = 4.2F * this.uiScale;
         float rotStem = 16.0F * this.uiScale;
         if (this.editorGroupMode) {
            float[] gb = this.groupBounds();
            float gx = gb[0], gy = gb[1], gw = gb[2], gh = gb[3];
            float gcx = gx + gw * 0.5F;
            float gcy = gy + gh * 0.5F;
            rectangle.render(
               ShapeProperties.create(matrix, gx, gy, gw, gh)
                  .round(6.0F * this.uiScale)
                  .thickness(1.2F)
                  .outlineColor(accent)
                  .color(ColorUtil.multAlpha(accent, 0.06F))
                  .build()
            );
            // 4 corner handles
            float[][] corners = {{gx, gy}, {gx + gw, gy}, {gx + gw, gy + gh}, {gx, gy + gh}};
            for (float[] c : corners) {
               drawHandleCircle(matrix, c[0], c[1], handleR, accent);
            }
            // Rotation lollipop at top
            rectangle.render(ShapeProperties.create(matrix, gcx - 0.6F, gy - rotStem, 1.2F, rotStem).color(accent).build());
            drawHandleCircle(matrix, gcx, gy - rotStem, handleR, accent);
            if (this.dragMode == DragMode.ROTATE) {
               String degTxt = Math.round(this.activeTransforms.get(this.selectedElement).rotation) + "°";
               float dw = tinyFont.getStringWidth(degTxt) + 10.0F;
               rectangle.render(ShapeProperties.create(matrix, gcx - dw * 0.5F, gy - rotStem - 19.0F * this.uiScale, dw, 13.0F * this.uiScale).round(6.0F).color(0xE80E121A).build());
               tinyFont.drawCenteredInRow(matrix, degTxt, gcx - dw * 0.5F, gy - rotStem - 19.0F * this.uiScale, dw, 13.0F * this.uiScale, 0xFFFFFFFF);
            }
         } else {
            ElementTransform tr = this.activeTransforms.get(this.selectedElement);
            if (tr != null) {
               float cx = this.elemCx(this.selectedElement);
               float cy = this.elemCy(this.selectedElement);
               float hw = this.elemW(this.selectedElement, tr) * tr.scale * 0.5F;
               float hh = this.elemH(this.selectedElement, tr) * tr.scale * 0.5F;
               Matrix3x2fStack st = (Matrix3x2fStack)matrix;
               st.pushMatrix();
               st.translate(cx, cy);
               if (Math.abs(tr.rotation) > 0.01F) st.rotate((float)Math.toRadians(tr.rotation));
               st.translate(-cx, -cy);
               rectangle.render(
                  ShapeProperties.create(matrix, cx - hw - 1.5F, cy - hh - 1.5F, hw * 2.0F + 3.0F, hh * 2.0F + 3.0F)
                     .round(3.5F * this.uiScale)
                     .thickness(1.2F)
                     .outlineColor(accent)
                     .color(ColorUtil.multAlpha(accent, 0.05F))
                     .build()
               );
               // Rotation stem
               rectangle.render(ShapeProperties.create(matrix, cx - 0.6F, cy - hh - rotStem, 1.2F, rotStem).color(accent).build());
               // Right & Bottom edge resize pills
               rectangle.render(
                  ShapeProperties.create(matrix, cx + hw - 1.6F * this.uiScale, cy - 6.0F * this.uiScale, 3.2F * this.uiScale, 12.0F * this.uiScale)
                     .round(1.6F * this.uiScale)
                     .thickness(0.85F)
                     .outlineColor(accent)
                     .color(0xFFFFFFFF)
                     .build()
               );
               rectangle.render(
                  ShapeProperties.create(matrix, cx - 6.0F * this.uiScale, cy + hh - 1.6F * this.uiScale, 12.0F * this.uiScale, 3.2F * this.uiScale)
                     .round(1.6F * this.uiScale)
                     .thickness(0.85F)
                     .outlineColor(accent)
                     .color(0xFFFFFFFF)
                     .build()
               );
               st.popMatrix();

               // Corner & top rotation circles in screen space for crisp unrotated rims
               float[][] locals = {{-hw, -hh}, {hw, -hh}, {hw, hh}, {-hw, hh}};
               for (float[] lp : locals) {
                  float[] sp = this.localToScreen(cx, cy, tr.rotation, lp[0], lp[1]);
                  drawHandleCircle(matrix, sp[0], sp[1], handleR, accent);
               }
               float[] rotPos = this.localToScreen(cx, cy, tr.rotation, 0.0F, -hh - rotStem);
               drawHandleCircle(matrix, rotPos[0], rotPos[1], handleR, accent);

               if (this.dragMode == DragMode.ROTATE) {
                  String degTxt = Math.round(tr.rotation) + "°";
                  float dw = tinyFont.getStringWidth(degTxt) + 10.0F;
                  float dh = 13.0F * this.uiScale;
                  float bx = Math.clamp(rotPos[0] - dw * 0.5F, 6.0F, this.sw - dw - 6.0F);
                  float by = Math.max(40.0F * this.uiScale, rotPos[1] - dh - 8.0F * this.uiScale);
                  rectangle.render(ShapeProperties.create(matrix, bx, by, dw, dh).round(dh * 0.5F).thickness(0.8F).outlineColor(accent).color(0xEB0E121A).build());
                  tinyFont.drawCenteredInRow(matrix, degTxt, bx, by, dw, dh, 0xFFFFFFFF);
               }
            }
         }

         // 4. Top floating toolbar
         float barH = 26.0F * this.uiScale;
         float chipH = 18.0F * this.uiScale;
         float chipPad = 7.5F * this.uiScale;
         float chipGap = 3.0F * this.uiScale;
         float sepW = 7.0F * this.uiScale;

         LayoutPreset[] presets = LayoutPreset.values();
         float[] pWidths = new float[presets.length];
         float totalW = 8.0F * this.uiScale;
         for (int i = 0; i < presets.length; i++) {
            pWidths[i] = chipFont.getStringWidth(presets[i].displayName) + chipPad * 2.0F;
            totalW += pWidths[i] + chipGap;
         }
         totalW += sepW;
         String groupLabel = this.editorGroupMode ? "Группа" : "Отдельно";
         float wGroup = chipFont.getStringWidth(groupLabel) + chipPad * 2.0F;
         float wSnap = chipFont.getStringWidth("Сетка") + chipPad * 2.0F;
         float wReset = chipFont.getStringWidth("Сброс") + chipPad * 2.0F;
         float wDone = chipFont.getStringWidth("Готово") + chipPad * 2.2F;
         totalW += wGroup + chipGap + wSnap + chipGap + wReset + chipGap + wDone + 8.0F * this.uiScale;

         float barX = (this.sw - totalW) * 0.5F;
         float barY = 10.0F * this.uiScale - (1.0F - a) * 32.0F;
         this.topBarRect.set(barX, barY, totalW, barH);
         rectangle.render(
            ShapeProperties.create(matrix, barX, barY, totalW, barH)
               .round(barH * 0.5F)
               .thickness(0.85F)
               .outlineColor(0x38FFFFFF)
               .color(0xE00E121A)
               .build()
         );

         float curX = barX + 4.0F * this.uiScale;
         float cy = barY + (barH - chipH) * 0.5F;
         LayoutPreset activePreset = this.layout.getPresetEnum();
         for (int i = 0; i < presets.length; i++) {
            this.presetChipRects[i].set(curX, cy, pWidths[i], chipH);
            boolean active = presets[i] == activePreset && !this.layout.customModified;
            boolean hov = this.presetChipRects[i].contains(mouseX, mouseY);
            drawChip(matrix, chipFont, this.presetChipRects[i], presets[i].displayName, active, hov, accent, false);
            curX += pWidths[i] + chipGap;
         }

         rectangle.render(
            ShapeProperties.create(matrix, curX + 2.0F * this.uiScale, cy + 3.0F * this.uiScale, 1.0F, chipH - 6.0F * this.uiScale)
               .color(0x33FFFFFF)
               .build()
         );
         curX += sepW;

         this.groupChipRect.set(curX, cy, wGroup, chipH);
         drawChip(matrix, chipFont, this.groupChipRect, groupLabel, this.editorGroupMode, this.groupChipRect.contains(mouseX, mouseY), accent, false);
         curX += wGroup + chipGap;

         this.snapChipRect.set(curX, cy, wSnap, chipH);
         drawChip(matrix, chipFont, this.snapChipRect, "Сетка", this.layout.snapGuides, this.snapChipRect.contains(mouseX, mouseY), accent, false);
         curX += wSnap + chipGap;

         this.resetChipRect.set(curX, cy, wReset, chipH);
         drawChip(matrix, chipFont, this.resetChipRect, "Сброс", false, this.resetChipRect.contains(mouseX, mouseY), 0xFFF87171, false);
         curX += wReset + chipGap;

         this.doneChipRect.set(curX, cy, wDone, chipH);
         drawChip(matrix, chipFont, this.doneChipRect, "Готово", true, this.doneChipRect.contains(mouseX, mouseY), accent, true);

         // 5. Bottom compact inspector bar
         float inspW = Math.min(this.sw - 20.0F, 430.0F * this.uiScale);
         float inspH = 68.0F * this.uiScale;
         float inspX = (this.sw - inspW) * 0.5F;
         float inspY = this.sh - inspH - 10.0F * this.uiScale + (1.0F - a) * 44.0F;
         this.inspectorRect.set(inspX, inspY, inspW, inspH);

         rectangle.render(
            ShapeProperties.create(matrix, inspX, inspY, inspW, inspH)
               .round(10.0F * this.uiScale)
               .thickness(0.85F)
               .outlineColor(0x38FFFFFF)
               .color(0xE40E121A)
               .build()
         );

         // Inspector header row
         float hdrY = inspY + 4.0F * this.uiScale;
         float hdrH = 18.0F * this.uiScale;
         float navSz = 16.0F * this.uiScale;
         this.inspPrevRect.set(inspX + 8.0F * this.uiScale, hdrY + 1.0F * this.uiScale, navSz, navSz);
         this.inspNextRect.set(inspX + 27.0F * this.uiScale, hdrY + 1.0F * this.uiScale, navSz, navSz);
         drawMiniBtn(matrix, chipFont, this.inspPrevRect, "‹", this.inspPrevRect.contains(mouseX, mouseY), accent);
         drawMiniBtn(matrix, chipFont, this.inspNextRect, "›", this.inspNextRect.contains(mouseX, mouseY), accent);

         ElementTransform selTr = this.activeTransforms.get(this.selectedElement);
         String selTitle = this.editorGroupMode ? "Вся группа" : this.selectedElement.displayName;
         chipFont.drawLeftInRow(matrix, selTitle, inspX + 49.0F * this.uiScale, hdrY, hdrH, 0xFFFFFFFF);
         String statusTxt = Math.round(selTr.scale * 100.0F) + "% · " + Math.round(selTr.rotation) + "°";
         float statusX = inspX + 54.0F * this.uiScale + chipFont.getStringWidth(selTitle);
         tinyFont.drawLeftInRow(matrix, statusTxt, statusX, hdrY + 0.5F, hdrH, 0xFF9CA3AF);

         // Right side quick actions: "0°" and "Видим"/"Скрыт"
         String visLabel = selTr.visible ? "Видим" : "Скрыт";
         float wVis = chipFont.getStringWidth(visLabel) + 14.0F * this.uiScale;
         float wZero = chipFont.getStringWidth("0°") + 14.0F * this.uiScale;
         this.inspVisibleRect.set(inspX + inspW - wVis - 8.0F * this.uiScale, hdrY + 1.0F * this.uiScale, wVis, navSz);
         this.inspZeroRotRect.set(this.inspVisibleRect.x - wZero - 5.0F * this.uiScale, hdrY + 1.0F * this.uiScale, wZero, navSz);
         drawChip(matrix, chipFont, this.inspZeroRotRect, "0°", false, this.inspZeroRotRect.contains(mouseX, mouseY), accent, false);
         if (!this.editorGroupMode) {
            drawChip(matrix, chipFont, this.inspVisibleRect, visLabel, selTr.visible, this.inspVisibleRect.contains(mouseX, mouseY), selTr.visible ? 0xFF4ADE80 : 0xFFF87171, false);
         }

         // Divider line
         rectangle.render(
            ShapeProperties.create(matrix, inspX + 8.0F * this.uiScale, inspY + 24.5F * this.uiScale, inspW - 16.0F * this.uiScale, 0.7F)
               .color(0x1EFFFFFF)
               .build()
         );

         // 2 Rows x 3 Sliders
         float padX = 10.0F * this.uiScale;
         float colGap = 12.0F * this.uiScale;
         float cellW = (inspW - padX * 2.0F - colGap * 2.0F) / 3.0F;
         float rowH = 19.0F * this.uiScale;
         float[] values = {selTr.scale, selTr.widthMul, selTr.heightMul, selTr.rotation, selTr.radiusMul, selTr.alpha};
         String[] formatted = {
            Math.round(selTr.scale * 100.0F) + "%",
            Math.round(selTr.widthMul * 100.0F) + "%",
            Math.round(selTr.heightMul * 100.0F) + "%",
            Math.round(selTr.rotation) + "°",
            Math.round(selTr.radiusMul * 100.0F) + "%",
            Math.round(selTr.alpha * 100.0F) + "%"
         };

         for (int i = 0; i < 6; i++) {
            int row = i / 3;
            int col = i % 3;
            float rx = inspX + padX + col * (cellW + colGap);
            float ry = inspY + 27.5F * this.uiScale + row * rowH;
            this.sliderRects[i].set(rx, ry, cellW, rowH);

            tinyFont.drawLeftInRow(matrix, SLIDER_LABELS[i], rx, ry, 10.0F * this.uiScale, 0xFFD0D6E2);
            float vw = tinyFont.getStringWidth(formatted[i]);
            tinyFont.drawLeftInRow(matrix, formatted[i], rx + cellW - vw, ry, 10.0F * this.uiScale, accent);

            float trackY = ry + 12.5F * this.uiScale;
            float trackH = 3.0F * this.uiScale;
            this.sliderTrackRects[i].set(rx, trackY - 3.0F * this.uiScale, cellW, trackH + 6.0F * this.uiScale);
            float frac = Math.clamp((values[i] - SLIDER_MIN[i]) / (SLIDER_MAX[i] - SLIDER_MIN[i]), 0.0F, 1.0F);
            rectangle.render(ShapeProperties.create(matrix, rx, trackY, cellW, trackH).round(trackH * 0.5F).color(0x33FFFFFF).build());
            if (frac > 0.01F) {
               rectangle.render(ShapeProperties.create(matrix, rx, trackY, Math.max(trackH, cellW * frac), trackH).round(trackH * 0.5F).color(accent).build());
            }
            float kx = rx + cellW * frac;
            float kr = (this.activeSlider == i || this.sliderRects[i].contains(mouseX, mouseY)) ? 3.8F * this.uiScale : 3.1F * this.uiScale;
            rectangle.render(
               ShapeProperties.create(matrix, kx - kr, trackY + trackH * 0.5F - kr, kr * 2.0F, kr * 2.0F)
                  .round(kr)
                  .thickness(0.8F)
                  .outlineColor(accent)
                  .color(0xFFFFFFFF)
                  .build()
            );
         }
      });
   }

   private void drawHandleCircle(Object matrix, float cx, float cy, float r, int borderCol) {
      rectangle.render(
         ShapeProperties.create(matrix, cx - r, cy - r, r * 2.0F, r * 2.0F)
            .round(r)
            .thickness(1.0F)
            .outlineColor(borderCol)
            .color(0xFFFFFFFF)
            .build()
      );
   }

   private void drawChip(Object matrix, FontRenderer font, HitRect rect, String label, boolean active, boolean hov, int accent, boolean solidAccent) {
      int bg;
      int border;
      int txt;
      if (solidAccent) {
         bg = hov ? accent : ColorUtil.multAlpha(accent, 0.88F);
         border = accent;
         txt = 0xFF0E121A;
      } else if (active) {
         bg = ColorUtil.multAlpha(accent, hov ? 0.34F : 0.24F);
         border = ColorUtil.multAlpha(accent, 0.85F);
         txt = 0xFFFFFFFF;
      } else {
         bg = hov ? 0x2EFFFFFF : 0x16FFFFFF;
         border = hov ? 0x55FFFFFF : 0x22FFFFFF;
         txt = 0xFFD0D6E2;
      }
      rectangle.render(
         ShapeProperties.create(matrix, rect.x, rect.y, rect.w, rect.h)
            .round(rect.h * 0.5F)
            .thickness(0.75F)
            .outlineColor(border)
            .color(bg)
            .build()
      );
      font.drawCenteredInRow(matrix, label, rect.x, rect.y, rect.w, rect.h, txt);
   }

   private void drawMiniBtn(Object matrix, FontRenderer font, HitRect rect, String label, boolean hov, int accent) {
      rectangle.render(
         ShapeProperties.create(matrix, rect.x, rect.y, rect.w, rect.h)
            .round(rect.h * 0.5F)
            .thickness(0.75F)
            .outlineColor(hov ? accent : 0x28FFFFFF)
            .color(hov ? 0x33FFFFFF : 0x18FFFFFF)
            .build()
      );
      font.drawCenteredInRow(matrix, label, rect.x, rect.y - 0.5F, rect.w, rect.h, 0xFFFFFFFF);
   }

   private void applySliderValue(int sliderIdx, double mx) {
      HitRect r = this.sliderRects[sliderIdx];
      float frac = Math.clamp((float)(mx - r.x) / Math.max(1.0F, r.w), 0.0F, 1.0F);
      float val = SLIDER_MIN[sliderIdx] + frac * (SLIDER_MAX[sliderIdx] - SLIDER_MIN[sliderIdx]);
      if (sliderIdx == 3) {
         // Light snap to 0° / multiples of 15°
         float near15 = Math.round(val / 15.0F) * 15.0F;
         if (Math.abs(val - near15) <= 2.5F) {
            val = near15;
         }
      }
      this.layout.ensureMaterialized(this.shownTheme, this.sw, this.sh, this.uiScale);
      this.layout.customModified = true;
      if (this.editorGroupMode) {
         for (MenuElementId id : ALL_ELEMENTS) {
            ElementTransform t = this.layout.elements.get(id.name());
            if (t != null) {
               setSliderField(t, sliderIdx, val);
               t.clamp();
            }
         }
      } else {
         ElementTransform t = this.layout.elements.get(this.selectedElement.name());
         if (t != null) {
            setSliderField(t, sliderIdx, val);
            t.clamp();
         }
      }
   }

   private static void setSliderField(ElementTransform t, int idx, float val) {
      switch (idx) {
         case 0 -> t.scale = val;
         case 1 -> t.widthMul = val;
         case 2 -> t.heightMul = val;
         case 3 -> t.rotation = val;
         case 4 -> t.radiusMul = val;
         case 5 -> t.alpha = val;
      }
   }

   private void snapshotGroup() {
      this.dragGroupSnapshot.clear();
      float sumX = 0.0F;
      float sumY = 0.0F;
      int cnt = 0;
      for (MenuElementId id : ALL_ELEMENTS) {
         ElementTransform src = this.layout.elements.get(id.name());
         if (src != null) {
            this.dragGroupSnapshot.put(id, src.copy());
            sumX += src.nx * this.sw;
            sumY += src.ny * this.sh;
            cnt++;
         }
      }
      this.groupCx = cnt > 0 ? sumX / cnt : this.sw * 0.5F;
      this.groupCy = cnt > 0 ? sumY / cnt : this.sh * 0.5F;
   }

   private boolean handleEditorMouseClick(double mx, double my, int button) {
      if (button != 0) return true;

      // Top bar chips
      LayoutPreset[] presets = LayoutPreset.values();
      for (int i = 0; i < presets.length; i++) {
         if (this.presetChipRects[i].contains(mx, my)) {
            this.layout.applyPreset(presets[i], this.shownTheme, this.sw, this.sh, this.uiScale);
            MainMenuStore.saveLayout(this.layout);
            SoundManager.playSound(SoundManager.ENABLE_MODULE);
            return true;
         }
      }
      if (this.groupChipRect.contains(mx, my)) {
         this.editorGroupMode = !this.editorGroupMode;
         SoundManager.playSound(SoundManager.OPEN_GUI);
         return true;
      }
      if (this.snapChipRect.contains(mx, my)) {
         this.layout.snapGuides = !this.layout.snapGuides;
         MainMenuStore.saveLayout(this.layout);
         return true;
      }
      if (this.resetChipRect.contains(mx, my)) {
         this.layout.applyPreset(this.layout.getPresetEnum(), this.shownTheme, this.sw, this.sh, this.uiScale);
         MainMenuStore.saveLayout(this.layout);
         SoundManager.playSound(SoundManager.DISABLE_MODULE);
         return true;
      }
      if (this.doneChipRect.contains(mx, my)) {
         this.closeEditor();
         return true;
      }
      if (this.topBarRect.contains(mx, my)) {
         return true;
      }

      // Inspector controls
      if (this.inspectorRect.contains(mx, my)) {
         if (this.inspPrevRect.contains(mx, my)) {
            int next = (this.selectedElement.ordinal() - 1 + ALL_ELEMENTS.length) % ALL_ELEMENTS.length;
            this.selectedElement = ALL_ELEMENTS[next];
            this.editorGroupMode = false;
            return true;
         }
         if (this.inspNextRect.contains(mx, my)) {
            int next = (this.selectedElement.ordinal() + 1) % ALL_ELEMENTS.length;
            this.selectedElement = ALL_ELEMENTS[next];
            this.editorGroupMode = false;
            return true;
         }
         if (this.inspZeroRotRect.contains(mx, my)) {
            this.layout.ensureMaterialized(this.shownTheme, this.sw, this.sh, this.uiScale);
            this.layout.customModified = true;
            if (this.editorGroupMode) {
               for (ElementTransform t : this.layout.elements.values()) {
                  if (t != null) t.rotation = 0.0F;
               }
            } else {
               ElementTransform t = this.layout.elements.get(this.selectedElement.name());
               if (t != null) t.rotation = 0.0F;
            }
            MainMenuStore.saveLayout(this.layout);
            return true;
         }
         if (!this.editorGroupMode && this.inspVisibleRect.contains(mx, my)) {
            this.layout.ensureMaterialized(this.shownTheme, this.sw, this.sh, this.uiScale);
            this.layout.customModified = true;
            ElementTransform t = this.layout.elements.get(this.selectedElement.name());
            if (t != null) {
               t.visible = !t.visible;
               MainMenuStore.saveLayout(this.layout);
            }
            return true;
         }
         for (int i = 0; i < 6; i++) {
            if (this.sliderRects[i].contains(mx, my)) {
               this.dragMode = DragMode.SLIDER;
               this.activeSlider = i;
               this.applySliderValue(i, mx);
               return true;
            }
         }
         return true;
      }

      // Gizmo handles on canvas
      float hitR = 7.5F * this.uiScale;
      float rotStem = 16.0F * this.uiScale;
      this.layout.ensureMaterialized(this.shownTheme, this.sw, this.sh, this.uiScale);

      if (this.editorGroupMode) {
         float[] gb = this.groupBounds();
         float gx = gb[0], gy = gb[1], gw = gb[2], gh = gb[3];
         float gcx = gx + gw * 0.5F;
         float gcy = gy + gh * 0.5F;
         if (Math.hypot(mx - gcx, my - (gy - rotStem)) <= hitR) {
            this.snapshotGroup();
            this.dragMode = DragMode.ROTATE;
            this.dragStartAngleRad = (float)Math.atan2(my - this.groupCy, mx - this.groupCx);
            return true;
         }
         float[][] corners = {{gx, gy}, {gx + gw, gy}, {gx + gw, gy + gh}, {gx, gy + gh}};
         for (float[] c : corners) {
            if (Math.hypot(mx - c[0], my - c[1]) <= hitR) {
               this.snapshotGroup();
               this.dragMode = DragMode.SCALE_CORNER;
               this.dragStartDist = Math.max(12.0F, (float)Math.hypot(mx - this.groupCx, my - this.groupCy));
               return true;
            }
         }
         // Drag anywhere inside group box (or on any element) moves the group
         boolean insideGroup = mx >= gx && mx <= gx + gw && my >= gy && my <= gy + gh;
         if (!insideGroup) {
            for (MenuElementId id : ALL_ELEMENTS) {
               if (this.hitTestElement(id, (float)mx, (float)my, true)) {
                  insideGroup = true;
                  break;
               }
            }
         }
         if (insideGroup) {
            this.snapshotGroup();
            this.dragMode = DragMode.MOVE;
            this.dragMouseStartX = (float)mx;
            this.dragMouseStartY = (float)my;
            return true;
         }
         return true;
      }

      // Single-element gizmos
      ElementTransform selTr = this.layout.elements.get(this.selectedElement.name());
      if (selTr != null) {
         float cx = this.elemCx(this.selectedElement);
         float cy = this.elemCy(this.selectedElement);
         float hw = this.elemW(this.selectedElement, selTr) * selTr.scale * 0.5F;
         float hh = this.elemH(this.selectedElement, selTr) * selTr.scale * 0.5F;

         // Top rotation handle
         float[] rotPos = this.localToScreen(cx, cy, selTr.rotation, 0.0F, -hh - rotStem);
         if (Math.hypot(mx - rotPos[0], my - rotPos[1]) <= hitR) {
            this.dragMode = DragMode.ROTATE;
            this.dragStartCx = cx;
            this.dragStartCy = cy;
            this.dragStartTransform = selTr.copy();
            this.dragStartAngleRad = (float)Math.atan2(my - cy, mx - cx);
            return true;
         }

         // 4 corner scale handles
         float[][] locals = {{-hw, -hh}, {hw, -hh}, {hw, hh}, {-hw, hh}};
         for (float[] lp : locals) {
            float[] sp = this.localToScreen(cx, cy, selTr.rotation, lp[0], lp[1]);
            if (Math.hypot(mx - sp[0], my - sp[1]) <= hitR) {
               this.dragMode = DragMode.SCALE_CORNER;
               this.dragStartCx = cx;
               this.dragStartCy = cy;
               this.dragStartTransform = selTr.copy();
               this.dragStartDist = Math.max(8.0F, (float)Math.hypot(mx - cx, my - cy));
               return true;
            }
         }

         // Right & bottom edge width/height handles
         float[] rightHandle = this.localToScreen(cx, cy, selTr.rotation, hw, 0.0F);
         if (Math.hypot(mx - rightHandle[0], my - rightHandle[1]) <= hitR) {
            this.dragMode = DragMode.SCALE_WIDTH;
            this.dragStartCx = cx;
            this.dragStartCy = cy;
            this.dragStartTransform = selTr.copy();
            return true;
         }
         float[] bottomHandle = this.localToScreen(cx, cy, selTr.rotation, 0.0F, hh);
         if (Math.hypot(mx - bottomHandle[0], my - bottomHandle[1]) <= hitR) {
            this.dragMode = DragMode.SCALE_HEIGHT;
            this.dragStartCx = cx;
            this.dragStartCy = cy;
            this.dragStartTransform = selTr.copy();
            return true;
         }
      }

      // Select & drag any element (check top-most last rendered first)
      for (int i = ALL_ELEMENTS.length - 1; i >= 0; i--) {
         MenuElementId id = ALL_ELEMENTS[i];
         if (this.hitTestElement(id, (float)mx, (float)my, true)) {
            this.selectedElement = id;
            ElementTransform t = this.layout.elements.get(id.name());
            if (t != null) {
               this.dragMode = DragMode.MOVE;
               this.dragMouseStartX = (float)mx;
               this.dragMouseStartY = (float)my;
               this.dragStartCx = t.nx * this.sw;
               this.dragStartCy = t.ny * this.sh;
               this.dragStartTransform = t.copy();
            }
            return true;
         }
      }
      return true;
   }

   private void handleEditorDrag(double mx, double my) {
      this.snapLineX = null;
      this.snapLineY = null;
      if (this.dragMode == DragMode.SLIDER && this.activeSlider >= 0) {
         this.applySliderValue(this.activeSlider, mx);
         return;
      }

      this.layout.customModified = true;

      if (this.editorGroupMode) {
         if (this.dragMode == DragMode.MOVE) {
            float dx = (float)mx - this.dragMouseStartX;
            float dy = (float)my - this.dragMouseStartY;
            float targetCx = this.groupCx + dx;
            float targetCy = this.groupCy + dy;
            if (this.layout.snapGuides) {
               float snapDist = 5.0F * this.uiScale;
               if (Math.abs(targetCx - this.sw * 0.5F) <= snapDist) {
                  dx += (this.sw * 0.5F - targetCx);
                  this.snapLineX = this.sw * 0.5F;
               }
               if (Math.abs(targetCy - this.sh * 0.5F) <= snapDist) {
                  dy += (this.sh * 0.5F - targetCy);
                  this.snapLineY = this.sh * 0.5F;
               }
            }
            for (var e : this.dragGroupSnapshot.entrySet()) {
               ElementTransform cur = this.layout.elements.get(e.getKey().name());
               ElementTransform orig = e.getValue();
               if (cur != null) {
                  cur.nx = (orig.nx * this.sw + dx) / this.sw;
                  cur.ny = (orig.ny * this.sh + dy) / this.sh;
                  cur.clamp();
               }
            }
         } else if (this.dragMode == DragMode.SCALE_CORNER) {
            float distNow = Math.max(8.0F, (float)Math.hypot(mx - this.groupCx, my - this.groupCy));
            float factor = distNow / Math.max(1.0F, this.dragStartDist);
            for (var e : this.dragGroupSnapshot.entrySet()) {
               ElementTransform cur = this.layout.elements.get(e.getKey().name());
               ElementTransform orig = e.getValue();
               if (cur != null) {
                  cur.scale = orig.scale * factor;
                  cur.nx = (this.groupCx + (orig.nx * this.sw - this.groupCx) * factor) / this.sw;
                  cur.ny = (this.groupCy + (orig.ny * this.sh - this.groupCy) * factor) / this.sh;
                  cur.clamp();
               }
            }
         } else if (this.dragMode == DragMode.ROTATE) {
            float angNow = (float)Math.atan2(my - this.groupCy, mx - this.groupCx);
            float deltaDeg = (float)Math.toDegrees(angNow - this.dragStartAngleRad);
            if (this.layout.snapGuides) {
               float near15 = Math.round(deltaDeg / 15.0F) * 15.0F;
               if (Math.abs(deltaDeg - near15) <= 3.5F) {
                  deltaDeg = near15;
               }
            }
            float rad = (float)Math.toRadians(deltaDeg);
            float cos = Mth.cos(rad);
            float sin = Mth.sin(rad);
            for (var e : this.dragGroupSnapshot.entrySet()) {
               ElementTransform cur = this.layout.elements.get(e.getKey().name());
               ElementTransform orig = e.getValue();
               if (cur != null) {
                  float ox = orig.nx * this.sw - this.groupCx;
                  float oy = orig.ny * this.sh - this.groupCy;
                  cur.nx = (this.groupCx + ox * cos - oy * sin) / this.sw;
                  cur.ny = (this.groupCy + ox * sin + oy * cos) / this.sh;
                  cur.rotation = ElementTransform.normalizeAngle(orig.rotation + deltaDeg);
                  cur.clamp();
               }
            }
         }
         return;
      }

      // Single element drag
      ElementTransform cur = this.layout.elements.get(this.selectedElement.name());
      if (cur == null || this.dragStartTransform == null) {
         return;
      }
      if (this.dragMode == DragMode.MOVE) {
         float nx = this.dragStartCx + ((float)mx - this.dragMouseStartX);
         float ny = this.dragStartCy + ((float)my - this.dragMouseStartY);
         if (this.layout.snapGuides) {
            float snapDist = 5.0F * this.uiScale;
            float bestDx = snapDist + 1.0F;
            float bestDy = snapDist + 1.0F;
            float snapX = nx;
            float snapY = ny;
            if (Math.abs(nx - this.sw * 0.5F) <= snapDist) {
               bestDx = Math.abs(nx - this.sw * 0.5F);
               snapX = this.sw * 0.5F;
               this.snapLineX = snapX;
            }
            if (Math.abs(ny - this.sh * 0.5F) <= snapDist) {
               bestDy = Math.abs(ny - this.sh * 0.5F);
               snapY = this.sh * 0.5F;
               this.snapLineY = snapY;
            }
            for (MenuElementId other : ALL_ELEMENTS) {
               if (other == this.selectedElement) continue;
               float ox = this.elemCx(other);
               float oy = this.elemCy(other);
               float ddx = Math.abs(nx - ox);
               if (ddx < bestDx) {
                  bestDx = ddx;
                  snapX = ox;
                  this.snapLineX = ox;
               }
               float ddy = Math.abs(ny - oy);
               if (ddy < bestDy) {
                  bestDy = ddy;
                  snapY = oy;
                  this.snapLineY = oy;
               }
            }
            nx = snapX;
            ny = snapY;
         }
         cur.nx = nx / this.sw;
         cur.ny = ny / this.sh;
         cur.clamp();
      } else if (this.dragMode == DragMode.SCALE_CORNER) {
         float distNow = Math.max(6.0F, (float)Math.hypot(mx - this.dragStartCx, my - this.dragStartCy));
         cur.scale = this.dragStartTransform.scale * (distNow / Math.max(1.0F, this.dragStartDist));
         cur.clamp();
      } else if (this.dragMode == DragMode.SCALE_WIDTH) {
         float dx = (float)mx - this.dragStartCx;
         float dy = (float)my - this.dragStartCy;
         float rad = (float)Math.toRadians(-this.dragStartTransform.rotation);
         float lx = Math.abs(dx * Mth.cos(rad) - dy * Mth.sin(rad));
         float halfBase = Math.max(4.0F, this.baseWidth(this.selectedElement) * this.dragStartTransform.scale * 0.5F);
         cur.widthMul = lx / halfBase;
         cur.clamp();
      } else if (this.dragMode == DragMode.SCALE_HEIGHT) {
         float dx = (float)mx - this.dragStartCx;
         float dy = (float)my - this.dragStartCy;
         float rad = (float)Math.toRadians(-this.dragStartTransform.rotation);
         float ly = Math.abs(dx * Mth.sin(rad) + dy * Mth.cos(rad));
         float halfBase = Math.max(4.0F, this.baseHeight(this.selectedElement) * this.dragStartTransform.scale * 0.5F);
         cur.heightMul = ly / halfBase;
         cur.clamp();
      } else if (this.dragMode == DragMode.ROTATE) {
         float deg = (float)Math.toDegrees(Math.atan2(my - this.dragStartCy, mx - this.dragStartCx)) + 90.0F;
         deg = ElementTransform.normalizeAngle(deg);
         if (this.layout.snapGuides) {
            float near15 = Math.round(deg / 15.0F) * 15.0F;
            if (Math.abs(deg - near15) <= 3.5F) {
               deg = near15;
            }
         }
         cur.rotation = deg;
         cur.clamp();
      }
   }

   // ============================= GALLERY OVERLAY =============================

   private void renderGalleryOverlay(Object matrix, float sw, float sh, float dt, int mouseX, int mouseY) {
      float a = UiAnim.outCubic(this.galleryAnim);
      float flyOffset = (1.0F - a) * 145.0F * this.uiScale;

      int scrimTop = ColorUtil.multAlpha(0xFF04060A, a * 0.22F);
      int scrimBot = ColorUtil.multAlpha(0xFF04060A, a * 0.78F);
      rectangle.render(ShapeProperties.create(matrix, 0.0F, 0.0F, sw, sh).color(scrimBot, scrimTop, scrimBot, scrimTop).build());

      MainMenuTheme[] themes = MainMenuTheme.values();
      this.cardBaseW = Math.min(sw * 0.31F, 198.0F * this.uiScale);
      this.cardBaseH = this.cardBaseW * (9.0F / 16.0F);
      float centerX = sw * 0.5F;
      this.galleryCenterY = sh - this.cardBaseH * 0.5F - 66.0F * this.uiScale + flyOffset;

      FontRenderer titleFont = Fonts.getSize(Math.max(12, Math.round(14.5F * this.uiScale)), Fonts.Type.INTER_BOLD);
      FontRenderer subFont = Fonts.getSize(Math.max(10, Math.round(10.5F * this.uiScale)), Fonts.Type.INTER_DEFAULT);
      float hdrY = this.galleryCenterY - this.cardBaseH * 0.5F - 30.0F * this.uiScale;
      MathUtil.setAlpha(a, () -> {
         titleFont.drawCenteredInRow(matrix, "Выберите стиль меню", 0.0F, hdrY, sw, 18.0F * this.uiScale, 0xFFFFFFFF);
         subFont.drawCenteredInRow(matrix, "Листайте колёсиком, свайпом или стрелками", 0.0F, hdrY + 14.0F * this.uiScale, sw, 14.0F * this.uiScale, 0xFFD0D6E2);
      });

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

            rectangle.render(
               ShapeProperties.create(matrix, x - 1.5F, y + 4.0F * this.uiScale, cw + 3.0F, ch + 3.0F)
                  .round(10.0F * scale)
                  .color(ColorUtil.multAlpha(0xFF000000, alphaCard * (focused ? 0.62F : 0.36F)))
                  .build()
            );

            int borderCol = focused ? th.accentColor : ColorUtil.multAlpha(0xFFFFFFFF, 0.24F * alphaCard);
            rectangle.render(
               ShapeProperties.create(matrix, x - 1.4F, y - 1.4F, cw + 2.8F, ch + 2.8F)
                  .round(10.5F * scale)
                  .color(borderCol)
                  .build()
            );

            int imgTint = (Math.clamp(Math.round(alphaCard * 255.0F), 0, 255) << 24) | 0x00FFFFFF;
            GuiTextureRenderer.draw(matrix, th.thumbTex, x, y, cw, ch, imgTint, 9.0F * scale, FilterMode.LINEAR);

            if (isSaved) {
               String activeTxt = "Активна";
               float bw = cardSubFont.getStringWidth(activeTxt) + 10.0F * scale;
               float bh = 13.0F * scale;
               float bx = x + cw - bw - 6.0F * scale;
               float by = y + 6.0F * scale;
               rectangle.render(ShapeProperties.create(matrix, bx, by, bw, bh).round(bh * 0.5F).color(0xCC0D1117).build());
               cardSubFont.drawCenteredInRow(matrix, activeTxt, bx, by, bw, bh, 0xFF4ADE80);
            }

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

         this.arrowSize = 24.0F * this.uiScale;
         this.prevArrowX = centerX - this.cardBaseW * 0.5F - this.arrowSize - 12.0F * this.uiScale;
         this.nextArrowX = centerX + this.cardBaseW * 0.5F + 12.0F * this.uiScale;
         this.prevArrowY = this.galleryCenterY - this.arrowSize * 0.5F;
         this.nextArrowY = this.prevArrowY;

         drawArrowBtn(matrix, this.prevArrowX, this.prevArrowY, this.arrowSize, "‹", mouseX, mouseY, this.galleryIdx > 0);
         drawArrowBtn(matrix, this.nextArrowX, this.nextArrowY, this.arrowSize, "›", mouseX, mouseY, this.galleryIdx < themes.length - 1);

         float ctrlY = this.galleryCenterY + this.cardBaseH * 0.5F + 12.0F * this.uiScale;
         this.dotsCenterY = ctrlY + 4.0F * this.uiScale;
         float dotGap = 5.0F * this.uiScale;
         float totalDotsW = 0.0F;
         for (int i = 0; i < themes.length; i++) {
            float act = Math.clamp(1.0F - Math.abs(i - this.carouselPos), 0.0F, 1.0F);
            totalDotsW += (4.5F + 10.0F * act) * this.uiScale + (i + 1 < themes.length ? dotGap : 0.0F);
         }
         float dx = centerX - totalDotsW * 0.5F;
         for (int i = 0; i < themes.length; i++) {
            float act = Math.clamp(1.0F - Math.abs(i - this.carouselPos), 0.0F, 1.0F);
            float dw = (4.5F + 10.0F * act) * this.uiScale;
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
         int btnFill;
         int btnTxt;
         if (focusTheme == MainMenuTheme.CAT) {
            btnFill = selHov ? 0xFFFFFFFF : 0xE6F2F4F8;
            btnTxt = 0xFF1A1E26;
         } else if (focusTheme.lightTheme) {
            btnFill = selHov ? focusTheme.accentColor : ColorUtil.multAlpha(focusTheme.accentColor, 0.90F);
            btnTxt = 0xFFFFFFFF;
         } else {
            btnFill = selHov ? focusTheme.accentColor : ColorUtil.multAlpha(focusTheme.accentColor, 0.85F);
            btnTxt = 0xFF0E1117;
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

         sf.drawCenteredInRow(matrix, "×", this.altModalX + this.altModalW - 24.0F, this.altModalY + 8.0F, 16.0F, 16.0F, 0xFFD0D6E2);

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

         float lx = ix + iw + 6.0F;
         float lw = 54.0F;
         rectangle.render(ShapeProperties.create(matrix, lx, iy, lw, ih).round(6.0F).color(0xFF4F7DF3).build());
         sf.drawCenteredInRow(matrix, "Войти", lx, iy, lw, ih, 0xFFFFFFFF);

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

   // ============================= INPUT =============================

   @Override
   public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
      double mx = click.x();
      double my = click.y();
      int button = click.button();

      // Top-right New | Old mode switcher
      boolean modeVisible = this.newMode || (!this.editorOpen && !this.galleryOpen && !this.altModalOpen);
      if (button == 0 && modeVisible
         && mx >= this.modePillX && mx <= this.modePillX + this.modePillW
         && my >= this.modePillY && my <= this.modePillY + this.modePillH) {
         boolean pickNew = mx < this.modePillX + this.modePillW * 0.5F;
         if (this.newMode != pickNew) {
            this.newMode = pickNew;
            MainMenuStore.setNewMode(pickNew);
            SoundManager.playSound(SoundManager.CLICK);
         }
         return true;
      }

      if (this.newMode) {
         return this.newMenu.mouseClicked(click, this) ? true : super.mouseClicked(click, doubleClick);
      }

      if (this.altModalOpen) {
         if (button != 0) return true;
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

      if (this.editorOpen) {
         return this.handleEditorMouseClick(mx, my, button);
      }

      if (this.galleryOpen) {
         if (button != 0) return true;
         MainMenuTheme[] themes = MainMenuTheme.values();

         if (mx >= this.prevArrowX && mx <= this.prevArrowX + this.arrowSize && my >= this.prevArrowY && my <= this.prevArrowY + this.arrowSize) {
            this.setGalleryIndex(this.galleryIdx - 1);
            return true;
         }
         if (mx >= this.nextArrowX && mx <= this.nextArrowX + this.arrowSize && my >= this.nextArrowY && my <= this.nextArrowY + this.arrowSize) {
            this.setGalleryIndex(this.galleryIdx + 1);
            return true;
         }
         if (mx >= this.selectBtnX && mx <= this.selectBtnX + this.selectBtnW && my >= this.selectBtnY && my <= this.selectBtnY + this.selectBtnH) {
            this.confirmTheme(themes[this.galleryIdx]);
            return true;
         }

         float topBound = this.galleryCenterY - this.cardBaseH * 0.5F - 14.0F * this.uiScale;
         float botBound = this.galleryCenterY + this.cardBaseH * 0.5F + 14.0F * this.uiScale;
         if (my >= topBound && my <= botBound) {
            this.draggingCarousel = true;
            this.dragStartX = mx;
            this.dragStartCarousel = this.carouselPos;
            this.dragMoved = false;
            return true;
         }
         if (my < topBound - 32.0F * this.uiScale) {
            this.closeGalleryCancel();
            return true;
         }
         return true;
      }

      if (button != 0) {
         return super.mouseClicked(click, doubleClick);
      }

      // Bottom dual pills
      if (mx >= this.themePillX && mx <= this.themePillX + this.themePillW && my >= this.themePillY && my <= this.themePillY + this.themePillH) {
         this.galleryOpen = true;
         this.galleryOpenedOnce = true;
         this.galleryIdx = this.activeTheme.ordinal();
         this.carouselPos = this.galleryIdx;
         SoundManager.playSound(SoundManager.OPEN_GUI);
         return true;
      }
      if (mx >= this.editPillX && mx <= this.editPillX + this.editPillW && my >= this.editPillY && my <= this.editPillY + this.editPillH) {
         this.openEditor();
         return true;
      }

      // Social buttons (rotated hit test)
      if (this.hitTestElement(MenuElementId.SOCIAL_TELEGRAM, (float)mx, (float)my, false)) {
         this.openUrl(URL_TELEGRAM);
         return true;
      }
      if (this.hitTestElement(MenuElementId.SOCIAL_DISCORD, (float)mx, (float)my, false)) {
         this.openUrl(URL_DISCORD);
         return true;
      }

      // 5 Main Buttons (rotated hit test)
      for (int i = 0; i < 5; i++) {
         MenuElementId id = ALL_ELEMENTS[1 + i];
         if (this.hitTestElement(id, (float)mx, (float)my, false)) {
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
      if (this.newMode) {
         return this.newMenu.mouseDragged(click, deltaX, deltaY) ? true : super.mouseDragged(click, deltaX, deltaY);
      }
      if (this.editorOpen && this.dragMode != DragMode.NONE) {
         this.handleEditorDrag(click.x(), click.y());
         return true;
      }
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
      if (this.newMode) {
         return this.newMenu.mouseReleased(click) ? true : super.mouseReleased(click);
      }
      if (this.editorOpen && this.dragMode != DragMode.NONE) {
         this.dragMode = DragMode.NONE;
         this.activeSlider = -1;
         this.snapLineX = null;
         this.snapLineY = null;
         this.dragStartTransform = null;
         this.dragGroupSnapshot.clear();
         MainMenuStore.saveLayout(this.layout);
         return true;
      }
      if (this.draggingCarousel) {
         this.draggingCarousel = false;
         if (!this.dragMoved) {
            float centerX = this.sw * 0.5F;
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
      if (this.editorOpen) {
         if (Math.abs(vertical) > 0.05) {
            long win = window.handle();
            boolean shift = GLFW.glfwGetKey(win, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
               || GLFW.glfwGetKey(win, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
            this.layout.ensureMaterialized(this.shownTheme, this.sw, this.sh, this.uiScale);
            this.layout.customModified = true;
            float step = vertical > 0 ? 1.0F : -1.0F;
            if (this.editorGroupMode) {
               for (ElementTransform t : this.layout.elements.values()) {
                  if (t != null) {
                     if (shift) {
                        t.rotation = ElementTransform.normalizeAngle(t.rotation + step * 5.0F);
                     } else {
                        t.scale += step * 0.05F;
                     }
                     t.clamp();
                  }
               }
            } else {
               ElementTransform t = this.layout.elements.get(this.selectedElement.name());
               if (t != null) {
                  if (shift) {
                     t.rotation = ElementTransform.normalizeAngle(t.rotation + step * 5.0F);
                  } else {
                     t.scale += step * 0.05F;
                  }
                  t.clamp();
               }
            }
            MainMenuStore.saveLayout(this.layout);
         }
         return true;
      }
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
      if (this.newMode) {
         return this.newMenu.keyPressed(input) ? true : super.keyPressed(input);
      }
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

      if (this.editorOpen) {
         if (key == GLFW.GLFW_KEY_ESCAPE) {
            this.closeEditor();
            return true;
         }
         if (key == GLFW.GLFW_KEY_R) {
            this.layout.ensureMaterialized(this.shownTheme, this.sw, this.sh, this.uiScale);
            this.layout.customModified = true;
            if (this.editorGroupMode) {
               for (ElementTransform t : this.layout.elements.values()) {
                  if (t != null) t.rotation = 0.0F;
               }
            } else {
               ElementTransform t = this.layout.elements.get(this.selectedElement.name());
               if (t != null) t.rotation = 0.0F;
            }
            MainMenuStore.saveLayout(this.layout);
            return true;
         }
         float step = input.hasShiftDown() ? 8.0F : 2.0F;
         float dx = 0.0F, dy = 0.0F;
         if (key == GLFW.GLFW_KEY_LEFT) dx = -step;
         else if (key == GLFW.GLFW_KEY_RIGHT) dx = step;
         else if (key == GLFW.GLFW_KEY_UP) dy = -step;
         else if (key == GLFW.GLFW_KEY_DOWN) dy = step;
         if (dx != 0.0F || dy != 0.0F) {
            this.layout.ensureMaterialized(this.shownTheme, this.sw, this.sh, this.uiScale);
            this.layout.customModified = true;
            if (this.editorGroupMode) {
               for (ElementTransform t : this.layout.elements.values()) {
                  if (t != null) {
                     t.nx += dx / this.sw;
                     t.ny += dy / this.sh;
                     t.clamp();
                  }
               }
            } else {
               ElementTransform t = this.layout.elements.get(this.selectedElement.name());
               if (t != null) {
                  t.nx += dx / this.sw;
                  t.ny += dy / this.sh;
                  t.clamp();
               }
            }
            MainMenuStore.saveLayout(this.layout);
            return true;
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
         this.galleryOpenedOnce = true;
         this.galleryIdx = this.activeTheme.ordinal();
         this.carouselPos = this.galleryIdx;
         SoundManager.playSound(SoundManager.OPEN_GUI);
         return true;
      }
      if (key == GLFW.GLFW_KEY_E) {
         this.openEditor();
         return true;
      }
      return super.keyPressed(input);
   }

   @Override
   public boolean charTyped(CharacterEvent input) {
      if (this.newMode) {
         return this.newMenu.charTyped(input) ? true : super.charTyped(input);
      }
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
