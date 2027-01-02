package dev.nevervisuals.implement.features.modules.cosmetics.emotion;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.textures.FilterMode;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.render.compat.GuiTextureRenderer;
import dev.nevervisuals.implement.features.modules.cosmetics.EmoteEditor;
import dev.nevervisuals.implement.menu.styled.NeverStyledScreen;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Clean, responsive Emote Browser + visual 8-slot Wheel Bar + Custom Keyframe Pose Editor.
 * Left-click plays immediately (with optional auto-close); dedicated [+]/[#N] button binds to wheel slot.
 */
public class EmoteEditorScreen extends NeverStyledScreen {
   private enum EmoteCat {
      ALL("Все"),
      POPULAR("Популярные"),
      DANCES("Танцы"),
      POSES("Позы"),
      SOCIAL("Общение"),
      SPORT("Спорт"),
      CUSTOM("Свои");

      final String label;
      EmoteCat(String label) { this.label = label; }
   }

   private static final Set<String> POPULAR_IDS = Set.of(
      "wave_your_hand", "hello", "clap", "dance", "dance1", "dance2", "floss", "dab",
      "backflip", "sit", "sit_down_like_a_boss", "facepalm", "salute", "t_pose", "think", "yes"
   );

   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final String[] BONES = {"head", "body", "leftArm", "rightArm", "leftLeg", "rightLeg"};
   private static final String[] BONE_LABELS = {"Голова", "Тело", "Л. рука", "П. рука", "Л. нога", "П. нога"};

   private final TextField searchField = new TextField("", "Поиск эмоций...", 40);
   private final TextField customNameField = new TextField("my_emote", "Название эмоции...", 32);

   private int tab = 0; // 0 = library, 1 = create custom
   private EmoteCat activeCat = EmoteCat.POPULAR;
   private int wheelAssignSlot = 0;
   private boolean closeOnPlay = true;
   private float scroll = 0.0F;
   private float maxScroll = 0.0F;
   private float gridTopY = 0.0F;
   private float gridBottomY = 0.0F;

   // Custom pose creator state
   private int selBone = 3; // rightArm
   private boolean loopCustom = true;
   private int durationTicks = 40;
   private final float[] pitch = new float[6];
   private final float[] yaw = new float[6];
   private final float[] roll = new float[6];
   private int dragAxis = -1;
   private float sliderX, sliderW, sliderAreaY;

   public EmoteEditorScreen(Screen parent) {
      super(parent, "Emote Editor");
      this.searchField.onChange = () -> this.scroll = 0.0F;
   }

   private static String cleanDisplayName(EmoteRegistry.EmoteEntry e) {
      if (e.custom()) {
         return e.name();
      }
      String n = e.name().replaceAll("\\s*\\([^)]*\\)\\s*", " ").trim();
      return n.isEmpty() ? e.id() : n;
   }

   private static boolean matchesCategory(EmoteRegistry.EmoteEntry e, EmoteCat cat) {
      if (cat == EmoteCat.ALL) return true;
      if (cat == EmoteCat.CUSTOM) return e.custom();
      if (cat == EmoteCat.POPULAR) return POPULAR_IDS.contains(e.id());
      String nameLow = e.name().toLowerCase(Locale.ROOT);
      String idLow = e.id().toLowerCase(Locale.ROOT);
      return switch (cat) {
         case DANCES -> nameLow.contains("танец") || idLow.contains("dance") || idLow.contains("floss")
            || idLow.contains("twerk") || idLow.contains("tverk") || idLow.contains("twisting") || idLow.contains("club_penguin");
         case POSES -> idLow.contains("sit") || idLow.contains("pose") || idLow.contains("fighting")
            || idLow.contains("modelpose") || idLow.contains("t_pose") || idLow.contains("crawl") || idLow.contains("wait");
         case SOCIAL -> idLow.contains("hello") || idLow.contains("wave") || idLow.contains("clap")
            || idLow.contains("kiss") || idLow.contains("cry") || idLow.contains("laugh")
            || idLow.equals("yes") || idLow.equals("no") || idLow.contains("salute")
            || idLow.contains("bow") || idLow.contains("shrug") || idLow.contains("point")
            || idLow.contains("talk") || idLow.contains("facepalm") || idLow.contains("think")
            || idLow.contains("fear") || idLow.contains("worship");
         case SPORT -> nameLow.contains("спорт") || nameLow.contains("передвиж")
            || idLow.contains("backflip") || idLow.contains("push_ups") || idLow.contains("crouch")
            || idLow.contains("run") || idLow.contains("swim") || idLow.contains("gait");
         default -> true;
      };
   }

   private static String categorySubtitle(EmoteRegistry.EmoteEntry e) {
      if (e.custom()) return "Своя эмоция";
      if (matchesCategory(e, EmoteCat.DANCES)) return "Танец";
      if (matchesCategory(e, EmoteCat.SPORT)) return "Спорт / Движение";
      if (matchesCategory(e, EmoteCat.POSES)) return "Поза";
      if (matchesCategory(e, EmoteCat.SOCIAL)) return "Общение";
      return "Эмоция";
   }

   private List<EmoteRegistry.EmoteEntry> filtered() {
      String q = this.searchField.value.trim().toLowerCase(Locale.ROOT);
      List<EmoteRegistry.EmoteEntry> out = new ArrayList<>();
      for (EmoteRegistry.EmoteEntry e : EmoteRegistry.getAll()) {
         if (!q.isEmpty()) {
            if (e.name().toLowerCase(Locale.ROOT).contains(q) || e.id().toLowerCase(Locale.ROOT).contains(q)) {
               out.add(e);
            }
         } else if (matchesCategory(e, this.activeCat)) {
            out.add(e);
         }
      }
      return out;
   }

   private void saveCustom(boolean play) {
      String id = this.customNameField.value.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
      if (id.isEmpty()) id = "my_emote";
      try {
         File dir = new File("./NeverVisuals/emotes");
         if (!dir.exists()) dir.mkdirs();
         JsonObject root = new JsonObject();
         JsonObject emote = new JsonObject();
         emote.addProperty("isLoop", this.loopCustom ? "true" : "false");
         emote.addProperty("beginTick", 0);
         emote.addProperty("endTick", this.durationTicks);
         emote.addProperty("degrees", true);
         JsonArray moves = new JsonArray();
         JsonObject mv0 = new JsonObject();
         mv0.addProperty("tick", 0);
         JsonObject mv1 = new JsonObject();
         mv1.addProperty("tick", Math.max(4, this.durationTicks / 2));
         for (int i = 0; i < BONES.length; i++) {
            JsonObject p0 = new JsonObject();
            p0.addProperty("pitch", 0); p0.addProperty("yaw", 0); p0.addProperty("roll", 0);
            mv0.add(BONES[i], p0);
            JsonObject p1 = new JsonObject();
            p1.addProperty("pitch", this.pitch[i]); p1.addProperty("yaw", this.yaw[i]); p1.addProperty("roll", this.roll[i]);
            mv1.add(BONES[i], p1);
         }
         moves.add(mv0);
         moves.add(mv1);
         if (this.loopCustom) {
            JsonObject mv2 = new JsonObject();
            mv2.addProperty("tick", this.durationTicks);
            for (int i = 0; i < BONES.length; i++) {
               JsonObject p2 = new JsonObject();
               p2.addProperty("pitch", 0); p2.addProperty("yaw", 0); p2.addProperty("roll", 0);
               mv2.add(BONES[i], p2);
            }
            moves.add(mv2);
         }
         emote.add("moves", moves);
         root.add("emote", emote);
         Files.writeString(new File(dir, id + ".json").toPath(), GSON.toJson(root), StandardCharsets.UTF_8);
         AnimationLoader.invalidate(id);
         EmoteRegistry.reload();
         if (play) {
            EmoteEditor mod = EmoteEditor.getInstance();
            EmotionManager.play(id, mod == null || mod.thirdPersonOnEmote.isValue());
            if (this.closeOnPlay && this.minecraft != null) {
               this.minecraft.setScreen(null);
            }
         }
      } catch (Throwable ignored) {
      }
   }

   private int findWheelSlot(List<String> wheelSlots, String emoteId) {
      for (int i = 0; i < Math.min(8, wheelSlots.size()); i++) {
         if (emoteId.equals(wheelSlots.get(i))) {
            return i;
         }
      }
      return -1;
   }

   @Override
   protected void renderStyled(GuiGraphics g, UiPalette p, int mouseX, int mouseY, float partialTick) {
      this.computeWindow(560.0F, 356.0F);
      Object m = g.pose();
      String sub = EmotionManager.isPlaying() && EmotionManager.getActive() != null
         ? "Сейчас играет: " + EmotionManager.getActive().id + "  •  Клик — проиграть"
         : "Клик по карточке — проиграть  •  [+] — добавить в слот #" + (this.wheelAssignSlot + 1) + " колеса";
      this.drawWindowShell(m, p, "Эмоции", sub, UiIcons.OUTLINE_LAYERS);

      float pad = 10.0F;
      float curY = this.winY + 46.0F;
      float innerW = this.winW - pad * 2.0F;
      float ix = this.winX + pad;

      // Top control bar: tabs + auto-close toggle + wheel + stop
      float bx = ix;
      bx += this.drawPillButton(m, p, bx, curY, 76.0F, 20.0F, "Библиотека", this.tab == 0, false, () -> this.tab = 0) + 5.0F;
      this.drawPillButton(m, p, bx, curY, 82.0F, 20.0F, "Создать позу", this.tab == 1, false, () -> this.tab = 1);

      float rx = ix + innerW;
      rx -= 48.0F;
      this.drawPillButton(m, p, rx, curY, 48.0F, 20.0F, "Стоп", false, true, EmotionManager::stop);
      rx -= 58.0F;
      this.drawPillButton(m, p, rx, curY, 53.0F, 20.0F, "Колесо", false, false, () -> {
         if (this.minecraft != null) this.minecraft.setScreen(new RadialMenuScreen(this));
      });
      rx -= 76.0F;
      this.drawPillButton(m, p, rx, curY, 71.0F, 20.0F, "Закрывать", this.closeOnPlay, false, () -> this.closeOnPlay = !this.closeOnPlay);
      curY += 25.0F;

      if (this.tab == 0) {
         // Search field + category filter pills
         float searchW = Math.min(160.0F, innerW * 0.34F);
         this.drawTextField(m, p, this.searchField, ix, curY, searchW, 19.0F);
         float cx = ix + searchW + 6.0F;
         FontRenderer cf = Fonts.getSize(9, Fonts.Type.INTER_BOLD);
         for (EmoteCat cat : EmoteCat.values()) {
            float cw = Math.max(30.0F, cf.getStringWidth(cat.label) + 11.0F);
            if (cx + cw <= ix + innerW + 1.0F) {
               boolean active = this.searchField.value.trim().isEmpty() && this.activeCat == cat;
               this.drawPillButton(m, p, cx, curY, cw, 19.0F, cat.label, active, false, () -> {
                  this.searchField.value = "";
                  this.activeCat = cat;
                  this.scroll = 0.0F;
               });
            }
            cx += cw + 3.0F;
         }
         curY += 25.0F;

         // Reserve bottom visual 8-slot Wheel Bar
         float wheelBarH = 44.0F;
         float wheelBarY = this.winY + this.winH - pad - wheelBarH;
         float viewH = Math.max(40.0F, wheelBarY - curY - 6.0F);
         this.gridTopY = curY;
         this.gridBottomY = curY + viewH;

         List<EmoteRegistry.EmoteEntry> list = this.filtered();
         List<String> wheelSlots = EmotionManager.getWheelSlots();
         int cols = innerW >= 410.0F ? 3 : 2;
         float gap = 6.0F;
         float scrollBarReserve = 6.0F;
         float cardW = (innerW - scrollBarReserve - gap * (cols - 1)) / cols;
         float cardH = 38.0F;
         int rows = (list.size() + cols - 1) / cols;
         float contentH = rows * (cardH + gap);
         this.maxScroll = Math.max(0.0F, contentH - viewH + 4.0F);
         this.scroll = Mth.clamp(this.scroll, 0.0F, this.maxScroll);

         FontRenderer nameF = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
         FontRenderer subF = Fonts.getSize(9, Fonts.Type.INTER_DEFAULT);
         String activeId = EmotionManager.getActive() != null ? EmotionManager.getActive().id : "";
         EmoteEditor mod = EmoteEditor.getInstance();
         boolean tp = mod == null || mod.thirdPersonOnEmote.isValue();

         this.pushScissor(m, ix - 1.0F, curY, innerW - scrollBarReserve + 2.0F, viewH);
         try {
            if (list.isEmpty()) {
               Fonts.getSize(11, Fonts.Type.INTER_DEFAULT).drawCenteredInRow(m, "Ничего не найдено", ix, curY + 24.0F, innerW - scrollBarReserve, 20.0F, p.textMuted);
            }
            for (int i = 0; i < list.size(); i++) {
               EmoteRegistry.EmoteEntry e = list.get(i);
               int col = i % cols;
               int row = i / cols;
               float cardX = ix + col * (cardW + gap);
               float cardY = curY + row * (cardH + gap) - this.scroll;
               if (cardY + cardH < curY - 4.0F || cardY > this.gridBottomY + 4.0F) {
                  continue;
               }
               boolean isPlaying = e.id().equals(activeId);
               int boundSlot = this.findWheelSlot(wheelSlots, e.id());
               boolean hov = this.isHovered(cardX, cardY, cardW, cardH) && mouseY >= curY && mouseY <= this.gridBottomY;
               p.drawCard(m, cardX, cardY, cardW, cardH, isPlaying, hov);

               float icS = 26.0F;
               float icX = cardX + 6.0F;
               float icY = cardY + (cardH - icS) * 0.5F;
               rectangle.render(ShapeProperties.create(m, icX, icY, icS, icS).round(6.0F).color(0x22000000).build());
               if (e.icon() != null) {
                  GuiTextureRenderer.draw(m, e.icon(), icX, icY, icS, icS, 0, 0, 1, 1, 0xFFFFFFFF, 5.0F, FilterMode.LINEAR);
               } else {
                  UiPalette.drawIcon(m, UiIcons.MENU_STAR, icX + 6.5F, icY + 6.5F, 13.0F, 13.0F, p.accent);
               }

               // Dedicated LMB wheel bind button [+]/[#N] on right edge
               float btnS = 20.0F;
               float btnX = cardX + cardW - btnS - 6.0F;
               float btnY = cardY + (cardH - btnS) * 0.5F;
               boolean isBoundToSelected = boundSlot == this.wheelAssignSlot;
               boolean btnHov = this.isHovered(btnX, btnY, btnS, btnS) && mouseY >= curY && mouseY <= this.gridBottomY;
               int btnFill = boundSlot >= 0 ? (isBoundToSelected ? p.accent : ColorUtil.multAlpha(p.accent, 0.30F)) : (btnHov ? 0x36FFFFFF : 0x1EFFFFFF);
               int btnText = boundSlot >= 0 ? (isBoundToSelected ? UiPalette.contrastText(p.accent) : 0xFFFFFFFF) : (btnHov ? 0xFFFFFFFF : p.textSecondary);
               rectangle.render(ShapeProperties.create(m, btnX, btnY, btnS, btnS).round(5.0F).color(btnFill).build());
               String badge = boundSlot >= 0 ? ("#" + (boundSlot + 1)) : "+";
               Fonts.getSize(9, Fonts.Type.INTER_BOLD).drawCenteredInRow(m, badge, btnX, btnY, btnS, btnS, btnText);

               float tx = icX + icS + 7.0F;
               float tw = Math.max(20.0F, btnX - tx - 5.0F);
               nameF.drawStringWithScroll(m, cleanDisplayName(e), tx, cardY + 9.0F, tw, isPlaying ? p.accent : p.textPrimary);
               String meta = boundSlot >= 0 ? ("В колесе #" + (boundSlot + 1)) : categorySubtitle(e);
               subF.drawStringWithScroll(m, meta, tx, cardY + 22.0F, tw, boundSlot >= 0 ? p.accent : p.textMuted);

               final String emoteId = e.id();
               final int existingSlot = boundSlot;
               Runnable playAction = () -> {
                  EmotionManager.play(emoteId, tp);
                  if (this.closeOnPlay && this.minecraft != null) {
                     this.minecraft.setScreen(null);
                  }
               };
               Runnable bindAction = () -> {
                  if (existingSlot == this.wheelAssignSlot) {
                     EmotionManager.setWheelSlot(this.wheelAssignSlot, "");
                  } else {
                     EmotionManager.setWheelSlot(this.wheelAssignSlot, emoteId);
                  }
               };

               this.registerClippedHit(cardX, cardY, btnX - cardX, cardH, ix, curY, ix + innerW - scrollBarReserve, this.gridBottomY, playAction, bindAction);
               this.registerClippedHit(btnX, btnY, btnS, btnS, ix, curY, ix + innerW - scrollBarReserve, this.gridBottomY, bindAction, bindAction);
            }
         } finally {
            this.popScissor();
         }

         // Visible slim scrollbar track & thumb
         if (this.maxScroll > 1.0F) {
            float sbX = ix + innerW - 3.0F;
            rectangle.render(ShapeProperties.create(m, sbX, curY, 2.5F, viewH).round(1.25F).color(0x20FFFFFF).build());
            float thumbH = Math.max(18.0F, viewH * (viewH / Math.max(viewH, contentH)));
            float thumbY = curY + (viewH - thumbH) * (this.scroll / this.maxScroll);
            rectangle.render(ShapeProperties.create(m, sbX, thumbY, 2.5F, thumbH).round(1.25F).color(ColorUtil.multAlpha(p.accent, 0.78F)).build());
         }

         // Visual 8-slot Wheel Bar at bottom
         rectangle.render(
            ShapeProperties.create(m, ix, wheelBarY, innerW, wheelBarH)
               .round(7.5F)
               .thickness(0.65F)
               .outlineColor(p.divider)
               .color(0x22000000)
               .build()
         );
         float labelW = 66.0F;
         Fonts.getSize(9, Fonts.Type.INTER_BOLD).drawLeftInRow(m, "Слоты колеса", ix + 8.0F, wheelBarY + 2.0F, 14.0F, p.textMuted);
         Fonts.getSize(8, Fonts.Type.INTER_DEFAULT).drawLeftInRow(m, "Выбран #" + (this.wheelAssignSlot + 1), ix + 8.0F, wheelBarY + 18.0F, 14.0F, p.accent);

         float slotsStartX = ix + labelW + 8.0F;
         float slotsAvailW = innerW - labelW - 14.0F;
         float slotGap = 4.0F;
         float slotW = (slotsAvailW - slotGap * 7.0F) / 8.0F;
         float slotH = wheelBarH - 8.0F;
         for (int s = 0; s < 8; s++) {
            final int si = s;
            float sx = slotsStartX + s * (slotW + slotGap);
            float sy = wheelBarY + 4.0F;
            boolean sel = this.wheelAssignSlot == s;
            String sid = s < wheelSlots.size() ? wheelSlots.get(s) : "";
            rectangle.render(
               ShapeProperties.create(m, sx, sy, slotW, slotH)
                  .round(5.5F)
                  .thickness(sel ? 1.1F : 0.6F)
                  .outlineColor(sel ? p.accent : p.ctrlBorder)
                  .color(sel ? ColorUtil.multAlpha(p.accent, 0.20F) : p.ctrlBg)
                  .build()
            );
            if (sid != null && !sid.isEmpty()) {
               float isz = Math.min(20.0F, slotH - 12.0F);
               Identifier icon = Identifier.fromNamespaceAndPath("nevervisuals", "textures/emotes/" + sid + ".png");
               GuiTextureRenderer.draw(m, icon, sx + (slotW - isz) * 0.5F, sy + 3.0F, isz, isz, 0, 0, 1, 1, 0xFFFFFFFF, 4.0F, FilterMode.LINEAR);
            } else {
               Fonts.getSize(11, Fonts.Type.INTER_BOLD).drawCenteredInRow(m, "+", sx, sy, slotW, slotH - 8.0F, p.textMuted);
            }
            Fonts.getSize(8, Fonts.Type.INTER_BOLD).drawCenteredInRow(m, String.valueOf(s + 1), sx, sy + slotH - 11.0F, slotW, 10.0F, sel ? p.accent : p.textMuted);
            this.registerHit(sx, sy, slotW, slotH, () -> this.wheelAssignSlot = si, () -> EmotionManager.setWheelSlot(si, ""));
         }
      } else {
         // Custom pose creator tab
         float nameW = innerW - 182.0F;
         this.drawTextField(m, p, this.customNameField, ix, curY, nameW, 20.0F);
         this.drawPillButton(m, p, ix + nameW + 6.0F, curY, 84.0F, 20.0F, "Сохранить", false, false, () -> this.saveCustom(false));
         this.drawPillButton(m, p, ix + nameW + 94.0F, curY, 88.0F, 20.0F, "Играть", true, false, () -> this.saveCustom(true));
         curY += 28.0F;

         float bGap = 5.0F;
         float bw = (innerW - bGap * (BONES.length - 1)) / BONES.length;
         for (int i = 0; i < BONES.length; i++) {
            final int bi = i;
            this.drawPillButton(m, p, ix + i * (bw + bGap), curY, bw, 20.0F, BONE_LABELS[i], this.selBone == bi, false,
               () -> this.selBone = bi);
         }
         curY += 30.0F;

         float cardH = 148.0F;
         p.drawCard(m, ix, curY, innerW, cardH, false, false);
         this.sliderX = ix + 14.0F;
         this.sliderW = innerW - 28.0F;
         this.sliderAreaY = curY;
         String[] labels = {"Pitch (наклон X)", "Yaw (поворот Y)", "Roll (крен Z)"};
         float[] vals = {this.pitch[this.selBone], this.yaw[this.selBone], this.roll[this.selBone]};
         for (int i = 0; i < 3; i++) {
            float sy = curY + 14.0F + i * 32.0F;
            this.drawSliderRow(m, p, this.sliderX, sy, this.sliderW, BONE_LABELS[this.selBone] + " — " + labels[i], vals[i], -180.0F, 180.0F, "%.0f°");
         }

         float footY = curY + 114.0F;
         Fonts.getSize(11, Fonts.Type.INTER_BOLD).drawLeftInRow(m, "Зацикливать анимацию", this.sliderX, footY, 20.0F, p.textSecondary);
         p.drawSwitch(m, this.sliderX + 136.0F, footY + 3.0F, this.loopCustom);
         this.registerHit(this.sliderX, footY, 170.0F, 20.0F, () -> this.loopCustom = !this.loopCustom);

         this.drawPillButton(m, p, ix + innerW - 96.0F, footY, 82.0F, 20.0F, "Сброс позы", false, false, () -> {
            this.pitch[this.selBone] = 0;
            this.yaw[this.selBone] = 0;
            this.roll[this.selBone] = 0;
         });
      }
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      if (this.tab == 1 && event.button() == 0) {
         for (int i = 0; i < 3; i++) {
            float sy = this.sliderAreaY + 14.0F + i * 32.0F;
            if (event.x() >= this.sliderX && event.x() <= this.sliderX + this.sliderW
               && event.y() >= sy && event.y() <= sy + 22.0F) {
               this.dragAxis = i;
               this.updateAxis(event.x());
               return true;
            }
         }
      }
      return super.mouseClicked(event, doubleClick);
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
      if (this.tab == 1 && this.dragAxis >= 0) {
         this.updateAxis(event.x());
         return true;
      }
      return super.mouseDragged(event, dx, dy);
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent event) {
      this.dragAxis = -1;
      return super.mouseReleased(event);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double hx, double vy) {
      if (this.tab == 0) {
         this.scroll = Mth.clamp(this.scroll - (float)vy * 28.0F, 0.0F, this.maxScroll);
         return true;
      }
      return super.mouseScrolled(mx, my, hx, vy);
   }

   private void updateAxis(double mx) {
      float deg = Mth.clamp((float)(mx - this.sliderX) / Math.max(1.0F, this.sliderW), 0.0F, 1.0F) * 360.0F - 180.0F;
      if (this.dragAxis == 0) this.pitch[this.selBone] = deg;
      else if (this.dragAxis == 1) this.yaw[this.selBone] = deg;
      else if (this.dragAxis == 2) this.roll[this.selBone] = deg;
   }
}
