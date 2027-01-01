package dev.nevervisuals.implement.features.modules.effects;

import com.mojang.blaze3d.textures.FilterMode;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.base.util.render.compat.GuiTextureRenderer;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Obsidian 6-sector radial graffiti wheel with subtle background dim (~22%).
 * - Filled sectors display live artwork preview; left-click or key release sprays immediately.
 * - Empty sectors show "+"; left-click empty (or right-click any) opens an inline 4x3 Graffiti Picker.
 */
public class SprayWheelScreen extends Screen implements QuickImports {
   private static final int SLOTS = WorldSprays.WHEEL_SLOTS;
   private static final float WHEEL_RADIUS = 86.0F;
   private static final float CARD_SIZE = 58.0F;

   private final WorldSprays module;
   private final int triggerKey;
   private final long openNs = System.nanoTime();
   private final float[] hoverAnim = new float[SLOTS];
   private long lastFrameNs = System.nanoTime();

   private int hoveredSlot = -1;
   private int pickerSlot = -1; // >= 0 when inline 4x3 picker is open

   public SprayWheelScreen(WorldSprays module, int triggerKey) {
      super(Component.literal("Spray Wheel"));
      this.module = module;
      this.triggerKey = triggerKey;
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public boolean shouldCloseOnEsc() {
      return true;
   }

   @Override
   public void renderBackground(GuiGraphics context, int mouseX, int mouseY, float delta) {
      // Custom light translucent dim drawn directly inside render()
   }

   public void onTriggerKeyReleased() {
      // If user opened the picker overlay, keep screen open so they can freely click an artwork
      if (this.pickerSlot >= 0) {
         return;
      }
      if (this.hoveredSlot >= 0) {
         String name = this.module.getWheelSlot(this.hoveredSlot);
         if (name != null && !name.isEmpty()) {
            this.closeAndSpray(name);
         }
      }
   }

   private void closeAndSpray(String name) {
      if (this.minecraft != null) {
         this.minecraft.setScreen(null);
      }
      this.module.placeSprayByName(name);
   }

   private float openRaw() {
      float elapsedMs = (System.nanoTime() - this.openNs) / 1_000_000.0F;
      return Mth.clamp(elapsedMs / 180.0F, 0.0F, 1.0F);
   }

   private static float easeOutCubic(float t) {
      float f = 1.0F - t;
      return 1.0F - f * f * f;
   }

   private static float easeOutBack(float t) {
      float c1 = 1.55F;
      float c3 = c1 + 1.0F;
      float f = t - 1.0F;
      return 1.0F + c3 * f * f * f + c1 * f * f;
   }

   @Override
   public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
      long now = System.nanoTime();
      float dt = Mth.clamp((now - this.lastFrameNs) / 1_000_000_000.0F, 0.001F, 0.1F);
      this.lastFrameNs = now;

      float raw = this.openRaw();
      float fade = easeOutCubic(raw);
      float pop = easeOutBack(raw);

      int sw = context.guiWidth();
      int sh = context.guiHeight();
      float cx = sw * 0.5F;
      float cy = sh * 0.5F;
      int accent = HudStyleRenderer.getAccentColor();
      var matrix = context.pose();

      // Subtle background dim (~22% opacity dark obsidian)
      int dimAlpha = Math.round(0x38 * fade);
      if (dimAlpha > 0) {
         context.fill(0, 0, sw, sh, (dimAlpha << 24) | 0x06070D);
      }

      if (this.pickerSlot >= 0) {
         this.renderPicker(context, cx, cy, mouseX, mouseY, accent, fade);
         return;
      }

      // Compute hovered sector using distance & nearest center
      this.hoveredSlot = -1;
      float radius = WHEEL_RADIUS * (0.68F + 0.32F * pop);
      float bestDistSq = Float.MAX_VALUE;
      float[] cardX = new float[SLOTS];
      float[] cardY = new float[SLOTS];
      for (int i = 0; i < SLOTS; i++) {
         double ang = Math.toRadians(-90.0 + i * 60.0);
         cardX[i] = cx + (float)Math.cos(ang) * radius;
         cardY[i] = cy + (float)Math.sin(ang) * radius;
         float dx = mouseX - cardX[i];
         float dy = mouseY - cardY[i];
         float dSq = dx * dx + dy * dy;
         if (dSq < 44.0F * 44.0F && dSq < bestDistSq) {
            bestDistSq = dSq;
            this.hoveredSlot = i;
         }
      }

      // Subtle connecting orbit ring behind the 6 sectors
      rectangle.render(
         ShapeProperties.create(matrix, cx - radius - 2.0F, cy - radius - 2.0F, (radius + 2.0F) * 2.0F, (radius + 2.0F) * 2.0F)
            .round(radius + 2.0F)
            .color(UiPalette.withAlpha(0xFF0A0B12, 0.22F * fade))
            .build()
      );
      rectangle.render(
         ShapeProperties.create(matrix, cx - radius, cy - radius, radius * 2.0F, radius * 2.0F)
            .round(radius)
            .color(UiPalette.withAlpha(accent, 0.05F * fade))
            .build()
      );

      FontRenderer nameFont = Fonts.getSize(9, Fonts.Type.INTER_DEFAULT);
      FontRenderer plusFont = Fonts.getSize(22, Fonts.Type.SF_BOLD);
      FontRenderer hubTitle = Fonts.getSize(10, Fonts.Type.SF_BOLD);
      FontRenderer hubSub = Fonts.getSize(8, Fonts.Type.INTER_DEFAULT);

      for (int i = 0; i < SLOTS; i++) {
         boolean hovered = (i == this.hoveredSlot);
         float k = 1.0F - (float)Math.exp(-20.0F * dt);
         this.hoverAnim[i] = Mth.lerp(k, this.hoverAnim[i], hovered ? 1.0F : 0.0F);
         float ha = this.hoverAnim[i];

         float sz = CARD_SIZE * (0.86F + 0.14F * pop) * (1.0F + 0.08F * ha);
         float x = cardX[i] - sz * 0.5F;
         float y = cardY[i] - sz * 0.5F;
         String slotName = this.module.getWheelSlot(i);
         boolean filled = slotName != null && !slotName.isEmpty();

         // Soft hover halo + obsidian card
         if (ha > 0.02F) {
            rectangle.render(
               ShapeProperties.create(matrix, x - 2.0F, y - 2.0F, sz + 4.0F, sz + 4.0F)
                  .round(14.5F)
                  .softness(0.5F)
                  .color(UiPalette.withAlpha(accent, 0.48F * ha * fade))
                  .build()
            );
         }
         rectangle.render(
            ShapeProperties.create(matrix, x - 0.8F, y - 0.8F, sz + 1.6F, sz + 1.6F)
               .round(13.5F)
               .color(UiPalette.withAlpha(hovered ? accent : 0xFFFFFFFF, (hovered ? 0.72F : 0.12F) * fade))
               .build()
         );
         rectangle.render(
            ShapeProperties.create(matrix, x, y, sz, sz)
               .round(13.0F)
               .color(UiPalette.withAlpha(0xFF0E1019, (0.88F + 0.08F * ha) * fade))
               .build()
         );

         if (filled) {
            Identifier tex = this.module.resolveTexture(slotName);
            float imgSize = sz - 18.0F;
            float ix = x + (sz - imgSize) * 0.5F;
            float iy = y + 5.0F;
            GuiTextureRenderer.draw(
               matrix, tex, ix, iy, imgSize, imgSize, 0.0F, 0.0F, 1.0F, 1.0F,
               UiPalette.withAlpha(0xFFFFFFFF, fade), 7.5F, FilterMode.LINEAR
            );
            String label = truncate(slotName, 10);
            nameFont.drawCenteredInRow(matrix, label, x + 2.0F, y + sz - 13.0F, sz - 4.0F, 12.0F, UiPalette.withAlpha(0xFFEBEAF2, fade));
         } else {
            plusFont.drawCenteredInRow(
               matrix, "+", x, y + 3.0F, sz, sz - 15.0F,
               UiPalette.withAlpha(hovered ? accent : 0xFF9EA2B8, fade)
            );
            nameFont.drawCenteredInRow(
               matrix, "Добавить", x + 2.0F, y + sz - 13.0F, sz - 4.0F, 12.0F,
               UiPalette.withAlpha(hovered ? 0xFFFFFFFF : 0xFF9EA2B8, fade)
            );
         }
      }

      // Central obsidian hub showing hovered spray name or hint
      float hubSz = 66.0F * (0.85F + 0.15F * pop);
      float hx = cx - hubSz * 0.5F;
      float hy = cy - hubSz * 0.5F;
      rectangle.render(
         ShapeProperties.create(matrix, hx - 1.0F, hy - 1.0F, hubSz + 2.0F, hubSz + 2.0F)
            .round((hubSz + 2.0F) * 0.5F)
            .color(UiPalette.withAlpha(accent, 0.36F * fade))
            .build()
      );
      rectangle.render(
         ShapeProperties.create(matrix, hx, hy, hubSz, hubSz)
            .round(hubSz * 0.5F)
            .color(UiPalette.withAlpha(0xFF0A0C14, 0.90F * fade))
            .build()
      );

      String title = "ГРАФФИТИ";
      String sub = "ПКМ — менять";
      if (this.hoveredSlot >= 0) {
         String sn = this.module.getWheelSlot(this.hoveredSlot);
         if (sn != null && !sn.isEmpty()) {
            title = truncate(sn, 10);
            sub = "ЛКМ — спрей";
         } else {
            title = "+ Добавить";
            sub = "Секция #" + (this.hoveredSlot + 1);
         }
      }
      hubTitle.drawCenteredInRow(matrix, title, hx + 2.0F, hy + 19.0F, hubSz - 4.0F, 14.0F, UiPalette.withAlpha(0xFFFFFFFF, fade));
      hubSub.drawCenteredInRow(matrix, sub, hx + 2.0F, hy + 34.0F, hubSz - 4.0F, 12.0F, UiPalette.withAlpha(0xFF9EA2B8, fade));
   }

   private void renderPicker(GuiGraphics context, float cx, float cy, int mouseX, int mouseY, int accent, float fade) {
      var matrix = context.pose();
      String[] all = this.module.getAllSprayNames();
      int cols = 4;
      int rows = 3;
      float cellW = 68.0F;
      float cellH = 72.0F;
      float gap = 7.0F;
      float pad = 12.0F;
      float panelW = cols * cellW + (cols - 1) * gap + pad * 2.0F;
      float headerH = 26.0F;
      float footerH = 28.0F;
      float panelH = headerH + rows * cellH + (rows - 1) * gap + footerH + pad * 2.0F;
      float px = cx - panelW * 0.5F;
      float py = cy - panelH * 0.5F;

      // Obsidian picker panel
      rectangle.render(
         ShapeProperties.create(matrix, px - 1.5F, py - 1.5F, panelW + 3.0F, panelH + 3.0F)
            .round(13.5F)
            .color(UiPalette.withAlpha(accent, 0.42F * fade))
            .build()
      );
      rectangle.render(
         ShapeProperties.create(matrix, px, py, panelW, panelH)
            .round(12.0F)
            .color(UiPalette.withAlpha(0xFF0C0E17, 0.94F * fade))
            .build()
      );

      FontRenderer titleFont = Fonts.getSize(11, Fonts.Type.SF_BOLD);
      FontRenderer cellFont = Fonts.getSize(9, Fonts.Type.INTER_DEFAULT);
      titleFont.drawCenteredInRow(matrix, "Выбор граффити — секция #" + (this.pickerSlot + 1), px, py + 7.0F, panelW, 18.0F, UiPalette.withAlpha(0xFFFFFFFF, fade));

      String current = this.module.getWheelSlot(this.pickerSlot);
      float gx = px + pad;
      float gy = py + headerH + pad * 0.5F;

      for (int i = 0; i < all.length && i < cols * rows; i++) {
         int col = i % cols;
         int row = i / cols;
         float x = gx + col * (cellW + gap);
         float y = gy + row * (cellH + gap);
         boolean hov = isInside(mouseX, mouseY, x, y, cellW, cellH);
         boolean selected = all[i].equals(current);

         rectangle.render(
            ShapeProperties.create(matrix, x - 0.8F, y - 0.8F, cellW + 1.6F, cellH + 1.6F)
               .round(9.8F)
               .color(UiPalette.withAlpha(selected || hov ? accent : 0xFFFFFFFF, (selected ? 0.85F : (hov ? 0.55F : 0.10F)) * fade))
               .build()
         );
         rectangle.render(
            ShapeProperties.create(matrix, x, y, cellW, cellH)
               .round(9.0F)
               .color(UiPalette.withAlpha(hov ? 0xFF1A1D2C : 0xFF121420, 0.95F * fade))
               .build()
         );

         Identifier tex = this.module.resolveTexture(all[i]);
         float imgS = 46.0F;
         GuiTextureRenderer.draw(
            matrix, tex, x + (cellW - imgS) * 0.5F, y + 6.0F, imgS, imgS, 0.0F, 0.0F, 1.0F, 1.0F,
            UiPalette.withAlpha(0xFFFFFFFF, fade), 7.0F, FilterMode.LINEAR
         );
         cellFont.drawCenteredInRow(matrix, truncate(all[i], 11), x + 2.0F, y + cellH - 15.0F, cellW - 4.0F, 12.0F, UiPalette.withAlpha(0xFFEBEAF2, fade));
      }

      // Footer buttons: "Очистить слот" & "Назад"
      float btnY = py + panelH - pad - 20.0F;
      float btnW = (panelW - pad * 2.0F - 8.0F) * 0.5F;
      float clearX = px + pad;
      float backX = clearX + btnW + 8.0F;
      boolean clearHov = isInside(mouseX, mouseY, clearX, btnY, btnW, 20.0F);
      boolean backHov = isInside(mouseX, mouseY, backX, btnY, btnW, 20.0F);

      rectangle.render(
         ShapeProperties.create(matrix, clearX, btnY, btnW, 20.0F)
            .round(6.5F)
            .color(UiPalette.withAlpha(clearHov ? 0xFFE11D48 : 0xFF28131A, 0.92F * fade))
            .build()
      );
      titleFont.drawCenteredInRow(matrix, "Очистить слот", clearX, btnY, btnW, 20.0F, UiPalette.withAlpha(clearHov ? 0xFFFFFFFF : 0xFFFF9BB0, fade));

      rectangle.render(
         ShapeProperties.create(matrix, backX, btnY, btnW, 20.0F)
            .round(6.5F)
            .color(UiPalette.withAlpha(backHov ? accent : 0xFF1D2030, 0.92F * fade))
            .build()
      );
      titleFont.drawCenteredInRow(matrix, "Назад", backX, btnY, btnW, 20.0F, UiPalette.withAlpha(backHov ? UiPalette.contrastText(accent) : 0xFFEBEAF2, fade));
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
      double mx = click.x();
      double my = click.y();
      int button = click.button();

      float cx = this.width * 0.5F;
      float cy = this.height * 0.5F;

      if (this.pickerSlot >= 0) {
         if (button != 0) {
            this.pickerSlot = -1;
            return true;
         }
         String[] all = this.module.getAllSprayNames();
         int cols = 4;
         int rows = 3;
         float cellW = 68.0F;
         float cellH = 72.0F;
         float gap = 7.0F;
         float pad = 12.0F;
         float panelW = cols * cellW + (cols - 1) * gap + pad * 2.0F;
         float headerH = 26.0F;
         float footerH = 28.0F;
         float panelH = headerH + rows * cellH + (rows - 1) * gap + footerH + pad * 2.0F;
         float px = cx - panelW * 0.5F;
         float py = cy - panelH * 0.5F;
         float gx = px + pad;
         float gy = py + headerH + pad * 0.5F;

         for (int i = 0; i < all.length && i < cols * rows; i++) {
            int col = i % cols;
            int row = i / cols;
            float x = gx + col * (cellW + gap);
            float y = gy + row * (cellH + gap);
            if (isInside(mx, my, x, y, cellW, cellH)) {
               this.module.setWheelSlot(this.pickerSlot, all[i]);
               this.pickerSlot = -1;
               return true;
            }
         }

         float btnY = py + panelH - pad - 20.0F;
         float btnW = (panelW - pad * 2.0F - 8.0F) * 0.5F;
         float clearX = px + pad;
         float backX = clearX + btnW + 8.0F;
         if (isInside(mx, my, clearX, btnY, btnW, 20.0F)) {
            this.module.setWheelSlot(this.pickerSlot, null);
            this.pickerSlot = -1;
            return true;
         }
         if (isInside(mx, my, backX, btnY, btnW, 20.0F) || !isInside(mx, my, px, py, panelW, panelH)) {
            this.pickerSlot = -1;
            return true;
         }
         return true;
      }

      // Radial wheel mode
      if (this.hoveredSlot >= 0) {
         String slotName = this.module.getWheelSlot(this.hoveredSlot);
         boolean filled = slotName != null && !slotName.isEmpty();
         if (button == 1 || (button == 0 && !filled)) {
            this.pickerSlot = this.hoveredSlot;
            return true;
         }
         if (button == 0) {
            this.closeAndSpray(slotName);
            return true;
         }
      } else if (button == 0 || button == 1) {
         if (this.minecraft != null) {
            this.minecraft.setScreen(null);
         }
         return true;
      }
      return super.mouseClicked(click, doubleClick);
   }

   @Override
   public boolean keyPressed(KeyEvent input) {
      if (input.key() == 256 && this.pickerSlot >= 0) {
         this.pickerSlot = -1;
         return true;
      }
      return super.keyPressed(input);
   }

   private static boolean isInside(double mx, double my, float x, float y, float w, float h) {
      return mx >= x && mx <= x + w && my >= y && my <= y + h;
   }

   private static String truncate(String s, int max) {
      if (s == null || s.length() <= max) {
         return s == null ? "" : s;
      }
      return s.substring(0, max - 1) + "…";
   }
}
