package dev.nevervisuals.implement.features.modules.visuals.swinganim;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Interactive Swing Animation Editor (Bezier curve + dual phase transforms + presets + save/load).
 */
public class SwingAnimScreen extends Screen {
   private final Screen parent;
   private final SwingManager mgr = SwingManager.getInstance();
   private boolean editingEnd = true;
   private int dragBezier = 0; // 1 = start, 2 = end
   private int dragSlider = -1;
   private EditBox presetNameBox;

   private int curveX, curveY, curveSize = 110;
   private int panelX, panelY;

   private static final String[] SLIDER_LABELS = {"Move X", "Move Y", "Move Z", "Rot X", "Rot Y", "Rot Z", "Anchor Y", "Anchor Z"};
   private static final float[] SLIDER_MIN = {-1.5F, -1.5F, -2.0F, -360F, -360F, -180F, -1.5F, -2.0F};
   private static final float[] SLIDER_MAX = {1.5F, 1.5F, 2.0F, 360F, 360F, 180F, 1.5F, 2.0F};

   public SwingAnimScreen(Screen parent) {
      super(Component.literal("Swing Editor"));
      this.parent = parent;
   }

   @Override
   protected void init() {
      this.panelX = Math.max(12, this.width / 2 - 210);
      this.panelY = Math.max(24, this.height / 2 - 115);
      this.curveX = this.panelX + 12;
      this.curveY = this.panelY + 34;

      // Phase toggle
      this.addRenderableWidget(Button.builder(Component.literal(this.editingEnd ? "Фаза: КОНЕЦ" : "Фаза: НАЧАЛО"), b -> {
         this.editingEnd = !this.editingEnd;
         b.setMessage(Component.literal(this.editingEnd ? "Фаза: КОНЕЦ" : "Фаза: НАЧАЛО"));
      }).bounds(this.curveX, this.curveY + this.curveSize + 10, this.curveSize, 18).build());

      this.addRenderableWidget(Button.builder(Component.literal("SwingBack: " + (mgr.isSwingBack() ? "ON" : "OFF")), b -> {
         mgr.setSwingBack(!mgr.isSwingBack());
         b.setMessage(Component.literal("SwingBack: " + (mgr.isSwingBack() ? "ON" : "OFF")));
      }).bounds(this.curveX, this.curveY + this.curveSize + 32, this.curveSize, 18).build());

      // Presets row at bottom
      int px = this.panelX + 12;
      int py = this.panelY + 206;
      for (SwingPreset p : mgr.getBuiltInPresets()) {
         this.addRenderableWidget(Button.builder(Component.literal(p.displayName()), b -> {
            mgr.applyBuiltInPreset(p);
            new SwingPresetFile("autosave").save(mgr);
         }).bounds(px, py, 74, 18).build());
         px += 78;
      }

      this.presetNameBox = new EditBox(this.font, this.panelX + 12, this.panelY + 230, 120, 18, Component.literal("Name"));
      this.presetNameBox.setValue("custom1");
      this.addRenderableWidget(this.presetNameBox);
      this.addRenderableWidget(Button.builder(Component.literal("Сохранить"), b -> {
         String n = this.presetNameBox.getValue().trim();
         if (!n.isEmpty()) {
            mgr.getPresetManager().createPreset(n, mgr);
            new SwingPresetFile("autosave").save(mgr);
         }
      }).bounds(this.panelX + 136, this.panelY + 230, 70, 18).build());
      this.addRenderableWidget(Button.builder(Component.literal("Рандом"), b -> mgr.generateRandomAnimation())
         .bounds(this.panelX + 210, this.panelY + 230, 62, 18).build());
      this.addRenderableWidget(Button.builder(Component.literal("Сброс"), b -> mgr.applyBuiltInPreset(mgr.getBuiltInPresets().get(0)))
         .bounds(this.panelX + 276, this.panelY + 230, 56, 18).build());
      this.addRenderableWidget(Button.builder(Component.literal("Готово"), b -> this.onClose())
         .bounds(this.panelX + 336, this.panelY + 230, 72, 18).build());
   }

   private SwingPhase activePhase() {
      return this.editingEnd ? mgr.getEndPhase() : mgr.getStartPhase();
   }

   private float getSliderVal(int i) {
      SwingPhase p = activePhase();
      return switch (i) {
         case 0 -> p.moveX; case 1 -> p.moveY; case 2 -> p.moveZ;
         case 3 -> p.rotateX; case 4 -> p.rotateY; case 5 -> p.rotateZ;
         case 6 -> p.anchorY; default -> p.anchorZ;
      };
   }

   private void setSliderVal(int i, float v) {
      SwingPhase p = activePhase();
      switch (i) {
         case 0 -> p.moveX = v; case 1 -> p.moveY = v; case 2 -> p.moveZ = v;
         case 3 -> p.rotateX = v; case 4 -> p.rotateY = v; case 5 -> p.rotateZ = v;
         case 6 -> p.anchorY = v; default -> p.anchorZ = v;
      }
   }

   @Override
   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      g.fill(0, 0, this.width, this.height, 0xB80A0B10);
      g.fill(this.panelX, this.panelY, this.panelX + 420, this.panelY + 258, 0xE612141E);
      g.drawCenteredString(this.font, "§bSwing Editor §7— " + mgr.getCurrentPresetName(), this.panelX + 210, this.panelY + 10, 0xFFF4F4F7);

      // Draw Bezier box
      g.fill(curveX, curveY, curveX + curveSize, curveY + curveSize, 0xFF1A1D2A);
      for (int i = 0; i <= 4; i++) {
         int gx = curveX + (curveSize * i) / 4;
         int gy = curveY + (curveSize * i) / 4;
         g.fill(gx, curveY, gx + 1, curveY + curveSize, 0x22FFFFFF);
         g.fill(curveX, gy, curveX + curveSize, gy + 1, 0x22FFFFFF);
      }
      // Draw curve polyline
      for (int i = 0; i < 40; i++) {
         float t = i / 39.0F;
         float y = SwingManager.easeBezier(t, mgr.bezierStartX, 1.0F - mgr.bezierStartY, mgr.bezierEndX, 1.0F - mgr.bezierEndY);
         int px = curveX + Math.round(t * curveSize);
         int py = curveY + Math.round((1.0F - Mth.clamp(y, -0.3F, 1.3F)) * curveSize);
         g.fill(px - 1, py - 1, px + 1, py + 1, 0xFF38BDF8);
      }
      int s1x = curveX + Math.round(mgr.bezierStartX * curveSize);
      int s1y = curveY + Math.round(mgr.bezierStartY * curveSize);
      int s2x = curveX + Math.round(mgr.bezierEndX * curveSize);
      int s2y = curveY + Math.round(mgr.bezierEndY * curveSize);
      g.fill(s1x - 4, s1y - 4, s1x + 4, s1y + 4, 0xFFFF6B6B);
      g.fill(s2x - 4, s2y - 4, s2x + 4, s2y + 4, 0xFF4ADE80);

      // Draw Sliders
      int sx = this.panelX + 140;
      int sw = 264;
      for (int i = 0; i < SLIDER_LABELS.length; i++) {
         int sy = this.panelY + 34 + i * 21;
         float val = getSliderVal(i);
         float norm = Mth.clamp((val - SLIDER_MIN[i]) / (SLIDER_MAX[i] - SLIDER_MIN[i]), 0.0F, 1.0F);
         g.fill(sx, sy + 9, sx + sw, sy + 14, 0xFF232738);
         g.fill(sx, sy + 9, sx + Math.round(sw * norm), sy + 14, 0xFF38BDF8);
         g.drawString(this.font, SLIDER_LABELS[i] + ": " + String.format(java.util.Locale.ROOT, "%.2f", val), sx, sy - 1, 0xFFE2E6F0);
      }

      super.render(g, mouseX, mouseY, partialTick);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      double mx = event.x(), my = event.y();
      int s1x = curveX + Math.round(mgr.bezierStartX * curveSize);
      int s1y = curveY + Math.round(mgr.bezierStartY * curveSize);
      int s2x = curveX + Math.round(mgr.bezierEndX * curveSize);
      int s2y = curveY + Math.round(mgr.bezierEndY * curveSize);
      if (Math.hypot(mx - s1x, my - s1y) < 9) { dragBezier = 1; return true; }
      if (Math.hypot(mx - s2x, my - s2y) < 9) { dragBezier = 2; return true; }
      int sx = this.panelX + 140;
      int sw = 264;
      for (int i = 0; i < SLIDER_LABELS.length; i++) {
         int sy = this.panelY + 34 + i * 21;
         if (mx >= sx && mx <= sx + sw && my >= sy && my <= sy + 18) {
            dragSlider = i;
            updateSlider(mx, sx, sw);
            return true;
         }
      }
      return super.mouseClicked(event, doubleClick);
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
      if (dragBezier == 1) {
         mgr.bezierStartX = Mth.clamp((float)(event.x() - curveX) / curveSize, 0.0F, 1.0F);
         mgr.bezierStartY = Mth.clamp((float)(event.y() - curveY) / curveSize, -0.3F, 1.3F);
         return true;
      }
      if (dragBezier == 2) {
         mgr.bezierEndX = Mth.clamp((float)(event.x() - curveX) / curveSize, 0.0F, 1.0F);
         mgr.bezierEndY = Mth.clamp((float)(event.y() - curveY) / curveSize, -0.3F, 1.3F);
         return true;
      }
      if (dragSlider >= 0) {
         updateSlider(event.x(), this.panelX + 140, 264);
         return true;
      }
      return super.mouseDragged(event, dx, dy);
   }

   private void updateSlider(double mx, int sx, int sw) {
      float t = Mth.clamp((float)(mx - sx) / sw, 0.0F, 1.0F);
      float v = SLIDER_MIN[dragSlider] + t * (SLIDER_MAX[dragSlider] - SLIDER_MIN[dragSlider]);
      setSliderVal(dragSlider, v);
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent event) {
      if (dragBezier != 0 || dragSlider >= 0) {
         new SwingPresetFile("autosave").save(mgr);
      }
      dragBezier = 0;
      dragSlider = -1;
      return super.mouseReleased(event);
   }

   @Override
   public void onClose() {
      new SwingPresetFile("autosave").save(mgr);
      if (this.minecraft != null) {
         this.minecraft.setScreen(this.parent);
      }
   }
}
