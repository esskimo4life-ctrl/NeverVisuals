package dev.nevervisuals.implement.menu.title;

import com.mojang.blaze3d.textures.FilterMode;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.api.system.sound.SoundManager;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.render.compat.GuiTextureRenderer;
import dev.nevervisuals.implement.features.modules.client.AccountManager;
import dev.nevervisuals.implement.menu.styled.UiAnim;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

/**
 * Real 3D 7-biome "New" main menu with rotatable Minecraft character, 3D wolf pet,
 * planted sword, orbiting 3D armor/skulls, account switcher popup & persistent state.
 * StyleHub intentionally removed from nav list per user request.
 */
public final class NewMainMenuRenderer implements QuickImports {
   private static final DateTimeFormatter CLOCK_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
   private static final Identifier TEX_GLOW = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/glow.png");
   private static final Identifier AVATAR_DEFAULT = Identifier.fromNamespaceAndPath("nevervisuals", "textures/ui/avatars/0.png");
   private static final String URL_TELEGRAM = "https://t.me/NeverVisuais";
   private static final String URL_DISCORD = "https://discord.gg/Ut4s6p48bz";

   public enum Biome {
      WINTER("winter", "Зима", 0xFF101C36, 0xFF335280, 0xFFEAF3FC, 0xFF8AA8C7, 0xFF7DD3FC),
      SPRING("spring", "Весна", 0xFF2B6EC9, 0xFF9CD0FF, 0xFF56BD48, 0xFF33782E, 0xFFFFB7D5),
      SUMMER("summer", "Лето", 0xFF157BDA, 0xFF66CEFF, 0xFF47C74B, 0xFF2A7D33, 0xFFFFDF6B),
      AUTUMN("autumn", "Осень", 0xFF3E2040, 0xFFE07D42, 0xFFC77B35, 0xFF753E1A, 0xFFFFA94D),
      SPACE("space", "Космос", 0xFF050412, 0xFF201247, 0xFF352D4D, 0xFF1A1429, 0xFFA78BFA),
      UNDERWATER("underwater", "Под водой", 0xFF041C2E, 0xFF0E6082, 0xFF1E5A70, 0xFF0F3545, 0xFF38BDF8),
      VOLCANO("volcano", "Вулкан", 0xFF17070B, 0xFF6B1912, 0xFF2E2228, 0xFF161013, 0xFFFF5A1F);

      public final String id;
      public final String label;
      public final int skyTop;
      public final int skyBot;
      public final int hillTop;
      public final int hillBot;
      public final int accent;
      public final int particleCol;

      Biome(String id, String label, int skyTop, int skyBot, int hillTop, int hillBot, int accent) {
         this.id = id;
         this.label = label;
         this.skyTop = skyTop;
         this.skyBot = skyBot;
         this.hillTop = hillTop;
         this.hillBot = hillBot;
         this.accent = accent;
         this.particleCol = accent;
      }

      static Biome byId(String id) {
         if (id != null) {
            for (Biome b : values()) {
               if (b.id.equalsIgnoreCase(id.trim())) {
                  return b;
               }
            }
         }
         return WINTER;
      }
   }

   private record Hit(float x, float y, float w, float h, int kind, int index, String payload) {
      boolean contains(double mx, double my) {
         return mx >= this.x && mx <= this.x + this.w && my >= this.y && my <= this.y + this.h;
      }
   }

   private static final int HIT_NAV = 1;
   private static final int HIT_BIOME = 2;
   private static final int HIT_ACCOUNT_PILL = 3;
   private static final int HIT_ACCOUNT_SELECT = 4;
   private static final int HIT_ACCOUNT_INPUT = 5;
   private static final int HIT_ACCOUNT_ADD = 6;
   private static final int HIT_ACCOUNT_REMOVE = 7;
   private static final int HIT_SOCIAL = 8;

   private static final String[] NAV_LABELS = {
      "Одиночная игра", "Сетевая игра", "Настройки", "Выход"
   };
   private static final Identifier[] NAV_ICONS = {
      UiIcons.OUTLINE_SERVER, UiIcons.OUTLINE_MONITOR, UiIcons.FIGMA_GEAR, UiIcons.OUTLINE_CLOSE
   };

   // Persisted static state so ESC from subscreens never resets the 3D menu
   private static Biome sharedBiome = null;
   private static float sharedCharYaw = 0.0F;
   private static float sharedAnimTime = 0.0F;

   private float charYawVel = 0.0F;
   private boolean draggingChar = false;
   private double dragCharLastX = 0.0;
   private float parX = 0.0F;
   private float parY = 0.0F;

   private boolean accountOpen = false;
   private float accountAnim = 0.0F;
   private boolean accountInputFocused = false;
   private String accountInput = "";

   private final float[] navHover = new float[NAV_LABELS.length];
   private final float[] biomeHover = new float[Biome.values().length];
   private final List<Hit> hits = new ArrayList<>();
   private float stageCenterX;
   private float stageCenterY;
   private float stageHitR = 86.0F;
   private float uiScale = 1.0F;

   public NewMainMenuRenderer() {
      if (sharedBiome == null) {
         sharedBiome = Biome.byId(MainMenuStore.getNewBiome());
      }
   }

   public void render(GuiGraphics context, Screen host, float sw, float sh, float dt, int mouseX, int mouseY) {
      if (sharedBiome == null) {
         sharedBiome = Biome.byId(MainMenuStore.getNewBiome());
      }
      this.uiScale = Mth.clamp(sh / 360.0F, 0.78F, 1.32F);
      sharedAnimTime += dt;
      this.hits.clear();

      float targetParX = Mth.clamp((mouseX / sw) * 2.0F - 1.0F, -1.0F, 1.0F);
      float targetParY = Mth.clamp((mouseY / sh) * 2.0F - 1.0F, -1.0F, 1.0F);
      this.parX = UiAnim.approach(this.parX, targetParX, dt, 4.5F);
      this.parY = UiAnim.approach(this.parY, targetParY, dt, 4.5F);

      if (!this.draggingChar) {
         sharedCharYaw += this.charYawVel * dt;
         this.charYawVel *= (float)Math.pow(0.08, dt);
      }

      this.accountAnim = UiAnim.approach(this.accountAnim, this.accountOpen ? 1.0F : 0.0F, dt, 13.0F);

      Matrix3x2fStack stack = context.pose();
      UiPalette palette = UiPalette.current();
      Biome b = sharedBiome;

      // 1. Clean sky gradient backdrop + subtle horizon glow
      rectangle.render(ShapeProperties.create(stack, 0.0F, 0.0F, sw, sh).color(b.skyTop, b.skyTop, b.skyBot, b.skyBot).build());
      float glowSize = Math.min(sw, sh) * 0.95F;
      GuiTextureRenderer.draw(
         stack, TEX_GLOW,
         sw * 0.5F - glowSize * 0.5F - this.parX * 14.0F,
         sh * 0.36F - glowSize * 0.5F,
         glowSize, glowSize,
         0.0F, 0.0F, 1.0F, 1.0F,
         UiPalette.withAlpha(b.accent, 0.22F), 0.0F, FilterMode.LINEAR
      );

      // 2. TRUE 3D SCENE (curved voxel planet, mountain, trees/crystals, wolf, sword, orbiting 3D armor/skulls, textured 3D player model)
      this.stageCenterX = sw * 0.50F;
      this.stageCenterY = sh * 0.52F;
      this.stageHitR = 88.0F * this.uiScale;
      Menu3DSceneRenderer.render(sw, sh, b, sharedAnimTime, sharedCharYaw, this.parX, this.parY, palette.accent);

      // 3. Minimalist left navigation column (matching vid_2035_1.jpg, NO StyleHub)
      this.renderLeftNav(stack, palette, b, sw, sh, dt, mouseX, mouseY);

      // 4. Top-left Account Pill & inline switcher popup
      this.renderAccountWidget(stack, palette, mouseX, mouseY);

      // 5. Bottom Biome Dock + hover preview
      this.renderBiomeDock(stack, palette, sw, sh, dt, mouseX, mouseY);
   }

   private void renderLeftNav(Matrix3x2fStack stack, UiPalette p, Biome b, float sw, float sh, float dt, int mouseX, int mouseY) {
      float colX = 16.0F * this.uiScale;
      float btnW = 118.0F * this.uiScale;
      float btnH = 22.0F * this.uiScale;
      float gap = 5.0F * this.uiScale;
      float totalH = 28.0F * this.uiScale + NAV_LABELS.length * (btnH + gap);
      float startY = Math.max(46.0F, (sh - totalH) * 0.48F);

      // Brand wordmark
      UiPalette.drawIcon(stack, UiIcons.NEVER_LOGO, colX, startY, 15.0F * this.uiScale, 15.0F * this.uiScale, p.accent);
      FontRenderer brandF = Fonts.getSize(Math.max(12, Math.round(13.0F * this.uiScale)), Fonts.Type.SF_BOLD);
      brandF.drawLeftInRow(stack, UiIcons.BRAND, colX + 20.0F * this.uiScale, startY - 1.0F, 17.0F * this.uiScale, 0xFFF7F6FC);

      FontRenderer navF = Fonts.getSize(Math.max(10, Math.round(10.5F * this.uiScale)), Fonts.Type.SF_BOLD);
      float by = startY + 26.0F * this.uiScale;
      for (int i = 0; i < NAV_LABELS.length; i++) {
         Hit hit = new Hit(colX, by, btnW, btnH, HIT_NAV, i, null);
         boolean hov = !this.accountOpen && hit.contains(mouseX, mouseY);
         this.navHover[i] = UiAnim.approach(this.navHover[i], hov ? 1.0F : 0.0F, dt, 14.0F);
         float h = this.navHover[i];
         boolean isQuit = i == 3;
         int fill = UiPalette.lerp(0x9E0D0C14, isQuit ? 0xCC2C1318 : UiPalette.lerp(0xD91A1826, p.accent, 0.22F), h);
         int border = UiPalette.lerp(0x38FFFFFF, isQuit ? 0xFFEF4444 : UiPalette.withAlpha(p.accent, 0.80F), h);

         float slideX = h * 3.5F;
         rectangle.render(
            ShapeProperties.create(stack, colX + slideX, by, btnW, btnH)
               .round(7.0F)
               .thickness(0.7F)
               .outlineColor(border)
               .color(fill)
               .build()
         );
         int icCol = UiPalette.lerp(0xFFC4C1D4, isQuit ? 0xFFFF6B73 : p.accent, h);
         UiPalette.drawIcon(stack, NAV_ICONS[i], colX + slideX + 8.0F, by + (btnH - 9.5F) * 0.5F, 9.5F, 9.5F, icCol);
         navF.drawLeftInRow(stack, NAV_LABELS[i], colX + slideX + 23.0F, by, btnH, UiPalette.lerp(0xFFE6E4F0, 0xFFFFFFFF, h));
         this.hits.add(hit);
         by += btnH + gap;
      }

      // Subtle social mini-buttons under nav
      float sy = by + 4.0F;
      String[] sLabels = {"TG", "DC"};
      for (int i = 0; i < 2; i++) {
         float sx = colX + i * 26.0F;
         Hit shHit = new Hit(sx, sy, 22.0F, 16.0F, HIT_SOCIAL, i, null);
         boolean shov = !this.accountOpen && shHit.contains(mouseX, mouseY);
         rectangle.render(
            ShapeProperties.create(stack, sx, sy, 22.0F, 16.0F)
               .round(5.0F)
               .thickness(0.65F)
               .outlineColor(shov ? p.accent : 0x30FFFFFF)
               .color(shov ? 0xCC1E1C2B : 0x990D0C14)
               .build()
         );
         Fonts.getSize(8, Fonts.Type.SF_BOLD).drawCenteredInRow(stack, sLabels[i], sx, sy, 22.0F, 16.0F, shov ? 0xFFFFFFFF : 0xFFB8B5C8);
         this.hits.add(shHit);
      }
   }

   private void renderAccountWidget(Matrix3x2fStack stack, UiPalette p, int mouseX, int mouseY) {
      String user = mc.getUser() != null ? mc.getUser().getName() : "Player";
      FontRenderer uf = Fonts.getSize(10, Fonts.Type.SF_BOLD);
      float pillX = 12.0F;
      float pillY = 10.0F;
      float pillW = Math.max(82.0F, 28.0F + uf.getStringWidth(user) + 12.0F);
      float pillH = 22.0F;

      Hit pillHit = new Hit(pillX, pillY, pillW, pillH, HIT_ACCOUNT_PILL, 0, null);
      boolean hov = pillHit.contains(mouseX, mouseY);
      rectangle.render(
         ShapeProperties.create(stack, pillX, pillY, pillW, pillH)
            .round(8.0F)
            .thickness(0.75F)
            .outlineColor(this.accountOpen || hov ? UiPalette.withAlpha(p.accent, 0.72F) : 0x35FFFFFF)
            .color(0xD80E0D15)
            .build()
      );
      GuiTextureRenderer.draw(stack, AVATAR_DEFAULT, pillX + 4.0F, pillY + 3.5F, 15.0F, 15.0F, 0, 0, 1, 1, 0xFFFFFFFF, 4.5F, FilterMode.LINEAR);
      uf.drawLeftInRow(stack, user, pillX + 23.0F, pillY, pillH, 0xFFF4F3F8);
      this.hits.add(pillHit);

      if (this.accountAnim <= 0.01F) {
         return;
      }

      float ease = UiAnim.outCubic(this.accountAnim);
      List<AccountManager.AccountEntry> list = AccountManager.listAccounts();
      int maxShown = Math.min(5, list.size());
      float popW = 166.0F;
      float rowH = 19.0F;
      float popH = 44.0F + Math.max(1, maxShown) * rowH + 8.0F;
      float popX = pillX;
      float popY = pillY + pillH + 5.0F - (1.0F - ease) * 6.0F;

      MathUtil.setAlpha(ease, () -> {
         rectangle.render(
            ShapeProperties.create(stack, popX, popY, popW, popH)
               .round(9.0F)
               .thickness(0.8F)
               .outlineColor(p.windowOutline)
               .color(0xF5100F18)
               .build()
         );

         float inX = popX + 7.0F;
         float inY = popY + 8.0F;
         float btnW = 46.0F;
         float inW = popW - 14.0F - btnW - 5.0F;
         rectangle.render(
            ShapeProperties.create(stack, inX, inY, inW, 19.0F)
               .round(5.5F)
               .thickness(0.7F)
               .outlineColor(this.accountInputFocused ? p.accent : p.ctrlBorder)
               .color(p.ctrlBg)
               .build()
         );
         FontRenderer tf = Fonts.getSize(9, Fonts.Type.INTER_DEFAULT);
         String shown = this.accountInput.isEmpty() ? "Никнейм..." : this.accountInput + (this.accountInputFocused && (System.currentTimeMillis() / 500 % 2 == 0) ? "|" : "");
         tf.drawLeftInRow(stack, shown, inX + 6.0F, inY, 19.0F, this.accountInput.isEmpty() ? 0xFF727082 : 0xFFF4F3F8);
         this.hits.add(new Hit(inX, inY, inW, 19.0F, HIT_ACCOUNT_INPUT, 0, null));

         float addX = inX + inW + 5.0F;
         rectangle.render(ShapeProperties.create(stack, addX, inY, btnW, 19.0F).round(5.5F).color(p.accent).build());
         Fonts.getSize(9, Fonts.Type.SF_BOLD).drawCenteredInRow(stack, "+ Вход", addX, inY, btnW, 19.0F, UiPalette.contrastText(p.accent));
         this.hits.add(new Hit(addX, inY, btnW, 19.0F, HIT_ACCOUNT_ADD, 0, null));

         float ry = inY + 25.0F;
         rectangle.render(ShapeProperties.create(stack, popX + 7.0F, ry - 2.5F, popW - 14.0F, 0.6F).color(p.divider).build());
         if (list.isEmpty()) {
            tf.drawCenteredInRow(stack, "Нет сохранённых аккаунтов", popX, ry, popW, rowH, 0xFF727082);
         } else {
            for (int i = 0; i < maxShown; i++) {
               AccountManager.AccountEntry a = list.get(list.size() - 1 - i);
               boolean active = a.username().equalsIgnoreCase(user);
               Hit rowHit = new Hit(popX + 6.0F, ry, popW - 30.0F, rowH - 2.0F, HIT_ACCOUNT_SELECT, i, a.username());
               boolean rhov = rowHit.contains(mouseX, mouseY);
               if (active || rhov) {
                  rectangle.render(
                     ShapeProperties.create(stack, popX + 6.0F, ry, popW - 12.0F, rowH - 2.0F)
                        .round(5.0F)
                        .color(active ? UiPalette.withAlpha(p.accent, 0.20F) : 0xFF1C1A28)
                        .build()
                  );
               }
               uf.drawLeftInRow(stack, a.username(), popX + 12.0F, ry, rowH - 2.0F, active ? p.accent : 0xFFE6E4F0);
               this.hits.add(rowHit);

               float delX = popX + popW - 22.0F;
               Fonts.getSize(9, Fonts.Type.SF_BOLD).drawCenteredInRow(stack, "×", delX, ry, 14.0F, rowH - 2.0F, 0xFF8A879C);
               this.hits.add(new Hit(delX, ry, 14.0F, rowH - 2.0F, HIT_ACCOUNT_REMOVE, i, a.username()));
               ry += rowH;
            }
         }
      });
   }

   private void renderBiomeDock(Matrix3x2fStack stack, UiPalette p, float sw, float sh, float dt, int mouseX, int mouseY) {
      Biome[] all = Biome.values();
      FontRenderer bf = Fonts.getSize(9, Fonts.Type.SF_BOLD);
      float pad = 4.0F;
      float gap = 3.0F;
      float h = 22.0F;
      float[] ws = new float[all.length];
      float chipsW = 0.0F;
      for (int i = 0; i < all.length; i++) {
         ws[i] = bf.getStringWidth(all[i].label) + 14.0F;
         chipsW += ws[i] + (i > 0 ? gap : 0.0F);
      }
      String clock = LocalTime.now().format(CLOCK_FMT);
      float clockW = bf.getStringWidth(clock) + 12.0F;
      float totalW = pad * 2.0F + chipsW + 8.0F + clockW;
      float dx = (sw - totalW) * 0.5F;
      float dy = sh - h - 10.0F;

      rectangle.render(
         ShapeProperties.create(stack, dx, dy, totalW, h)
            .round(8.5F)
            .thickness(0.75F)
            .outlineColor(p.windowOutline)
            .color(0xDF0E0D15)
            .build()
      );

      float cx = dx + pad;
      for (int i = 0; i < all.length; i++) {
         Biome b = all[i];
         boolean active = b == sharedBiome;
         Hit hit = new Hit(cx, dy + 2.5F, ws[i], h - 5.0F, HIT_BIOME, i, b.id);
         boolean hov = !this.accountOpen && hit.contains(mouseX, mouseY);
         this.biomeHover[i] = UiAnim.approach(this.biomeHover[i], hov ? 1.0F : 0.0F, dt, 14.0F);

         if (active) {
            rectangle.render(
               ShapeProperties.create(stack, cx, dy + 2.5F, ws[i], h - 5.0F)
                  .round(6.0F)
                  .thickness(0.65F)
                  .outlineColor(UiPalette.withAlpha(b.accent, 0.78F))
                  .color(UiPalette.withAlpha(b.accent, 0.24F))
                  .build()
            );
         } else if (hov) {
            rectangle.render(ShapeProperties.create(stack, cx, dy + 2.5F, ws[i], h - 5.0F).round(6.0F).color(0xFF1F1D2C).build());
         }
         bf.drawCenteredInRow(stack, b.label, cx, dy + 2.5F, ws[i], h - 5.0F, active ? 0xFFFFFFFF : (hov ? 0xFFE6E4F0 : 0xFF938FA5));
         this.hits.add(hit);

         if (this.biomeHover[i] > 0.04F) {
            float ease = UiAnim.outCubic(this.biomeHover[i]);
            float pw = 76.0F;
            float ph = 40.0F;
            float px = Mth.clamp(cx + (ws[i] - pw) * 0.5F, 8.0F, sw - pw - 8.0F);
            float py = dy - ph - 8.0F + (1.0F - ease) * 5.0F;
            MathUtil.setAlpha(ease, () -> {
               rectangle.render(ShapeProperties.create(stack, px, py, pw, ph).round(7.0F).thickness(0.75F).outlineColor(UiPalette.withAlpha(b.accent, 0.65F)).color(b.skyTop, b.skyTop, b.skyBot, b.skyBot).build());
               rectangle.render(ShapeProperties.create(stack, px + 2.0F, py + ph * 0.58F, pw - 4.0F, ph * 0.39F).round(0.0F, 0.0F, 5.5F, 5.5F).color(b.hillTop, b.hillTop, b.hillBot, b.hillBot).build());
               bf.drawCenteredInRow(stack, b.label, px, py + ph - 13.0F, pw, 11.0F, 0xFFFFFFFF);
            });
         }
         cx += ws[i] + gap;
      }

      rectangle.render(ShapeProperties.create(stack, cx + 2.0F, dy + 5.0F, 0.7F, h - 10.0F).color(p.divider).build());
      bf.drawCenteredInRow(stack, clock, cx + 6.0F, dy, clockW, h, 0xFFC2BFCF);
   }

   public boolean mouseClicked(MouseButtonEvent click, Screen host) {
      if (click.button() != 0) {
         return false;
      }
      double mx = click.x();
      double my = click.y();
      this.accountInputFocused = false;

      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (!h.contains(mx, my)) {
            continue;
         }
         switch (h.kind) {
            case HIT_ACCOUNT_PILL -> {
               this.accountOpen = !this.accountOpen;
               SoundManager.playSound(SoundManager.CLICK);
               return true;
            }
            case HIT_ACCOUNT_INPUT -> {
               this.accountInputFocused = true;
               return true;
            }
            case HIT_ACCOUNT_ADD -> {
               if (!this.accountInput.isBlank()) {
                  AccountManager.loginOffline(this.accountInput.trim());
                  this.accountInput = "";
                  this.accountOpen = false;
                  SoundManager.playSound(SoundManager.ENABLE_MODULE);
               }
               return true;
            }
            case HIT_ACCOUNT_SELECT -> {
               if (h.payload != null) {
                  AccountManager.loginOffline(h.payload);
                  this.accountOpen = false;
                  SoundManager.playSound(SoundManager.ENABLE_MODULE);
               }
               return true;
            }
            case HIT_ACCOUNT_REMOVE -> {
               if (h.payload != null) {
                  AccountManager.removeAccount(h.payload);
                  SoundManager.playSound(SoundManager.CLICK);
               }
               return true;
            }
            case HIT_BIOME -> {
               Biome next = Biome.byId(h.payload);
               if (next != sharedBiome) {
                  sharedBiome = next;
                  MainMenuStore.setNewBiome(next.id);
                  SoundManager.playSound(SoundManager.CLICK);
               }
               return true;
            }
            case HIT_NAV -> {
               SoundManager.playSound(SoundManager.CLICK);
               switch (h.index) {
                  case 0 -> mc.setScreen(new SelectWorldScreen(host));
                  case 1 -> mc.setScreen(new JoinMultiplayerScreen(host));
                  case 2 -> mc.setScreen(new OptionsScreen(host, mc.options));
                  case 3 -> mc.stop();
               }
               return true;
            }
            case HIT_SOCIAL -> {
               Util.getPlatform().openUri(h.index == 0 ? URL_TELEGRAM : URL_DISCORD);
               return true;
            }
         }
      }

      if (this.accountOpen) {
         this.accountOpen = false;
         return true;
      }

      if (Math.hypot(mx - this.stageCenterX, my - this.stageCenterY) <= this.stageHitR) {
         this.draggingChar = true;
         this.dragCharLastX = mx;
         this.charYawVel = 0.0F;
         return true;
      }
      return false;
   }

   public boolean mouseDragged(MouseButtonEvent click, double deltaX, double deltaY) {
      if (this.draggingChar) {
         double dx = click.x() - this.dragCharLastX;
         this.dragCharLastX = click.x();
         sharedCharYaw += (float)dx * 1.15F;
         this.charYawVel = (float)dx * 28.0F;
         return true;
      }
      return false;
   }

   public boolean mouseReleased(MouseButtonEvent click) {
      if (this.draggingChar) {
         this.draggingChar = false;
         return true;
      }
      return false;
   }

   public boolean keyPressed(KeyEvent input) {
      int key = input.input();
      if (this.accountOpen) {
         if (key == GLFW.GLFW_KEY_ESCAPE) {
            this.accountOpen = false;
            this.accountInputFocused = false;
            return true;
         }
         if (this.accountInputFocused) {
            if (key == GLFW.GLFW_KEY_ENTER && !this.accountInput.isBlank()) {
               AccountManager.loginOffline(this.accountInput.trim());
               this.accountInput = "";
               this.accountOpen = false;
               return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE && !this.accountInput.isEmpty()) {
               this.accountInput = this.accountInput.substring(0, this.accountInput.length() - 1);
               return true;
            }
            return true;
         }
      }
      return key == GLFW.GLFW_KEY_ESCAPE;
   }

   public boolean charTyped(CharacterEvent input) {
      if (this.accountOpen && this.accountInputFocused && input.isAllowedChatCharacter()) {
         String s = input.codepointAsString();
         if (!s.isEmpty() && this.accountInput.length() < 16) {
            this.accountInput += s.charAt(0);
         }
         return true;
      }
      return false;
   }
}
