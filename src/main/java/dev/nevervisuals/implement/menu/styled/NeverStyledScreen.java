package dev.nevervisuals.implement.menu.styled;

import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.render.compat.GuiMatrixCompat;
import dev.nevervisuals.base.util.render.compat.GuiRenderFlusher;
import dev.nevervisuals.core.Main;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Unified NeverVisuals theme-synced base screen for all custom editors & galleries.
 * Zero vanilla Button / EditBox widgets — pure ShapeProperties + Inter fonts + UiPalette.
 */
public abstract class NeverStyledScreen extends Screen implements QuickImports {
   protected final Screen parent;
   protected final List<StyledHit> hits = new ArrayList<>();
   protected final List<TextField> textFields = new ArrayList<>();
   protected TextField focusedField = null;

   protected float winX;
   protected float winY;
   protected float winW;
   protected float winH;

   private float lastMx;
   private float lastMy;

   protected record StyledHit(float x, float y, float w, float h, Runnable leftClick, Runnable rightClick) {
      boolean contains(double mx, double my) {
         return mx >= this.x && mx <= this.x + this.w && my >= this.y && my <= this.y + this.h;
      }
   }

   public static final class TextField {
      public String value;
      public final String placeholder;
      public final int maxLen;
      public float x, y, w, h;
      public Runnable onChange;

      public TextField(String initial, String placeholder, int maxLen) {
         this.value = initial != null ? initial : "";
         this.placeholder = placeholder != null ? placeholder : "";
         this.maxLen = maxLen;
      }
   }

   protected NeverStyledScreen(Screen parent, String title) {
      super(Component.literal(title));
      this.parent = parent;
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   protected void computeWindow(float desiredW, float desiredH) {
      this.winW = Math.min(desiredW, Math.max(240.0F, this.width - 20.0F));
      this.winH = Math.min(desiredH, Math.max(180.0F, this.height - 20.0F));
      this.winX = (this.width - this.winW) * 0.5F;
      this.winY = (this.height - this.winH) * 0.5F;
   }

   protected void registerHit(float x, float y, float w, float h, Runnable action) {
      this.hits.add(new StyledHit(x, y, w, h, action, null));
   }

   protected void registerHit(float x, float y, float w, float h, Runnable leftClick, Runnable rightClick) {
      this.hits.add(new StyledHit(x, y, w, h, leftClick, rightClick));
   }

   protected void registerClippedHit(
      float x, float y, float w, float h,
      float minX, float minY, float maxX, float maxY,
      Runnable leftClick, Runnable rightClick
   ) {
      float x0 = Math.max(x, minX);
      float y0 = Math.max(y, minY);
      float x1 = Math.min(x + w, maxX);
      float y1 = Math.min(y + h, maxY);
      if (x1 > x0 && y1 > y0) {
         this.hits.add(new StyledHit(x0, y0, x1 - x0, y1 - y0, leftClick, rightClick));
      }
   }

   @Override
   public void renderBackground(GuiGraphics context, int mouseX, int mouseY, float delta) {
      // Suppress vanilla 1.21.11 deferred blur backdrop so custom screen renders cleanly on top
   }

   protected void drawBackdrop(Object matrix, float dimAlpha) {
      rectangle.render(
         ShapeProperties.create(matrix, 0.0F, 0.0F, this.width, this.height)
            .color(UiPalette.withAlpha(0xFF05060A, dimAlpha))
            .build()
      );
   }

   protected void drawWindowShell(Object matrix, UiPalette p, String title, String subtitle, Identifier icon) {
      // Soft drop shadow
      rectangle.render(
         ShapeProperties.create(matrix, this.winX - 3.0F, this.winY - 1.5F, this.winW + 6.0F, this.winH + 6.0F)
            .round(p.windowRound + 2.5F)
            .color(0x55000000)
            .build()
      );
      // Main themed window
      rectangle.render(
         ShapeProperties.create(matrix, this.winX, this.winY, this.winW, this.winH)
            .round(p.windowRound)
            .thickness(p.windowOutlineThickness)
            .outlineColor(p.windowOutline)
            .color(p.windowBgTop)
            .build()
      );
      // Top header strip
      float headerH = 38.0F;
      rectangle.render(
         ShapeProperties.create(matrix, this.winX + 1.0F, this.winY + 1.0F, this.winW - 2.0F, headerH - 1.0F)
            .round(p.windowRound - 1.0F, p.windowRound - 1.0F, 0.0F, 0.0F)
            .color(p.sidebarBg)
            .build()
      );
      rectangle.render(
         ShapeProperties.create(matrix, this.winX + 10.0F, this.winY + headerH, this.winW - 20.0F, 0.7F)
            .color(p.divider)
            .build()
      );

      // Logo / Icon tile
      float tileS = 22.0F;
      float tileX = this.winX + 10.0F;
      float tileY = this.winY + (headerH - tileS) * 0.5F;
      rectangle.render(
         ShapeProperties.create(matrix, tileX, tileY, tileS, tileS)
            .round(6.5F)
            .thickness(0.7F)
            .outlineColor(UiPalette.withAlpha(p.accent, 0.50F))
            .color(UiPalette.withAlpha(p.accent, 0.16F))
            .build()
      );
      UiPalette.drawIcon(matrix, icon != null ? icon : UiIcons.NEVER_LOGO, tileX + 4.5F, tileY + 4.5F, 13.0F, 13.0F, p.accent);

      FontRenderer tf = Fonts.getSize(13, Fonts.Type.INTER_BOLD);
      FontRenderer sf = Fonts.getSize(10, Fonts.Type.INTER_DEFAULT);
      float textX = tileX + tileS + 8.0F;
      tf.drawLeftInRow(matrix, title, textX, this.winY + 2.0F, headerH * 0.62F, p.textPrimary);
      if (subtitle != null && !subtitle.isEmpty()) {
         sf.drawLeftInRow(matrix, subtitle, textX, this.winY + headerH * 0.44F, headerH * 0.52F, p.textMuted);
      }

      // Styled close button (top right)
      float closeS = 20.0F;
      float closeX = this.winX + this.winW - closeS - 10.0F;
      float closeY = this.winY + (headerH - closeS) * 0.5F;
      boolean closeHov = this.isHovered(closeX, closeY, closeS, closeS);
      rectangle.render(
         ShapeProperties.create(matrix, closeX, closeY, closeS, closeS)
            .round(6.0F)
            .thickness(0.65F)
            .outlineColor(closeHov ? 0xAAFF5A5A : p.ctrlBorder)
            .color(closeHov ? 0x38FF5A5A : p.ctrlBg)
            .build()
      );
      UiPalette.drawIcon(matrix, UiIcons.OUTLINE_CLOSE, closeX + 5.5F, closeY + 5.5F, 9.0F, 9.0F, closeHov ? 0xFFFF8888 : p.textSecondary);
      this.registerHit(closeX, closeY, closeS, closeS, this::onClose);
   }

   protected float drawPillButton(
      Object matrix, UiPalette p, float x, float y, float w, float h, String label, boolean active, boolean danger, Runnable onClick
   ) {
      boolean hov = this.isHovered(x, y, w, h);
      int fill;
      int border;
      int textCol;
      if (danger) {
         fill = hov ? 0x44FF4E5A : 0x26FF4E5A;
         border = hov ? 0xCCFF5A65 : 0x77FF5A65;
         textCol = hov ? 0xFFFFB2B8 : 0xFFFF7A85;
      } else if (active) {
         fill = p.accent;
         border = UiPalette.lerp(p.accent, 0xFFFFFFFF, 0.25F);
         textCol = UiPalette.contrastText(p.accent);
      } else {
         fill = hov ? UiPalette.lerp(p.ctrlBg, 0xFFFFFFFF, 0.08F) : p.ctrlBg;
         border = hov ? UiPalette.withAlpha(p.accent, 0.55F) : p.ctrlBorder;
         textCol = hov ? p.textPrimary : p.textSecondary;
      }
      float r = Math.min(6.5F, h * 0.45F);
      rectangle.render(
         ShapeProperties.create(matrix, x, y, w, h)
            .round(r)
            .thickness(0.65F)
            .outlineColor(border)
            .color(fill)
            .build()
      );
      Fonts.getSize(10, Fonts.Type.INTER_BOLD).drawCenteredInRow(matrix, label, x, y, w, h, textCol);
      if (onClick != null) {
         this.registerHit(x, y, w, h, onClick);
      }
      return w;
   }

   protected void drawTextField(Object matrix, UiPalette p, TextField field, float x, float y, float w, float h) {
      field.x = x;
      field.y = y;
      field.w = w;
      field.h = h;
      boolean focused = this.focusedField == field;
      rectangle.render(
         ShapeProperties.create(matrix, x, y, w, h)
            .round(6.5F)
            .thickness(focused ? 0.85F : 0.65F)
            .outlineColor(focused ? p.accent : p.ctrlBorder)
            .color(p.ctrlBg)
            .build()
      );
      FontRenderer f = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);
      boolean empty = field.value.isEmpty();
      String disp = empty && !focused ? field.placeholder : field.value;
      float avail = Math.max(20.0F, w - 16.0F);
      if (!empty) {
         while (!disp.isEmpty() && f.getStringWidth(disp) > avail) {
            disp = disp.substring(disp.offsetByCodePoints(0, 1));
         }
      }
      f.drawLeftInRow(matrix, disp, x + 7.5F, y, h, empty && !focused ? p.textMuted : p.textPrimary);
      if (focused && (System.currentTimeMillis() / 500L) % 2L == 0L) {
         float cx = x + 7.5F + f.getStringWidth(disp) + 1.0F;
         rectangle.render(ShapeProperties.create(matrix, cx, y + (h - 10.0F) * 0.5F, 1.0F, 10.0F).color(p.accent).build());
      }
      this.registerHit(x, y, w, h, () -> this.focusedField = field);
   }

   protected void drawSliderRow(Object matrix, UiPalette p, float x, float y, float w, String label, float value, float min, float max, String format) {
      FontRenderer lf = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
      String valStr = String.format(Locale.ROOT, format, value);
      float vw = lf.getStringWidth(valStr);
      lf.drawString(matrix, label, x, y, p.textSecondary);
      lf.drawString(matrix, valStr, x + w - vw, y, p.accent);

      float trackY = y + 11.5F;
      float trackH = 3.2F;
      float ratio = max > min ? Math.clamp((value - min) / (max - min), 0.0F, 1.0F) : 0.0F;
      rectangle.render(ShapeProperties.create(matrix, x, trackY, w, trackH).round(1.6F).color(0x2EFFFFFF).build());
      rectangle.render(ShapeProperties.create(matrix, x, trackY, Math.max(trackH, w * ratio), trackH).round(1.6F).color(p.accent).build());
      float knob = 7.5F;
      float kx = x + Math.clamp(w * ratio - knob * 0.5F, 0.0F, w - knob);
      float ky = trackY + (trackH - knob) * 0.5F;
      rectangle.render(
         ShapeProperties.create(matrix, kx, ky, knob, knob)
            .round(knob * 0.5F)
            .thickness(1.2F)
            .outlineColor(p.accent)
            .color(UiPalette.contrastText(p.accent))
            .build()
      );
   }

   protected void pushScissor(Object matrix, float x, float y, float w, float h) {
      Main.getInstance().getScissorManager().push(GuiMatrixCompat.positionMatrix(matrix), x, y, w, h);
   }

   protected void popScissor() {
      Main.getInstance().getScissorManager().pop();
   }

   protected boolean isHovered(float x, float y, float w, float h) {
      return this.lastMx >= x && this.lastMx <= x + w && this.lastMy >= y && this.lastMy <= y + h;
   }

   @Override
   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      if (mc != null && mc.gameRenderer instanceof GuiRenderFlusher flusher) {
         flusher.never$flushExtractedGui();
      }
      this.lastMx = mouseX;
      this.lastMy = mouseY;
      this.hits.clear();
      this.drawBackdrop(g.pose(), 0.58F);
      this.renderStyled(g, UiPalette.current(), mouseX, mouseY, partialTick);
   }

   protected abstract void renderStyled(GuiGraphics g, UiPalette p, int mouseX, int mouseY, float partialTick);

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      double mx = event.x();
      double my = event.y();
      int btn = event.button();
      this.focusedField = null;
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         StyledHit h = this.hits.get(i);
         if (h.contains(mx, my)) {
            if (btn == 1 && h.rightClick != null) {
               h.rightClick.run();
               return true;
            }
            if (btn == 0 && h.leftClick != null) {
               h.leftClick.run();
               return true;
            }
         }
      }
      return super.mouseClicked(event, doubleClick);
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      int code = event.input();
      if (this.focusedField != null) {
         if (code == GLFW.GLFW_KEY_ESCAPE || code == GLFW.GLFW_KEY_ENTER) {
            this.focusedField = null;
            return true;
         }
         if (code == GLFW.GLFW_KEY_BACKSPACE && !this.focusedField.value.isEmpty()) {
            this.focusedField.value = this.focusedField.value.substring(0, this.focusedField.value.length() - 1);
            if (this.focusedField.onChange != null) this.focusedField.onChange.run();
            return true;
         }
         if (code == GLFW.GLFW_KEY_V && (event.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0 && this.minecraft != null) {
            String clip = this.minecraft.keyboardHandler.getClipboard();
            if (clip != null && !clip.isEmpty()) {
               String combined = this.focusedField.value + clip.replace("\n", "").replace("\r", "");
               this.focusedField.value = combined.length() > this.focusedField.maxLen
                  ? combined.substring(0, this.focusedField.maxLen) : combined;
               if (this.focusedField.onChange != null) this.focusedField.onChange.run();
            }
            return true;
         }
         return true;
      }
      if (code == GLFW.GLFW_KEY_ESCAPE) {
         this.onClose();
         return true;
      }
      return super.keyPressed(event);
   }

   @Override
   public boolean charTyped(CharacterEvent event) {
      if (this.focusedField != null && event.isAllowedChatCharacter()) {
         String s = event.codepointAsString();
         if (!s.isEmpty() && this.focusedField.value.length() < this.focusedField.maxLen) {
            this.focusedField.value += s;
            if (this.focusedField.onChange != null) this.focusedField.onChange.run();
         }
         return true;
      }
      return super.charTyped(event);
   }

   @Override
   public void onClose() {
      if (this.minecraft != null) {
         this.minecraft.setScreen(this.parent);
      }
   }
}
