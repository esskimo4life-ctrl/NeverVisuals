package dev.nevervisuals.implement.features.modules.visuals;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.features.modules.client.NeverConnectingScreen;
import dev.nevervisuals.implement.features.modules.client.scripts.ScriptsScreen;
import dev.nevervisuals.implement.features.modules.effects.SprayWheelScreen;
import dev.nevervisuals.implement.menu.MenuScreen;
import dev.nevervisuals.implement.menu.pause.NeverPauseScreen;
import dev.nevervisuals.implement.menu.studio.NeverStudioScreen;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import dev.nevervisuals.implement.menu.title.NeverTitleScreen;
import dev.nevervisuals.mixins.accessor.ContainerScreenAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Smooth animated UI for vanilla screens and containers:
 * - Spring / Soft / Slide-up screen opening animation
 * - Fading obsidian gradient backdrop
 * - Gliding hovered-slot highlight
 * - Item rarity glow borders
 * - Theme accent container rim
 */
public class SmoothUI extends Module {
   public final BooleanSetting openAnimation = new BooleanSetting("Анимация открытия", "Плавное появление экранов и контейнеров")
      .setValue(true);

   public final SelectSetting animStyle = new SelectSetting("Стиль анимации", "Характер движения при открытии экрана")
      .value("Пружина", "Мягкий", "Выезд")
      .selected("Пружина")
      .visible(this.openAnimation::isValue);

   public final ValueSetting animSpeed = new ValueSetting("Скорость анимации", "Множитель скорости анимации открытия")
      .setValue(1.0F)
      .range(0.5F, 2.5F)
      .visible(this.openAnimation::isValue);

   public final BooleanSetting smoothBackdrop = new BooleanSetting("Обсидиановый фон", "Плавное затемнение экрана в стиле NeverVisuals")
      .setValue(true);

   public final ValueSetting backdropAlpha = new ValueSetting("Плотность фона", "Максимальная непрозрачность затемнения")
      .setValue(0.55F)
      .range(0.15F, 0.85F)
      .visible(this.smoothBackdrop::isValue);

   public final BooleanSetting glidingSlot = new BooleanSetting("Скользящий слот", "Плавное перетекание рамки наведения между слотами")
      .setValue(true);

   public final BooleanSetting rarityGlow = new BooleanSetting("Подсветка редкости", "Неоновая рамка редких и зачарованных предметов")
      .setValue(true);

   public final BooleanSetting containerAccentRim = new BooleanSetting("Неоновый кант", "Тонкая акцентная полоска NeverVisuals по краю контейнера")
      .setValue(true);

   private Screen lastScreen;
   private Screen activePushedScreen;
   private long openStartNs;
   private long lastFrameNs;

   private Screen lastContainer;
   private float smoothSlotX;
   private float smoothSlotY;
   private float smoothSlotAlpha;
   private boolean slotInit;

   public static SmoothUI getInstance() {
      return Instance.get(SmoothUI.class);
   }

   public SmoothUI() {
      super("SmoothUI", ModuleCategory.VISUALS);
      this.setup(
         this.openAnimation,
         this.animStyle,
         this.animSpeed,
         this.smoothBackdrop,
         this.backdropAlpha,
         this.glidingSlot,
         this.rarityGlow,
         this.containerAccentRim
      );
   }

   @Override
   public void deactivate() {
      this.lastScreen = null;
      this.activePushedScreen = null;
      this.lastContainer = null;
      this.slotInit = false;
      this.smoothSlotAlpha = 0.0F;
      super.deactivate();
   }

   private boolean shouldSkip(Screen screen) {
      return screen == null
         || screen instanceof MenuScreen
         || screen instanceof NeverTitleScreen
         || screen instanceof NeverPauseScreen
         || screen instanceof NeverStudioScreen
         || screen instanceof ScriptsScreen
         || screen instanceof SprayWheelScreen
         || screen instanceof ChatScreen
         || (NeverConnectingScreen.getInstance() != null && NeverConnectingScreen.getInstance().isEnabled() && NeverConnectingScreen.isTargetScreen(screen));
   }

   private float rawProgress(Screen screen) {
      long now = System.nanoTime();
      if (this.lastScreen != screen) {
         this.lastScreen = screen;
         this.openStartNs = now;
         this.lastFrameNs = now;
         if (screen instanceof AbstractContainerScreen<?>) {
            this.lastContainer = screen;
            this.slotInit = false;
            this.smoothSlotAlpha = 0.0F;
         }
      }
      float speed = Math.max(0.35F, this.animSpeed.getValue());
      float durMs = this.animStyle.isSelected("Пружина") ? 280.0F : (this.animStyle.isSelected("Выезд") ? 260.0F : 220.0F);
      float elapsedMs = (now - this.openStartNs) / 1_000_000.0F;
      return Mth.clamp((elapsedMs * speed) / durMs, 0.0F, 1.0F);
   }

   private float easeOutCubic(float t) {
      float f = 1.0F - t;
      return 1.0F - f * f * f;
   }

   private float easeOutBack(float t) {
      float c1 = 1.55F;
      float c3 = c1 + 1.0F;
      float f = t - 1.0F;
      return 1.0F + c3 * f * f * f + c1 * f * f;
   }

   public void onRenderBackgroundHead(Screen screen, GuiGraphics context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
      if (!this.isEnabled() || this.shouldSkip(screen)) {
         return;
      }

      // Guard against stale pushed screen state from an aborted frame
      if (this.activePushedScreen != null) {
         try {
            context.pose().popMatrix();
         } catch (Throwable ignored) {
         }
         this.activePushedScreen = null;
      }

      float raw = this.rawProgress(screen);
      float fade = this.easeOutCubic(raw);

      if (this.smoothBackdrop.isValue()) {
         int sw = context.guiWidth();
         int sh = context.guiHeight();
         float baseAlpha = this.backdropAlpha.getValue() * fade;
         int accent = ColorUtil.getClientColor();
         int topCol = argb(baseAlpha * 0.92F, 8, 9, 14);
         int botR = Math.min(255, 10 + (((accent >> 16) & 0xFF) / 18));
         int botG = Math.min(255, 11 + (((accent >> 8) & 0xFF) / 18));
         int botB = Math.min(255, 18 + ((accent & 0xFF) / 14));
         int botCol = argb(Math.min(0.92F, baseAlpha * 1.12F), botR, botG, botB);
         context.fillGradient(0, 0, sw, sh, topCol, botCol);

         // Subtle accent vignette hairline along top of screen while fading in
         int lineCol = UiPalette.withAlpha(accent, 0.28F * fade);
         context.fill(0, 0, sw, 1, lineCol);
         ci.cancel();
      }

      if (this.openAnimation.isValue() && raw < 0.999F) {
         float sw = context.guiWidth();
         float sh = context.guiHeight();
         float cx = sw * 0.5F;
         float cy = sh * 0.5F;

         float scale;
         float offsetY;
         if (this.animStyle.isSelected("Пружина")) {
            float e = this.easeOutBack(raw);
            scale = 0.88F + 0.12F * e;
            offsetY = (1.0F - this.easeOutCubic(raw)) * 12.0F;
         } else if (this.animStyle.isSelected("Выезд")) {
            float e = this.easeOutCubic(raw);
            scale = 0.96F + 0.04F * e;
            offsetY = (1.0F - e) * 32.0F;
         } else {
            float e = this.easeOutCubic(raw);
            scale = 0.93F + 0.07F * e;
            offsetY = (1.0F - e) * 8.0F;
         }

         Matrix3x2fStack pose = context.pose();
         pose.pushMatrix();
         pose.translate(cx, cy + offsetY);
         pose.scale(scale, scale);
         pose.translate(-cx, -cy);
         this.activePushedScreen = screen;
      }
   }

   public void onRenderSlot(AbstractContainerScreen<?> screen, GuiGraphics context, Slot slot, int sx, int sy) {
      if (!this.isEnabled() || !this.rarityGlow.isValue() || this.shouldSkip(screen)) {
         return;
      }
      if (slot == null || !slot.hasItem()) {
         return;
      }
      ItemStack stack = slot.getItem();
      int glowCol = resolveRarityColor(stack);
      if (glowCol == 0) {
         return;
      }
      var matrix = context.pose();
      float pulse = stack.hasFoil()
         ? 0.82F + 0.18F * (float)Math.sin((System.currentTimeMillis() * 0.0045) + (sx * 0.17 + sy * 0.23))
         : 0.9F;
      int fill = UiPalette.withAlpha(glowCol, (stack.hasFoil() ? 0.16F : 0.11F) * pulse);
      int border = UiPalette.withAlpha(glowCol, (stack.hasFoil() ? 0.62F : 0.45F) * pulse);
      rectangle.render(
         ShapeProperties.create(matrix, sx, sy, 16.0F, 16.0F)
            .round(3.0F)
            .color(fill)
            .build()
      );
      // Thin crisp cornered border
      rectangle.render(ShapeProperties.create(matrix, sx, sy, 16.0F, 1.0F).round(0.5F).color(border).build());
      rectangle.render(ShapeProperties.create(matrix, sx, sy + 15.0F, 16.0F, 1.0F).round(0.5F).color(border).build());
      rectangle.render(ShapeProperties.create(matrix, sx, sy, 1.0F, 16.0F).round(0.5F).color(border).build());
      rectangle.render(ShapeProperties.create(matrix, sx + 15.0F, sy, 1.0F, 16.0F).round(0.5F).color(border).build());
   }

   public void onRenderContainerEnd(
      AbstractContainerScreen<?> screen,
      GuiGraphics context,
      int leftPos,
      int topPos,
      int imageWidth,
      int imageHeight,
      int mouseX,
      int mouseY
   ) {
      if (!this.isEnabled() || this.shouldSkip(screen)) {
         this.popIfActive(screen, context);
         return;
      }

      long now = System.nanoTime();
      float dt = this.lastFrameNs == 0L ? 0.016F : Mth.clamp((now - this.lastFrameNs) / 1_000_000_000.0F, 0.001F, 0.1F);
      this.lastFrameNs = now;

      if (this.lastContainer != screen) {
         this.lastContainer = screen;
         this.slotInit = false;
         this.smoothSlotAlpha = 0.0F;
      }

      var matrix = context.pose();
      int accent = HudStyleRenderer.getAccentColor();
      int accent2 = HudStyleRenderer.getAccentColorSecondary();

      if (this.containerAccentRim.isValue() && imageWidth > 20 && imageHeight > 20) {
         float fade = this.easeOutCubic(this.rawProgress(screen));
         int c1 = UiPalette.withAlpha(accent, 0.78F * fade);
         int c2 = UiPalette.withAlpha(accent2, 0.62F * fade);
         int soft = UiPalette.withAlpha(accent, 0.16F * fade);
         // Soft top halo
         rectangle.render(
            ShapeProperties.create(matrix, leftPos + 4.0F, topPos - 2.0F, imageWidth - 8.0F, 4.0F)
               .round(2.0F)
               .softness(0.8F)
               .color(soft)
               .build()
         );
         // Gradient top rim bar
         rectangle.render(
            ShapeProperties.create(matrix, leftPos + 6.0F, topPos - 1.0F, imageWidth - 12.0F, 1.5F)
               .round(0.75F)
               .color(c1, c2, c2, c1)
               .build()
         );
         // Subtle bottom accent hairline
         rectangle.render(
            ShapeProperties.create(matrix, leftPos + 14.0F, topPos + imageHeight - 0.5F, imageWidth - 28.0F, 1.0F)
               .round(0.5F)
               .color(UiPalette.withAlpha(accent, 0.35F * fade))
               .build()
         );
      }

      if (this.glidingSlot.isValue()) {
         Slot hovered = ((ContainerScreenAccessor)screen).never$getHoveredSlot();
         boolean hasHover = hovered != null;
         if (hasHover) {
            float tx = leftPos + hovered.x;
            float ty = topPos + hovered.y;
            if (!this.slotInit) {
               this.smoothSlotX = tx;
               this.smoothSlotY = ty;
               this.slotInit = true;
            } else {
               float k = 1.0F - (float)Math.exp(-22.0F * dt);
               this.smoothSlotX = Mth.lerp(k, this.smoothSlotX, tx);
               this.smoothSlotY = Mth.lerp(k, this.smoothSlotY, ty);
            }
            float ak = 1.0F - (float)Math.exp(-18.0F * dt);
            this.smoothSlotAlpha = Mth.lerp(ak, this.smoothSlotAlpha, 1.0F);
         } else {
            float ak = 1.0F - (float)Math.exp(-14.0F * dt);
            this.smoothSlotAlpha = Mth.lerp(ak, this.smoothSlotAlpha, 0.0F);
            if (this.smoothSlotAlpha < 0.02F) {
               this.slotInit = false;
            }
         }

         if (this.slotInit && this.smoothSlotAlpha > 0.02F) {
            float sx = this.smoothSlotX - 1.0F;
            float sy = this.smoothSlotY - 1.0F;
            float size = 18.0F;
            int glowFill = UiPalette.withAlpha(accent, 0.14F * this.smoothSlotAlpha);
            int rimCol = UiPalette.withAlpha(accent, 0.85F * this.smoothSlotAlpha);
            int rimCol2 = UiPalette.withAlpha(0xFFFFFFFF, 0.55F * this.smoothSlotAlpha);
            rectangle.render(
               ShapeProperties.create(matrix, sx, sy, size, size)
                  .round(3.5F)
                  .color(glowFill)
                  .build()
            );
            // Crisp rounded corner border via 4 sleek edges
            rectangle.render(ShapeProperties.create(matrix, sx + 1.0F, sy, size - 2.0F, 1.1F).round(0.5F).color(rimCol, rimCol2, rimCol2, rimCol).build());
            rectangle.render(ShapeProperties.create(matrix, sx + 1.0F, sy + size - 1.1F, size - 2.0F, 1.1F).round(0.5F).color(rimCol).build());
            rectangle.render(ShapeProperties.create(matrix, sx, sy + 1.0F, 1.1F, size - 2.0F).round(0.5F).color(rimCol).build());
            rectangle.render(ShapeProperties.create(matrix, sx + size - 1.1F, sy + 1.0F, 1.1F, size - 2.0F).round(0.5F).color(rimCol).build());
         }
      }

      // Pop right after container UI so tooltips and ShulkerViewer remain razor-sharp
      this.popIfActive(screen, context);
   }

   public void onRenderScreenEnd(Screen screen, GuiGraphics context) {
      this.popIfActive(screen, context);
   }

   private void popIfActive(Screen screen, GuiGraphics context) {
      if (this.activePushedScreen != null && (screen == null || this.activePushedScreen == screen)) {
         try {
            context.pose().popMatrix();
         } catch (Throwable ignored) {
         }
         this.activePushedScreen = null;
      }
   }

   private static int resolveRarityColor(ItemStack stack) {
      Rarity rarity = stack.getRarity();
      if (rarity != null && rarity != Rarity.COMMON) {
         ChatFormatting fmt = rarity.color();
         if (fmt != null && fmt.getColor() != null) {
            return 0xFF000000 | fmt.getColor();
         }
         return switch (rarity) {
            case UNCOMMON -> 0xFFFFFF55;
            case RARE -> 0xFF55FFFF;
            case EPIC -> 0xFFFF55FF;
            default -> 0;
         };
      }
      if (stack.hasFoil()) {
         return 0xFFB07CFF;
      }
      return 0;
   }

   private static int argb(float alpha, int r, int g, int b) {
      int a = Mth.clamp(Math.round(alpha * 255.0F), 0, 255);
      return (a << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
   }
}
