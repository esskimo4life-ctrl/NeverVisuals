package dev.nevervisuals.implement.menu.pause;

import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.api.system.sound.SoundManager;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.render.compat.GuiRenderFlusher;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager.AutoMineState;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager.LiteEvent;
import dev.nevervisuals.implement.features.modules.client.holyworld.HolyWorldApiManager.Snapshot;
import dev.nevervisuals.implement.features.modules.hud.ClickGuiEditor;
import dev.nevervisuals.implement.menu.MenuScreen;
import dev.nevervisuals.implement.menu.styled.ClickGuiDecorRenderer;
import dev.nevervisuals.implement.menu.styled.UiAnim;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ShareToLanScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.Scoreboard;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

/**
 * Two-column NeverPauseMenu-inspired ESC pause screen tailored for HolyWorld ("холик"),
 * synced dynamically to client Theme with live ping sparkline, AutoMine & Lite events,
 * and interactive 27-slot Inventory preview with custom hover tooltips.
 */
public final class NeverPauseScreen extends Screen implements QuickImports {
   private static final float LEFT_W = 196.0F;
   private static final float RIGHT_W = 228.0F;
   private static final float COL_GAP = 10.0F;
   private static final float TOTAL_W = LEFT_W + COL_GAP + RIGHT_W;
   private static final float TOTAL_H = 226.0F;

   private static final int ACT_RESUME = 1;
   private static final int ACT_CLICKGUI = 2;
   private static final int ACT_OPTIONS = 3;
   private static final int ACT_ADVANCEMENTS = 4;
   private static final int ACT_STATS = 5;
   private static final int ACT_LAN_OR_SERVERS = 6;
   private static final int ACT_DISCONNECT = 7;
   private static final int ACT_REFRESH_HW = 8;

   // Persistent session tracking across ESC open/close
   private static String trackedSessionKey = "";
   private static long sessionStartMs = System.currentTimeMillis();
   private static final int PING_CAP = 36;
   private static final int[] pingHistory = new int[PING_CAP];
   private static int pingCount = 0;
   private static int pingHead = 0;
   private static long lastPingSampleMs = 0L;

   private record BtnHit(float x, float y, float w, float h, int action) {
      boolean contains(double mx, double my) {
         return mx >= this.x && mx <= this.x + this.w && my >= this.y && my <= this.y + this.h;
      }
   }

   private final ClickGuiDecorRenderer decor = new ClickGuiDecorRenderer();
   private final List<BtnHit> hits = new ArrayList<>();
   private float openAnim = 0.0F;
   private long lastNanos = 0L;
   private float pivotX, pivotY, totalScale = 1.0F;

   private ItemStack hoveredStack = ItemStack.EMPTY;
   private float hoveredSlotX, hoveredSlotY;

   public NeverPauseScreen() {
      super(Component.literal("Pause"));
      this.syncSession();
   }

   private void syncSession() {
      ServerData srv = mc.getCurrentServer();
      String key = srv != null ? srv.ip : (mc.isLocalServer() ? "local" : "none");
      if (!key.equals(trackedSessionKey)) {
         trackedSessionKey = key;
         sessionStartMs = System.currentTimeMillis();
         pingCount = 0;
         pingHead = 0;
         lastPingSampleMs = 0L;
      }
   }

   private void samplePing(int ping) {
      long now = System.currentTimeMillis();
      if (now - lastPingSampleMs < 450L) {
         return;
      }
      lastPingSampleMs = now;
      pingHistory[pingHead] = Math.max(0, ping);
      pingHead = (pingHead + 1) % PING_CAP;
      if (pingCount < PING_CAP) {
         pingCount++;
      }
   }

   @Override
   public boolean isPauseScreen() {
      return true;
   }

   private double[] toCanvas(double rawX, double rawY) {
      return new double[]{
         this.pivotX + (rawX - this.pivotX) / this.totalScale,
         this.pivotY + (rawY - this.pivotY) / this.totalScale
      };
   }

   private String detectHolyWorldBadge() {
      ServerData server = mc.getCurrentServer();
      String ip = server != null && server.ip != null ? server.ip.toLowerCase(Locale.ROOT) : "";
      boolean hwIp = ip.contains("holyworld") || ip.contains("hollyworld") || ip.contains("hw.");

      if (mc.level != null) {
         Scoreboard sb = mc.level.getScoreboard();
         Objective sidebar = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
         if (sidebar != null) {
            String title = stripFmt(sidebar.getDisplayName().getString());
            String lowTitle = title.toLowerCase(Locale.ROOT);
            if (lowTitle.contains("holy") || lowTitle.contains("лайт") || lowTitle.contains("анарх") || lowTitle.contains("холик")) {
               return title.length() > 18 ? title.substring(0, 18) : title;
            }
            for (PlayerScoreEntry entry : sb.listPlayerScores(sidebar)) {
               String line = stripFmt(entry.owner()).toLowerCase(Locale.ROOT);
               if (line.contains("лайт #") || line.contains("соло #") || line.contains("дуо #") || line.contains("трио #")) {
                  return stripFmt(entry.owner());
               }
            }
         }
      }
      return hwIp ? "HolyWorld" : null;
   }

   private static String stripFmt(String s) {
      return s == null ? "" : s.replaceAll("§[0-9a-fA-Fk-oK-OrR]", "").trim();
   }

   private int resolvePing() {
      if (mc.player != null && mc.getConnection() != null) {
         PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
         if (info != null) {
            return Math.max(0, info.getLatency());
         }
      }
      return 0;
   }

   private String formatSessionTime() {
      long sec = Math.max(0L, (System.currentTimeMillis() - sessionStartMs) / 1000L);
      long h = sec / 3600L;
      long m = (sec / 60L) % 60L;
      long s = sec % 60L;
      if (h > 0L) {
         return String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s);
      }
      return String.format(Locale.ROOT, "%02d:%02d", m, s);
   }

   @Override
   public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
      this.syncSession();
      long now = System.nanoTime();
      float rawDt = this.lastNanos == 0L ? 0.016F : Math.clamp((now - this.lastNanos) * 1.0E-9F, 0.001F, 0.05F);
      this.lastNanos = now;
      ClickGuiEditor editor = ClickGuiEditor.getInstance();
      float dt = Math.clamp(rawDt * (editor != null ? editor.getAnimSpeed() : 1.0F), 0.001F, 0.08F);
      this.openAnim = UiAnim.approach(this.openAnim, 1.0F, dt, 16.0F);

      int ping = this.resolvePing();
      this.samplePing(ping);
      String hwBadge = this.detectHolyWorldBadge();
      boolean isHolyWorld = hwBadge != null;
      if (isHolyWorld) {
         HolyWorldApiManager.getInstance().ensurePolling(true);
      }

      float sw = Math.max(1.0F, window.getGuiScaledWidth());
      float sh = Math.max(1.0F, window.getGuiScaledHeight());
      this.totalScale = Math.min(1.0F, Math.min((sw - 20.0F) / TOTAL_W, (sh - 20.0F) / TOTAL_H));
      this.pivotX = sw * 0.5F;
      this.pivotY = sh * 0.5F;

      double[] local = this.toCanvas(mouseX, mouseY);
      double mx = local[0];
      double my = local[1];
      this.hits.clear();
      this.hoveredStack = ItemStack.EMPTY;

      UiPalette p = UiPalette.current();
      float ease = UiAnim.outCubic(this.openAnim);

      ((GuiRenderFlusher)mc.gameRenderer).never$flushExtractedGui();

      Matrix3x2fStack stack = context.pose();
      MathUtil.setAlpha(ease, () -> {
         rectangle.render(ShapeProperties.create(stack, 0.0F, 0.0F, sw, sh).color(0x9E05050A).build());
         if (editor != null) {
            this.decor.renderParticles(stack, sw, sh, dt, p, editor.getEffectiveParticles());
         }
      });

      float popScale = this.totalScale * (0.95F + 0.05F * ease);
      stack.pushMatrix();
      stack.translate(this.pivotX, this.pivotY);
      stack.scale(popScale, popScale);
      stack.translate(-this.pivotX, -this.pivotY);

      final float startX = (sw - TOTAL_W) * 0.5F;
      final float startY = (sh - TOTAL_H) * 0.5F;
      final float rightX = startX + LEFT_W + COL_GAP;
      final float topCardH = 122.0F;
      final float invCardY = startY + topCardH + 8.0F;
      final float invCardH = TOTAL_H - topCardH - 8.0F;

      MathUtil.setAlpha(ease, () -> {
         Object m = context.pose();
         // --- LEFT COLUMN: Action Menu ---
         this.drawCardShell(m, p, startX, startY, LEFT_W, TOTAL_H);
         this.renderLeftColumn(m, p, startX, startY, LEFT_W, TOTAL_H, mx, my);

         // --- RIGHT TOP CARD: Server / HolyWorld Live Info + Ping Sparkline ---
         this.drawCardShell(m, p, rightX, startY, RIGHT_W, topCardH);
         this.renderServerCard(m, p, rightX, startY, RIGHT_W, topCardH, ping, hwBadge, isHolyWorld, mx, my);

         // --- RIGHT BOTTOM CARD: Live 27-Slot Inventory Preview ---
         this.drawCardShell(m, p, rightX, invCardY, RIGHT_W, invCardH);
         this.renderInventoryGridBg(m, p, rightX, invCardY, RIGHT_W, invCardH, mx, my);
      });

      // Render actual Minecraft ItemStacks ON TOP of slot backgrounds
      if (mc.player != null && ease > 0.35F) {
         this.renderInventoryItems(context, rightX, invCardY, RIGHT_W, invCardH);
         ((GuiRenderFlusher)mc.gameRenderer).never$flushExtractedGui();
      }

      // Custom theme-synced tooltip for hovered inventory item
      if (!this.hoveredStack.isEmpty()) {
         this.renderItemTooltip(stack, p, this.hoveredStack, (float)mx, (float)my, startX + TOTAL_W);
      }

      stack.popMatrix();
      super.render(context, mouseX, mouseY, delta);
   }

   private void drawCardShell(Object m, UiPalette p, float x, float y, float w, float h) {
      rectangle.render(
         ShapeProperties.create(m, x, y, w, h)
            .round(11.0F)
            .thickness(0.8F)
            .outlineColor(p.windowOutline)
            .color(p.windowBgTop)
            .build()
      );
      rectangle.render(
         ShapeProperties.create(m, x + 12.0F, y + 0.75F, w - 24.0F, 0.75F)
            .round(0.35F)
            .color(UiPalette.withAlpha(UiPalette.lerp(0xFFFFFFFF, p.accent, 0.35F), 0.14F))
            .build()
      );
   }

   private void renderLeftColumn(Object m, UiPalette p, float x, float y, float w, float h, double mx, double my) {
      float pad = 11.0F;
      float headerH = 34.0F;
      // Logo + Title + Version pill
      float tileS = 20.0F;
      float tileY = y + (headerH - tileS) * 0.5F + 2.0F;
      UiPalette.drawNeverLogoTile(m, x + pad, tileY, tileS, p.accent);
      FontRenderer bf = Fonts.getSize(12, Fonts.Type.SF_BOLD);
      bf.drawLeftInRow(m, "Never ", x + pad + tileS + 7.0F, y + 2.0F, headerH, p.textPrimary);
      float nw = bf.getStringWidth("Never ");
      bf.drawLeftInRow(m, "Visuals", x + pad + tileS + 7.0F + nw, y + 2.0F, headerH, p.accent);

      FontRenderer vf = Fonts.getSize(8, Fonts.Type.SF_BOLD);
      float vw = vf.getStringWidth("1.1.37") + 9.0F;
      float vx = x + w - pad - vw;
      float vy = y + (headerH - 13.0F) * 0.5F + 2.0F;
      rectangle.render(ShapeProperties.create(m, vx, vy, vw, 13.0F).round(4.0F).color(UiPalette.withAlpha(p.accent, 0.16F)).build());
      vf.drawCenteredInRow(m, "1.1.37", vx, vy, vw, 13.0F, p.accent);

      rectangle.render(ShapeProperties.create(m, x + pad, y + headerH + 4.0F, w - pad * 2.0F, 0.7F).color(p.divider).build());

      float bw = w - pad * 2.0F;
      float bh = 21.5F;
      float gap = 4.5F;
      float cy = y + headerH + 11.0F;

      this.drawButton(m, p, x + pad, cy, bw, 24.0F, "Вернуться в игру", null, ACT_RESUME, mx, my, true, false);
      cy += 24.0F + gap + 1.0F;
      this.drawButton(m, p, x + pad, cy, bw, bh, "ClickGUI", UiIcons.OUTLINE_LAYERS, ACT_CLICKGUI, mx, my, false, false);
      cy += bh + gap;
      this.drawButton(m, p, x + pad, cy, bw, bh, "Настройки", UiIcons.FIGMA_GEAR, ACT_OPTIONS, mx, my, false, false);
      cy += bh + gap;
      this.drawButton(m, p, x + pad, cy, bw, bh, "Достижения", UiIcons.MENU_STAR, ACT_ADVANCEMENTS, mx, my, false, false);
      cy += bh + gap;
      this.drawButton(m, p, x + pad, cy, bw, bh, "Статистика", UiIcons.OUTLINE_DASHBOARD, ACT_STATS, mx, my, false, false);
      cy += bh + gap;
      boolean canLan = mc.hasSingleplayerServer() && mc.getSingleplayerServer() != null && !mc.getSingleplayerServer().isPublished();
      this.drawButton(m, p, x + pad, cy, bw, bh, canLan ? "Открыть для сети" : "Серверы", UiIcons.OUTLINE_SERVER, ACT_LAN_OR_SERVERS, mx, my, false, false);
      cy += bh + 7.0F;

      rectangle.render(ShapeProperties.create(m, x + pad, cy, bw, 0.7F).color(p.divider).build());
      cy += 7.0F;

      String quitLabel = mc.isLocalServer() ? "Сохранить и выйти" : "Отключиться";
      this.drawButton(m, p, x + pad, cy, bw, bh, quitLabel, UiIcons.OUTLINE_CLOSE, ACT_DISCONNECT, mx, my, false, true);
   }

   private void renderServerCard(Object m, UiPalette p, float x, float y, float w, float h, int ping, String hwBadge, boolean isHolyWorld, double mx, double my) {
      float pad = 10.0F;
      FontRenderer titleF = Fonts.getSize(11, Fonts.Type.SF_BOLD);
      FontRenderer subF = Fonts.getSize(9, Fonts.Type.INTER_DEFAULT);
      FontRenderer boldS = Fonts.getSize(9, Fonts.Type.SF_BOLD);

      ServerData srv = mc.getCurrentServer();
      String serverTitle = isHolyWorld ? hwBadge : (srv != null ? srv.name : (mc.isLocalServer() ? "Одиночный мир" : "Сервер"));
      if (serverTitle == null || serverTitle.isBlank()) {
         serverTitle = srv != null ? srv.ip : "Minecraft";
      }

      // Header row
      UiPalette.drawIcon(m, isHolyWorld ? UiIcons.SERVER_HOLYWORLD : UiIcons.OUTLINE_SERVER, x + pad, y + 9.0F, 12.0F, 12.0F, isHolyWorld ? 0xFFFFFFFF : p.accent);
      titleF.drawStringWithScroll(m, serverTitle, x + pad + 17.0F, y + 8.5F, w - pad * 2.0F - 70.0F, p.textPrimary);

      String sess = this.formatSessionTime();
      float sw = boldS.getStringWidth(sess) + 10.0F;
      float sx = x + w - pad - sw;
      rectangle.render(ShapeProperties.create(m, sx, y + 8.0F, sw, 14.0F).round(4.5F).color(p.ctrlBg).build());
      boldS.drawCenteredInRow(m, sess, sx, y + 8.0F, sw, 14.0F, p.textSecondary);

      // Stats chips: Ping | Online | FPS
      int online = mc.getConnection() != null ? mc.getConnection().getOnlinePlayers().size() : 1;
      float chipY = y + 26.0F;
      float chipH = 14.0F;
      float chipGap = 4.0F;
      float cw = (w - pad * 2.0F - chipGap * 2.0F) / 3.0F;
      int pingCol = ping <= 0 ? p.textSecondary : (ping < 80 ? 0xFF4ADE80 : (ping < 160 ? 0xFFFACC15 : 0xFFFF6B73));
      this.drawMiniStat(m, p, x + pad, chipY, cw, chipH, "ПИНГ", ping > 0 ? ping + "ms" : "—", pingCol);
      this.drawMiniStat(m, p, x + pad + cw + chipGap, chipY, cw, chipH, "ОНЛАЙН", String.valueOf(online), p.textPrimary);
      this.drawMiniStat(m, p, x + pad + (cw + chipGap) * 2.0F, chipY, cw, chipH, "FPS", String.valueOf(Math.max(0, mc.getFps())), p.accent);

      // Ping sparkline graph
      float gx = x + pad;
      float gy = y + 44.0F;
      float gw = w - pad * 2.0F;
      float gh = 25.0F;
      rectangle.render(ShapeProperties.create(m, gx, gy, gw, gh).round(5.0F).thickness(0.6F).outlineColor(p.cardBorder).color(p.cardBg).build());
      if (pingCount >= 2) {
         int maxP = 40;
         for (int i = 0; i < pingCount; i++) {
            int idx = (pingHead - pingCount + i + PING_CAP) % PING_CAP;
            maxP = Math.max(maxP, pingHistory[idx]);
         }
         float barW = Math.max(2.0F, (gw - 8.0F) / PING_CAP - 1.2F);
         float step = (gw - 8.0F) / PING_CAP;
         for (int i = 0; i < pingCount; i++) {
            int idx = (pingHead - pingCount + i + PING_CAP) % PING_CAP;
            float frac = Mth.clamp((float)pingHistory[idx] / maxP, 0.08F, 1.0F);
            float bh = (gh - 6.0F) * frac;
            float bx = gx + 4.0F + (PING_CAP - pingCount + i) * step;
            float by = gy + gh - 3.0F - bh;
            rectangle.render(ShapeProperties.create(m, bx, by, barW, bh).round(1.0F).color(UiPalette.withAlpha(p.accent, 0.35F + 0.60F * frac)).build());
         }
      } else {
         subF.drawCenteredInRow(m, "Сбор статистики пинга...", gx, gy, gw, gh, p.textMuted);
      }

      // Bottom section: HolyWorld ("холик") live block OR World coords strip
      float by = y + 73.0F;
      rectangle.render(ShapeProperties.create(m, x + pad, by, w - pad * 2.0F, 0.65F).color(p.divider).build());
      by += 4.0F;

      if (isHolyWorld) {
         HolyWorldApiManager api = HolyWorldApiManager.getInstance();
         Snapshot snap = api.getSnapshot();
         AutoMineState mine = api.getAutoMineState();
         boldS.drawLeftInRow(m, "HolyWorld Лайт", x + pad, by, 12.0F, p.accent);
         // Refresh pill
         BtnHit refHit = new BtnHit(x + w - pad - 18.0F, by, 18.0F, 12.0F, ACT_REFRESH_HW);
         boolean rhov = refHit.contains(mx, my);
         rectangle.render(ShapeProperties.create(m, refHit.x, refHit.y, refHit.w, refHit.h).round(3.5F).color(rhov ? UiPalette.withAlpha(p.accent, 0.25F) : p.ctrlBg).build());
         boldS.drawCenteredInRow(m, "↻", refHit.x, refHit.y, refHit.w, refHit.h, rhov ? p.accent : p.textSecondary);
         this.hits.add(refHit);

         float ry = by + 13.5F;
         if (mine != null) {
            rectangle.render(ShapeProperties.create(m, x + pad, ry + 3.5F, 4.0F, 4.0F).round(2.0F).color(p.accent).build());
            subF.drawLeftInRow(m, mine.dimension() + " · " + mine.rarity(), x + pad + 8.0F, ry, 11.5F, p.textPrimary);
            String cd = HolyWorldApiManager.formatCountdown(mine.nextResetMs());
            boldS.drawLeftInRow(m, cd, x + w - pad - boldS.getStringWidth(cd), ry, 11.5F, p.accent);
            ry += 12.5F;
         }
         int shown = 0;
         int maxEv = mine != null ? 1 : 2;
         for (LiteEvent ev : snap.events()) {
            if (shown >= maxEv) {
               break;
            }
            int dc = ev.isMine() ? 0xFFFF5E6C : ev.rarity().color;
            rectangle.render(ShapeProperties.create(m, x + pad, ry + 3.5F, 4.0F, 4.0F).round(2.0F).color(dc).build());
            subF.drawStringWithScroll(m, ev.displayName(), x + pad + 8.0F, ry + 1.5F, w - pad * 2.0F - 58.0F, p.textPrimary);
            String tag = ev.shortServer();
            boldS.drawLeftInRow(m, tag, x + w - pad - boldS.getStringWidth(tag), ry, 11.5F, p.textSecondary);
            ry += 12.5F;
            shown++;
         }
         if (shown == 0 && mine == null) {
            subF.drawLeftInRow(m, snap.loading() ? "Загрузка ивентов API..." : "Нет активных ивентов", x + pad, ry, 12.0F, p.textMuted);
         }
      } else {
         String dim = "Мир";
         String coords = "—";
         if (mc.level != null && mc.player != null) {
            var dk = mc.level.dimension();
            dim = dk == Level.NETHER ? "Незер" : (dk == Level.END ? "Энд" : "Верхний мир");
            var pos = mc.player.blockPosition();
            coords = pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
         }
         boldS.drawLeftInRow(m, dim, x + pad, by + 2.0F, 13.0F, p.textPrimary);
         subF.drawLeftInRow(m, "Позиция", x + pad, by + 16.0F, 12.0F, p.textMuted);
         boldS.drawLeftInRow(m, coords, x + w - pad - boldS.getStringWidth(coords), by + 16.0F, 12.0F, p.accent);
         String verText = "Minecraft 1.21.11 · Fabric";
         subF.drawLeftInRow(m, verText, x + pad, by + 29.0F, 12.0F, p.textSecondary);
      }
   }

   private void drawMiniStat(Object m, UiPalette p, float x, float y, float w, float h, String lbl, String val, int valCol) {
      rectangle.render(ShapeProperties.create(m, x, y, w, h).round(4.0F).color(p.cardBg).build());
      FontRenderer lf = Fonts.getSize(7, Fonts.Type.INTER_DEFAULT);
      FontRenderer vf = Fonts.getSize(9, Fonts.Type.SF_BOLD);
      lf.drawLeftInRow(m, lbl, x + 5.0F, y, h, p.textMuted);
      vf.drawLeftInRow(m, val, x + w - 5.0F - vf.getStringWidth(val), y, h, valCol);
   }

   private void renderInventoryGridBg(Object m, UiPalette p, float x, float y, float w, float h, double mx, double my) {
      float pad = 10.0F;
      FontRenderer titleF = Fonts.getSize(10, Fonts.Type.SF_BOLD);
      FontRenderer cntF = Fonts.getSize(9, Fonts.Type.SF_BOLD);
      int used = 0;
      if (mc.player != null) {
         for (int i = 9; i < 36; i++) {
            if (!mc.player.getInventory().getItem(i).isEmpty()) {
               used++;
            }
         }
      }
      UiPalette.drawIcon(m, UiIcons.HUD_INVENTORY, x + pad, y + 7.5F, 10.0F, 10.0F, p.accent);
      titleF.drawLeftInRow(m, "Инвентарь", x + pad + 14.0F, y + 6.0F, 13.0F, p.textPrimary);
      String count = used + "/27";
      cntF.drawLeftInRow(m, count, x + w - pad - cntF.getStringWidth(count), y + 6.0F, 13.0F, p.textSecondary);

      float slot = 20.5F;
      float gap = 2.6F;
      float gridW = 9 * slot + 8 * gap;
      float gx = x + (w - gridW) * 0.5F;
      float gy = y + 22.0F;

      for (int row = 0; row < 3; row++) {
         for (int col = 0; col < 9; col++) {
            int idx = 9 + row * 9 + col;
            float sx = gx + col * (slot + gap);
            float sy = gy + row * (slot + gap);
            ItemStack st = mc.player != null ? mc.player.getInventory().getItem(idx) : ItemStack.EMPTY;
            boolean hov = mx >= sx && mx <= sx + slot && my >= sy && my <= sy + slot;
            if (hov && !st.isEmpty()) {
               this.hoveredStack = st;
               this.hoveredSlotX = sx;
               this.hoveredSlotY = sy;
            }
            int fill = hov ? UiPalette.withAlpha(p.accent, 0.22F) : (!st.isEmpty() ? p.cardActiveBg : p.cardBg);
            int out = hov ? p.accent : (!st.isEmpty() ? UiPalette.lerp(p.cardBorder, p.accent, 0.18F) : p.cardBorder);
            rectangle.render(
               ShapeProperties.create(m, sx, sy, slot, slot)
                  .round(4.0F)
                  .thickness(0.65F)
                  .outlineColor(out)
                  .color(fill)
                  .build()
            );
         }
      }
   }

   private void renderInventoryItems(GuiGraphics context, float x, float y, float w, float h) {
      float slot = 20.5F;
      float gap = 2.6F;
      float gridW = 9 * slot + 8 * gap;
      float gx = x + (w - gridW) * 0.5F;
      float gy = y + 22.0F;
      for (int row = 0; row < 3; row++) {
         for (int col = 0; col < 9; col++) {
            int idx = 9 + row * 9 + col;
            ItemStack st = mc.player.getInventory().getItem(idx);
            if (!st.isEmpty()) {
               float sx = gx + col * (slot + gap) + 2.25F;
               float sy = gy + row * (slot + gap) + 2.25F;
               context.pose().pushMatrix();
               context.pose().translate(sx, sy);
               context.pose().scale(1.0F, 1.0F);
               context.renderItem(st, 0, 0);
               context.renderItemDecorations(mc.font, st, 0, 0);
               context.pose().popMatrix();
            }
         }
      }
   }

   private void renderItemTooltip(Matrix3x2fStack m, UiPalette p, ItemStack st, float mx, float my, float maxRight) {
      String name = st.getHoverName().getString();
      String extra = st.isDamageableItem() && st.getMaxDamage() > 0
         ? "Прочность: " + (st.getMaxDamage() - st.getDamageValue()) + "/" + st.getMaxDamage()
         : (st.getCount() > 1 ? "Количество: " + st.getCount() : "");
      FontRenderer nf = Fonts.getSize(10, Fonts.Type.SF_BOLD);
      FontRenderer ef = Fonts.getSize(8, Fonts.Type.INTER_DEFAULT);
      float tw = Math.max(nf.getStringWidth(name), extra.isEmpty() ? 0.0F : ef.getStringWidth(extra)) + 14.0F;
      float th = extra.isEmpty() ? 18.0F : 28.0F;
      float tx = Math.min(mx + 8.0F, maxRight - tw + 12.0F);
      float ty = my - th - 6.0F;
      rectangle.render(
         ShapeProperties.create(m, tx, ty, tw, th)
            .round(5.5F)
            .thickness(0.7F)
            .outlineColor(UiPalette.withAlpha(p.accent, 0.55F))
            .color(0xF60E0D15)
            .build()
      );
      nf.drawLeftInRow(m, name, tx + 7.0F, ty + 2.0F, 13.0F, p.textPrimary);
      if (!extra.isEmpty()) {
         ef.drawLeftInRow(m, extra, tx + 7.0F, ty + 14.0F, 11.0F, p.textSecondary);
      }
   }

   private void drawButton(
      Object m, UiPalette p, float x, float y, float w, float h,
      String label, Identifier icon, int action, double mx, double my,
      boolean primary, boolean danger
   ) {
      BtnHit hit = new BtnHit(x, y, w, h, action);
      boolean hov = hit.contains(mx, my);
      int fill;
      int border;
      int textCol;
      int iconCol;
      if (danger) {
         fill = hov ? 0xFF2D151B : 0xFF1A1015;
         border = hov ? 0xFFEF4444 : 0xFF3E1E26;
         textCol = hov ? 0xFFFFFFFF : 0xFFFF6B73;
         iconCol = textCol;
      } else if (primary) {
         fill = hov ? UiPalette.lerp(p.accent, 0xFFFFFFFF, 0.14F) : p.accent;
         border = fill;
         textCol = UiPalette.contrastText(p.accent);
         iconCol = textCol;
      } else {
         fill = hov ? p.cardActiveBg : p.cardBg;
         border = hov ? UiPalette.withAlpha(p.accent, 0.65F) : p.cardBorder;
         textCol = hov ? 0xFFFFFFFF : p.textPrimary;
         iconCol = hov ? p.accent : p.textSecondary;
      }

      rectangle.render(
         ShapeProperties.create(m, x, y, w, h)
            .round(6.5F)
            .thickness(0.7F)
            .outlineColor(border)
            .color(fill)
            .build()
      );
      FontRenderer f = Fonts.getSize(10, Fonts.Type.SF_BOLD);
      if (icon != null) {
         float icS = 9.5F;
         UiPalette.drawIcon(m, icon, x + 9.0F, y + (h - icS) * 0.5F, icS, icS, iconCol);
         f.drawLeftInRow(m, label, x + 24.0F, y, h, textCol);
      } else {
         f.drawCenteredInRow(m, label, x, y, w, h, textCol);
      }
      this.hits.add(hit);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
      if (click.button() != 0) {
         return super.mouseClicked(click, doubleClick);
      }
      double[] local = this.toCanvas(click.x(), click.y());
      double mx = local[0];
      double my = local[1];
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         BtnHit h = this.hits.get(i);
         if (!h.contains(mx, my)) {
            continue;
         }
         SoundManager.playSound(SoundManager.CLICK);
         switch (h.action) {
            case ACT_RESUME -> mc.setScreen(null);
            case ACT_CLICKGUI -> mc.setScreen(MenuScreen.INSTANCE);
            case ACT_OPTIONS -> mc.setScreen(new OptionsScreen(this, mc.options));
            case ACT_ADVANCEMENTS -> {
               if (mc.player != null) {
                  mc.setScreen(new AdvancementsScreen(mc.player.connection.getAdvancements(), this));
               }
            }
            case ACT_STATS -> {
               if (mc.player != null) {
                  mc.setScreen(new StatsScreen(this, mc.player.getStats()));
               }
            }
            case ACT_LAN_OR_SERVERS -> {
               boolean canLan = mc.hasSingleplayerServer() && mc.getSingleplayerServer() != null && !mc.getSingleplayerServer().isPublished();
               mc.setScreen(canLan ? new ShareToLanScreen(this) : new JoinMultiplayerScreen(this));
            }
            case ACT_REFRESH_HW -> HolyWorldApiManager.getInstance().refreshNow();
            case ACT_DISCONNECT -> mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
         }
         return true;
      }
      return super.mouseClicked(click, doubleClick);
   }

   @Override
   public boolean keyPressed(KeyEvent keyInput) {
      if (keyInput.input() == GLFW.GLFW_KEY_ESCAPE) {
         mc.setScreen(null);
         return true;
      }
      return super.keyPressed(keyInput);
   }
}
