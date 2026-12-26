package dev.nevervisuals.api.repository.friend;

import java.util.ArrayList;
import java.util.List;
import lombok.Generated;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import dev.nevervisuals.implement.features.modules.client.Party;

public final class FriendUtils {
   public static final List<Friend> friends = new ArrayList<>();

   public static void addFriend(String name) {
      friends.add(new Friend(name));
   }

   public static void removeFriend(String name) {
      friends.removeIf(friend -> friend.getName().equalsIgnoreCase(name));
   }

   public static boolean isFriend(Entity entity) {
      return entity instanceof Player player ? isFriend(player.getName().getString()) : false;
   }

   public static boolean isFriend(String friend) {
      for (Friend f : friends) {
         if (f.getName().equals(friend)) {
            return true;
         }
      }

      Party party = Party.getInstance();
      if (party != null && party.isEnabled() && party.isTreatAsFriends() && party.isPartyMember(friend)) {
         return true;
      }

      return false;
   }

   public static void clear() {
      friends.clear();
   }

   @Generated
   private FriendUtils() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   @Generated
   public static List<Friend> getFriends() {
      return friends;
   }
}
