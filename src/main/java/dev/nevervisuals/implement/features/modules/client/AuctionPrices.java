package dev.nevervisuals.implement.features.modules.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.menu.styled.UiIcons;

/**
 * Shows estimated market prices ("Цены аукциона") in item tooltips for HolyWorld and FunTime,
 * inspired by Fantasy visuals. Supports auto-learning trimmed medians from open auctions,
 * curated seed database, shulker valuation, and hiding merchant/buyer prices.
 */
public final class AuctionPrices extends Module {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Type STORE_TYPE = new TypeToken<Map<String, Map<String, List<Sample>>>>() {}.getType();
   private static final int MAX_SAMPLES_PER_KEY = 64;

   private static final Pattern STRIP_DECOR = Pattern.compile("(?iu)\\[[^\\]]*\\]|[★☆✦✧⭐⚔☠❖◆◇►▶•⚡❄]+");
   private static final Pattern PRICE_PER_ONE = Pattern.compile("(?iu)(?:цена\\s+за\\s+1\\s*(?:ед|шт)\\.?|за\\s+(?:1|одну)\\s*(?:ед|шт)\\.?|price\\s*(?:each|per\\s*1))\\D*([\\d\\s\\u00A0,_.'’]+(?:[.,]\\d+)?)\\s*(млн|тыс|млрд|[kкmмbб]?)\\s*([¤$])?");
   private static final Pattern PRICE_LOT = Pattern.compile("(?iu)(?:цена|стоимость|price)\\D*([\\d\\s\\u00A0,_.'’]+(?:[.,]\\d+)?)\\s*(млн|тыс|млрд|[kкmмbб]?)\\s*([¤$])?");
   private static final Pattern PRICE_CURRENCY = Pattern.compile("(?iu)([\\d][\\d\\s\\u00A0,_.'’]*(?:[.,]\\d+)?)\\s*(млн|тыс|млрд|[kкmмbб]?)\\s*([¤$])|\\$\\s*([\\d][\\d\\s\\u00A0,_.'’]*(?:[.,]\\d+)?)\\s*(млн|тыс|млрд|[kкmмbб]?)");
   private static final Pattern SELLER_LINE = Pattern.compile("(?iu)(?:продавец|seller)\\s*[:|]?\\s*([A-Za-z0-9_]{2,20})");
   private static final Pattern BUYER_LINE = Pattern.compile("(?iu)(?:цена\\s+скупщика|скупщик|продать\\s+скупщику|продажа\\s+скупщику)");
   private static final Pattern SHULKER_LORE_ITEM = Pattern.compile("(?iu)^[\\s\\-•▸►✦]*([а-яёa-z0-9\\s]+?)\\s*\\((\\d+)\\s*шт\\.?\\)\\s*$");
   private static final Pattern SHULKER_MORE = Pattern.compile("(?iu)и\\s+ещ[её]\\s*(\\d+)");
   private static final Pattern SPAWNER_LEVEL = Pattern.compile("(?iu)спавнер\\s*[:\\-]?\\s*(\\d+)");

   private static final int COLOR_GOLD = 0xFFFFB84D;
   private static final int COLOR_GRAY = 0xFF9CA3AF;
   private static final int COLOR_GREEN = 0xFF4ADE80;
   private static final int COLOR_RED = 0xFFF87171;

   private static final Map<String, Double> SEED_HOLYWORLD = createHolyWorldSeeds();
   private static final Map<String, Double> SEED_FUNTIME = createFunTimeSeeds();

   public final SelectSetting serverMode = new SelectSetting("setting.auctionprices.server.name", "setting.auctionprices.server.desc")
      .value("Авто", "HolyWorld", "FunTime")
      .selected("Авто");
   public final BooleanSetting hideBuyerPrice = new BooleanSetting("setting.auctionprices.hidebuyer.name", "setting.auctionprices.hidebuyer.desc")
      .setValue(false);
   public final BooleanSetting showOutsideAuction = new BooleanSetting("setting.auctionprices.outside.name", "setting.auctionprices.outside.desc")
      .setValue(true);
   public final BooleanSetting autoLearn = new BooleanSetting("setting.auctionprices.learn.name", "setting.auctionprices.learn.desc")
      .setValue(true);
   public final ButtonSetting resetCache = new ButtonSetting("setting.auctionprices.reset.name", "setting.auctionprices.reset.desc")
      .setButtonName("Сбросить")
      .onClick(this::clearLearnedCache);

   private final Map<String, Map<String, List<Sample>>> learned = new ConcurrentHashMap<>();
   private final AtomicBoolean savePending = new AtomicBoolean(false);
   private volatile boolean loaded = false;
   private AbstractContainerScreen<?> lastScannedScreen;
   private long lastScanMs = 0L;

   public AuctionPrices() {
      super("module.auctionprices.name", ModuleCategory.CLIENT);
      this.setup(this.serverMode, this.hideBuyerPrice, this.showOutsideAuction, this.autoLearn, this.resetCache);
      this.ensureLoaded();
   }

   public static AuctionPrices getInstance() {
      return Instance.get(AuctionPrices.class);
   }

   @Override
   public List<net.minecraft.resources.Identifier> getMenuIcons() {
      return List.of(UiIcons.SERVER_FUNTIME, UiIcons.SERVER_HOLYWORLD);
   }

   private Path storePath() {
      return FabricLoader.getInstance().getConfigDir().resolve("nevervisuals").resolve("auction_prices.json");
   }

   private synchronized void ensureLoaded() {
      if (this.loaded) {
         return;
      }
      this.loaded = true;
      Path path = this.storePath();
      if (!Files.isRegularFile(path)) {
         return;
      }
      try {
         String json = Files.readString(path, StandardCharsets.UTF_8);
         Map<String, Map<String, List<Sample>>> data = GSON.fromJson(json, STORE_TYPE);
         if (data != null) {
            for (var e : data.entrySet()) {
               Map<String, List<Sample>> inner = new ConcurrentHashMap<>();
               if (e.getValue() != null) {
                  for (var ie : e.getValue().entrySet()) {
                     if (ie.getValue() != null) {
                        inner.put(ie.getKey(), Collections.synchronizedList(new ArrayList<>(ie.getValue())));
                     }
                  }
               }
               this.learned.put(e.getKey(), inner);
            }
         }
      } catch (Exception ignored) {
      }
   }

   private void scheduleSave() {
      if (!this.savePending.compareAndSet(false, true)) {
         return;
      }
      CompletableFuture.runAsync(() -> {
         try {
            Thread.sleep(1500L);
            this.saveNow();
         } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
         } finally {
            this.savePending.set(false);
         }
      });
   }

   private void saveNow() {
      try {
         Map<String, Map<String, List<Sample>>> snapshot = new LinkedHashMap<>();
         for (var e : this.learned.entrySet()) {
            Map<String, List<Sample>> inner = new LinkedHashMap<>();
            for (var ie : e.getValue().entrySet()) {
               synchronized (ie.getValue()) {
                  inner.put(ie.getKey(), new ArrayList<>(ie.getValue()));
               }
            }
            snapshot.put(e.getKey(), inner);
         }
         Path path = this.storePath();
         Files.createDirectories(path.getParent());
         Files.writeString(path, GSON.toJson(snapshot), StandardCharsets.UTF_8);
      } catch (IOException ignored) {
      }
   }

   public void clearLearnedCache() {
      this.learned.clear();
      CompletableFuture.runAsync(this::saveNow);
   }

   public static boolean isAuctionScreen(AbstractContainerScreen<?> screen) {
      if (screen == null) {
         return false;
      }
      String title = stripFormatting(screen.getTitle().getString()).toLowerCase(Locale.ROOT);
      return title.contains("аукцион") || title.contains("auction") || title.contains("ah ") || title.contains("/ah") || title.contains("поиск:");
   }

   public void scanScreen(AbstractContainerScreen<?> screen) {
      if (!this.isEnabled() || !this.autoLearn.isValue() || screen == null || mc.player == null) {
         return;
      }
      if (!isAuctionScreen(screen)) {
         return;
      }
      long now = System.currentTimeMillis();
      if (screen == this.lastScannedScreen && now - this.lastScanMs < 250L) {
         return;
      }
      this.lastScannedScreen = screen;
      this.lastScanMs = now;
      this.ensureLoaded();

      boolean changed = false;
      for (Slot slot : screen.getMenu().slots) {
         if (slot.container == mc.player.getInventory() || !slot.hasItem()) {
            continue;
         }
         ItemStack stack = slot.getItem();
         if (stack.isEmpty() || isShulkerBox(stack)) {
            continue;
         }
         List<String> loreLines = readLoreLines(stack);
         ParsedLot lot = parseLot(loreLines, Math.max(1, stack.getCount()));
         if (lot == null || lot.unitPrice <= 0.0 || lot.unitPrice > 50_000_000_000.0) {
            continue;
         }
         String server = this.detectServer(lot.currency);
         String key = buildItemKey(stack, loreLines);
         if (key.isEmpty()) {
            continue;
         }
         if (this.recordSample(server, key, lot.seller, lot.unitPrice, now)) {
            changed = true;
         }
         String baseNameKey = normalizeName(stripFormatting(stack.getHoverName().getString()));
         String idKey = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
         if (!baseNameKey.isEmpty() && !baseNameKey.equals(key)) {
            ItemEnchantments ench = stack.get(DataComponents.ENCHANTMENTS);
            if (ench == null || ench.isEmpty()) {
               if (this.recordSample(server, baseNameKey, lot.seller, lot.unitPrice, now)) {
                  changed = true;
               }
            }
         }
         if (!idKey.equals(key) && !stack.has(DataComponents.CUSTOM_NAME)) {
            ItemEnchantments ench = stack.get(DataComponents.ENCHANTMENTS);
            if (ench == null || ench.isEmpty()) {
               if (this.recordSample(server, idKey, lot.seller, lot.unitPrice, now)) {
                  changed = true;
               }
            }
         }
      }
      if (changed) {
         this.scheduleSave();
      }
   }

   private boolean recordSample(String server, String key, String seller, double unitPrice, long now) {
      Map<String, List<Sample>> serverMap = this.learned.computeIfAbsent(server, k -> new ConcurrentHashMap<>());
      List<Sample> list = serverMap.computeIfAbsent(key, k -> Collections.synchronizedList(new ArrayList<>()));
      String cleanSeller = seller == null ? "" : seller.toLowerCase(Locale.ROOT);
      synchronized (list) {
         for (Sample existing : list) {
            if (existing.s.equals(cleanSeller) && Math.abs(existing.p - unitPrice) <= Math.max(1.0, unitPrice * 0.005)) {
               return false;
            }
         }
         list.add(new Sample(unitPrice, cleanSeller, now));
         while (list.size() > MAX_SAMPLES_PER_KEY) {
            list.removeFirst();
         }
      }
      return true;
   }

   public List<Component> decorateTooltip(AbstractContainerScreen<?> screen, ItemStack stack, List<Component> lines) {
      if (!this.isEnabled() || stack == null || stack.isEmpty() || lines == null || lines.isEmpty()) {
         return lines;
      }
      boolean onAuction = isAuctionScreen(screen);
      if (!onAuction && !this.showOutsideAuction.isValue()) {
         return lines;
      }
      this.ensureLoaded();

      List<String> loreLines = readLoreLines(stack);
      ParsedLot lot = parseLot(loreLines, Math.max(1, stack.getCount()));
      String server = this.detectServer(lot != null ? lot.currency : null);

      Estimate estimate = this.estimatePrice(server, stack, loreLines);
      boolean hasBuyFilter = this.hideBuyerPrice.isValue();
      if (estimate == null && !hasBuyFilter) {
         return lines;
      }

      List<Component> result = new ArrayList<>(lines.size() + 2);
      result.add(lines.getFirst());

      if (estimate != null) {
         String currency = "holyworld".equals(server) ? "¤" : "$";
         int count = Math.max(1, stack.getCount());
         int maxStack = Math.max(1, stack.getMaxStackSize());
         String line1;
         if (isShulkerBox(stack)) {
            line1 = formatPrice(estimate.unitPrice, currency, "holyworld".equals(server));
         } else if (count > 1) {
            double total = estimate.unitPrice * count;
            line1 = formatPrice(total, currency, "holyworld".equals(server)) + " за " + count + " · "
               + formatPrice(estimate.unitPrice, currency, "holyworld".equals(server)) + " за шт.";
         } else if (maxStack == 64 && "holyworld".equals(server)) {
            double stackPrice = estimate.unitPrice * 64.0;
            line1 = formatPrice(stackPrice, currency, true) + " за 64 · "
               + formatPrice(estimate.unitPrice, currency, true) + " за шт.";
         } else {
            line1 = formatPrice(estimate.unitPrice, currency, "holyworld".equals(server));
         }
         result.add(Component.literal(line1).setStyle(Style.EMPTY.withColor(COLOR_GOLD).withItalic(false)));

         if (estimate.lowConfidence) {
            result.add(Component.literal("мало данных").setStyle(Style.EMPTY.withColor(COLOR_GRAY).withItalic(false)));
         } else if (onAuction && lot != null && lot.unitPrice > 0.0) {
            double compareLot = isShulkerBox(stack) ? lot.totalPrice : lot.unitPrice;
            double ratio = compareLot / Math.max(1.0, estimate.unitPrice);
            if (ratio >= 0.95 && ratio <= 1.05) {
               result.add(Component.literal("обычная цена").setStyle(Style.EMPTY.withColor(COLOR_GRAY).withItalic(false)));
            } else if (ratio < 0.95) {
               int pct = Math.max(1, (int) Math.round((1.0 - ratio) * 100.0));
               result.add(Component.literal("на " + pct + "% дешевле обычного").setStyle(Style.EMPTY.withColor(COLOR_GREEN).withItalic(false)));
            } else if (ratio < 2.0) {
               int pct = Math.max(1, (int) Math.round((ratio - 1.0) * 100.0));
               result.add(Component.literal("на " + pct + "% дороже обычного").setStyle(Style.EMPTY.withColor(COLOR_RED).withItalic(false)));
            } else {
               result.add(Component.literal("в " + formatMultiplier(ratio) + " раза дороже обычного").setStyle(Style.EMPTY.withColor(COLOR_RED).withItalic(false)));
            }
         }
      }

      for (int i = 1; i < lines.size(); i++) {
         Component c = lines.get(i);
         if (hasBuyFilter && BUYER_LINE.matcher(stripFormatting(c.getString())).find()) {
            continue;
         }
         result.add(c);
      }
      return result;
   }

   private Estimate estimatePrice(String server, ItemStack stack, List<String> loreLines) {
      if (isShulkerBox(stack)) {
         return this.estimateShulker(server, stack, loreLines);
      }
      String fullKey = buildItemKey(stack, loreLines);
      String baseNameKey = normalizeName(stripFormatting(stack.getHoverName().getString()));
      String idKey = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
      return this.lookupEstimate(server, fullKey, baseNameKey, idKey);
   }

   private Estimate lookupEstimate(String server, String fullKey, String baseNameKey, String idKey) {
      // 1. Learned live market data takes priority when >= 3 unique samples exist
      for (String candidate : List.of(fullKey, baseNameKey, idKey)) {
         if (candidate == null || candidate.isEmpty()) {
            continue;
         }
         Double med = this.trimmedMedian(server, candidate, 3);
         if (med != null && med > 0.0) {
            return new Estimate(med, false);
         }
      }
      // 2. Curated seed database fallback
      Map<String, Double> seeds = "holyworld".equals(server) ? SEED_HOLYWORLD : SEED_FUNTIME;
      for (String candidate : List.of(fullKey, baseNameKey, idKey)) {
         if (candidate == null || candidate.isEmpty()) {
            continue;
         }
         Double exact = seeds.get(candidate);
         if (exact != null && exact > 0.0) {
            return new Estimate(exact, false);
         }
      }
      // Fuzzy contains match on custom names
      if (baseNameKey != null && baseNameKey.length() >= 3) {
         for (var e : seeds.entrySet()) {
            String k = e.getKey();
            if (!k.startsWith("minecraft:") && k.length() >= 4 && (baseNameKey.contains(k) || k.contains(baseNameKey))) {
               return new Estimate(e.getValue(), false);
            }
         }
      }
      // 3. Low-confidence learned samples (1–2 samples)
      for (String candidate : List.of(fullKey, baseNameKey, idKey)) {
         if (candidate == null || candidate.isEmpty()) {
            continue;
         }
         Double med = this.trimmedMedian(server, candidate, 1);
         if (med != null && med > 0.0) {
            return new Estimate(med, true);
         }
      }
      return null;
   }

   private Estimate estimateShulker(String server, ItemStack stack, List<String> loreLines) {
      double baseBox = "holyworld".equals(server) ? 120_000.0 : 150_000.0;
      double total = 0.0;
      int counted = 0;

      // 1. Real container contents (if present)
      ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
      if (contents != null) {
         for (ItemStack inner : contents.nonEmptyItems()) {
            if (inner.isEmpty()) {
               continue;
            }
            List<String> innerLore = readLoreLines(inner);
            Estimate est = this.lookupEstimate(
               server,
               buildItemKey(inner, innerLore),
               normalizeName(stripFormatting(inner.getHoverName().getString())),
               BuiltInRegistries.ITEM.getKey(inner.getItem()).toString()
            );
            if (est != null) {
               total += est.unitPrice * inner.getCount();
               counted++;
            }
         }
      }

      // 2. Preview lore lines (server auction shulker previews: "Плачущий обсидиан (64 шт.)")
      if (counted == 0) {
         int moreCount = 0;
         double perStackSum = 0.0;
         for (String line : loreLines) {
            String plain = stripFormatting(line).trim();
            Matcher mm = SHULKER_MORE.matcher(plain);
            if (mm.find()) {
               try {
                  moreCount = Integer.parseInt(mm.group(1));
               } catch (NumberFormatException ignored) {
               }
               continue;
            }
            Matcher im = SHULKER_LORE_ITEM.matcher(plain);
            if (im.matches()) {
               String itemName = normalizeName(im.group(1));
               int qty = 1;
               try {
                  qty = Integer.parseInt(im.group(2));
               } catch (NumberFormatException ignored) {
               }
               Estimate est = this.lookupEstimate(server, itemName, itemName, null);
               if (est != null) {
                  double val = est.unitPrice * Math.max(1, qty);
                  total += val;
                  perStackSum += val;
                  counted++;
               }
            }
         }
         if (counted > 0 && moreCount > 0) {
            double avgSlot = perStackSum / counted;
            total += avgSlot * moreCount;
         }
      }

      if (counted == 0) {
         return new Estimate(baseBox, true);
      }
      return new Estimate(baseBox + total, false);
   }

   private Double trimmedMedian(String server, String key, int minSamples) {
      Map<String, List<Sample>> map = this.learned.get(server);
      if (map == null) {
         return null;
      }
      List<Sample> list = map.get(key);
      if (list == null) {
         return null;
      }
      double[] vals;
      synchronized (list) {
         if (list.size() < minSamples) {
            return null;
         }
         vals = new double[list.size()];
         for (int i = 0; i < list.size(); i++) {
            vals[i] = list.get(i).p;
         }
      }
      Arrays.sort(vals);
      int start = 0;
      int end = vals.length;
      if (vals.length >= 6) {
         int trim = Math.max(1, (int) Math.floor(vals.length * 0.15));
         start = trim;
         end = vals.length - trim;
      }
      int len = end - start;
      if (len <= 0) {
         return vals[vals.length / 2];
      }
      if ((len & 1) == 1) {
         return vals[start + len / 2];
      }
      return (vals[start + len / 2 - 1] + vals[start + len / 2]) * 0.5;
   }

   private String detectServer(String lotCurrency) {
      if (this.serverMode.isSelected("HolyWorld")) {
         return "holyworld";
      }
      if (this.serverMode.isSelected("FunTime")) {
         return "funtime";
      }
      var target = mc.getCurrentServer();
      if (target != null && target.ip != null) {
         String host = target.ip.toLowerCase(Locale.ROOT);
         if (host.contains("holyworld") || host.contains("hw.")) {
            return "holyworld";
         }
         if (host.contains("funtime") || host.contains("ft.")) {
            return "funtime";
         }
      }
      if ("¤".equals(lotCurrency)) {
         return "holyworld";
      }
      if ("$".equals(lotCurrency)) {
         return "funtime";
      }
      return "holyworld";
   }

   private static ParsedLot parseLot(List<String> loreLines, int count) {
      double perOne = -1.0;
      double total = -1.0;
      String currency = null;
      String seller = "";

      for (String raw : loreLines) {
         String plain = stripFormatting(raw).trim();
         if (plain.isEmpty() || BUYER_LINE.matcher(plain).find()) {
            continue;
         }
         if (seller.isEmpty()) {
            Matcher sm = SELLER_LINE.matcher(plain);
            if (sm.find()) {
               seller = sm.group(1);
            }
         }
         if (perOne < 0.0) {
            Matcher pm = PRICE_PER_ONE.matcher(plain);
            if (pm.find()) {
               perOne = parseNumber(pm.group(1), pm.group(2));
               if (currency == null && pm.group(3) != null) {
                  currency = pm.group(3);
               }
               continue;
            }
         }
         if (total < 0.0) {
            Matcher lm = PRICE_LOT.matcher(plain);
            if (lm.find()) {
               total = parseNumber(lm.group(1), lm.group(2));
               if (currency == null && lm.group(3) != null) {
                  currency = lm.group(3);
               }
               continue;
            }
         }
         if (currency == null || total < 0.0) {
            Matcher cm = PRICE_CURRENCY.matcher(plain);
            if (cm.find()) {
               if (currency == null) {
                  currency = cm.group(3) != null ? cm.group(3) : "$";
               }
               if (total < 0.0) {
                  if (cm.group(1) != null) {
                     total = parseNumber(cm.group(1), cm.group(2));
                  } else if (cm.group(4) != null) {
                     total = parseNumber(cm.group(4), cm.group(5));
                  }
               }
            }
         }
      }

      if (perOne <= 0.0 && total > 0.0) {
         perOne = total / Math.max(1, count);
      } else if (total <= 0.0 && perOne > 0.0) {
         total = perOne * Math.max(1, count);
      }
      if (perOne <= 0.0) {
         return null;
      }
      return new ParsedLot(perOne, total, currency, seller);
   }

   private static double parseNumber(String numRaw, String suffixRaw) {
      if (numRaw == null) {
         return -1.0;
      }
      String cleaned = numRaw.replaceAll("[\\s\\u00A0_'’]", "");
      int lastComma = cleaned.lastIndexOf(',');
      int lastDot = cleaned.lastIndexOf('.');
      if (lastComma > lastDot && cleaned.length() - lastComma == 4 && lastDot < 0) {
         // Thousand separator: 1,500,000
         cleaned = cleaned.replace(",", "");
      } else {
         cleaned = cleaned.replace(",", "");
      }
      String suffix = suffixRaw == null ? "" : suffixRaw.toLowerCase(Locale.ROOT);
      try {
         double val = Double.parseDouble(cleaned);
         return switch (suffix) {
            case "k", "к", "тыс" -> val * 1_000.0;
            case "m", "м", "млн" -> val * 1_000_000.0;
            case "b", "б", "млрд" -> val * 1_000_000_000.0;
            default -> val;
         };
      } catch (NumberFormatException ignored) {
         return -1.0;
      }
   }

   private static String buildItemKey(ItemStack stack, List<String> loreLines) {
      String customName = stack.has(DataComponents.CUSTOM_NAME) ? normalizeName(stripFormatting(stack.getHoverName().getString())) : "";
      String base = !customName.isEmpty() ? customName : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();

      List<String> tags = new ArrayList<>();
      for (String line : loreLines) {
         String plain = stripFormatting(line);
         Matcher sp = SPAWNER_LEVEL.matcher(plain);
         if (sp.find()) {
            tags.add("sp" + sp.group(1));
         }
      }
      ItemEnchantments enchants = stack.get(DataComponents.ENCHANTMENTS);
      if (enchants != null && !enchants.isEmpty()) {
         List<String> enchList = new ArrayList<>();
         for (var entry : enchants.entrySet()) {
            Holder<?> holder = entry.getKey();
            String id = holder.unwrapKey().map(k -> k.identifier().getPath()).orElse("");
            if (isKeyEnchant(id)) {
               enchList.add(id + ":" + entry.getIntValue());
            }
         }
         enchList.sort(Comparator.naturalOrder());
         tags.addAll(enchList);
      }
      if (tags.isEmpty()) {
         return base;
      }
      return base + "|" + String.join(",", tags);
   }

   private static boolean isKeyEnchant(String path) {
      return path.equals("sharpness") || path.equals("efficiency") || path.equals("unbreaking")
         || path.equals("protection") || path.equals("mending") || path.equals("fortune")
         || path.equals("looting") || path.equals("silk_touch");
   }

   private static boolean isShulkerBox(ItemStack stack) {
      String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
      return id.contains("shulker_box");
   }

   private static List<String> readLoreLines(ItemStack stack) {
      ItemLore lore = stack.get(DataComponents.LORE);
      if (lore == null || lore.lines().isEmpty()) {
         return List.of();
      }
      List<String> out = new ArrayList<>(lore.lines().size());
      for (Component c : lore.lines()) {
         out.add(c.getString());
      }
      return out;
   }

   private static String stripFormatting(String s) {
      return s == null ? "" : ColorUtil.FORMATTING_CODE_PATTERN.matcher(s).replaceAll("");
   }

   private static String normalizeName(String raw) {
      if (raw == null) {
         return "";
      }
      String s = STRIP_DECOR.matcher(raw).replaceAll(" ").toLowerCase(Locale.ROOT).replace('ё', 'е');
      return s.replaceAll("\\s+", " ").trim();
   }

   private static String formatPrice(double value, String currency, boolean suffixCurrency) {
      long rounded = Math.round(value);
      String num;
      if (!suffixCurrency && rounded >= 10_000_000L) {
         double mln = rounded / 1_000_000.0;
         DecimalFormat df = new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.US));
         num = df.format(mln) + " млн";
      } else {
         DecimalFormatSymbols syms = new DecimalFormatSymbols(Locale.US);
         syms.setGroupingSeparator(' ');
         DecimalFormat df = new DecimalFormat("#,###", syms);
         num = df.format(rounded);
      }
      return suffixCurrency ? (num + currency) : (currency + num);
   }

   private static String formatMultiplier(double ratio) {
      DecimalFormat df = new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.US));
      return df.format(ratio);
   }

   private static Map<String, Double> createHolyWorldSeeds() {
      Map<String, Double> m = new HashMap<>();
      // Exact items from reference video (HolyWorld ¤)
      m.put("артефакт", 100_000.0);
      m.put("быстрая печка", 100_000.0);
      m.put("нерушимая наковальня", 100_000.0);
      m.put("броневые элитры", 3_200_000.0);
      m.put("золотая кирка джейка", 850_000.0);
      m.put("светильник джейка", 50_000.0);
      m.put("ком снега", 60_000.0);
      // Popular HolyWorld items
      m.put("трапка", 85_000.0);
      m.put("пласт", 45_000.0);
      m.put("дезориентация", 120_000.0);
      m.put("явная пыль", 55_000.0);
      m.put("огненный смерч", 95_000.0);
      m.put("божья аура", 140_000.0);
      m.put("рюкзак", 450_000.0);
      m.put("динамит", 40_000.0);
      m.put("взрывная штучка", 180_000.0);
      m.put("отмычка к сферам", 350_000.0);
      m.put("золотой тотем", 220_000.0);
      m.put("сфера", 750_000.0);
      m.put("талисман", 600_000.0);
      m.put("элитры", 900_000.0);
      m.put("minecraft:elytra", 900_000.0);
      m.put("minecraft:totem_of_undying", 45_000.0);
      m.put("minecraft:enchanted_golden_apple", 85_000.0);
      m.put("minecraft:golden_apple", 12_000.0);
      m.put("minecraft:netherite_ingot", 180_000.0);
      m.put("minecraft:netherite_scrap", 45_000.0);
      m.put("minecraft:beacon", 1_500_000.0);
      m.put("minecraft:crying_obsidian", 2_500.0);
      m.put("плачущий обсидиан", 2_500.0);
      m.put("minecraft:obsidian", 1_200.0);
      m.put("обсидиан", 1_200.0);
      m.put("minecraft:ender_pearl", 1_800.0);
      m.put("minecraft:experience_bottle", 3_500.0);
      m.put("пузырек опыта", 3_500.0);
      m.put("minecraft:mace", 2_500_000.0);
      m.put("minecraft:diamond_block", 35_000.0);
      m.put("minecraft:emerald_block", 18_000.0);
      m.put("minecraft:nether_star", 1_200_000.0);
      m.put("minecraft:shulker_shell", 55_000.0);
      m.put("minecraft:firework_rocket", 800.0);
      m.put("minecraft:chorus_fruit", 1_500.0);
      m.put("minecraft:popped_chorus_fruit", 85_000.0);
      m.put("minecraft:ancient_debris", 42_000.0);
      // Expanded HolyWorld baseline seeds
      m.put("стан", 220_000.0);
      m.put("взрывная трапка", 160_000.0);
      m.put("снежок", 60_000.0);
      m.put("пыль", 55_000.0);
      m.put("minecraft:netherite_sword", 650_000.0);
      m.put("minecraft:netherite_helmet", 480_000.0);
      m.put("minecraft:netherite_chestplate", 720_000.0);
      m.put("minecraft:netherite_leggings", 640_000.0);
      m.put("minecraft:netherite_boots", 460_000.0);
      m.put("minecraft:netherite_pickaxe", 520_000.0);
      m.put("minecraft:netherite_axe", 480_000.0);
      m.put("minecraft:netherite_shovel", 280_000.0);
      m.put("minecraft:netherite_block", 1_650_000.0);
      m.put("minecraft:diamond_sword", 85_000.0);
      m.put("minecraft:diamond_helmet", 65_000.0);
      m.put("minecraft:diamond_chestplate", 110_000.0);
      m.put("minecraft:diamond_leggings", 95_000.0);
      m.put("minecraft:diamond_boots", 60_000.0);
      m.put("minecraft:diamond_pickaxe", 75_000.0);
      m.put("minecraft:diamond_axe", 70_000.0);
      m.put("minecraft:bow", 25_000.0);
      m.put("minecraft:crossbow", 45_000.0);
      m.put("minecraft:trident", 320_000.0);
      m.put("minecraft:shield", 15_000.0);
      m.put("minecraft:heavy_core", 1_900_000.0);
      m.put("minecraft:breeze_rod", 35_000.0);
      m.put("minecraft:wind_charge", 4_500.0);
      m.put("minecraft:golden_carrot", 1_200.0);
      m.put("minecraft:cobweb", 4_500.0);
      m.put("minecraft:tnt", 6_500.0);
      m.put("minecraft:end_crystal", 22_000.0);
      m.put("minecraft:respawn_anchor", 38_000.0);
      m.put("minecraft:glowstone", 2_200.0);
      m.put("minecraft:wither_skeleton_skull", 180_000.0);
      m.put("minecraft:dragon_head", 350_000.0);
      m.put("minecraft:tipped_arrow", 3_500.0);
      m.put("minecraft:arrow", 150.0);
      m.put("minecraft:enchanted_book", 120_000.0);
      m.put("minecraft:potion", 25_000.0);
      m.put("minecraft:splash_potion", 35_000.0);
      m.put("minecraft:creeper_spawn_egg", 250_000.0);
      m.put("minecraft:spawner", 1_400_000.0);
      m.put("minecraft:iron_block", 4_500.0);
      m.put("minecraft:gold_block", 9_500.0);
      m.put("minecraft:dried_kelp", 45_000.0);
      m.put("minecraft:ender_eye", 120_000.0);
      m.put("minecraft:sugar", 55_000.0);
      m.put("minecraft:phantom_membrane", 140_000.0);
      m.put("minecraft:fire_charge", 95_000.0);
      m.put("minecraft:snowball", 60_000.0);
      return m;
   }

   private static Map<String, Double> createFunTimeSeeds() {
      Map<String, Double> m = new HashMap<>();
      // Exact items from reference video (FunTime $)
      m.put("талисман мрака", 400_000.0);
      m.put("молот тора", 19_500_000.0);
      m.put("молот тора|efficiency:4,unbreaking:5", 18_000_000.0);
      // Talismans
      m.put("талисман крушителя", 4_500_000.0);
      m.put("талисман карателя", 3_800_000.0);
      m.put("талисман ярости", 2_200_000.0);
      m.put("талисман раздора", 1_800_000.0);
      m.put("талисман вихря", 1_200_000.0);
      m.put("талисман демона", 1_500_000.0);
      m.put("талисман тирана", 2_800_000.0);
      // Spheres
      m.put("сфера андромеды", 6_500_000.0);
      m.put("сфера пандоры", 5_200_000.0);
      m.put("сфера титана", 3_400_000.0);
      m.put("сфера химеры", 4_100_000.0);
      m.put("сфера астрея", 3_800_000.0);
      m.put("сфера осириса", 2_900_000.0);
      m.put("сфера аполлона", 2_600_000.0);
      m.put("сфера хаоса", 4_800_000.0);
      m.put("сфера гидры", 3_200_000.0);
      m.put("сфера ареса", 3_900_000.0);
      m.put("сфера бестии", 3_600_000.0);
      m.put("сфера икара", 2_800_000.0);
      m.put("сфера сатира", 2_400_000.0);
      m.put("сфера эрида", 2_200_000.0);
      // Popular FunTime consumables & items
      m.put("трапка", 120_000.0);
      m.put("пласт", 65_000.0);
      m.put("дезориентация", 180_000.0);
      m.put("явная пыль", 90_000.0);
      m.put("огненный смерч", 150_000.0);
      m.put("божья аура", 210_000.0);
      m.put("плачущий обсидиан", 4_900.0);
      m.put("minecraft:crying_obsidian", 4_900.0);
      m.put("обсидиан", 1_500.0);
      m.put("minecraft:obsidian", 1_500.0);
      m.put("minecraft:enchanted_golden_apple", 110_000.0);
      m.put("minecraft:golden_apple", 16_000.0);
      m.put("minecraft:totem_of_undying", 60_000.0);
      m.put("minecraft:elytra", 1_400_000.0);
      m.put("minecraft:netherite_ingot", 240_000.0);
      m.put("minecraft:netherite_scrap", 60_000.0);
      m.put("minecraft:beacon", 2_200_000.0);
      m.put("minecraft:mace", 4_500_000.0);
      m.put("minecraft:ender_pearl", 2_500.0);
      m.put("minecraft:experience_bottle", 4_500.0);
      m.put("minecraft:diamond_block", 48_000.0);
      m.put("minecraft:nether_star", 1_800_000.0);
      m.put("minecraft:shulker_shell", 70_000.0);
      m.put("minecraft:ancient_debris", 55_000.0);
      // Expanded FunTime baseline seeds
      m.put("снежок заморозка", 85_000.0);
      m.put("minecraft:netherite_sword", 850_000.0);
      m.put("minecraft:netherite_helmet", 620_000.0);
      m.put("minecraft:netherite_chestplate", 950_000.0);
      m.put("minecraft:netherite_leggings", 820_000.0);
      m.put("minecraft:netherite_boots", 600_000.0);
      m.put("minecraft:netherite_pickaxe", 720_000.0);
      m.put("minecraft:netherite_axe", 650_000.0);
      m.put("minecraft:netherite_shovel", 360_000.0);
      m.put("minecraft:netherite_block", 2_150_000.0);
      m.put("minecraft:diamond_sword", 110_000.0);
      m.put("minecraft:diamond_helmet", 85_000.0);
      m.put("minecraft:diamond_chestplate", 140_000.0);
      m.put("minecraft:diamond_leggings", 120_000.0);
      m.put("minecraft:diamond_boots", 80_000.0);
      m.put("minecraft:diamond_pickaxe", 95_000.0);
      m.put("minecraft:diamond_axe", 90_000.0);
      m.put("minecraft:bow", 35_000.0);
      m.put("minecraft:crossbow", 60_000.0);
      m.put("minecraft:trident", 420_000.0);
      m.put("minecraft:shield", 22_000.0);
      m.put("minecraft:heavy_core", 2_600_000.0);
      m.put("minecraft:breeze_rod", 48_000.0);
      m.put("minecraft:wind_charge", 6_500.0);
      m.put("minecraft:golden_carrot", 1_600.0);
      m.put("minecraft:cobweb", 6_000.0);
      m.put("minecraft:tnt", 9_000.0);
      m.put("minecraft:end_crystal", 30_000.0);
      m.put("minecraft:respawn_anchor", 52_000.0);
      m.put("minecraft:glowstone", 3_000.0);
      m.put("minecraft:wither_skeleton_skull", 240_000.0);
      m.put("minecraft:dragon_head", 480_000.0);
      m.put("minecraft:tipped_arrow", 4_800.0);
      m.put("minecraft:arrow", 200.0);
      m.put("minecraft:enchanted_book", 160_000.0);
      m.put("minecraft:potion", 35_000.0);
      m.put("minecraft:splash_potion", 48_000.0);
      m.put("minecraft:creeper_spawn_egg", 340_000.0);
      m.put("minecraft:spawner", 1_900_000.0);
      m.put("minecraft:iron_block", 6_000.0);
      m.put("minecraft:gold_block", 12_500.0);
      m.put("minecraft:emerald_block", 24_000.0);
      m.put("minecraft:firework_rocket", 1_200.0);
      m.put("minecraft:chorus_fruit", 2_000.0);
      m.put("minecraft:popped_chorus_fruit", 120_000.0);
      m.put("minecraft:dried_kelp", 65_000.0);
      m.put("minecraft:ender_eye", 180_000.0);
      m.put("minecraft:sugar", 90_000.0);
      m.put("minecraft:phantom_membrane", 210_000.0);
      m.put("minecraft:fire_charge", 150_000.0);
      m.put("minecraft:snowball", 85_000.0);
      return m;
   }

   private record ParsedLot(double unitPrice, double totalPrice, String currency, String seller) {
   }

   private record Estimate(double unitPrice, boolean lowConfidence) {
   }

   private static final class Sample {
      double p;
      String s;
      long t;

      Sample() {
      }

      Sample(double p, String s, long t) {
         this.p = p;
         this.s = s;
         this.t = t;
      }
   }
}
