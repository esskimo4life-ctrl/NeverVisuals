package dev.nevervisuals.api.event.events.render;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Generated;
import dev.nevervisuals.api.event.events.Event;

public class TextFactoryEvent implements Event {
   private static final Map<String, Pattern> PATTERN_CACHE = new ConcurrentHashMap<>();
   private String text;

   public void replaceText(String protect, String replaced) {
      if (this.text != null && !this.text.isEmpty() && protect != null && !protect.isEmpty() && replaced != null) {
         if (this.text.equalsIgnoreCase(protect)) {
            this.text = replaced;
         } else {
            Pattern compiledPattern = PATTERN_CACHE.computeIfAbsent(
               protect,
               p -> Pattern.compile("(?i)(?:(?<=§[0-9a-fk-or])|(?<![A-Za-z0-9_]))" + Pattern.quote(p) + "(?![A-Za-z0-9_])")
            );
            this.text = compiledPattern.matcher(this.text).replaceAll(Matcher.quoteReplacement(replaced));
            this.text = this.text.replaceAll("(?i)⏏" + Pattern.quote(protect), Matcher.quoteReplacement("⏏" + replaced));
            this.text = this.text.replaceAll("(?i)" + Pattern.quote(protect) + "§", Matcher.quoteReplacement(replaced + "§"));
         }
      }
   }

   @Generated
   public void setText(String text) {
      this.text = text;
   }

   @Generated
   public String getText() {
      return this.text;
   }

   @Generated
   public TextFactoryEvent(String text) {
      this.text = text;
   }
}
