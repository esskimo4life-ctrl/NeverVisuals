package dev.nevervisuals.implement.features.modules.visuals.stylehub;

import com.mojang.blaze3d.textures.FilterMode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import dev.nevervisuals.implement.features.modules.hud.ClickGuiEditor;
import dev.nevervisuals.implement.features.modules.visuals.StyleHub;
import dev.nevervisuals.implement.menu.MenuScreen;
import dev.nevervisuals.implement.menu.styled.ClickGuiDecorRenderer;
import dev.nevervisuals.implement.menu.styled.UiAnim;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import dev.nevervisuals.implement.menu.styled.UiPalette;

/**
 * StyleHub customization menu redesigned in NeverVisuals obsidian glass HUD style
 * with live animated transitions, ClickGUI decor integration, and NeverVisuals branding.
 */
public final class StyleHubScreen extends Screen implements QuickImports {
   private static final float WIN_W = 540.0F;
   private static final float WIN_H = 382.0F;
   private static final float NAV_W = 132.0F;
   private static final float NAV_GAP = 7.0F;
   private static final float HEADER_H = 46.0F;
   private static final float NAV_PAD_Y = 8.0F;
   private static final float NAV_SLOT = 32.0F;

   private static final String[] TAB_NAMES = new String[]{
      "Мечи", "Булавы", "Чарки", "Талисманы", "Броня", "Инвентарь", "Небо", "Пресеты"
   };
   private static final int TAB_SWORDS = 0;
   private static final int TAB_MACES = 1;
   private static final int TAB_APPLES = 2;
   private static final int TAB_TALISMANS = 3;
   private static final int TAB_ARMOR = 4;
   private static final int TAB_INVENTORY = 5;
   private static final int TAB_SKY = 6;
   private static final int TAB_PRESETS = 7;

   private static final int HIT_TAB = 1;
   private static final int HIT_BACK = 2;
   private static final int HIT_TOGGLE = 3;
   private static final int HIT_RESET = 4;
   private static final int HIT_APPLY = 5;
   private static final int HIT_PAGE_PREV = 6;
   private static final int HIT_PAGE_NEXT = 7;
   private static final int HIT_ITEM = 8;
   private static final int HIT_SUBTAB = 9;
   private static final int HIT_TYPE_CHIP = 10;
   private static final int HIT_ARMOR_VIEW = 11;
   private static final int HIT_APPLY_ALL = 12;
   private static final int HIT_FAV = 13;
   private static final int HIT_FAV_FILTER = 14;
   private static final int HIT_PRESET_INPUT = 15;
   private static final int HIT_PRESET_SAVE = 16;
   private static final int HIT_PRESET_APPLY = 17;
   private static final int HIT_PRESET_UPDATE = 18;
   private static final int HIT_PRESET_DELETE = 19;
   private static final int HIT_TARGET_MODE = 20;

   private record Hit(float x, float y, float w, float h, int kind, int payload) {
      boolean contains(double mx, double my) {
         return mx >= this.x && mx <= this.x + this.w && my >= this.y && my <= this.y + this.h;
      }
   }

   private record PendingItem(ItemStack stack, float centerX, float centerY, float scale) {
   }

   private final Screen returnScreen;
   private final ClickGuiDecorRenderer decor = new ClickGuiDecorRenderer();
   private final UiAnim.Registry hoverAnims = new UiAnim.Registry();
   private final List<Hit> hits = new ArrayList<>();
   private final List<PendingItem> pendingItems = new ArrayList<>();
   private final int[] pages = new int[TAB_NAMES.length];
   private final boolean[] favOnly = new boolean[TAB_NAMES.length];

   private int activeTab = TAB_SWORDS;
   private int swordTargetMode = 0; // 0=both, 1=diamond, 2=netherite
   private int armorTargetMode = 0; // 0=both, 1=diamond, 2=netherite
   private int taliSubTab = 0; // 0=Talismans, 1=Spheres
   private int selectedTaliType = 0;
   private int selectedSphereType = 0;
   private int armorMat = 0; // 0=diamond, 1=netherite
   private boolean armorBack = false;
   private int invSubTab = 0; // 0=skins, 1=clicks, 2=glow
   private String presetNameInput = "";
   private boolean presetInputFocused = false;
   private String localNotice = "";
   private long localNoticeUntilMs = 0L;

   private float openAnim = 0.0F;
   private boolean closing = false;
   private float tabSlide = 1.0F;
   private float navIndicatorY = -1.0F;
   private long lastNanos = 0L;

   private float mainX, mainY, navX, navY, navH, pivotX, pivotY, totalScale = 1.0F;
   private float bodyX, bodyY, bodyW, bodyH;

   private ItemStack[] swordIcons;
   private ItemStack[] maceIcons;
   private ItemStack[] appleIcons;

   public StyleHubScreen(Screen returnScreen) {
      super(Component.literal("StyleHub"));
      this.returnScreen = returnScreen;
   }

   public static void openFromClickGui() {
      Minecraft client = Minecraft.getInstance();
      client.setScreen(new StyleHubScreen(MenuScreen.INSTANCE));
      SoundManager.playSound(SoundManager.OPEN_GUI);
   }

   public static void openStandalone() {
      Minecraft client = Minecraft.getInstance();
      client.setScreen(new StyleHubScreen(null));
      SoundManager.playSound(SoundManager.OPEN_GUI);
   }

   private void closeAnimated() {
      if (!this.closing) {
         this.closing = true;
         SoundManager.playSound(SoundManager.CLOSE_GUI);
      }
   }

   @Override
   public void tick() {
      if (this.closing && this.openAnim <= 0.02F) {
         mc.setScreen(this.returnScreen);
      }
      super.tick();
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   private ItemStack makePreview(Item base, String namespace, String path) {
      ItemStack stack = new ItemStack(base);
      stack.set(DataComponents.ITEM_MODEL, StyleHubModelResolver.cachedId(namespace, path));
      return stack;
   }

   private void ensureItemCaches() {
      if (this.swordIcons == null) {
         this.swordIcons = new ItemStack[StyleHubCatalog.SWORDS.length];
         for (int i = 0; i < this.swordIcons.length; i++) {
            Item base = i == 63 ? Items.DIAMOND_SWORD : Items.NETHERITE_SWORD;
            this.swordIcons[i] = this.makePreview(base, "swordstyle", "s" + i);
         }
      }
      if (this.maceIcons == null) {
         this.maceIcons = new ItemStack[StyleHubCatalog.MACES.length];
         for (int i = 0; i < this.maceIcons.length; i++) {
            this.maceIcons[i] = this.makePreview(Items.MACE, "macestyle", "s" + i);
         }
      }
      if (this.appleIcons == null) {
         this.appleIcons = new ItemStack[StyleHubCatalog.APPLES.length];
         for (int i = 0; i < this.appleIcons.length; i++) {
            this.appleIcons[i] = this.makePreview(Items.ENCHANTED_GOLDEN_APPLE, "applestyle", "s" + i);
         }
      }
   }

   private void updateGeometry() {
      float sw = window.getGuiScaledWidth();
      float sh = window.getGuiScaledHeight();
      float totalW = WIN_W + NAV_W + NAV_GAP;
      float baseScale = Math.min(1.0F, Math.min((sw - 24.0F) / totalW, (sh - 24.0F) / WIN_H));
      ClickGuiEditor editor = ClickGuiEditor.getInstance();
      this.totalScale = baseScale * (editor != null ? editor.getMenuScale() : 0.90F);
      float groupLeft = (sw - totalW) * 0.5F;
      float groupTop = (sh - WIN_H) * 0.5F;
      this.navX = groupLeft;
      this.mainX = groupLeft + NAV_W + NAV_GAP;
      this.mainY = groupTop;
      this.navH = NAV_PAD_Y * 2.0F + TAB_NAMES.length * NAV_SLOT;
      this.navY = this.mainY + (WIN_H - this.navH) * 0.5F;
      this.pivotX = sw * 0.5F;
      this.pivotY = sh * 0.5F;
      this.bodyX = this.mainX + 16.0F;
      this.bodyY = this.mainY + HEADER_H + 16.0F;
      this.bodyW = WIN_W - 32.0F;
      this.bodyH = WIN_H - HEADER_H - 28.0F;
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

      this.openAnim = UiAnim.approach(this.openAnim, this.closing ? 0.0F : 1.0F, dt, this.closing ? 20.0F : 13.0F);
      this.tabSlide = UiAnim.approach(this.tabSlide, 1.0F, dt, 14.0F);
      if (this.closing && this.openAnim <= 0.02F) {
         mc.setScreen(this.returnScreen);
         return;
      }

      this.ensureItemCaches();
      this.updateGeometry();
      double[] local = this.toCanvas(mouseX, mouseY);
      double mx = local[0];
      double my = local[1];
      this.hits.clear();
      this.pendingItems.clear();

      UiPalette p = UiPalette.current();
      float easeOpen = UiAnim.outCubic(this.openAnim);
      float swScreen = Math.max(1.0F, window.getGuiScaledWidth());
      float shScreen = Math.max(1.0F, window.getGuiScaledHeight());

      ((GuiRenderFlusher) mc.gameRenderer).never$flushExtractedGui();
      blur.setupMenu();

      Matrix3x2fStack stack = context.pose();
      MathUtil.setAlpha(easeOpen, () -> {
         float dim = editor != null ? editor.getBackdropDim() : 0.35F;
         if (dim > 0.005F) {
            rectangle.render(ShapeProperties.create(stack, 0.0F, 0.0F, swScreen, shScreen).color(UiPalette.withAlpha(0xFF000000, dim)).build());
         }
         if (editor != null) {
            this.decor.renderParticles(stack, swScreen, shScreen, dt, p, editor.getEffectiveParticles());
         }
      });

      float popScale = this.totalScale * (0.94F + 0.06F * easeOpen);
      stack.pushMatrix();
      stack.translate(this.pivotX, this.pivotY);
      stack.scale(popScale, popScale);
      stack.translate(-this.pivotX, -this.pivotY);

      MathUtil.setAlpha(easeOpen, () -> {
         Object matrix = context.pose();
         this.renderSidebar(matrix, p, dt, mx, my);
         p.panel(matrix, this.mainX, this.mainY, WIN_W, HEADER_H, 11.0F, p.sidebarBg);
         p.panel(matrix, this.mainX, this.mainY + HEADER_H + 6.0F, WIN_W, WIN_H - HEADER_H - 6.0F, 11.0F, p.windowBgTop);
         this.renderHeader(matrix, p, mx, my);

         float slideOff = (1.0F - UiAnim.outCubic(this.tabSlide)) * 14.0F;
         stack.pushMatrix();
         stack.translate(slideOff, 0.0F);
         MathUtil.setAlpha(0.30F + 0.70F * UiAnim.outCubic(this.tabSlide), () -> this.renderBody(matrix, p, mx - slideOff, my, slideOff));
         stack.popMatrix();

         if (editor != null && editor.isGarlandEnabled()) {
            this.decor.renderGarland(stack, this.navX, this.navY, NAV_W, this.navH, this.mainX, this.mainY, WIN_W, WIN_H, p);
         }
      });

      stack.popMatrix();
      super.render(context, mouseX, mouseY, delta);
      blur.endMenu();

      // Render crisp vanilla ItemStack previews ON TOP of custom obsidian cards
      if (easeOpen > 0.25F && !this.pendingItems.isEmpty()) {
         for (PendingItem pi : this.pendingItems) {
            stack.pushMatrix();
            stack.translate(this.pivotX, this.pivotY);
            stack.scale(popScale, popScale);
            stack.translate(-this.pivotX, -this.pivotY);
            stack.translate(pi.centerX, pi.centerY);
            stack.scale(pi.scale, pi.scale);
            context.renderItem(pi.stack, -8, -8);
            stack.popMatrix();
         }
      }
   }

   private void renderSidebar(Object matrix, UiPalette p, float dt, double mx, double my) {
      p.panel(matrix, this.navX, this.navY, NAV_W, this.navH, 10.0F, p.sidebarBg);
      float targetY = this.navY + NAV_PAD_Y + this.activeTab * NAV_SLOT;
      this.navIndicatorY = this.navIndicatorY < 0.0F ? targetY : UiAnim.approach(this.navIndicatorY, targetY, dt, 18.0F);
      p.drawControl(matrix, this.navX + 6.0F, this.navIndicatorY + 2.0F, NAV_W - 12.0F, NAV_SLOT - 4.0F, 7.0F, true);

      FontRenderer labelFont = Fonts.getSize(15, Fonts.Type.INTER_DEFAULT);
      Identifier[] icons = new Identifier[]{
         UiIcons.NAV_COMBAT,
         UiIcons.OUTLINE_SPARKS,
         UiIcons.OUTLINE_HAT,
         UiIcons.MENU_STAR,
         UiIcons.HUD_CHECK,
         UiIcons.OUTLINE_BACKPACK,
         UiIcons.ICON_CLOUD,
         UiIcons.MENU_STAR
      };
      for (int i = 0; i < TAB_NAMES.length; i++) {
         float y = this.navY + NAV_PAD_Y + i * NAV_SLOT;
         boolean selected = i == this.activeTab;
         Hit hit = new Hit(this.navX, y, NAV_W, NAV_SLOT, HIT_TAB, i);
         boolean hover = hit.contains(mx, my);
         if (hover && !selected) {
            p.panel(matrix, this.navX + 6.0F, y + 2.0F, NAV_W - 12.0F, NAV_SLOT - 4.0F, 7.0F, 0x12FFFFFF);
         }
         int col = selected ? p.accent : (hover ? p.textPrimary : p.textSecondary);
         UiPalette.drawIcon(matrix, icons[i], this.navX + 13.0F, y + 9.5F, 13.0F, 13.0F, col);
         labelFont.drawStringWithScroll(matrix, TAB_NAMES[i], this.navX + 33.0F, y + 11.5F, NAV_W - 42.0F, col);
         this.hits.add(hit);
      }
   }

   private void renderHeader(Object matrix, UiPalette p, double mx, double my) {
      float hy = this.mainY;
      float leftX = this.mainX + 16.0F;
      float rightX = this.mainX + WIN_W - 14.0F;

      p.drawControl(matrix, leftX, hy + 9.0F, 28.0F, 28.0F, 9.0F, true);
      UiPalette.drawIcon(matrix, UiIcons.NEVER_LOGO, leftX + 4.0F, hy + 13.0F, 20.0F, 20.0F, p.accent);
      if (ClickGuiEditor.isSantaHatEnabled()) {
         ClickGuiDecorRenderer.renderSantaHat(matrix, leftX + 4.0F, hy + 13.0F, 20.0F);
      }
      FontRenderer brandFont = Fonts.getSize(17, Fonts.Type.INTER_BOLD);
      brandFont.drawLeftInRow(matrix, UiIcons.BRAND + " · StyleHub", leftX + 36.0F, hy, HEADER_H, p.textPrimary);

      FontRenderer btnFont = Fonts.getSize(12, Fonts.Type.INTER_BOLD);
      float pillH = 24.0F;
      float pillY = hy + (HEADER_H - pillH) * 0.5F;

      // Back button
      float backW = 66.0F;
      float backX = rightX - backW;
      Hit backHit = new Hit(backX, pillY, backW, pillH, HIT_BACK, 0);
      boolean backHov = backHit.contains(mx, my);
      p.drawControl(matrix, backX, pillY, backW, pillH, 7.0F, backHov);
      btnFont.drawCenteredInRow(matrix, this.returnScreen != null ? "← Назад" : "Закрыть", backX, pillY, backW, pillH, backHov ? p.accent : p.textPrimary);
      this.hits.add(backHit);

      // Module ON/OFF toggle pill
      boolean active = StyleHub.isActive();
      float togW = 72.0F;
      float togX = backX - 8.0F - togW;
      Hit togHit = new Hit(togX, pillY, togW, pillH, HIT_TOGGLE, 0);
      p.drawControl(matrix, togX, pillY, togW, pillH, 7.0F, active);
      btnFont.drawCenteredInRow(matrix, active ? "● ВКЛ" : "○ ВЫКЛ", togX, pillY, togW, pillH, active ? 0xFF4ADE80 : p.textSecondary);
      this.hits.add(togHit);

      // Status text (local notice or pack reloading / applied)
      String status = this.getActiveStatusText();
      if (status != null && !status.isEmpty()) {
         FontRenderer stFont = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);
         float sw = Math.min(130.0F, stFont.getStringWidth(status) + 4.0F);
         stFont.drawStringWithScroll(matrix, status, togX - sw - 8.0F, pillY + 7.5F, sw, StyleHubPackManager.isReloading() ? p.accent : p.textMuted);
      }
   }

   private void showNotice(String text) {
      this.localNotice = text;
      this.localNoticeUntilMs = System.currentTimeMillis() + 2200L;
   }

   private String getActiveStatusText() {
      if (System.currentTimeMillis() < this.localNoticeUntilMs && !this.localNotice.isEmpty()) {
         return this.localNotice;
      }
      return StyleHubPackManager.getStatusText();
   }

   private String favKey(int tab, int id) {
      return switch (tab) {
         case TAB_SWORDS -> "sword:" + id;
         case TAB_MACES -> "mace:" + id;
         case TAB_APPLES -> "apple:" + id;
         case TAB_TALISMANS -> {
            if (this.taliSubTab == 0) {
               yield "tali:" + StyleHubCatalog.TALISMAN_STYLES.get(id).id();
            }
            yield "sphere:" + StyleHubCatalog.SPHERE_STYLES.get(id).id();
         }
         case TAB_ARMOR -> (this.armorMat == 0 ? "armor_d:" : "armor_n:") + id;
         case TAB_INVENTORY -> (this.invSubTab == 0 ? "inv:" : (this.invSubTab == 1 ? "click:" : "glow:")) + id;
         case TAB_SKY -> "sky:" + id;
         default -> "";
      };
   }

   private void drawFavStar(Object matrix, UiPalette p, float cx, float cy, int payload, String key, boolean cardHovered, double mx, double my) {
      boolean fav = StyleHubState.get().isFavorite(key);
      Hit favHit = new Hit(cx + 2.0F, cy + 2.0F, 16.0F, 16.0F, HIT_FAV, payload);
      boolean starHov = favHit.contains(mx, my);
      if (fav || cardHovered || starHov) {
         int col = fav ? 0xFFFFD166 : (starHov ? 0xFFE5E7EB : 0x55FFFFFF);
         UiPalette.drawIcon(matrix, UiIcons.MENU_STAR, cx + 5.0F, cy + 5.0F, 10.0F, 10.0F, col);
      }
      this.hits.add(favHit);
   }

   private void renderEmptyFavorites(Object matrix, UiPalette p, float topY, float height) {
      FontRenderer font = Fonts.getSize(13, Fonts.Type.INTER_BOLD);
      font.drawCenteredInRow(matrix, "В избранном пусто · Нажми ★ или ПКМ по карточке", this.bodyX, topY, this.bodyW, height, p.textMuted);
   }

   private void renderBody(Object matrix, UiPalette p, double mx, double my, float slideOff) {
      switch (this.activeTab) {
         case TAB_SWORDS -> this.renderSwordsTab(matrix, p, mx, my, slideOff);
         case TAB_MACES -> this.renderItemGrid(matrix, p, mx, my, slideOff, StyleHubCatalog.MACES, this.maceIcons, StyleHubState.get().macePick, "Стили булав", false);
         case TAB_APPLES -> this.renderItemGrid(matrix, p, mx, my, slideOff, StyleHubCatalog.APPLES, this.appleIcons, StyleHubState.get().applePick, "Стили зачарованных яблок", false);
         case TAB_TALISMANS -> this.renderTalismansTab(matrix, p, mx, my, slideOff);
         case TAB_ARMOR -> this.renderArmorTab(matrix, p, mx, my);
         case TAB_INVENTORY -> this.renderInventoryTab(matrix, p, mx, my);
         case TAB_SKY -> this.renderSkyTab(matrix, p, mx, my);
         case TAB_PRESETS -> this.renderPresetsTab(matrix, p, mx, my);
         default -> {
         }
      }
   }

   private void drawMaterialTargetBar(Object matrix, UiPalette p, float y, String label, String[] modes, int activeMode, String summary, double mx, double my) {
      float h = 18.0F;
      FontRenderer font = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
      float x = this.bodyX;
      font.drawLeftInRow(matrix, label, x, y, h, p.textMuted);
      x += font.getStringWidth(label) + 7.0F;
      for (int i = 0; i < modes.length; i++) {
         float bw = font.getStringWidth(modes[i]) + 14.0F;
         Hit hit = new Hit(x, y, bw, h, HIT_TARGET_MODE, i);
         boolean active = i == activeMode;
         boolean hov = hit.contains(mx, my);
         p.drawControl(matrix, x, y, bw, h, 5.0F, active || hov);
         int col = active ? (i == 1 ? 0xFF38BDF8 : (i == 2 ? 0xFFC084FC : p.accent)) : p.textSecondary;
         font.drawCenteredInRow(matrix, modes[i], x, y, bw, h, col);
         this.hits.add(hit);
         x += bw + 4.0F;
      }
      if (summary != null && !summary.isEmpty()) {
         float sw = Math.min(this.bodyX + this.bodyW - x - 6.0F, font.getStringWidth(summary) + 4.0F);
         if (sw > 24.0F) {
            font.drawStringWithScroll(matrix, summary, this.bodyX + this.bodyW - sw, y + 4.5F, sw, p.textMuted);
         }
      }
   }

   private void drawMatBadges(Object matrix, float cx, float cy, float cellW, boolean hasDiamond, boolean hasNetherite) {
      FontRenderer bf = Fonts.getSize(9, Fonts.Type.INTER_BOLD);
      float bx = cx + cellW - 5.0F;
      float by = cy + 4.0F;
      if (hasNetherite) {
         bx -= 12.0F;
         rectangle.render(ShapeProperties.create(matrix, bx, by, 12.0F, 12.0F).round(3.5F).color(0x55C084FC).build());
         bf.drawCenteredInRow(matrix, "Н", bx, by, 12.0F, 12.0F, 0xFFE9D5FF);
         bx -= 2.0F;
      }
      if (hasDiamond) {
         bx -= 12.0F;
         rectangle.render(ShapeProperties.create(matrix, bx, by, 12.0F, 12.0F).round(3.5F).color(0x5538BDF8).build());
         bf.drawCenteredInRow(matrix, "А", bx, by, 12.0F, 12.0F, 0xFFBAE6FD);
      }
   }

   private void renderSwordsTab(Object matrix, UiPalette p, double mx, double my, float slideOff) {
      this.renderTopToolbar(matrix, p, mx, my, "Стили мечей", false, false, true);
      StyleHubState st = StyleHubState.get();
      String dLbl = st.diamondSwordPick >= 0 ? ("#" + (st.diamondSwordPick + 1)) : "—";
      String nLbl = st.netheriteSwordPick >= 0 ? ("#" + (st.netheriteSwordPick + 1)) : "—";
      String summary = "А: " + dLbl + " · Н: " + nLbl;
      this.drawMaterialTargetBar(matrix, p, this.bodyY + 26.0F, "На меч:", new String[]{"Оба", "Алмазный", "Незеритовый"}, this.swordTargetMode, summary, mx, my);

      List<Integer> visible = new ArrayList<>();
      for (int i = 0; i < StyleHubCatalog.SWORDS.length; i++) {
         if (!this.favOnly[this.activeTab] || st.isFavorite(this.favKey(this.activeTab, i))) {
            visible.add(i);
         }
      }

      float gap = 7.0F;
      float gridTop = this.bodyY + 48.0F;
      float gridH = this.bodyH - 76.0F;
      if (visible.isEmpty()) {
         this.renderEmptyFavorites(matrix, p, gridTop, gridH);
         return;
      }

      int cols = 5;
      int rows = 3;
      int perPage = cols * rows;
      int totalPages = Math.max(1, (visible.size() + perPage - 1) / perPage);
      int page = Math.clamp(this.pages[this.activeTab], 0, totalPages - 1);
      this.pages[this.activeTab] = page;

      float cellW = (this.bodyW - gap * (cols - 1)) / cols;
      float cellH = (gridH - gap * (rows - 1)) / rows;
      FontRenderer nameFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);

      int start = page * perPage;
      for (int i = 0; i < perPage && start + i < visible.size(); i++) {
         int idx = visible.get(start + i);
         float cx = this.bodyX + (i % cols) * (cellW + gap);
         float cy = gridTop + (i / cols) * (cellH + gap);
         Hit hit = new Hit(cx, cy, cellW, cellH, HIT_ITEM, idx);
         boolean hov = hit.contains(mx, my);
         boolean hasD = st.diamondSwordPick == idx;
         boolean hasN = st.netheriteSwordPick == idx;
         boolean sel = switch (this.swordTargetMode) {
            case 1 -> hasD;
            case 2 -> hasN;
            default -> hasD || hasN;
         };
         float lift = this.hoverAnims.get("sword:" + idx, hov ? 1.0F : 0.0F, 16.0F) * 2.0F;
         p.drawCard(matrix, cx, cy - lift, cellW, cellH, sel, hov);
         this.drawMatBadges(matrix, cx, cy - lift, cellW, hasD, hasN);
         this.pendingItems.add(new PendingItem(this.swordIcons[idx], cx + slideOff + cellW * 0.5F, cy - lift + cellH * 0.42F, 1.85F));
         String label = StyleHubCatalog.SWORDS[idx].isEmpty() ? ("#" + (idx + 1)) : StyleHubCatalog.SWORDS[idx];
         nameFont.drawStringWithScroll(matrix, label, cx + 6.0F, cy - lift + cellH - 15.0F, cellW - 12.0F, sel ? p.accent : p.textSecondary);
         this.hits.add(hit);
         this.drawFavStar(matrix, p, cx, cy - lift, idx, this.favKey(this.activeTab, idx), hov, mx, my);
      }

      this.renderPager(matrix, p, mx, my, page, totalPages);
   }

   private void renderItemGrid(Object matrix, UiPalette p, double mx, double my, float slideOff, String[] names, ItemStack[] icons, int selected, String title, boolean hasApply) {
      this.renderTopToolbar(matrix, p, mx, my, title, false, hasApply, true);
      StyleHubState st = StyleHubState.get();
      List<Integer> visible = new ArrayList<>();
      for (int i = 0; i < names.length; i++) {
         if (!this.favOnly[this.activeTab] || st.isFavorite(this.favKey(this.activeTab, i))) {
            visible.add(i);
         }
      }

      float gap = 7.0F;
      float gridTop = this.bodyY + 30.0F;
      float gridH = this.bodyH - 60.0F;
      if (visible.isEmpty()) {
         this.renderEmptyFavorites(matrix, p, gridTop, gridH);
         return;
      }

      int cols = 5;
      int rows = 3;
      int perPage = cols * rows;
      int totalPages = Math.max(1, (visible.size() + perPage - 1) / perPage);
      int page = Math.clamp(this.pages[this.activeTab], 0, totalPages - 1);
      this.pages[this.activeTab] = page;

      float cellW = (this.bodyW - gap * (cols - 1)) / cols;
      float cellH = (gridH - gap * (rows - 1)) / rows;
      FontRenderer nameFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);

      int start = page * perPage;
      for (int i = 0; i < perPage && start + i < visible.size(); i++) {
         int idx = visible.get(start + i);
         int col = i % cols;
         int row = i / cols;
         float cx = this.bodyX + col * (cellW + gap);
         float cy = gridTop + row * (cellH + gap);
         Hit hit = new Hit(cx, cy, cellW, cellH, HIT_ITEM, idx);
         boolean hov = hit.contains(mx, my);
         boolean sel = idx == selected;
         float lift = this.hoverAnims.get("card:" + this.activeTab + ":" + idx, hov ? 1.0F : 0.0F, 16.0F) * 2.0F;
         p.drawCard(matrix, cx, cy - lift, cellW, cellH, sel, hov);
         if (sel) {
            rectangle.render(ShapeProperties.create(matrix, cx + cellW - 14.0F, cy - lift + 6.0F, 8.0F, 8.0F).round(4.0F).color(p.accent).build());
         }
         this.pendingItems.add(new PendingItem(icons[idx], cx + slideOff + cellW * 0.5F, cy - lift + cellH * 0.42F, 1.9F));
         String label = names[idx].isEmpty() ? ("#" + (idx + 1)) : names[idx];
         nameFont.drawStringWithScroll(matrix, label, cx + 6.0F, cy - lift + cellH - 16.0F, cellW - 12.0F, sel ? p.accent : p.textSecondary);
         this.hits.add(hit);
         this.drawFavStar(matrix, p, cx, cy - lift, idx, this.favKey(this.activeTab, idx), hov, mx, my);
      }

      this.renderPager(matrix, p, mx, my, page, totalPages);
   }

   private void renderTalismansTab(Object matrix, UiPalette p, double mx, double my, float slideOff) {
      float subY = this.bodyY;
      float btnH = 22.0F;
      Hit sub0 = new Hit(this.bodyX, subY, 86.0F, btnH, HIT_SUBTAB, 0);
      Hit sub1 = new Hit(this.bodyX + 92.0F, subY, 66.0F, btnH, HIT_SUBTAB, 1);
      p.drawControl(matrix, sub0.x, sub0.y, sub0.w, sub0.h, 6.0F, this.taliSubTab == 0);
      p.drawControl(matrix, sub1.x, sub1.y, sub1.w, sub1.h, 6.0F, this.taliSubTab == 1);
      FontRenderer subFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      subFont.drawCenteredInRow(matrix, "Талисманы", sub0.x, sub0.y, sub0.w, sub0.h, this.taliSubTab == 0 ? p.accent : p.textSecondary);
      subFont.drawCenteredInRow(matrix, "Сферы", sub1.x, sub1.y, sub1.w, sub1.h, this.taliSubTab == 1 ? p.accent : p.textSecondary);
      this.hits.add(sub0);
      this.hits.add(sub1);

      // Right toolbar buttons: Fav filter + Apply to All + Reset
      float rstW = 60.0F;
      float rstX = this.bodyX + this.bodyW - rstW;
      Hit rstHit = new Hit(rstX, subY, rstW, btnH, HIT_RESET, 0);
      p.drawControl(matrix, rstHit.x, rstHit.y, rstHit.w, rstHit.h, 6.0F, rstHit.contains(mx, my));
      subFont.drawCenteredInRow(matrix, "Сброс", rstHit.x, rstHit.y, rstHit.w, rstHit.h, p.textSecondary);
      this.hits.add(rstHit);

      float allW = 72.0F;
      float allX = rstX - 6.0F - allW;
      Hit allHit = new Hit(allX, subY, allW, btnH, HIT_APPLY_ALL, 0);
      p.drawControl(matrix, allHit.x, allHit.y, allHit.w, allHit.h, 6.0F, true);
      subFont.drawCenteredInRow(matrix, "Ко всем", allHit.x, allHit.y, allHit.w, allHit.h, p.textPrimary);
      this.hits.add(allHit);

      float favW = 66.0F;
      float favX = allX - 6.0F - favW;
      boolean fOn = this.favOnly[this.activeTab];
      Hit favHit = new Hit(favX, subY, favW, btnH, HIT_FAV_FILTER, 0);
      p.drawControl(matrix, favHit.x, favHit.y, favHit.w, favHit.h, 6.0F, fOn);
      subFont.drawCenteredInRow(matrix, "★ Избр.", favHit.x, favHit.y, favHit.w, favHit.h, fOn ? 0xFFFFD166 : p.textSecondary);
      this.hits.add(favHit);

      // Type selector chips (8 types)
      float chipY = subY + 28.0F;
      float chipGap = 4.0F;
      int typeCount = 8;
      float chipW = (this.bodyW - chipGap * (typeCount - 1)) / typeCount;
      FontRenderer chipFont = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
      for (int i = 0; i < typeCount; i++) {
         float cx = this.bodyX + i * (chipW + chipGap);
         boolean activeType = (this.taliSubTab == 0 ? this.selectedTaliType : this.selectedSphereType) == i;
         String label = this.taliSubTab == 0
            ? StyleHubCatalog.TalismanType.values()[i].displayName
            : StyleHubCatalog.SphereType.values()[i].displayName;
         Hit ch = new Hit(cx, chipY, chipW, 18.0F, HIT_TYPE_CHIP, i);
         p.drawControl(matrix, cx, chipY, chipW, 18.0F, 5.0F, activeType);
         chipFont.drawCenteredInRow(matrix, label, cx, chipY, chipW, 18.0F, activeType ? p.accent : p.textSecondary);
         this.hits.add(ch);
      }

      List<StyleHubCatalog.StyleChoice> styles = this.taliSubTab == 0 ? StyleHubCatalog.TALISMAN_STYLES : StyleHubCatalog.SPHERE_STYLES;
      StyleHubState st = StyleHubState.get();
      String selectedId = this.taliSubTab == 0
         ? st.getTalismanStyle(StyleHubCatalog.TalismanType.values()[this.selectedTaliType])
         : st.getSphereStyle(StyleHubCatalog.SphereType.values()[this.selectedSphereType]);

      List<Integer> visible = new ArrayList<>();
      for (int i = 0; i < styles.size(); i++) {
         if (!fOn || st.isFavorite(this.favKey(this.activeTab, i))) {
            visible.add(i);
         }
      }

      float gap = 7.0F;
      float gridTop = chipY + 24.0F;
      float gridH = this.bodyH - 82.0F;
      if (visible.isEmpty()) {
         this.renderEmptyFavorites(matrix, p, gridTop, gridH);
         return;
      }

      int cols = 5;
      int rows = 3;
      int perPage = cols * rows;
      int totalPages = Math.max(1, (visible.size() + perPage - 1) / perPage);
      int page = Math.clamp(this.pages[this.activeTab], 0, totalPages - 1);
      this.pages[this.activeTab] = page;

      float cellW = (this.bodyW - gap * (cols - 1)) / cols;
      float cellH = (gridH - gap * (rows - 1)) / rows;
      FontRenderer nameFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);

      int start = page * perPage;
      for (int i = 0; i < perPage && start + i < visible.size(); i++) {
         int idx = visible.get(start + i);
         StyleHubCatalog.StyleChoice choice = styles.get(idx);
         float cx = this.bodyX + (i % cols) * (cellW + gap);
         float cy = gridTop + (i / cols) * (cellH + gap);
         Hit hit = new Hit(cx, cy, cellW, cellH, HIT_ITEM, idx);
         boolean hov = hit.contains(mx, my);
         boolean sel = choice.id().equals(selectedId);
         float lift = this.hoverAnims.get("tali:" + this.taliSubTab + ":" + idx, hov ? 1.0F : 0.0F, 16.0F) * 2.0F;
         p.drawCard(matrix, cx, cy - lift, cellW, cellH, sel, hov);
         if (sel) {
            rectangle.render(ShapeProperties.create(matrix, cx + cellW - 14.0F, cy - lift + 6.0F, 8.0F, 8.0F).round(4.0F).color(p.accent).build());
         }
         String modelPath = this.taliSubTab == 0
            ? StyleHubCatalog.talismanModelPath(choice.id(), StyleHubCatalog.TalismanType.values()[this.selectedTaliType])
            : StyleHubCatalog.sphereModelPath(choice.id(), StyleHubCatalog.SphereType.values()[this.selectedSphereType]);
         ItemStack preview = this.makePreview(this.taliSubTab == 0 ? Items.TOTEM_OF_UNDYING : Items.PLAYER_HEAD, "talismanindication", modelPath);
         this.pendingItems.add(new PendingItem(preview, cx + slideOff + cellW * 0.5F, cy - lift + cellH * 0.42F, 1.9F));
         nameFont.drawStringWithScroll(matrix, choice.name(), cx + 6.0F, cy - lift + cellH - 16.0F, cellW - 12.0F, sel ? p.accent : p.textSecondary);
         this.hits.add(hit);
         this.drawFavStar(matrix, p, cx, cy - lift, idx, this.favKey(this.activeTab, idx), hov, mx, my);
      }

      this.renderPager(matrix, p, mx, my, page, totalPages);
   }

   private void renderArmorTab(Object matrix, UiPalette p, double mx, double my) {
      float y = this.bodyY;
      float h = 22.0F;
      FontRenderer font = Fonts.getSize(11, Fonts.Type.INTER_BOLD);

      Hit dHit = new Hit(this.bodyX, y, 82.0F, h, HIT_SUBTAB, 0);
      Hit nHit = new Hit(this.bodyX + 87.0F, y, 82.0F, h, HIT_SUBTAB, 1);
      p.drawControl(matrix, dHit.x, dHit.y, dHit.w, dHit.h, 6.0F, this.armorMat == 0);
      p.drawControl(matrix, nHit.x, nHit.y, nHit.w, nHit.h, 6.0F, this.armorMat == 1);
      font.drawCenteredInRow(matrix, "Алмаз. (" + StyleHubCatalog.DIAMOND_ARMOR_COUNT + ")", dHit.x, dHit.y, dHit.w, dHit.h, this.armorMat == 0 ? p.accent : p.textSecondary);
      font.drawCenteredInRow(matrix, "Незер. (" + StyleHubCatalog.NETHERITE_ARMOR_COUNT + ")", nHit.x, nHit.y, nHit.w, nHit.h, this.armorMat == 1 ? p.accent : p.textSecondary);
      this.hits.add(dHit);
      this.hits.add(nHit);

      Hit viewHit = new Hit(this.bodyX + 174.0F, y, 64.0F, h, HIT_ARMOR_VIEW, 0);
      p.drawControl(matrix, viewHit.x, viewHit.y, viewHit.w, viewHit.h, 6.0F, this.armorBack);
      font.drawCenteredInRow(matrix, this.armorBack ? "Сзади" : "Спереди", viewHit.x, viewHit.y, viewHit.w, viewHit.h, p.textPrimary);
      this.hits.add(viewHit);

      this.renderActionButtons(matrix, p, mx, my, y, h, true, true);

      String mat = this.armorMat == 0 ? "diamond" : "netherite";
      int count = this.armorMat == 0 ? StyleHubCatalog.DIAMOND_ARMOR_COUNT : StyleHubCatalog.NETHERITE_ARMOR_COUNT;
      StyleHubState st = StyleHubState.get();
      String summary = "А: " + StyleHubState.formatArmorSkinShort(st.diamondArmorSkin) + " · Н: " + StyleHubState.formatArmorSkinShort(st.netheriteArmorSkin);
      this.drawMaterialTargetBar(matrix, p, this.bodyY + 26.0F, "На броню:", new String[]{"Обе", "Алмазная", "Незеритовая"}, this.armorTargetMode, summary, mx, my);

      List<Integer> visible = new ArrayList<>();
      for (int id = 1; id <= count; id++) {
         if (!this.favOnly[this.activeTab] || st.isFavorite(this.favKey(this.activeTab, id))) {
            visible.add(id);
         }
      }

      float gap = 8.0F;
      float gridTop = this.bodyY + 48.0F;
      float gridH = this.bodyH - 78.0F;
      if (visible.isEmpty()) {
         this.renderEmptyFavorites(matrix, p, gridTop, gridH);
         return;
      }

      int cols = 5;
      int rows = 2;
      int perPage = cols * rows;
      int totalPages = Math.max(1, (visible.size() + perPage - 1) / perPage);
      int page = Math.clamp(this.pages[this.activeTab], 0, totalPages - 1);
      this.pages[this.activeTab] = page;

      float cellW = (this.bodyW - gap * (cols - 1)) / cols;
      float cellH = (gridH - gap * (rows - 1)) / rows;
      FontRenderer lblFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);

      int start = page * perPage;
      for (int i = 0; i < perPage && start + i < visible.size(); i++) {
         int id = visible.get(start + i);
         String skinKey = mat + ":" + id;
         float cx = this.bodyX + (i % cols) * (cellW + gap);
         float cy = gridTop + (i / cols) * (cellH + gap);
         Hit hit = new Hit(cx, cy, cellW, cellH, HIT_ITEM, id);
         boolean hov = hit.contains(mx, my);
         boolean hasD = skinKey.equals(st.diamondArmorSkin);
         boolean hasN = skinKey.equals(st.netheriteArmorSkin);
         boolean sel = switch (this.armorTargetMode) {
            case 1 -> hasD;
            case 2 -> hasN;
            default -> hasD || hasN;
         };
         float lift = this.hoverAnims.get("armor:" + this.armorMat + ":" + id, hov ? 1.0F : 0.0F, 16.0F) * 2.0F;
         p.drawCard(matrix, cx, cy - lift, cellW, cellH, sel, hov);
         this.drawMatBadges(matrix, cx, cy - lift, cellW, hasD, hasN);
         this.drawArmorMannequin(matrix, mat, id, cx + cellW * 0.5F, cy - lift + 9.0F, (cellH - 30.0F) / 30.0F, this.armorBack);
         lblFont.drawCenteredInRow(matrix, "Комплект #" + id, cx, cy - lift + cellH - 17.0F, cellW, 13.0F, sel ? p.accent : p.textSecondary);
         this.hits.add(hit);
         this.drawFavStar(matrix, p, cx, cy - lift, id, this.favKey(this.activeTab, id), hov, mx, my);
      }

      this.renderPager(matrix, p, mx, my, page, totalPages);
   }

   private void drawArmorMannequin(Object matrix, String mat, int id, float centerX, float topY, float s, boolean back) {
      Identifier l0 = StyleHubModelResolver.cachedId("armorview", "textures/" + mat + "_" + id + "_0.png");
      Identifier l1 = StyleHubModelResolver.cachedId("armorview", "textures/" + mat + "_" + id + "_1.png");
      float uHead = (back ? 24.0F : 8.0F) / 64.0F;
      float uBody = (back ? 32.0F : 20.0F) / 64.0F;
      float uArm = (back ? 52.0F : 44.0F) / 64.0F;
      float uLeg = (back ? 12.0F : 4.0F) / 64.0F;

      // Head
      GuiTextureRenderer.draw(matrix, l0, centerX - 4.0F * s, topY, 8.0F * s, 8.0F * s, uHead, 8.0F / 32.0F, uHead + 8.0F / 64.0F, 16.0F / 32.0F, 0xFFFFFFFF, 0.0F, FilterMode.NEAREST);
      // Chest
      GuiTextureRenderer.draw(matrix, l0, centerX - 4.0F * s, topY + 8.0F * s, 8.0F * s, 12.0F * s, uBody, 20.0F / 32.0F, uBody + 8.0F / 64.0F, 1.0F, 0xFFFFFFFF, 0.0F, FilterMode.NEAREST);
      // Arms
      GuiTextureRenderer.draw(matrix, l0, centerX - 8.0F * s, topY + 8.0F * s, 4.0F * s, 12.0F * s, uArm, 20.0F / 32.0F, uArm + 4.0F / 64.0F, 1.0F, 0xFFFFFFFF, 0.0F, FilterMode.NEAREST);
      GuiTextureRenderer.draw(matrix, l0, centerX + 4.0F * s, topY + 8.0F * s, 4.0F * s, 12.0F * s, uArm + 4.0F / 64.0F, 20.0F / 32.0F, uArm, 1.0F, 0xFFFFFFFF, 0.0F, FilterMode.NEAREST);
      // Leggings
      GuiTextureRenderer.draw(matrix, l1, centerX - 4.0F * s, topY + 20.0F * s, 4.0F * s, 10.0F * s, uLeg, 20.0F / 32.0F, uLeg + 4.0F / 64.0F, 30.0F / 32.0F, 0xFFFFFFFF, 0.0F, FilterMode.NEAREST);
      GuiTextureRenderer.draw(matrix, l1, centerX, topY + 20.0F * s, 4.0F * s, 10.0F * s, uLeg + 4.0F / 64.0F, 20.0F / 32.0F, uLeg, 30.0F / 32.0F, 0xFFFFFFFF, 0.0F, FilterMode.NEAREST);
      // Boots
      GuiTextureRenderer.draw(matrix, l0, centerX - 4.0F * s, topY + 20.0F * s, 4.0F * s, 11.0F * s, uLeg, 20.0F / 32.0F, uLeg + 4.0F / 64.0F, 31.0F / 32.0F, 0xFFFFFFFF, 0.0F, FilterMode.NEAREST);
      GuiTextureRenderer.draw(matrix, l0, centerX, topY + 20.0F * s, 4.0F * s, 11.0F * s, uLeg + 4.0F / 64.0F, 20.0F / 32.0F, uLeg, 31.0F / 32.0F, 0xFFFFFFFF, 0.0F, FilterMode.NEAREST);
   }

   private void renderInventoryTab(Object matrix, UiPalette p, double mx, double my) {
      float y = this.bodyY;
      float h = 22.0F;
      FontRenderer font = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      String[] subs = new String[]{"Скины (63)", "Клики (17)", "Свеч. (9)"};
      float sx = this.bodyX;
      for (int i = 0; i < subs.length; i++) {
         float sw = font.getStringWidth(subs[i]) + 16.0F;
         Hit hit = new Hit(sx, y, sw, h, HIT_SUBTAB, i);
         p.drawControl(matrix, sx, y, sw, h, 6.0F, this.invSubTab == i);
         font.drawCenteredInRow(matrix, subs[i], sx, y, sw, h, this.invSubTab == i ? p.accent : p.textSecondary);
         this.hits.add(hit);
         sx += sw + 5.0F;
      }
      this.renderActionButtons(matrix, p, mx, my, y, h, this.invSubTab != 0, true);

      StyleHubState st = StyleHubState.get();
      boolean fOn = this.favOnly[this.activeTab];
      if (this.invSubTab == 0) {
         List<Integer> visible = new ArrayList<>();
         for (int i = 0; i < StyleHubCatalog.INVENTORIES.length; i++) {
            if (!fOn || st.isFavorite(this.favKey(this.activeTab, i))) {
               visible.add(i);
            }
         }
         float gap = 8.0F;
         float gridTop = this.bodyY + 32.0F;
         float gridH = this.bodyH - 64.0F;
         if (visible.isEmpty()) {
            this.renderEmptyFavorites(matrix, p, gridTop, gridH);
            return;
         }

         int cols = 4;
         int rows = 3;
         int perPage = cols * rows;
         int totalPages = Math.max(1, (visible.size() + perPage - 1) / perPage);
         int page = Math.clamp(this.pages[this.activeTab], 0, totalPages - 1);
         this.pages[this.activeTab] = page;

         float cellW = (this.bodyW - gap * (cols - 1)) / cols;
         float cellH = (gridH - gap * (rows - 1)) / rows;
         int selected = st.inventoryPick;
         FontRenderer lblFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);

         int start = page * perPage;
         for (int i = 0; i < perPage && start + i < visible.size(); i++) {
            int idx = visible.get(start + i);
            float cx = this.bodyX + (i % cols) * (cellW + gap);
            float cy = gridTop + (i / cols) * (cellH + gap);
            Hit hit = new Hit(cx, cy, cellW, cellH, HIT_ITEM, idx);
            boolean hov = hit.contains(mx, my);
            boolean sel = idx == selected;
            p.drawCard(matrix, cx, cy, cellW, cellH, sel, hov);
            int frame = StyleHubModelResolver.currentInventoryFrame(idx);
            Identifier tex = StyleHubModelResolver.inventoryFrameTexture(idx, frame);
            GuiTextureRenderer.draw(matrix, tex, cx + 6.0F, cy + 5.0F, cellW - 12.0F, cellH - 22.0F, 0.0F, 0.0F, 176.0F / 256.0F, 166.0F / 256.0F, 0xFFFFFFFF, 4.0F, FilterMode.LINEAR);
            lblFont.drawStringWithScroll(matrix, "Инв. " + StyleHubCatalog.INVENTORIES[idx], cx + 8.0F, cy + cellH - 14.0F, cellW - 16.0F, sel ? p.accent : p.textSecondary);
            this.hits.add(hit);
            this.drawFavStar(matrix, p, cx, cy, idx, this.favKey(this.activeTab, idx), hov, mx, my);
         }
         this.renderPager(matrix, p, mx, my, page, totalPages);
      } else {
         String[] list = this.invSubTab == 1 ? StyleHubCatalog.CLICK_SOUNDS : StyleHubCatalog.GLOW_MODES;
         int selected = this.invSubTab == 1 ? st.clickSoundPick : st.glowPick;
         List<Integer> visible = new ArrayList<>();
         for (int i = 0; i < list.length; i++) {
            if (!fOn || st.isFavorite(this.favKey(this.activeTab, i))) {
               visible.add(i);
            }
         }
         float gridTop = this.bodyY + 34.0F;
         if (visible.isEmpty()) {
            this.renderEmptyFavorites(matrix, p, gridTop, this.bodyH - 40.0F);
            return;
         }
         int cols = 3;
         int rows = 6;
         float gap = 7.0F;
         float cellW = (this.bodyW - gap * (cols - 1)) / cols;
         float cellH = 34.0F;
         FontRenderer lblFont = Fonts.getSize(13, Fonts.Type.INTER_BOLD);
         for (int i = 0; i < visible.size() && i < cols * rows; i++) {
            int idx = visible.get(i);
            float cx = this.bodyX + (i % cols) * (cellW + gap);
            float cy = gridTop + (i / cols) * (cellH + gap);
            Hit hit = new Hit(cx, cy, cellW, cellH, HIT_ITEM, idx);
            boolean hov = hit.contains(mx, my);
            boolean sel = idx == selected;
            p.drawCard(matrix, cx, cy, cellW, cellH, sel, hov);
            lblFont.drawCenteredInRow(matrix, list[idx], cx + 14.0F, cy, cellW - 22.0F, cellH, sel ? p.accent : p.textPrimary);
            this.hits.add(hit);
            this.drawFavStar(matrix, p, cx, cy, idx, this.favKey(this.activeTab, idx), hov, mx, my);
         }
      }
   }

   private void renderSkyTab(Object matrix, UiPalette p, double mx, double my) {
      this.renderTopToolbar(matrix, p, mx, my, "Небо (24)", true, false, true);
      StyleHubState st = StyleHubState.get();
      boolean fOn = this.favOnly[this.activeTab];
      List<StyleHubCatalog.SkyEntry> visible = new ArrayList<>();
      for (StyleHubCatalog.SkyEntry sk : StyleHubCatalog.SKIES) {
         if (!fOn || st.isFavorite(this.favKey(this.activeTab, sk.id()))) {
            visible.add(sk);
         }
      }

      float gap = 8.0F;
      float gridTop = this.bodyY + 32.0F;
      float gridH = this.bodyH - 64.0F;
      if (visible.isEmpty()) {
         this.renderEmptyFavorites(matrix, p, gridTop, gridH);
         return;
      }

      int cols = 4;
      int rows = 3;
      int perPage = cols * rows;
      int totalPages = Math.max(1, (visible.size() + perPage - 1) / perPage);
      int page = Math.clamp(this.pages[this.activeTab], 0, totalPages - 1);
      this.pages[this.activeTab] = page;

      float cellW = (this.bodyW - gap * (cols - 1)) / cols;
      float cellH = (gridH - gap * (rows - 1)) / rows;
      int selectedSky = st.skyId;
      FontRenderer lblFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);

      int start = page * perPage;
      for (int i = 0; i < perPage && start + i < visible.size(); i++) {
         StyleHubCatalog.SkyEntry sk = visible.get(start + i);
         float cx = this.bodyX + (i % cols) * (cellW + gap);
         float cy = gridTop + (i / cols) * (cellH + gap);
         Hit hit = new Hit(cx, cy, cellW, cellH, HIT_ITEM, sk.id());
         boolean hov = hit.contains(mx, my);
         boolean sel = sk.id() == selectedSky;
         p.drawCard(matrix, cx, cy, cellW, cellH, sel, hov);
         GuiTextureRenderer.draw(matrix, sk.preview(), cx + 5.0F, cy + 5.0F, cellW - 10.0F, cellH - 22.0F, 0.0F, 0.0F, 1.0F, 1.0F, 0xFFFFFFFF, 5.0F, FilterMode.LINEAR);
         lblFont.drawStringWithScroll(matrix, sk.name(), cx + 7.0F, cy + cellH - 14.0F, cellW - 14.0F, sel ? p.accent : p.textSecondary);
         this.hits.add(hit);
         this.drawFavStar(matrix, p, cx, cy, sk.id(), this.favKey(this.activeTab, sk.id()), hov, mx, my);
      }

      this.renderPager(matrix, p, mx, my, page, totalPages);
   }

   private void renderPresetsTab(Object matrix, UiPalette p, double mx, double my) {
      float barY = this.bodyY;
      float barH = 24.0F;
      float saveW = 100.0F;
      float inputW = this.bodyW - saveW - 8.0F;
      Hit inputHit = new Hit(this.bodyX, barY, inputW, barH, HIT_PRESET_INPUT, 0);
      p.drawControl(matrix, inputHit.x, inputHit.y, inputHit.w, inputHit.h, 7.0F, this.presetInputFocused);
      FontRenderer inputFont = Fonts.getSize(12, Fonts.Type.INTER_DEFAULT);
      boolean showCursor = this.presetInputFocused && (System.currentTimeMillis() / 500L) % 2L == 0L;
      String display = this.presetNameInput.isEmpty() && !this.presetInputFocused
         ? "Название пресета..."
         : (this.presetNameInput + (showCursor ? "|" : ""));
      inputFont.drawLeftInRow(matrix, display, inputHit.x + 10.0F, inputHit.y, barH, this.presetNameInput.isEmpty() && !this.presetInputFocused ? p.textMuted : p.textPrimary);
      this.hits.add(inputHit);

      float saveX = this.bodyX + inputW + 8.0F;
      Hit saveHit = new Hit(saveX, barY, saveW, barH, HIT_PRESET_SAVE, 0);
      boolean saveHov = saveHit.contains(mx, my);
      p.drawControl(matrix, saveHit.x, saveHit.y, saveHit.w, saveHit.h, 7.0F, true);
      FontRenderer btnFont = Fonts.getSize(12, Fonts.Type.INTER_BOLD);
      btnFont.drawCenteredInRow(matrix, "+ Сохранить", saveHit.x, saveHit.y, saveHit.w, saveHit.h, saveHov ? p.accent : p.textPrimary);
      this.hits.add(saveHit);

      StyleHubState st = StyleHubState.get();
      List<StyleHubState.Preset> list = st.presets;
      float gridTop = barY + 34.0F;
      float gridH = this.bodyH - 64.0F;
      if (list.isEmpty()) {
         FontRenderer emptyFont = Fonts.getSize(13, Fonts.Type.INTER_BOLD);
         emptyFont.drawCenteredInRow(matrix, "Нет сохранённых пресетов · Введи имя и нажми «+ Сохранить»", this.bodyX, gridTop, this.bodyW, gridH, p.textMuted);
         return;
      }

      int cols = 2;
      int rows = 4;
      int perPage = cols * rows;
      int totalPages = Math.max(1, (list.size() + perPage - 1) / perPage);
      int page = Math.clamp(this.pages[this.activeTab], 0, totalPages - 1);
      this.pages[this.activeTab] = page;

      float gapX = 8.0F;
      float gapY = 8.0F;
      float cellW = (this.bodyW - gapX) / cols;
      float cellH = (gridH - gapY * (rows - 1)) / rows;
      FontRenderer titleFont = Fonts.getSize(13, Fonts.Type.INTER_BOLD);
      FontRenderer subFont = Fonts.getSize(10, Fonts.Type.INTER_DEFAULT);
      FontRenderer actionFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);

      int start = page * perPage;
      for (int i = 0; i < perPage && start + i < list.size(); i++) {
         int idx = start + i;
         StyleHubState.Preset pr = list.get(idx);
         float cx = this.bodyX + (i % cols) * (cellW + gapX);
         float cy = gridTop + (i / cols) * (cellH + gapY);
         Hit applyHit = new Hit(cx, cy, cellW, cellH, HIT_PRESET_APPLY, idx);
         boolean hov = applyHit.contains(mx, my);
         p.drawCard(matrix, cx, cy, cellW, cellH, false, hov);

         titleFont.drawStringWithScroll(matrix, pr.name, cx + 11.0F, cy + 12.0F, cellW - 96.0F, p.textPrimary);
         subFont.drawStringWithScroll(matrix, pr.summary(), cx + 11.0F, cy + cellH - 18.0F, cellW - 96.0F, p.textMuted);

         float delW = 24.0F;
         float updW = 44.0F;
         float btnY = cy + (cellH - 22.0F) * 0.5F;
         float delX = cx + cellW - 8.0F - delW;
         float updX = delX - 5.0F - updW;
         Hit updHit = new Hit(updX, btnY, updW, 22.0F, HIT_PRESET_UPDATE, idx);
         Hit delHit = new Hit(delX, btnY, delW, 22.0F, HIT_PRESET_DELETE, idx);
         p.drawControl(matrix, updHit.x, updHit.y, updHit.w, updHit.h, 6.0F, updHit.contains(mx, my));
         p.drawControl(matrix, delHit.x, delHit.y, delHit.w, delHit.h, 6.0F, delHit.contains(mx, my));
         actionFont.drawCenteredInRow(matrix, "Обн.", updHit.x, updHit.y, updHit.w, updHit.h, updHit.contains(mx, my) ? p.accent : p.textSecondary);
         actionFont.drawCenteredInRow(matrix, "×", delHit.x, delHit.y, delHit.w, delHit.h, delHit.contains(mx, my) ? 0xFFF87171 : p.textSecondary);

         this.hits.add(applyHit);
         this.hits.add(updHit);
         this.hits.add(delHit);
      }

      this.renderPager(matrix, p, mx, my, page, totalPages);
   }

   private void renderTopToolbar(Object matrix, UiPalette p, double mx, double my, String title, boolean showHint, boolean showApply, boolean showFavFilter) {
      FontRenderer titleFont = Fonts.getSize(14, Fonts.Type.INTER_BOLD);
      titleFont.drawLeftInRow(matrix, title, this.bodyX, this.bodyY, 22.0F, p.textPrimary);
      if (showHint) {
         FontRenderer hint = Fonts.getSize(10, Fonts.Type.INTER_DEFAULT);
         hint.drawLeftInRow(matrix, "Применяется мгновенно", this.bodyX + titleFont.getStringWidth(title) + 10.0F, this.bodyY, 22.0F, p.textMuted);
      }
      this.renderActionButtons(matrix, p, mx, my, this.bodyY, 22.0F, showApply, showFavFilter);
   }

   private void renderActionButtons(Object matrix, UiPalette p, double mx, double my, float y, float h, boolean showApply, boolean showFavFilter) {
      FontRenderer font = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      float curX = this.bodyX + this.bodyW;

      float rstW = 58.0F;
      curX -= rstW;
      Hit rst = new Hit(curX, y, rstW, h, HIT_RESET, 0);
      p.drawControl(matrix, rst.x, rst.y, rst.w, rst.h, 6.0F, rst.contains(mx, my));
      font.drawCenteredInRow(matrix, "Сброс", rst.x, rst.y, rst.w, rst.h, p.textSecondary);
      this.hits.add(rst);

      if (showApply) {
         float appW = 78.0F;
         curX -= 5.0F + appW;
         Hit app = new Hit(curX, y, appW, h, HIT_APPLY, 0);
         p.drawControl(matrix, app.x, app.y, app.w, app.h, 6.0F, true);
         font.drawCenteredInRow(matrix, StyleHubPackManager.isReloading() ? "Жди..." : "Применить", app.x, app.y, app.w, app.h, p.textPrimary);
         this.hits.add(app);
      }

      if (showFavFilter) {
         float favW = 62.0F;
         curX -= 5.0F + favW;
         boolean fOn = this.favOnly[this.activeTab];
         Hit fav = new Hit(curX, y, favW, h, HIT_FAV_FILTER, 0);
         p.drawControl(matrix, fav.x, fav.y, fav.w, fav.h, 6.0F, fOn);
         font.drawCenteredInRow(matrix, "★ Избр.", fav.x, fav.y, fav.w, fav.h, fOn ? 0xFFFFD166 : p.textSecondary);
         this.hits.add(fav);
      }
   }

   private void renderPager(Object matrix, UiPalette p, double mx, double my, int page, int totalPages) {
      float py = this.bodyY + this.bodyH - 22.0F;
      float midX = this.bodyX + this.bodyW * 0.5F;
      FontRenderer font = Fonts.getSize(12, Fonts.Type.INTER_BOLD);
      Hit prev = new Hit(midX - 58.0F, py, 24.0F, 20.0F, HIT_PAGE_PREV, 0);
      Hit next = new Hit(midX + 34.0F, py, 24.0F, 20.0F, HIT_PAGE_NEXT, 0);
      p.drawControl(matrix, prev.x, prev.y, prev.w, prev.h, 5.0F, prev.contains(mx, my));
      p.drawControl(matrix, next.x, next.y, next.w, next.h, 5.0F, next.contains(mx, my));
      font.drawCenteredInRow(matrix, "<", prev.x, prev.y, prev.w, prev.h, p.textPrimary);
      font.drawCenteredInRow(matrix, ">", next.x, next.y, next.w, next.h, p.textPrimary);
      font.drawCenteredInRow(matrix, (page + 1) + " / " + totalPages, midX - 32.0F, py, 64.0F, 20.0F, p.textSecondary);
      this.hits.add(prev);
      this.hits.add(next);
   }

   private void handleClick(double rawX, double rawY, int button) {
      if (button != 0 && button != 1) {
         return;
      }
      double[] local = this.toCanvas(rawX, rawY);
      double mx = local[0];
      double my = local[1];
      StyleHubState st = StyleHubState.get();

      if (button == 0) {
         this.presetInputFocused = false;
      }

      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (!h.contains(mx, my)) {
            continue;
         }
         if (button == 1) {
            if (h.kind == HIT_ITEM) {
               st.toggleFavorite(this.favKey(this.activeTab, h.payload));
               SoundManager.playSound(SoundManager.CLICK);
               return;
            }
            continue;
         }
         switch (h.kind) {
            case HIT_BACK -> {
               this.closeAnimated();
               return;
            }
            case HIT_TOGGLE -> {
               StyleHub mod = StyleHub.getInstance();
               if (mod != null) {
                  mod.switchState();
               }
               return;
            }
            case HIT_TAB -> {
               if (this.activeTab != h.payload) {
                  this.activeTab = h.payload;
                  this.tabSlide = 0.0F;
                  SoundManager.playSound(SoundManager.CHANGE_CATEGORY);
               }
               return;
            }
            case HIT_SUBTAB -> {
               if (this.activeTab == TAB_TALISMANS) {
                  this.taliSubTab = h.payload;
               } else if (this.activeTab == TAB_ARMOR) {
                  this.armorMat = h.payload;
               } else if (this.activeTab == TAB_INVENTORY) {
                  this.invSubTab = h.payload;
               }
               this.pages[this.activeTab] = 0;
               this.tabSlide = 0.0F;
               return;
            }
            case HIT_TYPE_CHIP -> {
               if (this.taliSubTab == 0) this.selectedTaliType = h.payload;
               else this.selectedSphereType = h.payload;
               return;
            }
            case HIT_ARMOR_VIEW -> {
               this.armorBack = !this.armorBack;
               return;
            }
            case HIT_PAGE_PREV -> {
               this.pages[this.activeTab] = Math.max(0, this.pages[this.activeTab] - 1);
               return;
            }
            case HIT_PAGE_NEXT -> {
               this.pages[this.activeTab]++;
               return;
            }
            case HIT_FAV -> {
               st.toggleFavorite(this.favKey(this.activeTab, h.payload));
               SoundManager.playSound(SoundManager.CLICK);
               return;
            }
            case HIT_FAV_FILTER -> {
               this.favOnly[this.activeTab] = !this.favOnly[this.activeTab];
               this.pages[this.activeTab] = 0;
               SoundManager.playSound(SoundManager.CLICK);
               return;
            }
            case HIT_TARGET_MODE -> {
               if (this.activeTab == TAB_SWORDS) {
                  this.swordTargetMode = h.payload;
               } else if (this.activeTab == TAB_ARMOR) {
                  this.armorTargetMode = h.payload;
               }
               SoundManager.playSound(SoundManager.CLICK);
               return;
            }
            case HIT_PRESET_INPUT -> {
               this.presetInputFocused = true;
               return;
            }
            case HIT_PRESET_SAVE -> {
               StyleHubState.Preset saved = st.saveCurrentAsPreset(this.presetNameInput);
               this.presetNameInput = "";
               this.presetInputFocused = false;
               this.pages[this.activeTab] = 0;
               this.showNotice("Сохранено: " + saved.name);
               SoundManager.playSound(SoundManager.TURN_ON);
               return;
            }
            case HIT_PRESET_APPLY -> {
               boolean packChanged = st.applyPreset(h.payload);
               if (packChanged) {
                  StyleHubPackManager.applyPacksAsync();
               }
               if (h.payload >= 0 && h.payload < st.presets.size()) {
                  this.showNotice("Применён: " + st.presets.get(h.payload).name);
               }
               SoundManager.playSound(SoundManager.TURN_ON);
               return;
            }
            case HIT_PRESET_UPDATE -> {
               st.overwritePreset(h.payload);
               if (h.payload >= 0 && h.payload < st.presets.size()) {
                  this.showNotice("Обновлён: " + st.presets.get(h.payload).name);
               }
               SoundManager.playSound(SoundManager.CLICK);
               return;
            }
            case HIT_PRESET_DELETE -> {
               st.deletePreset(h.payload);
               this.showNotice("Пресет удалён");
               SoundManager.playSound(SoundManager.CLICK);
               return;
            }
            case HIT_APPLY -> {
               StyleHubPackManager.applyPacksAsync();
               return;
            }
            case HIT_APPLY_ALL -> {
               if (this.taliSubTab == 0) {
                  String cur = st.getTalismanStyle(StyleHubCatalog.TalismanType.values()[this.selectedTaliType]);
                  st.applyTalismanStyleToAll(cur);
               } else {
                  String cur = st.getSphereStyle(StyleHubCatalog.SphereType.values()[this.selectedSphereType]);
                  st.applySphereStyleToAll(cur);
               }
               return;
            }
            case HIT_RESET -> {
               switch (this.activeTab) {
                  case TAB_SWORDS -> st.setSwordPickForTarget(this.swordTargetMode, -1);
                  case TAB_MACES -> { st.macePick = -1; st.saveAsync(); }
                  case TAB_APPLES -> { st.applePick = -1; st.saveAsync(); }
                  case TAB_TALISMANS -> {
                     if (this.taliSubTab == 0) st.applyTalismanStyleToAll(null);
                     else st.applySphereStyleToAll(null);
                  }
                  case TAB_ARMOR -> {
                     st.setArmorSkinForTarget(this.armorTargetMode, "");
                     StyleHubPackManager.applyPacksAsync();
                  }
                  case TAB_INVENTORY -> {
                     if (this.invSubTab == 0) { st.inventoryPick = -1; st.saveAsync(); }
                     else if (this.invSubTab == 1) { st.clickSoundPick = -1; st.saveAsync(); StyleHubPackManager.applyPacksAsync(); }
                     else { st.glowPick = -1; st.saveAsync(); StyleHubPackManager.applyPacksAsync(); }
                  }
                  case TAB_SKY -> { st.skyId = -1; st.saveAsync(); }
               }
               return;
            }
            case HIT_ITEM -> {
               switch (this.activeTab) {
                  case TAB_SWORDS -> st.setSwordPickForTarget(this.swordTargetMode, h.payload);
                  case TAB_MACES -> { st.macePick = st.macePick == h.payload ? -1 : h.payload; st.saveAsync(); }
                  case TAB_APPLES -> { st.applePick = st.applePick == h.payload ? -1 : h.payload; st.saveAsync(); }
                  case TAB_TALISMANS -> {
                     if (this.taliSubTab == 0) {
                        var t = StyleHubCatalog.TalismanType.values()[this.selectedTaliType];
                        String id = StyleHubCatalog.TALISMAN_STYLES.get(h.payload).id();
                        st.setTalismanStyle(t, id.equals(st.getTalismanStyle(t)) ? null : id);
                     } else {
                        var s = StyleHubCatalog.SphereType.values()[this.selectedSphereType];
                        String id = StyleHubCatalog.SPHERE_STYLES.get(h.payload).id();
                        st.setSphereStyle(s, id.equals(st.getSphereStyle(s)) ? null : id);
                     }
                  }
                  case TAB_ARMOR -> {
                     String matKey = (this.armorMat == 0 ? "diamond:" : "netherite:") + h.payload;
                     st.setArmorSkinForTarget(this.armorTargetMode, matKey);
                  }
                  case TAB_INVENTORY -> {
                     if (this.invSubTab == 0) st.inventoryPick = st.inventoryPick == h.payload ? -1 : h.payload;
                     else if (this.invSubTab == 1) st.clickSoundPick = st.clickSoundPick == h.payload ? -1 : h.payload;
                     else st.glowPick = st.glowPick == h.payload ? -1 : h.payload;
                     st.saveAsync();
                  }
                  case TAB_SKY -> { st.skyId = st.skyId == h.payload ? -1 : h.payload; st.saveAsync(); }
               }
               return;
            }
         }
      }
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
      this.handleClick(click.x(), click.y(), click.button());
      return true;
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
      if (vertical > 0.0) {
         this.pages[this.activeTab] = Math.max(0, this.pages[this.activeTab] - 1);
         return true;
      }
      if (vertical < 0.0) {
         this.pages[this.activeTab]++;
         return true;
      }
      return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
   }

   @Override
   public boolean charTyped(CharacterEvent charInput) {
      if (this.activeTab == TAB_PRESETS && this.presetInputFocused && charInput.isAllowedChatCharacter()) {
         String value = charInput.codepointAsString();
         if (!value.isEmpty() && this.presetNameInput.length() < 20) {
            this.presetNameInput += value;
         }
         return true;
      }
      return super.charTyped(charInput);
   }

   @Override
   public boolean keyPressed(KeyEvent keyInput) {
      int code = keyInput.input();
      if (this.activeTab == TAB_PRESETS && this.presetInputFocused) {
         if (code == GLFW.GLFW_KEY_ESCAPE) {
            this.presetInputFocused = false;
            return true;
         }
         if (code == GLFW.GLFW_KEY_BACKSPACE) {
            if (!this.presetNameInput.isEmpty()) {
               this.presetNameInput = this.presetNameInput.substring(0, this.presetNameInput.length() - 1);
            }
            return true;
         }
         if (code == GLFW.GLFW_KEY_ENTER || code == GLFW.GLFW_KEY_KP_ENTER) {
            StyleHubState.Preset saved = StyleHubState.get().saveCurrentAsPreset(this.presetNameInput);
            this.presetNameInput = "";
            this.presetInputFocused = false;
            this.pages[this.activeTab] = 0;
            this.showNotice("Сохранено: " + saved.name);
            SoundManager.playSound(SoundManager.TURN_ON);
            return true;
         }
         return true;
      }
      if (code == GLFW.GLFW_KEY_ESCAPE) {
         this.closeAnimated();
         return true;
      }
      return super.keyPressed(keyInput);
   }
}
