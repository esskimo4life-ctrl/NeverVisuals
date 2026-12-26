package dev.nevervisuals.implement.features.modules.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.EventAttack;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.features.modules.effects.render.ParticleBatchRenderer;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 3D floating damage, crit, and heal indicator numbers in world space.
 */
public class DamageIndicator extends Module {
   private static final class FloatingNumber {
      double x;
      double y;
      double z;
      double vx;
      double vy;
      double vz;
      final String text;
      final int rgb;
      final float baseScale;
      final long bornMs;
      final long lifeMs;

      FloatingNumber(double x, double y, double z, double vx, double vy, double vz, String text, int rgb, float baseScale, long lifeMs) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.vx = vx;
         this.vy = vy;
         this.vz = vz;
         this.text = text;
         this.rgb = rgb;
         this.baseScale = baseScale;
         this.bornMs = System.currentTimeMillis();
         this.lifeMs = lifeMs;
      }
   }

   public final ValueSetting scale = new ValueSetting("setting.damageindicator.scale.name", "setting.damageindicator.scale.desc")
      .setValue(1.15F)
      .range(0.5F, 2.5F);
   public final ValueSetting lifeTime = new ValueSetting("setting.damageindicator.lifetime.name", "setting.damageindicator.lifetime.desc")
      .setValue(1.3F)
      .range(0.5F, 3.0F);
   public final BooleanSetting showHeals = new BooleanSetting("setting.damageindicator.showheals.name", "setting.damageindicator.showheals.desc")
      .setValue(true);
   public final BooleanSetting showCrits = new BooleanSetting("setting.damageindicator.showcrits.name", "setting.damageindicator.showcrits.desc")
      .setValue(true);
   public final BooleanSetting showSelf = new BooleanSetting("setting.damageindicator.showself.name", "setting.damageindicator.showself.desc")
      .setValue(false);
   public final SelectSetting colorMode = new SelectSetting("setting.damageindicator.colormode.name", "setting.damageindicator.colormode.desc")
      .value("Type", "Sync", "Custom")
      .selected("Type");
   public final ColorSetting damageColor = new ColorSetting("setting.damageindicator.damagecolor.name", "setting.damageindicator.damagecolor.desc")
      .setColor(0xFFFF4D5A)
      .visible(() -> !this.colorMode.isSelected("Sync"));
   public final ColorSetting critColor = new ColorSetting("setting.damageindicator.critcolor.name", "setting.damageindicator.critcolor.desc")
      .setColor(0xFFFFD23A)
      .visible(() -> this.colorMode.isSelected("Type") && this.showCrits.isValue());
   public final ColorSetting healColor = new ColorSetting("setting.damageindicator.healcolor.name", "setting.damageindicator.healcolor.desc")
      .setColor(0xFF5CE882)
      .visible(() -> this.colorMode.isSelected("Type") && this.showHeals.isValue());

   private final Map<Integer, Float> healthMap = new HashMap<>();
   private final Map<Integer, Long> recentCritTargets = new HashMap<>();
   private final List<FloatingNumber> numbers = new CopyOnWriteArrayList<>();

   public static DamageIndicator getInstance() {
      return Instance.get(DamageIndicator.class);
   }

   public DamageIndicator() {
      super("module.damageindicator.name", ModuleCategory.EFFECTS);
      this.setup(this.scale, this.lifeTime, this.showHeals, this.showCrits, this.showSelf, this.colorMode, this.damageColor, this.critColor, this.healColor);
   }

   @Override
   public void deactivate() {
      super.deactivate();
      this.healthMap.clear();
      this.recentCritTargets.clear();
      this.numbers.clear();
   }

   @EventHandler
   public void onWorldJoin(PlayerJoinWorldEvent event) {
      this.healthMap.clear();
      this.recentCritTargets.clear();
      this.numbers.clear();
   }

   @EventHandler
   public void onAttack(EventAttack event) {
      if (!this.isEnabled() || event.isPre() || mc.player == null || event.getTarget() == null) {
         return;
      }
      if (isCritState()) {
         this.recentCritTargets.put(event.getTarget().getId(), System.currentTimeMillis());
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.level == null) {
         return;
      }
      long now = System.currentTimeMillis();
      this.recentCritTargets.entrySet().removeIf(e -> now - e.getValue() > 650L);

      for (Entity ent : mc.level.entitiesForRendering()) {
         if (!(ent instanceof LivingEntity living)) {
            continue;
         }
         if (!this.showSelf.isValue() && ent == mc.player) {
            continue;
         }
         if (mc.player.distanceToSqr(ent) > 900.0) {
            continue;
         }
         float currentHp = living.getHealth() + living.getAbsorptionAmount();
         Float prev = this.healthMap.put(ent.getId(), currentHp);
         if (prev == null) {
            continue;
         }
         float delta = currentHp - prev;
         if (Math.abs(delta) < 0.08F || Math.abs(delta) > 200.0F) {
            continue;
         }
         if (delta > 0.0F && !this.showHeals.isValue()) {
            continue;
         }
         boolean isHeal = delta > 0.0F;
         boolean isCrit = !isHeal && this.showCrits.isValue() && this.recentCritTargets.remove(ent.getId()) != null;
         this.spawnNumber(living, delta, isHeal, isCrit);
      }

      // Advance floating numbers physics
      Iterator<FloatingNumber> it = this.numbers.iterator();
      while (it.hasNext()) {
         FloatingNumber fn = it.next();
         if (now - fn.bornMs >= fn.lifeMs) {
            this.numbers.remove(fn);
            continue;
         }
         fn.x += fn.vx;
         fn.y += fn.vy;
         fn.z += fn.vz;
         fn.vy -= 0.0045;
         fn.vx *= 0.94;
         fn.vz *= 0.94;
      }
   }

   private void spawnNumber(LivingEntity target, float delta, boolean isHeal, boolean isCrit) {
      ThreadLocalRandom rnd = ThreadLocalRandom.current();
      double sx = target.getX() + (rnd.nextDouble() - 0.5) * target.getBbWidth() * 0.7;
      double sy = target.getY() + target.getBbHeight() * (0.65 + rnd.nextDouble() * 0.35);
      double sz = target.getZ() + (rnd.nextDouble() - 0.5) * target.getBbWidth() * 0.7;
      double ang = rnd.nextDouble() * Math.PI * 2.0;
      double hSpd = 0.025 + rnd.nextDouble() * 0.025;
      String valStr = String.format(Locale.US, "%.1f", Math.abs(delta));
      if (valStr.endsWith(".0")) {
         valStr = valStr.substring(0, valStr.length() - 2);
      }
      String text = isHeal ? ("+" + valStr) : (isCrit ? ("CRIT -" + valStr) : ("-" + valStr));
      int col;
      if (this.colorMode.isSelected("Sync")) {
         col = ColorUtil.getClientColor();
      } else if (this.colorMode.isSelected("Custom")) {
         col = this.damageColor.getColor();
      } else {
         col = isHeal ? this.healColor.getColor() : (isCrit ? this.critColor.getColor() : this.damageColor.getColor());
      }
      long lifeMs = Math.max(400L, Math.round(this.lifeTime.getValue() * 1000.0F));
      float baseScale = this.scale.getValue() * (isCrit ? 1.22F : 1.0F);
      this.numbers.add(new FloatingNumber(
         sx, sy, sz,
         Math.cos(ang) * hSpd,
         isCrit ? 0.068 : 0.052,
         Math.sin(ang) * hSpd,
         text,
         col,
         baseScale,
         lifeMs
      ));
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent event) {
      if (!this.isEnabled() || this.numbers.isEmpty() || mc.gameRenderer == null) {
         return;
      }
      PoseStack matrixStack = event.getStack();
      Vec3 camPos = mc.gameRenderer.getMainCamera().position();
      float yaw = mc.gameRenderer.getMainCamera().yRot();
      float pitch = mc.gameRenderer.getMainCamera().xRot();
      long now = System.currentTimeMillis();

      for (FloatingNumber fn : this.numbers) {
         float frac = (float) (now - fn.bornMs) / fn.lifeMs;
         if (frac >= 1.0F || frac < 0.0F) {
            continue;
         }
         float alpha = frac < 0.15F ? frac / 0.15F : (frac > 0.65F ? 1.0F - (frac - 0.65F) / 0.35F : 1.0F);
         if (alpha <= 0.02F) {
            continue;
         }
         float pop = frac < 0.18F ? (0.65F + 0.45F * (float) Math.sin((frac / 0.18F) * Math.PI * 0.5)) : 1.0F;
         float renderScale = 0.026F * fn.baseScale * pop;

         PoseStack localStack = new PoseStack();
         localStack.last().pose().set(matrixStack.last().pose());
         localStack.last().pose().setTranslation(0.0F, 0.0F, 0.0F);
         localStack.last().normal().set(matrixStack.last().normal());
         localStack.pushPose();
         localStack.translate(fn.x - camPos.x, fn.y - camPos.y, fn.z - camPos.z);
         localStack.scale(renderScale, renderScale, renderScale);
         localStack.mulPose(Axis.YP.rotationDegrees(-yaw));
         localStack.mulPose(Axis.XP.rotationDegrees(pitch));
         localStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
         float textW = Fonts.getSize(18, Fonts.Type.INTER_BOLD).getStringWidth(fn.text);
         localStack.translate(-textW * 0.5F, -4.5F, 0.0F);

         int col = ColorUtil.multAlpha(fn.rgb, net.minecraft.util.Mth.clamp(alpha, 0.0F, 1.0F));
         ParticleBatchRenderer.queueTextParticle(localStack, fn.text, col);
         localStack.popPose();
      }
   }

   private static boolean isCritState() {
      if (mc.player == null) {
         return false;
      }
      return mc.player.fallDistance > 0.0F
         && !mc.player.onGround()
         && !mc.player.onClimbable()
         && !mc.player.isInWater()
         && !mc.player.hasEffect(MobEffects.BLINDNESS)
         && !mc.player.isPassenger();
   }
}
