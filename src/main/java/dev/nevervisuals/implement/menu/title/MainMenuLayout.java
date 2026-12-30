package dev.nevervisuals.implement.menu.title;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class MainMenuLayout {
   public enum MenuElementId {
      LOGO("Логотип", false),
      BTN_SINGLEPLAYER("Singleplayer", true),
      BTN_MULTIPLAYER("Multiplayer", true),
      BTN_STUDIO("Студия", true),
      BTN_ALTMANAGER("Alt Manager", true),
      BTN_OPTIONS("Options", true),
      BTN_QUIT("Quit Game", true),
      SOCIAL_TELEGRAM("Telegram", false),
      SOCIAL_DISCORD("Discord", false);

      public final String displayName;
      public final boolean isButton;

      MenuElementId(String displayName, boolean isButton) {
         this.displayName = displayName;
         this.isButton = isButton;
      }

      public int buttonIndex() {
         return switch (this) {
            case BTN_SINGLEPLAYER -> 0;
            case BTN_MULTIPLAYER -> 1;
            case BTN_STUDIO -> 2;
            case BTN_ALTMANAGER -> 3;
            case BTN_OPTIONS -> 4;
            case BTN_QUIT -> 5;
            default -> -1;
         };
      }

      public boolean isSocial() {
         return this == SOCIAL_TELEGRAM || this == SOCIAL_DISCORD;
      }
   }

   public enum LayoutPreset {
      AUTO("По теме"),
      LEFT("Слева"),
      CENTER("Центр"),
      RIGHT("Справа"),
      BOTTOM("Снизу");

      public final String displayName;

      LayoutPreset(String displayName) {
         this.displayName = displayName;
      }

      public static LayoutPreset byName(String s) {
         if (s != null) {
            String up = s.trim().toUpperCase(Locale.ROOT);
            for (LayoutPreset p : values()) {
               if (p.name().equals(up)) {
                  return p;
               }
            }
         }
         return AUTO;
      }
   }

   public static final class ElementTransform {
      public float nx;
      public float ny;
      public float scale = 1.0F;
      public float widthMul = 1.0F;
      public float heightMul = 1.0F;
      public float rotation = 0.0F;
      public float radiusMul = 1.0F;
      public float alpha = 1.0F;
      public boolean visible = true;

      public ElementTransform() {
      }

      public ElementTransform(float nx, float ny) {
         this.nx = nx;
         this.ny = ny;
      }

      public ElementTransform copy() {
         ElementTransform c = new ElementTransform();
         c.nx = this.nx;
         c.ny = this.ny;
         c.scale = this.scale;
         c.widthMul = this.widthMul;
         c.heightMul = this.heightMul;
         c.rotation = this.rotation;
         c.radiusMul = this.radiusMul;
         c.alpha = this.alpha;
         c.visible = this.visible;
         return c;
      }

      public void clamp() {
         if (Float.isNaN(this.nx) || Float.isInfinite(this.nx)) this.nx = 0.5F;
         if (Float.isNaN(this.ny) || Float.isInfinite(this.ny)) this.ny = 0.5F;
         if (Float.isNaN(this.scale) || Float.isInfinite(this.scale)) this.scale = 1.0F;
         if (Float.isNaN(this.widthMul) || Float.isInfinite(this.widthMul)) this.widthMul = 1.0F;
         if (Float.isNaN(this.heightMul) || Float.isInfinite(this.heightMul)) this.heightMul = 1.0F;
         if (Float.isNaN(this.rotation) || Float.isInfinite(this.rotation)) this.rotation = 0.0F;
         if (Float.isNaN(this.radiusMul) || Float.isInfinite(this.radiusMul)) this.radiusMul = 1.0F;
         if (Float.isNaN(this.alpha) || Float.isInfinite(this.alpha)) this.alpha = 1.0F;

         this.nx = Math.clamp(this.nx, 0.03F, 0.97F);
         this.ny = Math.clamp(this.ny, 0.03F, 0.97F);
         this.scale = Math.clamp(this.scale, 0.45F, 2.20F);
         this.widthMul = Math.clamp(this.widthMul, 0.55F, 2.00F);
         this.heightMul = Math.clamp(this.heightMul, 0.60F, 2.00F);
         this.rotation = normalizeAngle(this.rotation);
         this.radiusMul = Math.clamp(this.radiusMul, 0.0F, 2.20F);
         this.alpha = Math.clamp(this.alpha, 0.25F, 1.0F);
      }

      public static float normalizeAngle(float deg) {
         float a = deg % 360.0F;
         if (a > 180.0F) a -= 360.0F;
         if (a < -180.0F) a += 360.0F;
         return a;
      }
   }

   public String preset = LayoutPreset.AUTO.name();
   public boolean customModified = false;
   public boolean snapGuides = true;
   public Map<String, ElementTransform> elements = new LinkedHashMap<>();

   public LayoutPreset getPresetEnum() {
      return LayoutPreset.byName(this.preset);
   }

   public static LayoutPreset resolveAlign(LayoutPreset preset, MainMenuTheme theme) {
      if (preset != LayoutPreset.AUTO) {
         return preset;
      }
      if (theme == null) {
         return LayoutPreset.LEFT;
      }
      return switch (theme.defaultAlign) {
         case LEFT -> LayoutPreset.LEFT;
         case CENTER -> LayoutPreset.CENTER;
         case RIGHT -> LayoutPreset.RIGHT;
      };
   }

   public static EnumMap<MenuElementId, ElementTransform> computePreset(
      LayoutPreset preset, MainMenuTheme theme, float sw, float sh, float uiScale
   ) {
      sw = Math.max(1.0F, sw);
      sh = Math.max(1.0F, sh);
      EnumMap<MenuElementId, ElementTransform> map = new EnumMap<>(MenuElementId.class);
      LayoutPreset resolved = resolveAlign(preset, theme);

      float colW = 148.0F * uiScale;
      float btnH = 22.0F * uiScale;
      float btnGap = 6.2F * uiScale;
      float logoW = colW * 1.08F;
      float logoH = logoW * 0.222F;
      float logoGap = 11.0F * uiScale;
      float socialSize = 21.0F * uiScale;
      float socialGap = 10.0F * uiScale;
      float socialBlockGap = 11.0F * uiScale;

      if (resolved == LayoutPreset.BOTTOM) {
         ElementTransform logo = new ElementTransform(0.50F, 0.29F);
         logo.scale = 1.25F;
         map.put(MenuElementId.LOGO, logo);

         float rowGap = 5.5F * uiScale;
         float widthMul = Math.min(0.68F, (sw * 0.88F - 5.0F * rowGap) / (6.0F * colW));
         widthMul = Math.clamp(widthMul, 0.48F, 0.68F);
         float effBtnW = colW * widthMul;
         float totalRowW = 6.0F * effBtnW + 5.0F * rowGap;
         float startX = (sw - totalRowW) * 0.5F + effBtnW * 0.5F;
         MenuElementId[] btns = {
            MenuElementId.BTN_SINGLEPLAYER,
            MenuElementId.BTN_MULTIPLAYER,
            MenuElementId.BTN_STUDIO,
            MenuElementId.BTN_ALTMANAGER,
            MenuElementId.BTN_OPTIONS,
            MenuElementId.BTN_QUIT
         };
         for (int i = 0; i < btns.length; i++) {
            ElementTransform t = new ElementTransform((startX + i * (effBtnW + rowGap)) / sw, 0.72F);
            t.widthMul = widthMul;
            map.put(btns[i], t);
         }

         float socOff = (socialSize * 0.5F + socialGap * 0.5F) / sw;
         map.put(MenuElementId.SOCIAL_TELEGRAM, new ElementTransform(0.50F - socOff, 0.82F));
         map.put(MenuElementId.SOCIAL_DISCORD, new ElementTransform(0.50F + socOff, 0.82F));
      } else {
         float colCenterX = switch (resolved) {
            case CENTER -> sw * 0.50F;
            case RIGHT -> sw * 0.928F - colW * 0.5F;
            default -> sw * 0.072F + colW * 0.5F;
         };
         float buttonsH = 6.0F * btnH + 5.0F * btnGap;
         float totalH = logoH + logoGap + buttonsH + socialBlockGap + socialSize;
         float topY = (sh - totalH) * 0.44F;
         float logoCy = topY + logoH * 0.5F;
         float btnStartY = topY + logoH + logoGap;
         float socialCy = btnStartY + buttonsH + socialBlockGap + socialSize * 0.5F;

         map.put(MenuElementId.LOGO, new ElementTransform(colCenterX / sw, logoCy / sh));
         MenuElementId[] btns = {
            MenuElementId.BTN_SINGLEPLAYER,
            MenuElementId.BTN_MULTIPLAYER,
            MenuElementId.BTN_STUDIO,
            MenuElementId.BTN_ALTMANAGER,
            MenuElementId.BTN_OPTIONS,
            MenuElementId.BTN_QUIT
         };
         for (int i = 0; i < btns.length; i++) {
            float by = btnStartY + i * (btnH + btnGap) + btnH * 0.5F;
            map.put(btns[i], new ElementTransform(colCenterX / sw, by / sh));
         }
         float socOff = (socialSize * 0.5F + socialGap * 0.5F);
         map.put(MenuElementId.SOCIAL_TELEGRAM, new ElementTransform((colCenterX - socOff) / sw, socialCy / sh));
         map.put(MenuElementId.SOCIAL_DISCORD, new ElementTransform((colCenterX + socOff) / sw, socialCy / sh));
      }

      for (ElementTransform t : map.values()) {
         t.clamp();
      }
      return map;
   }

   public ElementTransform getOrCompute(MenuElementId id, MainMenuTheme theme, float sw, float sh, float uiScale) {
      if (this.elements == null) {
         this.elements = new LinkedHashMap<>();
      }
      ElementTransform t = this.elements.get(id.name());
      if (t != null) {
         t.clamp();
         return t;
      }
      ElementTransform computed = computePreset(this.getPresetEnum(), theme, sw, sh, uiScale).get(id);
      return computed != null ? computed : new ElementTransform(0.5F, 0.5F);
   }

   public void applyPreset(LayoutPreset p, MainMenuTheme theme, float sw, float sh, float uiScale) {
      if (this.elements == null) {
         this.elements = new LinkedHashMap<>();
      }
      this.elements.clear();
      EnumMap<MenuElementId, ElementTransform> computed = computePreset(p, theme, sw, sh, uiScale);
      for (var e : computed.entrySet()) {
         this.elements.put(e.getKey().name(), e.getValue().copy());
      }
      this.preset = p.name();
      this.customModified = false;
   }

   public void ensureMaterialized(MainMenuTheme theme, float sw, float sh, float uiScale) {
      if (this.elements == null) {
         this.elements = new LinkedHashMap<>();
      }
      EnumMap<MenuElementId, ElementTransform> defaults = computePreset(this.getPresetEnum(), theme, sw, sh, uiScale);
      for (MenuElementId id : MenuElementId.values()) {
         ElementTransform existing = this.elements.get(id.name());
         if (existing == null) {
            this.elements.put(id.name(), defaults.get(id).copy());
         } else {
            existing.clamp();
         }
      }
   }
}
