package dev.nevervisuals.implement.menu.studio;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.api.system.sound.SoundManager;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.render.compat.GuiMatrixCompat;
import dev.nevervisuals.base.util.render.compat.GuiRenderFlusher;
import dev.nevervisuals.base.util.render.cosmetics.PetWalker;
import dev.nevervisuals.core.Main;
import dev.nevervisuals.implement.features.modules.cosmetics.Cape;
import dev.nevervisuals.implement.features.modules.cosmetics.Halo;
import dev.nevervisuals.implement.features.modules.cosmetics.Hats;
import dev.nevervisuals.implement.features.modules.cosmetics.Pet;
import dev.nevervisuals.implement.features.modules.cosmetics.WeaponCharms;
import dev.nevervisuals.implement.features.modules.cosmetics.Wings;
import dev.nevervisuals.implement.features.modules.effects.HitBubbles;
import dev.nevervisuals.implement.features.modules.effects.HitParticles;
import dev.nevervisuals.implement.features.modules.effects.HitWaves;
import dev.nevervisuals.implement.features.modules.effects.JumpCircles;
import dev.nevervisuals.implement.features.modules.effects.KillEffect;
import dev.nevervisuals.implement.features.modules.effects.Souls;
import dev.nevervisuals.implement.features.modules.effects.Trails;
import dev.nevervisuals.implement.features.modules.visuals.TargetRender;
import dev.nevervisuals.implement.menu.studio.Studio3DStage.FocusMode;
import dev.nevervisuals.implement.menu.studio.Studio3DStage.PreviewWeapon;
import dev.nevervisuals.implement.menu.styled.SettingWidgets;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/**
 * Clean matte dark obsidian "Студия" screen for offline previewing & configuring
 * cosmetics (hats, wings, capes, halo, cubic pets, 1:1 weapon charms on real MC weapons, emotes)
 * and glowing visual effects. Properly scissored & scroll-clamped.
 */
public class NeverStudioScreen extends Screen implements QuickImports {
   private enum Tab {
      COSMETICS, VISUALS
   }

   private enum CosCategory {
      ALL("Все"),
      HATS("Шапки"),
      WINGS("Крылья"),
      CAPES("Плащи"),
      HALO("Нимб"),
      PETS("Питомцы"),
      CHARMS("Брелки"),
      EMOTES("Эмоции");

      final String label;
      CosCategory(String label) { this.label = label; }
   }

   private record StyleCard(CosCategory cat, String id, String label, int swatch) {
   }

   private record Hit(float x, float y, float w, float h, int kind, Object payload) {
      boolean contains(double mx, double my) {
         return mx >= this.x && mx <= this.x + this.w && my >= this.y && my <= this.y + this.h;
      }
   }

   private static final int HIT_BACK = 1;
   private static final int HIT_TAB_COS = 2;
   private static final int HIT_TAB_VIS = 3;
   private static final int HIT_RESET_CAM = 4;
   private static final int HIT_CAT = 5;
   private static final int HIT_CARD = 6;
   private static final int HIT_VIS_SELECT = 7;
   private static final int HIT_VIS_TOGGLE = 8;
   private static final int HIT_TEST_FX = 9;
   private static final int HIT_UNEQUIP = 10;
   private static final int HIT_WEAPON = 11;

   private final Screen parent;
   private final Studio3DStage stage = new Studio3DStage();
   private final SettingWidgets settingsWidgets = new SettingWidgets();
   private final List<Hit> hits = new ArrayList<>();
   private final List<StyleCard> allCards = new ArrayList<>();
   private final List<Module> visualModules = new ArrayList<>();

   private Tab activeTab = Tab.COSMETICS;
   private CosCategory activeCat = CosCategory.ALL;
   private Module selectedVisualModule = null;
   private String activeEmote = null;

   private float cardScroll = 0.0F;
   private float targetCardScroll = 0.0F;
   private float visListScroll = 0.0F;
   private float visListMaxScroll = 0.0F;
   private float settingsScroll = 0.0F;
   private float settingsMaxScroll = 0.0F;
   private boolean draggingCam = false;
   private long lastNanos = 0L;

   // Cached viewport bounds for scroll/drag/scissor routing
   private float screenH = 360.0F;
   private float leftPanelX, leftPanelY, leftPanelW, leftPanelH;
   private float settingsViewTop, settingsViewBottom;
   private float rightPanelX, rightPanelY, rightPanelW, rightPanelH;
   private float stripX, stripY, stripW, stripH;
   private float weaponBarY, weaponBarH;

   public NeverStudioScreen(Screen parent) {
      super(Component.literal("Studio"));
      this.parent = parent;
      this.buildCatalog();
      this.buildVisualList();
   }

   private void buildCatalog() {
      this.allCards.clear();
      Hats hats = Hats.getInstance();
      if (hats != null) {
         for (String st : hats.style.getList()) {
            this.allCards.add(new StyleCard(CosCategory.HATS, st, st, 0xFF60A5FA));
         }
      }
      Wings wings = Wings.getInstance();
      if (wings != null) {
         for (String st : wings.style.getList()) {
            int col = switch (st) {
               case "Ворон" -> 0xFF374151;
               case "Орёл" -> 0xFFB48A5A;
               case "Феникс" -> 0xFFDC6824;
               case "Дракон" -> 0xFF6B2A2A;
               default -> 0xFFE5EAF4;
            };
            this.allCards.add(new StyleCard(CosCategory.WINGS, st, st, col));
         }
      }
      Cape cape = Cape.getInstance();
      if (cape != null) {
         for (String st : cape.style.getList()) {
            this.allCards.add(new StyleCard(CosCategory.CAPES, st, st, 0xFF6366F1));
         }
      }
      Halo halo = Halo.getInstance();
      if (halo != null) {
         for (String st : halo.style.getList()) {
            this.allCards.add(new StyleCard(CosCategory.HALO, st, st, 0xFFFACC15));
         }
      }
      for (int i = 0; i < PetWalker.NAMES.length; i++) {
         int col = switch (i) {
            case 0 -> 0xFF9E98A2;
            case 1 -> 0xFF6B7387;
            case 2, 3 -> 0xFFE68C3A;
            case 4 -> 0xFFC7965A;
            default -> 0xFF968C80;
         };
         this.allCards.add(new StyleCard(CosCategory.PETS, PetWalker.NAMES[i], PetWalker.NAMES[i], col));
      }
      for (String ch : WeaponCharms.CHARM_NAMES) {
         int col = switch (ch) {
            case "Дракончик" -> 0xFF3ED69E;
            case "Лягушонок" -> 0xFF7BE048;
            case "Осьминожка" -> 0xFFEB4CA6;
            case "Клубничка" -> 0xFFE63946;
            case "Медвежонок" -> 0xFF8D5524;
            case "Онигири" -> 0xFFF4F6FA;
            case "Слаймик" -> 0xFF76E852;
            case "Пряник" -> 0xFFBC7438;
            case "Ёлочный шар" -> 0xFFD92638;
            default -> 0xFF9E6B43;
         };
         this.allCards.add(new StyleCard(CosCategory.CHARMS, ch, ch, col));
      }
      // Load ALL real bundled & custom emotes from EmoteRegistry (popular first!)
      java.util.Set<String> popular = java.util.Set.of(
         "wave_your_hand", "dance", "dance1", "dance2", "backflip", "dab", "clap",
         "floss", "sit", "sit_down_like_a_boss", "salute", "facepalm", "t_pose", "think", "yes", "hello"
      );
      java.util.List<dev.nevervisuals.implement.features.modules.cosmetics.emotion.EmoteRegistry.EmoteEntry> allEmotes =
         new java.util.ArrayList<>(dev.nevervisuals.implement.features.modules.cosmetics.emotion.EmoteRegistry.getAll());
      allEmotes.sort((a, b) -> {
         boolean pa = popular.contains(a.id());
         boolean pb = popular.contains(b.id());
         if (pa != pb) return pa ? -1 : 1;
         return a.name().compareToIgnoreCase(b.name());
      });
      for (dev.nevervisuals.implement.features.modules.cosmetics.emotion.EmoteRegistry.EmoteEntry em : allEmotes) {
         String label = em.name().replaceAll("\\s*\\([^)]*\\)\\s*", " ").trim();
         if (label.isEmpty()) label = em.id();
         this.allCards.add(new StyleCard(CosCategory.EMOTES, em.id(), label, em.custom() ? 0xFF38BDF8 : 0xFFF472B6));
      }
   }

   private void buildVisualList() {
      this.visualModules.clear();
      addIfPresent(TargetRender.getInstance());
      addIfPresent(KillEffect.getInstance());
      addIfPresent(HitParticles.getInstance());
      addIfPresent(JumpCircles.getInstance());
      addIfPresent(Trails.getInstance());
      addIfPresent(HitBubbles.getInstance());
      addIfPresent(HitWaves.getInstance());
      addIfPresent(Souls.getInstance());
      addIfPresent(Hats.getInstance());
      addIfPresent(Halo.getInstance());
      addIfPresent(Wings.getInstance());
      addIfPresent(dev.nevervisuals.implement.features.modules.cosmetics.BackItems.getInstance());
      addIfPresent(Cape.getInstance());
      addIfPresent(Pet.getInstance());
      addIfPresent(WeaponCharms.getInstance());
      if (!this.visualModules.isEmpty()) {
         this.selectedVisualModule = this.visualModules.getFirst();
      }
   }

   private void addIfPresent(Module m) {
      if (m != null) {
         this.visualModules.add(m);
      }
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public void renderBackground(GuiGraphics context, int mouseX, int mouseY, float delta) {
   }

   @Override
   public void onClose() {
      try {
         if (Main.getInstance() != null && Main.getInstance().getConfigManager() != null) {
            Main.getInstance().getConfigManager().saveCurrentConfig();
         }
      } catch (Throwable ignored) {
      }
      if (mc != null) {
         mc.setScreen(this.parent);
      }
   }

   private void updateCameraFocus() {
      if (this.activeTab == Tab.COSMETICS) {
         this.stage.setFocusMode(this.activeCat == CosCategory.CHARMS ? FocusMode.CHARM_CLOSEUP : FocusMode.CHARACTER);
      } else {
         Module m = this.selectedVisualModule;
         boolean combat = m instanceof TargetRender || m instanceof KillEffect || m instanceof HitParticles
            || m instanceof HitBubbles || m instanceof HitWaves || m instanceof Souls;
         this.stage.setFocusMode(combat ? FocusMode.COMBAT_DUEL : FocusMode.CHARACTER);
      }
   }

   @Override
   public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
      Fonts.init();
      ((GuiRenderFlusher)mc.gameRenderer).never$flushExtractedGui();

      long now = System.nanoTime();
      float dt = this.lastNanos == 0L ? 0.016F : Mth.clamp((now - this.lastNanos) * 1.0E-9F, 0.001F, 0.05F);
      this.lastNanos = now;

      float sw = Math.max(1.0F, window.getGuiScaledWidth());
      float sh = Math.max(1.0F, window.getGuiScaledHeight());
      this.screenH = sh;
      UiPalette pal = UiPalette.current();

      Object matrix = context.pose();
      rectangle.render(ShapeProperties.create(matrix, 0, 0, sw, sh).color(0xFF0A0A0E, 0xFF0A0A0E, 0xFF101119, 0xFF101119).build());
      ((GuiRenderFlusher)mc.gameRenderer).never$flushExtractedGui();

      this.updateCameraFocus();
      this.stage.render(sw, sh, dt, pal.accent, this.selectedVisualModule, this.activeTab == Tab.VISUALS);

      this.cardScroll += (this.targetCardScroll - this.cardScroll) * (1.0F - (float)Math.exp(-dt * 12.0F));

      this.hits.clear();
      this.settingsWidgets.resetHitAreas();

      this.renderTopBar(matrix, sw, pal);

      if (this.activeTab == Tab.COSMETICS) {
         this.renderCosmeticsUI(matrix, sw, sh, pal, mouseX, mouseY);
      } else {
         this.renderVisualsUI(matrix, sw, sh, pal, mouseX, mouseY);
      }

      FontRenderer hint = Fonts.getSize(9, Fonts.Type.INTER_DEFAULT);
      hint.drawCenteredInRow(matrix, "ЛКМ/ПКМ: вращать  •  Колесо: приблизить", sw * 0.5F - 120.0F, sh - 13.0F, 240.0F, 10.0F, 0x66FFFFFF);

      super.render(context, mouseX, mouseY, delta);
   }

   private void renderTopBar(Object matrix, float sw, UiPalette pal) {
      FontRenderer f = Fonts.getSize(11, Fonts.Type.INTER_BOLD);

      float bx = 12.0F, by = 10.0F, bw = 64.0F, bh = 22.0F;
      drawMattePanel(matrix, bx, by, bw, bh, 7.0F);
      f.drawCenteredInRow(matrix, "← Назад", bx, by, bw, bh, 0xFFEAEAF0);
      this.hits.add(new Hit(bx, by, bw, bh, HIT_BACK, null));

      float tw = 192.0F, th = 24.0F, tx = (sw - tw) * 0.5F, ty = 9.0F;
      drawMattePanel(matrix, tx, ty, tw, th, 8.0F);
      float hw = (tw - 6.0F) * 0.5F;
      boolean cosOn = this.activeTab == Tab.COSMETICS;
      if (cosOn) {
         rectangle.render(ShapeProperties.create(matrix, tx + 3.0F, ty + 3.0F, hw, th - 6.0F).round(5.5F).color(pal.accent).build());
      }
      f.drawCenteredInRow(matrix, "Косметика", tx + 3.0F, ty + 3.0F, hw, th - 6.0F, cosOn ? UiPalette.contrastText(pal.accent) : 0xFFA4A4B2);
      this.hits.add(new Hit(tx + 3.0F, ty + 3.0F, hw, th - 6.0F, HIT_TAB_COS, null));

      boolean visOn = this.activeTab == Tab.VISUALS;
      float vx = tx + 3.0F + hw;
      if (visOn) {
         rectangle.render(ShapeProperties.create(matrix, vx, ty + 3.0F, hw, th - 6.0F).round(5.5F).color(pal.accent).build());
      }
      f.drawCenteredInRow(matrix, "Визуалы", vx, ty + 3.0F, hw, th - 6.0F, visOn ? UiPalette.contrastText(pal.accent) : 0xFFA4A4B2);
      this.hits.add(new Hit(vx, ty + 3.0F, hw, th - 6.0F, HIT_TAB_VIS, null));

      float rw = 82.0F, rh = 22.0F, rx = sw - rw - 12.0F, ry = 10.0F;
      drawMattePanel(matrix, rx, ry, rw, rh, 7.0F);
      f.drawCenteredInRow(matrix, "Сброс камеры", rx, ry, rw, rh, 0xFFC5C5D2);
      this.hits.add(new Hit(rx, ry, rw, rh, HIT_RESET_CAM, null));
   }

   private void renderCosmeticsUI(Object matrix, float sw, float sh, UiPalette pal, int mouseX, int mouseY) {
      FontRenderer titleFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      FontRenderer smallFont = Fonts.getSize(9, Fonts.Type.INTER_DEFAULT);
      FontRenderer catFont = Fonts.getSize(10, Fonts.Type.INTER_BOLD);

      // Bottom category bar
      CosCategory[] cats = CosCategory.values();
      float barH = 22.0F;
      float barY = sh - 38.0F;
      float gap = 3.0F;
      float barW = 8.0F;
      float[] catWs = new float[cats.length];
      for (int i = 0; i < cats.length; i++) {
         catWs[i] = Math.max(42.0F, catFont.getStringWidth(cats[i].label) + 14.0F);
         barW += catWs[i] + (i > 0 ? gap : 0.0F);
      }
      float barX = (sw - barW) * 0.5F;
      drawMattePanel(matrix, barX, barY, barW, barH, 7.5F);
      float cx = barX + 4.0F;
      for (int i = 0; i < cats.length; i++) {
         boolean active = this.activeCat == cats[i];
         if (active) {
            rectangle.render(ShapeProperties.create(matrix, cx, barY + 3.0F, catWs[i], barH - 6.0F).round(5.0F).color(pal.accent).build());
         }
         catFont.drawCenteredInRow(matrix, cats[i].label, cx, barY + 3.0F, catWs[i], barH - 6.0F, active ? UiPalette.contrastText(pal.accent) : 0xFF9C9CA8);
         this.hits.add(new Hit(cx, barY, catWs[i], barH, HIT_CAT, cats[i]));
         cx += catWs[i] + gap;
      }

      // Horizontal style card strip directly above category bar
      List<StyleCard> visible = new ArrayList<>();
      for (StyleCard c : this.allCards) {
         if (this.activeCat == CosCategory.ALL || c.cat == this.activeCat) {
            visible.add(c);
         }
      }
      this.stripW = Math.min(sw - 36.0F, 620.0F);
      this.stripH = 52.0F;
      this.stripX = (sw - this.stripW) * 0.5F;
      this.stripY = barY - this.stripH - 7.0F;
      float cardW = 76.0F;
      float cardGap = 6.0F;
      float totalStripContent = Math.max(0.0F, visible.size() * (cardW + cardGap) - cardGap);
      float maxScroll = Math.max(0.0F, totalStripContent - (this.stripW - 12.0F));
      this.targetCardScroll = Mth.clamp(this.targetCardScroll, 0.0F, maxScroll);
      this.cardScroll = Mth.clamp(this.cardScroll, 0.0F, maxScroll);

      drawMattePanel(matrix, this.stripX, this.stripY, this.stripW, this.stripH, 8.5F);
      float clipMinX = this.stripX + 4.0F;
      float clipMaxX = this.stripX + this.stripW - 4.0F;
      Main.getInstance().getScissorManager().push(GuiMatrixCompat.positionMatrix(matrix), clipMinX, this.stripY + 3.0F, this.stripW - 8.0F, this.stripH - 6.0F);
      try {
         float cardX = this.stripX + 6.0F - this.cardScroll;
         for (StyleCard card : visible) {
            if (cardX + cardW >= clipMinX && cardX <= clipMaxX) {
               boolean equipped = this.isCardEquipped(card);
               float cy = this.stripY + 5.0F;
               float ch = this.stripH - 10.0F;
               rectangle.render(
                  ShapeProperties.create(matrix, cardX, cy, cardW, ch)
                     .round(6.0F)
                     .color(equipped ? ColorUtil.multAlpha(pal.accent, 0.24F) : 0x20FFFFFF)
                     .build()
               );
               rectangle.render(ShapeProperties.create(matrix, cardX + cardW * 0.5F - 6.0F, cy + 7.0F, 12.0F, 12.0F).round(4.0F).color(card.swatch).build());
               if (equipped) {
                  rectangle.render(ShapeProperties.create(matrix, cardX + cardW - 10.0F, cy + 5.0F, 5.0F, 5.0F).round(2.5F).color(pal.accent).build());
               }
               String lbl = card.label.length() > 11 ? card.label.substring(0, 10) + "…" : card.label;
               smallFont.drawCenteredInRow(matrix, lbl, cardX + 2.0F, cy + 23.0F, cardW - 4.0F, 14.0F, equipped ? 0xFFFFFFFF : 0xFFB8B8C6);
               float hx0 = Math.max(clipMinX, cardX);
               float hx1 = Math.min(clipMaxX, cardX + cardW);
               if (hx1 > hx0) {
                  this.hits.add(new Hit(hx0, cy, hx1 - hx0, ch, HIT_CARD, card));
               }
            }
            cardX += cardW + cardGap;
         }
      } finally {
         Main.getInstance().getScissorManager().pop();
      }

      // Compact weapon preview switcher directly above the charm strip
      if (this.activeCat == CosCategory.CHARMS) {
         PreviewWeapon[] weapons = PreviewWeapon.values();
         this.weaponBarH = 20.0F;
         this.weaponBarY = this.stripY - this.weaponBarH - 6.0F;
         float wGap = 3.0F;
         float totalW = 8.0F;
         float[] ws = new float[weapons.length];
         for (int i = 0; i < weapons.length; i++) {
            ws[i] = Math.max(44.0F, catFont.getStringWidth(weapons[i].label) + 14.0F);
            totalW += ws[i] + (i > 0 ? wGap : 0.0F);
         }
         float wx = (sw - totalW) * 0.5F;
         drawMattePanel(matrix, wx, this.weaponBarY, totalW, this.weaponBarH, 6.5F);
         float curX = wx + 4.0F;
         for (int i = 0; i < weapons.length; i++) {
            boolean active = this.stage.getPreviewWeapon() == weapons[i];
            if (active) {
               rectangle.render(ShapeProperties.create(matrix, curX, this.weaponBarY + 2.5F, ws[i], this.weaponBarH - 5.0F).round(4.5F).color(pal.accent).build());
            }
            catFont.drawCenteredInRow(matrix, weapons[i].label, curX, this.weaponBarY + 2.5F, ws[i], this.weaponBarH - 5.0F, active ? UiPalette.contrastText(pal.accent) : 0xFFA4A4B2);
            this.hits.add(new Hit(curX, this.weaponBarY, ws[i], this.weaponBarH, HIT_WEAPON, weapons[i]));
            curX += ws[i] + wGap;
         }
      } else {
         this.weaponBarH = 0.0F;
      }

      // Left quick-settings card for active cosmetic category (scissored & clamped)
      Module catMod = this.moduleForCategory(this.activeCat);
      if (catMod != null) {
         this.leftPanelX = 12.0F;
         this.leftPanelY = 44.0F;
         this.leftPanelW = Math.min(168.0F, sw * 0.27F);
         float bottomLimit = (this.weaponBarH > 0.0F ? this.weaponBarY : this.stripY) - 10.0F;
         this.leftPanelH = Math.max(96.0F, Math.min(220.0F, bottomLimit - this.leftPanelY));
         drawMattePanel(matrix, this.leftPanelX, this.leftPanelY, this.leftPanelW, this.leftPanelH, 8.5F);
         titleFont.drawLeftInRow(matrix, catMod.getVisibleName(), this.leftPanelX + 10.0F, this.leftPanelY + 4.0F, 18.0F, 0xFFF5F5F8);
         if (catMod.isEnabled()) {
            float uw = 42.0F, uh = 14.0F;
            float ux = this.leftPanelX + this.leftPanelW - uw - 8.0F;
            float uy = this.leftPanelY + 6.0F;
            rectangle.render(ShapeProperties.create(matrix, ux, uy, uw, uh).round(4.0F).color(0x30FFFFFF).build());
            smallFont.drawCenteredInRow(matrix, "Снять", ux, uy, uw, uh, 0xFFEAEAF0);
            this.hits.add(new Hit(ux, uy, uw, uh, HIT_UNEQUIP, catMod));
         }
         this.renderScissoredSettings(matrix, catMod, this.leftPanelY + 26.0F, this.leftPanelY + this.leftPanelH - 6.0F, pal, mouseX, mouseY);
      } else {
         this.leftPanelW = 0.0F;
         this.settingsViewTop = 0.0F;
         this.settingsViewBottom = 0.0F;
      }
      this.rightPanelW = 0.0F;
   }

   private void renderVisualsUI(Object matrix, float sw, float sh, UiPalette pal, int mouseX, int mouseY) {
      FontRenderer titleFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      FontRenderer rowFont = Fonts.getSize(10, Fonts.Type.INTER_DEFAULT);
      FontRenderer btnFont = Fonts.getSize(10, Fonts.Type.INTER_BOLD);

      // Right module list panel (scissored & clamped)
      this.rightPanelW = Math.min(148.0F, sw * 0.25F);
      this.rightPanelX = sw - this.rightPanelW - 12.0F;
      this.rightPanelY = 44.0F;
      this.rightPanelH = sh - 72.0F;
      drawMattePanel(matrix, this.rightPanelX, this.rightPanelY, this.rightPanelW, this.rightPanelH, 8.5F);
      titleFont.drawLeftInRow(matrix, "Эффекты и косметика", this.rightPanelX + 10.0F, this.rightPanelY + 4.0F, 18.0F, 0xFFF5F5F8);

      float listTop = this.rightPanelY + 26.0F;
      float listBottom = this.rightPanelY + this.rightPanelH - 6.0F;
      float listH = Math.max(1.0F, listBottom - listTop);
      float rowH = 22.0F;
      float contentH = this.visualModules.size() * rowH;
      this.visListMaxScroll = Math.max(0.0F, contentH - listH);
      this.visListScroll = Mth.clamp(this.visListScroll, 0.0F, this.visListMaxScroll);

      Main.getInstance().getScissorManager().push(GuiMatrixCompat.positionMatrix(matrix), this.rightPanelX + 4.0F, listTop, this.rightPanelW - 8.0F, listH);
      try {
         float rowY = listTop - this.visListScroll;
         for (Module m : this.visualModules) {
            if (rowY + rowH >= listTop && rowY <= listBottom) {
               boolean sel = m == this.selectedVisualModule;
               rectangle.render(
                  ShapeProperties.create(matrix, this.rightPanelX + 6.0F, rowY, this.rightPanelW - 14.0F, rowH - 2.0F)
                     .round(5.0F)
                     .color(sel ? ColorUtil.multAlpha(pal.accent, 0.22F) : 0x16FFFFFF)
                     .build()
               );
               rowFont.drawStringWithScroll(matrix, m.getVisibleName(), this.rightPanelX + 12.0F, rowY + 5.5F, Math.max(20.0F, this.rightPanelW - 50.0F), sel ? 0xFFFFFFFF : 0xFFC5C5D2);

               float hy0 = Math.max(listTop, rowY);
               float hy1 = Math.min(listBottom, rowY + rowH - 2.0F);
               if (hy1 > hy0) {
                  this.hits.add(new Hit(this.rightPanelX + 6.0F, hy0, this.rightPanelW - 44.0F, hy1 - hy0, HIT_VIS_SELECT, m));
                  float swX = this.rightPanelX + this.rightPanelW - 36.0F;
                  this.hits.add(new Hit(swX - 4.0F, hy0, 34.0F, hy1 - hy0, HIT_VIS_TOGGLE, m));
               }
               float swX = this.rightPanelX + this.rightPanelW - 36.0F;
               pal.drawSwitchAnimated(matrix, swX, rowY + 3.5F, m.isEnabled() ? 1.0F : 0.0F);
            }
            rowY += rowH;
         }
      } finally {
         Main.getInstance().getScissorManager().pop();
      }
      drawScrollbar(matrix, this.rightPanelX + this.rightPanelW - 4.5F, listTop, listH, contentH, this.visListScroll, this.visListMaxScroll, pal.accent);

      // Left settings panel for selected visual module (scissored & clamped)
      this.leftPanelX = 12.0F;
      this.leftPanelY = 44.0F;
      this.leftPanelW = Math.min(168.0F, sw * 0.27F);
      this.leftPanelH = sh - 72.0F;
      drawMattePanel(matrix, this.leftPanelX, this.leftPanelY, this.leftPanelW, this.leftPanelH, 8.5F);
      if (this.selectedVisualModule != null) {
         titleFont.drawLeftInRow(matrix, this.selectedVisualModule.getVisibleName(), this.leftPanelX + 10.0F, this.leftPanelY + 4.0F, 18.0F, 0xFFF5F5F8);
         float testX = this.leftPanelX + 10.0F;
         float testY = this.leftPanelY + 25.0F;
         float testW = this.leftPanelW - 20.0F;
         float testH = 19.0F;
         rectangle.render(ShapeProperties.create(matrix, testX, testY, testW, testH).round(5.5F).color(pal.accent).build());
         btnFont.drawCenteredInRow(matrix, "Тест эффекта", testX, testY, testW, testH, UiPalette.contrastText(pal.accent));
         this.hits.add(new Hit(testX, testY, testW, testH, HIT_TEST_FX, this.selectedVisualModule));

         this.renderScissoredSettings(matrix, this.selectedVisualModule, testY + testH + 8.0F, this.leftPanelY + this.leftPanelH - 6.0F, pal, mouseX, mouseY);
      }
      this.stripW = 0.0F;
      this.weaponBarH = 0.0F;
   }

   private void renderScissoredSettings(Object matrix, Module mod, float viewTop, float viewBottom, UiPalette pal, int mouseX, int mouseY) {
      this.settingsViewTop = viewTop;
      this.settingsViewBottom = viewBottom;
      float viewH = Math.max(1.0F, viewBottom - viewTop);
      float innerW = this.leftPanelW - 18.0F;
      float contentH = this.settingsWidgets.measureSettingsHeight(mod.settings(), innerW);
      this.settingsMaxScroll = Math.max(0.0F, contentH - viewH + 4.0F);
      this.settingsScroll = Mth.clamp(this.settingsScroll, 0.0F, this.settingsMaxScroll);

      Main.getInstance().getScissorManager().push(GuiMatrixCompat.positionMatrix(matrix), this.leftPanelX + 4.0F, viewTop, this.leftPanelW - 8.0F, viewH);
      try {
         this.settingsWidgets.renderSettings(matrix, mod.settings(), this.leftPanelX + 8.0F, viewTop - this.settingsScroll, innerW, pal, mouseX, mouseY);
      } finally {
         Main.getInstance().getScissorManager().pop();
      }
      drawScrollbar(matrix, this.leftPanelX + this.leftPanelW - 4.5F, viewTop, viewH, contentH, this.settingsScroll, this.settingsMaxScroll, pal.accent);
   }

   private static void drawScrollbar(Object matrix, float x, float y, float viewH, float contentH, float scroll, float maxScroll, int accent) {
      if (maxScroll <= 1.0F || viewH <= 8.0F) {
         return;
      }
      rectangle.render(ShapeProperties.create(matrix, x, y, 2.0F, viewH).round(1.0F).color(0x1EFFFFFF).build());
      float thumbH = Math.max(16.0F, viewH * (viewH / Math.max(viewH, contentH)));
      float ratio = scroll / maxScroll;
      float thumbY = y + (viewH - thumbH) * ratio;
      rectangle.render(ShapeProperties.create(matrix, x, thumbY, 2.0F, thumbH).round(1.0F).color(ColorUtil.multAlpha(accent, 0.72F)).build());
   }

   private static void drawMattePanel(Object matrix, float x, float y, float w, float h, float r) {
      rectangle.render(
         ShapeProperties.create(matrix, x, y, w, h)
            .round(r)
            .thickness(0.65F)
            .outlineColor(0x18FFFFFF)
            .softness(0.35F)
            .color(0xDA111218)
            .build()
      );
   }

   private Module moduleForCategory(CosCategory cat) {
      return switch (cat) {
         case HATS -> Hats.getInstance();
         case WINGS -> Wings.getInstance();
         case CAPES -> Cape.getInstance();
         case HALO -> Halo.getInstance();
         case PETS -> Pet.getInstance();
         case CHARMS -> WeaponCharms.getInstance();
         default -> null;
      };
   }

   private boolean isCardEquipped(StyleCard card) {
      return switch (card.cat) {
         case HATS -> {
            Hats m = Hats.getInstance();
            yield m != null && m.isEnabled() && card.id.equals(m.style.getSelected());
         }
         case WINGS -> {
            Wings m = Wings.getInstance();
            yield m != null && m.isEnabled() && card.id.equals(m.style.getSelected());
         }
         case CAPES -> {
            Cape m = Cape.getInstance();
            yield m != null && m.isEnabled() && card.id.equals(m.style.getSelected());
         }
         case HALO -> {
            Halo m = Halo.getInstance();
            yield m != null && m.isEnabled() && card.id.equals(m.style.getSelected());
         }
         case PETS -> {
            Pet m = Pet.getInstance();
            yield m != null && m.isEnabled() && card.id.equals(m.style.getSelected());
         }
         case CHARMS -> {
            WeaponCharms m = WeaponCharms.getInstance();
            yield m != null && m.isEnabled() && card.id.equals(m.charm.getSelected());
         }
         case EMOTES -> card.id.equals(this.activeEmote);
         default -> false;
      };
   }

   private void toggleCard(StyleCard card) {
      SoundManager.playSound(SoundManager.CLICK);
      switch (card.cat) {
         case HATS -> {
            Hats m = Hats.getInstance();
            if (m != null) {
               if (m.isEnabled() && card.id.equals(m.style.getSelected())) {
                  m.setState(false);
               } else {
                  m.style.setSelected(card.id);
                  m.setState(true);
               }
            }
         }
         case WINGS -> {
            Wings m = Wings.getInstance();
            if (m != null) {
               if (m.isEnabled() && card.id.equals(m.style.getSelected())) {
                  m.setState(false);
               } else {
                  m.style.setSelected(card.id);
                  m.setState(true);
               }
            }
         }
         case CAPES -> {
            Cape m = Cape.getInstance();
            if (m != null) {
               if (m.isEnabled() && card.id.equals(m.style.getSelected())) {
                  m.setState(false);
               } else {
                  m.style.setSelected(card.id);
                  m.setState(true);
               }
            }
         }
         case HALO -> {
            Halo m = Halo.getInstance();
            if (m != null) {
               if (m.isEnabled() && card.id.equals(m.style.getSelected())) {
                  m.setState(false);
               } else {
                  m.style.setSelected(card.id);
                  m.setState(true);
               }
            }
         }
         case PETS -> {
            Pet m = Pet.getInstance();
            if (m != null) {
               if (m.isEnabled() && card.id.equals(m.style.getSelected())) {
                  m.setState(false);
               } else {
                  m.style.setSelected(card.id);
                  m.setState(true);
               }
            }
         }
         case CHARMS -> {
            WeaponCharms m = WeaponCharms.getInstance();
            if (m != null) {
               if (m.isEnabled() && card.id.equals(m.charm.getSelected())) {
                  m.setState(false);
               } else {
                  m.charm.setSelected(card.id);
                  m.setState(true);
               }
            }
         }
         case EMOTES -> {
            this.activeEmote = card.id.equals(this.activeEmote) ? null : card.id;
            this.stage.setPreviewEmote(this.activeEmote);
         }
         default -> {}
      }
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
      double mx = click.x();
      double my = click.y();
      int button = click.button();

      // 1. Check fixed Studio buttons & card/list hits first so scrolled settings cannot steal clicks
      if (button == 0) {
         for (int i = this.hits.size() - 1; i >= 0; i--) {
            Hit h = this.hits.get(i);
            if (!h.contains(mx, my)) continue;
            switch (h.kind) {
               case HIT_BACK -> { this.onClose(); return true; }
               case HIT_TAB_COS -> { this.activeTab = Tab.COSMETICS; this.settingsScroll = 0.0F; this.settingsWidgets.clearTransientFocus(); SoundManager.playSound(SoundManager.CLICK); return true; }
               case HIT_TAB_VIS -> { this.activeTab = Tab.VISUALS; this.settingsScroll = 0.0F; this.settingsWidgets.clearTransientFocus(); SoundManager.playSound(SoundManager.CLICK); return true; }
               case HIT_RESET_CAM -> { this.stage.resetCamera(); return true; }
               case HIT_CAT -> {
                  this.activeCat = (CosCategory)h.payload;
                  this.targetCardScroll = 0.0F;
                  this.settingsScroll = 0.0F;
                  this.settingsWidgets.clearTransientFocus();
                  SoundManager.playSound(SoundManager.CLICK);
                  return true;
               }
               case HIT_CARD -> { this.toggleCard((StyleCard)h.payload); return true; }
               case HIT_WEAPON -> { this.stage.setPreviewWeapon((PreviewWeapon)h.payload); SoundManager.playSound(SoundManager.CLICK); return true; }
               case HIT_UNEQUIP -> { ((Module)h.payload).setState(false); SoundManager.playSound(SoundManager.CLICK); return true; }
               case HIT_VIS_SELECT -> { this.selectedVisualModule = (Module)h.payload; this.settingsScroll = 0.0F; this.settingsWidgets.clearTransientFocus(); return true; }
               case HIT_VIS_TOGGLE -> {
                  Module m = (Module)h.payload;
                  m.setState(!m.isEnabled());
                  this.selectedVisualModule = m;
                  this.stage.triggerEffect();
                  SoundManager.playSound(SoundManager.CLICK);
                  return true;
               }
               case HIT_TEST_FX -> {
                  Module m = (Module)h.payload;
                  m.setState(true);
                  this.stage.triggerEffect();
                  SoundManager.playSound(SoundManager.ENABLE_MODULE);
                  return true;
               }
               default -> {}
            }
         }
      }

      // 2. Route clicks inside the scissored settings viewport to SettingWidgets
      boolean inSettings = this.leftPanelW > 0
         && this.settingsViewBottom > this.settingsViewTop
         && mx >= this.leftPanelX && mx <= this.leftPanelX + this.leftPanelW
         && my >= this.settingsViewTop && my <= this.settingsViewBottom;
      if (inSettings && this.settingsWidgets.mouseClicked(mx, my, button)) {
         return true;
      }

      // 3. Orbit camera only when dragging outside UI panels with LMB/RMB
      if ((button == 0 || button == 1) && !this.isOverUiPanel(mx, my)) {
         this.draggingCam = true;
         return true;
      }
      return super.mouseClicked(click, doubleClick);
   }

   private boolean isOverUiPanel(double mx, double my) {
      if (my <= 40.0 || my >= this.screenH - 44.0) return true;
      if (this.leftPanelW > 0 && mx >= this.leftPanelX && mx <= this.leftPanelX + this.leftPanelW && my >= this.leftPanelY && my <= this.leftPanelY + this.leftPanelH) return true;
      if (this.rightPanelW > 0 && mx >= this.rightPanelX && mx <= this.rightPanelX + this.rightPanelW && my >= this.rightPanelY && my <= this.rightPanelY + this.rightPanelH) return true;
      if (this.stripW > 0 && mx >= this.stripX && mx <= this.stripX + this.stripW && my >= this.stripY && my <= this.stripY + this.stripH) return true;
      if (this.weaponBarH > 0 && my >= this.weaponBarY && my <= this.weaponBarY + this.weaponBarH) return true;
      return false;
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent click, double dx, double dy) {
      if (this.settingsWidgets.mouseDragged(click.x(), click.y())) {
         return true;
      }
      if (this.draggingCam) {
         this.stage.onDrag(dx, dy);
         return true;
      }
      return super.mouseDragged(click, dx, dy);
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent click) {
      this.draggingCam = false;
      this.settingsWidgets.mouseReleased();
      return super.mouseReleased(click);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double horiz, double vert) {
      if (this.stripW > 0 && mx >= this.stripX && mx <= this.stripX + this.stripW && my >= this.stripY && my <= this.stripY + this.stripH) {
         this.targetCardScroll -= (float)(vert * 36.0 + horiz * 24.0);
         return true;
      }
      if (this.rightPanelW > 0 && mx >= this.rightPanelX && mx <= this.rightPanelX + this.rightPanelW && my >= this.rightPanelY && my <= this.rightPanelY + this.rightPanelH) {
         this.visListScroll = Mth.clamp(this.visListScroll - (float)vert * 18.0F, 0.0F, this.visListMaxScroll);
         return true;
      }
      if (this.leftPanelW > 0 && mx >= this.leftPanelX && mx <= this.leftPanelX + this.leftPanelW && my >= this.leftPanelY && my <= this.leftPanelY + this.leftPanelH) {
         this.settingsScroll = Mth.clamp(this.settingsScroll - (float)vert * 18.0F, 0.0F, this.settingsMaxScroll);
         return true;
      }
      this.stage.onScroll(vert);
      return true;
   }

   @Override
   public boolean keyPressed(KeyEvent input) {
      if (this.settingsWidgets.keyPressed(input.input(), input.modifiers())) {
         return true;
      }
      if (input.input() == GLFW.GLFW_KEY_ESCAPE) {
         this.onClose();
         return true;
      }
      return super.keyPressed(input);
   }

   @Override
   public boolean charTyped(CharacterEvent input) {
      if (this.settingsWidgets.charTyped(input.codepointAsString().isEmpty() ? '\0' : input.codepointAsString().charAt(0))) {
         return true;
      }
      return super.charTyped(input);
   }
}
