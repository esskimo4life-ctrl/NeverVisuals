package dev.nevervisuals.implement.features.modules.client;

import com.mojang.blaze3d.platform.InputConstants.Type;
import net.minecraft.world.entity.player.Player;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.notification.NotificationService;
import dev.nevervisuals.api.repository.friend.FriendUtils;
import dev.nevervisuals.base.util.other.Instance;

public class ClickFriend extends Module {
   public static ClickFriend getInstance() {
      return Instance.get(ClickFriend.class);
   }

   public ClickFriend() {
      super("module.clickfriend.name", ModuleCategory.CLIENT);
      this.setup();
   }

   @EventHandler
   public void onKey(KeyEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.screen != null) {
         return;
      }
      if (event.type() == Type.MOUSE && event.key() == 2 && event.action() == 1) {
         if (mc.crosshairPickEntity instanceof Player target && target != mc.player) {
            String name = target.getName().getString();
            boolean removed = FriendUtils.isFriend(name);
            if (removed) {
               FriendUtils.removeFriend(name);
            } else {
               FriendUtils.addFriend(name);
            }
            NotificationService ns = NotificationService.getInstance();
            if (ns != null) {
               ns.show((removed ? "Удалён из друзей: " : "Добавлен в друзья: ") + name, 2000L);
            }
         }
      }
   }
}
