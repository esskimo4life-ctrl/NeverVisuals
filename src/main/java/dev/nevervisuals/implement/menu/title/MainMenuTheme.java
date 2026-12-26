package dev.nevervisuals.implement.menu.title;

import net.minecraft.resources.Identifier;

public enum MainMenuTheme {
   SUNSET(
      "sunset",
      "Sunset",
      "Слева · Тёмная",
      false,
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
      0xFFFFFFFF,
      ParticleMode.EMBERS
   ),
   TAIGA(
      "taiga",
      "Taiga",
      "Справа · Тёмная",
      true,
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
      0xFFE8F0EC,
      ParticleMode.MIST
   ),
   SNOW(
      "snow",
      "Snow Night",
      "Слева · Тёмная",
      false,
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
      0xFFEAF2FF,
      ParticleMode.SNOW
   ),
   CAT(
      "cat",
      "Sketch Cat",
      "Слева · Светлая",
      false,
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
      0xFF1C2026,
      ParticleMode.PETALS
   ),
   ASCII(
      "ascii",
      "ASCII Mono",
      "Справа · Тёмная",
      true,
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
      0xFFFFFFFF,
      ParticleMode.PIXELS
   );

   public enum ParticleMode {
      EMBERS, MIST, SNOW, PETALS, PIXELS
   }

   public final String id;
   public final String displayName;
   public final String subtitle;
   public final boolean rightAligned;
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
   public final ParticleMode particleMode;

   MainMenuTheme(
      String id,
      String displayName,
      String subtitle,
      boolean rightAligned,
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
      int socialIconColor,
      ParticleMode particleMode
   ) {
      this.id = id;
      this.displayName = displayName;
      this.subtitle = subtitle;
      this.rightAligned = rightAligned;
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
      this.particleMode = particleMode;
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
