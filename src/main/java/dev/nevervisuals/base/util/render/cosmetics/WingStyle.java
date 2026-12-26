package dev.nevervisuals.base.util.render.cosmetics;

import java.util.Locale;
import net.minecraft.resources.Identifier;

public enum WingStyle {
   ANGEL("Angel", true),
   PHOENIX("Phoenix", true),
   VOID("Void", true),
   FROST("Frost", true),
   DEMON("Demon", false);

   private final String displayName;
   private final boolean feathered;
   private final Identifier texture;

   private WingStyle(String displayName, boolean feathered) {
      this.displayName = displayName;
      this.feathered = feathered;
      String id = this.name().toLowerCase(Locale.ROOT);
      this.texture = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/wings/" + id + ".png");
   }

   public String displayName() {
      return this.displayName;
   }

   public String id() {
      return this.name().toLowerCase(Locale.ROOT);
   }

   public boolean feathered() {
      return this.feathered;
   }

   public Identifier texture() {
      return this.texture;
   }

   public static WingStyle byName(String name) {
      if (name != null) {
         for (WingStyle style : values()) {
            if (style.displayName.equalsIgnoreCase(name) || style.name().equalsIgnoreCase(name)) {
               return style;
            }
         }
      }

      return ANGEL;
   }

   public static String[] displayNames() {
      WingStyle[] all = values();
      String[] names = new String[all.length];

      for (int i = 0; i < all.length; i++) {
         names[i] = all[i].displayName;
      }

      return names;
   }
}
