package dev.nevervisuals.implement.features.modules.effects;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.entity.EntityDamageEvent;
import dev.nevervisuals.api.event.events.entity.EntityDeathEvent;
import dev.nevervisuals.api.event.events.player.EventAttack;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.MultiSelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.repository.friend.FriendUtils;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.features.modules.effects.killeffects.EffectConfig;
import dev.nevervisuals.implement.features.modules.effects.killeffects.KillEffectBridge;
import dev.nevervisuals.implement.features.modules.effects.killeffects.KillEffectMode;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

public class KillEffect extends Module {
   private static final long ATTACK_TIMEOUT_MS = 5000L;
   private static final long DEDUP_COOLDOWN_MS = 2000L;
   private static final double TELEPORT_DIST_SQ = 64.0;

   private final Map<LivingEntity, Long> recentlyAttacked = new ConcurrentHashMap<>();
   private final Map<LivingEntity, Long> recentlyAttackedByFriends = new ConcurrentHashMap<>();
   private final Map<LivingEntity, Long> firedKills = new ConcurrentHashMap<>();
   private Vec3 playerLastTickPos;

   private final SelectSetting effectType = new SelectSetting("setting.killeffect.effecttype.name", "setting.killeffect.effecttype.desc")
      .value(
         "Shahed",
         "Lightning",
         "Souls",
         "Бусик",
         "Burn",
         "Freeze",
         "Balloon",
         "Singularity",
         "Piano",
         "Meteor",
         "Tornado",
         "Sakura",
         "Katana Slash",
         "Shatter",
         "Grave",
         "Train",
         "Toilet",
         "Blood Nova",
         "Divine Wrath",
         "Coffin",
         "End Portal",
         "UFO",
         "Anvil Drop",
         "Orbital Strike",
         "Dark Grasp",
         "Dragon Swoop"
      )
      .selected("Shahed");

   private final SelectSetting friendEffectType = new SelectSetting("setting.killeffect.friendeffecttype.name", "setting.killeffect.friendeffecttype.desc")
      .value(
         "Shahed",
         "Lightning",
         "Souls",
         "Бусик",
         "Burn",
         "Freeze",
         "Balloon",
         "Singularity",
         "Piano",
         "Meteor",
         "Tornado",
         "Sakura",
         "Katana Slash",
         "Shatter",
         "Grave",
         "Train",
         "Toilet",
         "Blood Nova",
         "Divine Wrath",
         "Coffin",
         "End Portal",
         "UFO",
         "Anvil Drop",
         "Orbital Strike",
         "Dark Grasp",
         "Dragon Swoop"
      )
      .selected("Lightning");

   private final BooleanSetting showForFriends = new BooleanSetting("setting.killeffect.showforfriends.name", "setting.killeffect.showforfriends.desc")
      .setValue(true);

   private final MultiSelectSetting targets = new MultiSelectSetting("setting.killeffect.targettype.name", "setting.killeffect.targettype.desc")
      .value("Players", "Mobs", "Animals")
      .selected("Players", "Mobs", "Animals");

   private final SelectSetting shahedPaint = new SelectSetting("setting.killeffect.shahedpaint.name", "setting.killeffect.shahedpaint.desc")
      .value("Gray", "Black", "Random")
      .selected("Gray")
      .visible(() -> this.effectType.isSelected("Shahed") || (this.showForFriends.isValue() && this.friendEffectType.isSelected("Shahed")));

   public final SelectSetting colorMode = new SelectSetting("setting.killeffect.colormode.name", "setting.killeffect.colormode.desc")
      .value("Default", "Accent", "Custom")
      .selected("Default");

   private final ColorSetting customColor = new ColorSetting("setting.killeffect.customcolor.name", "setting.killeffect.customcolor.desc")
      .setColor(0xFF7C6CF6)
      .visible(() -> this.colorMode.isSelected("Custom"));

   private final BooleanSetting starBurst = new BooleanSetting("setting.killeffect.starburst.name", "setting.killeffect.starburst.desc")
      .setValue(false);

   private final ColorSetting starColor = new ColorSetting("setting.killeffect.starcolor.name", "setting.killeffect.starcolor.desc")
      .setColor(0xFFFFDB80)
      .visible(this.starBurst::isValue);

   private final BooleanSetting enableSound = new BooleanSetting("setting.killeffect.enablesound.name", "setting.killeffect.enablesound.desc")
      .setValue(true);

   private final ValueSetting soundVolume = new ValueSetting("setting.killeffect.soundvolume.name", "setting.killeffect.soundvolume.desc")
      .setValue(1.0F)
      .range(0.0F, 1.0F)
      .visible(this.enableSound::isValue);

   public static KillEffect getInstance() {
      return Instance.get(KillEffect.class);
   }

   public KillEffect() {
      super("module.killeffect.name", ModuleCategory.EFFECTS);
      GroupSetting effectGroup = new GroupSetting("group.killeffect.effect.name", "group.killeffect.effect.desc", false)
         .settings(this.effectType, this.friendEffectType, this.showForFriends, this.targets, this.shahedPaint);
      GroupSetting colorGroup = new GroupSetting("group.killeffect.colors.name", "group.killeffect.colors.desc", false)
         .settings(this.colorMode, this.customColor, this.starBurst, this.starColor);
      GroupSetting soundGroup = new GroupSetting("group.killeffect.sound.name", "group.killeffect.sound.desc", false)
         .settings(this.enableSound, this.soundVolume);
      this.setup(effectGroup, colorGroup, soundGroup);
      for (SelectSetting type : java.util.List.of(effectType, friendEffectType)) {
         type.onChange(value -> {
            if ("Spirit".equalsIgnoreCase(value)) type.setSelected("Souls");
            else if (!type.getList().contains(value)) type.setSelected("Lightning");
         });
      }
   }

   @EventHandler
   public void onAttack(EventAttack event) {
      if (mc.player == null || mc.level == null || event.isPre()) {
         return;
      }
      Entity target = event.getTarget();
      if (!(target instanceof LivingEntity living) || target == mc.player) {
         return;
      }
      if (!this.firedKills.containsKey(living)) {
         this.recentlyAttacked.put(living, System.currentTimeMillis());
      }
   }

   @EventHandler
   public void onServerDamageConfirm(EntityDamageEvent event) {
      if (mc.player == null || mc.level == null) return;
      Entity entity = mc.level.getEntity(event.entityId());
      if (!(entity instanceof LivingEntity living) || living == mc.player || this.firedKills.containsKey(living)) return;
      int playerId = mc.player.getId();
      boolean fromUs = event.sourceCauseId() == playerId || event.sourceDirectId() == playerId;
      if (!fromUs && event.sourceDirectId() > 0) {
         Entity direct = mc.level.getEntity(event.sourceDirectId());
         if (direct instanceof Projectile proj && proj.getOwner() != null && proj.getOwner().getId() == playerId) {
            fromUs = true;
         }
      }

      if (fromUs) {
         this.recentlyAttacked.put(living, System.currentTimeMillis());
      } else if (event.sourceCauseId() > 0) {
         Entity attacker = mc.level.getEntity(event.sourceCauseId());
         if (attacker instanceof Player && FriendUtils.isFriend(attacker)) {
            this.recentlyAttackedByFriends.put(living, System.currentTimeMillis());
         }
      }
   }

   // Only an explicit death event confirms a kill. A totem can restore health after a hit.
   @EventHandler
   public void onEntityDeath(EntityDeathEvent event) {
      if (mc.player == null || mc.level == null) return;
      LivingEntity entity = event.entity();
      if (entity == mc.player) {
         this.clearTracking();
         return;
      }
      long now = System.currentTimeMillis();
      Long ours = this.recentlyAttacked.remove(entity);
      Long friend = this.recentlyAttackedByFriends.remove(entity);
      boolean byFriend = ours == null || now - ours > ATTACK_TIMEOUT_MS;
      if (byFriend && (friend == null || now - friend > ATTACK_TIMEOUT_MS)) return;
      if (this.firedKills.putIfAbsent(entity, now) == null) {
         this.fireKillEffect(entity, byFriend);
      }
   }

   @EventHandler
   public void onDraw(DrawEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.level == null) {
         return;
      }
      KillEffectBridge.renderHud(event.getDrawContext());
   }

   @EventHandler
   public void onTick(TickEvent e) {
      if (mc.player == null || mc.level == null) {
         this.clearTracking();
         this.firedKills.clear();
         this.playerLastTickPos = null;
         return;
      }
      KillEffectBridge.tick();

      if (!mc.player.isAlive() || mc.player.isDeadOrDying() || mc.player.getHealth() <= 0.0F) {
         this.clearTracking();
         this.playerLastTickPos = null;
         return;
      }

      Vec3 playerPos = mc.player.position();
      if (this.playerLastTickPos != null && playerPos.distanceToSqr(this.playerLastTickPos) > TELEPORT_DIST_SQ) {
         this.clearTracking();
      }
      this.playerLastTickPos = playerPos;

      long currentTime = System.currentTimeMillis();
      this.recentlyAttacked.entrySet().removeIf(entry -> currentTime - entry.getValue() > ATTACK_TIMEOUT_MS);
      this.recentlyAttackedByFriends.entrySet().removeIf(entry -> currentTime - entry.getValue() > ATTACK_TIMEOUT_MS);
      this.firedKills.entrySet().removeIf(entry -> currentTime - entry.getValue() > DEDUP_COOLDOWN_MS);
   }

   public String getSelectedEffectName() {
      return this.effectType.getSelected();
   }

   public int resolvePreviewColor() {
      KillEffectMode mode = KillEffectMode.fromSettingName(this.effectType.getSelected());
      return switch (this.colorMode.getSelected()) {
         case "Accent" -> ColorUtil.getClientColor();
         case "Custom" -> this.customColor.getColor();
         default -> mode.defaultColorRgb;
      };
   }

   private void fireKillEffect(LivingEntity target, boolean killedByFriend) {
      if (killedByFriend && !this.showForFriends.isValue()) {
         return;
      }
      if (!this.isTargetAllowed(target)) {
         return;
      }
      String selected = killedByFriend ? this.friendEffectType.getSelected() : this.effectType.getSelected();
      KillEffectMode mode = KillEffectMode.fromSettingName(selected);
      int primaryRgb = switch (this.colorMode.getSelected()) {
         case "Accent" -> ColorUtil.getClientColor();
         case "Custom" -> this.customColor.getColor();
         default -> mode.defaultColorRgb;
      };
      boolean gray = switch (this.shahedPaint.getSelected()) {
         case "Black" -> false;
         case "Random" -> ThreadLocalRandom.current().nextBoolean();
         default -> true;
      };
      EffectConfig cfg = new EffectConfig(
         mode,
         primaryRgb,
         this.starColor.getColor(),
         this.starBurst.isValue(),
         this.enableSound.isValue(),
         this.soundVolume.getValue(),
         gray
      );
      KillEffectBridge.spawn(target, target.position(), mc.player != null ? mc.player.position() : null, cfg);
   }

   private boolean isTargetAllowed(LivingEntity entity) {
      if (entity == null) {
         return true;
      }
      if (entity instanceof Player) {
         return this.targets.isSelected("Players");
      }
      if (entity instanceof Animal) {
         return this.targets.isSelected("Animals");
      }
      if (entity instanceof Mob) {
         return this.targets.isSelected("Mobs");
      }
      return this.targets.isSelected("Mobs");
   }

   private void clearTracking() {
      this.recentlyAttacked.clear();
      this.recentlyAttackedByFriends.clear();
   }

   @Override
   public void deactivate() {
      super.deactivate();
      this.clearTracking();
      this.firedKills.clear();
      this.playerLastTickPos = null;
      KillEffectBridge.clear();
   }
}
