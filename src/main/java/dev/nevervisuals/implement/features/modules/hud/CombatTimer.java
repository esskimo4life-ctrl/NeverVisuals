package dev.nevervisuals.implement.features.modules.hud;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Generated;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.chat.ReceiveChatMessageEvent;
import dev.nevervisuals.api.event.events.entity.EntityDamageEvent;
import dev.nevervisuals.api.event.events.player.EventAttack;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.sound.SoundManager;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.mixins.accessor.HudAccessor;

public class CombatTimer extends Module {
   private static final Pattern TIME_MM_SS = Pattern.compile("(\\d{1,2})\\s*:\\s*(\\d{1,2})");
   private static final Pattern TIME_WITH_UNIT = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*(?:сек(?:унд[ыа]?)?|sec(?:onds?)?|[сcs])(?![a-zа-яё])");
   private static final Pattern TIME_NUMBER = Pattern.compile("(\\d+(?:[.,]\\d+)?)");

   private static final String[] STRONG_CT_KEYWORDS = new String[]{
      "режим pvp", "pvp-режим", "режим боя", "не выход", "выход запрещ", "в бою", "combat", "кд боя", "антирелог"
   };
   private static final String[] END_PHRASES = new String[]{
      "вы вышли из режима боя", "режим pvp окончен", "режим pvp закончился",
      "вы больше не в бою", "вы покинули режим боя", "можно выходить",
      "combat ended", "out of combat", "режим боя окончен"
   };
   private static final String[] START_PHRASES = new String[]{
      "вы вступили в режим боя", "режим pvp активирован", "вы в режиме pvp",
      "не выходите из игры", "начался режим боя", "вход в режим боя"
   };

   public final ValueSetting draggableScale = new ValueSetting("setting.combattimer.draggablescale.name", "setting.combattimer.draggablescale.desc")
      .setValue(0.95F)
      .range(0.5F, 1.8F);
   public final BooleanSetting fallbackOnHit = new BooleanSetting("setting.combattimer.fallback.name", "setting.combattimer.fallback.desc")
      .setValue(false);
   public final ValueSetting defaultDuration = new ValueSetting("setting.combattimer.duration.name", "setting.combattimer.duration.desc")
      .setValue(30.0F)
      .range(5.0F, 60.0F);
   public final BooleanSetting soundOnEnd = new BooleanSetting("setting.combattimer.sound.name", "setting.combattimer.sound.desc")
      .setValue(true);

   private boolean timerActive;
   private long endTimeMs;
   private float maxDurationSec = 30.0F;
   private float lastBossProgress = -1.0F;
   private boolean syncedFromServer;
   private boolean syncedFromBossBar;
   private long lastServerSyncMs;

   public static CombatTimer getInstance() {
      return Instance.get(CombatTimer.class);
   }

   public CombatTimer() {
      super("module.combattimer.name", ModuleCategory.HUD);
      this.setup(this.draggableScale, this.fallbackOnHit, this.defaultDuration, this.soundOnEnd);
   }

   public boolean isTimerActive() {
      return this.timerActive && System.currentTimeMillis() < this.endTimeMs;
   }

   public float getRemainingSeconds() {
      if (!this.timerActive) {
         return 0.0F;
      }
      long leftMs = this.endTimeMs - System.currentTimeMillis();
      return leftMs <= 0L ? 0.0F : leftMs / 1000.0F;
   }

   public float getProgress() {
      if (!this.timerActive || this.maxDurationSec <= 0.1F) {
         return 0.0F;
      }
      return Mth.clamp(this.getRemainingSeconds() / this.maxDurationSec, 0.0F, 1.0F);
   }

   public float getMaxDurationSeconds() {
      return this.maxDurationSec;
   }

   @EventHandler
   public void onWorldJoin(PlayerJoinWorldEvent event) {
      this.clearSilent();
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.level == null) {
         this.clearSilent();
         return;
      }
      if (mc.player.isDeadOrDying()) {
         this.clearSilent();
         return;
      }

      long now = System.currentTimeMillis();
      boolean matchedBossBar = false;

      if (mc.gui != null && mc.gui.getBossOverlay() != null) {
         for (LerpingBossEvent bar : mc.gui.getBossOverlay().events.values()) {
            Component nameComp = bar.getName();
            if (nameComp == null) {
               continue;
            }
            String text = normalize(nameComp.getString());
            if (!isCombatText(text)) {
               continue;
            }
            float seconds = parseSeconds(text);
            float progress = bar.getProgress();
            if (seconds >= 0.0F) {
               if (progress >= 0.15F && progress <= 0.99F) {
                  float inferred = Mth.clamp(seconds / progress, 5.0F, 120.0F);
                  this.maxDurationSec = Math.max(seconds, inferred);
               } else {
                  this.maxDurationSec = Math.max(this.maxDurationSec, Math.max(seconds, this.defaultDuration.getValue()));
               }
               this.endTimeMs = now + (long)(seconds * 1000.0F);
               this.timerActive = seconds > 0.05F;
               this.syncedFromServer = true;
               this.syncedFromBossBar = true;
               this.lastServerSyncMs = now;
               this.lastBossProgress = progress;
               matchedBossBar = true;
               break;
            } else if (progress > 0.01F && progress < 1.0F) {
               float total = Math.max(5.0F, this.defaultDuration.getValue());
               this.maxDurationSec = total;
               this.endTimeMs = now + (long)(progress * total * 1000.0F);
               this.timerActive = true;
               this.syncedFromServer = true;
               this.syncedFromBossBar = true;
               this.lastServerSyncMs = now;
               this.lastBossProgress = progress;
               matchedBossBar = true;
               break;
            }
         }
      }

      if (!matchedBossBar && mc.gui instanceof HudAccessor accessor && accessor.getOverlayMessageTime() > 0) {
         Component msg = accessor.getOverlayMessageString();
         if (msg != null) {
            String text = normalize(msg.getString());
            if (isCombatText(text)) {
               float seconds = parseSeconds(text);
               if (seconds > 0.05F) {
                  this.maxDurationSec = Math.max(this.maxDurationSec, Math.max(seconds, this.defaultDuration.getValue()));
                  this.endTimeMs = now + (long)(seconds * 1000.0F);
                  this.timerActive = true;
                  this.syncedFromServer = true;
                  this.syncedFromBossBar = false;
                  this.lastServerSyncMs = now;
               }
            }
         }
      }

      // If BossBar vanished abruptly while timer had time remaining (e.g. spawn/hub teleport)
      if (!matchedBossBar && this.timerActive && this.syncedFromBossBar) {
         long sinceSync = now - this.lastServerSyncMs;
         long remainingMs = this.endTimeMs - now;
         if (remainingMs > 2000L && sinceSync > 1800L) {
            this.finishTimer();
            return;
         }
      }

      if (this.timerActive && now >= this.endTimeMs) {
         this.finishTimer();
      }
   }

   @EventHandler
   public void onChat(ReceiveChatMessageEvent event) {
      if (!this.isEnabled() || event.getMessage() == null) {
         return;
      }
      String text = normalize(event.getMessage().getString());
      if (text.isEmpty()) {
         return;
      }

      for (String end : END_PHRASES) {
         if (text.contains(end)) {
            if (this.timerActive) {
               this.finishTimer();
            }
            return;
         }
      }

      for (String start : START_PHRASES) {
         if (text.contains(start)) {
            float sec = parseSeconds(text);
            float dur = sec > 0.5F ? sec : this.defaultDuration.getValue();
            long now = System.currentTimeMillis();
            this.maxDurationSec = Math.max(dur, this.defaultDuration.getValue());
            this.endTimeMs = now + (long)(dur * 1000.0F);
            this.timerActive = true;
            this.syncedFromServer = true;
            this.syncedFromBossBar = false;
            this.lastServerSyncMs = now;
            return;
         }
      }
   }

   @EventHandler
   public void onAttack(EventAttack event) {
      if (!this.isEnabled() || !this.fallbackOnHit.isValue() || event.isPre() || mc.player == null) {
         return;
      }
      if (event.getTarget() instanceof Player target && target != mc.player) {
         this.triggerLocalFallback();
      }
   }

   @EventHandler
   public void onDamage(EntityDamageEvent event) {
      if (!this.isEnabled() || !this.fallbackOnHit.isValue() || mc.player == null || mc.level == null) {
         return;
      }
      if (event.entityId() == mc.player.getId()
         && mc.level.getEntity(event.sourceCauseId()) instanceof Player attacker
         && attacker != mc.player) {
         this.triggerLocalFallback();
      }
   }

   private void triggerLocalFallback() {
      long now = System.currentTimeMillis();
      if (this.syncedFromServer && now - this.lastServerSyncMs < 2000L && this.isTimerActive()) {
         return;
      }
      float dur = this.defaultDuration.getValue();
      this.maxDurationSec = dur;
      this.endTimeMs = now + (long)(dur * 1000.0F);
      this.timerActive = true;
      this.syncedFromServer = false;
      this.syncedFromBossBar = false;
   }

   private void finishTimer() {
      boolean wasActive = this.timerActive;
      this.clearSilent();
      if (wasActive && this.soundOnEnd.isValue()) {
         SoundManager.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6F, 1.25F);
      }
   }

   private void clearSilent() {
      this.timerActive = false;
      this.endTimeMs = 0L;
      this.lastBossProgress = -1.0F;
      this.syncedFromServer = false;
      this.syncedFromBossBar = false;
   }

   private static String normalize(String raw) {
      if (raw == null) {
         return "";
      }
      return raw.replaceAll("(?i)§[0-9a-fk-orx]", "").toLowerCase(Locale.ROOT).replace('ё', 'е').trim();
   }

   private static boolean isCombatText(String text) {
      if (text.isEmpty()) {
         return false;
      }
      for (String kw : STRONG_CT_KEYWORDS) {
         if (text.contains(kw)) {
            return true;
         }
      }
      boolean hasShortPvp = text.matches(".*(?:^|[^a-zа-я])(?:pvp|пвп|кт)(?:$|[^a-zа-я]).*");
      return hasShortPvp && (TIME_MM_SS.matcher(text).find() || TIME_NUMBER.matcher(text).find());
   }

   private static float parseSeconds(String text) {
      Matcher mmss = TIME_MM_SS.matcher(text);
      if (mmss.find()) {
         int m = Integer.parseInt(mmss.group(1));
         int s = Integer.parseInt(mmss.group(2));
         return m * 60 + s;
      }
      Matcher withUnit = TIME_WITH_UNIT.matcher(text);
      if (withUnit.find()) {
         return parseFloatSafe(withUnit.group(1));
      }
      Matcher num = TIME_NUMBER.matcher(text);
      if (num.find()) {
         float val = parseFloatSafe(num.group(1));
         if (val >= 0.0F && val <= 300.0F) {
            return val;
         }
      }
      return -1.0F;
   }

   private static float parseFloatSafe(String raw) {
      try {
         return Float.parseFloat(raw.replace(',', '.'));
      } catch (NumberFormatException ignored) {
         return -1.0F;
      }
   }

   @Generated
   public ValueSetting getDraggableScale() {
      return this.draggableScale;
   }
}
