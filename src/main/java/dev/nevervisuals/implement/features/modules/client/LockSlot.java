package dev.nevervisuals.implement.features.modules.client;

import java.util.HashSet;
import java.util.Set;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BindSetting;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.notification.NotificationService;
import dev.nevervisuals.base.util.other.Instance;

public class LockSlot extends Module {
   private final BindSetting toggleSlotKey = new BindSetting("setting.lockslot.key.name", "setting.lockslot.key.desc");
   private final BooleanSetting lockMainHandOnly = new BooleanSetting("setting.lockslot.mainhand.name", "setting.lockslot.mainhand.desc").setValue(false);
   private final Set<Integer> lockedHotbarSlots = new HashSet<>();

   public static LockSlot getInstance() {
      return Instance.get(LockSlot.class);
   }

   public LockSlot() {
      super("module.lockslot.name", ModuleCategory.CLIENT);
      this.setup(this.toggleSlotKey, this.lockMainHandOnly);
   }

   @EventHandler
   public void onKey(KeyEvent event) {
      if (!this.isEnabled() || mc.player == null) {
         return;
      }
      int key = this.toggleSlotKey.getKey();
      if (key != -1 && event.isKeyDown(key)) {
         int slot = mc.player.getInventory().getSelectedSlot();
         boolean nowLocked;
         if (this.lockedHotbarSlots.contains(slot)) {
            this.lockedHotbarSlots.remove(slot);
            nowLocked = false;
         } else {
            this.lockedHotbarSlots.add(slot);
            nowLocked = true;
         }
         NotificationService ns = NotificationService.getInstance();
         if (ns != null) {
            ns.show("Слот #" + (slot + 1) + (nowLocked ? " заблокирован" : " разблокирован"), 1800L);
         }
      }
   }

   public boolean isCurrentSlotLocked() {
      if (!this.isEnabled() || mc.player == null) {
         return false;
      }
      if (this.lockMainHandOnly.isValue()) {
         return true;
      }
      return this.lockedHotbarSlots.contains(mc.player.getInventory().getSelectedSlot());
   }
}
