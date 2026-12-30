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
import dev.nevervisuals.implement.menu.styled.UiIcons;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2fStack;

/**
 * 1:1 borderless top-center Dynamic Island capsule with side time & status icon.
 */
public class DynamicIsland extends AbstractDraggable implements NotificationService {
   private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
   private static final int MAX_QUEUE = 8;

   private record NotchNotification(String text, long startMs, long removeMs, long durationMs, int color, boolean isEnable, boolean isDisable, boolean isPreview) {
   }

   private final Deque<NotchNotification> queue = new ArrayDeque<>();
   private float animCapW = 86.0F;
   private long lastNanos = 0L;

   public static DynamicIsland getInstance() {
      return Instance.getDraggable(DynamicIsland.class);
   }

   public DynamicIsland() {
      super("DynamicIsland", 0, 6, 134, 19, true);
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
      int color = overrideColor != 0 ? overrideColor : (isDisable ? 0xFFF43F5E : (isEnable ? 0xFF34D399 : 0));

      synchronized (this.queue) {
         if (preview) {
            this.queue.removeIf(NotchNotification::isPreview);
         } else {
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
         this.enqueue("Dynamic Island", 60_000L, 0, true);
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
      synchronized (this.queue) {
         active = mod.showNotifications.isValue() ? this.queue.peekFirst() : null;
      }
      boolean expanded = active != null;

      FontRenderer font = Fonts.getSize(11, Fonts.Type.SF_BOLD);
      FontRenderer sideFont = Fonts.getSize(10, Fonts.Type.SF_BOLD);
      int accent = HudStyleRenderer.getAccentColor();

      float targetCapW;
      if (expanded) {
         float textW = Math.min(188.0F, font.getStringWidth(active.text));
         targetCapW = Math.max(92.0F, 22.0F + textW + 12.0F);
      } else {
         targetCapW = Math.max(82.0F, 21.0F + font.getStringWidth(UiIcons.BRAND) + 10.0F);
      }

      float speed = 1.0F - (float)Math.exp(-dt * 14.0F);
      this.animCapW += (targetCapW - this.animCapW) * speed;

      boolean showTime = mod.showTime.isValue();
      String timeStr = showTime ? LocalTime.now().format(TIME_FMT) : "";
      float leftSideW = showTime ? sideFont.getStringWidth(timeStr) + 8.0F : 0.0F;
      float rightSideW = 16.0F;
      float capH = 18.5F;
      float totalW = leftSideW + this.animCapW + rightSideW;

      this.setWidth(Math.round(totalW));
      this.setHeight(Math.round(capH));
      if (!this.isDragging()) {
         this.setX(Math.round((mc.getWindow().getGuiScaledWidth() - totalW) * 0.5F));
      }

      Matrix3x2fStack matrix = context.pose();
      float x = this.getX();
      float y = this.getY();
      float capX = x + leftSideW;
      float capW = this.animCapW;
      float cy = y + capH * 0.5F;

      // Left outside time label
      if (showTime) {
         sideFont.drawLeftInRow(matrix, timeStr, x + 1.0F, y, capH, 0xE6FFFFFF);
      }

      // Center borderless dark capsule (NO outline!)
      rectangle.render(
         ShapeProperties.create(matrix, capX, y, capW, capH)
            .round(capH * 0.5F)
            .softness(0.35F)
            .color(0xD8121216)
            .build()
      );

      if (expanded && active != null) {
         int dotCol = active.color != 0 ? active.color : accent;
         float ix = capX + 7.5F;
         if (active.isEnable || active.isDisable) {
            // Soft circular status dot
            rectangle.render(
               ShapeProperties.create(matrix, ix - 0.5F, cy - 4.0F, 8.0F, 8.0F)
                  .round(4.0F)
                  .color(ColorUtil.multAlpha(dotCol, 0.25F))
                  .build()
            );
            rectangle.render(
               ShapeProperties.create(matrix, ix + 1.0F, cy - 2.5F, 5.0F, 5.0F)
                  .round(2.5F)
                  .color(dotCol)
                  .build()
            );
         } else {
            HudStyleRenderer.drawIcon(matrix, active.isPreview ? UiIcons.NEVER_LOGO : UiIcons.HUD_CHECK, ix - 0.5F, cy - 4.25F, 8.5F, 8.5F, dotCol);
         }

         float tx = ix + 11.5F;
         float maxTextW = Math.max(24.0F, capX + capW - 9.0F - tx);
         if (font.getStringWidth(active.text) > maxTextW) {
            font.drawStringWithFadeout(matrix, active.text, tx, y + (capH - 8.5F) * 0.5F, maxTextW, maxTextW * 0.72F, 0xFFF5F5F8);
         } else {
            font.drawLeftInRow(matrix, active.text, tx, y, capH, 0xFFF5F5F8);
         }

         // Subtle borderless draining progress strip near bottom inside capsule
         float frac = active.isPreview ? 1.0F : Mth.clamp((float)(active.removeMs - now) / Math.max(1L, active.durationMs), 0.0F, 1.0F);
         float pbW = Math.max(10.0F, capW - 18.0F);
         float pbX = capX + 9.0F;
         float pbY = y + capH - 2.2F;
         rectangle.render(ShapeProperties.create(matrix, pbX, pbY, pbW, 1.2F).round(0.6F).color(0x20FFFFFF).build());
         rectangle.render(ShapeProperties.create(matrix, pbX, pbY, Math.max(1.5F, pbW * frac), 1.2F).round(0.6F).color(dotCol).build());
      } else {
         float iconSz = 9.5F;
         float textW = font.getStringWidth(UiIcons.BRAND);
         float contentW = iconSz + 4.5F + textW;
         float cx = capX + (capW - contentW) * 0.5F;
         HudStyleRenderer.drawIcon(matrix, UiIcons.NEVER_LOGO, cx, cy - iconSz * 0.5F, iconSz, iconSz, accent);
         font.drawLeftInRow(matrix, UiIcons.BRAND, cx + iconSz + 4.5F, y, capH, 0xFFF5F5F8);
      }

      // Right outside subtle status icon
      HudStyleRenderer.drawIcon(matrix, UiIcons.HUD_PING, capX + capW + 6.0F, cy - 4.5F, 9.0F, 9.0F, 0xD8FFFFFF);
   }
}
