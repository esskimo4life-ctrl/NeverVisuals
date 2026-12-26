package dev.nevervisuals.implement.features.modules.client;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.notification.NotificationService;
import dev.nevervisuals.api.system.sound.SoundManager;
import dev.nevervisuals.base.util.other.Instance;

public class PvpAlerts extends Module {
   private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{
      EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
   };

   private final BooleanSetting armorAlert = new BooleanSetting("setting.pvpalerts.armor.name", "setting.pvpalerts.armor.desc").setValue(true);
   private final ValueSetting armorThreshold = new ValueSetting("setting.pvpalerts.armorpct.name", "setting.pvpalerts.armorpct.desc")
      .setValue(25.0F)
      .range(5, 60)
      .visible(this.armorAlert::isValue);
   private final BooleanSetting healthAlert = new BooleanSetting("setting.pvpalerts.health.name", "setting.pvpalerts.health.desc").setValue(true);
   private final ValueSetting healthThreshold = new ValueSetting("setting.pvpalerts.hp.name", "setting.pvpalerts.hp.desc")
      .setValue(6.0F)
      .range(2.0F, 16.0F)
      .visible(this.healthAlert::isValue);
   private final BooleanSetting fallAlert = new BooleanSetting("setting.pvpalerts.fall.name", "setting.pvpalerts.fall.desc").setValue(true);
   private final ValueSetting fallThreshold = new ValueSetting("setting.pvpalerts.falldist.name", "setting.pvpalerts.falldist.desc")
      .setValue(10.0F)
      .range(4, 30)
      .visible(this.fallAlert::isValue);
   private final BooleanSetting alertSound = new BooleanSetting("setting.pvpalerts.sound.name", "setting.pvpalerts.sound.desc").setValue(true);

   private long lastArmorMs = 0L;
   private long lastHealthMs = 0L;
   private long lastFallMs = 0L;

   public static PvpAlerts getInstance() {
      return Instance.get(PvpAlerts.class);
   }

   public PvpAlerts() {
      super("module.pvpalerts.name", ModuleCategory.CLIENT);
      this.setup(this.armorAlert, this.armorThreshold, this.healthAlert, this.healthThreshold, this.fallAlert, this.fallThreshold, this.alertSound);
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.level == null || mc.player.isCreative() || mc.player.isSpectator()) {
         return;
      }

      long now = System.currentTimeMillis();
      NotificationService ns = NotificationService.getInstance();

      if (this.armorAlert.isValue() && now - this.lastArmorMs > 5000L) {
         for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = mc.player.getItemBySlot(slot);
            if (!stack.isEmpty() && stack.isDamageableItem() && stack.getMaxDamage() > 0) {
               int remaining = Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
               float pct = 100.0F * remaining / stack.getMaxDamage();
               boolean isElytra = stack.is(Items.ELYTRA);
               boolean elytraUrgent = isElytra && remaining <= 25 && mc.player.isFallFlying();
               if (pct <= this.armorThreshold.getValue() || elytraUrgent) {
                  this.lastArmorMs = now;
                  if (ns != null) {
                     if (isElytra) {
                        ns.show("Низкая прочность элитр: " + Math.round(pct) + "% (ост. " + remaining + ")", 2600L);
                     } else {
                        String slotName = switch (slot) {
                           case HEAD -> "Шлем";
                           case CHEST -> "Нагрудник";
                           case LEGS -> "Поножи";
                           case FEET -> "Ботинки";
                           default -> "Броня";
                        };
                        ns.show("Низкая прочность (" + slotName + "): " + Math.round(pct) + "%", 2500L);
                     }
                  }
                  if (this.alertSound.isValue()) {
                     SoundManager.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), isElytra ? 0.85F : 0.7F, isElytra ? 1.45F : 0.8F);
                  }
                  break;
               }
            }
         }
      }

      if (this.healthAlert.isValue() && now - this.lastHealthMs > 4000L) {
         float hp = mc.player.getHealth() + mc.player.getAbsorptionAmount();
         if (hp > 0.0F && hp <= this.healthThreshold.getValue()) {
            this.lastHealthMs = now;
            if (ns != null) {
               ns.show(String.format("Низкое здоровье: %.1f HP", hp), 2200L);
            }
            if (this.alertSound.isValue()) {
               SoundManager.playSound(SoundEvents.NOTE_BLOCK_BELL.value(), 0.7F, 1.3F);
            }
         }
      }

      if (this.fallAlert.isValue() && now - this.lastFallMs > 3000L) {
         if (mc.player.fallDistance >= this.fallThreshold.getValue() && !mc.player.isFallFlying()) {
            this.lastFallMs = now;
            if (ns != null) {
               ns.show("Опасное падение (" + Math.round(mc.player.fallDistance) + "м)", 2000L);
            }
            if (this.alertSound.isValue()) {
               SoundManager.playSound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.7F, 0.9F);
            }
         }
      }
   }
}
