package dev.nevervisuals.implement.features.modules.client;

import java.io.File;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.chat.SendChatMessageEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.ModuleProvider;
import dev.nevervisuals.api.feature.module.setting.implement.TextSetting;
import dev.nevervisuals.api.repository.config.ConfigManager;
import dev.nevervisuals.api.repository.friend.Friend;
import dev.nevervisuals.api.repository.friend.FriendUtils;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.core.Main;
import dev.nevervisuals.implement.features.modules.cosmetics.FakePlayer;
import dev.nevervisuals.implement.features.modules.visuals.HandTweaks;
import dev.nevervisuals.implement.features.modules.world.Gps;

public class CommandSystem extends Module {
   private final TextSetting prefix = new TextSetting("setting.commands.prefix.name", "setting.commands.prefix.desc")
      .setText(".")
      .setMax(3);

   public static CommandSystem getInstance() {
      return Instance.get(CommandSystem.class);
   }

   public CommandSystem() {
      super("module.commandsystem.name", ModuleCategory.CLIENT, false, false);
      this.setup(this.prefix);
   }

   @EventHandler
   public void onChatSend(SendChatMessageEvent event) {
      String msg = event.getMessage();
      String pfx = this.prefix.getText();
      if (pfx == null || pfx.isEmpty()) {
         pfx = ".";
      }
      if (msg == null || !msg.startsWith(pfx)) {
         return;
      }

      event.cancel();
      String body = msg.substring(pfx.length()).trim();
      if (body.isEmpty()) {
         this.sendHelp(pfx);
         return;
      }

      String[] parts = body.split("\\s+");
      String cmd = parts[0].toLowerCase(Locale.ROOT);
      switch (cmd) {
         case "help" -> this.sendHelp(pfx);
         case "prefix" -> this.handlePrefix(parts);
         case "bind" -> this.handleBind(parts, pfx);
         case "cfg", "config" -> this.handleConfig(parts, pfx);
         case "friend" -> this.handleFriend(parts, pfx);
         case "gps" -> this.handleGps(parts, pfx);
         case "macro" -> this.handleMacro(parts, body, pfx);
         case "viewmodel" -> this.handleViewmodel(parts, pfx);
         case "customname" -> this.handleCustomName(parts, body, pfx);
         case "fakeplayer" -> this.handleFakePlayer();
         case "alt", "account" -> this.handleAlt(parts, pfx);
         case "party" -> this.handleParty(parts, pfx);
         default -> this.reply("§cНеизвестная команда. Напиши §e" + pfx + "help");
      }
   }

   private void sendHelp(String p) {
      this.reply("§bКоманды NeverVisuals:");
      this.reply("§7" + p + "bind <модуль> <клавиша|none> §8| §7" + p + "cfg <save|load|list> [имя]");
      this.reply("§7" + p + "friend <add|del|list> [ник] §8| §7" + p + "gps <x [y] z | add <имя> [x y z] | del <имя> | list | clear>");
      this.reply("§7" + p + "macro <add|del|list> §8| §7" + p + "party <create|add|del|list|ping|leave|disband> [арг]");
      this.reply("§7" + p + "customname <ник> §8| §7" + p + "fakeplayer §8| §7" + p + "alt <login|del|list> [ник] §8| §7" + p + "prefix <символ>");
   }

   private void handlePrefix(String[] parts) {
      if (parts.length < 2 || parts[1].isEmpty()) {
         this.reply("§eТекущий префикс: §f" + this.prefix.getText());
         return;
      }
      this.prefix.setText(parts[1].substring(0, Math.min(3, parts[1].length())));
      this.reply("§aПрефикс обновлён: §f" + this.prefix.getText());
   }

   private void handleBind(String[] parts, String p) {
      if (parts.length < 3) {
         this.reply("§eИспользование: §f" + p + "bind <модуль> <клавиша|none>");
         return;
      }
      Module target = this.findModule(parts[1]);
      if (target == null) {
         this.reply("§cМодуль не найден: §f" + parts[1]);
         return;
      }
      int key = MacroManager.parseKey(parts[2]);
      if (key == -1 && !parts[2].equalsIgnoreCase("none") && !parts[2].equalsIgnoreCase("off")) {
         this.reply("§cНеизвестная клавиша: §f" + parts[2]);
         return;
      }
      target.setKey(key);
      this.reply("§aБинд для §f" + target.getVisibleName() + " §aустановлен на §e" + parts[2].toUpperCase(Locale.ROOT));
   }

   private void handleConfig(String[] parts, String p) {
      ConfigManager cm = Main.getInstance() != null ? Main.getInstance().getConfigManager() : null;
      if (cm == null) {
         this.reply("§cConfigManager недоступен.");
         return;
      }
      if (parts.length < 2) {
         this.reply("§eИспользование: §f" + p + "cfg <save|load|list> [имя]");
         return;
      }
      String sub = parts[1].toLowerCase(Locale.ROOT);
      if (sub.equals("list")) {
         File[] files = ConfigManager.CONFIGS_FOLDER.listFiles((dir, name) -> name.endsWith(".json"));
         if (files == null || files.length == 0) {
            this.reply("§7Конфиги не найдены.");
            return;
         }
         StringBuilder sb = new StringBuilder("§aКонфиги: §f");
         for (int i = 0; i < files.length; i++) {
            if (i > 0) sb.append(", ");
            sb.append(files[i].getName().replace(".json", ""));
         }
         this.reply(sb.toString());
      } else if (sub.equals("save") && parts.length >= 3) {
         cm.save(parts[2]);
         this.reply("§aКонфиг сохранён: §f" + parts[2]);
      } else if (sub.equals("load") && parts.length >= 3) {
         cm.load(parts[2]);
         this.reply("§aКонфиг загружен: §f" + parts[2]);
      } else {
         this.reply("§eИспользование: §f" + p + "cfg <save|load|list> [имя]");
      }
   }

   private void handleFriend(String[] parts, String p) {
      if (parts.length < 2) {
         this.reply("§eИспользование: §f" + p + "friend <add|del|list> [ник]");
         return;
      }
      String sub = parts[1].toLowerCase(Locale.ROOT);
      if (sub.equals("list")) {
         if (FriendUtils.getFriends().isEmpty()) {
            this.reply("§7Список друзей пуст.");
            return;
         }
         StringBuilder sb = new StringBuilder("§aДрузья: §f");
         for (int i = 0; i < FriendUtils.getFriends().size(); i++) {
            if (i > 0) sb.append(", ");
            Friend f = FriendUtils.getFriends().get(i);
            sb.append(f.getName());
         }
         this.reply(sb.toString());
      } else if (sub.equals("add") && parts.length >= 3) {
         FriendUtils.addFriend(parts[2]);
         this.reply("§aДруг добавлен: §f" + parts[2]);
      } else if ((sub.equals("del") || sub.equals("remove")) && parts.length >= 3) {
         FriendUtils.removeFriend(parts[2]);
         this.reply("§eДруг удалён: §f" + parts[2]);
      } else {
         this.reply("§eИспользование: §f" + p + "friend <add|del|list> [ник]");
      }
   }

   private void handleGps(String[] parts, String p) {
      Gps gps = Gps.getInstance();
      if (gps == null) {
         return;
      }
      if (parts.length < 2) {
         this.reply("§eИспользование: §f" + p + "gps <x [y] z | add <имя> [x y z] | del <имя> | list | clear>");
         return;
      }
      String sub = parts[1].toLowerCase(Locale.ROOT);
      if (sub.equals("clear") || sub.equals("off")) {
         gps.setTarget(null, false);
         if (parts.length >= 3 && parts[2].equalsIgnoreCase("all")) {
            Gps.clearWaypoints();
            this.reply("§eGPS и все вейпоинты очищены.");
         } else {
            this.reply("§eGPS метка очищена.");
         }
         return;
      }
      if (sub.equals("list")) {
         if (Gps.listWaypoints().isEmpty()) {
            this.reply("§7Вейпоинты не заданы.");
            return;
         }
         for (Gps.Waypoint wp : Gps.listWaypoints()) {
            this.reply(String.format(Locale.US, "§b%s: §f%.0f %.0f %.0f §7(%s)", wp.name(), wp.x(), wp.y(), wp.z(), wp.dimension()));
         }
         return;
      }
      if (sub.equals("add") && parts.length >= 3) {
         String name = parts[2];
         double x = mc.player != null ? mc.player.getX() : 0.0;
         double y = mc.player != null ? mc.player.getY() : 64.0;
         double z = mc.player != null ? mc.player.getZ() : 0.0;
         try {
            if (parts.length == 5) {
               x = Double.parseDouble(parts[3]);
               z = Double.parseDouble(parts[4]);
            } else if (parts.length >= 6) {
               x = Double.parseDouble(parts[3]);
               y = Double.parseDouble(parts[4]);
               z = Double.parseDouble(parts[5]);
            }
         } catch (NumberFormatException e) {
            this.reply("§cНеверные координаты.");
            return;
         }
         Gps.addWaypoint(name, x, y, z, 0xFF38BDF8, true);
         this.reply(String.format(Locale.US, "§aВейпоинт добавлен и отмечен: §f%s §7(%.0f %.0f %.0f)", name, x, y, z));
         return;
      }
      if ((sub.equals("del") || sub.equals("remove")) && parts.length >= 3) {
         boolean ok = Gps.removeWaypoint(parts[2]);
         this.reply(ok ? "§eВейпоинт удалён: §f" + parts[2] : "§cВейпоинт не найден.");
         return;
      }
      if (sub.equals("track") && parts.length >= 3) {
         boolean ok = Gps.trackWaypoint(parts[2]);
         this.reply(ok ? "§aGPS направлен на: §f" + parts[2] : "§cВейпоинт не найден.");
         return;
      }
      try {
         if (parts.length == 3) {
            int x = Integer.parseInt(parts[1]);
            int z = Integer.parseInt(parts[2]);
            gps.setTarget(new BlockPos(x, 0, z), true);
            this.reply("§aGPS установлен на §f" + x + " " + z);
         } else if (parts.length >= 4) {
            int x = Integer.parseInt(parts[1]);
            int y = Integer.parseInt(parts[2]);
            int z = Integer.parseInt(parts[3]);
            gps.setTarget(new BlockPos(x, y, z), false);
            this.reply("§aGPS установлен на §f" + x + " " + y + " " + z);
         } else {
            this.reply("§eИспользование: §f" + p + "gps <x [y] z | add <имя> [x y z] | del <имя> | list | clear>");
         }
      } catch (NumberFormatException e) {
         this.reply("§cНеверные координаты.");
      }
   }

   private void handleMacro(String[] parts, String fullBody, String p) {
      if (parts.length < 2) {
         this.reply("§eИспользование: §f" + p + "macro <add|del|list> [имя] [клавиша] [текст]");
         return;
      }
      String sub = parts[1].toLowerCase(Locale.ROOT);
      if (sub.equals("list")) {
         if (MacroManager.listMacros().isEmpty()) {
            this.reply("§7Макросы не заданы.");
            return;
         }
         for (MacroManager.MacroEntry m : MacroManager.listMacros()) {
            this.reply("§b" + m.name() + " §7(key=" + m.keyCode() + "): §f" + m.message());
         }
      } else if (sub.equals("add") && parts.length >= 5) {
         String name = parts[2];
         int key = MacroManager.parseKey(parts[3]);
         String msg = String.join(" ", Arrays.copyOfRange(parts, 4, parts.length));
         MacroManager.addMacro(name, key, msg);
         this.reply("§aМакрос добавлен: §f" + name);
      } else if ((sub.equals("del") || sub.equals("remove")) && parts.length >= 3) {
         boolean ok = MacroManager.removeMacro(parts[2]);
         this.reply(ok ? "§eМакрос удалён: §f" + parts[2] : "§cМакрос не найден.");
      } else {
         this.reply("§eИспользование: §f" + p + "macro <add|del|list> [имя] [клавиша] [текст]");
      }
   }

   private void handleViewmodel(String[] parts, String p) {
      HandTweaks ht = HandTweaks.getInstance();
      if (ht == null || parts.length < 4) {
         this.reply("§eИспользование: §f" + p + "viewmodel <x> <y> <z>");
         return;
      }
      try {
         float x = Float.parseFloat(parts[1]);
         float y = Float.parseFloat(parts[2]);
         float z = Float.parseFloat(parts[3]);
         ht.getMainHandX().setValue(x);
         ht.getMainHandY().setValue(y);
         ht.getMainHandZ().setValue(z);
         if (!ht.isEnabled()) {
            ht.setState(true);
         }
         this.reply(String.format(Locale.US, "§aViewModel: §f%.2f %.2f %.2f", x, y, z));
      } catch (NumberFormatException e) {
         this.reply("§cНеверные числа для viewmodel.");
      }
   }

   private void handleCustomName(String[] parts, String body, String p) {
      if (parts.length < 2) {
         this.reply("§eИспользование: §f" + p + "customname <новое_имя>");
         return;
      }
      String newName = body.substring(parts[0].length()).trim();
      NameProtect np = Instance.get(NameProtect.class);
      if (np != null) {
         np.getNameSetting().setText(newName);
         if (!np.isEnabled()) {
            np.setState(true);
         }
         this.reply("§aCustomName установлен: §f" + newName);
      }
   }

   private void handleFakePlayer() {
      FakePlayer fp = FakePlayer.getInstance();
      if (fp != null) {
         fp.switchState();
      }
   }

   private void handleParty(String[] parts, String p) {
      Party party = Party.getInstance();
      if (party == null) {
         return;
      }
      if (parts.length < 2) {
         this.reply("§eИспользование: §f" + p + "party <create|add|del|list|ping|leave|disband> [арг]");
         return;
      }
      String sub = parts[1].toLowerCase(Locale.ROOT);
      switch (sub) {
         case "create" -> {
            String name = parts.length >= 3 ? String.join(" ", Arrays.copyOfRange(parts, 2, parts.length)) : "NeverParty";
            party.createParty(name);
            this.reply("§aПати создано: §f" + party.getPartyName());
         }
         case "add" -> {
            if (parts.length < 3) {
               this.reply("§eИспользование: §f" + p + "party add <ник>");
               return;
            }
            boolean added = party.addMember(parts[2]);
            this.reply(added ? "§aИгрок добавлен в пати: §f" + parts[2] : "§eИгрок уже в пати или ник некорректен.");
         }
         case "del", "remove" -> {
            if (parts.length < 3) {
               this.reply("§eИспользование: §f" + p + "party del <ник>");
               return;
            }
            boolean removed = party.removeMember(parts[2]);
            this.reply(removed ? "§eИгрок удалён из пати: §f" + parts[2] : "§cИгрок не найден в пати.");
         }
         case "list" -> {
            if (!party.isInParty() && party.getMembers().isEmpty()) {
               this.reply("§7Пати не активно.");
               return;
            }
            String list = party.getMembers().isEmpty() ? "пусто" : String.join(", ", party.getMembers());
            this.reply("§bПати §f" + party.getPartyName() + "§7: §f" + list);
         }
         case "ping" -> {
            String label = parts.length >= 3 ? String.join(" ", Arrays.copyOfRange(parts, 2, parts.length)) : "Точка";
            party.pingHere(label);
            if (!party.isEnabled()) {
               party.setState(true);
            }
            this.reply("§bПоставлен пати-пинг: §f" + label);
         }
         case "leave" -> {
            party.leaveParty();
            this.reply("§eВы вышли из пати.");
         }
         case "disband" -> {
            party.disbandParty();
            this.reply("§eПати распущено.");
         }
         default -> this.reply("§eИспользование: §f" + p + "party <create|add|del|list|ping|leave|disband> [арг]");
      }
   }

   private void handleAlt(String[] parts, String p) {
      if (parts.length < 2) {
         this.reply("§eИспользование: §f" + p + "alt <login|add|del|list> [ник]");
         return;
      }
      String sub = parts[1].toLowerCase(Locale.ROOT);
      if (sub.equals("list")) {
         if (AccountManager.listAccounts().isEmpty()) {
            this.reply("§7Сохранённых аккаунтов нет.");
            return;
         }
         StringBuilder sb = new StringBuilder("§aАккаунты: §f");
         for (int i = 0; i < AccountManager.listAccounts().size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(AccountManager.listAccounts().get(i).username());
         }
         this.reply(sb.toString());
      } else if ((sub.equals("login") || sub.equals("add")) && parts.length >= 3) {
         if (sub.equals("login")) {
            AccountManager.loginOffline(parts[2]);
            this.reply("§aВход выполнен под ником: §f" + parts[2]);
         } else {
            AccountManager.addAccount(parts[2]);
            this.reply("§aАккаунт добавлен: §f" + parts[2]);
         }
      } else if ((sub.equals("del") || sub.equals("remove")) && parts.length >= 3) {
         boolean ok = AccountManager.removeAccount(parts[2]);
         this.reply(ok ? "§eАккаунт удалён: §f" + parts[2] : "§cАккаунт не найден.");
      } else {
         this.reply("§eИспользование: §f" + p + "alt <login|add|del|list> [ник]");
      }
   }

   private Module findModule(String query) {
      ModuleProvider provider = ModuleProvider.getInstance();
      if (provider == null) {
         return null;
      }
      for (Module m : provider.getModules()) {
         if (m.getIdentifier().equalsIgnoreCase(query) || m.getVisibleName().replace(" ", "").equalsIgnoreCase(query)) {
            return m;
         }
      }
      return null;
   }

   private void reply(String text) {
      if (mc.player != null) {
         mc.player.displayClientMessage(Component.literal(text), false);
      }
   }
}
