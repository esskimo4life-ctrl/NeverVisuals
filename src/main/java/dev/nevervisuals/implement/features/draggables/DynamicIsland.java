package dev.nevervisuals.implement.features.draggables;

import dev.nevervisuals.api.event.events.container.SetScreenEvent;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.notification.NotificationService;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.api.system.sound.SoundManager;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.base.util.render.ModernHudStyle;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2fStack;

/**
 * iPhone-style Dynamic Island notch anchored at top-center.
 * Smoothly expands to show all NotificationService notifications (replacing standalone Notifications HUD).
 */
public class DynamicIsland extends AbstractDraggable implements NotificationService {
   private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
   private static final int MAX_QUEUE = 8;

   private record NotchNotification(String text, long startMs, long removeMs, long durationMs, int color, boolean isEnable, boolean isDisable, boolean isPreview) {
   }

   private final Deque<NotchNotification> queue = new ArrayDeque<>();
   private float animW = 132.0F;
   private float animH = 18.0F;
   private float animExpand = 0.0F;
   private long lastNanos = 0L;

   public static DynamicIsland getInstance() {
      return Instance.getDraggable(DynamicIsland.class);
   }

   public DynamicIsland() {
      super("DynamicIsland", 0, 4, 132, 18, true);
      NotificationService.Registry.set(this);
   }

   public static void pushStatus(String text, long durationMs, int color) {
      DynamicIsland inst = getInstance();
      if (inst != null) {
         inst.enqueue(text, durationMs, color, false);
      }
   }

   @Override
   public void show(String text, long durationMs) {
      this.show(text, durationMs, null);
   }

   @Override
   public void show(Component text, long durationMs) {
      this.show(text, durationMs, null);
   }

   @Override
   public void show(String text, long durationMs, SoundEvent sound) {
      if (sound != null) {
         SoundManager.playSound(sound);
      }
      this.enqueue(text, durationMs, 0, false);
   }

   @Override
   public void show(Component text, long durationMs, SoundEvent sound) {
      if (sound != null) {
         SoundManager.playSound(sound);
      }
      this.enqueue(text == null ? "" : text.getString(), durationMs, 0, false);
   }

   private void enqueue(String raw, long durationMs, int overrideColor, boolean preview) {
      if (raw == null || raw.isBlank()) {
         return;
      }
      String clean = raw.replaceAll("§[0-9a-fA-Fk-oK-OrR]", "").trim();
      if (clean.isEmpty()) {
         return;
      }
      long now = System.currentTimeMillis();
      long dur = Math.max(800L, durationMs);
      String low = clean.toLowerCase(Locale.ROOT);
      boolean isEnable = low.contains("включ") || low.contains("enabled") || low.endsWith(" on");
      boolean isDisable = low.contains("выключ") || low.contains("disabled") || low.endsWith(" off");
      int color = overrideColor != 0 ? overrideColor : (isDisable ? 0xFFFF5C6C : 0);

      synchronized (this.queue) {
         if (preview) {
            this.queue.removeIf(NotchNotification::isPreview);
         } else {
            // Avoid spamming duplicate latest notification
            NotchNotification head = this.queue.peekFirst();
            if (head != null && head.text.equals(clean)) {
               this.queue.pollFirst();
            }
         }
         while (this.queue.size() >= MAX_QUEUE) {
            this.queue.pollLast();
         }
         this.queue.addFirst(new NotchNotification(clean, now, now + dur, dur, color, isEnable, isDisable, preview));
      }
   }

   @Override
   public void setScreen(SetScreenEvent e) {
      if (e.getScreen() instanceof ChatScreen) {
         this.enqueue("Уведомление · Dynamic Island", 60_000L, 0, true);
      }
   }

   @Override
   public void tick() {
      long now = System.currentTimeMillis();
      boolean inChat = PlayerIntersectionUtil.isChat(mc.screen);
      synchronized (this.queue) {
         this.queue.removeIf(n -> now >= n.removeMs || (n.isPreview && !inChat));
      }
   }

   @Override
   public boolean visible() {
      return mc.player != null || PlayerIntersectionUtil.isChatOrMenu(mc.screen);
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      var mod = dev.nevervisuals.implement.features.modules.hud.DynamicIsland.getInstance();
      if (mod == null) {
         return;
      }

      long nanos = System.nanoTime();
      float dt = this.lastNanos == 0L ? 0.016F : Mth.clamp((nanos - this.lastNanos) * 1.0E-9F, 0.001F, 0.05F);
      this.lastNanos = nanos;
      long now = System.currentTimeMillis();

      NotchNotification active;
      int queuedCount;
      synchronized (this.queue) {
         active = mod.showNotifications.isValue() ? this.queue.peekFirst() : null;
         queuedCount = this.queue.size();
      }
      boolean expanded = active != null;

      FontRenderer titleFont = Fonts.getSize(11, Fonts.Type.SF_BOLD);
      FontRenderer subFont = Fonts.getSize(10, Fonts.Type.INTER_DEFAULT);
      int accent = HudStyleRenderer.getAccentColor();

      String idleText = null;
      float targetW;
      float targetH;
      if (expanded) {
         float badgeExtra = queuedCount > 1 ? subFont.getStringWidth("+" + (queuedCount - 1)) + 12.0F : 0.0F;
         float textW = Math.min(200.0F, titleFont.getStringWidth(active.text));
         targetW = Math.max(152.0F, 30.0F + textW + badgeExtra + 22.0F);
         targetH = 29.0F;
      } else {
         StringBuilder sb = new StringBuilder();
         if (mod.showFps.isValue()) {
            sb.append(Math.max(0, mc.getFps())).append(" FPS");
         }
         if (mod.showPing.isValue()) {
            if (!sb.isEmpty()) sb.append(" · ");
            sb.append(resolvePing()).append(" ms");
         }
         if (mod.showTime.isValue()) {
            if (!sb.isEmpty()) sb.append(" · ");
            sb.append(LocalTime.now().format(TIME_FMT));
         }
         idleText = sb.isEmpty() ? UiIcons.BRAND : sb.toString();
         targetW = Math.max(108.0F, 22.0F + titleFont.getStringWidth(idleText) + 22.0F);
         targetH = 18.0F;
      }

      float speed = 1.0F - (float)Math.exp(-dt * 14.0F);
      this.animW += (targetW - this.animW) * speed;
      this.animH += (targetH - this.animH) * speed;
      this.animExpand += ((expanded ? 1.0F : 0.0F) - this.animExpand) * speed;

      this.setWidth(Math.round(this.animW));
      this.setHeight(Math.round(this.animH));
      if (!this.isDragging()) {
         this.setX(Math.round((mc.getWindow().getGuiScaledWidth() - this.animW) * 0.5F));
      }

      Matrix3x2fStack matrix = context.pose();
      float x = this.getX();
      float y = this.getY();
      float w = this.animW;
      float h = this.animH;
      float round = Mth.lerp(this.animExpand, h * 0.5F, 12.0F);
      int notchCol = active != null && active.color != 0 ? active.color : accent;

      // Pitch-black iPhone Dynamic Island notch shell with subtle theme rim
      rectangle.render(
         ShapeProperties.create(matrix, x, y, w, h)
            .round(round)
            .thickness(0.85F)
            .outlineColor(UiPalette.withAlpha(notchCol, expanded ? 0.42F : 0.24F))
            .softness(0.3F)
            .color(0xFA07070B)
            .build()
      );
      // Top glass micro-sheen
      if (w > 34.0F) {
         rectangle.render(
            ShapeProperties.create(matrix, x + 12.0F, y + 0.7F, w - 24.0F, 0.7F)
               .round(0.35F)
               .color(0x1CFFFFFF)
               .build()
         );
      }

      if (expanded && active != null) {
         float frac = active.isPreview ? 1.0F : Mth.clamp((float)(active.removeMs - now) / Math.max(1L, active.durationMs), 0.0F, 1.0F);
         float cy = y + (h - 2.0F) * 0.5F;
         float ix = x + 9.0F;

         if (active.isEnable || active.isDisable) {
            int track = active.isEnable ? accent : 0xFF282634;
            int knob = active.isEnable ? UiPalette.contrastText(accent) : 0xFF7B778B;
            rectangle.render(ShapeProperties.create(matrix, ix, cy - 3.6F, 13.0F, 7.2F).round(3.6F).color(track).build());
            float kx = ix + (active.isEnable ? 6.6F : 1.0F);
            rectangle.render(ShapeProperties.create(matrix, kx, cy - 2.6F, 5.2F, 5.2F).round(2.6F).color(knob).build());
         } else {
            rectangle.render(
               ShapeProperties.create(matrix, ix - 0.5F, cy - 6.0F, 12.5F, 12.5F)
                  .round(4.0F)
                  .color(ColorUtil.multAlpha(notchCol, 0.22F))
                  .build()
            );
            HudStyleRenderer.drawIcon(matrix, active.isPreview ? UiIcons.ICON_INFO : UiIcons.NEVER_LOGO, ix + 1.8F, cy - 3.7F, 8.0F, 8.0F, notchCol);
         }

         float badgeW = 0.0F;
         if (queuedCount > 1) {
            String qTxt = "+" + (queuedCount - 1);
            badgeW = subFont.getStringWidth(qTxt) + 7.0F;
            float bx = x + w - 21.0F - badgeW;
            float by = cy - 5.2F;
            rectangle.render(
               ShapeProperties.create(matrix, bx, by, badgeW, 10.5F)
                  .round(4.0F)
                  .color(ColorUtil.multAlpha(accent, 0.22F))
                  .build()
            );
            subFont.drawCenteredInRow(matrix, qTxt, bx, by, badgeW, 10.5F, accent);
         }

         float tx = ix + 17.5F;
         float maxTextW = Math.max(24.0F, (x + w - 22.0F - (badgeW > 0.0F ? badgeW + 5.0F : 0.0F)) - tx);
         if (titleFont.getStringWidth(active.text) > maxTextW) {
            titleFont.drawStringWithFadeout(matrix, active.text, tx, y + (h - 2.0F - 8.5F) * 0.5F, maxTextW, maxTextW * 0.72F, 0xFFF5F4FA);
         } else {
            titleFont.drawLeftInRow(matrix, active.text, tx, y, h - 2.0F, 0xFFF5F4FA);
         }

         // Right shrinking circular ring timer
         ModernHudStyle.drawRing(matrix, x + w - 12.0F, cy, 4.0F, frac, notchCol);

         // Subtle bottom draining progress bar inside notch
         float pbW = Math.max(12.0F, w - 24.0F);
         float pbX = x + 12.0F;
         float pbY = y + h - 2.8F;
         rectangle.render(ShapeProperties.create(matrix, pbX, pbY, pbW, 1.4F).round(0.7F).color(0x22FFFFFF).build());
         rectangle.render(ShapeProperties.create(matrix, pbX, pbY, Math.max(2.0F, pbW * frac), 1.4F).round(0.7F).color(notchCol).build());
      } else {
         float cy = y + h * 0.5F;
         // Left accent logo inside notch
         HudStyleRenderer.drawIcon(matrix, UiIcons.NEVER_LOGO, x + 7.5F, cy - 4.5F, 9.0F, 9.0F, accent);

         // Centered compact status text
         titleFont.drawCenteredInRow(matrix, idleText, x + 18.0F, y, Math.max(16.0F, w - 36.0F), h, 0xFFEDEBF4);

         // Right iPhone camera lens dot with subtle blue-violet reflection
         float camR = 3.2F;
         float camX = x + w - 10.5F;
         rectangle.render(
            ShapeProperties.create(matrix, camX - camR, cy - camR, camR * 2.0F, camR * 2.0F)
               .round(camR)
               .thickness(0.55F)
               .outlineColor(0xFF1F2233)
               .color(0xFF0E101A)
               .build()
         );
         rectangle.render(
            ShapeProperties.create(matrix, camX - 1.1F, cy - 1.3F, 1.7F, 1.7F)
               .round(0.85F)
               .color(0x705882FF)
               .build()
         );
      }
   }

   private int resolvePing() {
      if (mc.getConnection() != null && mc.player != null) {
         PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
         return info != null ? Math.max(0, info.getLatency()) : 0;
      }
      return 0;
   }
}
