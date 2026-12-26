package dev.nevervisuals.implement.menu.title;

import net.minecraft.resources.Identifier;

public enum MainMenuTheme {
   SUNSET(
      "sunset",
      "Sunset",
      "Слева · Тёмная",
      DefaultAlign.LEFT,
      false,
      0xFFF5D4AC,
      0x661C0F08,
      0xB22B1E28,
      0xD4432E3C,
      0xE853394A,
      0x40FFFFFF,
      0x99F5D4AC,
      0xFFFFFFFF,
      0xFFF2E6DC,
      0xFFF5D4AC,
      0xB22B1E28,
      0xE6432E3C,
      0x38FFFFFF,
      0xFFFFFFFF
   ),
   TAIGA(
      "taiga",
      "Taiga",
      "Справа · Тёмная",
      DefaultAlign.RIGHT,
      false,
      0xFFD7E2DC,
      0x660B1110,
      0xB0171D1E,
      0xD4232C2E,
      0xE62E3A3D,
      0x32FFFFFF,
      0x88BFD6CC,
      0xFFF2F6F4,
      0xFFD5DFDC,
      0xFFBFD6CC,
      0xB0171D1E,
      0xE4273133,
      0x30FFFFFF,
      0xFFE8F0EC
   ),
   SNOW(
      "snow",
      "Snow Night",
      "Слева · Тёмная",
      DefaultAlign.LEFT,
      false,
      0xFFE2EEFF,
      0x7709101C,
      0xB5161E2B,
      0xD6222E42,
      0xEA2D3C54,
      0x34FFFFFF,
      0x99A6C8FF,
      0xFFF4F8FF,
      0xFFD9E6F7,
      0xFFA6C8FF,
      0xB5161E2B,
      0xE8243147,
      0x30FFFFFF,
      0xFFEAF2FF
   ),
   CAT(
      "cat",
      "Sketch Cat",
      "Слева · Светлая",
      DefaultAlign.LEFT,
      true,
      0xFF1F2329,
      0x22FFFFFF,
      0xE8FFFFFF,
      0xF8F2F4F8,
      0xFFE5E9F0,
      0x28181C24,
      0x88181C24,
      0xFF1C2026,
      0xFF2B313B,
      0xFF1C2026,
      0xEBFFFFFF,
      0xFFEDF0F5,
      0x28181C24,
      0xFF1C2026
   ),
   ASCII(
      "ascii",
      "ASCII Mono",
      "Справа · Тёмная",
      DefaultAlign.RIGHT,
      false,
      0xFFF2F4F7,
      0x88000000,
      0xB80F1114,
      0xDC1C2026,
      0xF0282E36,
      0x34FFFFFF,
      0xB0FFFFFF,
      0xFFFFFFFF,
      0xFFE4E7EB,
      0xFFFFFFFF,
      0xB80F1114,
      0xE820252C,
      0x34FFFFFF,
      0xFFFFFFFF
   ),
   BLISS(
      "bliss",
      "Bliss",
      "Слева · Классика",
      DefaultAlign.LEFT,
      false,
      0xFFFFFFFF,
      0x660B2942,
      0xB81E3B5A,
      0xD8274E73,
      0xEB1A344E,
      0x40FFFFFF,
      0xAA93D5FF,
      0xFFFFFFFF,
      0xFFE8F4FF,
      0xFF7DD3FC,
      0xB81D3A4E,
      0xE429506B,
      0x38FFFFFF,
      0xFFFFFFFF
   ),
   TWILIGHT(
      "twilight",
      "Twilight",
      "Центр · Сумерки",
      DefaultAlign.CENTER,
      false,
      0xFFFFC4D8,
      0x771E0B18,
      0xB8211528,
      0xDA33203E,
      0xEC422950,
      0x3AFFFFFF,
      0xAAFF9EC2,
      0xFFFDF2F8,
      0xFFF5D0E0,
      0xFFFF9EC2,
      0xB8211528,
      0xE6362242,
      0x36FFFFFF,
      0xFFFDF2F8
   ),
   WILLOW(
      "willow",
      "Golden Willow",
      "Справа · Закат",
      DefaultAlign.RIGHT,
      false,
      0xFFF7DA8E,
      0x77231808,
      0xBC2A2417,
      0xDE3D3421,
      0xEE4D422A,
      0x3EFFE8B0,
      0xAAF7DA8E,
      0xFFFFFBF0,
      0xFFF3E2B8,
      0xFFF7DA8E,
      0xBC2A2417,
      0xE83E3522,
      0x3AFFE8B0,
      0xFFFFFBF0
   ),
   SAKURA_SKY(
      "sakura_sky",
      "Sakura Sky",
      "Слева · Светлая",
      DefaultAlign.LEFT,
      true,
      0xFF9E2B4B,
      0x33FFFFFF,
      0xE8FFFFFF,
      0xFAFFF0F5,
      0xFFFDE2EB,
      0x389E2B4B,
      0x99C43C62,
      0xFF2B1D24,
      0xFF7A2840,
      0xFFC43C62,
      0xEBFFFFFF,
      0xFFFFF0F5,
      0x359E2B4B,
      0xFF7A2840
   );

   public enum DefaultAlign {
      LEFT, CENTER, RIGHT
   }

   public final String id;
   public final String displayName;
   public final String subtitle;
   public final DefaultAlign defaultAlign;
   public final boolean lightTheme;
   public final Identifier bgTex;
   public final Identifier thumbTex;
   public final int logoColor;
   public final int logoShadowColor;
   public final int btnBg;
   public final int btnHoverBg;
   public final int btnPressBg;
   public final int btnBorder;
   public final int btnHoverBorder;
   public final int textColor;
   public final int iconColor;
   public final int accentColor;
   public final int socialBg;
   public final int socialHoverBg;
   public final int socialBorder;
   public final int socialIconColor;

   MainMenuTheme(
      String id,
      String displayName,
      String subtitle,
      DefaultAlign defaultAlign,
      boolean lightTheme,
      int logoColor,
      int logoShadowColor,
      int btnBg,
      int btnHoverBg,
      int btnPressBg,
      int btnBorder,
      int btnHoverBorder,
      int textColor,
      int iconColor,
      int accentColor,
      int socialBg,
      int socialHoverBg,
      int socialBorder,
      int socialIconColor
   ) {
      this.id = id;
      this.displayName = displayName;
      this.subtitle = subtitle;
      this.defaultAlign = defaultAlign;
      this.lightTheme = lightTheme;
      this.bgTex = Identifier.fromNamespaceAndPath("nevervisuals", "textures/mainmenu/bg_" + id + ".png");
      this.thumbTex = Identifier.fromNamespaceAndPath("nevervisuals", "textures/mainmenu/thumb_" + id + ".png");
      this.logoColor = logoColor;
      this.logoShadowColor = logoShadowColor;
      this.btnBg = btnBg;
      this.btnHoverBg = btnHoverBg;
      this.btnPressBg = btnPressBg;
      this.btnBorder = btnBorder;
      this.btnHoverBorder = btnHoverBorder;
      this.textColor = textColor;
      this.iconColor = iconColor;
      this.accentColor = accentColor;
      this.socialBg = socialBg;
      this.socialHoverBg = socialHoverBg;
      this.socialBorder = socialBorder;
      this.socialIconColor = socialIconColor;
   }

   public static MainMenuTheme byId(String id) {
      if (id != null) {
         String low = id.trim().toLowerCase(java.util.Locale.ROOT);
         for (MainMenuTheme t : values()) {
            if (t.id.equals(low)) {
               return t;
            }
         }
      }
      return SUNSET;
   }
}
