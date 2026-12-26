package dev.nevervisuals.implement.features.modules.visuals.stylehub;

import java.util.List;
import java.util.Locale;
import net.minecraft.resources.Identifier;

public final class StyleHubCatalog {
   public static final int DIAMOND_ARMOR_COUNT = 22;
   public static final int NETHERITE_ARMOR_COUNT = 29;

   public static final String[] SWORDS = {
      "purple pirate (1)", "не огрызок 1", "Violet Blade", "Amethyst Blade", "Illusion Blade", "Shadow Blade", "M9 Knife", "Classic 1.16 Sword", "1", "1", "10", "11", "12", "13", "14", "15", "16 (1)", "16", "17 (1)", "17", "18 (1)", "18", "19", "2", "2", "20", "21", "22 (1)", "23", "24", "25", "26", "27", "28", "3", "4", "4", "5", "5", "6", "6", "7", "7", "8", "8", "9", "9", "amethyst sword", "Dark Baton", "Never Sword 1", "Never Sword 2", "Classic Blade", "sword 1 (1)", "sword 1", "sword 11", "sword 2", "sword 23", "sword 4", "sword 5", "sword 6", "sword20", "Crystal Sword", "lollypop", "kosa v1.0 (64x64)", "Never Sword 3", "White Baton", "катана", "острая палка", "Never Sword 4", "Never Sword 5", "Minimal Sword 1", "Minimal Sword 2", "Minimal Sword 3", "Minimal Sword 4", "red volume sword 1.21+"
   };
   public static final String[] MACES = {
      "Angel Wings", "Halloween", "Dark Cleaver", "Soul Devourer", "Anvil on a Stick", "bMace", "Bylava", "Candy Cane", "Demon Mace", "fMace", "gMace", "Half-Life Crowbar", "Heavy Greatsword", "Lollipop", "Bonk", "Marvel", "Mayhem", "Nokia", "Open Me", "Open", "Recolor", "Right Orbit", "Scythe", "Death Scythe I", "Death Scythe II", "Unpack Me", "Warden", "Black Mace", "Открой меня I", "Открой меня II", "Creeper", "Pufferfish"
   };
   public static final String[] APPLES = {
      "Brood Charka", "Blue Web Apple", "Cyan Web Apple", "Gold Web Apple", "Green Web Apple", "Ice Web Apple", "Lime Web Apple", "Orange Web Apple", "Pink Web Apple", "Purple Web Apple", "Shadow Web Apple", "Charki Otkysanie Def", "Neon Charka", "Fruit Charks", "Open Me (6)", "Black Charka", "Blue Charka", "Golyboi Charka", "Orange Charka", "Pink Charka", "Purple Charka", "Red Charka", "White Charka", "Yellow Charka", "Unzip", "Fanta Charka", "Tikcharka4", "Tikcharka5", "Tikcharka6", "Tikcharka1", "Tikcharka2", "Tikcharka3", "Открой Меня", "Тут Чарка (2)", "Чарки Внутри (1)"
   };
   public static final String[] INVENTORIES = {
      "#1", "#2", "#3", "#4", "#5", "#6", "#7", "#8", "#9", "#10", "#11", "#12", "#13", "#14", "#15", "#16", "#17", "#18", "#19", "#20", "#21", "#22", "#23", "#24", "#25", "#26", "#27", "#28", "#29", "#30", "#31", "#32", "#33", "#34", "#35", "#36", "#37", "#38", "#39", "#40", "#41", "#42", "#43", "#44", "#45", "#46", "#47", "#48", "#49", "#50", "#51", "A1", "A2", "A3", "A4", "A7", "A8", "A9", "Q1", "Q2", "Q3", "B1", "B2"
   };
   public static final int[] INV_FRAMES = {6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 3, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6};
   public static final int[] INV_TIMES = {7, 4, 6, 16, 8, 5, 7, 4, 13, 8, 13, 4, 7, 7, 3, 7, 9, 3, 15, 5, 12, 5, 9, 8, 5, 4, 14, 13, 7, 3, 8, 6, 8, 4, 6, 7, 4, 3, 11, 2, 4, 7, 7, 12, 10, 4, 6, 14, 7, 7, 12, 3, 4, 5, 7, 11, 26, 7, 16, 12, 8, 4, 5};

   public static final String[] CLICK_SOUNDS = {
      "Box", "Tech Select", "16 Bit", "Betta", "Better", "Creamy", "Dracula", "Legacy", "Menu", "MinClick 1", "MinClick 2", "Nicer", "Splatoon", "Stone", "Smash Bros", "Undertale", "Без звука"
   };
   public static final String[] GLOW_MODES = {
      "Чистый контур", "Отключить", "No Vision", "V.A.T.S.", "Свечение", "Заливка", "Тонкая обводка", "Полная обводка", "Радуга"
   };

   public record SkyEntry(int id, String name, Identifier preview) {}
   public static final List<SkyEntry> SKIES = List.of(
      new SkyEntry(1, "Небо 1.5", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/1.png")),
      new SkyEntry(3, "Небо 2.5", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/3.png")),
      new SkyEntry(4, "Небо 3", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/4.png")),
      new SkyEntry(5, "Небо 3.5", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/5.png")),
      new SkyEntry(13, "Небо 10.5", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/13.png")),
      new SkyEntry(17, "Небо 12.5", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/17.png")),
      new SkyEntry(19, "Небо 13.5", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/19.png")),
      new SkyEntry(21, "Небо 14.5", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/21.png")),
      new SkyEntry(22, "Небо 15", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/22.png")),
      new SkyEntry(23, "Небо 15.5", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/23.png")),
      new SkyEntry(28, "Небо 20", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/28.png")),
      new SkyEntry(29, "Небо 20.5", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/29.png")),
      new SkyEntry(31, "Небо 21.5", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/31.png")),
      new SkyEntry(37, "Небо 24.5", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/37.png")),
      new SkyEntry(40, "Небо 26", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/40.png")),
      new SkyEntry(41, "Небо 26.5", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/41.png")),
      new SkyEntry(45, "Небо 28.5", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/45.png")),
      new SkyEntry(46, "Небо 29", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/46.png")),
      new SkyEntry(47, "Небо 29.5", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/47.png")),
      new SkyEntry(50, "Небо 31", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/50.png")),
      new SkyEntry(51, "Небо 31.5", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/51.png")),
      new SkyEntry(54, "Небо 33", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/54.png")),
      new SkyEntry(56, "Небо 53", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/56.png")),
      new SkyEntry(60, "Serene Sky", Identifier.fromNamespaceAndPath("stylehub", "textures/sky/60.png"))
   );

   public enum TalismanType {
      KRUSHITEL("krushitel", "Крушитель", 6, 0xFFE53935, "крушител"),
      KARATEL("karatel", "Каратель", 7, 0xFFAB47BC, "карател"),
      YAROST("yarost", "Ярость", 5, 0xFFFFCA28, "ярост"),
      RAZDORA("razdora", "Раздора", 4, 0xFF26C6DA, "раздор"),
      VIHRYA("vihrya", "Вихря", 2, 0xFF3F51B5, "вихр"),
      DEMONA("demona", "Демона", 3, 0xFFB01C62, "демон"),
      TIRANA("tirana", "Тирана", 8, 0xFF43A047, "тиран"),
      MRAKA("mraka", "Мрака", 1, 0xFFB8C4CE, "мрак");
      public final String id, displayName, stem;
      public final int cmd, accent;
      TalismanType(String id, String displayName, int cmd, int accent, String stem) {
         this.id = id; this.displayName = displayName; this.cmd = cmd; this.accent = accent; this.stem = stem;
      }
      public static TalismanType fromCmd(int cmd) {
         for (TalismanType t : values()) if (t.cmd == cmd) return t;
         return null;
      }
      public static TalismanType fromName(String normalized) {
         for (TalismanType t : values()) if (normalized.contains(t.stem)) return t;
         return null;
      }
   }

   public enum SphereType {
      CHAOS("chaos", "Хаоса", "хаос искажает", "хаос"),
      GIDRA("gidra", "Гидры", "живучесть темных глубин", "гидр"),
      TITAN("titan", "Титана", "мощь титанов", "титан"),
      ARES("ares", "Ареса", "дух ареса", "арес"),
      BESTIA("bestia", "Бестии", "звериная дикая мощь", "бести"),
      IKAR("ikar", "Икара", "волю икара", "икар"),
      SATIR("satir", "Сатира", "сатира звучит", "сатир"),
      ERID("erid", "Эрида", "холод эриды", "эрид");
      public final String id, displayName, loreKey, stem;
      SphereType(String id, String displayName, String loreKey, String stem) {
         this.id = id; this.displayName = displayName; this.loreKey = loreKey; this.stem = stem;
      }
      public static SphereType fromName(String n) {
         for (SphereType s : values()) if (n.contains(s.stem)) return s;
         if (n.contains("афин") || n.contains("андромед")) return CHAOS;
         if (n.contains("осирис") || n.contains("иасо")) return GIDRA;
         if (n.contains("магм")) return TITAN;
         if (n.contains("пандор") || n.contains("панаке")) return ARES;
         if (n.contains("астре") || n.contains("теург")) return BESTIA;
         if (n.contains("химер") || n.contains("соран")) return IKAR;
         if (n.contains("аполлон") || n.contains("филон")) return SATIR;
         if (n.contains("сфер") && n.contains("зелен")) return ERID;
         return null;
      }
      public static SphereType fromLore(String n) {
         for (SphereType s : values()) if (n.contains(s.loreKey)) return s;
         return null;
      }
   }

   public record StyleChoice(String id, String name) {}
   public static final List<StyleChoice> TALISMAN_STYLES = List.of(
      new StyleChoice("bright", "Яркий"),
      new StyleChoice("dark", "Тёмный"),
      new StyleChoice("lux", "Люкс"),
      new StyleChoice("archive", "Архив"),
      new StyleChoice("iku", "Ику"),
      new StyleChoice("light", "Светлый"),
      new StyleChoice("wave", "Волна"),
      new StyleChoice("fly", "Флай"),
      new StyleChoice("grey", "Серый"),
      new StyleChoice("hat", "Шапка"),
      new StyleChoice("temniy", "Тёмный"),
      new StyleChoice("indication", "Зима"),
      new StyleChoice("prizrak", "Призрак"),
      new StyleChoice("gold", "Золотой"),
      new StyleChoice("ghost", "Призрак"),
      new StyleChoice("demon", "Демон"),
      new StyleChoice("halloween", "Хэллоуин"),
      new StyleChoice("netherite", "Незерит"),
      new StyleChoice("anonymous", "Маска"),
      new StyleChoice("spiderman", "Человек-паук"),
      new StyleChoice("creeper", "Крипер"),
      new StyleChoice("new_year", "Санта"),
      new StyleChoice("pumpkin", "Тыква"),
      new StyleChoice("gingerbread", "Пряник"),
      new StyleChoice("snowglobe", "Снежный шар"),
      new StyleChoice("rift", "Разлом"),
      new StyleChoice("moon", "Луна"),
      new StyleChoice("candle", "Свеча"),
      new StyleChoice("nether_star", "Звезда Незера"),
      new StyleChoice("heart", "Сердце"),
      new StyleChoice("veriti", "Смайл"),
      new StyleChoice("ruby", "Рубин"),
      new StyleChoice("poppy", "Мак"),
      new StyleChoice("allium", "Лук-батун"),
      new StyleChoice("technoblade", "Техноблейд"),
      new StyleChoice("neon", "Неон"),
      new StyleChoice("frost", "Глянец"),
      new StyleChoice("fade", "Градиент"),
      new StyleChoice("cola", "Газява"),
      new StyleChoice("kirieshki", "Кирики"),
      new StyleChoice("tiktok", "ТикТок"),
      new StyleChoice("chatgpt", "ChatGPT"),
      new StyleChoice("king", "Король"),
      new StyleChoice("angel", "Ангел"),
      new StyleChoice("cyber", "Глитч"),
      new StyleChoice("rank", "Цифры"),
      new StyleChoice("flame", "Огонёк"),
      new StyleChoice("crown", "Корона"),
      new StyleChoice("custom", "Свой")
   );

   public static final List<StyleChoice> SPHERE_STYLES = List.of(
      new StyleChoice("old", "Old FunTime"),
      new StyleChoice("ft_classic", "FT Classic"),
      new StyleChoice("pearl", "Перл"),
      new StyleChoice("almaz", "Алмаз"),
      new StyleChoice("vulkan", "Вулкан"),
      new StyleChoice("orb", "Орб"),
      new StyleChoice("smerch", "Смерч"),
      new StyleChoice("aurora", "Аврора"),
      new StyleChoice("prism", "Призма"),
      new StyleChoice("eye", "Око"),
      new StyleChoice("pumpkin", "pumpkin"),
      new StyleChoice("pripyatstviya", "Припятствия"),
      new StyleChoice("pokoya", "Покоя"),
      new StyleChoice("cerberus", "Цербера"),
      new StyleChoice("mythical", "Мифическая"),
      new StyleChoice("flesh", "Флеша"),
      new StyleChoice("legendary", "Легендарная"),
      new StyleChoice("epic", "Эпическая"),
      new StyleChoice("rare", "Редкая"),
      new StyleChoice("fragment", "Осколок сферы")
   );

   public static String talismanModelPath(String styleId, TalismanType type) {
      return styleId + "_" + type.cmd;
   }

   public static String sphereModelPath(String styleId, SphereType type) {
      if (styleId == null || styleId.isEmpty() || type == null) return null;
      return switch (styleId) {
         case "old", "pearl", "almaz", "vulkan", "orb", "smerch", "aurora", "prism", "eye" -> "sphere_" + styleId + "_" + type.id;
         case "ft_classic" -> switch (type) {
            case CHAOS -> "sphere_afiny";
            case GIDRA -> "sphere_osirisa";
            case TITAN -> "sphere_magma";
            case ARES -> "sphere_pandory";
            case BESTIA -> "sphere_astreya";
            case IKAR -> "sphere_himery";
            case SATIR -> "sphere_apollona";
            case ERID -> "sphere_himery";
         };
         default -> "sphere_" + styleId;
      };
   }

   public static String normalize(String raw) {
      if (raw == null) return "";
      return raw.replaceAll("(?i)§[0-9a-fk-orx]", "").toLowerCase(Locale.ROOT).replace("ё", "е").trim();
   }

   private StyleHubCatalog() {}
}
