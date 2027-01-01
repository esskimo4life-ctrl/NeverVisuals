package dev.nevervisuals.implement.features.modules.hud;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.entity.EntityDamageEvent;
import dev.nevervisuals.api.event.events.entity.EntityDeathEvent;
import dev.nevervisuals.api.event.events.player.EventAttack;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Minecraft-style advancement toast notifications styled in NeverVisuals obsidian UI.
 * Tracks 12 real session milestones (kills, streaks, totem pop, sprays, marathon, sky-high, etc.).
 */
public class SessionAchievements extends Module {
   private static final float TOAST_W = 186.0F;
   private static final float TOAST_H = 38.0F;
   private static final long ATTACK_TIMEOUT_MS = 6000L;

   public final SelectSetting position = new SelectSetting("Позиция", "Где появляются уведомления об ачивках")
      .value("Справа сверху", "Слева сверху", "Сверху по центру")
      .selected("Справа сверху");

   public final ValueSetting duration = new ValueSetting("Длительность", "Сколько секунд показывать уведомление")
      .setValue(4.2F)
      .range(2.0F, 8.0F);

   public final BooleanSetting playSound = new BooleanSetting("Звук ачивки", "Приятный перезвон при получении достижения")
      .setValue(true);

   public final BooleanSetting showProgressBar = new BooleanSetting("Полоса времени", "Тонкий индикатор оставшегося времени внизу")
      .setValue(true);

   private final Set<String> unlocked = new HashSet<>();
   private final Deque<Toast> queue = new ArrayDeque<>();
   private Toast active;
   private long activeStartMs;

   private final Map<LivingEntity, Long> recentlyAttacked = new ConcurrentHashMap<>();
   private int kills = 0;
   private int streak = 0;
   private int sprays = 0;
   private int crits = 0;
   private double distanceMeters = 0.0;
   private double lastX = Double.NaN;
   private double lastZ = Double.NaN;
   private boolean wasUsingGapple = false;
   private int testIndex = 0;

   public static SessionAchievements getInstance() {
      return Instance.get(SessionAchievements.class);
   }

   public SessionAchievements() {
      super("SessionAchievements", ModuleCategory.HUD);
      ButtonSetting testBtn = new ButtonSetting("Тест ачивки", "Показывает пример уведомления о достижении")
         .onClick(this::triggerTestToast);
      ButtonSetting resetBtn = new ButtonSetting("Сброс сессии", "Обнуляет счётчики и открытые ачивки сессии")
         .onClick(this::resetSession);
      this.setup(this.position, this.duration, this.playSound, this.showProgressBar, testBtn, resetBtn);
   }

   public static void onTotemPop() {
      SessionAchievements mod = getInstance();
      if (mod != null && mod.isEnabled()) {
         mod.unlock("totem_pop", "Вторая жизнь", "Тотем спас тебя от смерти", Items.TOTEM_OF_UNDYING);
      }
   }

   public static void onSprayPlaced() {
      SessionAchievements mod = getInstance();
      if (mod != null && mod.isEnabled()) {
         mod.sprays++;
         mod.unlock("first_spray", "Уличный художник", "Нанесено первое граффити", Items.GLOW_INK_SAC);
         if (mod.sprays >= 10) {
            mod.unlock("spray_10", "Мастер стрит-арта", "Нанесено 10 граффити за сессию", Items.PAINTING);
         }
      }
   }

   private void triggerTestToast() {
      Toast[] samples = {
         new Toast("Первая кровь", "Совершено первое убийство", new ItemStack(Items.DIAMOND_SWORD)),
         new Toast("Вторая жизнь", "Тотем спас тебя от смерти", new ItemStack(Items.TOTEM_OF_UNDYING)),
         new Toast("Покоритель небес", "Высота выше 160 блоков", new ItemStack(Items.ELYTRA)),
      };
      Toast sample = samples[this.testIndex % samples.length];
      this.testIndex++;
      this.enqueue(sample);
   }

   private void resetSession() {
      this.unlocked.clear();
      this.queue.clear();
      this.active = null;
      this.recentlyAttacked.clear();
      this.kills = 0;
      this.streak = 0;
      this.sprays = 0;
      this.crits = 0;
      this.distanceMeters = 0.0;
      this.lastX = Double.NaN;
      this.lastZ = Double.NaN;
   }

   private void unlock(String id, String title, String desc, Item icon) {
      if (this.unlocked.add(id)) {
         this.enqueue(new Toast(title, desc, new ItemStack(icon)));
      }
   }

   private void enqueue(Toast toast) {
      if (this.queue.size() < 8) {
         this.queue.addLast(toast);
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.level == null) {
         return;
      }

      double x = mc.player.getX();
      double z = mc.player.getZ();
      if (!Double.isNaN(this.lastX)) {
         double step = Math.hypot(x - this.lastX, z - this.lastZ);
         if (step < 12.0) {
            this.distanceMeters += step;
         }
      }
      this.lastX = x;
      this.lastZ = z;

      if (this.distanceMeters >= 500.0) {
         this.unlock("marathon", "Марафонец", "Пройдено 500 метров за сессию", Items.FEATHER);
      }
      if (mc.player.getY() > 160.0) {
         this.unlock("sky_high", "Выше облаков", "Поднялся выше 160 блоков", Items.ELYTRA);
      }
      float hp = mc.player.getHealth();
      if (mc.player.isAlive() && hp > 0.0F && hp <= 3.0F) {
         this.unlock("iron_nerves", "Стальные нервы", "Выжил с 1.5 сердцами или меньше", Items.SHIELD);
      }
      if (!mc.player.isAlive() || hp <= 0.0F) {
         this.streak = 0;
      }

      boolean usingGapple = mc.player.isUsingItem()
         && (mc.player.getUseItem().is(Items.GOLDEN_APPLE) || mc.player.getUseItem().is(Items.ENCHANTED_GOLDEN_APPLE));
      if (this.wasUsingGapple && !usingGapple && mc.player.getAbsorptionAmount() > 0.0F) {
         this.unlock("gapple", "Золотое сердце", "Съел золотое яблоко", Items.GOLDEN_APPLE);
      }
      this.wasUsingGapple = usingGapple;
   }

   @EventHandler
   public void onAttack(EventAttack event) {
      if (!this.isEnabled() || mc.player == null || event.isPre()) {
         return;
      }
      Entity target = event.getTarget();
      if (target instanceof LivingEntity living && target != mc.player) {
         this.recentlyAttacked.put(living, System.currentTimeMillis());
         if (!mc.player.onGround() && mc.player.fallDistance > 0.0F && !mc.player.isInWater()) {
            this.crits++;
            if (this.crits >= 10) {
               this.unlock("crit_10", "Крит-машина", "Нанесено 10 критических ударов", Items.DIAMOND_AXE);
            }
         }
      }
   }

   @EventHandler
   public void onDamage(EntityDamageEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.level == null) {
         return;
      }
      Entity ent = mc.level.getEntity(event.entityId());
      if (!(ent instanceof LivingEntity living) || living == mc.player) {
         return;
      }
      int pid = mc.player.getId();
      boolean ours = event.sourceCauseId() == pid || event.sourceDirectId() == pid;
      if (!ours && event.sourceDirectId() > 0) {
         Entity direct = mc.level.getEntity(event.sourceDirectId());
         if (direct instanceof Projectile proj && proj.getOwner() != null && proj.getOwner().getId() == pid) {
            ours = true;
         }
      }
      if (ours) {
         this.recentlyAttacked.put(living, System.currentTimeMillis());
      }
   }

   @EventHandler
   public void onDeath(EntityDeathEvent event) {
      if (!this.isEnabled() || mc.player == null) {
         return;
      }
      LivingEntity ent = event.entity();
      if (ent == mc.player) {
         this.streak = 0;
         return;
      }
      Long last = this.recentlyAttacked.remove(ent);
      if (last == null || System.currentTimeMillis() - last > ATTACK_TIMEOUT_MS) {
         return;
      }
      this.kills++;
      this.streak++;
      if (this.kills >= 1) {
         this.unlock("first_kill", "Первая кровь", "Совершено первое убийство", Items.DIAMOND_SWORD);
      }
      if (this.streak >= 3) {
         this.unlock("streak_3", "В ударе", "Серия из 3 убийств подряд", Items.IRON_SWORD);
      }
      if (this.streak >= 5) {
         this.unlock("streak_5", "Неудержимый", "Серия из 5 убийств подряд", Items.NETHERITE_SWORD);
      }
      if (this.streak >= 10) {
         this.unlock("streak_10", "Легенда сервера", "Серия из 10 убийств подряд!", Items.NETHER_STAR);
      }
   }

   @EventHandler
   public void onDraw(DrawEvent event) {
      if (!this.isEnabled() || mc.options.hideGui) {
         return;
      }
      long now = System.currentTimeMillis();
      long durMs = Math.max(1500L, Math.round(this.duration.getValue() * 1000.0F));

      if (this.active == null && !this.queue.isEmpty()) {
         this.active = this.queue.pollFirst();
         this.activeStartMs = now;
         if (this.playSound.isValue() && mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.25F, 0.52F));
         }
      }
      if (this.active == null) {
         return;
      }

      long elapsed = now - this.activeStartMs;
      if (elapsed >= durMs) {
         this.active = null;
         return;
      }

      float inT = Mth.clamp(elapsed / 320.0F, 0.0F, 1.0F);
      float outT = Mth.clamp((durMs - elapsed) / 280.0F, 0.0F, 1.0F);
      float slide = Math.min(easeOutBack(inT), easeOutCubic(outT));
      float alpha = Mth.clamp(Math.min(inT * 1.4F, outT * 1.4F), 0.0F, 1.0F);
      float progress = 1.0F - Mth.clamp(elapsed / (float)durMs, 0.0F, 1.0F);

      GuiGraphics ctx = event.getDrawContext();
      var matrix = ctx.pose();
      int sw = ctx.guiWidth();
      int accent = HudStyleRenderer.getAccentColor();
      int accent2 = HudStyleRenderer.getAccentColorSecondary();

      String pos = this.position.getSelected();
      float x;
      float y = 10.0F;
      if ("Слева сверху".equals(pos)) {
         x = 10.0F - (1.0F - slide) * (TOAST_W + 24.0F);
      } else if ("Сверху по центру".equals(pos)) {
         x = (sw - TOAST_W) * 0.5F;
         y = 10.0F - (1.0F - slide) * (TOAST_H + 18.0F);
      } else {
         x = sw - TOAST_W - 10.0F + (1.0F - slide) * (TOAST_W + 24.0F);
      }

      // Soft outer glow + obsidian Minecraft-style advancement frame
      rectangle.render(
         ShapeProperties.create(matrix, x - 1.5F, y - 1.5F, TOAST_W + 3.0F, TOAST_H + 3.0F)
            .round(9.5F)
            .softness(0.5F)
            .color(UiPalette.withAlpha(accent, 0.28F * alpha))
            .build()
      );
      rectangle.render(
         ShapeProperties.create(matrix, x - 0.8F, y - 0.8F, TOAST_W + 1.6F, TOAST_H + 1.6F)
            .round(8.8F)
            .color(UiPalette.withAlpha(accent, 0.62F * alpha))
            .build()
      );
      rectangle.render(
         ShapeProperties.create(matrix, x, y, TOAST_W, TOAST_H)
            .round(8.0F)
            .color(UiPalette.withAlpha(0xFF0C0E17, 0.94F * alpha))
            .build()
      );
      // Shimmer top hairline
      rectangle.render(
         ShapeProperties.create(matrix, x + 8.0F, y, TOAST_W - 16.0F, 1.3F)
            .round(0.65F)
            .color(
               UiPalette.withAlpha(accent, 0.9F * alpha),
               UiPalette.withAlpha(accent2, 0.9F * alpha),
               UiPalette.withAlpha(accent2, 0.9F * alpha),
               UiPalette.withAlpha(accent, 0.9F * alpha)
            )
            .build()
      );

      // Left item icon tile
      float tileX = x + 6.0F;
      float tileY = y + 6.0F;
      rectangle.render(
         ShapeProperties.create(matrix, tileX, tileY, 26.0F, 26.0F)
            .round(6.5F)
            .color(UiPalette.withAlpha(accent, 0.16F * alpha))
            .build()
      );
      ctx.renderItem(this.active.icon, Math.round(tileX + 5.0F), Math.round(tileY + 5.0F));

      // Header + title + subtitle
      FontRenderer headerFont = Fonts.getSize(8, Fonts.Type.SF_BOLD);
      FontRenderer titleFont = Fonts.getSize(11, Fonts.Type.SF_BOLD);
      FontRenderer descFont = Fonts.getSize(9, Fonts.Type.INTER_DEFAULT);
      float tx = tileX + 32.0F;
      headerFont.drawString(matrix, "ДОСТИЖЕНИЕ ПОЛУЧЕНО", tx, y + 6.5F, UiPalette.withAlpha(0xFFFFD166, alpha));
      titleFont.drawString(matrix, this.active.title, tx, y + 15.0F, UiPalette.withAlpha(0xFFFFFFFF, alpha));
      descFont.drawString(matrix, this.active.desc, tx, y + 26.0F, UiPalette.withAlpha(0xFFA7ABC2, alpha));

      // Bottom progress bar
      if (this.showProgressBar.isValue()) {
         float barW = (TOAST_W - 12.0F) * progress;
         rectangle.render(
            ShapeProperties.create(matrix, x + 6.0F, y + TOAST_H - 3.0F, TOAST_W - 12.0F, 1.6F)
               .round(0.8F)
               .color(UiPalette.withAlpha(0xFFFFFFFF, 0.10F * alpha))
               .build()
         );
         if (barW > 1.0F) {
            rectangle.render(
               ShapeProperties.create(matrix, x + 6.0F, y + TOAST_H - 3.0F, barW, 1.6F)
                  .round(0.8F)
                  .color(UiPalette.withAlpha(accent, 0.92F * alpha))
                  .build()
            );
         }
      }
   }

   private static float easeOutCubic(float t) {
      float f = 1.0F - t;
      return 1.0F - f * f * f;
   }

   private static float easeOutBack(float t) {
      float c1 = 1.45F;
      float c3 = c1 + 1.0F;
      float f = t - 1.0F;
      return 1.0F + c3 * f * f * f + c1 * f * f;
   }

   private record Toast(String title, String desc, ItemStack icon) {
   }
}
