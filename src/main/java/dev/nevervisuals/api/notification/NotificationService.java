package dev.nevervisuals.api.notification;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;

public interface NotificationService {
   static NotificationService getInstance() {
      return NotificationService.Registry.get();
   }

   void show(String var1, long var2);

   void show(Component var1, long var2);

   void show(String var1, long var2, SoundEvent var4);

   void show(Component var1, long var2, SoundEvent var4);

   final class Registry {
      private static NotificationService instance;

      private Registry() {
      }

      public static void set(NotificationService service) {
         instance = service;
      }

      static NotificationService get() {
         return instance;
      }
   }
}
