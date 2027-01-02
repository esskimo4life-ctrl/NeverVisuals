package dev.nevervisuals.implement.menu.styled;

import com.mojang.blaze3d.textures.FilterMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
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
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager;
import dev.nevervisuals.implement.features.modules.hud.ClickGuiEditor;
import dev.nevervisuals.implement.menu.MenuScreen;

/**
 * Modern sidebar ClickGUI — unified dark theme-tinted window with category rail,
 * live session timer, split header/search bar, inline expandable module cards,
 * segmented pills, and dedicated HolyWorld Lite Events & Mines tab.
 */
public final class BentoDockClickGui implements QuickImports {
   private static final Identifier[] AVATARS = java.util.stream.IntStream.range(0, 12)
      .mapToObj(i -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/ui/avatars/" + i + ".png"))
      .toArray(Identifier[]::new);

   private static final long SESSION_START_MS = System.currentTimeMillis();

   private static final float WIN_W = 636.0F;
   private static final float WIN_H = 408.0F;
   private static final float SIDEBAR_W = 148.0F;
   private static final float PAD = 10.0F;
   private static final float TOP_BAR_H = 34.0F;
   private static final float BRAND_H = 44.0F;
   private static final float PROFILE_H = 40.0F;

   private static final String[] SETTINGS_TABS = new String[]{"general", "friends", "waypoints"};
   private static final String[] SETTINGS_LABELS = new String[]{"Основные", "Друзья", "Метки"};

   private enum ViewMode {
      CATEGORY, HOLYWORLD, CONFIGS, THEMES, SETTINGS, SCRIPTS
   }

   private static final int HIT_MODULE = 1;
   private static final int HIT_EXPAND = 2;
   private static final int HIT_NAV_TAB = 3;
   private static final int HIT_SEARCH = 4;
   private static final int HIT_SEARCH_CLEAR = 5;
   private static final int HIT_VIEW_MODE = 6;
   private static final int HIT_SETTINGS_TAB = 7;
   private static final int HIT_FAVORITE = 8;
   private static final int HIT_RESET_MODULE = 9;
   private static final int HIT_BIND_MODULE = 12;

   private record Hit(float x, float y, float w, float h, int kind, Object payload) {
      boolean contains(double mx, double my) {
         return mx >= this.x && mx <= this.x + this.w && my >= this.y && my <= this.y + this.h;
      }
   }

   private final GuiSharedState state = new GuiSharedState();
   private final ClickGuiDecorRenderer decor = new ClickGuiDecorRenderer();
   private final HolyWorldTabRenderer holyWorldTab = new HolyWorldTabRenderer();
   private final Set<Module> expanded = new HashSet<>();
   private final List<Hit> hits = new ArrayList<>();

   private ViewMode viewMode = ViewMode.CATEGORY;
   private float avatarX;
   private float avatarY;
   private float reveal;
   private boolean choosing;

   private boolean dragging;
   private double grabX;
   private double grabY;
   private float offsetX;
   private float offsetY;
   private float limitX;
   private float limitY;

   private float mainX;
   private float mainY;
   private float pivotX;
   private float pivotY;
   private float totalScale = 1.0F;

   private float rightX;
   private float rightW;
   private float bodyX;
   private float bodyY;
   private float bodyW;
   private float bodyH;
   private float bodyMaxScroll;

   private boolean bodyScrolling;
   private double bodyDragStartY;
   private double bodyDragLastY;
   private boolean bodyDragMoved;

   private float tabAnim = 1.0F;
   private float lastFrameDt = 0.016F;
   private long lastFrameNanos;

   public void openHolyWorldTab() {
      this.viewMode = ViewMode.HOLYWORLD;
      this.state.settingsOpen = false;
      this.state.searchText = "";
      this.state.searchFocused = false;
      this.tabAnim = 0.0F;
      HolyWorldApiManager.getInstance().ensurePolling(true);
   }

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
      this.holyWorldTab.resetHits();

      UiPalette p = UiPalette.current();
      List<GuiSharedState.NavTab> tabs = this.orderTabs(this.state.buildTabs(true));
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

         // Unified drop shadow & main theme-tinted panel
         rectangle.render(
            ShapeProperties.create(matrix, this.mainX - 2.5F, this.mainY - 1.0F, WIN_W + 5.0F, WIN_H + 5.0F)
               .round(p.windowRound + 2.0F)
               .color(0x52000000)
               .build()
         );
         rectangle.render(
            ShapeProperties.create(matrix, this.mainX, this.mainY, WIN_W, WIN_H)
               .round(p.windowRound)
               .thickness(p.windowOutlineThickness)
               .outlineColor(p.windowOutline)
               .color(p.windowBgTop)
               .build()
         );

         // Left sidebar surface + subtle right separator
         rectangle.render(
            ShapeProperties.create(matrix, this.mainX + 1.0F, this.mainY + 1.0F, SIDEBAR_W - 1.0F, WIN_H - 2.0F)
               .round(p.windowRound - 1.0F, 0.0F, 0.0F, p.windowRound - 1.0F)
               .color(p.sidebarBg)
               .build()
         );
         rectangle.render(
            ShapeProperties.create(matrix, this.mainX + SIDEBAR_W, this.mainY + 10.0F, 0.75F, WIN_H - 20.0F)
               .color(p.divider)
               .build()
         );

         this.renderSidebar(matrix, p, tabs, activeTab, mx, my);
         this.renderTopBar(matrix, p, activeTab, mx, my);

         float slideOffset = (1.0F - UiAnim.outCubic(this.tabAnim)) * 8.0F;
         stack.pushMatrix();
         stack.translate(slideOffset, 0.0F);
         MathUtil.setAlpha(0.45F + 0.55F * UiAnim.outCubic(this.tabAnim), () -> {
            this.renderContent(matrix, p, activeTab, mx - slideOffset, my);
         });
         stack.popMatrix();

         if (editor != null && editor.isGarlandEnabled()) {
            this.decor.renderGarlandInteractive(stack, this.mainX, this.mainY, WIN_W, WIN_H, animDt, (float) mx, (float) my, p, editor.getGarlandMode(), editor.isGarlandPhysicsEnabled());
         }
         this.renderPortraits(matrix, p, mx, my);
      });

      stack.popMatrix();
   }

   private List<GuiSharedState.NavTab> orderTabs(List<GuiSharedState.NavTab> raw) {
      List<GuiSharedState.NavTab> ordered = new ArrayList<>();
      GuiSharedState.NavTab fav = null;
      for (GuiSharedState.NavTab t : raw) {
         if (t.kind() == GuiSharedState.TabKind.FAVORITES) {
            fav = t;
         } else {
            ordered.add(t);
         }
      }
      if (fav != null) {
         ordered.add(fav);
      }
      return ordered;
   }

   private void updateGeometry(MenuScreen host) {
      float sw = window.getGuiScaledWidth();
      float sh = window.getGuiScaledHeight();
      float baseScale = Math.min(1.0F, Math.min((sw - 18.0F) / WIN_W, (sh - 18.0F) / WIN_H));
      ClickGuiEditor editor = ClickGuiEditor.getInstance();
      this.totalScale = baseScale * (editor != null ? editor.getMenuScale() : 0.90F);

      this.limitX = Math.max(0.0F, (sw - WIN_W * this.totalScale) * 0.5F - 4.0F);
      this.limitY = Math.max(0.0F, (sh - WIN_H * this.totalScale) * 0.5F - 4.0F);
      this.offsetX = Math.clamp(this.offsetX, -this.limitX, this.limitX);
      this.offsetY = Math.clamp(this.offsetY, -this.limitY, this.limitY);

      this.mainX = (sw - WIN_W) * 0.5F;
      this.mainY = (sh - WIN_H) * 0.5F;
      this.pivotX = sw * 0.5F;
      this.pivotY = sh * 0.5F;

      host.x = (int) this.mainX;
      host.y = (int) this.mainY;
      host.width = (int) WIN_W;
      host.height = (int) WIN_H;

      this.rightX = this.mainX + SIDEBAR_W + PAD;
      this.rightW = WIN_W - SIDEBAR_W - PAD * 2.0F;
      this.bodyX = this.rightX;
      this.bodyY = this.mainY + PAD + TOP_BAR_H + 8.0F;
      this.bodyW = this.rightW;
      this.bodyH = WIN_H - (PAD + TOP_BAR_H + 8.0F) - PAD;
   }

   private double[] toCanvas(double rawX, double rawY) {
      return new double[]{
         this.pivotX + (rawX - this.offsetX - this.pivotX) / this.totalScale,
         this.pivotY + (rawY - this.offsetY - this.pivotY) / this.totalScale
      };
   }

   private void renderSidebar(Object matrix, UiPalette p, List<GuiSharedState.NavTab> tabs, GuiSharedState.NavTab activeTab, double mx, double my) {
      float sx = this.mainX;
      float sy = this.mainY;

      // Brand header with NeverVisuals logo
      float tileS = 22.0F;
      float tileX = sx + 11.0F;
      float tileY = sy + (BRAND_H - tileS) * 0.5F;
      rectangle.render(
         ShapeProperties.create(matrix, tileX, tileY, tileS, tileS)
            .round(6.5F)
            .thickness(0.7F)
            .outlineColor(UiPalette.withAlpha(p.accent, 0.38F))
            .color(UiPalette.lerp(0xFF14151B, p.accent, 0.14F))
            .build()
      );
      UiPalette.drawIcon(matrix, UiIcons.NEVER_LOGO, tileX + 3.5F, tileY + 3.5F, 15.0F, 15.0F, p.accent);

      FontRenderer brandFont = Fonts.getSize(12, Fonts.Type.INTER_BOLD);
      String brandName = UiIcons.BRAND; // "Never Visuals"
      int sp = brandName.indexOf(' ');
      if (sp > 0) {
         String first = brandName.substring(0, sp + 1);
         String rest = brandName.substring(sp + 1);
         brandFont.drawLeftInRow(matrix, first, tileX + tileS + 7.0F, sy + 7.0F, 14.0F, p.textPrimary);
         brandFont.drawLeftInRow(matrix, rest, tileX + tileS + 7.0F + brandFont.getStringWidth(first), sy + 7.0F, 14.0F, p.accent);
      } else {
         brandFont.drawLeftInRow(matrix, brandName, tileX + tileS + 7.0F, sy + 7.0F, 14.0F, p.textPrimary);
      }

      FontRenderer verFont = Fonts.getSize(9, Fonts.Type.INTER_DEFAULT);
      verFont.drawLeftInRow(matrix, "v1.1.48", tileX + tileS + 7.0F, sy + 22.0F, 12.0F, p.textMuted);

      rectangle.render(ShapeProperties.create(matrix, sx + 10.0F, sy + BRAND_H, SIDEBAR_W - 20.0F, 0.65F).color(p.divider).build());

      // Navigation list (compact row height so all categories + utility tabs never touch profile card!)
      float navX = sx + 8.0F;
      float navW = SIDEBAR_W - 16.0F;
      float navY = sy + BRAND_H + 5.0F;
      float rowH = 18.0F;
      float rowGap = 1.5F;
      boolean browsingCat = this.viewMode == ViewMode.CATEGORY && this.state.searchText.isEmpty();

      for (GuiSharedState.NavTab tab : tabs) {
         boolean active = browsingCat && tab.id().equals(activeTab.id());
         Identifier icon = tab.kind() == GuiSharedState.TabKind.FAVORITES ? UiIcons.MENU_STAR : UiIcons.forCategoryMenu(tab.category());
         int cnt = this.state.countActiveModules(tab);
         this.drawNavRow(matrix, p, navX, navY, navW, rowH, tab.label(), icon, active, cnt > 0 ? String.valueOf(cnt) : null, mx, my);
         this.hits.add(new Hit(navX, navY, navW, rowH, HIT_NAV_TAB, tab));
         navY += rowH + rowGap;
      }

      // Utility section divider
      navY += 3.0F;
      rectangle.render(ShapeProperties.create(matrix, sx + 12.0F, navY, SIDEBAR_W - 24.0F, 0.65F).color(p.divider).build());
      navY += 5.0F;

      this.drawNavRow(matrix, p, navX, navY, navW, rowH, "AI Чат / Редактор", UiIcons.ICON_MISC, false, null, mx, my);
      this.hits.add(new Hit(navX, navY, navW, rowH, HIT_VIEW_MODE, ViewMode.SCRIPTS));
      navY += rowH + rowGap;

      this.drawNavRow(matrix, p, navX, navY, navW, rowH, "HolyWorld", UiIcons.SERVER_HOLYWORLD, this.viewMode == ViewMode.HOLYWORLD && this.state.searchText.isEmpty(), null, mx, my);
      this.hits.add(new Hit(navX, navY, navW, rowH, HIT_VIEW_MODE, ViewMode.HOLYWORLD));
      navY += rowH + rowGap;

      this.drawNavRow(matrix, p, navX, navY, navW, rowH, "Конфиги", UiIcons.OUTLINE_LAYERS, this.viewMode == ViewMode.CONFIGS && this.state.searchText.isEmpty(), null, mx, my);
      this.hits.add(new Hit(navX, navY, navW, rowH, HIT_VIEW_MODE, ViewMode.CONFIGS));
      navY += rowH + rowGap;

      this.drawNavRow(matrix, p, navX, navY, navW, rowH, "Темы", UiIcons.NAV_PAINT, this.viewMode == ViewMode.THEMES && this.state.searchText.isEmpty(), null, mx, my);
      this.hits.add(new Hit(navX, navY, navW, rowH, HIT_VIEW_MODE, ViewMode.THEMES));
      navY += rowH + rowGap;

      this.drawNavRow(matrix, p, navX, navY, navW, rowH, "Настройки", UiIcons.FIGMA_GEAR, this.viewMode == ViewMode.SETTINGS && this.state.searchText.isEmpty(), null, mx, my);
      this.hits.add(new Hit(navX, navY, navW, rowH, HIT_VIEW_MODE, ViewMode.SETTINGS));

      // Bottom user profile + live session timer (inset dark card)
      float profX = sx + 8.0F;
      float profW = SIDEBAR_W - 16.0F;
      float profY = sy + WIN_H - PROFILE_H - 6.0F;
      rectangle.render(
         ShapeProperties.create(matrix, profX, profY, profW, PROFILE_H)
            .round(8.0F)
            .thickness(0.7F)
            .outlineColor(0xFF1F2028)
            .color(0xFF13141A)
            .build()
      );

      float avSize = 22.0F;
      this.avatarX = profX + 8.0F;
      this.avatarY = profY + (PROFILE_H - avSize) * 0.5F;
      rectangle.render(
         ShapeProperties.create(matrix, this.avatarX - 1.0F, this.avatarY - 1.0F, avSize + 2.0F, avSize + 2.0F)
            .round((avSize + 2.0F) * 0.5F)
            .color(UiPalette.withAlpha(p.accent, 0.65F))
            .build()
      );
      this.portrait(matrix, this.selectedAvatar(), this.avatarX, this.avatarY, avSize);

      String username = mc.getUser() != null && mc.getUser().getName() != null ? mc.getUser().getName() : "Player";
      FontRenderer userFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      FontRenderer timeFont = Fonts.getSize(9, Fonts.Type.INTER_BOLD);
      float textX = this.avatarX + avSize + 7.0F;
      float maxUserW = profX + profW - textX - 6.0F;
      userFont.drawStringWithScroll(matrix, username, textX, profY + 10.0F, Math.max(24.0F, maxUserW), p.textPrimary);
      timeFont.drawString(matrix, formatSessionTime(), textX, profY + 22.5F, p.accent);
   }

   private void drawNavRow(Object matrix, UiPalette p, float x, float y, float w, float h, String label, Identifier icon, boolean active, String badge, double mx, double my) {
      boolean hov = mx >= x && mx <= x + w && my >= y && my <= y + h;
      if (active) {
         rectangle.render(
            ShapeProperties.create(matrix, x, y, w, h)
               .round(7.0F)
               .thickness(0.7F)
               .outlineColor(0xFF2A2C37)
               .color(0xFF181921)
               .build()
         );
         // Subtle glowing accent halo behind active icon
         float haloS = 15.0F;
         rectangle.render(
            ShapeProperties.create(matrix, x + 6.0F, y + (h - haloS) * 0.5F, haloS, haloS)
               .round(haloS * 0.5F)
               .color(UiPalette.withAlpha(p.accent, 0.22F))
               .build()
         );
      } else if (hov) {
         rectangle.render(
            ShapeProperties.create(matrix, x, y, w, h)
               .round(7.0F)
               .color(0xFF13141A)
               .build()
         );
      }
      boolean untinted = icon == UiIcons.SERVER_HOLYWORLD;
      int iconCol = untinted ? 0xFFFFFFFF : (active ? p.accent : (hov ? p.textSecondary : 0xFF5D606D));
      UiPalette.drawIcon(matrix, icon, x + 8.0F, y + (h - 11.0F) * 0.5F, 11.0F, 11.0F, iconCol);
      FontRenderer f = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      f.drawLeftInRow(matrix, label, x + 25.0F, y, h, active ? p.textPrimary : (hov ? p.textPrimary : 0xFF757885));
      if (badge != null) {
         FontRenderer bf = Fonts.getSize(9, Fonts.Type.INTER_BOLD);
         float bw = Math.max(13.0F, bf.getStringWidth(badge) + 6.0F);
         float bx = x + w - bw - 5.0F;
         rectangle.render(
            ShapeProperties.create(matrix, bx, y + (h - 12.0F) * 0.5F, bw, 12.0F)
               .round(4.0F)
               .color(active ? UiPalette.withAlpha(p.accent, 0.22F) : 0xFF1C1E26)
               .build()
         );
         bf.drawCenteredInRow(matrix, badge, bx, y + (h - 12.0F) * 0.5F, bw, 12.0F, active ? p.accent : p.textMuted);
      }
   }

   private void renderTopBar(Object matrix, UiPalette p, GuiSharedState.NavTab activeTab, double mx, double my) {
      float ty = this.mainY + PAD;
      float gap = 8.0F;
      float searchW = 148.0F;
      float titleW = this.rightW - searchW - gap;

      // Left title card (draggable handle)
      rectangle.render(
         ShapeProperties.create(matrix, this.rightX, ty, titleW, TOP_BAR_H)
            .round(8.0F)
            .thickness(0.7F)
            .outlineColor(0xFF1F2028)
            .color(0xFF13141A)
            .build()
      );

      String title;
      String subtitle;
      Identifier icon;
      if (!this.state.searchText.isEmpty()) {
         title = "Поиск";
         subtitle = this.state.searchText;
         icon = UiIcons.FIGMA_SEARCH;
      } else {
         switch (this.viewMode) {
            case HOLYWORLD -> {
               title = "HolyWorld Lite";
               subtitle = "Активные ивенты, шахты и голосования";
               icon = UiIcons.SERVER_HOLYWORLD;
            }
            case CONFIGS -> {
               title = "Конфиги";
               subtitle = "Сохранение и загрузка профилей";
               icon = UiIcons.OUTLINE_LAYERS;
            }
            case THEMES -> {
               title = "Темы";
               subtitle = "Акцент меню и HUD";
               icon = UiIcons.NAV_PAINT;
            }
            case SETTINGS -> {
               title = "Настройки";
               subtitle = "Основные параметры клиента";
               icon = UiIcons.FIGMA_GEAR;
            }
            default -> {
               title = activeTab.label();
               subtitle = categorySubtitle(activeTab);
               icon = activeTab.kind() == GuiSharedState.TabKind.FAVORITES ? UiIcons.MENU_STAR : UiIcons.forCategoryMenu(activeTab.category());
            }
         }
      }

      boolean untinted = icon == UiIcons.SERVER_HOLYWORLD;
      float haloSize = 18.0F;
      if (!untinted) {
         rectangle.render(
            ShapeProperties.create(matrix, this.rightX + 8.0F, ty + (TOP_BAR_H - haloSize) * 0.5F, haloSize, haloSize)
               .round(haloSize * 0.5F)
               .color(UiPalette.withAlpha(p.accent, 0.20F))
               .build()
         );
      }
      UiPalette.drawIcon(matrix, icon, this.rightX + 11.0F, ty + (TOP_BAR_H - 12.0F) * 0.5F, 12.0F, 12.0F, untinted ? 0xFFFFFFFF : p.accent);
      FontRenderer titleFont = Fonts.getSize(12, Fonts.Type.INTER_BOLD);
      FontRenderer subFont = Fonts.getSize(10, Fonts.Type.INTER_DEFAULT);
      float tx = this.rightX + 31.0F;
      titleFont.drawLeftInRow(matrix, title, tx, ty, TOP_BAR_H, p.textPrimary);

      float subX = tx + titleFont.getStringWidth(title) + 8.0F;
      float subMaxW = this.rightX + titleW - subX - 10.0F;
      if (subMaxW > 36.0F && !subtitle.isEmpty()) {
         subFont.drawStringWithScroll(matrix, subtitle, subX, ty + (TOP_BAR_H - 9.0F) * 0.5F + 0.5F, subMaxW, p.textMuted);
      }

      // Right search card
      float searchX = this.rightX + titleW + gap;
      rectangle.render(
         ShapeProperties.create(matrix, searchX, ty, searchW, TOP_BAR_H)
            .round(8.0F)
            .thickness(0.75F)
            .outlineColor(this.state.searchFocused ? p.accent : 0xFF1F2028)
            .color(0xFF13141A)
            .build()
      );
      UiPalette.drawIcon(matrix, UiIcons.FIGMA_SEARCH, searchX + 10.0F, ty + (TOP_BAR_H - 11.0F) * 0.5F, 11.0F, 11.0F, this.state.searchFocused ? p.accent : p.textMuted);
      FontRenderer sf = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);
      boolean placeholder = this.state.searchText.isEmpty() && !this.state.searchFocused;
      String disp = placeholder ? "Поиск..." : this.state.searchText;
      float textLeft = searchX + 26.0F;
      float reserve = this.state.searchText.isEmpty() ? 42.0F : 20.0F;
      float avail = Math.max(20.0F, searchW - 26.0F - reserve);
      if (!placeholder) {
         while (!disp.isEmpty() && sf.getStringWidth(disp) > avail) {
            disp = disp.substring(disp.offsetByCodePoints(0, 1));
         }
      }
      sf.drawLeftInRow(matrix, disp, textLeft, ty, TOP_BAR_H, placeholder ? p.textMuted : p.textPrimary);
      if (this.state.searchFocused && (System.currentTimeMillis() / 500L) % 2L == 0L) {
         float cx = textLeft + sf.getStringWidth(disp) + 1.0F;
         rectangle.render(ShapeProperties.create(matrix, cx, ty + (TOP_BAR_H - 11.0F) * 0.5F, 1.0F, 11.0F).color(p.accent).build());
      }
      // Register HIT_SEARCH BEFORE HIT_SEARCH_CLEAR so clear (×) wins reverse-order hit check!
      this.hits.add(new Hit(searchX, ty, searchW, TOP_BAR_H, HIT_SEARCH, null));
      if (!this.state.searchText.isEmpty()) {
         float clrX = searchX + searchW - 18.0F;
         UiPalette.drawIcon(matrix, UiIcons.OUTLINE_CLOSE, clrX + 2.0F, ty + (TOP_BAR_H - 9.0F) * 0.5F, 9.0F, 9.0F, p.textSecondary);
         this.hits.add(new Hit(clrX, ty, 18.0F, TOP_BAR_H, HIT_SEARCH_CLEAR, null));
      } else {
         float kbdX = searchX + searchW - 39.0F;
         rectangle.render(
            ShapeProperties.create(matrix, kbdX, ty + (TOP_BAR_H - 14.0F) * 0.5F, 32.0F, 14.0F)
               .round(4.0F)
               .thickness(0.6F)
               .outlineColor(0xFF282A35)
               .color(0xFF1C1D25)
               .build()
         );
         Fonts.getSize(8, Fonts.Type.INTER_BOLD).drawCenteredInRow(matrix, "CTRL+F", kbdX, ty + (TOP_BAR_H - 14.0F) * 0.5F, 32.0F, 14.0F, p.textMuted);
      }
   }

   private void renderContent(Object matrix, UiPalette p, GuiSharedState.NavTab activeTab, double mx, double my) {
      if (this.viewMode == ViewMode.SETTINGS && this.state.searchText.isEmpty()) {
         float tabBarH = 24.0F;
         float gap = 5.0F;
         float tabW = (this.bodyW - gap * (SETTINGS_TABS.length - 1)) / SETTINGS_TABS.length;
         FontRenderer tf = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
         for (int i = 0; i < SETTINGS_TABS.length; i++) {
            String id = SETTINGS_TABS[i];
            float tx = this.bodyX + i * (tabW + gap);
            boolean active = id.equals(this.state.activeSettingsTab) || (i == 0 && ("configs".equals(this.state.activeSettingsTab) || "themes".equals(this.state.activeSettingsTab)));
            p.drawControl(matrix, tx, this.bodyY, tabW, tabBarH, 7.0F, active);
            tf.drawCenteredInRow(matrix, SETTINGS_LABELS[i], tx, this.bodyY, tabW, tabBarH, active ? p.accent : p.textSecondary);
            this.hits.add(new Hit(tx, this.bodyY, tabW, tabBarH, HIT_SETTINGS_TAB, id));
         }
         float pageY = this.bodyY + tabBarH + 8.0F;
         float pageH = this.bodyH - tabBarH - 8.0F;
         String scrollKey = "gui:settings:" + this.state.activeSettingsTab;
         float scroll = this.state.scrollValues.getOrDefault(scrollKey, 0.0F);
         var scissor = Main.getInstance().getScissorManager();
         scissor.push(GuiMatrixCompat.positionMatrix(matrix), this.bodyX - 1.0F, pageY, this.bodyW + 2.0F, pageH);
         float curY = pageY - scroll;
         float contentH = switch (this.state.activeSettingsTab) {
            case "friends" -> this.state.subPages.renderFriends(matrix, this.bodyX, curY, this.bodyW, p);
            case "waypoints" -> this.state.subPages.renderWaypoints(matrix, this.bodyX, curY, this.bodyW, p, (int) mx, (int) my);
            default -> this.renderModuleCards(matrix, p, this.state.collectGeneralSettingsModules(), this.bodyX, curY, this.bodyW, mx, my);
         };
         scissor.pop();
         this.bodyMaxScroll = Math.max(0.0F, contentH - pageH + 8.0F);
         this.state.clampScroll(scrollKey, this.bodyMaxScroll);
         this.drawScrollbar(matrix, p, pageY, pageH, scroll, this.bodyMaxScroll);
         return;
      }

      String scrollKey = this.getCurrentScrollKey(activeTab);
      float scroll = this.state.scrollValues.getOrDefault(scrollKey, 0.0F);
      var scissor = Main.getInstance().getScissorManager();
      scissor.push(GuiMatrixCompat.positionMatrix(matrix), this.bodyX - 1.0F, this.bodyY, this.bodyW + 2.0F, this.bodyH);
      float contentH;
      if (!this.state.searchText.isEmpty()) {
         contentH = this.renderModuleCards(matrix, p, this.state.collectModules(activeTab), this.bodyX, this.bodyY - scroll, this.bodyW, mx, my);
      } else {
         contentH = switch (this.viewMode) {
            case HOLYWORLD -> this.holyWorldTab.render(matrix, this.bodyX, this.bodyY - scroll, this.bodyW, p, mx, my);
            case CONFIGS -> this.state.subPages.renderConfigs(matrix, this.bodyX, this.bodyY - scroll, this.bodyW, p);
            case THEMES -> this.state.subPages.renderThemes(matrix, this.bodyX, this.bodyY - scroll, this.bodyW, p, (int) mx, (int) my);
            default -> this.renderModuleCards(matrix, p, this.state.collectModules(activeTab), this.bodyX, this.bodyY - scroll, this.bodyW, mx, my);
         };
      }
      scissor.pop();
      this.bodyMaxScroll = Math.max(0.0F, contentH - this.bodyH + 8.0F);
      this.state.clampScroll(scrollKey, this.bodyMaxScroll);
      this.drawScrollbar(matrix, p, this.bodyY, this.bodyH, scroll, this.bodyMaxScroll);
   }

   private void drawScrollbar(Object matrix, UiPalette p, float viewY, float viewH, float scroll, float maxScroll) {
      if (maxScroll <= 1.0F || viewH <= 16.0F) {
         return;
      }
      float trackX = this.bodyX + this.bodyW + 2.5F;
      float trackW = 2.5F;
      float visibleRatio = Math.clamp(viewH / (viewH + maxScroll), 0.12F, 1.0F);
      float thumbH = Math.max(18.0F, viewH * visibleRatio);
      float scrollFrac = Math.clamp(scroll / maxScroll, 0.0F, 1.0F);
      float thumbY = viewY + (viewH - thumbH) * scrollFrac;
      rectangle.render(ShapeProperties.create(matrix, trackX, viewY, trackW, viewH).round(1.25F).color(0x22FFFFFF).build());
      rectangle.render(ShapeProperties.create(matrix, trackX, thumbY, trackW, thumbH).round(1.25F).color(UiPalette.withAlpha(p.accent, 0.72F)).build());
   }

   private float renderModuleCards(Object matrix, UiPalette p, List<Module> modules, float x, float startY, float w, double mx, double my) {
      if (modules.isEmpty()) {
         Fonts.getSize(12, Fonts.Type.INTER_DEFAULT).drawCenteredInRow(
            matrix,
            this.state.searchText.isEmpty() ? "В этой категории нет модулей" : "Не найдено: \"" + this.state.searchText + "\"",
            x, startY + 40.0F, w, 24.0F, p.textMuted
         );
         return 80.0F;
      }

      int cols = 2;
      float gap = 6.0F;
      float cardW = (w - gap) / cols;
      float headerH = 38.0F;
      float[] colY = new float[]{startY, startY};

      FontRenderer nameFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      FontRenderer descFont = Fonts.getSize(8, Fonts.Type.INTER_DEFAULT);
      FontRenderer metaFont = Fonts.getSize(9, Fonts.Type.INTER_BOLD);

      for (int i = 0; i < modules.size(); i++) {
         Module m = modules.get(i);
         // Deterministic column assignment so expanding a card never makes cards below jump left/right!
         int col = i % cols;
         float cx = x + col * (cardW + gap);
         float cy = colY[col];

         boolean hasSettings = this.state.hasSettings(m);
         boolean isExpanded = hasSettings && this.expanded.contains(m);
         float expandAnim = hasSettings
            ? this.state.anims.get("gui:exp:" + m.getIdentifier(), isExpanded ? 1.0F : 0.0F, 16.0F)
            : 0.0F;
         if (!isExpanded && expandAnim < 0.015F) {
            expandAnim = 0.0F;
         }

         float innerW = cardW - 18.0F;
         List<Setting> settings = expandAnim > 0.01F ? m.settings() : List.of();
         float settingsH = expandAnim > 0.01F ? this.state.widgets.measureSettingsHeight(settings, innerW) : 0.0F;
         float footerH = 22.0F;
         float rawInsetH = expandAnim > 0.01F ? settingsH + 8.0F + footerH : 0.0F;
         float insetH = rawInsetH * expandAnim;
         float cardH = headerH + (insetH > 0.5F ? insetH + 4.0F : 0.0F);

         // Cull off-screen cards so invisible HitAreas never intercept clicks!
         if (cy + cardH < this.bodyY - 4.0F || cy > this.bodyY + this.bodyH + 4.0F) {
            colY[col] += cardH + gap;
            continue;
         }

         boolean enabled = m.isEnabled();
         boolean hovered = mx >= cx && mx <= cx + cardW && my >= cy && my <= cy + headerH;

         // Use unified theme-tinted UiPalette colors instead of hardcoded un-tinted grays
         int fill = isExpanded
            ? UiPalette.lerp(p.cardBg, 0xFF000000, 0.14F)
            : (enabled ? UiPalette.lerp(p.cardBg, p.accent, 0.07F) : (hovered ? UiPalette.lerp(p.cardBg, 0xFFFFFFFF, 0.04F) : p.cardBg));
         int border = isExpanded
            ? UiPalette.withAlpha(p.accent, 0.35F)
            : (enabled ? UiPalette.withAlpha(p.accent, 0.28F) : (hovered ? p.ctrlBorder : p.cardBorder));

         rectangle.render(
            ShapeProperties.create(matrix, cx, cy, cardW, cardH)
               .round(p.cardRound)
               .thickness(0.75F)
               .softness(0.3F)
               .outlineColor(border)
               .color(fill)
               .build()
         );

         // Compact left icon badge (subtle circular accent glow when enabled, muted when off)
         float iconX = cx + 9.0F;
         List<Identifier> icons = m.getMenuIcons();
         if (icons != null && !icons.isEmpty()) {
            for (Identifier moduleIcon : icons) {
               UiPalette.drawIcon(matrix, moduleIcon, iconX, cy + (headerH - 12.0F) * 0.5F, 12.0F, 12.0F, 0xFFFFFFFF);
               iconX += 15.0F;
            }
         } else {
            if (enabled) {
               float haloS = 16.0F;
               rectangle.render(
                  ShapeProperties.create(matrix, iconX - 2.5F, cy + (headerH - haloS) * 0.5F, haloS, haloS)
                     .round(haloS * 0.5F)
                     .color(UiPalette.withAlpha(p.accent, 0.18F))
                     .build()
               );
            }
            UiPalette.drawIcon(matrix, UiIcons.OUTLINE_LAYERS, iconX, cy + (headerH - 11.0F) * 0.5F, 11.0F, 11.0F, enabled ? p.accent : 0xFF4F525E);
            iconX += 15.0F;
         }

         boolean showSwitch = m.isShowEnable();
         boolean listening = this.state.widgets.getListeningModuleBind() == m;
         String title = listening ? "Нажмите клавишу..." : m.getVisibleName();
         float rightReserve = showSwitch ? 34.0F : 10.0F;
         if (hasSettings) {
            rightReserve += 14.0F;
         }
         float titleMaxW = cx + cardW - iconX - rightReserve;
         String desc = m.getDescription();
         if (desc != null && !desc.isBlank()) {
            nameFont.drawStringWithScroll(
               matrix,
               title,
               iconX,
               cy + 9.0F,
               Math.max(24.0F, titleMaxW),
               listening ? p.accent : (enabled ? p.textPrimary : p.textSecondary)
            );
            String shortDesc = desc.length() > 42 ? desc.substring(0, 41) + "…" : desc;
            descFont.drawStringWithScroll(
               matrix,
               shortDesc,
               iconX,
               cy + 22.5F,
               Math.max(24.0F, titleMaxW),
               p.textMuted
            );
         } else {
            nameFont.drawStringWithScroll(
               matrix,
               title,
               iconX,
               cy + (headerH - 10.0F) * 0.5F + 0.5F,
               Math.max(24.0F, titleMaxW),
               listening ? p.accent : (enabled ? p.textPrimary : p.textSecondary)
            );
         }

         // Subtle expand chevron for modules with settings
         if (hasSettings) {
            float exX = cx + cardW - (showSwitch ? 48.0F : 20.0F);
            float exY = cy + (headerH - 16.0F) * 0.5F;
            boolean eHov = mx >= exX && mx <= exX + 14.0F && my >= exY && my <= exY + 16.0F;
            UiPalette.drawIcon(matrix, UiIcons.FIGMA_CHEV, exX + 3.0F, exY + 4.0F, 8.0F, 8.0F, isExpanded || eHov ? p.accent : 0xFF4F525E);
            this.hits.add(new Hit(exX, exY, 14.0F, 16.0F, HIT_EXPAND, m));
         }

         if (showSwitch) {
            float anim = this.state.anims.get("gui:sw:" + m.getIdentifier(), enabled ? 1.0F : 0.0F, 18.0F);
            p.drawSwitchAnimated(matrix, cx + cardW - 32.0F, cy + (headerH - 12.5F) * 0.5F, anim);
         }

         this.hits.add(new Hit(cx, cy, cardW, headerH, HIT_MODULE, m));

         // Inline settings section inside the same card
         if (expandAnim > 0.02F && insetH > 4.0F) {
            float sx = cx + 9.0F;
            float sy = cy + headerH;
            var sc = Main.getInstance().getScissorManager();
            sc.push(GuiMatrixCompat.positionMatrix(matrix), cx + 2.0F, sy, cardW - 4.0F, insetH);

            rectangle.render(ShapeProperties.create(matrix, sx, sy, innerW, 0.6F).color(0xFF1C1D24).build());
            if (settingsH > 0.0F) {
               this.state.widgets.renderSettings(matrix, settings, sx, sy + 4.0F, innerW, p, (int) mx, (int) my);
            }

            if (expandAnim > 0.72F) {
               float fy = sy + settingsH + 6.0F;
               rectangle.render(ShapeProperties.create(matrix, sx, fy - 2.0F, innerW, 0.6F).color(0xFF1C1D24).build());

               // Favorite star + label
               boolean fav = this.state.favoriteModules.contains(m);
               UiPalette.drawIcon(matrix, UiIcons.MENU_STAR, sx + 1.0F, fy + 4.0F, 10.0F, 10.0F, fav ? p.accent : 0xFF4F525E);
               this.hits.add(new Hit(sx - 2.0F, fy + 1.0F, 16.0F, 16.0F, HIT_FAVORITE, m));
               metaFont.drawLeftInRow(matrix, "Клавиша", sx + 16.0F, fy + 2.0F, 14.0F, p.textSecondary);

               // Right-aligned reset + bind chips
               float rw = 42.0F;
               float rx = sx + innerW - rw;
               boolean rhov = mx >= rx && mx <= rx + rw && my >= fy + 2.0F && my <= fy + 16.0F;
               rectangle.render(
                  ShapeProperties.create(matrix, rx, fy + 2.0F, rw, 14.0F)
                     .round(4.5F)
                     .thickness(0.6F)
                     .outlineColor(rhov ? 0xAAFF5A5A : 0xFF262832)
                     .color(rhov ? 0x33FF5A5A : 0xFF1B1C24)
                     .build()
               );
               metaFont.drawCenteredInRow(matrix, "Сброс", rx, fy + 2.0F, rw, 14.0F, rhov ? 0xFFFF8888 : p.textSecondary);
               this.hits.add(new Hit(rx, fy + 2.0F, rw, 14.0F, HIT_RESET_MODULE, m));

               if (m.isCanBind()) {
                  String bindText = listening ? "..." : (m.getKey() > 0 ? StringUtil.getBindName(m.getKey()) : "Нет");
                  float bw = Math.max(30.0F, metaFont.getStringWidth(bindText) + 12.0F);
                  float bx = rx - bw - 4.0F;
                  rectangle.render(
                     ShapeProperties.create(matrix, bx, fy + 2.0F, bw, 14.0F)
                        .round(4.5F)
                        .thickness(0.6F)
                        .outlineColor(listening ? p.accent : 0xFF262832)
                        .color(listening ? UiPalette.withAlpha(p.accent, 0.16F) : 0xFF1B1C24)
                        .build()
                  );
                  metaFont.drawCenteredInRow(matrix, bindText, bx, fy + 2.0F, bw, 14.0F, listening ? p.accent : p.textSecondary);
                  this.hits.add(new Hit(bx, fy + 2.0F, bw, 14.0F, HIT_BIND_MODULE, m));
               }
            }
            sc.pop();
         }

         colY[col] += cardH + gap;
      }

      return Math.max(colY[0], colY[1]) - startY;
   }

   private String getCurrentScrollKey(GuiSharedState.NavTab activeTab) {
      if (!this.state.searchText.isEmpty()) {
         return "gui:search";
      }
      return switch (this.viewMode) {
         case HOLYWORLD -> "gui:holyworld";
         case CONFIGS -> "gui:configs";
         case THEMES -> "gui:themes";
         case SETTINGS -> "gui:settings:" + this.state.activeSettingsTab;
         default -> "gui:" + activeTab.id();
      };
   }

   private static String categorySubtitle(GuiSharedState.NavTab tab) {
      if (tab.kind() == GuiSharedState.TabKind.FAVORITES) {
         return "Закреплённые модули";
      }
      if (tab.category() == ModuleCategory.VISUALS) {
         return "Визуалы, шейдеры и эффекты камеры";
      }
      if (tab.category() == ModuleCategory.EFFECTS) {
         return "Эффекты ударов, убийств и частиц";
      }
      if (tab.category() == ModuleCategory.HUD) {
         return "Виджеты интерфейса и HolyWorld Events";
      }
      if (tab.category() == ModuleCategory.WORLD) {
         return "Настройка неба, тумана и мира";
      }
      if (tab.category() == ModuleCategory.COSMETICS) {
         return "Аватары, эмоции, нимб и питомцы";
      }
      if (tab.category() == ModuleCategory.SCRIPTS) {
         return "Lua-скрипты, пресеты и ИИ-генератор";
      }
      return "Утилиты и клиентские функции";
   }

   private static String formatSessionTime() {
      long sec = Math.max(0L, (System.currentTimeMillis() - SESSION_START_MS) / 1000L);
      long h = sec / 3600L;
      long m = (sec % 3600L) / 60L;
      long s = sec % 60L;
      return String.format(Locale.ROOT, "%dh %02dm %02ds", h, m, s);
   }

   private int selectedAvatar() {
      var choice = dev.nevervisuals.implement.features.modules.client.Theme.getInstance().avatar;
      return Math.clamp(choice.getList().indexOf(choice.getSelected()), 0, AVATARS.length - 1);
   }

   private void portrait(Object matrix, int index, float x, float y, float size) {
      GuiTextureRenderer.draw(matrix, AVATARS[index], x, y, size, size, 0, 0, 1, 1, 0xFFFFFFFF, size / 2.0F, FilterMode.LINEAR);
   }

   private float popupX() {
      return this.mainX + 12.0F;
   }

   private float popupBaseY() {
      return this.avatarY - 154.0F;
   }

   private int hoveredAvatar(double x, double y) {
      float px = this.popupX();
      float py = this.popupBaseY();
      for (int i = 0; i < AVATARS.length; i++) {
         double dx = x - (px + 21.0F + 34.0F * (i % 3));
         double dy = y - (py + 21.0F + 34.0F * (i / 3));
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
      float y = this.popupBaseY() + 8.0F * (1.0F - a);
      int hover = this.hoveredAvatar(mx, my);
      int selected = this.selectedAvatar();
      MathUtil.setAlpha(a, () -> {
         rectangle.render(ShapeProperties.create(matrix, x - 2.0F, y, 114.0F, 148.0F).round(14.0F).color(0x5A000000).build());
         rectangle.render(
            ShapeProperties.create(matrix, x, y, 110.0F, 144.0F)
               .round(12.0F)
               .thickness(0.8F)
               .outlineColor(p.windowOutline)
               .color(p.sidebarBg)
               .build()
         );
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

   public void resetPosition() {
      this.offsetX = 0.0F;
      this.offsetY = 0.0F;
   }

   public void resetGarland() {
      this.decor.resetGarland();
   }

   public void onOpen() {
      if (this.viewMode == ViewMode.HOLYWORLD) {
         HolyWorldApiManager.getInstance().ensurePolling(true);
      }
   }

   public boolean mouseClicked(double rawX, double rawY, int button, MenuScreen host) {
      double[] p = this.toCanvas(rawX, rawY);
      double mx = p[0];
      double my = p[1];

      ClickGuiEditor editor = ClickGuiEditor.getInstance();
      if (editor != null && editor.isGarlandPhysicsEnabled()
         && this.decor.onGarlandMouseClicked(mx, my, button, this.mainX, this.mainY, true)) {
         return true;
      }

      if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && mx >= this.avatarX - 2.0F && mx <= this.avatarX + 24.0F && my >= this.avatarY - 2.0F && my <= this.avatarY + 24.0F) {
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

      float listTop = this.viewMode == ViewMode.SETTINGS && this.state.searchText.isEmpty() ? this.bodyY + 32.0F : this.bodyY;
      boolean inBody = mx >= this.bodyX && mx <= this.bodyX + this.bodyW && my >= listTop && my <= this.bodyY + this.bodyH;

      // Priority hits (nav, search, HUD toggle, expand chevron, favorite, bind, reset)
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (h.kind == HIT_MODULE) {
            continue;
         }
         if (!inBody && (h.kind == HIT_EXPAND || h.kind == HIT_FAVORITE || h.kind == HIT_RESET_MODULE || h.kind == HIT_BIND_MODULE)) {
            continue;
         }
         if (!h.contains(mx, my)) {
            continue;
         }
         switch (h.kind) {
            case HIT_NAV_TAB -> {
               GuiSharedState.NavTab tab = (GuiSharedState.NavTab) h.payload;
               this.viewMode = ViewMode.CATEGORY;
               this.state.activeTabId = tab.id();
               this.state.settingsOpen = false;
               this.state.searchText = "";
               this.state.searchFocused = false;
               this.tabAnim = 0.0F;
               this.state.subPages.clearFocus();
               this.state.widgets.clearTransientFocus();
               return true;
            }
            case HIT_VIEW_MODE -> {
               ViewMode next = (ViewMode) h.payload;
               if (next == ViewMode.SCRIPTS) {
                  mc.setScreen(new dev.nevervisuals.implement.features.modules.client.scripts.ScriptsScreen(
                     mc.screen, dev.nevervisuals.implement.features.modules.client.scripts.ScriptsScreen.Tab.AI_CHAT
                  ));
                  return true;
               }
               this.viewMode = next;
               this.state.settingsOpen = next == ViewMode.SETTINGS;
               if (next == ViewMode.SETTINGS && ("configs".equals(this.state.activeSettingsTab) || "themes".equals(this.state.activeSettingsTab))) {
                  this.state.activeSettingsTab = "general";
               }
               if (next == ViewMode.HOLYWORLD) {
                  HolyWorldApiManager.getInstance().ensurePolling(true);
               }
               this.state.searchText = "";
               this.state.searchFocused = false;
               this.tabAnim = 0.0F;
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
            case HIT_SETTINGS_TAB -> {
               this.state.activeSettingsTab = (String) h.payload;
               this.tabAnim = 0.0F;
               this.state.subPages.clearFocus();
               this.state.widgets.clearTransientFocus();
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

      if (inBody && this.viewMode == ViewMode.HOLYWORLD && this.state.searchText.isEmpty() && this.holyWorldTab.mouseClicked(mx, my, button)) {
         return true;
      }

      if (inBody && this.state.widgets.mouseClicked(mx, my, button)) {
         return true;
      }

      if (inBody && this.state.searchText.isEmpty()
         && (this.viewMode == ViewMode.CONFIGS || this.viewMode == ViewMode.THEMES || this.viewMode == ViewMode.SETTINGS)
         && this.state.subPages.mouseClicked(mx, my)) {
         return true;
      }

      // Module card headers (LMB toggle, RMB expand inline, MMB bind)
      if (inBody) {
         for (int i = this.hits.size() - 1; i >= 0; i--) {
            Hit h = this.hits.get(i);
            if (h.kind == HIT_MODULE && h.contains(mx, my)) {
               if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                  // Allow swipe drag-to-scroll starting on card; toggle on short tap in mouseReleased or immediate if non-scrollable
                  if (this.bodyMaxScroll > 1.0F) {
                     this.bodyScrolling = true;
                     this.bodyDragStartY = my;
                     this.bodyDragLastY = my;
                     this.bodyDragMoved = false;
                     this.pendingTapModule = (Module) h.payload;
                     return true;
                  }
               }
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
         if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && this.bodyMaxScroll > 1.0F) {
            this.bodyScrolling = true;
            this.bodyDragStartY = my;
            this.bodyDragLastY = my;
            this.bodyDragMoved = false;
            this.pendingTapModule = null;
            return true;
         }
      }

      // Drag handle: brand header or top title bar
      boolean onBrand = mx >= this.mainX && mx <= this.mainX + SIDEBAR_W && my >= this.mainY && my <= this.mainY + BRAND_H;
      boolean onTitle = mx >= this.rightX && mx <= this.rightX + this.rightW - 156.0F && my >= this.mainY + PAD && my <= this.mainY + PAD + TOP_BAR_H;
      if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && (onBrand || onTitle)) {
         this.dragging = true;
         this.grabX = rawX - this.offsetX;
         this.grabY = rawY - this.offsetY;
         return true;
      }
      return false;
   }

   public boolean mouseDragged(double rawX, double rawY, int button, MenuScreen host) {
      double[] p = this.toCanvas(rawX, rawY);
      if (this.decor.onGarlandMouseDragged(p[0], p[1], this.mainX, this.mainY)) {
         return true;
      }
      if (this.dragging && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
         this.offsetX = Math.clamp((float) (rawX - this.grabX), -this.limitX, this.limitX);
         this.offsetY = Math.clamp((float) (rawY - this.grabY), -this.limitY, this.limitY);
         return true;
      }
      if (this.bodyScrolling) {
         double dy = p[1] - this.bodyDragLastY;
         if (!this.bodyDragMoved && Math.abs(p[1] - this.bodyDragStartY) > 4.0) {
            this.bodyDragMoved = true;
         }
         if (this.bodyDragMoved) {
            List<GuiSharedState.NavTab> tabs = this.orderTabs(this.state.buildTabs(true));
            String scrollKey = this.getCurrentScrollKey(this.state.resolveActiveTab(tabs));
            this.state.addScroll(scrollKey, (float) dy, this.bodyMaxScroll);
         }
         this.bodyDragLastY = p[1];
         return true;
      }
      return this.state.widgets.mouseDragged(p[0], p[1]);
   }

   public boolean mouseReleased(int button) {
      if (this.decor.onGarlandMouseReleased(button)) {
         return true;
      }
      if (this.bodyScrolling && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
         boolean moved = this.bodyDragMoved;
         Module m = this.pendingTapModule;
         this.bodyScrolling = false;
         this.bodyDragMoved = false;
         this.pendingTapModule = null;
         if (!moved && m != null) {
            if (m.isShowEnable()) {
               m.switchState();
            } else if (this.state.hasSettings(m) && !this.expanded.remove(m)) {
               this.expanded.add(m);
            }
         }
         return true;
      }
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
         List<GuiSharedState.NavTab> tabs = this.orderTabs(this.state.buildTabs(true));
         String scrollKey = this.getCurrentScrollKey(this.state.resolveActiveTab(tabs));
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
         if (keyCode == GLFW.GLFW_KEY_V && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) {
            if (mc != null && mc.keyboardHandler != null) {
               String clip = mc.keyboardHandler.getClipboard();
               if (clip != null && !clip.isEmpty()) {
                  String clean = clip.replace("\r", "").replace("\n", " ");
                  String next = this.state.searchText + clean;
                  if (next.length() > 32) {
                     next = next.substring(0, 32);
                  }
                  this.state.searchText = next;
               }
            }
            return true;
         }
         if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !this.state.searchText.isEmpty()) {
            this.state.searchText = this.state.searchText.substring(0, this.state.searchText.length() - 1);
            return true;
         }
      }
      if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
         if (!this.state.searchText.isEmpty()) {
            this.state.searchText = "";
            return true;
         }
         if (this.viewMode != ViewMode.CATEGORY) {
            this.viewMode = ViewMode.CATEGORY;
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

   private Module pendingTapModule;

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
