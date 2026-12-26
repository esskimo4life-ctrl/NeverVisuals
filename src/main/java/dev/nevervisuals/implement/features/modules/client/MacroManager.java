package dev.nevervisuals.implement.features.modules.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.lwjgl.glfw.GLFW;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.base.util.other.Instance;

public class MacroManager extends Module {
   private static final List<MacroEntry> MACROS = new ArrayList<>();

   public static MacroManager getInstance() {
      return Instance.get(MacroManager.class);
   }

   public MacroManager() {
      super("module.macromanager.name", ModuleCategory.CLIENT, false, false);
      this.setup();
   }

   public static void addMacro(String name, int keyCode, String message) {
      MACROS.removeIf(m -> m.name.equalsIgnoreCase(name));
      MACROS.add(new MacroEntry(name, keyCode, message));
   }

   public static boolean removeMacro(String name) {
      return MACROS.removeIf(m -> m.name.equalsIgnoreCase(name));
   }

   public static List<MacroEntry> listMacros() {
      return Collections.unmodifiableList(MACROS);
   }

   public static int parseKey(String raw) {
      if (raw == null || raw.isEmpty()) {
         return -1;
      }
      String k = raw.trim().toUpperCase(Locale.ROOT);
      if (k.equals("NONE") || k.equals("OFF")) {
         return -1;
      }
      if (k.length() == 1) {
         char c = k.charAt(0);
         if (c >= 'A' && c <= 'Z') {
            return GLFW.GLFW_KEY_A + (c - 'A');
         }
         if (c >= '0' && c <= '9') {
            return GLFW.GLFW_KEY_0 + (c - '0');
         }
      }
      if (k.startsWith("F")) {
         try {
            int f = Integer.parseInt(k.substring(1));
            if (f >= 1 && f <= 12) {
               return GLFW.GLFW_KEY_F1 + (f - 1);
            }
         } catch (NumberFormatException ignored) {
         }
      }
      return switch (k) {
         case "SPACE" -> GLFW.GLFW_KEY_SPACE;
         case "LSHIFT", "SHIFT" -> GLFW.GLFW_KEY_LEFT_SHIFT;
         case "RSHIFT" -> GLFW.GLFW_KEY_RIGHT_SHIFT;
         case "LCTRL", "CTRL" -> GLFW.GLFW_KEY_LEFT_CONTROL;
         case "LALT", "ALT" -> GLFW.GLFW_KEY_LEFT_ALT;
         case "TAB" -> GLFW.GLFW_KEY_TAB;
         case "ENTER" -> GLFW.GLFW_KEY_ENTER;
         case "X" -> GLFW.GLFW_KEY_X;
         default -> -1;
      };
   }

   @EventHandler
   public void onKey(KeyEvent event) {
      if (mc.player == null || mc.getConnection() == null || mc.screen != null) {
         return;
      }
      for (MacroEntry macro : MACROS) {
         if (macro.keyCode != -1 && event.isKeyDown(macro.keyCode)) {
            if (macro.message.startsWith("/")) {
               mc.getConnection().sendCommand(macro.message.substring(1));
            } else {
               mc.getConnection().sendChat(macro.message);
            }
         }
      }
   }

   public record MacroEntry(String name, int keyCode, String message) {
   }
}
