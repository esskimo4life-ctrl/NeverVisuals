package dev.nevervisuals.implement.features.modules.client;

import lombok.Generated;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.render.TextFactoryEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.TextSetting;
import dev.nevervisuals.api.repository.friend.FriendUtils;

public class NameProtect extends Module {
   private final TextSetting nameSetting = new TextSetting("setting.nameprotect.name.name", "setting.nameprotect.name.desc").setText("Protect").setMax(16);
   private final BooleanSetting friendsSetting = new BooleanSetting("setting.nameprotect.friends.name", "setting.nameprotect.friends.desc").setValue(true);

   public NameProtect() {
      super("module.nameprotect.name", ModuleCategory.CLIENT);
      GroupSetting protectionGroup = new GroupSetting("group.nameprotect.protection.name", "group.nameprotect.protection.desc", false)
         .settings(this.nameSetting, this.friendsSetting);
      this.setup(protectionGroup);
   }

   @EventHandler
   public void onTextFactory(TextFactoryEvent e) {
      if (mc.getUser() != null) {
         String self = mc.getUser().getName();
         if (self != null && !self.isEmpty()) {
            e.replaceText(self, this.nameSetting.getText());
         }
      }
      if (this.friendsSetting.isValue()) {
         FriendUtils.getFriends().forEach(friend -> e.replaceText(friend.getName(), this.nameSetting.getText()));
      }
   }

   @Generated
   public TextSetting getNameSetting() {
      return this.nameSetting;
   }

   @Generated
   public BooleanSetting getFriendsSetting() {
      return this.friendsSetting;
   }
}
