package dev.nevervisuals.implement.menu.title;

import com.mojang.blaze3d.textures.FilterMode;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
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
import dev.nevervisuals.base.util.render.compat.GuiTextureRenderer;
import dev.nevervisuals.implement.features.modules.client.AccountManager;
import dev.nevervisuals.implement.features.modules.visuals.stylehub.StyleHubScreen;
import dev.nevervisuals.implement.menu.styled.UiAnim;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import dev.nevervisuals.implement.menu.styled.UiPalette;

/**
 * Interactive 7-biome animated "New" main menu with rotatable character stage,
 * floating items, hover biome thumbnails, account switcher popup & obsidian UI.
 */
public final class NewMainMenuRenderer implements QuickImports {
   private static final DateTimeFormatter CLOCK_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
   private static final Identifier TEX_GLOW = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/glow.png");
   private static final Identifier TEX_SNOW = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/snowflake.png");
   private static final Identifier TEX_PETAL = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/petal.png");
   private static final Identifier TEX_SPARK = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/spark.png");
   private static final Identifier AVATAR_DEFAULT = Identifier.fromNamespaceAndPath("nevervisuals", "textures/ui/avatars/0.png");
   private static final String URL_TELEGRAM = "https://t.me/NeverVisuais";
   private static final String URL_DISCORD = "https://discord.gg/Ut4s6p48bz";

   public enum Biome {
      WINTER("winter", "Зима", 0xFF111C33, 0xFF294066, 0xFFE6F0FA, 0xFFB6CCE3, 0xFF7DD3FC, 0xFF1A2942, 0xFFEAF6FF),
      SPRING("spring", "Весна", 0xFF2A6CC4, 0xFF8EC5FC, 0xFF56B847, 0xFF378532, 0xFFFFB7D5, 0xFF2E6B3A, 0xFFFFD6E8),
      SUMMER("summer", "Лето", 0xFF177ED8, 0xFF63C9FF, 0xFF4AC94E, 0xFF2B8E38, 0xFFFFDF6B, 0xFF256E41, 0xFFFFF3B0),
      AUTUMN("autumn", "Осень", 0xFF3B1F3B, 0xFFD97742, 0xFFC47A35, 0xFF7A441D, 0xFFFFA94D, 0xFF4F2B1D, 0xFFFFC078),
      SPACE("space", "Космос", 0xFF060512, 0xFF1B103A, 0xFF2A263D, 0xFF151224, 0xFFA78BFA, 0xFF141029, 0xFFE9D5FF),
      UNDERWATER("underwater", "Под водой", 0xFF041C2E, 0xFF0D5675, 0xFF194A5C, 0xFF0E2D3B, 0xFF38BDF8, 0xFF0B3042, 0xFFBAE6FD),
      VOLCANO("volcano", "Вулкан", 0xFF16070B, 0xFF5E1812, 0xFF241C20, 0xFF120E11, 0xFFFF571F, 0xFF2C1014, 0xFFFF922B);

      public final String id;
      public final String label;
      public final int skyTop;
      public final int skyBot;
      public final int hillTop;
      public final int hillBot;
      public final int accent;
      public final int mountainCol;
      public final int particleCol;

      Biome(String id, String label, int skyTop, int skyBot, int hillTop, int hillBot, int accent, int mountainCol, int particleCol) {
         this.id = id;
         this.label = label;
         this.skyTop = skyTop;
         this.skyBot = skyBot;
         this.hillTop = hillTop;
         this.hillBot = hillBot;
         this.accent = accent;
         this.mountainCol = mountainCol;
         this.particleCol = particleCol;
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

   private static final class AtmParticle {
      float x;
      float y;
      float vx;
      float vy;
      float size;
      float phase;
      float rot;
      float rotSpeed;
      float depth;
      float alpha;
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
      "Одиночная игра", "Сетевая игра", "StyleHub", "Настройки", "Выход"
   };
   private static final Identifier[] NAV_ICONS = {
      UiIcons.OUTLINE_SERVER, UiIcons.OUTLINE_MONITOR, UiIcons.OUTLINE_SPARKS, UiIcons.FIGMA_GEAR, UiIcons.OUTLINE_CLOSE
   };

   private Biome currentBiome;
   private Biome prevBiome;
   private float biomeFade = 1.0F;
   private float animTime = 0.0F;
   private float parX = 0.0F;
   private float parY = 0.0F;

   // Interactive rotatable character stage
   private float charYaw = 0.0F;
   private float charYawVel = 0.0F;
   private boolean draggingChar = false;
   private double dragCharLastX = 0.0;
   private float stageCenterX;
   private float stageCenterY;
   private float stageHitR = 64.0F;

   // Account switcher popup
   private boolean accountOpen = false;
   private float accountAnim = 0.0F;
   private boolean accountInputFocused = false;
   private String accountInput = "";

   // Hover animations
   private final float[] navHover = new float[NAV_LABELS.length];
   private final float[] biomeHover = new float[Biome.values().length];
   private int hoveredBiomeIdx = -1;

   private final List<Hit> hits = new ArrayList<>();
   private final AtmParticle[] particles = new AtmParticle[60];
   private final Random rng = new Random(20261229L);
   private boolean particlesInit = false;

   private float lastSw = 640.0F;
   private float lastSh = 360.0F;
   private float uiScale = 1.0F;

   public NewMainMenuRenderer() {
      this.currentBiome = Biome.byId(MainMenuStore.getNewBiome());
      this.prevBiome = this.currentBiome;
      for (int i = 0; i < this.particles.length; i++) {
         this.particles[i] = new AtmParticle();
      }
   }

   public void render(GuiGraphics context, Screen host, float sw, float sh, float dt, int mouseX, int mouseY) {
      this.lastSw = sw;
      this.lastSh = sh;
      this.uiScale = Mth.clamp(sh / 360.0F, 0.78F, 1.32F);
      this.animTime += dt;
      this.hits.clear();

      if (!this.particlesInit) {
         this.seedParticles(sw, sh);
         this.particlesInit = true;
      }

      // Smooth mouse parallax
      float targetParX = Mth.clamp((mouseX / sw) * 2.0F - 1.0F, -1.0F, 1.0F);
      float targetParY = Mth.clamp((mouseY / sh) * 2.0F - 1.0F, -1.0F, 1.0F);
      this.parX = UiAnim.approach(this.parX, targetParX, dt, 4.5F);
      this.parY = UiAnim.approach(this.parY, targetParY, dt, 4.5F);

      // Biome crossfade
      if (this.biomeFade < 1.0F) {
         this.biomeFade = Math.min(1.0F, this.biomeFade + dt * 2.25F);
         if (this.biomeFade >= 1.0F) {
            this.prevBiome = this.currentBiome;
         }
      }

      // Character yaw inertia
      if (!this.draggingChar) {
         this.charYaw += this.charYawVel * dt;
         this.charYawVel *= (float) Math.pow(0.08, dt);
      }

      this.accountAnim = UiAnim.approach(this.accountAnim, this.accountOpen ? 1.0F : 0.0F, dt, 13.0F);

      Matrix3x2fStack stack = context.pose();
      UiPalette palette = UiPalette.current();
      float ease = UiAnim.outCubic(this.biomeFade);

      // 1. Crossfaded animated procedural biome scene
      if (this.prevBiome != this.currentBiome && ease < 1.0F) {
         this.renderBiomeBackdrop(stack, this.prevBiome, sw, sh, 1.0F);
         this.renderBiomeBackdrop(stack, this.currentBiome, sw, sh, ease);
      } else {
         this.renderBiomeBackdrop(stack, this.currentBiome, sw, sh, 1.0F);
      }

      // 2. Atmospheric particles for current biome
      this.updateAndRenderParticles(stack, sw, sh, dt, this.currentBiome);

      // 3. Center rotatable character stage & floating biome items
      this.stageCenterX = sw * 0.54F + this.parX * 5.0F;
      this.stageCenterY = sh * 0.58F + this.parY * 3.0F;
      this.stageHitR = 68.0F * this.uiScale;
      this.renderCenterStage(context, stack, this.currentBiome, sw, sh);

      // 4. Left navigation column
      this.renderLeftNav(stack, palette, sw, sh, dt, mouseX, mouseY);

      // 5. Top-left Account Pill & inline switcher popup
      this.renderAccountWidget(stack, palette, mouseX, mouseY);

      // 6. Bottom Biome Dock + hover thumbnail preview
      this.renderBiomeDock(stack, palette, sw, sh, dt, mouseX, mouseY);
   }

   private void renderBiomeBackdrop(Matrix3x2fStack stack, Biome b, float sw, float sh, float alpha) {
      if (alpha <= 0.01F) {
         return;
      }
      int top = UiPalette.withAlpha(b.skyTop, alpha);
      int mid = UiPalette.withAlpha(UiPalette.lerp(b.skyTop, b.skyBot, 0.55F), alpha);
      int bot = UiPalette.withAlpha(b.skyBot, alpha);

      // Multi-band sky gradient
      rectangle.render(ShapeProperties.create(stack, 0.0F, 0.0F, sw, sh * 0.58F).color(top, top, mid, mid).build());
      rectangle.render(ShapeProperties.create(stack, 0.0F, sh * 0.58F, sw, sh * 0.44F).color(mid, mid, bot, bot).build());

      // Celestial body / biome lighting centerpiece
      float cx = sw * 0.68F - this.parX * 14.0F;
      float cy = sh * 0.24F - this.parY * 8.0F;
      if (b == Biome.WINTER) {
         drawGlow(stack, cx, cy, 130.0F * this.uiScale, 0xFF8CC8FF, 0.28F * alpha);
         rectangle.render(ShapeProperties.create(stack, cx - 18.0F, cy - 18.0F, 36.0F, 36.0F).round(18.0F).color(UiPalette.withAlpha(0xFFEBF5FF, 0.92F * alpha)).build());
         rectangle.render(ShapeProperties.create(stack, cx - 12.0F, cy - 14.0F, 22.0F, 22.0F).round(11.0F).color(UiPalette.withAlpha(0xFFC7DCF5, 0.45F * alpha)).build());
      } else if (b == Biome.SUMMER || b == Biome.SPRING) {
         int sunCol = b == Biome.SUMMER ? 0xFFFFE066 : 0xFFFFE8A3;
         drawGlow(stack, cx, cy, 170.0F * this.uiScale, sunCol, 0.36F * alpha);
         rectangle.render(ShapeProperties.create(stack, cx - 22.0F, cy - 22.0F, 44.0F, 44.0F).round(22.0F).color(UiPalette.withAlpha(0xFFFFFBE0, 0.95F * alpha)).build());
      } else if (b == Biome.AUTUMN) {
         float lowY = sh * 0.39F - this.parY * 6.0F;
         drawGlow(stack, sw * 0.62F, lowY, 190.0F * this.uiScale, 0xFFFF922B, 0.42F * alpha);
         rectangle.render(ShapeProperties.create(stack, sw * 0.62F - 24.0F, lowY - 24.0F, 48.0F, 48.0F).round(24.0F).color(UiPalette.withAlpha(0xFFFFD8A8, 0.90F * alpha)).build());
      } else if (b == Biome.SPACE) {
         // Ringed cosmic planet
         drawGlow(stack, cx, cy, 145.0F * this.uiScale, 0xFF8B5CF6, 0.30F * alpha);
         rectangle.render(ShapeProperties.create(stack, cx - 24.0F, cy - 24.0F, 48.0F, 48.0F).round(24.0F).color(UiPalette.withAlpha(0xFF4C1D95, alpha)).build());
         rectangle.render(ShapeProperties.create(stack, cx - 20.0F, cy - 20.0F, 34.0F, 34.0F).round(17.0F).color(UiPalette.withAlpha(0xFF7C3AED, 0.72F * alpha)).build());
         stack.pushMatrix();
         stack.translate(cx, cy);
         stack.rotate(-0.32F);
         rectangle.render(ShapeProperties.create(stack, -44.0F, -4.0F, 88.0F, 8.0F).round(4.0F).thickness(1.4F).outlineColor(UiPalette.withAlpha(0xFFC4B5FD, 0.65F * alpha)).color(0x00000000).build());
         stack.popMatrix();
      } else if (b == Biome.UNDERWATER) {
         // Volumetric caustic shafts from water surface
         for (int i = 0; i < 5; i++) {
            float rx = sw * (0.14F + i * 0.19F) + Mth.sin(this.animTime * 0.6F + i) * 18.0F - this.parX * 10.0F;
            stack.pushMatrix();
            stack.translate(rx, -20.0F);
            stack.rotate(0.24F + (i % 2 == 0 ? 0.05F : -0.04F));
            rectangle.render(ShapeProperties.create(stack, -22.0F, 0.0F, 44.0F, sh * 0.92F).color(UiPalette.withAlpha(0xFF7DD3FC, 0.09F * alpha), UiPalette.withAlpha(0xFF7DD3FC, 0.09F * alpha), 0x00000000, 0x00000000).build());
            stack.popMatrix();
         }
      } else if (b == Biome.VOLCANO) {
         drawGlow(stack, sw * 0.54F, sh * 0.58F, 240.0F * this.uiScale, 0xFFFF4500, 0.34F * alpha);
      }

      // Distant parallax mountains / silhouettes
      float baseH = sh * 0.68F - this.parY * 6.0F;
      int mCol = UiPalette.withAlpha(b.mountainCol, 0.85F * alpha);
      for (int i = 0; i < 7; i++) {
         float mx = i * (sw / 5.5F) - 30.0F - this.parX * 10.0F;
         float mw = 140.0F + (i % 3) * 48.0F;
         float mh = 78.0F + ((i * 37) % 62);
         stack.pushMatrix();
         stack.translate(mx + mw * 0.5F, baseH);
         stack.rotate(0.785398F);
         rectangle.render(ShapeProperties.create(stack, -mh * 0.5F, -mh * 0.5F, mh, mh).round(6.0F).color(mCol).build());
         stack.popMatrix();
      }

      // Curved 3D-feel planetary horizon dome
      float domeW = sw * 1.65F;
      float domeH = sh * 1.15F;
      float domeX = (sw - domeW) * 0.5F + this.parX * 8.0F;
      float domeY = sh * 0.60F + this.parY * 4.0F;
      rectangle.render(
         ShapeProperties.create(stack, domeX - 3.0F, domeY - 2.0F, domeW + 6.0F, domeH)
            .round(domeW * 0.42F)
            .color(UiPalette.withAlpha(b.accent, 0.16F * alpha))
            .build()
      );
      rectangle.render(
         ShapeProperties.create(stack, domeX, domeY, domeW, domeH)
            .round(domeW * 0.42F)
            .color(UiPalette.withAlpha(b.hillTop, alpha), UiPalette.withAlpha(b.hillTop, alpha), UiPalette.withAlpha(b.hillBot, alpha), UiPalette.withAlpha(b.hillBot, alpha))
            .build()
      );

      // Biome surface detail accents on the curved hill
      if (b == Biome.SPACE) {
         // Glowing amethyst crystal clusters
         drawCrystal(stack, sw * 0.36F + this.parX * 8.0F, domeY + 26.0F, 1.0F, 0xFFD8B4FE, alpha);
         drawCrystal(stack, sw * 0.72F + this.parX * 8.0F, domeY + 32.0F, 1.15F, 0xFFC084FC, alpha);
      } else if (b == Biome.VOLCANO) {
         // Glowing magma cracks
         for (int i = 0; i < 4; i++) {
            float kx = sw * (0.30F + i * 0.16F) + this.parX * 8.0F;
            float ky = domeY + 26.0F + (i % 2) * 18.0F;
            rectangle.render(ShapeProperties.create(stack, kx, ky, 34.0F, 3.0F).round(1.5F).color(UiPalette.withAlpha(0xFFFF6B1A, (0.65F + 0.30F * Mth.sin(this.animTime * 2.5F + i)) * alpha)).build());
            drawGlow(stack, kx + 17.0F, ky + 1.5F, 28.0F, 0xFFFF4500, 0.25F * alpha);
         }
      } else if (b == Biome.WINTER) {
         // Subtle sunlit snow drift highlights
         rectangle.render(ShapeProperties.create(stack, sw * 0.32F + this.parX * 8.0F, domeY + 18.0F, 140.0F, 6.0F).round(3.0F).color(UiPalette.withAlpha(0xFFFFFFFF, 0.40F * alpha)).build());
      } else if (b == Biome.SPRING || b == Biome.SUMMER) {
         int flowerCol = b == Biome.SPRING ? 0xFFFFB7D5 : 0xFFFFE066;
         for (int i = 0; i < 7; i++) {
            float fx = sw * (0.28F + i * 0.085F) + this.parX * 8.0F;
            float fy = domeY + 22.0F + (i % 3) * 12.0F;
            rectangle.render(ShapeProperties.create(stack, fx, fy, 4.0F, 4.0F).round(2.0F).color(UiPalette.withAlpha(flowerCol, 0.85F * alpha)).build());
         }
      }
   }

   private static void drawCrystal(Matrix3x2fStack stack, float x, float y, float sc, int col, float alpha) {
      drawGlow(stack, x, y - 6.0F * sc, 28.0F * sc, col, 0.35F * alpha);
      stack.pushMatrix();
      stack.translate(x, y);
      stack.rotate(-0.22F);
      rectangle.render(ShapeProperties.create(stack, -3.5F * sc, -14.0F * sc, 7.0F * sc, 16.0F * sc).round(2.0F).color(UiPalette.withAlpha(col, 0.90F * alpha)).build());
      stack.rotate(0.50F);
      rectangle.render(ShapeProperties.create(stack, -2.5F * sc, -10.0F * sc, 5.0F * sc, 12.0F * sc).round(1.5F).color(UiPalette.withAlpha(0xFFF3E8FF, 0.85F * alpha)).build());
      stack.popMatrix();
   }

   private void renderCenterStage(GuiGraphics context, Matrix3x2fStack stack, Biome b, float sw, float sh) {
      float cx = this.stageCenterX;
      float cy = this.stageCenterY;
      float sc = this.uiScale;
      float bob = Mth.sin(this.animTime * 2.0F) * 2.4F * sc;

      // Ground contact shadow
      rectangle.render(ShapeProperties.create(stack, cx - 28.0F * sc, cy + 36.0F * sc, 56.0F * sc, 10.0F * sc).round(5.0F * sc).color(0x45000000).build());
      // Soft ambient biome aura behind player
      drawGlow(stack, cx, cy - 2.0F * sc + bob, 118.0F * sc, b.accent, 0.24F);

      // Stylized rotatable 2.5D Minecraft character driven by charYaw
      float yawSin = Mth.sin((float) Math.toRadians(this.charYaw));
      float yawCos = Mth.cos((float) Math.toRadians(this.charYaw));
      float bodyW = (20.0F + Math.abs(yawSin) * 2.0F) * sc;
      float turnShift = yawSin * 5.0F * sc;
      int jacketCol = UiPalette.lerp(0xFF1A1C26, b.accent, 0.28F);
      int skinCol = 0xFFE6C2A3;
      int hairCol = 0xFF3E2C22;
      int pantsCol = 0xFF141720;

      // Legs
      float legSwing = Mth.sin(this.animTime * 1.4F) * 1.2F * sc;
      rectangle.render(ShapeProperties.create(stack, cx - 8.5F * sc + turnShift * 0.2F, cy + 12.0F * sc + bob, 8.0F * sc, 24.0F * sc - legSwing * 0.5F).round(2.0F).color(pantsCol).build());
      rectangle.render(ShapeProperties.create(stack, cx + 0.5F * sc + turnShift * 0.2F, cy + 12.0F * sc + bob, 8.0F * sc, 24.0F * sc + legSwing * 0.5F).round(2.0F).color(0xFF1C202E).build());

      // Torso + accent stripe
      rectangle.render(ShapeProperties.create(stack, cx - bodyW * 0.5F, cy - 16.0F * sc + bob, bodyW, 29.0F * sc).round(2.5F).color(jacketCol).build());
      rectangle.render(ShapeProperties.create(stack, cx - 3.0F * sc + turnShift * 0.4F, cy - 14.0F * sc + bob, 6.0F * sc, 25.0F * sc).round(1.5F).color(UiPalette.withAlpha(b.accent, 0.55F)).build());

      // Arms
      float armSway = Mth.sin(this.animTime * 2.0F + 0.5F) * 2.0F * sc;
      rectangle.render(ShapeProperties.create(stack, cx - bodyW * 0.5F - 7.5F * sc, cy - 15.0F * sc + bob + armSway * 0.35F, 7.0F * sc, 26.0F * sc).round(2.0F).color(UiPalette.lerp(jacketCol, 0xFF000000, 0.22F)).build());
      rectangle.render(ShapeProperties.create(stack, cx + bodyW * 0.5F + 0.5F * sc, cy - 15.0F * sc + bob - armSway * 0.35F, 7.0F * sc, 26.0F * sc).round(2.0F).color(jacketCol).build());

      // Head + face facing viewer when yawCos > 0
      float hs = 20.0F * sc;
      float hx = cx - hs * 0.5F;
      float hy = cy - 16.0F * sc - hs + bob;
      rectangle.render(ShapeProperties.create(stack, hx, hy, hs, hs).round(2.8F).color(yawCos >= 0.0F ? skinCol : hairCol).build());
      // Hair cap
      rectangle.render(ShapeProperties.create(stack, hx, hy, hs, hs * 0.32F).round(2.8F, 2.8F, 0.0F, 0.0F).color(hairCol).build());
      if (yawCos > 0.15F) {
         float eyeShift = turnShift * 0.65F;
         rectangle.render(ShapeProperties.create(stack, cx - 5.5F * sc + eyeShift, hy + 9.0F * sc, 3.6F * sc, 2.6F * sc).round(0.8F).color(0xFFFFFFFF).build());
         rectangle.render(ShapeProperties.create(stack, cx + 1.9F * sc + eyeShift, hy + 9.0F * sc, 3.6F * sc, 2.6F * sc).round(0.8F).color(0xFFFFFFFF).build());
         rectangle.render(ShapeProperties.create(stack, cx - 4.2F * sc + eyeShift, hy + 9.3F * sc, 2.0F * sc, 2.2F * sc).round(0.6F).color(b.accent).build());
         rectangle.render(ShapeProperties.create(stack, cx + 2.2F * sc + eyeShift, hy + 9.3F * sc, 2.0F * sc, 2.2F * sc).round(0.6F).color(b.accent).build());
      }

      // Username badge floating above character
      String name = mc.getUser() != null && mc.getUser().getName() != null ? mc.getUser().getName() : "Player";
      FontRenderer nf = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
      float nw = nf.getStringWidth(name) + 12.0F;
      float ny = hy - 18.0F * sc;
      rectangle.render(ShapeProperties.create(stack, cx - nw * 0.5F, ny, nw, 14.0F).round(5.0F).thickness(0.6F).outlineColor(0xFF282B36).color(0xCC0E0F14).build());
      nf.drawCenteredInRow(stack, name, cx - nw * 0.5F, ny, nw, 14.0F, 0xFFF2F4F8);

      // Cute floating Minecraft items around the horizon (rendered cleanly with vanilla renderItem)
      ItemStack[] items = switch (b) {
         case WINTER -> new ItemStack[]{Items.DIAMOND_SWORD.getDefaultInstance(), Items.DIAMOND_CHESTPLATE.getDefaultInstance(), Items.SNOWBALL.getDefaultInstance(), Items.TOTEM_OF_UNDYING.getDefaultInstance()};
         case SPRING -> new ItemStack[]{Items.CHERRY_SAPLING.getDefaultInstance(), Items.GOLDEN_APPLE.getDefaultInstance(), Items.BOW.getDefaultInstance(), Items.EMERALD.getDefaultInstance()};
         case SUMMER -> new ItemStack[]{Items.TRIDENT.getDefaultInstance(), Items.DIAMOND_SWORD.getDefaultInstance(), Items.TOTEM_OF_UNDYING.getDefaultInstance(), Items.SUNFLOWER.getDefaultInstance()};
         case AUTUMN -> new ItemStack[]{Items.NETHERITE_AXE.getDefaultInstance(), Items.CARVED_PUMPKIN.getDefaultInstance(), Items.CAMPFIRE.getDefaultInstance(), Items.ENCHANTED_GOLDEN_APPLE.getDefaultInstance()};
         case SPACE -> new ItemStack[]{Items.NETHER_STAR.getDefaultInstance(), Items.ENDER_PEARL.getDefaultInstance(), Items.AMETHYST_SHARD.getDefaultInstance(), Items.ELYTRA.getDefaultInstance()};
         case UNDERWATER -> new ItemStack[]{Items.TRIDENT.getDefaultInstance(), Items.HEART_OF_THE_SEA.getDefaultInstance(), Items.PRISMARINE_CRYSTALS.getDefaultInstance(), Items.NAUTILUS_SHELL.getDefaultInstance()};
         case VOLCANO -> new ItemStack[]{Items.NETHERITE_SWORD.getDefaultInstance(), Items.FIRE_CHARGE.getDefaultInstance(), Items.MAGMA_CREAM.getDefaultInstance(), Items.BLAZE_ROD.getDefaultInstance()};
      };
      float[][] anchors = {
         {-112.0F, -36.0F},
         {108.0F, -48.0F},
         {-88.0F, 22.0F},
         {98.0F, 18.0F}
      };
      for (int i = 0; i < items.length; i++) {
         float ix = cx + anchors[i][0] * sc + Mth.cos(this.animTime * 0.9F + i * 1.7F) * 5.0F * sc;
         float iy = cy + anchors[i][1] * sc + Mth.sin(this.animTime * 1.5F + i * 2.1F) * 7.0F * sc;
         drawGlow(stack, ix, iy, 36.0F * sc, b.accent, 0.25F);
         stack.pushMatrix();
         stack.translate(ix, iy);
         stack.rotate(Mth.sin(this.animTime * 1.1F + i) * 0.22F);
         stack.scale(1.15F * sc, 1.15F * sc);
         context.renderItem(items[i], -8, -8);
         stack.popMatrix();
      }
   }

   private void renderLeftNav(Matrix3x2fStack stack, UiPalette p, float sw, float sh, float dt, int mouseX, int mouseY) {
      float x = 22.0F * this.uiScale;
      float btnW = 138.0F * this.uiScale;
      float btnH = 24.0F * this.uiScale;
      float gap = 5.5F * this.uiScale;
      float blockH = 34.0F * this.uiScale + NAV_LABELS.length * (btnH + gap) + 24.0F * this.uiScale;
      float startY = (sh - blockH) * 0.5F + 6.0F;

      // Brand header: [NV logo tile] Never Visuals
      float tileS = 22.0F * this.uiScale;
      rectangle.render(
         ShapeProperties.create(stack, x, startY, tileS, tileS)
            .round(6.5F)
            .thickness(0.75F)
            .outlineColor(UiPalette.withAlpha(p.accent, 0.45F))
            .color(0xE8101116)
            .build()
      );
      UiPalette.drawIcon(stack, UiIcons.NEVER_LOGO, x + 3.5F * this.uiScale, startY + 3.5F * this.uiScale, 15.0F * this.uiScale, 15.0F * this.uiScale, p.accent);
      FontRenderer bf = Fonts.getSize(Math.max(12, Math.round(14.0F * this.uiScale)), Fonts.Type.INTER_BOLD);
      float bx = x + tileS + 8.0F * this.uiScale;
      bf.drawLeftInRow(stack, "Never ", bx, startY, tileS, 0xFFF4F6FA);
      bf.drawLeftInRow(stack, "Visuals", bx + bf.getStringWidth("Never "), startY, tileS, p.accent);

      // 5 sleek obsidian menu buttons
      float curY = startY + 34.0F * this.uiScale;
      FontRenderer nf = Fonts.getSize(Math.max(10, Math.round(11.0F * this.uiScale)), Fonts.Type.INTER_BOLD);
      for (int i = 0; i < NAV_LABELS.length; i++) {
         Hit hit = new Hit(x, curY, btnW, btnH, HIT_NAV, i, null);
         boolean hov = !this.accountOpen && hit.contains(mouseX, mouseY);
         this.navHover[i] = UiAnim.approach(this.navHover[i], hov ? 1.0F : 0.0F, dt, 14.0F);
         float h = this.navHover[i];
         boolean isQuit = (i == 4);
         float slideX = h * 3.5F * this.uiScale;

         int fill = isQuit
            ? UiPalette.lerp(0xD8150E12, 0xE82A141A, h)
            : UiPalette.lerp(0xD8101116, 0xEA181A22, h);
         int border = isQuit
            ? UiPalette.lerp(0xFF341B22, 0xFFEF4444, h)
            : UiPalette.lerp(0xFF22242E, UiPalette.withAlpha(p.accent, 0.78F), h);
         int iconCol = isQuit
            ? UiPalette.lerp(0xFFCC6870, 0xFFFFFFFF, h)
            : UiPalette.lerp(0xFF7B7F8E, p.accent, h);
         int textCol = isQuit
            ? UiPalette.lerp(0xFFFF8890, 0xFFFFFFFF, h)
            : UiPalette.lerp(0xFFDDE0E9, 0xFFFFFFFF, h);

         rectangle.render(
            ShapeProperties.create(stack, x + slideX, curY, btnW, btnH)
               .round(7.0F)
               .thickness(0.75F)
               .outlineColor(border)
               .color(fill)
               .build()
         );
         float ico = 10.0F * this.uiScale;
         UiPalette.drawIcon(stack, NAV_ICONS[i], x + slideX + 9.0F * this.uiScale, curY + (btnH - ico) * 0.5F, ico, ico, iconCol);
         nf.drawLeftInRow(stack, NAV_LABELS[i], x + slideX + 24.5F * this.uiScale, curY, btnH, textCol);
         this.hits.add(hit);
         curY += btnH + gap;
      }

      // Social icon pills
      curY += 3.0F * this.uiScale;
      float sSize = 20.0F * this.uiScale;
      String[] sLabels = {"TG", "DC"};
      for (int i = 0; i < 2; i++) {
         float sx = x + i * (sSize + 5.0F * this.uiScale);
         Hit hit = new Hit(sx, curY, sSize, sSize, HIT_SOCIAL, i, null);
         boolean hov = !this.accountOpen && hit.contains(mouseX, mouseY);
         rectangle.render(
            ShapeProperties.create(stack, sx, curY, sSize, sSize)
               .round(6.0F)
               .thickness(0.7F)
               .outlineColor(hov ? p.accent : 0xFF22242E)
               .color(hov ? 0xEA1A1C24 : 0xD8101116)
               .build()
         );
         Fonts.getSize(8, Fonts.Type.INTER_BOLD).drawCenteredInRow(stack, sLabels[i], sx, curY, sSize, sSize, hov ? p.accent : 0xFFA2A6B5);
         this.hits.add(hit);
      }
   }

   private void renderAccountWidget(Matrix3x2fStack stack, UiPalette p, int mouseX, int mouseY) {
      String user = mc.getUser() != null && mc.getUser().getName() != null ? mc.getUser().getName() : "Player";
      FontRenderer uf = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
      float x = 14.0F;
      float y = 10.0F;
      float h = 21.0F;
      float w = Math.max(76.0F, 28.0F + uf.getStringWidth(user) + 12.0F);
      Hit pillHit = new Hit(x, y, w, h, HIT_ACCOUNT_PILL, 0, null);
      boolean hov = pillHit.contains(mouseX, mouseY);

      rectangle.render(
         ShapeProperties.create(stack, x, y, w, h)
            .round(10.5F)
            .thickness(0.75F)
            .outlineColor(this.accountOpen || hov ? p.accent : 0xFF22242E)
            .color(0xE8101116)
            .build()
      );
      GuiTextureRenderer.draw(stack, AVATAR_DEFAULT, x + 3.0F, y + 3.0F, 15.0F, 15.0F, 0, 0, 1, 1, 0xFFFFFFFF, 7.5F, FilterMode.LINEAR);
      uf.drawLeftInRow(stack, user, x + 22.5F, y, h, 0xFFF2F4F8);
      this.hits.add(pillHit);

      if (this.accountAnim <= 0.02F) {
         return;
      }

      float ease = UiAnim.outCubic(this.accountAnim);
      float popW = 166.0F;
      float popX = x;
      float popY = y + h + 6.0F + (1.0F - ease) * -6.0F;
      List<AccountManager.AccountEntry> list = AccountManager.listAccounts();
      float rowH = 20.0F;
      int maxShown = Math.min(5, list.size());
      float popH = 44.0F + Math.max(1, maxShown) * rowH;

      MathUtil.setAlpha(ease, () -> {
         rectangle.render(
            ShapeProperties.create(stack, popX, popY, popW, popH)
               .round(9.0F)
               .thickness(0.8F)
               .outlineColor(0xFF262834)
               .color(0xF60E0F14)
               .build()
         );

         // Input box + Add button
         float inX = popX + 7.0F;
         float inY = popY + 7.0F;
         float btnW = 36.0F;
         float inW = popW - 18.0F - btnW;
         rectangle.render(
            ShapeProperties.create(stack, inX, inY, inW, 19.0F)
               .round(5.5F)
               .thickness(0.65F)
               .outlineColor(this.accountInputFocused ? p.accent : 0xFF262834)
               .color(0xFF16171E)
               .build()
         );
         FontRenderer tf = Fonts.getSize(10, Fonts.Type.INTER_DEFAULT);
         String disp = this.accountInput.isEmpty() && !this.accountInputFocused ? "Никнейм..." : this.accountInput;
         tf.drawLeftInRow(stack, disp, inX + 6.0F, inY, 19.0F, this.accountInput.isEmpty() ? 0xFF6A6E7D : 0xFFF2F4F8);
         if (this.accountInputFocused && (System.currentTimeMillis() / 500L) % 2L == 0L) {
            float cx = inX + 6.0F + tf.getStringWidth(disp) + 1.0F;
            rectangle.render(ShapeProperties.create(stack, cx, inY + 4.5F, 1.0F, 10.0F).color(p.accent).build());
         }
         this.hits.add(new Hit(inX, inY, inW, 19.0F, HIT_ACCOUNT_INPUT, 0, null));

         float addX = inX + inW + 4.0F;
         rectangle.render(ShapeProperties.create(stack, addX, inY, btnW, 19.0F).round(5.5F).color(p.accent).build());
         Fonts.getSize(9, Fonts.Type.INTER_BOLD).drawCenteredInRow(stack, "+ Вход", addX, inY, btnW, 19.0F, UiPalette.contrastText(p.accent));
         this.hits.add(new Hit(addX, inY, btnW, 19.0F, HIT_ACCOUNT_ADD, 0, null));

         // Saved accounts list
         float ry = inY + 25.0F;
         rectangle.render(ShapeProperties.create(stack, popX + 7.0F, ry - 2.5F, popW - 14.0F, 0.6F).color(0xFF1D1F28).build());
         if (list.isEmpty()) {
            tf.drawCenteredInRow(stack, "Нет сохранённых аккаунтов", popX, ry, popW, rowH, 0xFF6A6E7D);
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
                        .color(active ? UiPalette.withAlpha(p.accent, 0.20F) : 0xFF181A22)
                        .build()
                  );
               }
               uf.drawLeftInRow(stack, a.username(), popX + 12.0F, ry, rowH - 2.0F, active ? p.accent : 0xFFD8DAE3);
               this.hits.add(rowHit);

               float delX = popX + popW - 22.0F;
               Fonts.getSize(9, Fonts.Type.INTER_BOLD).drawCenteredInRow(stack, "×", delX, ry, 14.0F, rowH - 2.0F, 0xFF7D818D);
               this.hits.add(new Hit(delX, ry, 14.0F, rowH - 2.0F, HIT_ACCOUNT_REMOVE, i, a.username()));
               ry += rowH;
            }
         }
      });
   }

   private void renderBiomeDock(Matrix3x2fStack stack, UiPalette p, float sw, float sh, float dt, int mouseX, int mouseY) {
      Biome[] all = Biome.values();
      FontRenderer bf = Fonts.getSize(9, Fonts.Type.INTER_BOLD);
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
            .outlineColor(0xFF22242E)
            .color(0xE80F1016)
            .build()
      );

      this.hoveredBiomeIdx = -1;
      float cx = dx + pad;
      for (int i = 0; i < all.length; i++) {
         Biome b = all[i];
         boolean active = b == this.currentBiome;
         Hit hit = new Hit(cx, dy + 2.5F, ws[i], h - 5.0F, HIT_BIOME, i, b.id);
         boolean hov = !this.accountOpen && hit.contains(mouseX, mouseY);
         if (hov) {
            this.hoveredBiomeIdx = i;
         }
         this.biomeHover[i] = UiAnim.approach(this.biomeHover[i], hov ? 1.0F : 0.0F, dt, 14.0F);

         if (active) {
            rectangle.render(
               ShapeProperties.create(stack, cx, dy + 2.5F, ws[i], h - 5.0F)
                  .round(6.0F)
                  .thickness(0.65F)
                  .outlineColor(UiPalette.withAlpha(b.accent, 0.72F))
                  .color(UiPalette.withAlpha(b.accent, 0.24F))
                  .build()
            );
         } else if (hov) {
            rectangle.render(ShapeProperties.create(stack, cx, dy + 2.5F, ws[i], h - 5.0F).round(6.0F).color(0xFF1A1C24).build());
         }
         bf.drawCenteredInRow(stack, b.label, cx, dy + 2.5F, ws[i], h - 5.0F, active ? 0xFFFFFFFF : (hov ? 0xFFDCE0EA : 0xFF828694));
         this.hits.add(hit);

         // Miniature hover thumbnail preview directly above hovered biome button
         if (this.biomeHover[i] > 0.04F) {
            float ease = UiAnim.outCubic(this.biomeHover[i]);
            float pw = 76.0F;
            float ph = 44.0F;
            float px = Mth.clamp(cx + (ws[i] - pw) * 0.5F, 8.0F, sw - pw - 8.0F);
            float py = dy - ph - 8.0F + (1.0F - ease) * 5.0F;
            MathUtil.setAlpha(ease, () -> {
               rectangle.render(ShapeProperties.create(stack, px - 1.5F, py - 1.5F, pw + 3.0F, ph + 3.0F).round(8.0F).color(0x55000000).build());
               rectangle.render(ShapeProperties.create(stack, px, py, pw, ph).round(7.0F).thickness(0.8F).outlineColor(0xFF2D303C).color(b.skyTop, b.skyTop, b.skyBot, b.skyBot).build());
               rectangle.render(ShapeProperties.create(stack, px + 2.0F, py + ph * 0.58F, pw - 4.0F, ph * 0.40F).round(0.0F, 0.0F, 5.5F, 5.5F).color(b.hillTop, b.hillTop, b.hillBot, b.hillBot).build());
               rectangle.render(ShapeProperties.create(stack, px + pw * 0.72F - 4.0F, py + 9.0F, 8.0F, 8.0F).round(4.0F).color(b.accent).build());
               bf.drawCenteredInRow(stack, b.label, px, py + ph - 14.0F, pw, 12.0F, 0xFFFFFFFF);
            });
         }
         cx += ws[i] + gap;
      }

      // Live clock divider + text
      rectangle.render(ShapeProperties.create(stack, cx + 2.0F, dy + 5.0F, 0.7F, h - 10.0F).color(0xFF262832).build());
      bf.drawCenteredInRow(stack, clock, cx + 6.0F, dy, clockW, h, 0xFFA2A6B5);
   }

   private void seedParticles(float sw, float sh) {
      for (AtmParticle pt : this.particles) {
         this.resetParticle(pt, sw, sh, true);
      }
   }

   private void resetParticle(AtmParticle pt, float sw, float sh, boolean randomY) {
      pt.x = this.rng.nextFloat() * sw;
      pt.depth = 0.35F + this.rng.nextFloat() * 0.65F;
      pt.phase = this.rng.nextFloat() * 6.2831855F;
      pt.rot = this.rng.nextFloat() * 6.2831855F;
      pt.rotSpeed = -1.2F + this.rng.nextFloat() * 2.4F;
      pt.size = 3.5F + pt.depth * 7.5F;
      pt.alpha = 0.38F + this.rng.nextFloat() * 0.45F;
      pt.vx = -10.0F + this.rng.nextFloat() * 20.0F;
      pt.vy = 18.0F + this.rng.nextFloat() * 26.0F;
      pt.y = randomY ? this.rng.nextFloat() * sh : -12.0F;
   }

   private void updateAndRenderParticles(Matrix3x2fStack stack, float sw, float sh, float dt, Biome b) {
      float t = this.animTime;
      for (AtmParticle pt : this.particles) {
         if (b == Biome.VOLCANO || b == Biome.UNDERWATER) {
            pt.x += (pt.vx * 0.5F + Mth.sin(t * 1.4F + pt.phase) * 14.0F) * pt.depth * dt;
            pt.y -= pt.vy * pt.depth * dt;
            if (pt.y < -16.0F) {
               this.resetParticle(pt, sw, sh, false);
               pt.y = sh + 10.0F;
            }
         } else if (b == Biome.SPACE) {
            pt.x += pt.vx * 0.08F * dt;
            if (pt.x < -8.0F) pt.x = sw + 8.0F;
            if (pt.x > sw + 8.0F) pt.x = -8.0F;
         } else {
            pt.x += (pt.vx * 0.6F + Mth.sin(t * 1.2F + pt.phase) * 16.0F) * pt.depth * dt;
            pt.y += pt.vy * pt.depth * dt;
            pt.rot += pt.rotSpeed * dt;
            if (pt.y > sh + 16.0F) {
               this.resetParticle(pt, sw, sh, false);
            }
            if (pt.x < -16.0F) pt.x = sw + 16.0F;
            if (pt.x > sw + 16.0F) pt.x = -16.0F;
         }

         float a = pt.alpha * (0.45F + 0.55F * pt.depth);
         if (b == Biome.SPACE) {
            a *= 0.35F + 0.65F * (0.5F + 0.5F * Mth.sin(t * 2.5F + pt.phase * 2.0F));
            GuiTextureRenderer.draw(stack, TEX_SPARK, pt.x - pt.size * 0.4F, pt.y - pt.size * 0.4F, pt.size * 0.8F, pt.size * 0.8F, 0, 0, 1, 1, UiPalette.withAlpha(b.particleCol, a), 0.0F, FilterMode.LINEAR);
         } else if (b == Biome.WINTER) {
            stack.pushMatrix();
            stack.translate(pt.x, pt.y);
            stack.rotate(pt.rot);
            GuiTextureRenderer.draw(stack, TEX_SNOW, -pt.size * 0.5F, -pt.size * 0.5F, pt.size, pt.size, 0, 0, 1, 1, UiPalette.withAlpha(b.particleCol, a), 0.0F, FilterMode.LINEAR);
            stack.popMatrix();
         } else if (b == Biome.SPRING || b == Biome.AUTUMN) {
            stack.pushMatrix();
            stack.translate(pt.x, pt.y);
            stack.rotate(pt.rot);
            GuiTextureRenderer.draw(stack, TEX_PETAL, -pt.size * 0.5F, -pt.size * 0.5F, pt.size, pt.size, 0, 0, 1, 1, UiPalette.withAlpha(b.particleCol, a), 0.0F, FilterMode.LINEAR);
            stack.popMatrix();
         } else if (b == Biome.UNDERWATER) {
            float s = Math.max(2.5F, pt.size * 0.65F);
            rectangle.render(ShapeProperties.create(stack, pt.x - s * 0.5F, pt.y - s * 0.5F, s, s).round(s * 0.5F).thickness(0.6F).outlineColor(UiPalette.withAlpha(0xFFBAE6FD, a)).color(UiPalette.withAlpha(0xFF7DD3FC, a * 0.18F)).build());
         } else {
            drawGlow(stack, pt.x, pt.y, pt.size * 2.2F, b.particleCol, a * 0.55F);
            float d = Math.max(1.8F, pt.size * 0.42F);
            rectangle.render(ShapeProperties.create(stack, pt.x - d * 0.5F, pt.y - d * 0.5F, d, d).round(d * 0.5F).color(UiPalette.withAlpha(0xFFFFFFFF, a)).build());
         }
      }
   }

   private static void drawGlow(Matrix3x2fStack stack, float cx, float cy, float size, int rgb, float alpha) {
      float h = size * 0.5F;
      GuiTextureRenderer.draw(stack, TEX_GLOW, cx - h, cy - h, size, size, 0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(rgb, alpha), 0.0F, FilterMode.LINEAR);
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
               if (next != this.currentBiome) {
                  this.prevBiome = this.currentBiome;
                  this.currentBiome = next;
                  this.biomeFade = 0.0F;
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
                  case 2 -> StyleHubScreen.openStandalone();
                  case 3 -> mc.setScreen(new OptionsScreen(host, mc.options));
                  case 4 -> mc.stop();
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

      // Click on center stage starts dragging the character to rotate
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
         this.charYaw += (float) dx * 1.15F;
         this.charYawVel = (float) dx * 28.0F;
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
      return false;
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
