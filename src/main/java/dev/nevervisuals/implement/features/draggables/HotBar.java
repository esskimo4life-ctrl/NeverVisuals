package dev.nevervisuals.implement.features.draggables;
import dev.nevervisuals.base.util.render.ModernHudStyle;

import java.util.Locale;
import java.util.Objects;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.pipeline.HudRenderPipeline;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.core.perftest.HudProfiler;
import dev.nevervisuals.mixins.accessor.HudAccessor;

public class HotBar extends AbstractDraggable {
   private float selectItemX = Float.NaN;
   private long lastFrameNs = 0L;
   private final String[] cachedBindNames = new String[9];
   private boolean cachedShowBinds = false;
   private boolean cachedIsSpectator = false;
   private boolean cachedIsCreative = false;
   private String cachedExpLevel = "0";

   public HotBar() {
      super("HotBar", 0, 50, 182, 22, false);
   }

   @Override
   public void tick() {
      if (mc.player != null) {
         this.cachedShowBinds = dev.nevervisuals.implement.features.modules.hud.HotBar.getInstance().getShowBinds().isValue();
         this.cachedIsSpectator = mc.player.isSpectator();
         this.cachedIsCreative = mc.player.isCreative();
         this.cachedExpLevel = String.valueOf(mc.player.experienceLevel);
         if (this.cachedShowBinds && mc.options.keyHotbarSlots != null) {
            FontRenderer bindFont = Fonts.getSize(11, Fonts.Type.SF_BOLD);
            float maxLabelWidth = 16.0F;

            for (int i = 0; i < 9 && i < mc.options.keyHotbarSlots.length; i++) {
               String name = this.getCompactHotbarBindName(mc.options.keyHotbarSlots[i]);
               if (name != null && !name.isEmpty() && !name.equalsIgnoreCase("NONE")) {
                  while (bindFont.getStringWidth(name) > 16.0F && name.length() > 1) {
                     name = name.substring(0, name.length() - 1);
                  }
               }

               this.cachedBindNames[i] = name;
            }
         }
      }
   }

   @Override
   public void validPosition() {
      if (mc != null && mc.getWindow() != null) {
         float scale = this.getDraggableScale();
         this.setX((mc.getWindow().getGuiScaledWidth() - this.getWidth()) / 2);
         this.setY(Math.round(mc.getWindow().getGuiScaledHeight() - 5 - this.getHeight() / 2.0F - this.getHeight() / 2.0F * scale));
      }
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      Matrix3x2fStack matrix = context.pose();
      net.minecraft.world.entity.player.Inventory inventory = Objects.requireNonNull(mc.player).getInventory();
      ItemStack offHand = mc.player.getOffhandItem();
      var smoothHb = dev.nevervisuals.implement.features.modules.hud.SmoothHotbar.getInstance();
      boolean useSmooth = smoothHb != null && smoothHb.isEnabled();
      if (useSmooth) {
         this.selectItemX = smoothHb.stepSlotX(inventory.getSelectedSlot());
      } else {
         long nowNs = System.nanoTime();
         float dt = this.lastFrameNs == 0L ? 0.016F : Mth.clamp((nowNs - this.lastFrameNs) / 1_000_000_000.0F, 0.001F, 0.05F);
         this.lastFrameNs = nowNs;
         float targetX = inventory.getSelectedSlot() * 20.0F;
         if (Float.isNaN(this.selectItemX)) {
            this.selectItemX = targetX;
         } else {
            float k = 1.0F - (float)Math.exp(-20.0F * dt);
            this.selectItemX = Mth.clamp(Mth.lerp(k, this.selectItemX, targetX), 0.0F, 160.0F);
         }
      }
      long t0 = HudProfiler.nano();
      float panelRound = HudStyleRenderer.getDefaultRound();
      int selAcc = HudStyleRenderer.getAccentColor();
      HudStyleRenderer.drawPanel(matrix, this.getX() - 1.0F, this.getY() - 1.0F, this.getWidth() + 2.0F, 24.0F, panelRound);
      float selX = this.getX() + this.selectItemX + 1.0F;
      if (useSmooth && smoothHb.accentGlow.isValue()) {
         rectangle.render(
            ShapeProperties.create(matrix, selX - 1.5F, this.getY() - 0.5F, 23.0F, 23.0F)
               .round(6.5F)
               .softness(0.5F)
               .color(ColorUtil.multAlpha(selAcc, 0.24F))
               .build()
         );
      }
      // Clean borderless soft accent highlight + bottom indicator pill
      rectangle.render(
         ShapeProperties.create(matrix, selX, this.getY() + 1.0F, 20.0F, 20.0F)
            .round(5.5F)
            .softness(0.3F)
            .color(ColorUtil.multAlpha(selAcc, useSmooth && smoothHb.accentGlow.isValue() ? 0.28F : 0.22F))
            .build()
      );
      rectangle.render(
         ShapeProperties.create(matrix, selX + 4.0F, this.getY() + 19.2F, 12.0F, 1.8F)
            .round(0.9F)
            .color(selAcc)
            .build()
      );
      // Draw offhand panel in main panel pass (never mid-vanilla-flush!) aligned with main hotbar
      float offHandX = !offHand.isEmpty() ? this.getX() + (Objects.requireNonNull(mc.player).getMainArm().equals(HumanoidArm.RIGHT) ? -28 : 188) : Float.NaN;
      if (!offHand.isEmpty()) {
         HudStyleRenderer.drawPanel(matrix, offHandX - 2.0F, this.getY() - 1.0F, 24.0F, 24.0F, panelRound);
      }
      HudProfiler.recordComponent("HB:BG", t0);
      var maceMod = dev.nevervisuals.implement.features.modules.hud.MaceIndicator.getInstance();
      boolean maceEnabled = maceMod != null && maceMod.isEnabled();
      int selectedSlot = inventory.getSelectedSlot();
      if (maceEnabled) {
         for (int i = 0; i < 9; i++) {
            ItemStack st = (ItemStack)inventory.getNonEquipmentItems().get(i);
            if (!st.isEmpty() && st.is(net.minecraft.world.item.Items.MACE) && (!maceMod.onlyWhenHeld.isValue() || i == selectedSlot)) {
               float dmg = dev.nevervisuals.implement.features.modules.hud.MaceIndicator.computeSmashDamage(mc.player, st);
               float prog = dev.nevervisuals.implement.features.modules.hud.MaceIndicator.computeChargeProgress(dmg);
               int mcCol = dev.nevervisuals.implement.features.modules.hud.MaceIndicator.computeColor(prog);
               rectangle.render(
                  ShapeProperties.create(matrix, this.getX() + i * 20 + 1.0F, this.getY() + 1.0F, 20.0F, 20.0F)
                     .round(5.0F)
                     .color(ColorUtil.multAlpha(mcCol, 0.28F + 0.22F * prog))
                     .build()
               );
            }
         }
      }
      if (this.cachedShowBinds) {
         for (int i = 0; i < 9; i++) {
            this.drawHotbarBind(context, i, this.getX() + i * 20 + 2, this.getY() + 2);
         }
      }

      long ti = HudProfiler.nano();
      float hotbarY = this.getY() + 2;
      float hotbarX = this.getX();
      Matrix3x2f matrixSnapshot = new Matrix3x2f(context.pose());
      HudRenderPipeline.getInstance()
         .recordVanilla(
            () -> {
               context.pose().pushMatrix();
               context.pose().set(matrixSnapshot);

               try {
                  for (int i = 0; i < 9; i++) {
                     ItemStack stack = (ItemStack)inventory.getNonEquipmentItems().get(i);
                     if (!stack.isEmpty()) {
                        float popY = useSmooth ? Math.round(smoothHb.getSlotPopOffset(i)) : 0.0F;
                        context.pose().pushMatrix();
                        context.pose().translate(hotbarX + i * 20 + 3.0F, hotbarY + 1.0F + popY);
                        context.renderItem(stack, 0, 0);
                        context.renderItemDecorations(mc.font, stack, 0, 0);
                        if (maceEnabled && stack.is(net.minecraft.world.item.Items.MACE) && (!maceMod.onlyWhenHeld.isValue() || i == selectedSlot)) {
                           dev.nevervisuals.implement.features.modules.hud.MaceIndicator.drawSlotOverlay(context, mc.font, stack, 0, 0, maceMod);
                        }
                        context.pose().popMatrix();
                     }
                  }

                  if (!offHand.isEmpty()) {
                     context.pose().pushMatrix();
                     context.pose().translate(offHandX + 2.0F, hotbarY + 1.0F);
                     context.renderItem(offHand, 0, 0);
                     context.renderItemDecorations(mc.font, offHand, 0, 0);
                     if (maceEnabled && offHand.is(net.minecraft.world.item.Items.MACE)) {
                        dev.nevervisuals.implement.features.modules.hud.MaceIndicator.drawSlotOverlay(context, mc.font, offHand, 0, 0, maceMod);
                     }
                     context.pose().popMatrix();
                  }
               } finally {
                  context.pose().popMatrix();
               }
            },
            HudRenderPipeline.VanillaLayer.AFTER_RECT
         );
      HudProfiler.recordComponent("HB:Items", ti);
      long te = HudProfiler.nano();
      if (!this.cachedIsSpectator && !this.cachedIsCreative && !dev.nevervisuals.implement.features.modules.hud.HotBar.getInstance().getStatusBarsMode().isSelected("Default")) {
         this.drawExperienceBar(matrix);
      }
      HudProfiler.recordComponent("HB:Overlay", te);
   }

   public void drawExperienceBar(Object matrix) {
      Fonts.getSize(16).drawCenteredString(matrix, this.cachedExpLevel, window.getGuiScaledWidth() / 2.0F - 1.0F, this.getY() - 14, ColorUtil.GREEN);
   }

   public void drawOverlayInfo(Object matrix) {
      float scaledWidth = mc.getWindow().getGuiScaledWidth() / 2.0F;
      float heightStart = mc.getWindow().getGuiScaledHeight() - 75;
      float paddingX = 4.0F;
      float paddingY = 3.0F;
      FontRenderer font = Fonts.getSize(14, Fonts.Type.INTER_DEFAULT);
      HudAccessor hud = (HudAccessor)mc.gui;
      if (hud.getToolHighlightTimer() > 0 && hud.getLastToolHighlight() != null) {
         float alpha = hud.getToolHighlightTimer() * 256.0F / 10.0F / 255.0F;
         Component text = hud.getLastToolHighlight().getHoverName();
         float width = font.getStringWidth(text);
         int x = (int)(scaledWidth - width / 2.0F);
         MathUtil.setAlpha(
            alpha,
            () -> {
               HudStyleRenderer.drawPanel(matrix, x - paddingX, heightStart - paddingY, width + paddingX * 2.0F, font.getStringHeight(text) + paddingY * 2.0F, 7.0F);
               font.drawText(matrix, text, x, heightStart + 2.5F);
            }
         );
      }

      if (hud.getOverlayMessageTime() > 0 && hud.getOverlayMessageString() != null && !hud.getOverlayMessageString().getString().isEmpty()) {
         float alpha = hud.getOverlayMessageTime() * 256.0F / 10.0F / 255.0F;
         Component text = hud.getOverlayMessageString();
         float width = font.getStringWidth(text);
         int x = (int)(scaledWidth - width / 2.0F);
         MathUtil.setAlpha(
            alpha,
            () -> {
               HudStyleRenderer.drawPanel(
                  matrix, x - paddingX, heightStart - paddingY - 17.0F, width + paddingX * 2.0F, font.getStringHeight(text) + paddingY * 2.0F, 7.0F
               );
               font.drawText(matrix, text, x, heightStart - 14.5F);
            }
         );
      }
   }

   public void drawStack(GuiGraphics context, ItemStack stack, float x, float y, boolean offHand) {
      if (!stack.isEmpty() || offHand) {
         if (offHand) {
            HudStyleRenderer.drawPanel(context.pose(), x - 2.5F, y - 2.5F, 23.0F, 23.0F, 5.5F);
         }

         Matrix3x2f posMat = new Matrix3x2f(context.pose());
         HudRenderPipeline.getInstance().recordVanilla(() -> {
            context.pose().pushMatrix();
            context.pose().set(posMat);
            context.pose().pushMatrix();
            context.pose().translate(x + 1.0F, y + 1.0F);
            context.renderItem(stack, 0, 0);
            context.renderItemDecorations(mc.font, stack, 0, 0);
            context.pose().popMatrix();
            context.pose().popMatrix();
         }, HudRenderPipeline.VanillaLayer.AFTER_RECT);
      }
   }

   private void drawHotbarBind(GuiGraphics context, int slotIndex, float x, float y) {
      String keyName = this.cachedBindNames[slotIndex];
      if (keyName != null && !keyName.isEmpty() && !keyName.equalsIgnoreCase("NONE")) {
         Matrix3x2fStack matrices = context.pose();
         matrices.pushMatrix();
         FontRenderer font = Fonts.getSize(11, Fonts.Type.SF_BOLD);
         float textX = x + 1.0F;
         float textY = y + 2.0F;
         matrices.translate(textX, textY);
         font.drawString(matrices, keyName, 0.0, 0.0, ColorUtil.getDescription());
         matrices.popMatrix();
      }
   }

   private String getCompactHotbarBindName(KeyMapping keyBinding) {
      String translation = keyBinding.saveString();
      if (translation != null && !translation.isEmpty()) {
         String key = translation.toLowerCase(Locale.ROOT);
         if (key.startsWith("key.keyboard.")) {
            key = key.substring("key.keyboard.".length());
         } else if (key.startsWith("key.mouse.")) {
            key = key.substring("key.mouse.".length());
         }
         return switch (key) {
            case "page.up" -> "PGUP";
            case "page.down" -> "PGDN";
            case "home" -> "HOME";
            case "end" -> "END";
            case "pause" -> "PAUSE";
            case "insert" -> "INS";
            case "delete" -> "DEL";
            case "print.screen" -> "PRTSC";
            case "scroll.lock" -> "SCRLK";
            case "caps.lock" -> "CAPS";
            case "left.shift" -> "LSH";
            case "right.shift" -> "RSH";
            case "left.control" -> "LCTL";
            case "right.control" -> "RCTL";
            case "left.alt" -> "LALT";
            case "right.alt" -> "RALT";
            case "space" -> "SPC";
            case "escape" -> "ESC";
            case "enter" -> "ENT";
            case "backspace" -> "BKSP";
            case "tab" -> "TAB";
            case "apostrophe" -> "'";
            case "semicolon" -> ";";
            case "comma" -> ",";
            case "period" -> ".";
            case "slash" -> "/";
            case "backslash" -> "\\";
            case "left.bracket" -> "[";
            case "right.bracket" -> "]";
            case "grave.accent" -> "`";
            case "minus" -> "-";
            case "equal" -> "=";
            default -> {
               if (key.startsWith("keypad.")) {
                  String keypadKey = key.substring("keypad.".length()).toUpperCase(Locale.ROOT).replace(".", "");
                  yield "KP" + keypadKey;
               } else {
                  yield key.toUpperCase(Locale.ROOT).replace(".", "");
               }
            }
         };
      } else {
         String localized = keyBinding.getTranslatedKeyMessage().getString();
         return localized == null ? "" : this.convertRussianToEnglish(localized).toUpperCase(Locale.ROOT).replace(" ", "");
      }
   }

   private String convertRussianToEnglish(String text) {
      if (text != null && !text.isEmpty()) {
         String russian = "йцукенгшщзхъфывапролджэячсмитьбю.ЙЦУКЕНГШЩЗХЪФЫВАПРОЛДЖЭЯЧСМИТЬБЮ,";
         String english = "qwertyuiop[]asdfghjkl;'zxcvbnm,./QWERTYUIOP{}ASDFGHJKL:\"ZXCVBNM<>?";
         StringBuilder result = new StringBuilder();

         for (char c : text.toCharArray()) {
            int index = russian.indexOf(c);
            if (index != -1) {
               result.append(english.charAt(index));
            } else {
               result.append(c);
            }
         }

         return result.toString();
      } else {
         return text;
      }
   }
}
