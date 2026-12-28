package dev.nevervisuals.implement.features.modules.cosmetics.emotion;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.textures.FilterMode;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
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
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.Mth;

/**
 * Theme-synced NeverVisuals Emote Browser + Custom Keyframe Pose Editor (147 bundled emotes + custom JSON).
 */
public class EmoteEditorScreen extends NeverStyledScreen {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final String[] BONES = {"head", "body", "leftArm", "rightArm", "leftLeg", "rightLeg"};
   private static final String[] BONE_LABELS = {"Голова", "Тело", "Л. рука", "П. рука", "Л. нога", "П. нога"};

   private final TextField searchField = new TextField("", "Поиск эмоций...", 40);
   private final TextField customNameField = new TextField("my_emote", "Название эмоции...", 32);

   private int tab = 0; // 0 = library, 1 = create custom
   private int wheelAssignSlot = 0;
   private float scroll = 0.0F;
   private float maxScroll = 0.0F;

   // Custom pose creator state
   private int selBone = 3; // rightArm
   private boolean loopCustom = true;
   private int durationTicks = 40;
   private final float[] pitch = new float[6];
   private final float[] yaw = new float[6];
   private final float[] roll = new float[6];
   private int dragAxis = -1;
   private float sliderX, sliderW;

   public EmoteEditorScreen(Screen parent) {
      super(parent, "Emote Editor");
      this.searchField.onChange = () -> this.scroll = 0.0F;
   }

   private List<EmoteRegistry.EmoteEntry> filtered() {
      String q = this.searchField.value.trim().toLowerCase(Locale.ROOT);
      List<EmoteRegistry.EmoteEntry> out = new ArrayList<>();
      for (EmoteRegistry.EmoteEntry e : EmoteRegistry.getAll()) {
         if (q.isEmpty() || e.name().toLowerCase(Locale.ROOT).contains(q) || e.id().toLowerCase(Locale.ROOT).contains(q)) {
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
         emote.add("moves", moves);
         root.add("emote", emote);
         Files.writeString(new File(dir, id + ".json").toPath(), GSON.toJson(root), StandardCharsets.UTF_8);
         AnimationLoader.invalidate(id);
         EmoteRegistry.reload();
         if (play) {
            EmoteEditor mod = EmoteEditor.getInstance();
            EmotionManager.play(id, mod == null || mod.thirdPersonOnEmote.isValue());
         }
      } catch (Throwable ignored) {
      }
   }

   @Override
   protected void renderStyled(GuiGraphics g, UiPalette p, int mouseX, int mouseY, float partialTick) {
      this.computeWindow(540.0F, 340.0F);
      Object m = g.pose();
      String sub = EmotionManager.isPlaying() && EmotionManager.getActive() != null
         ? "Играет: " + EmotionManager.getActive().id + " · ПКМ — в колесо (слот " + (this.wheelAssignSlot + 1) + ")"
         : "147 эмоций · ПКМ по карточке добавляет в слот колеса #" + (this.wheelAssignSlot + 1);
      this.drawWindowShell(m, p, "Emote Editor", sub, UiIcons.OUTLINE_LAYERS);

      float pad = 10.0F;
      float curY = this.winY + 46.0F;
      float innerW = this.winW - pad * 2.0F;
      float ix = this.winX + pad;

      // Top control bar: tabs + wheel + stop
      float bx = ix;
      bx += this.drawPillButton(m, p, bx, curY, 82.0F, 20.0F, "Библиотека", this.tab == 0, false, () -> this.tab = 0) + 5.0F;
      bx += this.drawPillButton(m, p, bx, curY, 84.0F, 20.0F, "Создать позу", this.tab == 1, false, () -> this.tab = 1) + 5.0F;

      float rx = ix + innerW;
      rx -= 52.0F;
      this.drawPillButton(m, p, rx, curY, 52.0F, 20.0F, "Стоп", false, true, EmotionManager::stop);
      rx -= 62.0F;
      this.drawPillButton(m, p, rx, curY, 57.0F, 20.0F, "Колесо", false, false, () -> {
         if (this.minecraft != null) this.minecraft.setScreen(new RadialMenuScreen(this));
      });
      curY += 26.0F;

      if (this.tab == 0) {
         // Search field + wheel slot selector pills (1..8)
         float searchW = Math.min(200.0F, innerW * 0.42F);
         this.drawTextField(m, p, this.searchField, ix, curY, searchW, 20.0F);
         float slotX = ix + searchW + 10.0F;
         Fonts.getSize(10, Fonts.Type.INTER_BOLD).drawLeftInRow(m, "Слот колеса:", slotX, curY, 20.0F, p.textMuted);
         slotX += Fonts.getSize(10, Fonts.Type.INTER_BOLD).getStringWidth("Слот колеса:") + 6.0F;
         for (int s = 0; s < 8; s++) {
            final int si = s;
            if (slotX + 18.0F <= ix + innerW) {
               this.drawPillButton(m, p, slotX, curY + 1.0F, 18.0F, 18.0F, String.valueOf(s + 1), this.wheelAssignSlot == s, false,
                  () -> this.wheelAssignSlot = si);
            }
            slotX += 21.0F;
         }
         curY += 26.0F;

         // Scrollable 3-column emote grid with icons
         float viewH = (this.winY + this.winH - pad) - curY;
         List<EmoteRegistry.EmoteEntry> list = this.filtered();
         int cols = 3;
         float gap = 6.0F;
         float cardW = (innerW - gap * (cols - 1)) / cols;
         float cardH = 38.0F;
         int rows = (list.size() + cols - 1) / cols;
         float contentH = rows * (cardH + gap);
         this.maxScroll = Math.max(0.0F, contentH - viewH + 4.0F);
         this.scroll = Mth.clamp(this.scroll, 0.0F, this.maxScroll);

         FontRenderer nameF = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
         FontRenderer idF = Fonts.getSize(9, Fonts.Type.INTER_DEFAULT);
         String activeId = EmotionManager.getActive() != null ? EmotionManager.getActive().id : "";
         EmoteEditor mod = EmoteEditor.getInstance();
         boolean tp = mod == null || mod.thirdPersonOnEmote.isValue();

         this.pushScissor(m, ix - 1.0F, curY, innerW + 2.0F, viewH);
         for (int i = 0; i < list.size(); i++) {
            EmoteRegistry.EmoteEntry e = list.get(i);
            int col = i % cols;
            int row = i / cols;
            float cx = ix + col * (cardW + gap);
            float cy = curY + row * (cardH + gap) - this.scroll;
            if (cy + cardH < curY - 4.0F || cy > curY + viewH + 4.0F) {
               continue;
            }
            boolean isPlaying = e.id().equals(activeId);
            boolean hov = this.isHovered(cx, cy, cardW, cardH) && mouseY >= curY && mouseY <= curY + viewH;
            p.drawCard(m, cx, cy, cardW, cardH, isPlaying, hov);

            float icS = 26.0F;
            float icX = cx + 6.0F;
            float icY = cy + (cardH - icS) * 0.5F;
            rectangle.render(ShapeProperties.create(m, icX, icY, icS, icS).round(6.0F).color(0x22000000).build());
            if (e.icon() != null) {
               GuiTextureRenderer.draw(m, e.icon(), icX, icY, icS, icS, 0, 0, 1, 1, 0xFFFFFFFF, 5.0F, FilterMode.LINEAR);
            } else {
               UiPalette.drawIcon(m, UiIcons.MENU_STAR, icX + 6.5F, icY + 6.5F, 13.0F, 13.0F, p.accent);
            }

            float tx = icX + icS + 7.0F;
            float tw = Math.max(20.0F, cardW - icS - 18.0F);
            nameF.drawStringWithScroll(m, e.name(), tx, cy + 9.0F, tw, isPlaying ? p.accent : p.textPrimary);
            idF.drawStringWithScroll(m, e.id(), tx, cy + 22.0F, tw, p.textMuted);

            if (mouseY >= curY && mouseY <= curY + viewH) {
               this.registerHit(cx, cy, cardW, cardH,
                  () -> EmotionManager.play(e.id(), tp),
                  () -> EmotionManager.setWheelSlot(this.wheelAssignSlot, e.id()));
            }
         }
         this.popScissor();
      } else {
         // Custom pose creator tab
         float nameW = innerW - 182.0F;
         this.drawTextField(m, p, this.customNameField, ix, curY, nameW, 20.0F);
         this.drawPillButton(m, p, ix + nameW + 6.0F, curY, 84.0F, 20.0F, "Сохранить", false, false, () -> this.saveCustom(false));
         this.drawPillButton(m, p, ix + nameW + 94.0F, curY, 88.0F, 20.0F, "Играть", true, false, () -> this.saveCustom(true));
         curY += 28.0F;

         // Bone selector pills
         float bGap = 5.0F;
         float bw = (innerW - bGap * (BONES.length - 1)) / BONES.length;
         for (int i = 0; i < BONES.length; i++) {
            final int bi = i;
            this.drawPillButton(m, p, ix + i * (bw + bGap), curY, bw, 20.0F, BONE_LABELS[i], this.selBone == bi, false,
               () -> this.selBone = bi);
         }
         curY += 30.0F;

         // Card holding 3 smooth sliders + loop toggle
         float cardH = 148.0F;
         p.drawCard(m, ix, curY, innerW, cardH, false, false);
         this.sliderX = ix + 14.0F;
         this.sliderW = innerW - 28.0F;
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
         float baseY = this.winY + 130.0F;
         for (int i = 0; i < 3; i++) {
            float sy = baseY + 14.0F + i * 32.0F;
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
