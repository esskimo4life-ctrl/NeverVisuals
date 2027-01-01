package dev.nevervisuals.implement.features.modules.hud;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * Spring-gliding hotbar selection indicator + item bounce.
 * Works both inside NeverVisuals custom HotBar HUD and as a sleek overlay on vanilla hotbar.
 */
public class SmoothHotbar extends Module {
   public final SelectSetting style = new SelectSetting("Стиль движения", "Характер перетекания рамки между слотами")
      .value("Пружина", "Плавный", "Резкий")
      .selected("Пружина");

   public final ValueSetting speed = new ValueSetting("Скорость", "Скорость анимации переключения слота")
      .setValue(1.0F)
      .range(0.5F, 2.5F);

   public final BooleanSetting itemPop = new BooleanSetting("Подпрыгивание", "Мягкий отскок предмета при выборе слота")
      .setValue(true);

   public final BooleanSetting accentGlow = new BooleanSetting("Неоновое свечение", "Подсветка и акцентная полоска под выбранным слотом")
      .setValue(true);

   public final BooleanSetting vanillaOverlay = new BooleanSetting("Ванильный хотбар", "Рисовать скользящую рамку поверх обычного хотбара")
      .setValue(true);

   private float pos = Float.NaN;
   private float vel = 0.0F;
   private int lastSlot = -1;
   private long lastNs = 0L;
   private final float[] slotPop = new float[9];

   public static SmoothHotbar getInstance() {
      return Instance.get(SmoothHotbar.class);
   }

   public SmoothHotbar() {
      super("SmoothHotbar", ModuleCategory.HUD);
      this.setup(this.style, this.speed, this.itemPop, this.accentGlow, this.vanillaOverlay);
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
         this.slotPop[targetSlot] = 1.0F;
         this.lastSlot = targetSlot;
      }

      float spd = Math.max(0.4F, this.speed.getValue());
      if (this.style.isSelected("Пружина")) {
         float stiffness = 360.0F * spd * spd;
         float damping = 24.0F * spd;
         float acc = stiffness * (targetX - this.pos) - damping * this.vel;
         this.vel += acc * dt;
         this.pos += this.vel * dt;
      } else if (this.style.isSelected("Резкий")) {
         float k = 1.0F - (float)Math.exp(-26.0F * spd * dt);
         this.pos = Mth.lerp(k, this.pos, targetX);
         this.vel = 0.0F;
      } else {
         float k = 1.0F - (float)Math.exp(-15.0F * spd * dt);
         this.pos = Mth.lerp(k, this.pos, targetX);
         this.vel = 0.0F;
      }

      float popDecay = 1.0F - (float)Math.exp(-13.5F * dt);
      for (int i = 0; i < 9; i++) {
         this.slotPop[i] = Mth.lerp(popDecay, this.slotPop[i], 0.0F);
      }

      return Mth.clamp(this.pos, -4.0F, 164.0F);
   }

   public float getSlotPopOffset(int slotIndex) {
      if (!this.isEnabled() || !this.itemPop.isValue() || slotIndex < 0 || slotIndex >= 9) {
         return 0.0F;
      }
      return -this.slotPop[slotIndex] * 2.8F;
   }

   @EventHandler
   public void onDraw(DrawEvent event) {
      if (!this.isEnabled() || !this.vanillaOverlay.isValue() || mc.player == null || mc.options.hideGui) {
         return;
      }
      HotBar customHotbar = HotBar.getInstance();
      if (customHotbar != null && customHotbar.isEnabled()) {
         return;
      }

      GuiGraphics ctx = event.getDrawContext();
      var matrix = ctx.pose();
      float glideX = this.stepSlotX(mc.player.getInventory().getSelectedSlot());
      float barX = ctx.guiWidth() * 0.5F - 91.0F;
      float barY = ctx.guiHeight() - 22.0F;
      float sx = barX + glideX + 1.0F;
      float sy = barY + 1.0F;
      int accent = HudStyleRenderer.getAccentColor();

      if (this.accentGlow.isValue()) {
         rectangle.render(
            ShapeProperties.create(matrix, sx - 1.5F, sy - 1.5F, 23.0F, 23.0F)
               .round(5.5F)
               .softness(0.45F)
               .color(ColorUtil.multAlpha(accent, 0.28F))
               .build()
         );
      }
      rectangle.render(
         ShapeProperties.create(matrix, sx, sy, 20.0F, 20.0F)
            .round(4.5F)
            .color(ColorUtil.multAlpha(accent, 0.24F))
            .build()
      );
      rectangle.render(
         ShapeProperties.create(matrix, sx + 4.0F, sy + 18.2F, 12.0F, 1.8F)
            .round(0.9F)
            .color(accent)
            .build()
      );
   }
}
