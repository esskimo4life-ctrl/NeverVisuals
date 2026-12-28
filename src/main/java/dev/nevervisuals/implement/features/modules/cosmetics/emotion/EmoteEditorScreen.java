package dev.nevervisuals.implement.features.modules.cosmetics.emotion;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Interactive Emote Browser + Custom Keyframe Pose Editor (147 bundled emotes + custom JSON saving).
 */
public class EmoteEditorScreen extends Screen {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final String[] BONES = {"head", "body", "leftArm", "rightArm", "leftLeg", "rightLeg"};

   private final Screen parent;
   private EditBox searchBox;
   private EditBox customNameBox;
   private int tab = 0; // 0 = browse, 1 = create custom
   private int page = 0;

   // Simple custom emote pose creator
   private int selBone = 3; // rightArm
   private final float[] pitch = new float[6];
   private final float[] yaw = new float[6];
   private final float[] roll = new float[6];
   private int dragAxis = -1;

   public EmoteEditorScreen(Screen parent) {
      super(Component.literal("Emote Editor"));
      this.parent = parent;
   }

   @Override
   protected void init() {
      this.clearWidgets();
      int cx = this.width / 2;
      this.addRenderableWidget(Button.builder(Component.literal(tab == 0 ? "§bБиблиотека" : "Библиотека"), b -> {
         tab = 0; init();
      }).bounds(cx - 160, 12, 95, 18).build());
      this.addRenderableWidget(Button.builder(Component.literal(tab == 1 ? "§bСоздать эмоцию" : "Создать эмоцию"), b -> {
         tab = 1; init();
      }).bounds(cx - 60, 12, 115, 18).build());
      this.addRenderableWidget(Button.builder(Component.literal("Стоп"), b -> EmotionManager.stop())
         .bounds(cx + 60, 12, 48, 18).build());
      this.addRenderableWidget(Button.builder(Component.literal("Закрыть"), b -> this.onClose())
         .bounds(cx + 112, 12, 52, 18).build());

      if (tab == 0) {
         String q = this.searchBox != null ? this.searchBox.getValue() : "";
         this.searchBox = new EditBox(this.font, cx - 160, 36, 220, 18, Component.literal("Поиск"));
         this.searchBox.setValue(q);
         this.searchBox.setResponder(s -> { page = 0; });
         this.addRenderableWidget(this.searchBox);
         this.addRenderableWidget(Button.builder(Component.literal("<"), b -> { page = Math.max(0, page - 1); init(); })
            .bounds(cx + 66, 36, 24, 18).build());
         this.addRenderableWidget(Button.builder(Component.literal(">"), b -> { page++; init(); })
            .bounds(cx + 94, 36, 24, 18).build());
         this.addRenderableWidget(Button.builder(Component.literal("Колесо"), b -> {
            if (this.minecraft != null) this.minecraft.setScreen(new RadialMenuScreen(this));
         }).bounds(cx + 122, 36, 44, 18).build());

         List<EmoteRegistry.EmoteEntry> list = filtered();
         int perPage = 12;
         int start = page * perPage;
         if (start >= list.size() && page > 0) { page = 0; start = 0; }
         for (int i = 0; i < perPage && start + i < list.size(); i++) {
            EmoteRegistry.EmoteEntry e = list.get(start + i);
            int col = i % 2;
            int row = i / 2;
            int bx = cx - 160 + col * 166;
            int by = 62 + row * 22;
            String label = e.name().length() > 20 ? e.name().substring(0, 19) + "…" : e.name();
            this.addRenderableWidget(Button.builder(Component.literal(label), b -> {
               EmotionManager.play(e.id(), true);
               EmotionManager.setWheelSlot(0, e.id());
            }).bounds(bx, by, 160, 18).build());
         }
      } else {
         this.customNameBox = new EditBox(this.font, cx - 150, 40, 180, 18, Component.literal("id"));
         this.customNameBox.setValue("my_emote");
         this.addRenderableWidget(this.customNameBox);
         this.addRenderableWidget(Button.builder(Component.literal("Сохранить и играть"), b -> saveCustomAndPlay())
            .bounds(cx + 36, 40, 118, 18).build());
         this.addBoneButtons(cx);
      }
   }

   private void addBoneButtons(int cx) {
      for (int i = 0; i < BONES.length; i++) {
         final int bi = i;
         int bx = cx - 156 + i * 53;
         String label = bi == this.selBone ? "§b" + BONES[bi] : BONES[bi];
         this.addRenderableWidget(Button.builder(Component.literal(label), b -> {
            this.selBone = bi;
            this.init();
         }).bounds(bx, 66, 51, 18).build());
      }
   }

   private List<EmoteRegistry.EmoteEntry> filtered() {
      String q = (searchBox != null ? searchBox.getValue() : "").trim().toLowerCase(Locale.ROOT);
      List<EmoteRegistry.EmoteEntry> out = new ArrayList<>();
      for (EmoteRegistry.EmoteEntry e : EmoteRegistry.getAll()) {
         if (q.isEmpty() || e.name().toLowerCase(Locale.ROOT).contains(q) || e.id().toLowerCase(Locale.ROOT).contains(q)) {
            out.add(e);
         }
      }
      return out;
   }

   private void saveCustomAndPlay() {
      String id = this.customNameBox.getValue().trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
      if (id.isEmpty()) id = "my_emote";
      try {
         File dir = new File("./NeverVisuals/emotes");
         if (!dir.exists()) dir.mkdirs();
         JsonObject root = new JsonObject();
         JsonObject emote = new JsonObject();
         emote.addProperty("isLoop", "true");
         emote.addProperty("beginTick", 0);
         emote.addProperty("endTick", 40);
         emote.addProperty("degrees", true);
         JsonArray moves = new JsonArray();
         JsonObject mv0 = new JsonObject();
         mv0.addProperty("tick", 0);
         JsonObject mv1 = new JsonObject();
         mv1.addProperty("tick", 20);
         for (int i = 0; i < BONES.length; i++) {
            JsonObject p0 = new JsonObject();
            p0.addProperty("pitch", 0); p0.addProperty("yaw", 0); p0.addProperty("roll", 0);
            mv0.add(BONES[i], p0);
            JsonObject p1 = new JsonObject();
            p1.addProperty("pitch", pitch[i]); p1.addProperty("yaw", yaw[i]); p1.addProperty("roll", roll[i]);
            mv1.add(BONES[i], p1);
         }
         moves.add(mv0); moves.add(mv1);
         emote.add("moves", moves);
         root.add("emote", emote);
         Files.writeString(new File(dir, id + ".json").toPath(), GSON.toJson(root), StandardCharsets.UTF_8);
         AnimationLoader.invalidate(id);
         EmoteRegistry.reload();
         EmotionManager.play(id, true);
      } catch (Throwable ignored) {
      }
   }

   @Override
   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      g.fill(0, 0, this.width, this.height, 0xB80A0B10);
      if (tab == 1) {
         int cx = this.width / 2;
         String[] labels = {"Pitch (X)", "Yaw (Y)", "Roll (Z)"};
         float[] vals = {pitch[selBone], yaw[selBone], roll[selBone]};
         for (int i = 0; i < 3; i++) {
            int sy = 102 + i * 34;
            int sx = cx - 140;
            int sw = 280;
            float norm = (vals[i] + 180.0F) / 360.0F;
            g.drawString(this.font, BONES[selBone] + " " + labels[i] + ": " + Math.round(vals[i]) + "°", sx, sy - 11, 0xFFF4F4F7);
            g.fill(sx, sy, sx + sw, sy + 10, 0xFF1F2333);
            g.fill(sx, sy, sx + Math.round(sw * Mth.clamp(norm, 0.0F, 1.0F)), sy + 10, 0xFF38BDF8);
         }
      }
      super.render(g, mouseX, mouseY, partialTick);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      if (tab == 1) {
         int cx = this.width / 2;
         for (int i = 0; i < 3; i++) {
            int sy = 102 + i * 34;
            if (event.x() >= cx - 140 && event.x() <= cx + 140 && event.y() >= sy - 4 && event.y() <= sy + 14) {
               dragAxis = i;
               updateAxis(event.x(), cx - 140, 280);
               return true;
            }
         }
      }
      return super.mouseClicked(event, doubleClick);
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
      if (tab == 1 && dragAxis >= 0) {
         updateAxis(event.x(), this.width / 2 - 140, 280);
         return true;
      }
      return super.mouseDragged(event, dx, dy);
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent event) {
      dragAxis = -1;
      return super.mouseReleased(event);
   }

   private void updateAxis(double mx, int sx, int sw) {
      float deg = Mth.clamp((float)(mx - sx) / sw, 0.0F, 1.0F) * 360.0F - 180.0F;
      if (dragAxis == 0) pitch[selBone] = deg;
      else if (dragAxis == 1) yaw[selBone] = deg;
      else if (dragAxis == 2) roll[selBone] = deg;
   }

   @Override
   public void onClose() {
      if (this.minecraft != null) this.minecraft.setScreen(this.parent);
   }
}
