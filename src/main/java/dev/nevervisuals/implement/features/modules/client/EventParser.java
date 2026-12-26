package dev.nevervisuals.implement.features.modules.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Accept both single announcements and numbered event lists split across packets. */
public final class EventParser {
   public record Point(String title, int x, Integer y, int z, int color, long phaseEnd, boolean removal) {}
   private record Kind(String title, int color, Pattern pattern) {
      Kind(String name, int color, String pattern) {
         this(name, color, Pattern.compile(pattern, Pattern.UNICODE_CHARACTER_CLASS));
      }
   }
   private static final List<Kind> TYPES = List.of(
      new Kind("Горящий череп", 0xFFFF765B, "горящ\\S* череп"),
      new Kind("Метеоритный дождь", 0xFFFF9959, "метеор\\S* дожд|meteor shower"),
      new Kind("Метеорит", 0xFFFF785F, "метеорит|meteor"),
      new Kind("Мистический сундук", 0xFFC598FF, "мистич\\S* сундук|mystic chest"),
      new Kind("Мистический груз", 0xFFB199FF, "мистич\\S* груз"),
      new Kind("Ценный груз", 0xFFFFC567, "ценн\\S* груз"),
      new Kind("Аир-дроп", 0xFFFFC357, "а[ий]р[ -]?дроп|эйр[ -]?дроп|air[ -]?drop"),
      new Kind("Загадочный маяк", 0xFF75DFFF, "загадоч\\S* маяк"),
      new Kind("Проклятый маяк", 0xFF9A90FF, "проклят\\S* маяк"),
      new Kind("Маяк", 0xFF8DB7FF, "маяк|beacon"),
      new Kind("Алтарь", 0xFFBB95FF, "алтар|altar"),
      new Kind("Таинственный корабль", 0xFF57D5ED, "таинствен\\S* корабл"),
      new Kind("Цветочная поляна", 0xFFFF99CF, "цветоч\\S* полян"),
      new Kind("Опытный Тыпо", 0xFF86F0AD, "опытн\\S* тыпо"),
      new Kind("Контейнер", 0xFF76DDBC, "контейнер"),
      new Kind("Вулкан", 0xFFFF614D, "вулкан|volcano"),
      new Kind("Босс", 0xFFFF7798, "босс|\\bboss\\b"),
      new Kind("Груз", 0xFFFFC567, "\\bгруз\\b"),
      new Kind("Ивент", 0xFF8ABFFF, "\\b(?:ивент|событие|event)\\b")
   );
   private static final Pattern BANNER = Pattern.compile("^▍\\s*([\\p{L}][\\p{L} '-]{2,34})$");
   private static final Pattern NUMBERED = Pattern.compile("^\\s*\\[\\d{1,3}]\\s*([^:\\n]{2,40}):");
   private static final Pattern PREFIX = Pattern.compile("коорд(?:инат[а-я]*)?|coordinates?|coords?|позиция|локация|location");
   private static final String N = "([+-]?\\d{1,8})";
   private static final String SEP = "[,;\\s]+";
   private static final Pattern AXES = Pattern.compile("(?<!\\p{L})[xх]\\s*[:=]?\\s*" + N + SEP
      + "(?:[yу]\\s*[:=]?\\s*" + N + SEP + ")?z\\s*[:=]?\\s*" + N + "(?![\\d.])");
   private static final Pattern PLAIN = Pattern.compile("(?<![\\d.:+\\-])" + N + SEP + N + "(?:" + SEP + N + ")?(?![\\d.:]|\\s*(?:сек|мин|час|sec|min|%))");
   private static final Pattern DURATION = Pattern.compile("(?U)(\\d{1,5})\\s*(мин|сек|min|sec|[msс])\\p{L}*\\b");
   private static final Pattern CLOCK = Pattern.compile("(?<![\\d:])(?:(\\d{1,2}):)?(\\d{1,2}):([0-5]\\d)(?![\\d:])");
   private static final Pattern CUSTOM = Pattern.compile("(?iu)^\\[?(?:ивент|событие|event)\\]?\\s*(?:[:»]|-)\\s*([\\p{L}][\\p{L} '-]{1,34}?)(?=\\s*(?:$|[\\[(|:]|коорд|coord|location|[xх]\\s*[:=]))");
   private Kind pending;
   private long until, phaseEnd;
   private boolean removal, listing;

   public void clear() {
      pending = null;
      until = phaseEnd = 0;
      removal = listing = false;
   }

   public List<Point> accept(String raw, long now) {
      List<Point> out = new ArrayList<>();
      if (now > until) clear();
      for (String line : raw.replaceAll("§.", "").replace('−','-').replace('\u00a0',' ')
            .replace('–','-').replace("\\n","\n").split("\\R")) {
         String text = line.strip().replaceAll("\\s+", " ");
         String s = text.toLowerCase(Locale.ROOT);
         if (s.isEmpty() || s.startsWith("<") || s.contains(" -> ") || s.contains(" » ") && !s.contains("статус") && !PREFIX.matcher(s).find() && !s.matches("^\\[?(ивент|событие|event)]? » .*")) continue;
         if (s.matches("\\[?(ивенты|events|события)]?:?")) {
            clear();
            listing = true;
            until = now + 5000;
            continue;
         }
         if (s.contains("до следующего") || s.contains("завершен") || s.contains("завершён")) {
            clear();
            continue;
         }
         Matcher numbered = NUMBERED.matcher(text);
         boolean header = numbered.find();
         Matcher prefix = PREFIX.matcher(s);
         boolean coords = prefix.find();
         Kind kind = null;
         if (!s.contains("статус") || coords) {
            for (Kind type : TYPES) {
               if (type.pattern.matcher(s).find()) { kind = type; break; }
            }
         }
         Matcher custom = CUSTOM.matcher(text);
         if (kind != null && kind.title.equals("Ивент") && custom.find() && !PREFIX.matcher(custom.group(1)).find())
            kind = new Kind(custom.group(1).strip(), 0xFF8ABFFF, "(?!)");
         if (header && listing && (kind == null || kind.title.equals("Ивент")))
            kind = new Kind(numbered.group(1).strip(), 0xFF88CCFF, "(?!)");
         Matcher banner = BANNER.matcher(text);
         if (kind == null && !coords && banner.matches())
            kind = new Kind(banner.group(1), 0xFF8FCAFF, "(?!)");
         if (header && kind == null) pending = null;
         if (kind != null) {
            pending = kind;
            until = now + 5000;
            phaseEnd = 0;
            removal = false;
         }
         if (pending == null) continue;
         if (s.contains("статус") || s.contains("осталось") || s.contains("через") || s.contains("удаления") || s.contains("исчезновения") || s.contains("remaining") || s.contains("expires") || s.contains("открытия")) {
            Matcher timer = DURATION.matcher(s);
            long seconds = 0;
            while (timer.find()) seconds += Long.parseLong(timer.group(1)) * (timer.group(2).startsWith("м") || timer.group(2).startsWith("m") ? 60 : 1);
            Matcher clock = CLOCK.matcher(s);
            if (seconds == 0 && clock.find()) {
               seconds = Long.parseLong(clock.group(2)) * 60 + Long.parseLong(clock.group(3));
               if (clock.group(1) != null) seconds += Long.parseLong(clock.group(1)) * 3600;
            }
            if (seconds > 0) {
               phaseEnd = now + seconds * 1000;
               removal = s.contains("удаления") || s.contains("исчезновения") || s.contains("expires");
            }
         }
         String part = coords ? s.substring(prefix.end()) : s;
         Matcher axes = AXES.matcher(part);
         boolean named = axes.find();
         if (!named && !coords && kind == null && !part.matches("[|▍> ]*[\\[(]?[+\\-\\d ,;]+[\\])]?" )) continue;
         Matcher m = named ? axes : PLAIN.matcher(part);
         if (!named && !m.find()) continue;
         int x = Integer.parseInt(m.group(1));
         boolean triple = m.group(3) != null;
         Integer y = (named ? m.group(2) != null : triple) ? Integer.valueOf(m.group(2)) : null;
         int z = Integer.parseInt(m.group(triple ? 3 : 2));
         if (Math.abs(x) < 30000000 && Math.abs(z) < 30000000 && (y == null || y >= -64 && y <= 320))
            out.add(new Point(pending.title, x, y, z, pending.color, phaseEnd, removal));
         pending = null;
      }
      return out;
   }
}
