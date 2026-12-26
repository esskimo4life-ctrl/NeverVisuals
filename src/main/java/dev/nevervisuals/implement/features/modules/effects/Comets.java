package dev.nevervisuals.implement.features.modules.effects;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.MultiSelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.repository.friend.FriendUtils;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.Render3DUtil;
import dev.nevervisuals.implement.features.modules.client.Optimizations;

public class Comets extends Module {
   private static final Identifier BLOOM = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/bloom.png");
   private static final Identifier STAR = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/star.png");
   private static final int TRAIL_LENGTH = 20;
   private static final double TRAIL_STEP = 0.095;
   private static final double FLIGHT_STEP = 0.11;

   private final ValueSetting size = new ValueSetting("setting.comets.size.name", "setting.comets.size.desc")
      .setValue(1.8F)
      .range(0.4F, 4.0F);
   private final ValueSetting speed = new ValueSetting("setting.comets.speed.name", "setting.comets.speed.desc")
      .setValue(1.5F)
      .range(0.3F, 4.0F);
   private final MultiSelectSetting targets = new MultiSelectSetting("setting.comets.targets.name", "setting.comets.targets.desc")
      .value("Self", "Players", "Friends", "Naked", "Animals", "Mobs")
      .selected("Self", "Players", "Friends", "Animals", "Mobs");
   private final SelectSetting colorMode = new SelectSetting("setting.comets.colormode.name", "setting.comets.colormode.desc")
      .value("Sync", "Custom")
      .selected("Sync");
   private final ColorSetting customColor = new ColorSetting("setting.comets.customcolor.name", "setting.comets.customcolor.desc")
      .setColor(0xFF64B5F6)
      .visible(() -> this.colorMode.isSelected("Custom"));

   private final List<LivingEntity> tracked = new ArrayList<>();
   private final Map<LivingEntity, double[]> headings = new IdentityHashMap<>();
   private double phase;
   private double previousPhase;
   private Object previousLevel;

   public static Comets getInstance() {
      return Instance.get(Comets.class);
   }

   public Comets() {
      super("module.comets.name", ModuleCategory.EFFECTS);
      this.setup(this.size, this.speed, this.targets, this.colorMode, this.customColor);
   }

   @Override
   public void activate() {
      super.activate();
      this.reset();
   }

   @Override
   public void deactivate() {
      super.deactivate();
      this.reset();
   }

   private void reset() {
      this.tracked.clear();
      this.headings.clear();
      this.previousLevel = null;
      this.phase = 0.0;
      this.previousPhase = 0.0;
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.level == null || mc.player == null) {
         this.reset();
         return;
      }

      if (mc.level != this.previousLevel) {
         this.reset();
         this.previousLevel = mc.level;
      }

      Optimizations opt = Optimizations.getInstance();
      int maxTracked = (opt != null && opt.isParticleLimitEnabled()) ? Math.max(16, Math.min(64, opt.getMaxParticles() / 12)) : 64;

      this.tracked.clear();
      if (this.targets.isSelected("Self")) {
         this.tracked.add(mc.player);
      }

      List<LivingEntity> candidates = new ArrayList<>();
      for (Entity entity : mc.level.entitiesForRendering()) {
         if (entity != mc.player && this.accepts(entity)) {
            candidates.add((LivingEntity)entity);
         }
      }
      candidates.sort(Comparator.comparingDouble(e -> mc.player.distanceToSqr(e)));
      int remaining = Math.max(0, maxTracked - this.tracked.size());
      for (int i = 0; i < Math.min(remaining, candidates.size()); i++) {
         this.tracked.add(candidates.get(i));
      }

      this.headings.keySet().retainAll(this.tracked);
      for (LivingEntity entity : this.tracked) {
         double[] yRot = this.headings.computeIfAbsent(entity, e -> new double[]{e.getYRot(), e.getYRot()});
         yRot[0] = yRot[1];
         yRot[1] += Mth.wrapDegrees(entity.getYRot() - yRot[1]) * 0.24;
      }

      this.previousPhase = this.phase;
      this.phase += FLIGHT_STEP * this.speed.getValue();
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent event) {
      if (!this.isEnabled() || this.tracked.isEmpty() || mc.level == null || mc.level != this.previousLevel) {
         return;
      }

      float partial = Mth.clamp(event.getPartialTicks(), 0.0F, 1.0F);
      float sz = this.size.getValue();
      int accent = this.colorMode.isSelected("Custom") ? this.customColor.getColor() : ColorUtil.getClientColor();
      long now = System.currentTimeMillis();
      double interpPhase = Mth.lerp(partial, this.previousPhase, this.phase);
      double stepAngle = TRAIL_STEP * this.speed.getValue();

      for (LivingEntity entity : this.tracked) {
         if (!entity.isAlive() || entity.level() != mc.level) {
            continue;
         }
         double[] heading = this.headings.get(entity);
         if (heading == null) {
            continue;
         }

         boolean firstPersonSelf = entity == mc.player && mc.options.getCameraType().isFirstPerson();
         double radiusScale = firstPersonSelf ? 1.65 : 1.0;
         double heightMul = firstPersonSelf ? 0.58 : 0.72;

         Vec3 pos = entity.getPosition(partial);
         double radYaw = Math.toRadians(Mth.lerp(partial, heading[0], heading[1]));

         for (int flyIdx = 0; flyIdx < 3; flyIdx++) {
            double flyPhase = flyIdx * (Math.PI * 2.0 / 3.0);
            double angle = interpPhase + flyPhase;
            Vec3 headPos = trajectory(pos, entity.getBbHeight(), radYaw, angle, flyIdx, radiusScale, heightMul);
            double pulse = 0.9 + 0.1 * Math.sin(now / 210.0 + flyPhase);
            Vec3 prevPt = headPos;

            for (int step = 1; step <= TRAIL_LENGTH; step++) {
               Vec3 nextPt = trajectory(pos, entity.getBbHeight(), radYaw, angle - step * stepAngle, flyIdx, radiusScale, heightMul);
               float fracStart = (step - 1) / (float)TRAIL_LENGTH;
               float fracEnd = step / (float)TRAIL_LENGTH;
               float fadeStart = (1.0F - fracStart) * (1.0F - fracStart);
               float fadeEnd = (1.0F - fracEnd) * (1.0F - fracEnd);

               Render3DUtil.drawLine(
                  event.getStack().last(),
                  prevPt,
                  nextPt,
                  ColorUtil.multAlpha(accent, 0.92F * fadeStart),
                  ColorUtil.multAlpha(accent, 0.92F * fadeEnd),
                  3.2F * sz * (1.0F - fracStart * 0.65F),
                  true
               );

               for (int sub = 1; sub <= 2; sub++) {
                  float frac = (step - 1 + sub / 2.0F) / (float)TRAIL_LENGTH;
                  float fade = (1.0F - frac) * (1.0F - frac);
                  Vec3 pt = prevPt.lerp(nextPt, sub / 2.0);
                  float quadSize = sz * (0.24F * (1.0F - frac) + 0.05F);
                  Render3DUtil.drawBillboard(BLOOM, pt, quadSize, ColorUtil.multAlpha(accent, 0.68F * fade), true);
                  Render3DUtil.drawBillboardAdditive(BLOOM, pt, quadSize, ColorUtil.multAlpha(accent, 0.85F * fade), true);
               }
               prevPt = nextPt;
            }

            Render3DUtil.drawBillboard(BLOOM, headPos, 0.56F * sz, ColorUtil.multAlpha(accent, (float)(0.72 * pulse)), true);
            Render3DUtil.drawBillboardAdditive(BLOOM, headPos, 0.62F * sz, ColorUtil.multAlpha(accent, (float)(0.65 * pulse)), true);
            Render3DUtil.drawBillboardAdditive(STAR, headPos, 0.38F * sz, ColorUtil.multAlpha(0xFFFFFFFF, (float)(0.95 * pulse)), true);
            Render3DUtil.drawBillboardAdditive(BLOOM, headPos, 0.22F * sz, ColorUtil.multAlpha(0xFFFFFFFF, (float)pulse), true);
         }
      }
   }

   private boolean accepts(Entity entity) {
      if (!(entity instanceof LivingEntity living) || !living.isAlive() || entity instanceof ArmorStand) {
         return false;
      }
      if (entity == mc.player) {
         return this.targets.isSelected("Self");
      }
      if (mc.player.distanceToSqr(entity) > 4096.0) {
         return false;
      }
      if (entity instanceof Player player) {
         if (FriendUtils.isFriend(player.getName().getString())) {
            return this.targets.isSelected("Friends");
         }
         if (this.targets.isSelected("Players")) {
            return true;
         }
         return player.getArmorValue() == 0 && this.targets.isSelected("Naked");
      }
      if (entity instanceof Animal
         || entity instanceof AmbientCreature
         || entity instanceof WaterAnimal
         || entity instanceof AbstractVillager
         || entity instanceof AbstractGolem
         || entity instanceof AgeableMob) {
         return this.targets.isSelected("Animals");
      }
      return entity instanceof Mob && this.targets.isSelected("Mobs");
   }

   private static Vec3 trajectory(Vec3 pos, double bbHeight, double radYaw, double angle, int index, double radiusScale, double heightMul) {
      double cosY = Math.cos(radYaw);
      double sinY = Math.sin(radYaw);
      Vec3 right = new Vec3(cosY, 0.0, sinY);
      Vec3 forward = new Vec3(-sinY, 0.0, cosY);
      double rx = Math.cos(angle) * 0.78 * radiusScale;
      double rz = Math.sin(angle) * 0.82 * radiusScale;
      double bob = 0.20 * Math.sin(angle * 2.0 + index * 0.85) + 0.10 * Math.cos(angle + index * 0.5);
      return pos.add(0.0, bbHeight * heightMul + bob, 0.0).add(right.scale(rx)).add(forward.scale(rz));
   }
}
