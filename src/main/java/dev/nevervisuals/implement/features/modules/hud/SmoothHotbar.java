package dev.nevervisuals.implement.features.modules.hud;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * Smoothly animated hotbar selector with critically-damped spring physics and item bounce.
 * On vanilla hotbar, glides the actual vanilla selection frame via InGameHudMixin
 * instead of covering items with an opaque highlight.
 */
public class SmoothHotbar extends Module {
   public final SelectSetting style = new SelectSetting("Стиль движения", "Характер перетекания рамки между слотами")
      .value("Пружина", "Плавный", "Резкий")
      .selected("Пружина");

   public final ValueSetting speed = new ValueSetting("Скорость", "Скорость анимации переключения слота")
      .setValue(1.0F)
      .range(0.5F, 2.5F);

   public final BooleanSetting itemPop = new BooleanSetting("Подпрыгивание", "Мягкий отскок предмета при выборе слота (в кастомном HotBar)")
      .setValue(true);

   public final BooleanSetting accentGlow = new BooleanSetting("Неоновая полоска", "Тонкая акцентная полоска под выбранным слотом")
      .setValue(true);

   public final BooleanSetting vanillaOverlay = new BooleanSetting("Ванильный хотбар", "Плавно двигать рамку обычного ванильного хотбара")
      .setValue(true);

   private float pos = Float.NaN;
   private float vel = 0.0F;
   private int lastSlot = -1;
   private long lastNs = 0L;
   private long lastVanillaStepNs = 0L;
   private float cachedVanillaX = 0.0F;
   private final float[] slotPop = new float[9];

   public static SmoothHotbar getInstance() {
      return Instance.get(SmoothHotbar.class);
   }

   public SmoothHotbar() {
      super("SmoothHotbar", ModuleCategory.HUD);
      this.setup(this.style, this.speed, this.itemPop, this.accentGlow, this.vanillaOverlay);
   }

   @Override
   public void deactivate() {
      this.pos = Float.NaN;
      this.vel = 0.0F;
      this.lastSlot = -1;
      this.lastNs = 0L;
      this.lastVanillaStepNs = 0L;
      this.cachedVanillaX = 0.0F;
      for (int i = 0; i < 9; i++) {
         this.slotPop[i] = 0.0F;
      }
   }

   /**
    * Frame-guarded stepper for vanilla hotbar selection sprite gliding + DrawEvent underline.
    */
   public float getVanillaGlidedX(int selectedSlot) {
      long now = System.nanoTime();
      if (this.lastVanillaStepNs != 0L && (now - this.lastVanillaStepNs) < 2_000_000L && !Float.isNaN(this.pos)) {
         return this.cachedVanillaX;
      }
      this.lastVanillaStepNs = now;
      this.cachedVanillaX = this.stepSlotX(selectedSlot);
      return this.cachedVanillaX;
   }

   public float stepSlotX(int targetSlot) {
      float targetX = Mth.clamp(targetSlot, 0, 8) * 20.0F;
      long now = System.nanoTime();
      float dt = this.lastNs == 0L ? 0.016F : Mth.clamp((now - this.lastNs) / 1_000_000_000.0F, 0.001F, 0.05F);
      this.lastNs = now;

      if (Float.isNaN(this.pos)) {
         this.pos = targetX;
         this.vel = 0.0F;
         this.lastSlot = targetSlot;
      }

      if (targetSlot != this.lastSlot && targetSlot >= 0 && targetSlot < 9) {
         if (Math.abs(targetX - this.pos) > 120.0F) {
            // Damp velocity across 0<->8 wraparound so spring glides cleanly without slamming the edge
            this.vel *= 0.25F;
         }
         this.slotPop[targetSlot] = 1.0F;
         this.lastSlot = targetSlot;
      }

      float spd = Math.max(0.4F, this.speed.getValue());
      if (this.style.isSelected("Пружина")) {
         // Substepped near-critically damped spring: guaranteed stable at any FPS & speed setting
         float stiffness = 280.0F * spd * spd;
         float damping = 2.0F * 0.86F * (float)Math.sqrt(stiffness);
         float remaining = dt;
         while (remaining > 0.0F) {
            float subDt = Math.min(remaining, 0.004F);
            float acc = stiffness * (targetX - this.pos) - damping * this.vel;
            this.vel += acc * subDt;
            this.pos += this.vel * subDt;
            remaining -= subDt;
         }
         if (Math.abs(targetX - this.pos) < 0.05F && Math.abs(this.vel) < 0.2F) {
            this.pos = targetX;
            this.vel = 0.0F;
         }
      } else if (this.style.isSelected("Резкий")) {
         float k = 1.0F - (float)Math.exp(-26.0F * spd * dt);
         this.pos = Mth.lerp(k, this.pos, targetX);
         this.vel = 0.0F;
      } else {
         float k = 1.0F - (float)Math.exp(-15.0F * spd * dt);
         this.pos = Mth.lerp(k, this.pos, targetX);
         this.vel = 0.0F;
      }

      this.pos = Mth.clamp(this.pos, 0.0F, 160.0F);

      float popDecay = 1.0F - (float)Math.exp(-14.0F * dt);
      for (int i = 0; i < 9; i++) {
         this.slotPop[i] = Mth.lerp(popDecay, this.slotPop[i], 0.0F);
      }

      return this.pos;
   }

   public float getSlotPopOffset(int slotIndex) {
      if (!this.isEnabled() || !this.itemPop.isValue() || slotIndex < 0 || slotIndex >= 9) {
         return 0.0F;
      }
      return -this.slotPop[slotIndex] * 2.5F;
   }

   @EventHandler
   public void onDraw(DrawEvent event) {
      if (!this.isEnabled() || !this.vanillaOverlay.isValue() || !this.accentGlow.isValue() || mc.player == null || mc.options.hideGui) {
         return;
      }
      HotBar customHotbar = HotBar.getInstance();
      if (customHotbar != null && customHotbar.isEnabled()) {
         return;
      }

      // Draw ONLY a sleek thin neon underline at the bottom edge so items & durability bars stay 100% clear
      GuiGraphics ctx = event.getDrawContext();
      var matrix = ctx.pose();
      float glideX = this.getVanillaGlidedX(mc.player.getInventory().getSelectedSlot());
      float barX = ctx.guiWidth() * 0.5F - 91.0F;
      float barY = ctx.guiHeight() - 22.0F;
      float sx = barX + glideX + 1.0F;
      float sy = barY + 1.0F;
      int accent = HudStyleRenderer.getAccentColor();

      rectangle.render(
         ShapeProperties.create(matrix, sx + 4.0F, sy + 19.4F, 12.0F, 1.8F)
            .round(0.9F)
            .color(accent)
            .build()
      );
   }
}
