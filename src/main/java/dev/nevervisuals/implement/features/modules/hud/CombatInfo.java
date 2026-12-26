package dev.nevervisuals.implement.features.modules.hud;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.entity.EntityDamageEvent;
import dev.nevervisuals.api.event.events.entity.EntityDeathEvent;
import dev.nevervisuals.api.event.events.player.EventAttack;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.api.feature.module.setting.implement.MultiSelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.Generated;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public class CombatInfo extends Module {
   public final BooleanSetting showHeader = new BooleanSetting("setting.combatinfo.showheader.name", "setting.combatinfo.showheader.desc")
      .setValue(true);
   public final MultiSelectSetting metrics = new MultiSelectSetting("setting.combatinfo.metrics.name", "setting.combatinfo.metrics.desc")
      .value("K/D", "Streak", "Hits/Crits", "Damage", "Session Time")
      .selected("K/D", "Streak", "Hits/Crits", "Session Time");
   public final BooleanSetting onlyPlayersForKills = new BooleanSetting("setting.combatinfo.onlyplayers.name", "setting.combatinfo.onlyplayers.desc")
      .setValue(false);
   public final ButtonSetting resetStats = new ButtonSetting("setting.combatinfo.reset.name", "setting.combatinfo.reset.desc")
      .setRunnable(this::reset);
   public final ValueSetting draggableScale = new ValueSetting("setting.combatinfo.draggablescale.name", "setting.combatinfo.draggablescale.desc")
      .setValue(0.85F)
      .range(0.5F, 1.8F);

   private final Map<Integer, Long> recentTargets = new ConcurrentHashMap<>();
   private final Map<Integer, Float> trackedHp = new ConcurrentHashMap<>();

   private int kills;
   private int deaths;
   private int streak;
   private int bestStreak;
   private int hits;
   private int crits;
   private double damageDealt;
   private long sessionStartMs = System.currentTimeMillis();
   private boolean wasDead;

   public static CombatInfo getInstance() {
      return Instance.get(CombatInfo.class);
   }

   public CombatInfo() {
      super("module.combatinfo.name", ModuleCategory.HUD);
      this.setup(this.showHeader, this.metrics, this.onlyPlayersForKills, this.resetStats, this.draggableScale);
   }

   @Override
   public void activate() {
      super.activate();
      if (this.sessionStartMs <= 0L) {
         this.sessionStartMs = System.currentTimeMillis();
      }
   }

   public void reset() {
      this.kills = 0;
      this.deaths = 0;
      this.streak = 0;
      this.bestStreak = 0;
      this.hits = 0;
      this.crits = 0;
      this.damageDealt = 0.0;
      this.recentTargets.clear();
      this.trackedHp.clear();
      this.sessionStartMs = System.currentTimeMillis();
      this.wasDead = false;
   }

   @EventHandler
   public void onWorldJoin(PlayerJoinWorldEvent event) {
      this.recentTargets.clear();
      this.trackedHp.clear();
   }

   @EventHandler
   public void onAttack(EventAttack event) {
      if (!this.isEnabled() || event.isPre() || mc.player == null) {
         return;
      }
      Entity target = event.getTarget();
      if (!(target instanceof LivingEntity living) || target == mc.player) {
         return;
      }
      this.hits++;
      if (isCritState()) {
         this.crits++;
      }
      this.recentTargets.put(target.getId(), System.currentTimeMillis());
      this.trackedHp.putIfAbsent(target.getId(), living.getHealth() + living.getAbsorptionAmount());
   }

   @EventHandler
   public void onDamage(EntityDamageEvent event) {
      if (!this.isEnabled() || mc.player == null) {
         return;
      }
      int playerId = mc.player.getId();
      if (event.sourceCauseId() == playerId || event.sourceDirectId() == playerId) {
         this.recentTargets.put(event.entityId(), System.currentTimeMillis());
      }
   }

   @EventHandler
   public void onDeath(EntityDeathEvent event) {
      if (!this.isEnabled() || mc.player == null) {
         return;
      }
      LivingEntity entity = event.entity();
      if (entity == mc.player) {
         this.registerDeath();
         return;
      }
      if (this.onlyPlayersForKills.isValue() && !(entity instanceof Player)) {
         return;
      }
      Long hitTime = this.recentTargets.remove(entity.getId());
      if (hitTime != null && System.currentTimeMillis() - hitTime <= 8000L) {
         this.kills++;
         this.streak++;
         if (this.streak > this.bestStreak) {
            this.bestStreak = this.streak;
         }
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.level == null) {
         return;
      }
      boolean deadNow = !mc.player.isAlive() || mc.player.isDeadOrDying() || mc.player.getHealth() <= 0.0F;
      if (deadNow && !this.wasDead) {
         this.registerDeath();
      }
      this.wasDead = deadNow;

      long now = System.currentTimeMillis();
      this.recentTargets.entrySet().removeIf(e -> {
         if (now - e.getValue() > 8000L) {
            this.trackedHp.remove(e.getKey());
            return true;
         }
         Entity ent = mc.level.getEntity(e.getKey());
         if (ent instanceof LivingEntity living) {
            float cur = living.getHealth() + living.getAbsorptionAmount();
            Float prev = this.trackedHp.put(e.getKey(), cur);
            if (prev != null && prev > cur && (prev - cur) < 100.0F) {
               this.damageDealt += (prev - cur);
            }
            if (!living.isAlive() || living.getHealth() <= 0.0F) {
               if (!this.onlyPlayersForKills.isValue() || living instanceof Player) {
                  this.kills++;
                  this.streak++;
                  if (this.streak > this.bestStreak) {
                     this.bestStreak = this.streak;
                  }
               }
               this.trackedHp.remove(e.getKey());
               return true;
            }
         }
         return false;
      });
   }

   private void registerDeath() {
      this.deaths++;
      this.streak = 0;
   }

   private static boolean isCritState() {
      if (mc.player == null) {
         return false;
      }
      return mc.player.fallDistance > 0.0F
         && !mc.player.onGround()
         && !mc.player.onClimbable()
         && !mc.player.isInWater()
         && !mc.player.hasEffect(MobEffects.BLINDNESS)
         && !mc.player.isPassenger();
   }

   public String getSessionDuration() {
      long sec = Math.max(0L, (System.currentTimeMillis() - this.sessionStartMs) / 1000L);
      long mins = sec / 60L;
      long rem = sec % 60L;
      long hrs = mins / 60L;
      if (hrs > 0L) {
         return String.format("%d:%02d:%02d", hrs, mins % 60L, rem);
      }
      return String.format("%02d:%02d", mins, rem);
   }

   public float getKdRatio() {
      return this.deaths == 0 ? this.kills : (float) this.kills / this.deaths;
   }

   public int getCritPercent() {
      return this.hits == 0 ? 0 : Math.round(this.crits * 100.0F / this.hits);
   }

   @Generated
   public int getKills() {
      return this.kills;
   }

   @Generated
   public int getDeaths() {
      return this.deaths;
   }

   @Generated
   public int getStreak() {
      return this.streak;
   }

   @Generated
   public int getBestStreak() {
      return this.bestStreak;
   }

   @Generated
   public int getHits() {
      return this.hits;
   }

   @Generated
   public int getCrits() {
      return this.crits;
   }

   @Generated
   public double getDamageDealt() {
      return this.damageDealt;
   }
}
