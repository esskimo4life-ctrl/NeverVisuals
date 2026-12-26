package dev.nevervisuals.implement.features.modules.client;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.system.sound.SoundManager;
import dev.nevervisuals.base.util.other.Instance;

public class ChatHelper extends Module {
   private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

   private final BooleanSetting timestamps = new BooleanSetting("setting.chathelper.timestamps.name", "setting.chathelper.timestamps.desc").setValue(true);
   private final BooleanSetting mentions = new BooleanSetting("setting.chathelper.mentions.name", "setting.chathelper.mentions.desc").setValue(true);
   private final BooleanSetting keepHistory = new BooleanSetting("setting.chathelper.keephistory.name", "setting.chathelper.keephistory.desc").setValue(true);

   public static ChatHelper getInstance() {
      return Instance.get(ChatHelper.class);
   }

   public ChatHelper() {
      super("module.chathelper.name", ModuleCategory.CLIENT);
      this.setup(this.timestamps, this.mentions, this.keepHistory);
   }

   public Component transformMessage(Component original) {
      if (!this.isEnabled() || original == null) {
         return original;
      }

      boolean mentioned = false;
      if (this.mentions.isValue() && mc.getUser() != null) {
         String selfName = mc.getUser().getName();
         if (selfName != null && !selfName.isEmpty()) {
            String plain = original.getString().toLowerCase(Locale.ROOT);
            if (plain.contains(selfName.toLowerCase(Locale.ROOT))) {
               mentioned = true;
               SoundManager.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.4F, 1.4F);
            }
         }
      }

      MutableComponent result = Component.empty();
      if (this.timestamps.isValue()) {
         String ts = "[" + LocalTime.now().format(TIME_FMT) + "] ";
         result.append(Component.literal(ts).withStyle(ChatFormatting.GRAY));
      }
      if (mentioned) {
         result.append(Component.literal("★ ").withStyle(ChatFormatting.GOLD));
      }
      result.append(original);
      return result;
   }

   public static boolean shouldKeepHistory() {
      ChatHelper helper = getInstance();
      return helper != null && helper.isEnabled() && helper.keepHistory.isValue();
   }
}
