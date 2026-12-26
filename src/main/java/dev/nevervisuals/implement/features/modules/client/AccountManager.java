package dev.nevervisuals.implement.features.modules.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.User;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.api.feature.module.setting.implement.TextSetting;
import dev.nevervisuals.api.notification.NotificationService;
import dev.nevervisuals.api.repository.config.ConfigManager;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.mixins.accessor.MinecraftUserAccessor;

public class AccountManager extends Module {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final File ACCOUNTS_FILE = new File(ConfigManager.FILES_FOLDER, "accounts.json");
   private static final List<AccountEntry> ACCOUNTS = new ArrayList<>();
   private static final Map<String, UUID> SKIN_UUID_CACHE = new ConcurrentHashMap<>();
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();

   private final TextSetting nickname = new TextSetting("setting.accounts.nick.name", "setting.accounts.nick.desc")
      .setText("Player")
      .setMax(16);
   private final ButtonSetting loginBtn = new ButtonSetting("setting.accounts.login.name", "setting.accounts.login.desc")
      .setRunnable(this::loginFromUi);

   public static AccountManager getInstance() {
      return Instance.get(AccountManager.class);
   }

   public AccountManager() {
      super("module.accountmanager.name", ModuleCategory.CLIENT, false, false);
      this.setup(this.nickname, this.loginBtn);
      loadAccounts();
   }

   private void loginFromUi() {
      String name = this.nickname.getText();
      if (name != null && !name.isBlank()) {
         loginOffline(name.trim());
      }
   }

   public static boolean loginOffline(String name) {
      if (name == null || name.isBlank()) {
         return false;
      }
      String clean = name.trim();
      if (clean.length() > 16) {
         clean = clean.substring(0, 16);
      }
      UUID offlineUuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + clean).getBytes(StandardCharsets.UTF_8));
      User newUser = new User(clean, offlineUuid, "0", Optional.empty(), Optional.empty());
      ((MinecraftUserAccessor)mc).setUser(newUser);
      addAccount(clean);
      resolveSkinUuidAsync(clean);
      NotificationService ns = NotificationService.getInstance();
      if (ns != null) {
         ns.show("Аккаунт переключён: " + clean, 2200L);
      }
      return true;
   }

   public static void addAccount(String name) {
      if (name == null || name.isBlank()) {
         return;
      }
      String clean = name.trim();
      ACCOUNTS.removeIf(a -> a.username.equalsIgnoreCase(clean));
      ACCOUNTS.add(new AccountEntry(clean, System.currentTimeMillis()));
      saveAccounts();
   }

   public static boolean removeAccount(String name) {
      boolean removed = ACCOUNTS.removeIf(a -> a.username.equalsIgnoreCase(name));
      if (removed) {
         saveAccounts();
      }
      return removed;
   }

   public static List<AccountEntry> listAccounts() {
      return Collections.unmodifiableList(ACCOUNTS);
   }

   public static void resolveSkinUuidAsync(String username) {
      if (username == null || username.isBlank() || SKIN_UUID_CACHE.containsKey(username)) {
         return;
      }
      Thread t = new Thread(() -> {
         try {
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.mojang.com/users/profiles/minecraft/" + username))
               .timeout(Duration.ofSeconds(4))
               .GET()
               .build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200) {
               Map<?, ?> parsed = GSON.fromJson(resp.body(), Map.class);
               Object idObj = parsed != null ? parsed.get("id") : null;
               if (idObj instanceof String raw && raw.length() == 32) {
                  String dashed = raw.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5");
                  SKIN_UUID_CACHE.put(username, UUID.fromString(dashed));
               }
            }
         } catch (Exception ignored) {
         }
      }, "NeverVisuals-SkinLookup");
      t.setDaemon(true);
      t.start();
   }

   private static void loadAccounts() {
      if (!ACCOUNTS_FILE.exists()) {
         return;
      }
      try (FileReader reader = new FileReader(ACCOUNTS_FILE, StandardCharsets.UTF_8)) {
         Type listType = new TypeToken<List<AccountEntry>>() {
         }.getType();
         List<AccountEntry> loaded = GSON.fromJson(reader, listType);
         if (loaded != null) {
            ACCOUNTS.clear();
            ACCOUNTS.addAll(loaded);
         }
      } catch (Exception ignored) {
      }
   }

   private static void saveAccounts() {
      try {
         if (ACCOUNTS_FILE.getParentFile() != null) {
            ACCOUNTS_FILE.getParentFile().mkdirs();
         }
         try (FileWriter writer = new FileWriter(ACCOUNTS_FILE, StandardCharsets.UTF_8)) {
            GSON.toJson(ACCOUNTS, writer);
         }
      } catch (Exception ignored) {
      }
   }

   public record AccountEntry(String username, long lastUsedMs) {
   }
}
