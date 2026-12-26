package dev.nevervisuals.implement.features.modules.effects;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix4f;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.entity.EntityDamageEvent;
import dev.nevervisuals.api.event.events.player.EventAttack;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.sound.SoundManager;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.compat.GLCompat;
import dev.nevervisuals.base.util.render.compat.GuiMatrixCompat;

public class HitMarker extends Module {
   private final SelectSetting colorMode = new SelectSetting("Color Mode", "Hit marker color source")
      .value("Sync", "Custom")
      .selected("Custom");
   private final ValueSetting size = new ValueSetting("setting.hitmarker.size.name", "setting.hitmarker.size.desc")
      .setValue(6.0F)
      .range(3.0F, 14.0F);
   private final ValueSetting durationMs = new ValueSetting("setting.hitmarker.duration.name", "setting.hitmarker.duration.desc")
      .setValue(320.0F)
      .range(100, 600);
   private final ColorSetting color = new ColorSetting("setting.hitmarker.color.name", "setting.hitmarker.color.desc")
      .value(0xFFFFFFFF)
      .visible(() -> this.colorMode.isSelected("Custom"));
   private final BooleanSetting critHighlight = new BooleanSetting("Crit Highlight", "Highlight critical hits in gold/orange").setValue(true);
   private final BooleanSetting playSound = new BooleanSetting("setting.hitmarker.sound.name", "setting.hitmarker.sound.desc").setValue(false);

   private long lastHitMs = 0L;
   private boolean lastCrit = false;

   public static HitMarker getInstance() {
      return Instance.get(HitMarker.class);
   }

   public HitMarker() {
      super("module.hitmarker.name", ModuleCategory.EFFECTS);
      this.setup(this.colorMode, this.size, this.durationMs, this.color, this.critHighlight, this.playSound);
   }

   private boolean detectCrit() {
      if (mc.player == null) {
         return false;
      }
      return mc.player.fallDistance > 0.0F
         && !mc.player.onGround()
         && !mc.player.onClimbable()
         && !mc.player.isInWater()
         && !mc.player.hasEffect(MobEffects.BLINDNESS);
   }

   private void triggerHit(boolean crit) {
      long now = System.currentTimeMillis();
      if (now - this.lastHitMs > 30L && this.playSound.isValue()) {
         SoundManager.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.35F, crit ? 2.1F : 1.75F);
      }
      this.lastHitMs = now;
      this.lastCrit = crit;
   }

   @EventHandler
   public void onAttack(EventAttack event) {
      if (this.isEnabled() && event.isPre() && event.getTarget() != null) {
         this.triggerHit(this.detectCrit());
      }
   }

   @EventHandler
   public void onDamage(EntityDamageEvent event) {
      if (!this.isEnabled() || mc.player == null) {
         return;
      }
      int id = mc.player.getId();
      if ((event.sourceCauseId() == id || event.sourceDirectId() == id) && event.entityId() != id) {
         this.triggerHit(this.lastCrit);
      }
   }

   @EventHandler
   public void onDraw(DrawEvent event) {
      if (!this.isEnabled() || this.lastHitMs == 0L) {
         return;
      }
      long elapsed = System.currentTimeMillis() - this.lastHitMs;
      long maxMs = Math.max(80L, Math.round(this.durationMs.getValue()));
      if (elapsed >= maxMs) {
         return;
      }

      float progress = (float)elapsed / maxMs;
      float alpha = Mth.clamp(1.0F - progress * progress, 0.0F, 1.0F);
      int baseCol = (this.lastCrit && this.critHighlight.isValue())
         ? 0xFFFFB02E
         : (this.colorMode.isSelected("Sync") ? ColorUtil.getClientColor() : this.color.getColor());
      int col = ColorUtil.multAlpha(baseCol, alpha);
      int shadow = ColorUtil.multAlpha(0xFF000000, alpha * 0.45F);

      GuiGraphics context = event.getDrawContext();
      float cx = context.guiWidth() / 2.0F;
      float cy = context.guiHeight() / 2.0F;
      Matrix3x2fStack matrix = context.pose();

      Matrix4f mat = GuiMatrixCompat.positionMatrix(matrix);
      GLCompat.enableBlend();
      GLCompat.defaultBlendFunc();
      GLCompat.disableCull();
      GLCompat.disableDepthTest();
      GLCompat.setShader(ShaderProgramKeys.POSITION_COLOR);
      BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

      float gap = 3.0F;
      float len = this.size.getValue();
      float halfT = 0.65F;
      for (int corner = 0; corner < 4; corner++) {
         double ang = Math.toRadians(45.0 + corner * 90.0);
         float cos = (float)Math.cos(ang);
         float sin = (float)Math.sin(ang);
         float x0 = cx + cos * gap;
         float y0 = cy + sin * gap;
         float x1 = cx + cos * (gap + len);
         float y1 = cy + sin * (gap + len);
         addQuadLine(buffer, mat, x0 + 0.5F, y0 + 0.5F, x1 + 0.5F, y1 + 0.5F, halfT + 0.35F, shadow);
         addQuadLine(buffer, mat, x0, y0, x1, y1, halfT, col);
      }

      BufferRenderer.drawWithGlobalProgram(buffer.buildOrThrow());
      GLCompat.enableCull();
      GLCompat.disableBlend();
   }

   private static void addQuadLine(BufferBuilder buffer, Matrix4f mat, float x0, float y0, float x1, float y1, float halfT, int col) {
      float dx = x1 - x0;
      float dy = y1 - y0;
      float len = Mth.sqrt(dx * dx + dy * dy);
      if (len < 1.0E-4F) {
         return;
      }
      float px = (-dy / len) * halfT;
      float py = (dx / len) * halfT;
      buffer.addVertex(mat, x0 - px, y0 - py, 0.0F).setColor(col);
      buffer.addVertex(mat, x0 + px, y0 + py, 0.0F).setColor(col);
      buffer.addVertex(mat, x1 + px, y1 + py, 0.0F).setColor(col);
      buffer.addVertex(mat, x1 - px, y1 - py, 0.0F).setColor(col);
   }
}
