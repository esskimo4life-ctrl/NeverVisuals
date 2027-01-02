package dev.nevervisuals.implement.menu.styled;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.lwjgl.glfw.GLFW;
import dev.nevervisuals.api.repository.config.ConfigManager;
import dev.nevervisuals.api.repository.friend.Friend;
import dev.nevervisuals.api.repository.friend.FriendUtils;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.other.StringUtil;
import dev.nevervisuals.core.Main;
import dev.nevervisuals.implement.features.modules.client.Theme;
import dev.nevervisuals.implement.features.modules.world.Gps;

/**
 * Renders interactive Settings sub-pages (Themes, Friends, Waypoints, Configs) inside BentoDockClickGui.
 */
public final class SubPages implements QuickImports {

   private final SettingWidgets widgets;
   private String configInput = "";
   private String friendInput = "";
   private String waypointInput = "";
   private boolean configInputFocused = false;
   private boolean friendInputFocused = false;
   private boolean waypointInputFocused = false;

   private record ActionHit(float x, float y, float w, float h, int type, String payload, int extra) {
      boolean contains(double mx, double my) {
         return mx >= this.x && mx <= this.x + this.w && my >= this.y && my <= this.y + this.h;
      }
   }

   private static final int ACT_CFG_INPUT = 1;
   private static final int ACT_CFG_CREATE = 2;
   private static final int ACT_CFG_LOAD = 3;
   private static final int ACT_CFG_SAVE = 4;
   private static final int ACT_CFG_DELETE = 5;
   private static final int ACT_THEME_PRESET = 8;
   private static final int ACT_FRIEND_INPUT = 12;
   private static final int ACT_FRIEND_ADD = 13;
   private static final int ACT_FRIEND_REMOVE = 14;
   private static final int ACT_WP_INPUT = 15;
   private static final int ACT_WP_ADD = 16;
   private static final int ACT_WP_TRACK = 17;
   private static final int ACT_WP_DELETE = 18;
   private static final int ACT_WP_CLEAR = 19;
   private static final int ACT_WP_TOGGLE_GPS = 20;
   private static final int ACT_RESET_HUD = 21;

   private final List<ActionHit> hits = new ArrayList<>();

   public SubPages(SettingWidgets widgets) {
      this.widgets = widgets;
   }

   public void resetHits() {
      this.hits.clear();
   }

   public void clearFocus() {
      this.configInputFocused = false;
      this.friendInputFocused = false;
      this.waypointInputFocused = false;
   }

   public boolean isTyping() {
      return this.configInputFocused || this.friendInputFocused || this.waypointInputFocused;
   }

   public float renderConfigs(Object matrix, float x, float y, float w, UiPalette p) {
      FontRenderer titleFont = Fonts.getSize(13, Fonts.Type.INTER_BOLD);
      FontRenderer bodyFont = Fonts.getSize(12, Fonts.Type.INTER_DEFAULT);
      FontRenderer smallFont = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);

      p.drawCard(matrix, x, y, w, 46.0F, true, false);
      titleFont.drawString(matrix, "Создать / Сохранить конфиг", x + 10.0F, y + 7.0F, p.textPrimary);

      float inputW = Math.max(80.0F, w - 92.0F);
      p.drawControl(matrix, x + 10.0F, y + 22.0F, inputW, 17.0F, 6.0F, this.configInputFocused);
      String cursor = this.configInputFocused && (System.currentTimeMillis() / 500L) % 2L == 0L ? "|" : "";
      String disp = this.configInput.isEmpty() && !this.configInputFocused ? "Название конфига..." : this.configInput + cursor;
      bodyFont.drawStringWithScroll(matrix, disp, x + 15.0F, y + 26.5F, inputW - 10.0F, this.configInput.isEmpty() ? p.textSecondary : p.textPrimary);
      this.hits.add(new ActionHit(x + 10.0F, y + 22.0F, inputW, 17.0F, ACT_CFG_INPUT, null, 0));

      p.drawControl(matrix, x + inputW + 16.0F, y + 22.0F, 66.0F, 17.0F, 6.0F, true);
      smallFont.drawCenteredInRow(matrix, "Сохранить", x + inputW + 16.0F, y + 22.0F, 66.0F, 17.0F, p.textPrimary);
      this.hits.add(new ActionHit(x + inputW + 16.0F, y + 22.0F, 66.0F, 17.0F, ACT_CFG_CREATE, null, 0));

      float curY = y + 54.0F;
      ConfigManager cfgMgr = Main.getInstance().getConfigManager();
      String activeName = cfgMgr != null && cfgMgr.getCurrentConfig() != null
         ? cfgMgr.getCurrentConfig().getName().replace(".never", "")
         : "default";

      File[] files = ConfigManager.CONFIGS_FOLDER.listFiles((dir, name) -> name.endsWith(".never"));
      if (files == null || files.length == 0) {
         p.drawCard(matrix, x, curY, w, 28.0F, false, false);
         bodyFont.drawString(matrix, "Нет сохранённых конфигов в NeverVisuals/configs", x + 10.0F, curY + 10.0F, p.textSecondary);
         return 88.0F;
      }

      Arrays.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
      for (File f : files) {
         String name = f.getName().replace(".never", "");
         boolean isActive = name.equalsIgnoreCase(activeName);
         p.drawCard(matrix, x, curY, w, 28.0F, isActive, false);
         bodyFont.drawStringWithScroll(matrix, name, x + 10.0F, curY + 9.5F, Math.max(40.0F, w - 160.0F), isActive ? p.accent : p.textPrimary);

         float delX = x + w - 42.0F;
         float saveX = delX - 48.0F;
         float loadX = saveX - 54.0F;
         float btnY = curY + 6.0F;

         p.drawControl(matrix, loadX, btnY, 50.0F, 16.0F, 5.0F, isActive);
         smallFont.drawCenteredInRow(matrix, "Загрузить", loadX, btnY, 50.0F, 16.0F, p.textPrimary);
         this.hits.add(new ActionHit(loadX, btnY, 50.0F, 16.0F, ACT_CFG_LOAD, name, 0));

         p.drawControl(matrix, saveX, btnY, 44.0F, 16.0F, 5.0F, false);
         smallFont.drawCenteredInRow(matrix, "Сохр.", saveX, btnY, 44.0F, 16.0F, p.textSecondary);
         this.hits.add(new ActionHit(saveX, btnY, 44.0F, 16.0F, ACT_CFG_SAVE, name, 0));

         if (!"default".equalsIgnoreCase(name)) {
            p.drawControl(matrix, delX, btnY, 34.0F, 16.0F, 5.0F, false);
            smallFont.drawCenteredInRow(matrix, "Удал.", delX, btnY, 34.0F, 16.0F, 0xFFF87171);
            this.hits.add(new ActionHit(delX, btnY, 34.0F, 16.0F, ACT_CFG_DELETE, name, 0));
         }
         curY += 33.0F;
      }
      return curY - y + 4.0F;
   }

   public float renderThemes(Object matrix, float x, float y, float w, UiPalette p, int mouseX, int mouseY) {
      FontRenderer titleFont = Fonts.getSize(13, Fonts.Type.INTER_BOLD);
      FontRenderer smallFont = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);
      FontRenderer boldSmall = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      Theme theme = Theme.getInstance();
      if (theme == null) {
         return 0.0F;
      }

      float curY = y;

      int cols = 3;
      float gap = 7.0F;
      float cardH = 30.0F;
      int rows = (Theme.PRESETS.length + cols - 1) / cols;
      float presetBoxH = 28.0F + rows * (cardH + 6.0F);
      p.drawCard(matrix, x, curY, w, presetBoxH, false, false);
      titleFont.drawString(matrix, "Цвет темы (однотонный)", x + 10.0F, curY + 8.0F, p.textPrimary);

      float cw = (w - 20.0F - gap * (cols - 1)) / cols;
      float gy = curY + 25.0F;
      for (int i = 0; i < Theme.PRESETS.length; i++) {
         String presetName = Theme.PRESETS[i];
         int col = i % cols;
         int row = i / cols;
         float cx = x + 10.0F + col * (cw + gap);
         float cy = gy + row * (cardH + 6.0F);
         boolean active = presetName.equals(theme.preset.getSelected());
         int colHex = "Custom".equals(presetName) ? theme.primaryColor.getColor() : Theme.presetColors(presetName)[0];

         p.drawControl(matrix, cx, cy, cw, cardH, 7.0F, active);
         rectangle.render(
            ShapeProperties.create(matrix, cx + 8.0F, cy + 8.0F, 14.0F, 14.0F)
               .round(4.0F)
               .color(colHex)
               .build()
         );
         boldSmall.drawString(matrix, presetName, cx + 28.0F, cy + 10.5F, active ? p.textPrimary : p.textSecondary);
         if (active) {
            UiPalette.drawIcon(matrix, UiIcons.OUTLINE_CHECK, cx + cw - 17.0F, cy + 9.5F, 11.0F, 11.0F, p.accent);
         }
         this.hits.add(new ActionHit(cx, cy, cw, cardH, ACT_THEME_PRESET, presetName, 0));
      }
      curY += presetBoxH + 8.0F;

      p.drawCard(matrix, x, curY, w, 54.0F, false, false);
      titleFont.drawString(matrix, "Never Visuals HUD", x + 10.0F, curY + 8.0F, p.textPrimary);
      float resetW = w - 20.0F;
      float resetY = curY + 25.0F;
      p.drawControl(matrix, x + 10.0F, resetY, resetW, 21.0F, 5.5F, false);
      boldSmall.drawCenteredInRow(matrix, "Сбросить позиции и масштаб HUD", x + 10.0F, resetY, resetW, 21.0F, p.textPrimary);
      this.hits.add(new ActionHit(x + 10.0F, resetY, resetW, 21.0F, ACT_RESET_HUD, null, 0));
      curY += 62.0F;

      // 4. Custom picker if Custom is selected
      if (theme.preset.isSelected("Custom")) {
         float settingsH = this.widgets.measureSettingsHeight(theme.settings(), w - 20.0F);
         if (settingsH > 1.0F) {
            p.drawCard(matrix, x, curY, w, settingsH + 14.0F, false, false);
            this.widgets.renderSettings(matrix, theme.settings(), x + 10.0F, curY + 7.0F, w - 20.0F, p, mouseX, mouseY);
            curY += settingsH + 18.0F;
         }
      }
      return curY - y;
   }

   public float renderFriends(Object matrix, float x, float y, float w, UiPalette p) {
      FontRenderer titleFont = Fonts.getSize(13, Fonts.Type.INTER_BOLD);
      FontRenderer bodyFont = Fonts.getSize(12, Fonts.Type.INTER_DEFAULT);
      FontRenderer smallFont = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);

      String userName = mc.getUser() != null ? mc.getUser().getName() : "Игрок";
      String role = StringUtil.getUserRole();
      p.drawCard(matrix, x, y, w, 34.0F, true, false);
      titleFont.drawString(matrix, userName, x + 10.0F, y + 7.0F, p.textPrimary);
      smallFont.drawString(matrix, "Роль: " + role + "  |  Друзей: " + FriendUtils.getFriends().size(), x + 10.0F, y + 20.0F, p.textSecondary);

      float addY = y + 41.0F;
      p.drawCard(matrix, x, addY, w, 46.0F, false, false);
      titleFont.drawString(matrix, "Добавить друга", x + 10.0F, addY + 7.0F, p.textPrimary);
      float inputW = Math.max(80.0F, w - 92.0F);
      p.drawControl(matrix, x + 10.0F, addY + 22.0F, inputW, 17.0F, 6.0F, this.friendInputFocused);
      String cursor = this.friendInputFocused && (System.currentTimeMillis() / 500L) % 2L == 0L ? "|" : "";
      String disp = this.friendInput.isEmpty() && !this.friendInputFocused ? "Никнейм..." : this.friendInput + cursor;
      bodyFont.drawStringWithScroll(matrix, disp, x + 15.0F, addY + 26.5F, inputW - 10.0F, this.friendInput.isEmpty() ? p.textSecondary : p.textPrimary);
      this.hits.add(new ActionHit(x + 10.0F, addY + 22.0F, inputW, 17.0F, ACT_FRIEND_INPUT, null, 0));

      p.drawControl(matrix, x + inputW + 16.0F, addY + 22.0F, 66.0F, 17.0F, 6.0F, true);
      smallFont.drawCenteredInRow(matrix, "Добавить", x + inputW + 16.0F, addY + 22.0F, 66.0F, 17.0F, p.textPrimary);
      this.hits.add(new ActionHit(x + inputW + 16.0F, addY + 22.0F, 66.0F, 17.0F, ACT_FRIEND_ADD, null, 0));

      float curY = addY + 53.0F;
      List<Friend> friends = FriendUtils.getFriends();
      if (friends.isEmpty()) {
         p.drawCard(matrix, x, curY, w, 28.0F, false, false);
         bodyFont.drawString(matrix, "Список друзей пуст", x + 10.0F, curY + 10.0F, p.textSecondary);
         return curY - y + 32.0F;
      }

      for (Friend friend : new ArrayList<>(friends)) {
         p.drawCard(matrix, x, curY, w, 26.0F, false, false);
         bodyFont.drawStringWithScroll(matrix, friend.getName(), x + 10.0F, curY + 9.0F, w - 62.0F, p.textPrimary);
         p.drawControl(matrix, x + w - 44.0F, curY + 5.5F, 36.0F, 15.0F, 4.5F, false);
         smallFont.drawCenteredInRow(matrix, "Удал.", x + w - 44.0F, curY + 5.5F, 36.0F, 15.0F, 0xFFF87171);
         this.hits.add(new ActionHit(x + w - 44.0F, curY + 5.5F, 36.0F, 15.0F, ACT_FRIEND_REMOVE, friend.getName(), 0));
         curY += 31.0F;
      }
      return curY - y + 4.0F;
   }

   public float renderWaypoints(Object matrix, float x, float y, float w, UiPalette p, int mouseX, int mouseY) {
      FontRenderer titleFont = Fonts.getSize(13, Fonts.Type.INTER_BOLD);
      FontRenderer bodyFont = Fonts.getSize(12, Fonts.Type.INTER_BOLD);
      FontRenderer smallFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      Gps gps = Gps.getInstance();

      float curY = y;
      if (gps != null) {
         boolean gpsOn = gps.isEnabled();
         p.drawCard(matrix, x, curY, w, 32.0F, gpsOn, false);
         titleFont.drawString(matrix, "GPS", x + 12.0F, curY + 5.5F, gpsOn ? p.textPrimary : p.textSecondary);
         Fonts.getSize(10, Fonts.Type.INTER_BOLD).drawString(matrix, gps.getDescription(), x + 12.0F, curY + 17.5F, p.textMuted);
         p.drawSwitch(matrix, x + w - 34.0F, curY + 10.0F, gpsOn);
         this.hits.add(new ActionHit(x, curY, w, 32.0F, ACT_WP_TOGGLE_GPS, null, 0));
         curY += 39.0F;
      }
      // Add waypoint at current player coordinates + Active GPS status
      p.drawCard(matrix, x, curY, w, 46.0F, true, false);
      String gpsStatus = gps != null && gps.isEnabled() && gps.getTargetPos() != null
         ? String.format("GPS: %d, %d, %d", gps.getTargetPos().getX(), gps.getTargetPos().getY(), gps.getTargetPos().getZ())
         : "Сохранить метку (текущая позиция)";
      titleFont.drawString(matrix, gpsStatus, x + 10.0F, curY + 7.0F, p.textPrimary);
      if (gps != null && gps.getTargetPos() != null) {
         p.drawControl(matrix, x + w - 54.0F, curY + 5.0F, 44.0F, 14.0F, 4.5F, false);
         smallFont.drawCenteredInRow(matrix, "Сброс", x + w - 54.0F, curY + 5.0F, 44.0F, 14.0F, 0xFFF87171);
         this.hits.add(new ActionHit(x + w - 54.0F, curY + 5.0F, 44.0F, 14.0F, ACT_WP_CLEAR, null, 0));
      }

      float inputW = Math.max(80.0F, w - 88.0F);
      p.drawControl(matrix, x + 10.0F, curY + 22.0F, inputW, 17.0F, 6.0F, this.waypointInputFocused);
      String cursor = this.waypointInputFocused && (System.currentTimeMillis() / 500L) % 2L == 0L ? "|" : "";
      String disp = this.waypointInput.isEmpty() && !this.waypointInputFocused ? "Имя метки (.gps add)..." : this.waypointInput + cursor;
      bodyFont.drawStringWithScroll(matrix, disp, x + 15.0F, curY + 26.5F, inputW - 10.0F, this.waypointInput.isEmpty() ? p.textSecondary : p.textPrimary);
      this.hits.add(new ActionHit(x + 10.0F, curY + 22.0F, inputW, 17.0F, ACT_WP_INPUT, null, 0));

      p.drawControl(matrix, x + inputW + 16.0F, curY + 22.0F, 62.0F, 17.0F, 6.0F, true);
      smallFont.drawCenteredInRow(matrix, "Сюда", x + inputW + 16.0F, curY + 22.0F, 62.0F, 17.0F, p.textPrimary);
      this.hits.add(new ActionHit(x + inputW + 16.0F, curY + 22.0F, 62.0F, 17.0F, ACT_WP_ADD, null, 0));
      curY += 53.0F;

      List<Gps.Waypoint> waypoints = Gps.listWaypoints();
      if (waypoints.isEmpty()) {
         p.drawCard(matrix, x, curY, w, 28.0F, false, false);
         bodyFont.drawString(matrix, "Меток пока нет (.gps <x> <y> <z> или Сюда)", x + 10.0F, curY + 10.0F, p.textSecondary);
         curY += 34.0F;
      } else {
         for (Gps.Waypoint wp : waypoints) {
            p.drawCard(matrix, x, curY, w, 28.0F, false, false);
            int wpCol = wp.color() != 0 ? wp.color() : p.accent;
            rectangle.render(ShapeProperties.create(matrix, x + 9.0F, curY + 10.5F, 7.0F, 7.0F).round(3.5F).color(wpCol).build());
            String dimTag = wp.dimension().contains("nether") ? "Незер" : (wp.dimension().contains("end") ? "Энд" : "Мир");
            String label = String.format("%s  (%d, %d, %d) · %s", wp.name(), Math.round(wp.x()), Math.round(wp.y()), Math.round(wp.z()), dimTag);
            bodyFont.drawStringWithScroll(matrix, label, x + 21.0F, curY + 9.5F, Math.max(40.0F, w - 117.0F), p.textPrimary);

            float delX = x + w - 42.0F;
            float trackX = delX - 48.0F;
            p.drawControl(matrix, trackX, curY + 6.0F, 44.0F, 16.0F, 5.0F, true);
            smallFont.drawCenteredInRow(matrix, "Вести", trackX, curY + 6.0F, 44.0F, 16.0F, p.textPrimary);
            this.hits.add(new ActionHit(trackX, curY + 6.0F, 44.0F, 16.0F, ACT_WP_TRACK, wp.name(), 0));

            p.drawControl(matrix, delX, curY + 6.0F, 34.0F, 16.0F, 5.0F, false);
            smallFont.drawCenteredInRow(matrix, "Удал.", delX, curY + 6.0F, 34.0F, 16.0F, 0xFFF87171);
            this.hits.add(new ActionHit(delX, curY + 6.0F, 34.0F, 16.0F, ACT_WP_DELETE, wp.name(), 0));
            curY += 33.0F;
         }
      }

      if (gps != null) {
         float settingsH = this.widgets.measureSettingsHeight(gps.settings(), w - 20.0F);
         if (settingsH > 1.0F) {
            curY += 4.0F;
            p.drawCard(matrix, x, curY, w, settingsH + 14.0F, false, false);
            this.widgets.renderSettings(matrix, gps.settings(), x + 10.0F, curY + 7.0F, w - 20.0F, p, mouseX, mouseY);
            curY += settingsH + 18.0F;
         }
      }
      return curY - y;
   }

   public boolean mouseClicked(double mouseX, double mouseY) {
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         ActionHit hit = this.hits.get(i);
         if (!hit.contains(mouseX, mouseY)) {
            continue;
         }
         switch (hit.type) {
            case ACT_CFG_INPUT -> {
               this.clearFocus();
               this.configInputFocused = true;
               return true;
            }
            case ACT_CFG_CREATE -> {
               String name = this.configInput.trim();
               if (!name.isEmpty() && Main.getInstance().getConfigManager() != null) {
                  Main.getInstance().getConfigManager().save(name);
                  Main.getInstance().getConfigManager().load(name);
                  this.configInput = "";
                  this.configInputFocused = false;
               }
               return true;
            }
            case ACT_CFG_LOAD -> {
               if (Main.getInstance().getConfigManager() != null) {
                  Main.getInstance().getConfigManager().load(hit.payload);
               }
               return true;
            }
            case ACT_CFG_SAVE -> {
               if (Main.getInstance().getConfigManager() != null) {
                  Main.getInstance().getConfigManager().save(hit.payload);
               }
               return true;
            }
            case ACT_CFG_DELETE -> {
               File target = new File(ConfigManager.CONFIGS_FOLDER, hit.payload + ".never");
               if (target.exists()) {
                  target.delete();
               }
               return true;
            }
            case ACT_THEME_PRESET -> {
               Theme theme = Theme.getInstance();
               if (theme != null) {
                  theme.preset.setSelected(hit.payload);
                  theme.applyPreset(hit.payload);
               }
               return true;
            }
            case ACT_FRIEND_INPUT -> {
               this.clearFocus();
               this.friendInputFocused = true;
               return true;
            }
            case ACT_FRIEND_ADD -> {
               String name = this.friendInput.trim();
               if (!name.isEmpty() && !FriendUtils.isFriend(name)) {
                  FriendUtils.addFriend(name);
                  this.friendInput = "";
                  this.friendInputFocused = false;
               }
               return true;
            }
            case ACT_FRIEND_REMOVE -> {
               FriendUtils.removeFriend(hit.payload);
               return true;
            }
            case ACT_WP_INPUT -> {
               this.clearFocus();
               this.waypointInputFocused = true;
               return true;
            }
            case ACT_WP_ADD -> {
               this.submitWaypointHere();
               return true;
            }
            case ACT_WP_TRACK -> {
               Gps.trackWaypoint(hit.payload);
               return true;
            }
            case ACT_WP_DELETE -> {
               Gps.removeWaypoint(hit.payload);
               return true;
            }
            case ACT_WP_CLEAR -> {
               Gps gps = Gps.getInstance();
               if (gps != null) {
                  gps.setTarget(null, true);
               }
               return true;
            }
            case ACT_WP_TOGGLE_GPS -> {
               Gps gps = Gps.getInstance();
               if (gps != null) {
                  gps.switchState();
               }
               return true;
            }
            case ACT_RESET_HUD -> {
               dev.nevervisuals.api.feature.draggable.DraggableRepository repo = dev.nevervisuals.api.feature.draggable.DraggableRepository.getInstance();
               if (repo != null) {
                  repo.resetAllPositions();
               }
               return true;
            }
         }
      }
      this.clearFocus();
      return false;
   }

   private void submitWaypointHere() {
      if (mc.player == null) {
         return;
      }
      String name = this.waypointInput.trim();
      if (name.isEmpty()) {
         name = "wp_" + (Gps.listWaypoints().size() + 1);
      }
      Theme theme = Theme.getInstance();
      int fallbackCol = theme != null ? theme.getPrimaryColor() : 0xFF8B5CF6;
      int col = dev.nevervisuals.base.util.render.WaypointVisuals.resolveDefaultWaypointColor(name, fallbackCol);
      Gps.addWaypoint(name, mc.player.getX(), mc.player.getY(), mc.player.getZ(), col, false);
      this.waypointInput = "";
      this.waypointInputFocused = false;
   }

   public boolean keyPressed(int keyCode) {
      if (this.configInputFocused) {
         if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            this.configInputFocused = false;
            return true;
         }
         if (keyCode == GLFW.GLFW_KEY_ENTER) {
            String name = this.configInput.trim();
            if (!name.isEmpty() && Main.getInstance().getConfigManager() != null) {
               Main.getInstance().getConfigManager().save(name);
               Main.getInstance().getConfigManager().load(name);
               this.configInput = "";
               this.configInputFocused = false;
            }
            return true;
         }
         if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !this.configInput.isEmpty()) {
            this.configInput = this.configInput.substring(0, this.configInput.length() - 1);
            return true;
         }
      }
      if (this.friendInputFocused) {
         if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            this.friendInputFocused = false;
            return true;
         }
         if (keyCode == GLFW.GLFW_KEY_ENTER) {
            String name = this.friendInput.trim();
            if (!name.isEmpty() && !FriendUtils.isFriend(name)) {
               FriendUtils.addFriend(name);
               this.friendInput = "";
               this.friendInputFocused = false;
            }
            return true;
         }
         if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !this.friendInput.isEmpty()) {
            this.friendInput = this.friendInput.substring(0, this.friendInput.length() - 1);
            return true;
         }
      }
      if (this.waypointInputFocused) {
         if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            this.waypointInputFocused = false;
            return true;
         }
         if (keyCode == GLFW.GLFW_KEY_ENTER) {
            this.submitWaypointHere();
            return true;
         }
         if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !this.waypointInput.isEmpty()) {
            this.waypointInput = this.waypointInput.substring(0, this.waypointInput.length() - 1);
            return true;
         }
      }
      return false;
   }

   public boolean charTyped(char chr) {
      if (chr < 32) {
         return false;
      }
      if (this.configInputFocused) {
         if (this.configInput.length() < 24 && (Character.isLetterOrDigit(chr) || chr == '_' || chr == '-')) {
            this.configInput += chr;
         }
         return true;
      }
      if (this.friendInputFocused) {
         if (this.friendInput.length() < 16 && (Character.isLetterOrDigit(chr) || chr == '_')) {
            this.friendInput += chr;
         }
         return true;
      }
      if (this.waypointInputFocused) {
         if (this.waypointInput.length() < 20 && (Character.isLetterOrDigit(chr) || chr == '_' || chr == '-' || chr == ' ')) {
            this.waypointInput += chr;
         }
         return true;
      }
      return false;
   }
}
