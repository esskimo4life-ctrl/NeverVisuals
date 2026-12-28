package dev.nevervisuals.base.util.render;

import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;

public final class WaypointVisuals implements QuickImports {
   private static final Identifier ARROW_TEX = Identifier.parse("textures/arrows/arrow_fill.png");

   private static final class LazyIcons {
      static final ItemStack FIRE_CHARGE = Items.FIRE_CHARGE.getDefaultInstance();
      static final ItemStack ENDER_CHEST = Items.ENDER_CHEST.getDefaultInstance();
      static final ItemStack CHEST = Items.CHEST.getDefaultInstance();
      static final ItemStack SHULKER = Items.SHULKER_BOX.getDefaultInstance();
      static final ItemStack WITHER_SKULL = Items.WITHER_SKELETON_SKULL.getDefaultInstance();
      static final ItemStack SKELETON_SKULL = Items.SKELETON_SKULL.getDefaultInstance();
      static final ItemStack SWORD = Items.NETHERITE_SWORD.getDefaultInstance();
      static final ItemStack LAVA = Items.LAVA_BUCKET.getDefaultInstance();
      static final ItemStack BEACON = Items.BEACON.getDefaultInstance();
      static final ItemStack ENCHANTING_TABLE = Items.ENCHANTING_TABLE.getDefaultInstance();
      static final ItemStack BOAT = Items.OAK_BOAT.getDefaultInstance();
      static final ItemStack POPPY = Items.POPPY.getDefaultInstance();
      static final ItemStack XP_BOTTLE = Items.EXPERIENCE_BOTTLE.getDefaultInstance();
      static final ItemStack NETHER_STAR = Items.NETHER_STAR.getDefaultInstance();
      static final ItemStack BED = Items.RED_BED.getDefaultInstance();
      static final ItemStack OBSIDIAN = Items.OBSIDIAN.getDefaultInstance();
      static final ItemStack ENDER_EYE = Items.ENDER_EYE.getDefaultInstance();
      static final ItemStack EMERALD = Items.EMERALD.getDefaultInstance();
      static final ItemStack PICKAXE = Items.NETHERITE_PICKAXE.getDefaultInstance();
      static final ItemStack COMPASS = Items.COMPASS.getDefaultInstance();
   }

   private WaypointVisuals() {
   }

   public static ItemStack resolveEventItem(String title) {
      if (title == null) {
         return LazyIcons.NETHER_STAR;
      }
      return switch (title) {
         case "Метеорит", "Метеоритный дождь" -> LazyIcons.FIRE_CHARGE;
         case "Мистический сундук", "Мистический груз" -> LazyIcons.ENDER_CHEST;
         case "Ценный груз", "Груз", "Контейнер" -> LazyIcons.CHEST;
         case "Аир-дроп" -> LazyIcons.SHULKER;
         case "Горящий череп" -> LazyIcons.WITHER_SKULL;
         case "Босс" -> LazyIcons.SWORD;
         case "Вулкан" -> LazyIcons.LAVA;
         case "Маяк", "Проклятый маяк", "Загадочный маяк" -> LazyIcons.BEACON;
         case "Алтарь" -> LazyIcons.ENCHANTING_TABLE;
         case "Таинственный корабль" -> LazyIcons.BOAT;
         case "Цветочная поляна" -> LazyIcons.POPPY;
         case "Опытный Тыпо" -> LazyIcons.XP_BOTTLE;
         default -> {
            String low = title.toLowerCase(Locale.ROOT);
            if (low.contains("метеор")) yield LazyIcons.FIRE_CHARGE;
            if (low.contains("сундук") || low.contains("мист")) yield LazyIcons.ENDER_CHEST;
            if (low.contains("груз") || low.contains("контейн")) yield LazyIcons.CHEST;
            if (low.contains("дроп")) yield LazyIcons.SHULKER;
            if (low.contains("череп")) yield LazyIcons.WITHER_SKULL;
            if (low.contains("босс")) yield LazyIcons.SWORD;
            if (low.contains("вулкан")) yield LazyIcons.LAVA;
            if (low.contains("маяк")) yield LazyIcons.BEACON;
            if (low.contains("алтар")) yield LazyIcons.ENCHANTING_TABLE;
            if (low.contains("корабл")) yield LazyIcons.BOAT;
            if (low.contains("цветоч") || low.contains("полян")) yield LazyIcons.POPPY;
            yield LazyIcons.NETHER_STAR;
         }
      };
   }

   public static ItemStack resolveWaypointItem(String name) {
      if (name == null || name.isBlank()) {
         return LazyIcons.COMPASS;
      }
      String n = name.toLowerCase(Locale.ROOT).replace('ё', 'е');
      if (containsAny(n, "death", "смерт", "труп", "rip", "рип")) return LazyIcons.SKELETON_SKULL;
      if (containsAny(n, "home", "house", "base", "дом", "база", "хата", "спавн", "spawn")) return LazyIcons.BED;
      if (containsAny(n, "portal", "nether", "портал", "незер", "ад")) return LazyIcons.OBSIDIAN;
      if (containsAny(n, "farm", "spawner", "xp", "фарм", "спавнер", "качалк")) return LazyIcons.XP_BOTTLE;
      if (containsAny(n, "loot", "chest", "stash", "клад", "лут", "сундук", "тайник")) return LazyIcons.CHEST;
      if (containsAny(n, "pvp", "arena", "fight", "пвп", "арена", "бой")) return LazyIcons.SWORD;
      if (containsAny(n, "end", "энд", "край", "крепост", "stronghold")) return LazyIcons.ENDER_EYE;
      if (containsAny(n, "shop", "auc", "магаз", "рынок", "аук")) return LazyIcons.EMERALD;
      if (containsAny(n, "mine", "cave", "шахт", "пещер")) return LazyIcons.PICKAXE;
      return LazyIcons.COMPASS;
   }

   public static int resolveDefaultWaypointColor(String name, int fallback) {
      if (name == null || name.isBlank()) {
         return fallback != 0 ? fallback : ColorUtil.getClientColor();
      }
      String n = name.toLowerCase(Locale.ROOT).replace('ё', 'е');
      if (containsAny(n, "death", "смерт", "труп", "rip", "рип")) return 0xFFFF5555;
      if (containsAny(n, "home", "house", "base", "дом", "база", "хата", "спавн", "spawn")) return 0xFF4ADE80;
      if (containsAny(n, "portal", "nether", "портал", "незер", "ад")) return 0xFFC084FC;
      if (containsAny(n, "farm", "spawner", "xp", "фарм", "спавнер", "качалк")) return 0xFF86EFAC;
      if (containsAny(n, "loot", "chest", "stash", "клад", "лут", "сундук", "тайник")) return 0xFFFACC15;
      if (containsAny(n, "pvp", "arena", "fight", "пвп", "арена", "бой")) return 0xFFFF6B6B;
      if (containsAny(n, "end", "энд", "край", "крепост", "stronghold")) return 0xFF2DD4BF;
      if (containsAny(n, "shop", "auc", "магаз", "рынок", "аук")) return 0xFF34D399;
      if (containsAny(n, "mine", "cave", "шахт", "пещер")) return 0xFF60A5FA;
      return fallback != 0 ? fallback : ColorUtil.getClientColor();
   }

   private static boolean containsAny(String haystack, String... needles) {
      for (String needle : needles) {
         if (haystack.contains(needle)) {
            return true;
         }
      }
      return false;
   }

   public static void drawWorldBeacon(Pose entry, Vec3 base, int color, float beamHeight, long nowMs) {
      float pulse = 0.5F + 0.5F * (float)Math.sin(nowMs * 0.0035);
      int mainCol = ColorUtil.replAlpha(color, 0.90F);
      int fadeCol = ColorUtil.multAlpha(color, 0.05F);
      int coreCol = ColorUtil.replAlpha(ColorUtil.lighter(color, 2), 0.95F);
      int ringCol = ColorUtil.multAlpha(color, 0.55F + 0.30F * pulse);

      // Vertical main beam + brighter inner core
      Render3DUtil.drawLine(entry, base, base.add(0.0, beamHeight, 0.0), mainCol, fadeCol, 2.2F, false);
      Render3DUtil.drawLine(entry, base.add(0.0, 0.05, 0.0), base.add(0.0, beamHeight * 0.55F, 0.0), coreCol, ColorUtil.multAlpha(color, 0.12F), 1.3F, false);

      // Pulsing 16-segment ground ring
      int segs = 16;
      double ringR = 0.72 + 0.08 * pulse;
      double ringY = base.y + 0.08;
      for (int i = 0; i < segs; i++) {
         double a0 = (Math.PI * 2.0) * i / segs;
         double a1 = (Math.PI * 2.0) * (i + 1) / segs;
         Vec3 p0 = new Vec3(base.x + Math.cos(a0) * ringR, ringY, base.z + Math.sin(a0) * ringR);
         Vec3 p1 = new Vec3(base.x + Math.cos(a1) * ringR, ringY, base.z + Math.sin(a1) * ringR);
         Render3DUtil.drawLine(entry, p0, p1, ringCol, ringCol, 1.6F, false);
      }

      // Gently rotating & bobbing octahedral crystal
      Vec3 center = base.add(0.0, 1.9 + 0.28 * pulse, 0.0);
      Vec3 top = center.add(0.0, 0.68, 0.0);
      Vec3 bot = center.add(0.0, -0.68, 0.0);
      double spin = nowMs * 0.0014;
      double r = 0.50;
      Vec3[] eq = new Vec3[4];
      for (int i = 0; i < 4; i++) {
         double a = spin + i * (Math.PI * 0.5);
         eq[i] = center.add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
      }
      for (int i = 0; i < 4; i++) {
         Vec3 curr = eq[i];
         Vec3 next = eq[(i + 1) & 3];
         Render3DUtil.drawLine(entry, curr, top, coreCol, coreCol, 1.5F, false);
         Render3DUtil.drawLine(entry, curr, bot, mainCol, mainCol, 1.5F, false);
         Render3DUtil.drawLine(entry, curr, next, coreCol, coreCol, 1.3F, false);
      }
   }

   public static float measureCardWidth(String title, String badgeText, String subline) {
      FontRenderer titleFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      FontRenderer badgeFont = Fonts.getSize(9, Fonts.Type.INTER_BOLD);
      FontRenderer subFont = Fonts.getSize(10, Fonts.Type.INTER_DEFAULT);
      float topW = titleFont.getStringWidth(title == null ? "" : title);
      if (badgeText != null && !badgeText.isEmpty()) {
         topW += 6.0F + badgeFont.getStringWidth(badgeText) + 8.0F;
      }
      float botW = subFont.getStringWidth(subline == null ? "" : subline);
      return Math.max(82.0F, Math.max(topW, botW) + 39.0F);
   }

   public static void drawMarkerCard(
      GuiGraphics context,
      float x,
      float y,
      float w,
      float h,
      int accentColor,
      ItemStack itemIcon,
      String title,
      String badgeText,
      String subline,
      int sublineColor,
      float progressRatio,
      boolean offScreen,
      float offScreenAngleRad,
      boolean drawBottomPin
   ) {
      Matrix3x2fStack matrix = context.pose();
      int bg = ModernHudStyle.active() ? (ModernHudStyle.isDark() ? 0xDE0E0E16 : 0xDEFFFFFF) : 0xE40C0F18;
      int border = ColorUtil.multAlpha(accentColor, 0.58F);

      // Card body
      rectangle.render(
         ShapeProperties.create(matrix, x, y, w, h)
            .round(6.5F)
            .thickness(0.8F)
            .outlineColor(border)
            .color(bg)
            .build()
      );

      // Soft left vertical accent bar
      rectangle.render(
         ShapeProperties.create(matrix, x + 2.0F, y + 4.0F, 2.2F, Math.max(4.0F, h - 8.0F))
            .round(1.1F)
            .color(ColorUtil.replAlpha(accentColor, 0.92F))
            .build()
      );

      // Rounded tinted icon tile
      float iconBox = 20.0F;
      float iconX = x + 6.5F;
      float iconY = y + (h - iconBox) * 0.5F;
      rectangle.render(
         ShapeProperties.create(matrix, iconX, iconY, iconBox, iconBox)
            .round(5.0F)
            .thickness(0.65F)
            .outlineColor(ColorUtil.multAlpha(accentColor, 0.45F))
            .color(ColorUtil.multAlpha(accentColor, 0.22F))
            .build()
      );

      if (itemIcon != null && !itemIcon.isEmpty()) {
         matrix.pushMatrix();
         matrix.translate(iconX + 2.4F, iconY + 2.4F);
         matrix.scale(0.95F, 0.95F);
         context.renderItem(itemIcon, 0, 0);
         matrix.popMatrix();
      }

      float tx = x + 31.0F;
      float right = x + w - 7.0F;
      FontRenderer titleFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      FontRenderer badgeFont = Fonts.getSize(9, Fonts.Type.INTER_BOLD);
      FontRenderer subFont = Fonts.getSize(10, Fonts.Type.INTER_DEFAULT);

      float titleMaxW = Math.max(20.0F, right - tx);
      if (badgeText != null && !badgeText.isEmpty()) {
         float bw = badgeFont.getStringWidth(badgeText) + 8.0F;
         float bh = 10.5F;
         float bx = right - bw;
         float by = y + 4.5F;
         rectangle.render(
            ShapeProperties.create(matrix, bx, by, bw, bh)
               .round(3.5F)
               .color(ColorUtil.multAlpha(accentColor, 0.22F))
               .build()
         );
         badgeFont.drawCenteredInRow(matrix, badgeText, bx, by, bw, bh, ColorUtil.replAlpha(ColorUtil.lighter(accentColor, 2), 0.98F));
         titleMaxW = Math.max(16.0F, bx - tx - 4.0F);
      }

      titleFont.drawStringWithScroll(matrix, title == null ? "" : title, tx, y + 5.0F, titleMaxW, 0xFFF5F7FB);
      subFont.drawStringWithScroll(matrix, subline == null ? "" : subline, tx, y + h - 13.5F, Math.max(20.0F, right - tx), sublineColor);

      if (progressRatio >= 0.0F) {
         float clamped = Math.max(0.0F, Math.min(1.0F, progressRatio));
         float barX = x + 6.5F;
         float barW = Math.max(8.0F, w - 13.0F);
         float barY = y + h - 2.6F;
         rectangle.render(ShapeProperties.create(matrix, barX, barY, barW, 1.5F).round(0.75F).color(0x24FFFFFF).build());
         if (clamped > 0.01F) {
            rectangle.render(ShapeProperties.create(matrix, barX, barY, Math.max(1.5F, barW * clamped), 1.5F).round(0.75F).color(accentColor).build());
         }
      }

      if (drawBottomPin && !offScreen) {
         float px = x + w * 0.5F;
         float py = y + h + 3.0F;
         rectangle.render(ShapeProperties.create(matrix, px - 3.5F, py - 3.5F, 7.0F, 7.0F).round(3.5F).color(ColorUtil.multAlpha(accentColor, 0.28F)).build());
         rectangle.render(ShapeProperties.create(matrix, px - 2.0F, py - 2.0F, 4.0F, 4.0F).round(2.0F).color(ColorUtil.replAlpha(accentColor, 0.98F)).build());
      }

      if (offScreen) {
         float arrowSize = 10.0F;
         float sw = mc.getWindow().getGuiScaledWidth();
         float ax = x + w + 8.0F <= sw - 2.0F ? x + w + 6.5F : x - 6.5F;
         if (Math.sin(offScreenAngleRad) < 0.0F && x - 8.0F >= 2.0F) {
            ax = x - 6.5F;
         }
         float ay = y + h * 0.5F;
         matrix.pushMatrix();
         matrix.translate(ax, ay);
         matrix.rotate(offScreenAngleRad);
         HudStyleRenderer.drawIcon(matrix, ARROW_TEX, -arrowSize * 0.5F, -arrowSize * 0.5F, arrowSize, arrowSize, ColorUtil.replAlpha(accentColor, 0.96F));
         matrix.popMatrix();
      }
   }
}
