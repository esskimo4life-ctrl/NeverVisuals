package dev.nevervisuals.implement.features.modules.client;

import java.util.ArrayList;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.feature.module.setting.implement.*;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;

public class AuctionHelper extends Module {
   private static final Pattern PRICE_PER_ONE = Pattern.compile("(?iu)(?:цена\\s+за\\s+1\\s*(?:ед|шт)\\.?|за\\s+(?:1|одну)\\s*(?:ед|шт)\\.?|price\\s*(?:each|per\\s*1))\\D*([\\d\\s\\u00A0,_.'’]+(?:[.,]\\d+)?)\\s*(млн|тыс|млрд|[kкmмbб]?)\\s*([¤$]?)");
   private static final Pattern PRICE_LINE = Pattern.compile("(?iu)(?:цена|price|стоимость|монет)\\D*(\\d+(?:[\\s\\u00A0,_.'’]\\d+)*(?:[.,]\\d+)?)\\s*(млн|тыс|млрд|[kкmмbб]?)");
   private static final Pattern PRICE_CURRENCY = Pattern.compile("(?iu)([\\d][\\d\\s\\u00A0,_.'’]*(?:[.,]\\d+)?)\\s*(млн|тыс|млрд|[kкmмbб]?)\\s*([¤$])|\\$\\s*([\\d][\\d\\s\\u00A0,_.'’]*(?:[.,]\\d+)?)\\s*(млн|тыс|млрд|[kкmмbб]?)");
   private static final Pattern BALANCE_LINE = Pattern.compile("(?iu)(?:баланс|монет|деньги|money|balance|¤|\\$)\\D*([\\d][\\d\\s\\u00A0,_.'’]*(?:[.,]\\d+)?)\\s*(млн|тыс|млрд|[kкmмbб]?)");
   private static final Pattern BUYER_LINE = Pattern.compile("(?iu)(?:цена\\s+скупщика|скупщик|продать\\s+скупщику|продажа\\s+скупщику)");
   private static final Pattern EXPIRED = Pattern.compile("(?iuU)(?:^|\\W)(?:ист[её]к(?:ло|ла|ли)?|просрочен(?:а|о|ы)?|expired|outdated)(?:\\W|$)");

   private final SelectSetting server = new SelectSetting("setting.auchelper.server.name", "setting.auchelper.server.desc")
      .value("FunTime", "HolyWorld")
      .selected("FunTime");
   private final BooleanSetting priceForOneItem = new BooleanSetting("setting.auchelper.perone.name", "setting.auchelper.perone.desc").setValue(true);
   private final BooleanSetting dimExpired = new BooleanSetting("setting.auchelper.expired.name", "setting.auchelper.expired.desc").setValue(true);
   private final BooleanSetting highlightTop3 = new BooleanSetting("setting.auchelper.top3.name", "setting.auchelper.top3.desc").setValue(true);
   private final BooleanSetting byBalance = new BooleanSetting("setting.auchelper.bybalance.name", "setting.auchelper.bybalance.desc").setValue(true);

   private final BooleanSetting relist = new BooleanSetting("Авто перевыставление", "Только FunTime").setValue(false);
   private final SelectSetting method = new SelectSetting("Способ", "Через хранилище или команду")
      .value("Меню", "Команда").selected("Меню").visible(relist::isValue);
   private final ValueSetting interval = new ValueSetting("Интервал, сек", "Частота перевыставления").setValue(150).range(30,600).visible(relist::isValue);
   private final TextSetting command = new TextSetting("Команда", "Команда сервера для повторной публикации")
      .setText("/ah resell").visible(() -> relist.isValue() && method.isSelected("Команда"));
   private final BooleanSetting listing = new BooleanSetting("Выставление по бинду", "Продажа выбранного стака на FunTime").setValue(false);
   private final BindSetting sellKey = new BindSetting("Выставить лот", "Один лот за нажатие").setKey(-1).visible(listing::isValue);
   private final TextSetting item = new TextSetting("Предмет", "ID предмета").setText("").visible(listing::isValue);
   private final TextSetting price = new TextSetting("Цена лота", "Цена всего стака").setText("").setMax(10).visible(listing::isValue);
   private final ValueSetting count = new ValueSetting("Количество", "Должно совпадать с количеством в руке").setValue(1).range(1,99).visible(listing::isValue);
   private final ValueSetting delay = new ValueSetting("Задержка, сек", "Пауза перед продажей").setValue(.5F).range(.5F,5).visible(listing::isValue);
   private final ButtonSetting capture = new ButtonSetting("Взять предмет из руки", "Запомнить предмет и количество").onClick(() -> {
      if (mc.player==null) return;
      var stack=mc.player.getMainHandItem();
      if (stack.isEmpty()) return;
      item.setText(itemId(stack));
      count.setValue(stack.getCount());
   }).visible(listing::isValue);

   private static String itemId(ItemStack stack) {
      return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
   }

   private boolean onFunTime() {
      var target=mc.getCurrentServer();
      if (!server.isSelected("FunTime") || target==null || target.ip==null || mc.player==null || mc.getConnection()==null) return false;
      String host=target.ip.toLowerCase(Locale.ROOT).split(":",2)[0];
      return host.equals("funtime.su") || host.endsWith(".funtime.su") || host.equals("funtime.me") || host.endsWith(".funtime.me");
   }

   private long nextRelist, menuExpiry, sellAt;
   private int menuPhase;
   private Object session;
   private ItemStack pending;
   private String pendingPrice;

   private boolean matches(ItemStack stack) {
      return !stack.isEmpty() && stack.getCount()==Math.round(count.getValue()) && itemId(stack).equals(item.getText().trim())
         && price.getText().matches("[1-9][0-9]{0,9}");
   }

   @EventHandler public void sell(KeyEvent key) {
      if (!isEnabled() || !listing.isValue() || sellKey.getKey()<0 || !key.isKeyDown(sellKey.getKey()) || !onFunTime()
         || pending!=null || menuPhase!=0) return;
      var hand=mc.player.getMainHandItem();
      if (!matches(hand)) return;
      session=mc.getConnection();
      pending=hand.copy();
      pendingPrice=price.getText();
      sellAt=System.currentTimeMillis()+Math.round(1000*delay.getValue());
   }

   @Override public void deactivate() {
      session=null;
      pending=null;
      menuPhase=0;
      nextRelist=0;
   }

   @EventHandler public void leave(dev.nevervisuals.api.event.events.world.PlayerLeaveWorldEvent event) { deactivate(); }

   @EventHandler public void auctionTick(TickEvent event) {
      if (!listing.isValue() && !relist.isValue()) { deactivate(); return; }
      if (!isEnabled() || !onFunTime() || session!=mc.getConnection()) {
         deactivate();
         session=mc.getConnection();
         return;
      }
      long now=System.currentTimeMillis();
      var screen=mc.screen;
      if (pending!=null) {
         var hand=mc.player.getMainHandItem();
         if (screen!=null || !listing.isValue() || !matches(hand) || !price.getText().equals(pendingPrice)
            || !ItemStack.matches(hand,pending) || now>sellAt+1500) pending=null;
         else if (now>=sellAt) {
            pending=null;
            mc.getConnection().sendCommand("ah sell "+pendingPrice);
         }
         return;
      }
      if (!relist.isValue()) { nextRelist=0; menuPhase=0; return; }
      if (menuPhase!=0) {
         if (now>menuExpiry || !method.isSelected("Меню")) { menuPhase=0; return; }
         if (screen instanceof AbstractContainerScreen<?> container) navigate(container);
         return;
      }
      long period=Math.round(1000*interval.getValue());
      if (nextRelist==0 || nextRelist>now+period) nextRelist=now+period;
      if (screen!=null || now<nextRelist) return;
      nextRelist=now+period;
      if (method.isSelected("Команда")) {
         String cmd=command.getText().trim().replaceFirst("^/","");
         if (cmd.matches("ah [a-zA-Z_]+")) mc.getConnection().sendCommand(cmd);
      } else {
         menuPhase=1;
         menuExpiry=now+5000;
         mc.getConnection().sendCommand("ah");
      }
   }

   private void navigate(AbstractContainerScreen<?> screen) {
      if (mc.gameMode==null || !screen.getMenu().getCarried().isEmpty()) return;
      String title=screen.getTitle().getString().toLowerCase(Locale.ROOT);
      boolean storage=title.contains("хранилище");
      if (!storage && (menuPhase!=1 || !title.contains("аукцион"))) return;
      var menu=screen.getMenu();
      int end=menu.slots.size()-36;
      if (end<9) return;
      for (int index=end-9; index<end; index++) {
         var stack=menu.slots.get(index).getItem();
         if (stack.isEmpty()) continue;
         String label=ColorUtil.FORMATTING_CODE_PATTERN.matcher(stack.getHoverName().getString()).replaceAll("").toLowerCase(Locale.ROOT);
         if (!label.contains(storage ? "перевыставить предметы" : "хранилище")) continue;
         menuPhase=storage ? 0 : 2;
         mc.gameMode.handleInventoryMouseClick(menu.containerId,index,0,net.minecraft.world.inventory.ClickType.PICKUP,mc.player);
         if (storage && mc.screen==screen) mc.player.closeContainer();
         return;
      }
   }

   private AbstractContainerScreen<?> cachedScreen;
   private long lastScanMs = 0L;
   private final Map<Integer, Integer> slotColors = new HashMap<>();

   public static AuctionHelper getInstance() {
      return Instance.get(AuctionHelper.class);
   }

   @Override
   public java.util.List<net.minecraft.resources.Identifier> getMenuIcons() {
      return java.util.List.of(dev.nevervisuals.implement.menu.styled.UiIcons.SERVER_FUNTIME, dev.nevervisuals.implement.menu.styled.UiIcons.SERVER_HOLYWORLD);
   }

   @Override
   public net.minecraft.resources.Identifier getIcon() {
      return this.server.isSelected("HolyWorld")
         ? dev.nevervisuals.implement.menu.styled.UiIcons.SERVER_HOLYWORLD
         : dev.nevervisuals.implement.menu.styled.UiIcons.SERVER_FUNTIME;
   }

   public AuctionHelper() {
      super("module.auctionhelper.name", ModuleCategory.CLIENT);
      this.setup(this.server, this.priceForOneItem, this.dimExpired, this.highlightTop3, this.byBalance,
         relist,method,interval,command,listing,sellKey,capture,item,count,price,delay);
   }

   public void renderSlotHighlight(AbstractContainerScreen<?> screen, GuiGraphics context, Slot slot, int x, int y) {
      if (!this.isEnabled() || screen == null || slot == null || !slot.hasItem()) {
         return;
      }
      if (!this.isAuctionScreen(screen)) {
         return;
      }
      long now = System.currentTimeMillis();
      if (screen != this.cachedScreen || now - this.lastScanMs > 150L) {
         this.scanAuctionSlots(screen);
         this.cachedScreen = screen;
         this.lastScanMs = now;
      }

      Integer color = this.slotColors.get(slot.index);
      if (color != null) {
         context.fill(x, y, x + 16, y + 16, color);
      }
   }

   private boolean isAuctionScreen(AbstractContainerScreen<?> screen) {
      String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
      return title.contains("аукцион") || title.contains("auction") || title.contains("ah ") || title.contains("/ah") || title.contains("поиск:");
   }

   private void scanAuctionSlots(AbstractContainerScreen<?> screen) {
      this.slotColors.clear();
      List<SlotPrice> priced = new ArrayList<>();

      for (Slot slot : screen.getMenu().slots) {
         if (slot.container == mc.player.getInventory()) {
            continue;
         }
         ItemStack stack = slot.getItem();
         if (stack.isEmpty()) {
            continue;
         }
         ItemLore lore = stack.get(DataComponents.LORE);
         if (lore == null) {
            continue;
         }
         boolean expired = false;
         double perOne = -1.0;
         double total = -1.0;

         for (Component line : lore.lines()) {
            String plain = ColorUtil.FORMATTING_CODE_PATTERN.matcher(line.getString()).replaceAll("").trim();
            if (plain.isEmpty()) {
               continue;
            }
            String lower = plain.toLowerCase(Locale.ROOT);
            if (!lower.contains("истекает") && !lower.contains("истечет") && !lower.contains("истечёт")
               && EXPIRED.matcher(plain).find()) {
               expired = true;
            }
            if (BUYER_LINE.matcher(plain).find()) {
               continue;
            }
            if (perOne < 0.0) {
               Matcher pm = PRICE_PER_ONE.matcher(plain);
               if (pm.find()) {
                  perOne = this.parseNum(pm.group(1), pm.group(2));
                  continue;
               }
            }
            if (total < 0.0) {
               double p = this.extractPrice(plain);
               if (p > 0.0) {
                  total = p;
               }
            }
         }

         if (expired && this.dimExpired.isValue()) {
            this.slotColors.put(slot.index, 0x77EF4444);
            continue;
         }

         int count = Math.max(1, stack.getCount());
         if (perOne <= 0.0 && total > 0.0) {
            perOne = total / count;
         } else if (total <= 0.0 && perOne > 0.0) {
            total = perOne * count;
         }
         if (total > 0.0) {
            double rankPrice = this.priceForOneItem.isValue() ? perOne : total;
            priced.add(new SlotPrice(slot.index, rankPrice, total));
         }
      }

      List<SlotPrice> candidates = priced;
      if (this.byBalance.isValue()) {
         double balance = this.detectPlayerBalance();
         if (balance > 0.0) {
            List<SlotPrice> affordable = new ArrayList<>();
            for (SlotPrice sp : priced) {
               if (sp.totalPrice <= balance) {
                  affordable.add(sp);
               }
            }
            if (!affordable.isEmpty()) {
               candidates = affordable;
            }
         }
      }

      candidates.sort(Comparator.comparingDouble(p -> p.unitPrice));
      if (!candidates.isEmpty()) {
         this.slotColors.put(candidates.get(0).slotIndex, 0x8822C55E);
         if (this.highlightTop3.isValue()) {
            for (int i = 1; i < Math.min(3, candidates.size()); i++) {
               this.slotColors.put(candidates.get(i).slotIndex, 0x66FACC15);
            }
         }
      }
   }

   private double detectPlayerBalance() {
      if (mc.level == null) {
         return -1.0;
      }
      Scoreboard sb = mc.level.getScoreboard();
      if (sb == null) {
         return -1.0;
      }
      Objective sidebar = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
      if (sidebar == null) {
         return -1.0;
      }
      for (PlayerScoreEntry entry : sb.listPlayerScores(sidebar)) {
         String owner = entry.owner();
         PlayerTeam team = sb.getPlayerTeam(owner);
         String raw = (team != null ? team.getPlayerPrefix().getString() : "")
            + owner
            + (team != null ? team.getPlayerSuffix().getString() : "");
         String plain = ColorUtil.FORMATTING_CODE_PATTERN.matcher(raw).replaceAll("").trim();
         if (plain.isEmpty()) {
            continue;
         }
         Matcher bm = BALANCE_LINE.matcher(plain);
         if (bm.find()) {
            double val = this.parseNum(bm.group(1), bm.group(2));
            if (val > 0.0) {
               return val;
            }
         }
      }
      return -1.0;
   }

   private double extractPrice(String plain) {
      Matcher matcher = PRICE_LINE.matcher(plain);
      if (matcher.find()) {
         double val = this.parseNum(matcher.group(1), matcher.group(2));
         if (val > 0.0) return val;
      }
      Matcher cm = PRICE_CURRENCY.matcher(plain);
      if (cm.find()) {
         if (cm.group(1) != null) {
            return this.parseNum(cm.group(1), cm.group(2));
         }
         if (cm.group(4) != null) {
            return this.parseNum(cm.group(4), cm.group(5));
         }
      }
      return -1.0;
   }

   private double parseNum(String raw, String suffixRaw) {
      if (raw == null) {
         return -1.0;
      }
      String numRaw = raw.replaceAll("[\\s\\u00A0_'’]", "");
      int lastComma = numRaw.lastIndexOf(',');
      int lastDot = numRaw.lastIndexOf('.');
      if (lastComma > lastDot && numRaw.length() - lastComma == 4 && lastDot < 0) {
         numRaw = numRaw.replace(",", "");
      } else {
         numRaw = numRaw.replace(",", "");
      }
      String suffix = suffixRaw == null ? "" : suffixRaw.toLowerCase(Locale.ROOT);
      try {
         double val = Double.parseDouble(numRaw);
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

   private record SlotPrice(int slotIndex, double unitPrice, double totalPrice) {
   }
}
