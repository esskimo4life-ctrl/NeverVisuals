package dev.nevervisuals.implement.features.modules.visuals.swinganim;

import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.implement.menu.styled.NeverStyledScreen;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.Mth;

/**
 * Theme-synced interactive Swing Animation Editor (Bezier curve + dual phases + presets).
 */
public class SwingAnimScreen extends NeverStyledScreen {
   private final SwingManager mgr = SwingManager.getInstance();
   private final TextField presetNameField = new TextField("custom1", "Имя пресета...", 24);
   private boolean editingEnd = true;
   private int dragBezier = 0; // 1 = start, 2 = end
   private int dragSlider = -1;

   private float curveX, curveY, curveSize = 128.0F;
   private float sliderX, sliderW, sliderBaseY;

   private static final String[] SLIDER_LABELS = {"Move X", "Move Y", "Move Z", "Rot X", "Rot Y", "Rot Z", "Anchor Y", "Anchor Z"};
   private static final float[] SLIDER_MIN = {-1.5F, -1.5F, -2.0F, -360F, -360F, -180F, -1.5F, -2.0F};
   private static final float[] SLIDER_MAX = {1.5F, 1.5F, 2.0F, 360F, 360F, 180F, 1.5F, 2.0F};

   public SwingAnimScreen(Screen parent) {
      super(parent, "Swing Editor");
   }

   private SwingPhase activePhase() {
      return this.editingEnd ? this.mgr.getEndPhase() : this.mgr.getStartPhase();
   }

   private float getSliderVal(int i) {
      SwingPhase p = this.activePhase();
      return switch (i) {
         case 0 -> p.moveX; case 1 -> p.moveY; case 2 -> p.moveZ;
         case 3 -> p.rotateX; case 4 -> p.rotateY; case 5 -> p.rotateZ;
         case 6 -> p.anchorY; default -> p.anchorZ;
      };
   }

   private void setSliderVal(int i, float v) {
      SwingPhase p = this.activePhase();
      switch (i) {
         case 0 -> p.moveX = v; case 1 -> p.moveY = v; case 2 -> p.moveZ = v;
         case 3 -> p.rotateX = v; case 4 -> p.rotateY = v; case 5 -> p.rotateZ = v;
         case 6 -> p.anchorY = v; default -> p.anchorZ = v;
      }
   }

   @Override
   protected void renderStyled(GuiGraphics g, UiPalette p, int mouseX, int mouseY, float partialTick) {
      this.computeWindow(520.0F, 316.0F);
      Object m = g.pose();
      this.drawWindowShell(m, p, "Swing Editor", "Пресет: " + this.mgr.getCurrentPresetName(), UiIcons.OUTLINE_LAYERS);

      float pad = 10.0F;
      float ix = this.winX + pad;
      float innerW = this.winW - pad * 2.0F;
      float topY = this.winY + 46.0F;

      // Left column: Bezier curve card + Phase & SwingBack controls
      float leftW = 152.0F;
      p.drawCard(m, ix, topY, leftW, 204.0F, false, false);
      Fonts.getSize(10, Fonts.Type.INTER_BOLD).drawCenteredInRow(m, "Кривая Безье", ix, topY + 4.0F, leftW, 14.0F, p.textSecondary);

      this.curveX = ix + 12.0F;
      this.curveY = topY + 22.0F;
      this.curveSize = leftW - 24.0F;
      rectangle.render(
         ShapeProperties.create(m, this.curveX, this.curveY, this.curveSize, this.curveSize)
            .round(6.0F)
            .thickness(0.65F)
            .outlineColor(p.ctrlBorder)
            .color(0x5508090D)
            .build()
      );
      for (int i = 1; i < 4; i++) {
         float gx = this.curveX + (this.curveSize * i) / 4.0F;
         float gy = this.curveY + (this.curveSize * i) / 4.0F;
         rectangle.render(ShapeProperties.create(m, gx, this.curveY, 0.5F, this.curveSize).color(0x1EFFFFFF).build());
         rectangle.render(ShapeProperties.create(m, this.curveX, gy, this.curveSize, 0.5F).color(0x1EFFFFFF).build());
      }
      // Curve points
      for (int i = 0; i <= 40; i++) {
         float t = i / 40.0F;
         float y = SwingManager.easeBezier(t, this.mgr.bezierStartX, 1.0F - this.mgr.bezierStartY, this.mgr.bezierEndX, 1.0F - this.mgr.bezierEndY);
         float px = this.curveX + t * this.curveSize - 1.25F;
         float py = this.curveY + (1.0F - Mth.clamp(y, -0.25F, 1.25F)) * this.curveSize - 1.25F;
         rectangle.render(ShapeProperties.create(m, px, py, 2.5F, 2.5F).round(1.25F).color(p.accent).build());
      }
      float s1x = this.curveX + this.mgr.bezierStartX * this.curveSize;
      float s1y = this.curveY + this.mgr.bezierStartY * this.curveSize;
      float s2x = this.curveX + this.mgr.bezierEndX * this.curveSize;
      float s2y = this.curveY + this.mgr.bezierEndY * this.curveSize;
      rectangle.render(ShapeProperties.create(m, s1x - 4.5F, s1y - 4.5F, 9.0F, 9.0F).round(4.5F).thickness(1.0F).outlineColor(0xFFFFFFFF).color(0xFFFF5E6C).build());
      rectangle.render(ShapeProperties.create(m, s2x - 4.5F, s2y - 4.5F, 9.0F, 9.0F).round(4.5F).thickness(1.0F).outlineColor(0xFFFFFFFF).color(0xFF4ADE80).build());

      // Phase pills
      float phY = this.curveY + this.curveSize + 8.0F;
      float halfW = (this.curveSize - 4.0F) * 0.5F;
      this.drawPillButton(m, p, this.curveX, phY, halfW, 18.0F, "Начало", !this.editingEnd, false, () -> this.editingEnd = false);
      this.drawPillButton(m, p, this.curveX + halfW + 4.0F, phY, halfW, 18.0F, "Конец", this.editingEnd, false, () -> this.editingEnd = true);

      float sbY = phY + 23.0F;
      Fonts.getSize(10, Fonts.Type.INTER_BOLD).drawLeftInRow(m, "SwingBack", this.curveX, sbY, 16.0F, p.textSecondary);
      p.drawSwitch(m, this.curveX + this.curveSize - 24.0F, sbY + 1.25F, this.mgr.isSwingBack());
      this.registerHit(this.curveX, sbY, this.curveSize, 16.0F, () -> {
         this.mgr.setSwingBack(!this.mgr.isSwingBack());
         new SwingPresetFile("autosave").save(this.mgr);
      });

      // Right column: 8 sleek sliders card
      float rightX = ix + leftW + 8.0F;
      float rightW = innerW - leftW - 8.0F;
      p.drawCard(m, rightX, topY, rightW, 204.0F, false, false);
      this.sliderX = rightX + 12.0F;
      this.sliderW = rightW - 24.0F;
      this.sliderBaseY = topY + 10.0F;
      for (int i = 0; i < SLIDER_LABELS.length; i++) {
         float sy = this.sliderBaseY + i * 23.5F;
         this.drawSliderRow(m, p, this.sliderX, sy, this.sliderW, SLIDER_LABELS[i], this.getSliderVal(i), SLIDER_MIN[i], SLIDER_MAX[i], "%.2f");
      }

      // Built-in presets row
      float prY = topY + 212.0F;
      float pGap = 5.0F;
      var presets = this.mgr.getBuiltInPresets();
      float pw = (innerW - pGap * (presets.size() - 1)) / Math.max(1, presets.size());
      for (int i = 0; i < presets.size(); i++) {
         SwingPreset pr = presets.get(i);
         boolean active = pr.displayName().equalsIgnoreCase(this.mgr.getCurrentPresetName());
         this.drawPillButton(m, p, ix + i * (pw + pGap), prY, pw, 20.0F, pr.displayName(), active, false, () -> {
            this.mgr.applyBuiltInPreset(pr);
            new SwingPresetFile("autosave").save(this.mgr);
         });
      }

      // Bottom save/actions bar
      float botY = prY + 26.0F;
      float inputW = innerW - 270.0F;
      this.drawTextField(m, p, this.presetNameField, ix, botY, inputW, 20.0F);
      float ax = ix + inputW + 6.0F;
      ax += this.drawPillButton(m, p, ax, botY, 72.0F, 20.0F, "Сохранить", false, false, () -> {
         String n = this.presetNameField.value.trim();
         if (!n.isEmpty()) {
            this.mgr.getPresetManager().createPreset(n, this.mgr);
            new SwingPresetFile("autosave").save(this.mgr);
         }
      }) + 5.0F;
      ax += this.drawPillButton(m, p, ax, botY, 62.0F, 20.0F, "Рандом", false, false, this.mgr::generateRandomAnimation) + 5.0F;
      ax += this.drawPillButton(m, p, ax, botY, 54.0F, 20.0F, "Сброс", false, false,
         () -> this.mgr.applyBuiltInPreset(this.mgr.getBuiltInPresets().get(0))) + 5.0F;
      this.drawPillButton(m, p, ax, botY, 66.0F, 20.0F, "Готово", true, false, this::onClose);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      if (event.button() == 0) {
         double mx = event.x(), my = event.y();
         float s1x = this.curveX + this.mgr.bezierStartX * this.curveSize;
         float s1y = this.curveY + this.mgr.bezierStartY * this.curveSize;
         float s2x = this.curveX + this.mgr.bezierEndX * this.curveSize;
         float s2y = this.curveY + this.mgr.bezierEndY * this.curveSize;
         if (Math.hypot(mx - s1x, my - s1y) < 10.0) { this.dragBezier = 1; return true; }
         if (Math.hypot(mx - s2x, my - s2y) < 10.0) { this.dragBezier = 2; return true; }
         for (int i = 0; i < SLIDER_LABELS.length; i++) {
            float sy = this.sliderBaseY + i * 23.5F;
            if (mx >= this.sliderX && mx <= this.sliderX + this.sliderW && my >= sy && my <= sy + 20.0F) {
               this.dragSlider = i;
               this.updateSlider(mx);
               return true;
            }
         }
      }
      return super.mouseClicked(event, doubleClick);
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
      if (this.dragBezier == 1) {
         this.mgr.bezierStartX = Mth.clamp((float)(event.x() - this.curveX) / this.curveSize, 0.0F, 1.0F);
         this.mgr.bezierStartY = Mth.clamp((float)(event.y() - this.curveY) / this.curveSize, -0.25F, 1.25F);
         return true;
      }
      if (this.dragBezier == 2) {
         this.mgr.bezierEndX = Mth.clamp((float)(event.x() - this.curveX) / this.curveSize, 0.0F, 1.0F);
         this.mgr.bezierEndY = Mth.clamp((float)(event.y() - this.curveY) / this.curveSize, -0.25F, 1.25F);
         return true;
      }
      if (this.dragSlider >= 0) {
         this.updateSlider(event.x());
         return true;
      }
      return super.mouseDragged(event, dx, dy);
   }

   private void updateSlider(double mx) {
      float t = Mth.clamp((float)(mx - this.sliderX) / Math.max(1.0F, this.sliderW), 0.0F, 1.0F);
      float v = SLIDER_MIN[this.dragSlider] + t * (SLIDER_MAX[this.dragSlider] - SLIDER_MIN[this.dragSlider]);
      this.setSliderVal(this.dragSlider, v);
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent event) {
      if (this.dragBezier != 0 || this.dragSlider >= 0) {
         new SwingPresetFile("autosave").save(this.mgr);
      }
      this.dragBezier = 0;
      this.dragSlider = -1;
      return super.mouseReleased(event);
   }

   @Override
   public void onClose() {
      new SwingPresetFile("autosave").save(this.mgr);
      super.onClose();
   }
}
