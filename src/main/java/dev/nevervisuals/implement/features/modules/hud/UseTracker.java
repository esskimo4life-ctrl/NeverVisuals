package dev.nevervisuals.implement.features.modules.hud;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.packet.PacketEvent;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.api.event.events.world.PlayerLeaveWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.api.notification.NotificationService;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class UseTracker extends Module {
   private static final long MIN_COOLDOWN_ALERT_MS = 7000L;
   private static final Pattern RGBA_PATTERN = Pattern.compile("\\$\\{rgba\\((\\d+),(\\d+),(\\d+),(\\d+)\\)\\}([^$]*)");
   private static final String[] ROMAN_NUMERALS = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

   private static final String POTION_CRACKER_RICH = "${rgba(255,20,147,0)}[${rgba(231,41,152,0)}★${rgba(208,62,157,0)}]${rgba(185,84,162,0)} ${rgba(162,105,167,0)}Х${rgba(139,126,172,0)}л${rgba(115,148,178,0)}о${rgba(92,169,183,0)}п${rgba(69,190,188,0)}у${rgba(46,212,193,0)}ш${rgba(23,233,198,0)}к${rgba(0,255,204,0)}а";
   private static final String POTION_RADIATION_RICH = "${rgba(255,247,58,0)}[${rgba(248,247,58,0)}★${rgba(242,247,58,0)}]${rgba(235,248,58,0)} ${rgba(229,248,58,0)}З${rgba(223,249,59,0)}е${rgba(216,249,59,0)}л${rgba(210,250,59,0)}ь${rgba(204,250,59,0)}е${rgba(197,251,60,0)} ${rgba(191,251,60,0)}Р${rgba(185,252,60,0)}а${rgba(178,252,60,0)}д${rgba(172,253,61,0)}и${rgba(166,253,61,0)}а${rgba(159,254,61,0)}ц${rgba(153,254,61,0)}и${rgba(147,255,62,0)}и";
   private static final String POTION_HOLY_RICH = "${rgba(255,255,203,0)}[${rgba(255,254,192,0)}★${rgba(255,254,181,0)}]${rgba(255,254,170,0)} ${rgba(255,254,159,0)}С${rgba(255,254,148,0)}в${rgba(255,254,137,0)}я${rgba(255,254,126,0)}т${rgba(255,254,115,0)}а${rgba(255,254,104,0)}я${rgba(255,254,93,0)} ${rgba(255,254,82,0)}в${rgba(255,254,71,0)}о${rgba(255,254,60,0)}д${rgba(255,254,50,0)}а";
   private static final String POTION_WRATH_RICH = "${rgba(139,0,0,0)}[${rgba(147,10,0,0)}★${rgba(155,20,0,0)}]${rgba(163,30,0,0)} ${rgba(172,40,0,0)}З${rgba(180,50,0,0)}е${rgba(188,60,0,0)}л${rgba(197,70,0,0)}ь${rgba(205,80,0,0)}е${rgba(213,89,0,0)} ${rgba(221,100,0,0)}Г${rgba(230,109,0,0)}н${rgba(238,120,0,0)}е${rgba(246,129,0,0)}в${rgba(255,140,0,0)}а";
   private static final String POTION_PALADIN_RICH = "${rgba(209,255,91,0)}[${rgba(209,255,91,0)}★${rgba(209,255,91,0)}]${rgba(209,255,91,0)} ${rgba(209,255,91,0)}З${rgba(209,255,91,0)}е${rgba(209,255,91,0)}л${rgba(209,255,91,0)}ь${rgba(209,255,91,0)}е${rgba(209,255,91,0)} ${rgba(209,255,91,0)}П${rgba(209,255,91,0)}а${rgba(209,255,91,0)}л${rgba(209,255,91,0)}л${rgba(209,255,91,0)}а${rgba(209,255,91,0)}д${rgba(209,255,91,0)}и${rgba(209,255,91,0)}н${rgba(209,255,91,0)}а";
   private static final String POTION_ASSASSIN_RICH = "${rgba(65,67,69,0)}[${rgba(68,63,64,0)}★${rgba(72,59,60,0)}]${rgba(76,55,56,0)} ${rgba(79,51,52,0)}З${rgba(83,47,48,0)}е${rgba(87,43,44,0)}л${rgba(90,39,40,0)}ь${rgba(94,35,36,0)}е${rgba(98,31,32,0)} ${rgba(102,27,28,0)}А${rgba(105,23,24,0)}с${rgba(109,19,20,0)}с${rgba(113,15,16,0)}а${rgba(116,11,12,0)}с${rgba(120,7,8,0)}и${rgba(124,3,4,0)}н${rgba(128,0,0,0)}а";
   private static final String POTION_SLEEP_RICH = "${rgba(63,13,154,0)}[${rgba(66,23,160,0)}★${rgba(69,33,166,0)}]${rgba(72,43,172,0)} ${rgba(75,53,178,0)}С${rgba(79,64,184,0)}н${rgba(82,74,190,0)}о${rgba(85,84,196,0)}т${rgba(88,94,202,0)}в${rgba(92,105,208,0)}о${rgba(95,115,214,0)}р${rgba(98,125,220,0)}н${rgba(101,135,226,0)}о${rgba(105,146,233,0)}е";

   public final BooleanSetting brokenTotems = new BooleanSetting("setting.usetracker.brokentotems.name", "setting.usetracker.brokentotems.desc")
      .setValue(true);
   public final BooleanSetting usedItems = new BooleanSetting("setting.usetracker.useditems.name", "setting.usetracker.useditems.desc")
      .setValue(true);
   public final BooleanSetting cooldownReady = new BooleanSetting("setting.usetracker.cooldownready.name", "setting.usetracker.cooldownready.desc")
      .setValue(true);
   public final BooleanSetting specialPotions = new BooleanSetting("setting.usetracker.specialpotions.name", "setting.usetracker.specialpotions.desc")
      .setValue(true);
   public final BooleanSetting expiringEffects = new BooleanSetting("setting.usetracker.expiringeffects.name", "setting.usetracker.expiringeffects.desc")
      .setValue(true);
   public final BooleanSetting showChat = new BooleanSetting("setting.usetracker.showchat.name", "setting.usetracker.showchat.desc")
      .setValue(true);
   public final BooleanSetting showNotify = new BooleanSetting("setting.usetracker.shownotify.name", "setting.usetracker.shownotify.desc")
      .setValue(true);

   private final Set<Integer> usingPlayers = new HashSet<>();
   private final Map<String, ItemStack> coolingDownStacks = new HashMap<>();
   private final Map<String, Long> cooldownStartTimes = new HashMap<>();
   private final Map<Holder<MobEffect>, MobEffectInstance> trackedEffects = new HashMap<>();
   private final Map<String, int[]> potionColors = new LinkedHashMap<>();
   private final Map<String, List<Map.Entry<Holder<MobEffect>, int[]>>> potionEffects = new LinkedHashMap<>();
   private ClientLevel lastLevel;

   public static UseTracker getInstance() {
      return Instance.get(UseTracker.class);
   }

   public UseTracker() {
      super("module.usetracker.name", ModuleCategory.HUD);
      this.setup(this.brokenTotems, this.usedItems, this.cooldownReady, this.specialPotions, this.expiringEffects, this.showChat, this.showNotify);

      this.potionColors.put(POTION_CRACKER_RICH, new int[]{0xFF69B4});
      this.potionColors.put(POTION_RADIATION_RICH, new int[]{0x32CD32});
      this.potionColors.put(POTION_HOLY_RICH, new int[]{0xFFFFFF});
      this.potionColors.put(POTION_WRATH_RICH, new int[]{0x993233});
      this.potionColors.put(POTION_PALADIN_RICH, new int[]{0x00FFFF});
      this.potionColors.put(POTION_ASSASSIN_RICH, new int[]{0x333333});
      this.potionColors.put(POTION_SLEEP_RICH, new int[]{0x0000FE});

      this.potionEffects.put("[★] Хлопушка", List.of(
         Map.entry(MobEffects.SLOWNESS, new int[]{200, 9}),
         Map.entry(MobEffects.SPEED, new int[]{300, 4}),
         Map.entry(MobEffects.BLINDNESS, new int[]{100, 9}),
         Map.entry(MobEffects.GLOWING, new int[]{3600, 0})
      ));
      this.potionEffects.put("[★] Зелье Радиации", List.of(
         Map.entry(MobEffects.POISON, new int[]{1200, 1}),
         Map.entry(MobEffects.WITHER, new int[]{1200, 1}),
         Map.entry(MobEffects.SLOWNESS, new int[]{1800, 2}),
         Map.entry(MobEffects.HUNGER, new int[]{1200, 4}),
         Map.entry(MobEffects.GLOWING, new int[]{2400, 0})
      ));
      this.potionEffects.put("[★] Святая вода", List.of(
         Map.entry(MobEffects.REGENERATION, new int[]{900, 1}),
         Map.entry(MobEffects.INVISIBILITY, new int[]{12000, 1}),
         Map.entry(MobEffects.INSTANT_HEALTH, new int[]{0, 2})
      ));
      this.potionEffects.put("[★] Зелье Гнева", List.of(
         Map.entry(MobEffects.STRENGTH, new int[]{600, 4}),
         Map.entry(MobEffects.SLOWNESS, new int[]{600, 3})
      ));
      this.potionEffects.put("[★] Зелье Палладина", List.of(
         Map.entry(MobEffects.RESISTANCE, new int[]{12000, 0}),
         Map.entry(MobEffects.FIRE_RESISTANCE, new int[]{12000, 0}),
         Map.entry(MobEffects.HEALTH_BOOST, new int[]{1200, 2}),
         Map.entry(MobEffects.INVISIBILITY, new int[]{18000, 2})
      ));
      this.potionEffects.put("[★] Зелье Ассасина", List.of(
         Map.entry(MobEffects.STRENGTH, new int[]{1200, 3}),
         Map.entry(MobEffects.SPEED, new int[]{6000, 2}),
         Map.entry(MobEffects.HASTE, new int[]{1200, 0}),
         Map.entry(MobEffects.INSTANT_DAMAGE, new int[]{0, 1})
      ));
      this.potionEffects.put("[★] Снотворное", List.of(
         Map.entry(MobEffects.WEAKNESS, new int[]{1800, 1}),
         Map.entry(MobEffects.MINING_FATIGUE, new int[]{200, 1}),
         Map.entry(MobEffects.WITHER, new int[]{1800, 2}),
         Map.entry(MobEffects.BLINDNESS, new int[]{200, 0})
      ));
   }

   @Override
   public void deactivate() {
      this.clearState();
      super.deactivate();
   }

   @EventHandler
   public void onWorldJoin(PlayerJoinWorldEvent event) {
      this.clearState();
   }

   @EventHandler
   public void onWorldLeave(PlayerLeaveWorldEvent event) {
      this.clearState();
   }

   private void clearState() {
      this.usingPlayers.clear();
      this.coolingDownStacks.clear();
      this.cooldownStartTimes.clear();
      this.trackedEffects.clear();
      this.lastLevel = null;
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.level == null) {
         return;
      }

      if (mc.level != this.lastLevel) {
         this.clearState();
         this.lastLevel = mc.level;
      }

      if (this.usedItems.isValue()) {
         for (AbstractClientPlayer player : mc.level.players()) {
            if (player.getUUID().equals(mc.player.getUUID())) {
               continue;
            }
            if (player.isUsingItem() && !player.getUseItem().isEmpty()) {
               if (player.getUseItemRemainingTicks() <= 1 && this.usingPlayers.add(player.getId())) {
                  MutableComponent msg = player.getDisplayName().copy()
                     .append(Component.literal(" использовал ").withStyle(ChatFormatting.GRAY))
                     .append(formatItemStack(player.getUseItem().copyWithCount(1)));
                  this.dispatchMessage(msg);
               }
            } else {
               this.usingPlayers.remove(player.getId());
            }
         }
      }

      if (this.cooldownReady.isValue()) {
         Map<String, ItemStack> currentItems = new HashMap<>();
         for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (!stack.isEmpty()) {
               currentItems.putIfAbsent(stripFormatting(stack.getHoverName().getString()), stack);
            }
            BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
            if (bundle != null) {
               bundle.itemCopyStream().forEach(inner -> {
                  if (!inner.isEmpty()) {
                     currentItems.putIfAbsent(stripFormatting(inner.getHoverName().getString()), inner);
                  }
               });
            }
         }

         long now = System.currentTimeMillis();
         for (Map.Entry<String, ItemStack> entry : this.coolingDownStacks.entrySet()) {
            String key = entry.getKey();
            if (currentItems.containsKey(key)
               && !mc.player.getCooldowns().isOnCooldown(entry.getValue())
               && now - this.cooldownStartTimes.getOrDefault(key, now) > MIN_COOLDOWN_ALERT_MS) {
               MutableComponent msg = formatItemStack(currentItems.get(key).copyWithCount(1))
                  .append(Component.literal(" вышел из кд").withStyle(ChatFormatting.GREEN));
               this.dispatchMessage(msg);
            }
         }

         this.coolingDownStacks.clear();
         for (Map.Entry<String, ItemStack> entry : currentItems.entrySet()) {
            if (mc.player.getCooldowns().isOnCooldown(entry.getValue())) {
               this.coolingDownStacks.put(entry.getKey(), entry.getValue());
            }
         }

         this.cooldownStartTimes.keySet().retainAll(this.coolingDownStacks.keySet());
         for (String key : this.coolingDownStacks.keySet()) {
            this.cooldownStartTimes.putIfAbsent(key, now);
         }
      } else {
         this.coolingDownStacks.clear();
         this.cooldownStartTimes.clear();
      }

      if (this.expiringEffects.isValue()) {
         for (Map.Entry<Holder<MobEffect>, MobEffectInstance> entry : this.trackedEffects.entrySet()) {
            if (mc.player.getEffect(entry.getKey()) == null) {
               MobEffect eff = entry.getValue().getEffect().value();
               MutableComponent msg = Component.literal(eff.getDisplayName().getString())
                  .setStyle(Style.EMPTY.withColor(eff.getColor() & 0xFFFFFF))
                  .append(Component.literal(" пропал").withStyle(ChatFormatting.RED));
               this.dispatchMessage(msg);
            }
         }

         this.trackedEffects.clear();
         for (MobEffectInstance inst : mc.player.getActiveEffects()) {
            Holder<MobEffect> type = inst.getEffect();
            if (type.equals(MobEffects.STRENGTH)
               || type.equals(MobEffects.SPEED)
               || type.equals(MobEffects.RESISTANCE)
               || type.equals(MobEffects.WEAKNESS)) {
               this.trackedEffects.put(type, inst);
            }
         }
      } else {
         this.trackedEffects.clear();
      }
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (!this.isEnabled() || event.getType() != PacketEvent.Type.RECEIVE || mc.level == null) {
         return;
      }

      if (this.brokenTotems.isValue()
         && event.getPacket() instanceof ClientboundEntityEventPacket packet
         && packet.getEventId() == 35) {
         mc.execute(() -> {
            if (!this.isEnabled() || mc.level == null) {
               return;
            }
            if (packet.getEntity(mc.level) instanceof Player player) {
               ItemStack usedTotem = player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)
                  ? player.getOffhandItem()
                  : (player.getMainHandItem().is(Items.TOTEM_OF_UNDYING) ? player.getMainHandItem() : Items.TOTEM_OF_UNDYING.getDefaultInstance());
               MutableComponent msg = player.getDisplayName().copy()
                  .append(Component.literal(" потерял ").withStyle(ChatFormatting.RED))
                  .append(formatItemStack(usedTotem.copyWithCount(1)));
               this.dispatchMessage(msg);
            }
         });
      } else if (this.specialPotions.isValue() && event.getPacket() instanceof ClientboundLevelEventPacket packet) {
         int type = packet.getType();
         if (type != 2002 && type != 2007) {
            return;
         }
         int rgb = packet.getData();
         String richTitle = this.matchPotionTitle(rgb);
         if (richTitle == null) {
            return;
         }

         Vec3 impact = Vec3.atCenterOf(packet.getPos());
         mc.execute(() -> {
            if (!this.isEnabled() || mc.level == null) {
               return;
            }
            MutableComponent renderedTitle = parseRichText(richTitle);
            String plainTitle = renderedTitle.getString();
            List<Map.Entry<Holder<MobEffect>, int[]>> effects = this.potionEffects.getOrDefault(plainTitle, List.of());

            for (AbstractClientPlayer player : mc.level.players()) {
               if (!player.isAlive() || player.distanceToSqr(impact) > 64.0) {
                  continue;
               }
               AABB box = player.getBoundingBox();
               double dx = impact.x - Mth.clamp(impact.x, box.minX, box.maxX);
               double dy = impact.y - Mth.clamp(impact.y, box.minY, box.maxY);
               double dz = impact.z - Mth.clamp(impact.z, box.minZ, box.maxZ);
               double factor = 1.0 - Math.sqrt(dx * dx + dy * dy + dz * dz) / 4.0;
               if (factor <= 0.0) {
                  continue;
               }

               int percent = Mth.clamp((int)Math.round(factor * 100.0), 0, 100);
               int pctColor = percent <= 50
                  ? ColorUtil.overCol(0xFF4444, 0xFFD67C, percent / 50.0F)
                  : ColorUtil.overCol(0xFFD67C, 0x45FD85, (percent - 50) / 50.0F);

               MutableComponent shortMsg = player.getDisplayName().copy()
                  .append(Component.literal(" -> ").withStyle(ChatFormatting.GRAY))
                  .append(parseRichText(richTitle))
                  .append(Component.literal(" " + percent + "%").setStyle(Style.EMPTY.withColor(pctColor & 0xFFFFFF)));

               MutableComponent chatMsg = Component.empty().append(shortMsg);
               for (Map.Entry<Holder<MobEffect>, int[]> effEntry : effects) {
                  int baseTicks = effEntry.getValue()[0];
                  int amp = effEntry.getValue()[1];
                  int durationTicks = baseTicks == 0 ? 0 : Math.max(0, Mth.floor(baseTicks * factor + 0.5));
                  if (baseTicks > 0 && durationTicks <= 20) {
                     continue;
                  }
                  MobEffect eff = effEntry.getKey().value();
                  String levelSuffix = amp > 0 ? " " + ROMAN_NUMERALS[Math.min(amp, ROMAN_NUMERALS.length - 1)] : "";
                  String durText = baseTicks == 0
                     ? " — сразу"
                     : " (" + (durationTicks / 1200) + ":" + String.format("%02d", (durationTicks / 20) % 60) + ")";
                  chatMsg.append(Component.literal("\n  • ").withStyle(ChatFormatting.DARK_GRAY))
                     .append(Component.literal(eff.getDisplayName().getString() + levelSuffix).setStyle(Style.EMPTY.withColor(eff.getColor() & 0xFFFFFF)))
                     .append(Component.literal(durText).withStyle(ChatFormatting.GRAY));
               }

               this.dispatchMessage(shortMsg, chatMsg);
            }
         });
      }
   }

   private String matchPotionTitle(int data) {
      int rgb = data & 0xFFFFFF;
      for (Map.Entry<String, int[]> entry : this.potionColors.entrySet()) {
         for (int target : entry.getValue()) {
            if ((target & 0xFFFFFF) == rgb) {
               return entry.getKey();
            }
         }
      }
      int r = (rgb >> 16) & 0xFF;
      int g = (rgb >> 8) & 0xFF;
      int b = rgb & 0xFF;
      if (Math.abs(r - g) <= 10 && Math.abs(g - b) <= 10 && Math.abs(r - b) <= 10 && r >= 14 && r <= 88) {
         return POTION_ASSASSIN_RICH;
      }
      return null;
   }

   private void dispatchMessage(MutableComponent msg) {
      this.dispatchMessage(msg, msg);
   }

   private void dispatchMessage(MutableComponent notifyMsg, MutableComponent chatMsg) {
      if (this.showNotify.isValue()) {
         NotificationService notifications = NotificationService.getInstance();
         if (notifications != null) {
            notifications.show(notifyMsg, 4500L);
         }
      }
      if (this.showChat.isValue() && mc.gui != null && mc.gui != null) {
         int accent = HudStyleRenderer.getAccentColor() & 0xFFFFFF;
         MutableComponent full = Component.literal("[UseTracker] ")
            .setStyle(Style.EMPTY.withColor(accent))
            .append(chatMsg);
         mc.gui.getChat().addMessage(full);
      }
   }

   private static MutableComponent formatItemStack(ItemStack stack) {
      MutableComponent out = Component.empty();
      out.append(stack.getHoverName().copy().withStyle(style ->
         style.getColor() == null ? style.withColor(stack.getRarity().color()) : style
      ));
      if (stack.getCount() > 1) {
         out.append(Component.literal(" [").withStyle(ChatFormatting.GRAY))
            .append(Component.literal(String.valueOf(stack.getCount())).withStyle(ChatFormatting.WHITE))
            .append(Component.literal("]").withStyle(ChatFormatting.GRAY));
      }
      return out;
   }

   private static MutableComponent parseRichText(String rich) {
      MutableComponent out = Component.empty();
      Matcher m = RGBA_PATTERN.matcher(rich);
      while (m.find()) {
         int r = Integer.parseInt(m.group(1));
         int g = Integer.parseInt(m.group(2));
         int b = Integer.parseInt(m.group(3));
         out.append(Component.literal(m.group(5)).setStyle(Style.EMPTY.withColor((r << 16) | (g << 8) | b)));
      }
      return out;
   }

   private static String stripFormatting(String s) {
      String stripped = ChatFormatting.stripFormatting(s);
      return stripped != null ? stripped : s;
   }
}
