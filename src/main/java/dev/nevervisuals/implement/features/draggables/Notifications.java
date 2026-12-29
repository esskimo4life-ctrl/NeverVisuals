package dev.nevervisuals.implement.features.draggables;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvent;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.event.events.container.SetScreenEvent;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.notification.NotificationService;
import dev.nevervisuals.api.system.animation.Animation;
import dev.nevervisuals.api.system.animation.Direction;
import dev.nevervisuals.api.system.animation.implement.DecelerateAnimation;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.api.system.sound.SoundManager;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.base.util.render.ModernHudStyle;
import dev.nevervisuals.implement.menu.styled.UiIcons;

/**
 * Unified 1:1 obsidian Notification pill HUD.
 */
public class Notifications extends AbstractDraggable implements NotificationService {
   private final List<Notification> list = new ArrayList<>();
   private final List<Stack> stacks = new ArrayList<>();

   public static Notifications getInstance() {
      return Instance.getDraggable(Notifications.class);
   }

   public Notifications() {
      super("Notifications", 0, 50, 148, 20, true);
      NotificationService.Registry.set(this);
   }

   @Override
   public void tick() {
      this.list.forEach(notif -> {
         if (System.currentTimeMillis() > notif.removeTime
            || notif.text.getString().contains("Notification Preview") && !PlayerIntersectionUtil.isChat(mc.screen)) {
            notif.anim.setDirection(Direction.BACKWARDS);
         }
      });
      this.list.removeIf(notif -> notif.anim.isFinished(Direction.BACKWARDS));

      while (!this.stacks.isEmpty()) {
         this.addTextIfNotEmpty(TypePickUp.INVENTORY, "Подняты предметы: ");
         this.addTextIfNotEmpty(TypePickUp.SHULKER_INVENTORY, "Сложены предметы в шалкер: ");
         this.addTextIfNotEmpty(TypePickUp.SHULKER, "Поднят шалкер с: ");
      }
   }

   @Override
   public void setScreen(SetScreenEvent e) {
      if (e.getScreen() instanceof ChatScreen) {
         this.addList("Notification Preview", 2147483647L);
      }
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      Matrix3x2fStack matrix = context.pose();
      FontRenderer font = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      this.setX((window.getGuiScaledWidth() - this.getWidth()) / 2);

      boolean editing = PlayerIntersectionUtil.isChatOrMenu(mc.screen);
      float pillH = 20.0F;
      float padL = 8.0F;
      float padR = editing ? 20.0F : 16.0F;
      float offsetY = 0.0F;
      float maxW = 136.0F;
      for (Notification n : this.list) {
         maxW = Math.max(maxW, 18.0F + font.getStringWidth(n.text) + padL + padR);
      }
      this.setWidth(Math.round(maxW));
      this.setHeight(Math.round(pillH));

      long now = System.currentTimeMillis();
      int acc = HudStyleRenderer.getAccentColor();

      for (Notification notif : this.list) {
         float anim = notif.anim.getOutput().floatValue();
         String raw = notif.text.getString();
         float width = 18.0F + font.getStringWidth(notif.text) + padL + padR;
         float startY = this.getY() + offsetY;
         float startX = this.getX() + (this.getWidth() - width) * 0.5F;
         String low = raw.toLowerCase();
         boolean isEnable = low.contains("включ") || low.contains("enabled") || low.endsWith(" on");
         boolean isDisable = low.contains("выключ") || low.contains("disabled") || low.endsWith(" off");
         boolean isPreview = raw.contains("Notification Preview");
         float lifeFrac = notif.totalDurationMs > 60_000_000L
            ? 1.0F
            : Math.max(0.0F, Math.min(1.0F, (float)(notif.removeTime - now) / Math.max(1L, notif.totalDurationMs)));

         MathUtil.setAlpha(anim, () -> {
            HudStyleRenderer.drawPanel(matrix, startX, startY, width, pillH, 7.5F);

            float cy = startY + pillH * 0.5F;
            float ix = startX + padL;
            int barCol = acc;
            if (isEnable || isDisable) {
               int track = isEnable ? acc : 0xFF23262D;
               int knob = isEnable ? 0xFFFFFFFF : 0xFF6B707E;
               barCol = isEnable ? acc : 0xFFFF6868;
               rectangle.render(ShapeProperties.create(matrix, ix, cy - 3.2F, 11.0F, 6.4F).round(3.2F).color(track).build());
               float kx = ix + (isEnable ? 5.6F : 1.0F);
               rectangle.render(ShapeProperties.create(matrix, kx, cy - 2.2F, 4.4F, 4.4F).round(2.2F).color(knob).build());
            } else {
               HudStyleRenderer.drawIcon(matrix, isPreview ? UiIcons.ICON_INFO : UiIcons.HUD_CHECK, ix, cy - 4.5F, 9.0F, 9.0F, acc);
            }

            font.drawLeftInRow(matrix, notif.text, ix + 14.5F, startY, pillH, HudStyleRenderer.getTextColor());

            if (editing && isPreview) {
               HudStyleRenderer.drawDragHandle(matrix, startX + width - 10.5F, cy);
            } else if (notif.totalDurationMs <= 60_000_000L) {
               ModernHudStyle.drawRing(matrix, startX + width - 9.0F, cy, 3.2F, lifeFrac, barCol);
            }
         });
         offsetY += (pillH + 3.5F) * anim;
      }
   }

   private void addTextIfNotEmpty(TypePickUp type, String prefix) {
      MutableComponent text = Component.empty();
      List<Stack> filtered = this.stacks.stream().filter(s -> s.type == type).toList();
      for (int i = 0; i < filtered.size(); i++) {
         Stack s = filtered.get(i);
         if (s.type == type) {
            text.append(s.text);
            this.stacks.remove(s);
            if (text.getString().length() > 150) {
               break;
            }
            if (i + 1 != filtered.size()) {
               text.append(" ,  ");
            }
         }
      }
      if (!text.equals(Component.empty())) {
         this.addList(Component.empty().append(prefix).append(text), 8000L);
      }
   }

   public void addList(String text, long removeTime) {
      this.addList(text, removeTime, null);
   }

   public void addList(Component text, long removeTime) {
      this.addList(text, removeTime, null);
   }

   public void addList(String text, long removeTime, SoundEvent sound) {
      this.addList(Component.empty().append(text), removeTime, sound);
   }

   public void addList(Component text, long removeTime, SoundEvent sound) {
      this.list.add(new Notification(text, new DecelerateAnimation().setMs(300).setValue(1.0), System.currentTimeMillis() + removeTime, removeTime));
      if (this.list.size() > 12) {
         this.list.removeFirst();
      }
      this.list.sort(Comparator.comparingDouble(notif -> -notif.removeTime));
      if (sound != null) {
         SoundManager.playSound(sound);
      }
   }

   @Override
   public void show(String text, long durationMs) {
      this.addList(text, durationMs, null);
   }

   @Override
   public void show(Component text, long durationMs) {
      this.addList(text, durationMs, null);
   }

   @Override
   public void show(String text, long durationMs, SoundEvent sound) {
      this.addList(text, durationMs, sound);
   }

   @Override
   public void show(Component text, long durationMs, SoundEvent sound) {
      this.addList(text, durationMs, sound);
   }

   public record Notification(Component text, Animation anim, long removeTime, long totalDurationMs) {
   }

   public record Stack(TypePickUp type, MutableComponent text) {
   }

   public enum TypePickUp {
      INVENTORY, SHULKER, SHULKER_INVENTORY
   }
}
