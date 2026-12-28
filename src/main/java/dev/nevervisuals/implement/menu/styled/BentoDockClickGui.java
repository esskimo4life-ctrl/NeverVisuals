package dev.nevervisuals.implement.menu.styled;

import com.mojang.blaze3d.textures.FilterMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.setting.Setting;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.other.StringUtil;
import dev.nevervisuals.base.util.render.compat.GuiMatrixCompat;
import dev.nevervisuals.base.util.render.compat.GuiTextureRenderer;
import dev.nevervisuals.core.Main;
import dev.nevervisuals.implement.features.modules.hud.ClickGuiEditor;
import dev.nevervisuals.implement.menu.MenuScreen;

/**
 * Bento Dock ClickGUI — dark frosted-glass Bento grid with top command search,
 * quick presets, right-hand settings inspector drawer, and floating bottom category Dock.
 */
public final class BentoDockClickGui implements QuickImports {
   private static final Identifier[] AVATARS = java.util.stream.IntStream.range(0, 12)
      .mapToObj(i -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/ui/avatars/" + i + ".png"))
      .toArray(Identifier[]::new);

   private static final float WIN_W = 556.0F;
   private static final float WIN_H = 334.0F;
   private static final float HEADER_H = 46.0F;
   private static final float PRESET_BAR_H = 24.0F;
   private static final float DOCK_H = 40.0F;
   private static final float DOCK_GAP = 10.0F;

   private static final String[] PRESETS = new String[]{"PvP", "Эстетика", "FPS", "Стрим"};
   private static final String[] SETTINGS_TABS = new String[]{"general", "themes", "friends", "waypoints", "configs"};
   private static final String[] SETTINGS_LABELS = new String[]{"Основные", "Темы", "Друзья", "Метки", "Конфиги"};

   private static final Set<String> PRESET_PVP = Set.of(
      "nametags", "targetrender", "hitcolor", "hitrange", "handtweaks",
      "hitparticles", "hitbubbles", "hitmarker",
      "autosprint", "targethud", "watermark", "hotbar", "potions", "cooldowns"
   );
   private static final Set<String> PRESET_AESTHETIC = Set.of(
      "pet", "cape", "wings", "halo", "atmosphere", "saturation",
      "jumpcircles", "trails", "killeffect", "ambientparticles",
      "watermark", "targethud", "motionblur", "worldtheme"
   );
   private static final Set<String> PRESET_FPS = Set.of(
      "bright", "autosprint", "watermark", "targethud", "nametags", "norender"
   );
   private static final Set<String> PRESET_STREAM = Set.of(
      "nameprotect", "streamermode", "watermark", "targethud", "pet", "atmosphere", "cape"
   );

   private static final int HIT_MODULE = 1;
   private static final int HIT_EXPAND = 2;
   private static final int HIT_DOCK_TAB = 3;
   private static final int HIT_SEARCH = 4;
   private static final int HIT_SEARCH_CLEAR = 5;
   private static final int HIT_SETTINGS_BTN = 6;
   private static final int HIT_SETTINGS_TAB = 7;
   private static final int HIT_FAVORITE = 8;
   private static final int HIT_RESET_MODULE = 9;
   private static final int HIT_HUD = 10;
   private static final int HIT_PRESET = 11;
   private static final int HIT_BIND_MODULE = 12;
   private static final int HIT_CFG_BTN = 13;
   private static final int HIT_CFG_ITEM = 14;
   private static final int HIT_CFG_MANAGE = 15;

   private record Hit(float x, float y, float w, float h, int kind, Object payload) {
      boolean contains(double mx, double my) {
         return mx >= this.x && mx <= this.x + this.w && my >= this.y && my <= this.y + this.h;
      }
   }

   private final GuiSharedState state = new GuiSharedState();
   private final ClickGuiDecorRenderer decor = new ClickGuiDecorRenderer();
   private final Set<Module> expanded = new HashSet<>();
   private final List<Hit> hits = new ArrayList<>();

   private String activePreset = "PvP";
   private float avatarX;
   private float avatarY;
   private float reveal;
   private boolean choosing;

   private boolean configMenuOpen;
   private float cfgBtnX;
   private float cfgBtnY;
   private float cfgBtnW;

   private boolean dragging;
   private double grabX;
   private double grabY;
   private float offsetX;
   private float offsetY;
   private float limitX;
   private float limitY;

   private float mainX;
   private float mainY;
   private float dockX;
   private float dockY;
   private float dockW;
   private float pivotX;
   private float pivotY;
   private float totalScale = 1.0F;

   private float bodyX;
   private float bodyY;
   private float bodyW;
   private float bodyH;
   private float bodyMaxScroll;

   private float dockIndicatorX = -1.0F;
   private float dockIndicatorW = 54.0F;
   private float tabAnim = 1.0F;
   private float lastFrameDt = 0.016F;
   private long lastFrameNanos;

   public void render(GuiGraphics context, int mouseX, int mouseY, float delta, MenuScreen host) {
      long now = System.nanoTime();
      float dt = this.lastFrameNanos == 0L ? 0.016F : Math.clamp((now - this.lastFrameNanos) * 1.0E-9F, 0.001F, 0.05F);
      this.lastFrameNanos = now;
      this.lastFrameDt = dt;
      ClickGuiEditor editor = ClickGuiEditor.getInstance();
      float animDt = Math.clamp(dt * (editor != null ? editor.getAnimSpeed() : 1.0F), 0.001F, 0.08F);
      this.state.updateScrolls(animDt);
      this.tabAnim = UiAnim.approach(this.tabAnim, 1.0F, animDt, 14.0F);

      this.updateGeometry(host);
      double[] local = this.toCanvas(mouseX, mouseY);
      double mx = local[0];
      double my = local[1];

      this.hits.clear();
      this.state.widgets.resetHitAreas();
      this.state.subPages.resetHits();

      UiPalette p = UiPalette.current();
      List<GuiSharedState.NavTab> tabs = this.state.buildTabs(true);
      GuiSharedState.NavTab activeTab = this.state.resolveActiveTab(tabs);

      float swScreen = Math.max(1.0F, window.getGuiScaledWidth());
      float shScreen = Math.max(1.0F, window.getGuiScaledHeight());

      Matrix3x2fStack stack = context.pose();
      MathUtil.setAlpha(host.getScaleAnimation(), () -> {
         float dim = editor != null ? editor.getBackdropDim() : 0.35F;
         if (dim > 0.005F) {
            rectangle.render(ShapeProperties.create(stack, 0.0F, 0.0F, swScreen, shScreen).color(UiPalette.withAlpha(0xFF000000, dim)).build());
         }
         if (editor != null) {
            this.decor.renderParticles(stack, swScreen, shScreen, animDt, p, editor.getEffectiveParticles());
         }
      });

      stack.pushMatrix();
      stack.translate(this.pivotX + this.offsetX, this.pivotY + this.offsetY);
      stack.scale(this.totalScale, this.totalScale);
      stack.translate(-this.pivotX, -this.pivotY);

      MathUtil.setAlpha(host.getScaleAnimation(), () -> {
         Object matrix = context.pose();

         // Subtle drop shadow + dark frosted-glass Bento container
         rectangle.render(
            ShapeProperties.create(matrix, this.mainX - 2.0F, this.mainY - 1.0F, WIN_W + 4.0F, WIN_H + 4.0F)
               .round(16.0F)
               .color(0x45000000)
               .build()
         );
         rectangle.render(
            ShapeProperties.create(matrix, this.mainX, this.mainY, WIN_W, WIN_H)
               .round(14.0F)
               .thickness(0.9F)
               .outlineColor(0x1EFFFFFF)
               .color(p.windowBgTop)
               .build()
         );

         this.renderHeader(matrix, p, mx, my);
         this.renderPresetBar(matrix, p, mx, my);

         float slideOffset = (1.0F - UiAnim.outCubic(this.tabAnim)) * 10.0F;
         stack.pushMatrix();
         stack.translate(slideOffset, 0.0F);
         MathUtil.setAlpha(0.40F + 0.60F * UiAnim.outCubic(this.tabAnim), () -> {
            if (this.state.settingsOpen && this.state.searchText.isEmpty()) {
               this.renderSettingsBody(matrix, p, mx - slideOffset, my);
            } else {
               this.renderBentoBody(matrix, p, activeTab, mx - slideOffset, my);
            }
         });
         stack.popMatrix();

         this.renderDock(matrix, p, tabs, activeTab, dt, mx, my);

         if (editor != null && editor.isGarlandEnabled()) {
            this.decor.renderGarland(stack, this.dockX, this.dockY, this.dockW, DOCK_H, this.mainX, this.mainY, WIN_W, WIN_H, p);
         }
         this.renderPortraits(matrix, p, mx, my);
         this.renderConfigDropdown(matrix, p, mx, my);
      });

      stack.popMatrix();
   }

   private void updateGeometry(MenuScreen host) {
      float sw = window.getGuiScaledWidth();
      float sh = window.getGuiScaledHeight();
      float totalH = WIN_H + DOCK_GAP + DOCK_H;
      float baseScale = Math.min(1.0F, Math.min((sw - 24.0F) / WIN_W, (sh - 22.0F) / totalH));
      ClickGuiEditor editor = ClickGuiEditor.getInstance();
      this.totalScale = baseScale * (editor != null ? editor.getMenuScale() : 0.90F);

      this.limitX = Math.max(0.0F, (sw - WIN_W * this.totalScale) * 0.5F - 4.0F);
      this.limitY = Math.max(0.0F, (sh - totalH * this.totalScale) * 0.5F - 4.0F);
      this.offsetX = Math.clamp(this.offsetX, -this.limitX, this.limitX);
      this.offsetY = Math.clamp(this.offsetY, -this.limitY, this.limitY);

      this.mainX = (sw - WIN_W) * 0.5F;
      this.mainY = (sh - totalH) * 0.5F;
      this.dockY = this.mainY + WIN_H + DOCK_GAP;

      this.pivotX = sw * 0.5F;
      this.pivotY = sh * 0.5F;
      host.x = (int) this.mainX;
      host.y = (int) this.mainY;
      host.width = (int) WIN_W;
      host.height = (int) WIN_H;

      this.bodyX = this.mainX + 12.0F;
      this.bodyY = this.mainY + HEADER_H + PRESET_BAR_H + 8.0F;
      this.bodyW = WIN_W - 24.0F;
      this.bodyH = WIN_H - HEADER_H - PRESET_BAR_H - 18.0F;
   }

   private double[] toCanvas(double rawX, double rawY) {
      return new double[]{
         this.pivotX + (rawX - this.offsetX - this.pivotX) / this.totalScale,
         this.pivotY + (rawY - this.offsetY - this.pivotY) / this.totalScale
      };
   }

   private void renderHeader(Object matrix, UiPalette p, double mx, double my) {
      float hy = this.mainY;
      float leftX = this.mainX + 12.0F;
      float rightX = this.mainX + WIN_W - 12.0F;

      // Subtle header divider
      rectangle.render(ShapeProperties.create(matrix, this.mainX + 10.0F, hy + HEADER_H - 1.0F, WIN_W - 20.0F, 0.8F).color(p.divider).build());

      // Brand tile + optional Santa hat + name + drag grip dots
      FontRenderer brand = Fonts.getSize(15, Fonts.Type.INTER_BOLD);
      p.drawControl(matrix, leftX, hy + 10.0F, 26.0F, 26.0F, 8.0F, true);
      UiPalette.drawIcon(matrix, UiIcons.NEVER_LOGO, leftX + 4.0F, hy + 14.0F, 18.0F, 18.0F, p.accent);
      if (ClickGuiEditor.isSantaHatEnabled()) {
         ClickGuiDecorRenderer.renderSantaHat(matrix, leftX + 4.0F, hy + 14.0F, 18.0F);
      }
      brand.drawLeftInRow(matrix, UiIcons.BRAND, leftX + 32.0F, hy, HEADER_H, p.textPrimary);
      float grip = leftX + 40.0F + brand.getStringWidth(UiIcons.BRAND);
      for (int i = 0; i < 6; i++) {
         p.panel(matrix, grip + (i % 2) * 4.5F, hy + 17.5F + (i / 2) * 4.5F, 2.0F, 2.0F, 1.0F, this.dragging ? p.accent : p.textMuted);
      }

      float pillH = 24.0F;
      float pillY = hy + (HEADER_H - pillH) * 0.5F;

      // 1. User avatar pill (right-click opens 12-avatar picker)
      FontRenderer userFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      String username = mc.getUser() != null && mc.getUser().getName() != null ? mc.getUser().getName() : "Player";
      float nameW = Math.min(76.0F, userFont.getStringWidth(username));
      float userPillW = 26.0F + nameW + 7.0F;
      float userX = rightX - userPillW;
      rectangle.render(
         ShapeProperties.create(matrix, userX, pillY, userPillW, pillH)
            .round(12.0F)
            .thickness(0.8F)
            .outlineColor(0x24FFFFFF)
            .color(0x16FFFFFF)
            .build()
      );
      this.avatarX = userX + 3.0F;
      this.avatarY = pillY + 3.0F;
      this.portrait(matrix, this.selectedAvatar(), this.avatarX, this.avatarY, 18.0F);
      userFont.drawStringWithScroll(matrix, username, userX + 25.0F, pillY + 7.5F, nameW, p.textPrimary);

      // 2. Settings gear button
      float gearX = userX - 6.0F - 26.0F;
      boolean gearHov = mx >= gearX && mx <= gearX + 26.0F && my >= pillY && my <= pillY + pillH;
      rectangle.render(
         ShapeProperties.create(matrix, gearX, pillY, 26.0F, pillH)
            .round(8.0F)
            .thickness(0.8F)
            .outlineColor(this.state.settingsOpen ? UiPalette.withAlpha(p.accent, 0.90F) : 0x24FFFFFF)
            .color(this.state.settingsOpen ? UiPalette.withAlpha(p.accent, 0.36F) : (gearHov ? 0x24FFFFFF : 0x16FFFFFF))
            .build()
      );
      UiPalette.drawIcon(matrix, UiIcons.FIGMA_GEAR, gearX + 5.5F, pillY + 4.5F, 15.0F, 15.0F, this.state.settingsOpen ? 0xFFFFFFFF : p.textPrimary);
      this.hits.add(new Hit(gearX, pillY, 26.0F, pillH, HIT_SETTINGS_BTN, null));

      // 3. HUD layout mode toggle
      float hudX = gearX - 6.0F - 50.0F;
      Hit hudHit = new Hit(hudX, pillY, 50.0F, pillH, HIT_HUD, null);
      boolean hudHov = hudHit.contains(mx, my);
      p.drawControl(matrix, hudX, pillY, 50.0F, pillH, 8.0F, hudHov);
      String hudMode = dev.nevervisuals.implement.features.modules.hud.Watermark.isModernHud() ? "Modern" : "Never";
      Fonts.getSize(11, Fonts.Type.INTER_BOLD).drawCenteredInRow(matrix, hudMode, hudX, pillY, 50.0F, pillH, hudHov ? p.accent : p.textPrimary);
      this.hits.add(hudHit);

      // 3.5 Quick Config switcher pill
      float cfgW = 74.0F;
      float cfgX = hudX - 6.0F - cfgW;
      this.cfgBtnX = cfgX;
      this.cfgBtnY = pillY;
      this.cfgBtnW = cfgW;
      var cfgMgr = Main.getInstance().getConfigManager();
      String activeCfg = (cfgMgr != null && cfgMgr.getCurrentConfig() != null)
         ? cfgMgr.getCurrentConfig().getName().replace(".never", "")
         : "default";
      Hit cfgHit = new Hit(cfgX, pillY, cfgW, pillH, HIT_CFG_BTN, null);
      boolean cfgHov = cfgHit.contains(mx, my);
      p.drawControl(matrix, cfgX, pillY, cfgW, pillH, 8.0F, this.configMenuOpen || cfgHov);
      Fonts.getSize(11, Fonts.Type.INTER_BOLD).drawStringWithScroll(matrix, activeCfg, cfgX + 8.0F, pillY + 7.5F, cfgW - 24.0F, (this.configMenuOpen || cfgHov) ? p.accent : p.textPrimary);
      UiPalette.drawIcon(matrix, UiIcons.FIGMA_CHEV, cfgX + cfgW - 14.0F, pillY + 8.0F, 8.0F, 8.0F, this.configMenuOpen ? p.accent : p.textSecondary);
      this.hits.add(cfgHit);

      // 4. Center glowing command search bar (Ctrl+K / Ctrl+F)
      float searchLeft = grip + 16.0F;
      float searchW = Math.max(82.0F, cfgX - searchLeft - 8.0F);
      int searchBorder = this.state.searchFocused ? UiPalette.withAlpha(p.accent, 0.90F) : 0x26FFFFFF;
      rectangle.render(
         ShapeProperties.create(matrix, searchLeft, pillY, searchW, pillH)
            .round(12.0F)
            .thickness(0.8F)
            .outlineColor(searchBorder)
            .color(this.state.searchFocused ? 0x28000000 : 0x18FFFFFF)
            .build()
      );
      UiPalette.drawIcon(matrix, UiIcons.FIGMA_SEARCH, searchLeft + 9.0F, pillY + 6.0F, 12.0F, 12.0F, this.state.searchFocused ? p.accent : p.textSecondary);

      FontRenderer searchFont = Fonts.getSize(13, Fonts.Type.INTER_DEFAULT);
      boolean placeholder = this.state.searchText.isEmpty() && !this.state.searchFocused;
      String query = this.state.searchText;
      float textX = searchLeft + 25.0F;
      float reserveRight = this.state.searchText.isEmpty() ? (searchW > 135.0F ? 46.0F : 12.0F) : 24.0F;
      float available = Math.max(24.0F, searchW - 25.0F - reserveRight);
      if (placeholder) {
         query = searchFont.getStringWidth("Поиск модулей...") <= available ? "Поиск модулей..." : "Поиск";
      } else {
         while (!query.isEmpty() && searchFont.getStringWidth(query) > available) {
            query = query.substring(query.offsetByCodePoints(0, 1));
         }
      }
      searchFont.drawLeftInRow(matrix, query, textX, pillY, pillH, placeholder ? p.textMuted : p.textPrimary);
      if (this.state.searchFocused && (System.currentTimeMillis() / 500L) % 2L == 0L) {
         float cursorX = textX + searchFont.getStringWidth(query) + 1.0F;
         p.panel(matrix, cursorX, pillY + (pillH - 11.0F) * 0.5F, 1.0F, 11.0F, 0.5F, p.accent);
      }

      if (!this.state.searchText.isEmpty()) {
         float clrX = searchLeft + searchW - 18.0F;
         UiPalette.drawIcon(matrix, UiIcons.OUTLINE_CLOSE, clrX + 2.0F, pillY + 7.0F, 10.0F, 10.0F, p.textSecondary);
         this.hits.add(new Hit(clrX, pillY, 18.0F, pillH, HIT_SEARCH_CLEAR, null));
      } else if (searchW > 135.0F) {
         float kbdX = searchLeft + searchW - 40.0F;
         rectangle.render(ShapeProperties.create(matrix, kbdX, pillY + 4.5F, 34.0F, 15.0F).round(4.5F).color(0x1EFFFFFF).build());
         Fonts.getSize(9, Fonts.Type.INTER_BOLD).drawCenteredInRow(matrix, "Ctrl+K", kbdX, pillY + 4.5F, 34.0F, 15.0F, p.textMuted);
      }
      this.hits.add(new Hit(searchLeft, pillY, searchW, pillH, HIT_SEARCH, null));
   }

   private void renderConfigDropdown(Object matrix, UiPalette p, double mx, double my) {
      if (!this.configMenuOpen) {
         return;
      }
      var cfgMgr = Main.getInstance().getConfigManager();
      String activeName = (cfgMgr != null && cfgMgr.getCurrentConfig() != null)
         ? cfgMgr.getCurrentConfig().getName().replace(".never", "")
         : "default";
      java.io.File[] files = dev.nevervisuals.api.repository.config.ConfigManager.CONFIGS_FOLDER.listFiles((dir, name) -> name.endsWith(".never"));
      List<String> names = new ArrayList<>();
      if (files != null && files.length > 0) {
         java.util.Arrays.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
         for (int i = 0; i < Math.min(8, files.length); i++) {
            names.add(files[i].getName().replace(".never", ""));
         }
      } else {
         names.add("default");
      }

      float dropW = 128.0F;
      float rowH = 20.0F;
      float pad = 5.0F;
      float dropH = pad * 2.0F + names.size() * rowH + 22.0F;
      float dropX = Math.clamp(this.cfgBtnX + this.cfgBtnW - dropW, this.mainX + 6.0F, this.mainX + WIN_W - dropW - 6.0F);
      float dropY = this.cfgBtnY + 28.0F;

      rectangle.render(ShapeProperties.create(matrix, dropX - 2.0F, dropY - 1.0F, dropW + 4.0F, dropH + 4.0F).round(10.0F).color(0x66000000).build());
      rectangle.render(ShapeProperties.create(matrix, dropX, dropY, dropW, dropH).round(9.0F).thickness(0.85F).outlineColor(UiPalette.withAlpha(p.accent, 0.36F)).color(0xF2141017).build());

      FontRenderer rowFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      float ry = dropY + pad;
      for (String name : names) {
         boolean isActive = name.equalsIgnoreCase(activeName);
         Hit hit = new Hit(dropX + 4.0F, ry, dropW - 8.0F, rowH - 2.0F, HIT_CFG_ITEM, name);
         boolean hov = hit.contains(mx, my);
         if (isActive || hov) {
            rectangle.render(
               ShapeProperties.create(matrix, hit.x, hit.y, hit.w, hit.h)
                  .round(5.5F)
                  .color(isActive ? UiPalette.withAlpha(p.accent, 0.24F) : 0x1AFFFFFF)
                  .build()
            );
         }
         if (isActive) {
            rectangle.render(ShapeProperties.create(matrix, hit.x + 6.0F, hit.y + 6.5F, 5.0F, 5.0F).round(2.5F).color(p.accent).build());
         }
         rowFont.drawStringWithScroll(matrix, name, hit.x + (isActive ? 15.0F : 8.0F), hit.y + 4.5F, hit.w - (isActive ? 20.0F : 14.0F), isActive ? p.accent : p.textPrimary);
         this.hits.add(hit);
         ry += rowH;
      }

      // Divider + manage link
      rectangle.render(ShapeProperties.create(matrix, dropX + 8.0F, ry + 1.0F, dropW - 16.0F, 0.7F).color(0x22FFFFFF).build());
      Hit manageHit = new Hit(dropX + 4.0F, ry + 4.0F, dropW - 8.0F, 18.0F, HIT_CFG_MANAGE, null);
      boolean mHov = manageHit.contains(mx, my);
      if (mHov) {
         rectangle.render(ShapeProperties.create(matrix, manageHit.x, manageHit.y, manageHit.w, manageHit.h).round(5.5F).color(0x18FFFFFF).build());
      }
      rowFont.drawCenteredInRow(matrix, "Управление...", manageHit.x, manageHit.y, manageHit.w, manageHit.h, mHov ? p.accent : p.textSecondary);
      this.hits.add(manageHit);
   }

   private void renderPresetBar(Object matrix, UiPalette p, double mx, double my) {
      float py = this.mainY + HEADER_H + 5.0F;
      float x = this.mainX + 12.0F;
      FontRenderer lblFont = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);
      lblFont.drawLeftInRow(matrix, "Пресеты:", x, py, PRESET_BAR_H - 6.0F, p.textMuted);
      x += lblFont.getStringWidth("Пресеты:") + 8.0F;

      FontRenderer pillFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      for (String name : PRESETS) {
         float pw = pillFont.getStringWidth(name) + 18.0F;
         float ph = 18.0F;
         float y = py;
         boolean active = name.equals(this.activePreset);
         boolean hov = mx >= x && mx <= x + pw && my >= y && my <= y + ph;
         rectangle.render(
            ShapeProperties.create(matrix, x, y, pw, ph)
               .round(9.0F)
               .thickness(0.65F)
               .outlineColor(active ? UiPalette.withAlpha(p.accent, 0.78F) : (hov ? 0x38FFFFFF : 0x1AFFFFFF))
               .color(active ? UiPalette.withAlpha(p.accent, 0.22F) : (hov ? 0x1EFFFFFF : 0x10FFFFFF))
               .build()
         );
         pillFont.drawCenteredInRow(matrix, name, x, y, pw, ph, active ? p.accent : p.textSecondary);
         this.hits.add(new Hit(x, y, pw, ph, HIT_PRESET, name));
         x += pw + 6.0F;
      }

      int activeCount = 0;
      int totalCount = 0;
      if (Main.getInstance().getModuleProvider() != null) {
         for (Module m : Main.getInstance().getModuleProvider().getModules()) {
            if (m.isShowEnable() && !GuiSharedState.isClientSettingsModule(m)) {
               totalCount++;
               if (m.isEnabled()) {
                  activeCount++;
               }
            }
         }
      }
      String stat = "Включено: " + activeCount + " / " + totalCount;
      FontRenderer sf = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);
      sf.drawLeftInRow(matrix, stat, this.mainX + WIN_W - 12.0F - sf.getStringWidth(stat), py, PRESET_BAR_H - 6.0F, p.textMuted);
   }

   private void renderSettingsBody(Object matrix, UiPalette p, double mx, double my) {
      float tabBarH = 26.0F;
      float gap = 5.0F;
      float tabW = (this.bodyW - gap * (SETTINGS_TABS.length - 1)) / SETTINGS_TABS.length;
      FontRenderer tabFont = Fonts.getSize(12, Fonts.Type.INTER_BOLD);
      for (int i = 0; i < SETTINGS_TABS.length; i++) {
         String id = SETTINGS_TABS[i];
         float tx = this.bodyX + i * (tabW + gap);
         boolean active = id.equals(this.state.activeSettingsTab);
         p.drawControl(matrix, tx, this.bodyY, tabW, tabBarH, 8.0F, active);
         tabFont.drawCenteredInRow(matrix, SETTINGS_LABELS[i], tx, this.bodyY, tabW, tabBarH, active ? p.textPrimary : p.textSecondary);
         this.hits.add(new Hit(tx, this.bodyY, tabW, tabBarH, HIT_SETTINGS_TAB, id));
      }

      float pageY = this.bodyY + tabBarH + 8.0F;
      float pageH = this.bodyH - tabBarH - 8.0F;
      String scrollKey = "bento:settings:" + this.state.activeSettingsTab;
      float scroll = this.state.scrollValues.getOrDefault(scrollKey, 0.0F);
      var scissor = Main.getInstance().getScissorManager();
      scissor.push(GuiMatrixCompat.positionMatrix(matrix), this.bodyX - 2.0F, pageY, this.bodyW + 4.0F, pageH);
      float curY = pageY - scroll;
      float contentH = switch (this.state.activeSettingsTab) {
         case "themes" -> this.state.subPages.renderThemes(matrix, this.bodyX, curY, this.bodyW, p, (int) mx, (int) my);
         case "friends" -> this.state.subPages.renderFriends(matrix, this.bodyX, curY, this.bodyW, p);
         case "waypoints" -> this.state.subPages.renderWaypoints(matrix, this.bodyX, curY, this.bodyW, p, (int) mx, (int) my);
         case "configs" -> this.state.subPages.renderConfigs(matrix, this.bodyX, curY, this.bodyW, p);
         default -> this.renderBentoCards(matrix, p, this.state.collectGeneralSettingsModules(), this.bodyX, curY, this.bodyW, mx, my);
      };
      scissor.pop();
      this.bodyMaxScroll = Math.max(0.0F, contentH - pageH + 8.0F);
      this.state.clampScroll(scrollKey, this.bodyMaxScroll);
   }

   private void renderBentoBody(Object matrix, UiPalette p, GuiSharedState.NavTab activeTab, double mx, double my) {
      List<Module> modules = this.state.collectModules(activeTab);

      String scrollKey = this.state.searchText.isEmpty() ? "bento:" + activeTab.id() : "bento:search";
      float scroll = this.state.scrollValues.getOrDefault(scrollKey, 0.0F);

      var scissor = Main.getInstance().getScissorManager();
      scissor.push(GuiMatrixCompat.positionMatrix(matrix), this.bodyX - 1.0F, this.bodyY, this.bodyW + 2.0F, this.bodyH);
      float contentH = this.renderBentoCards(matrix, p, modules, this.bodyX, this.bodyY - scroll, this.bodyW, mx, my);
      scissor.pop();

      this.bodyMaxScroll = Math.max(0.0F, contentH - this.bodyH + 8.0F);
      this.state.clampScroll(scrollKey, this.bodyMaxScroll);
   }

   private float renderBentoCards(Object matrix, UiPalette p, List<Module> modules, float x, float startY, float w, double mx, double my) {
      if (modules.isEmpty()) {
         Fonts.getSize(12, Fonts.Type.INTER_DEFAULT).drawCenteredInRow(
            matrix,
            this.state.searchText.isEmpty() ? "В этой категории нет модулей" : "Не найдено: \"" + this.state.searchText + "\"",
            x, startY + 38.0F, w, 24.0F, p.textMuted
         );
         return 80.0F;
      }

      int cols = 2;
      float gap = 7.0F;
      float cardW = (w - gap * (cols - 1)) / cols;
      float headerH = 54.0F;
      float[] colY = new float[]{startY, startY};

      FontRenderer nameFont = Fonts.getSize(13, Fonts.Type.INTER_BOLD);
      FontRenderer descFont = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);
      FontRenderer metaFont = Fonts.getSize(10, Fonts.Type.INTER_BOLD);

      for (int i = 0; i < modules.size(); i++) {
         Module m = modules.get(i);
         int col = i % cols;
         float cx = x + col * (cardW + gap);
         float cy = colY[col];

         boolean hasSettings = this.state.hasSettings(m);
         boolean isExpanded = hasSettings && this.expanded.contains(m);
         float expandAnim = hasSettings
            ? this.state.anims.get("bento:exp:" + m.getIdentifier(), isExpanded ? 1.0F : 0.0F, 15.0F)
            : 0.0F;
         if (!isExpanded && expandAnim < 0.015F) {
            expandAnim = 0.0F;
         }
         List<Setting> settings = expandAnim > 0.01F ? m.settings() : List.of();
         float settingsH = expandAnim > 0.01F ? this.state.widgets.measureSettingsHeight(settings) : 0.0F;
         float footerH = 22.0F;
         float rawInsetH = settingsH > 0.0F ? settingsH + 14.0F + footerH : 0.0F;
         float insetH = rawInsetH * expandAnim;
         float cardH = headerH + (insetH > 0.5F ? insetH + 6.0F : 0.0F);

         boolean enabled = m.isEnabled();
         boolean hovered = mx >= cx && mx <= cx + cardW && my >= cy && my <= cy + headerH;

         int fill = enabled
            ? p.cardActiveBg
            : (hovered ? 0xA81D1A22 : p.cardBg);
         int border = isExpanded
            ? UiPalette.withAlpha(p.accent, 0.85F)
            : (enabled ? UiPalette.withAlpha(p.accent, 0.42F) : (hovered ? 0x36FFFFFF : p.cardBorder));

         rectangle.render(
            ShapeProperties.create(matrix, cx, cy, cardW, cardH)
               .round(10.0F)
               .thickness(isExpanded ? 1.0F : 0.75F)
               .softness(0.35F)
               .outlineColor(border)
               .color(fill)
               .build()
         );

         boolean showSwitch = m.isShowEnable();
         boolean listening = this.state.widgets.getListeningModuleBind() == m;
         String title = listening ? "Нажмите клавишу..." : m.getVisibleName();
         float textLeft = cx + 10.0F;
         for (Identifier moduleIcon : m.getMenuIcons()) {
            UiPalette.drawIcon(matrix, moduleIcon, textLeft, cy + 7.5F, 13.0F, 13.0F, 0xFFFFFFFF);
            textLeft += 16.0F;
         }
         float titleMaxW = cx + cardW - textLeft - (showSwitch ? 38.0F : 10.0F);
         nameFont.drawStringWithScroll(matrix, title, textLeft, cy + 8.5F, Math.max(30.0F, titleMaxW), enabled || listening ? p.accent : p.textPrimary);

         String desc = m.getDescription() != null ? m.getDescription() : "";
         if (!desc.isEmpty()) {
            descFont.drawStringWithScroll(matrix, desc, cx + 10.0F, cy + 23.5F, cardW - 20.0F, p.textMuted);
         }

         if (showSwitch) {
            float anim = this.state.anims.get("bento:sw:" + m.getIdentifier(), enabled ? 1.0F : 0.0F, 18.0F);
            p.drawSwitchAnimated(matrix, cx + cardW - 30.0F, cy + 9.0F, anim);
         }

         // Footer chips: favorite star, bind badge, inline settings toggle trigger
         boolean fav = this.state.favoriteModules.contains(m);
         UiPalette.drawIcon(matrix, UiIcons.MENU_STAR, cx + 10.0F, cy + headerH - 15.0F, 10.0F, 10.0F, fav ? p.accent : 0x55FFFFFF);
         this.hits.add(new Hit(cx + 6.0F, cy + headerH - 19.0F, 18.0F, 18.0F, HIT_FAVORITE, m));

         String bindName = m.getKey() > 0 ? StringUtil.getBindName(m.getKey()) : "";
         if (!bindName.isEmpty()) {
            float bw = metaFont.getStringWidth(bindName) + 8.0F;
            rectangle.render(ShapeProperties.create(matrix, cx + 26.0F, cy + headerH - 15.5F, bw, 11.5F).round(3.5F).color(0x20FFFFFF).build());
            metaFont.drawCenteredInRow(matrix, bindName, cx + 26.0F, cy + headerH - 15.5F, bw, 11.5F, p.textSecondary);
         }

         if (hasSettings) {
            String cfgTxt = isExpanded ? "Скрыть ▴" : "Настр. ▾";
            float cw = metaFont.getStringWidth(cfgTxt) + 10.0F;
            float bx = cx + cardW - cw - 8.0F;
            float by = cy + headerH - 17.0F;
            boolean bhov = mx >= bx && mx <= bx + cw && my >= by && my <= by + 13.0F;
            rectangle.render(
               ShapeProperties.create(matrix, bx, by, cw, 13.0F)
                  .round(4.5F)
                  .color(isExpanded ? UiPalette.withAlpha(p.accent, 0.28F) : (bhov ? 0x26FFFFFF : 0x14FFFFFF))
                  .build()
            );
            metaFont.drawCenteredInRow(matrix, cfgTxt, bx, by, cw, 13.0F, isExpanded ? p.accent : p.textSecondary);
            this.hits.add(new Hit(bx, by, cw, 13.0F, HIT_EXPAND, m));
         }

         this.hits.add(new Hit(cx, cy, cardW, headerH - 18.0F, HIT_MODULE, m));

         // Inline expandable settings directly underneath the module card header
         if (expandAnim > 0.02F && settingsH > 0.0F && insetH > 4.0F) {
            float sx = cx + 6.0F;
            float sy = cy + headerH;
            float sw = cardW - 12.0F;
            var sc = Main.getInstance().getScissorManager();
            sc.push(GuiMatrixCompat.positionMatrix(matrix), sx, sy, sw, insetH);
            rectangle.render(
               ShapeProperties.create(matrix, sx, sy, sw, insetH)
                  .round(8.0F)
                  .thickness(0.75F)
                  .outlineColor(0x24FFFFFF)
                  .color(0xA0090B10)
                  .build()
            );
            this.state.widgets.renderSettings(matrix, settings, sx + 7.0F, sy + 6.0F, sw - 14.0F, p, (int) mx, (int) my);
            if (expandAnim > 0.75F) {
               float fy = sy + settingsH + 10.0F;
               rectangle.render(ShapeProperties.create(matrix, sx + 7.0F, fy - 3.0F, sw - 14.0F, 0.6F).color(p.divider).build());
               float btnGap = 5.0F;
               float availW = sw - 14.0F - btnGap;
               float bindBtnW = availW * 0.56F;
               float rstBtnW = availW * 0.44F;
               String bindText = listening ? "Клавиша..." : (m.getKey() > 0 ? "Бинд: " + StringUtil.getBindName(m.getKey()) : "Бинд: NONE");
               if (m.isCanBind()) {
                  p.drawControl(matrix, sx + 7.0F, fy, bindBtnW, 16.0F, 4.5F, listening);
                  metaFont.drawCenteredInRow(matrix, bindText, sx + 7.0F, fy, bindBtnW, 16.0F, listening ? p.accent : p.textSecondary);
                  this.hits.add(new Hit(sx + 7.0F, fy, bindBtnW, 16.0F, HIT_BIND_MODULE, m));
               }
               float rx = m.isCanBind() ? sx + 7.0F + bindBtnW + btnGap : sx + sw - 7.0F - rstBtnW;
               boolean rhov = mx >= rx && mx <= rx + rstBtnW && my >= fy && my <= fy + 16.0F;
               rectangle.render(
                  ShapeProperties.create(matrix, rx, fy, rstBtnW, 16.0F)
                     .round(4.5F)
                     .thickness(0.6F)
                     .outlineColor(rhov ? 0xAAFF5A5A : 0x28FFFFFF)
                     .color(rhov ? 0x33FF5A5A : 0x16FFFFFF)
                     .build()
               );
               metaFont.drawCenteredInRow(matrix, "Сбросить", rx, fy, rstBtnW, 16.0F, rhov ? 0xFFFF8888 : p.textSecondary);
               this.hits.add(new Hit(rx, fy, rstBtnW, 16.0F, HIT_RESET_MODULE, m));
            }
            sc.pop();
         }

         colY[col] += cardH + gap;
      }

      return Math.max(colY[0], colY[1]) - startY;
   }

   private void renderDock(Object matrix, UiPalette p, List<GuiSharedState.NavTab> tabs, GuiSharedState.NavTab activeTab, float dt, double mx, double my) {
      FontRenderer lblFont = Fonts.getSize(12, Fonts.Type.INTER_BOLD);
      FontRenderer cntFont = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
      float padX = 10.0F;
      float itemGap = 4.0F;
      float[] widths = new float[tabs.size()];
      float totalW = padX * 2.0F - itemGap;
      for (int i = 0; i < tabs.size(); i++) {
         int cnt = this.state.countActiveModules(tabs.get(i));
         widths[i] = 28.0F + lblFont.getStringWidth(tabs.get(i).label()) + (cnt > 0 ? 18.0F : 6.0F);
         totalW += widths[i] + itemGap;
      }

      this.dockW = Math.min(WIN_W, totalW);
      this.dockX = this.mainX + (WIN_W - this.dockW) * 0.5F;

      rectangle.render(ShapeProperties.create(matrix, this.dockX - 1.0F, this.dockY + 1.0F, this.dockW + 2.0F, DOCK_H + 1.0F).round(20.0F).color(0x55000000).build());
      rectangle.render(
         ShapeProperties.create(matrix, this.dockX, this.dockY, this.dockW, DOCK_H)
            .round(20.0F)
            .thickness(0.9F)
            .outlineColor(0x28FFFFFF)
            .color(p.sidebarBg)
            .build()
      );

      float curX = this.dockX + padX;
      float scaleX = totalW > WIN_W ? (this.dockW - padX * 2.0F) / Math.max(1.0F, totalW - padX * 2.0F) : 1.0F;
      int activeIdx = tabs.indexOf(activeTab);
      boolean browsing = !this.state.settingsOpen && this.state.searchText.isEmpty();

      float targetX = curX;
      float targetW = widths[0] * scaleX;
      float scanX = curX;
      for (int i = 0; i < tabs.size(); i++) {
         float iw = widths[i] * scaleX;
         if (i == activeIdx) {
            targetX = scanX;
            targetW = iw;
         }
         scanX += iw + itemGap * scaleX;
      }
      this.dockIndicatorX = this.dockIndicatorX < 0.0F ? targetX : UiAnim.approach(this.dockIndicatorX, targetX, dt, 18.0F);
      this.dockIndicatorW = UiAnim.approach(this.dockIndicatorW, targetW, dt, 18.0F);

      if (browsing) {
         rectangle.render(
            ShapeProperties.create(matrix, this.dockIndicatorX, this.dockY + 6.0F, this.dockIndicatorW, DOCK_H - 12.0F)
               .round(14.0F)
               .thickness(0.75F)
               .outlineColor(UiPalette.withAlpha(p.accent, 0.72F))
               .color(UiPalette.withAlpha(p.accent, 0.22F))
               .build()
         );
      }

      for (int i = 0; i < tabs.size(); i++) {
         GuiSharedState.NavTab tab = tabs.get(i);
         float iw = widths[i] * scaleX;
         Hit hit = new Hit(curX, this.dockY + 3.0F, iw, DOCK_H - 6.0F, HIT_DOCK_TAB, tab);
         boolean selected = browsing && i == activeIdx;
         boolean hov = hit.contains(mx, my);
         if (hov && !selected) {
            rectangle.render(ShapeProperties.create(matrix, curX, this.dockY + 6.0F, iw, DOCK_H - 12.0F).round(14.0F).color(0x14FFFFFF).build());
         }
         int col = selected ? p.accent : (hov ? p.textPrimary : p.textSecondary);
         Identifier icon = tab.kind() == GuiSharedState.TabKind.FAVORITES ? UiIcons.MENU_STAR : UiIcons.forCategoryMenu(tab.category());
         UiPalette.drawIcon(matrix, icon, curX + 9.0F, this.dockY + 13.5F, 13.0F, 13.0F, col);
         lblFont.drawLeftInRow(matrix, tab.label(), curX + 25.0F, this.dockY, DOCK_H, col);
         int cnt = this.state.countActiveModules(tab);
         if (cnt > 0) {
            float bx = curX + iw - 18.0F;
            rectangle.render(
               ShapeProperties.create(matrix, bx, this.dockY + 13.0F, 13.0F, 14.0F)
                  .round(7.0F)
                  .color(selected ? UiPalette.withAlpha(p.accent, 0.35F) : 0x20FFFFFF)
                  .build()
            );
            cntFont.drawCenteredInRow(matrix, Integer.toString(cnt), bx, this.dockY + 13.0F, 13.0F, 14.0F, selected ? 0xFFFFFFFF : p.textSecondary);
         }
         this.hits.add(hit);
         curX += iw + itemGap * scaleX;
      }
   }

   private int selectedAvatar() {
      var choice = dev.nevervisuals.implement.features.modules.client.Theme.getInstance().avatar;
      return Math.clamp(choice.getList().indexOf(choice.getSelected()), 0, AVATARS.length - 1);
   }

   private void portrait(Object matrix, int index, float x, float y, float size) {
      GuiTextureRenderer.draw(matrix, AVATARS[index], x, y, size, size, 0, 0, 1, 1, 0xFFFFFFFF, size / 2.0F, FilterMode.LINEAR);
   }

   private float popupX() {
      return Math.min(this.avatarX - 46.0F, this.mainX + WIN_W - 116.0F);
   }

   private int hoveredAvatar(double x, double y) {
      for (int i = 0; i < AVATARS.length; i++) {
         double dx = x - this.popupX() - 21.0F - 34.0F * (i % 3);
         double dy = y - this.avatarY - 46.0F - 34.0F * (i / 3);
         if (dx * dx + dy * dy <= 256.0) {
            return i;
         }
      }
      return -1;
   }

   private void renderPortraits(Object matrix, UiPalette p, double mx, double my) {
      float step = this.lastFrameDt * 5.0F;
      this.reveal = Math.clamp(this.reveal + (this.choosing ? step : -step), 0.0F, 1.0F);
      if (this.reveal <= 0.0F) {
         return;
      }
      float a = UiAnim.outCubic(this.reveal);
      float x = this.popupX();
      float y = this.avatarY + 25.0F - 9.0F * (1.0F - a);
      int hover = this.hoveredAvatar(mx, my);
      int selected = this.selectedAvatar();
      MathUtil.setAlpha(a, () -> {
         rectangle.render(ShapeProperties.create(matrix, x - 2.0F, y, 114.0F, 148.0F).round(14.0F).color(0x57000000).build());
         p.panel(matrix, x, y, 110.0F, 144.0F, 12.0F, p.sidebarBg);
         for (int i = 0; i < AVATARS.length; i++) {
            float cx = x + 21.0F + 34.0F * (i % 3);
            float cy = y + 21.0F + 34.0F * (i / 3);
            float r = (hover == i ? 14.5F : 13.0F) * UiAnim.outCubic(Math.clamp(this.reveal * 1.5F - i * 0.04F, 0.0F, 1.0F));
            if (r < 1.0F) {
               continue;
            }
            if (selected == i || hover == i) {
               rectangle.render(
                  ShapeProperties.create(matrix, cx - r - 2.0F, cy - r - 2.0F, 2.0F * r + 4.0F, 2.0F * r + 4.0F)
                     .round(r + 2.0F)
                     .color(selected == i ? p.accent : p.textPrimary)
                     .build()
               );
            }
            this.portrait(matrix, i, cx - r, cy - r, 2.0F * r);
         }
      });
   }

   private void applyPreset(String name) {
      this.activePreset = name;
      Set<String> target = switch (name) {
         case "Эстетика" -> PRESET_AESTHETIC;
         case "FPS" -> PRESET_FPS;
         case "Стрим" -> PRESET_STREAM;
         default -> PRESET_PVP;
      };
      if (Main.getInstance().getModuleProvider() == null) {
         return;
      }
      for (Module m : Main.getInstance().getModuleProvider().getModules()) {
         if (!m.isShowEnable() || GuiSharedState.isClientSettingsModule(m)) {
            continue;
         }
         String cls = m.getClass().getSimpleName().toLowerCase();
         boolean shouldEnable = target.contains(cls);
         if (m.isEnabled() != shouldEnable) {
            m.setState(shouldEnable);
         }
      }
   }

   public void resetPosition() {
      this.offsetX = 0.0F;
      this.offsetY = 0.0F;
   }

   public void onOpen() {
   }

   public boolean mouseClicked(double rawX, double rawY, int button, MenuScreen host) {
      double[] p = this.toCanvas(rawX, rawY);
      double mx = p[0];
      double my = p[1];

      if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && mx >= this.avatarX && mx <= this.avatarX + 18.0F && my >= this.avatarY && my <= this.avatarY + 18.0F) {
         this.choosing = !this.choosing;
         return true;
      }
      if (this.choosing) {
         int index = this.hoveredAvatar(mx, my);
         if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && index >= 0) {
            dev.nevervisuals.implement.features.modules.client.Theme.getInstance().avatar.setSelected(Integer.toString(index));
         }
         this.choosing = false;
         return true;
      }
      if (this.configMenuOpen) {
         for (int i = this.hits.size() - 1; i >= 0; i--) {
            Hit h = this.hits.get(i);
            if (!h.contains(mx, my)) {
               continue;
            }
            if (h.kind == HIT_CFG_ITEM && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
               if (Main.getInstance().getConfigManager() != null) {
                  Main.getInstance().getConfigManager().load((String) h.payload);
               }
               dev.nevervisuals.api.system.sound.SoundManager.playSound(dev.nevervisuals.api.system.sound.SoundManager.TURN_ON);
               this.configMenuOpen = false;
               return true;
            }
            if (h.kind == HIT_CFG_MANAGE && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
               this.state.settingsOpen = true;
               this.state.activeSettingsTab = "configs";
               this.state.searchText = "";
               this.tabAnim = 0.0F;
               this.configMenuOpen = false;
               return true;
            }
            if (h.kind == HIT_CFG_BTN && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
               this.configMenuOpen = false;
               return true;
            }
         }
         this.configMenuOpen = false;
         return true;
      }

      float listTop = this.state.settingsOpen && this.state.searchText.isEmpty() ? this.bodyY + 34.0F : this.bodyY;
      boolean inBody = mx >= this.bodyX && mx <= this.bodyX + this.bodyW && my >= listTop && my <= this.bodyY + this.bodyH;
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (!inBody && (h.kind == HIT_MODULE || h.kind == HIT_EXPAND || h.kind == HIT_FAVORITE || h.kind == HIT_RESET_MODULE || h.kind == HIT_BIND_MODULE)) {
            continue;
         }
         if (!h.contains(mx, my)) {
            continue;
         }
         switch (h.kind) {
            case HIT_DOCK_TAB -> {
               GuiSharedState.NavTab tab = (GuiSharedState.NavTab) h.payload;
               if (!tab.id().equals(this.state.activeTabId) || this.state.settingsOpen) {
                  this.tabAnim = 0.0F;
               }
               this.state.activeTabId = tab.id();
               this.state.settingsOpen = false;
               this.state.searchText = "";
               this.state.searchFocused = false;
               this.state.subPages.clearFocus();
               this.state.widgets.clearTransientFocus();
               return true;
            }
            case HIT_SEARCH -> {
               this.state.searchFocused = true;
               this.state.subPages.clearFocus();
               this.state.widgets.clearTransientFocus();
               return true;
            }
            case HIT_SEARCH_CLEAR -> {
               this.state.searchText = "";
               this.state.searchFocused = true;
               return true;
            }
            case HIT_SETTINGS_BTN -> {
               this.state.settingsOpen = !this.state.settingsOpen;
               this.state.searchText = "";
               this.tabAnim = 0.0F;
               this.state.searchFocused = false;
               this.state.subPages.clearFocus();
               this.state.widgets.clearTransientFocus();
               return true;
            }
            case HIT_SETTINGS_TAB -> {
               this.state.activeSettingsTab = (String) h.payload;
               this.tabAnim = 0.0F;
               this.state.subPages.clearFocus();
               this.state.widgets.clearTransientFocus();
               return true;
            }
            case HIT_HUD -> {
               var layout = dev.nevervisuals.implement.features.modules.hud.Watermark.getInstance().layout;
               layout.setSelected(layout.isSelected("Modern") ? "Never" : "Modern");
               dev.nevervisuals.api.feature.draggable.AbstractDraggable.triggerSave();
               return true;
            }
            case HIT_CFG_BTN -> {
               this.configMenuOpen = !this.configMenuOpen;
               this.choosing = false;
               this.state.searchFocused = false;
               return true;
            }
            case HIT_PRESET -> {
               this.applyPreset((String) h.payload);
               return true;
            }
            case HIT_FAVORITE -> {
               Module m = (Module) h.payload;
               if (!this.state.favoriteModules.remove(m)) {
                  this.state.favoriteModules.add(m);
               }
               return true;
            }
            case HIT_EXPAND -> {
               Module m = (Module) h.payload;
               if (this.state.hasSettings(m) && !this.expanded.remove(m)) {
                  this.expanded.add(m);
               }
               this.state.widgets.clearTransientFocus();
               return true;
            }
            case HIT_BIND_MODULE -> {
               Module m = (Module) h.payload;
               if (m.isCanBind()) {
                  this.state.widgets.startModuleBind(m);
               }
               return true;
            }
            case HIT_RESET_MODULE -> {
               Module m = (Module) h.payload;
               if (m.settings() != null) {
                  for (Setting s : m.settings()) {
                     s.reset();
                  }
               }
               return true;
            }
            default -> {
            }
         }
      }
      this.state.searchFocused = false;

      // Route inline widget interactions (sliders, toggles, dropdowns, color pickers) BEFORE card toggle
      if (inBody && this.state.widgets.mouseClicked(mx, my, button)) {
         return true;
      }

      if (this.state.settingsOpen && this.state.searchText.isEmpty() && inBody && this.state.subPages.mouseClicked(mx, my)) {
         return true;
      }

      // Module cards (Left toggle, Right expand inline, Middle bind)
      if (inBody) {
         for (int i = this.hits.size() - 1; i >= 0; i--) {
            Hit h = this.hits.get(i);
            if (h.kind == HIT_MODULE && h.contains(mx, my)) {
               Module m = (Module) h.payload;
               if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
                  if (m.isCanBind()) {
                     this.state.widgets.startModuleBind(m);
                  }
               } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                  if (this.state.hasSettings(m) && !this.expanded.remove(m)) {
                     this.expanded.add(m);
                  }
                  this.state.widgets.clearTransientFocus();
               } else if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                  if (m.isShowEnable()) {
                     m.switchState();
                  } else if (this.state.hasSettings(m) && !this.expanded.remove(m)) {
                     this.expanded.add(m);
                  }
               }
               return true;
            }
         }
      }

      if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && mx >= this.mainX && mx <= this.mainX + WIN_W && my >= this.mainY && my <= this.mainY + HEADER_H) {
         this.dragging = true;
         this.grabX = rawX - this.offsetX;
         this.grabY = rawY - this.offsetY;
         return true;
      }
      return false;
   }

   public boolean mouseDragged(double rawX, double rawY, int button, MenuScreen host) {
      if (this.dragging && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
         this.offsetX = Math.clamp((float)(rawX - this.grabX), -this.limitX, this.limitX);
         this.offsetY = Math.clamp((float)(rawY - this.grabY), -this.limitY, this.limitY);
         return true;
      }
      double[] p = this.toCanvas(rawX, rawY);
      return this.state.widgets.mouseDragged(p[0], p[1]);
   }

   public boolean mouseReleased(int button) {
      if (this.dragging && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
         this.dragging = false;
         return true;
      }
      this.state.widgets.mouseReleased();
      return false;
   }

   public boolean mouseScrolled(double rawX, double rawY, double vertical, MenuScreen host) {
      double[] p = this.toCanvas(rawX, rawY);
      double mx = p[0];
      double my = p[1];
      if (mx >= this.bodyX && mx <= this.bodyX + this.bodyW && my >= this.bodyY && my <= this.bodyY + this.bodyH) {
         String scrollKey;
         if (!this.state.searchText.isEmpty()) {
            scrollKey = "bento:search";
         } else if (this.state.settingsOpen) {
            scrollKey = "bento:settings:" + this.state.activeSettingsTab;
         } else {
            List<GuiSharedState.NavTab> tabs = this.state.buildTabs(true);
            scrollKey = "bento:" + this.state.resolveActiveTab(tabs).id();
         }
         this.state.addScroll(scrollKey, (float) vertical * 26.0F, this.bodyMaxScroll);
         return true;
      }
      return false;
   }

   public boolean keyPressed(int keyCode, int modifiers) {
      if (this.state.widgets.keyPressed(keyCode, modifiers)) {
         return true;
      }
      if (this.state.subPages.keyPressed(keyCode)) {
         return true;
      }
      if ((keyCode == GLFW.GLFW_KEY_F || keyCode == GLFW.GLFW_KEY_K) && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) {
         this.state.searchFocused = true;
         return true;
      }
      if (this.state.searchFocused) {
         if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_ENTER) {
            this.state.searchFocused = false;
            return true;
         }
         if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !this.state.searchText.isEmpty()) {
            this.state.searchText = this.state.searchText.substring(0, this.state.searchText.length() - 1);
            return true;
         }
      }
      if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
         if (this.configMenuOpen) {
            this.configMenuOpen = false;
            return true;
         }
         if (!this.state.searchText.isEmpty()) {
            this.state.searchText = "";
            return true;
         }
         if (this.state.settingsOpen) {
            this.state.settingsOpen = false;
            return true;
         }
      }
      return false;
   }

   public boolean charTyped(char chr) {
      if (this.state.widgets.charTyped(chr)) {
         return true;
      }
      if (this.state.subPages.charTyped(chr)) {
         return true;
      }
      if (this.state.searchFocused && chr >= 32) {
         if (this.state.searchText.length() < 32) {
            this.state.searchText += chr;
         }
         return true;
      }
      return false;
   }

   public boolean isCapturingInput() {
      return this.state.searchFocused || this.state.subPages.isTyping() || this.state.widgets.isCapturingInput();
   }

   public void onClose() {
      this.dragging = false;
      this.state.searchFocused = false;
      this.state.subPages.clearFocus();
      this.state.widgets.clearTransientFocus();
      if (Main.getInstance().getConfigManager() != null) {
         Main.getInstance().getConfigManager().flushPendingSave();
      }
   }
}
