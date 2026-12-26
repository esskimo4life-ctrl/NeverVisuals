package dev.nevervisuals.base.util.other;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import lombok.Generated;

public class RoleCache {
   private static final Map<String, String> roleCache = new HashMap<>();

   public static String getUserRole(String username) {
      if (username != null) {
         roleCache.putIfAbsent(username, "NEVER");
      }
      return "NEVER";
   }

   public static void clearCache() {
      roleCache.clear();
   }

   public static void shutdown() {
   }

   public static void forceRefresh() {
      clearCache();
   }

   public static Set<String> getDevelopers() {
      return Set.of();
   }

   public static Set<String> getYoutubers() {
      return Set.of();
   }

   public static Set<String> getTesters() {
      return Set.of();
   }

   public static Set<String> getPasters() {
      return Set.of();
   }

   public static Set<String> getCrow() {
      return Set.of();
   }

   @Generated
   public static Map<String, String> getRoleCache() {
      return roleCache;
   }
}
