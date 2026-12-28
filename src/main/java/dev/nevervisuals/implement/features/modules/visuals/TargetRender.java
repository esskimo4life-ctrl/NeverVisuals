package dev.nevervisuals.implement.features.modules.visuals;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import lombok.Generated;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.EventAttack;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.feature.module.ITargetRenderModule;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.MultiColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.animation.Direction;
import dev.nevervisuals.base.util.entity.VisibleUtils;
import dev.nevervisuals.base.util.math.ProjectionUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.GhostExplosionEffect;
import dev.nevervisuals.base.util.render.RenderSlot;
import dev.nevervisuals.base.util.render.TargetESPCrystals;
import dev.nevervisuals.base.util.render.TargetRenderer;
import dev.nevervisuals.base.util.render.targetesp.TargetDischargePipeline;
import dev.nevervisuals.base.util.render.targetesp.TargetEspExtrasRenderer;
import dev.nevervisuals.implement.features.modules.effects.render.ParticleBatchRenderer;

public class TargetRender extends Module implements ITargetRenderModule {
   private LivingEntity targetEntity;
   private WeakReference<LivingEntity> attackedEntity = new WeakReference<>(null);
   private long attackedTimestamp = 0L;
   private Map<Integer, RenderSlot> renderSlots = new HashMap<>();
   private int lastActiveTargetId = -1;
   static final int ANIMATION_MS = 200;
   private static final long ATTACK_HOLD_MS = 1200L;
   private final SelectSetting colorMode = new SelectSetting("setting.targetrender.colormode.name", "setting.targetrender.colormode.desc")
      .value("Sync", "Custom")
      .selected("Sync");
   private final SelectSetting customColorsCount = new SelectSetting("setting.targetrender.colorcount.name", "setting.targetrender.colorcount.desc")
      .value("Solo", "Duo", "Triple", "Quartet")
      .selected("Solo")
      .visible(() -> this.colorMode.isSelected("Custom"));
   private final MultiColorSetting customColors = new MultiColorSetting("setting.targetrender.gradientcolors.name", "setting.targetrender.gradientcolors.desc")
      .colors("Color 1", "Color 2", "Color 3", "Color 4")
      .defaultColors(-1499549, -13273872, -6596170, -409301)
      .visible(() -> this.colorMode.isSelected("Custom"));
   private final SelectSetting targetRenderType = new SelectSetting("setting.targetrender.rendertype.name", "setting.targetrender.rendertype.desc")
      .value("Legacy", "Square", "Circle", "Ghosts", "Crystals", "Souls", "Glass Trails", "Chevrons", "Birds", "Cards", "Chains", "Lightning", "GhostV3", "Dots", "Discharge",
         "Lexora Spirits", "Lexora Rhombus", "Lexora Round Rhombus", "Lexora Skull")
      .selected("Legacy");
   public final BooleanSetting lexoraRedOnDamage = new BooleanSetting("setting.targetrender.lexred.name", "setting.targetrender.lexred.desc")
      .setValue(true)
      .visible(() -> isLexoraMode());
   public final ValueSetting lexoraSpeed = new ValueSetting("setting.targetrender.lexspeed.name", "setting.targetrender.lexspeed.desc")
      .setValue(1.0F).range(0.1F, 3.0F)
      .visible(() -> isLexoraMode());
   public final ValueSetting lexoraSpiritsCount = new ValueSetting("setting.targetrender.lexspirits.name", "setting.targetrender.lexspirits.desc")
      .setValue(4.0F).range(1.0F, 8.0F)
      .visible(() -> this.targetRenderType.isSelected("Lexora Spirits"));

   private boolean isLexoraMode() {
      String m = this.targetRenderType.getSelected();
      return m != null && m.startsWith("Lexora ");
   }

   private final SelectSetting circleStyle = new SelectSetting("setting.targetrender.circlestyle.name", "setting.targetrender.circlestyle.desc")
      .value("Wave", "Double", "Arms")
      .selected("Wave")
      .visible(() -> this.targetRenderType.isSelected("Circle"));
   private final SelectSetting legacyTexture = new SelectSetting("setting.targetrender.legacytexture.name", "setting.targetrender.legacytexture.desc")
      .value(
         "Capture", "Debuda", "TargetESP 2", "TargetESP 3",
         "NeverFrame", "NeverMarker", "NeverMarker 2", "Marker", "Scifi", "Simple", "Skull", "Vegas", "NeverFly", "Amogus", "Bo", "Jeka"
      )
      .selected("Capture");
   private final BooleanSetting optimalAim = new BooleanSetting("setting.targetrender.optimalaim.name", "setting.targetrender.optimalaim.desc").setValue(false);
   private final BooleanSetting staticMode = new BooleanSetting("setting.targetrender.staticmode.name", "setting.targetrender.staticmode.desc").setValue(false);
   private final ValueSetting legacySize = new ValueSetting("setting.targetrender.legacysize.name", "setting.targetrender.legacysize.desc")
      .setValue(1.0F)
      .range(0.5F, 1.5F);
   private final SelectSetting ghostsTexture = new SelectSetting("setting.targetrender.ghoststexture.name", "setting.targetrender.ghoststexture.desc")
      .value("Bloom", "Soft")
      .selected("Soft");
   private final SelectSetting ghostsBlend = new SelectSetting("setting.targetrender.ghostsblend.name", "setting.targetrender.ghostsblend.desc")
      .value("Smoke", "Plasma")
      .selected("Plasma");
   private final ValueSetting ghostsLength = new ValueSetting("setting.targetrender.ghostslength.name", "setting.targetrender.ghostslength.desc")
      .setValue(1.3F)
      .range(0.5F, 1.5F);
   private final SelectSetting ghostsTrajectory = new SelectSetting("setting.targetrender.ghoststrajectory.name", "setting.targetrender.ghoststrajectory.desc")
      .value("Standard", "Spiral", "Atomic", "Never 2")
      .selected("Standard");
   private final ValueSetting ghostsRadiusModifier = new ValueSetting(
         "setting.targetrender.ghostsradiusmodifier.name", "setting.targetrender.ghostsradiusmodifier.desc"
      )
      .setValue(1.6F)
      .range(0.5F, 2.0F);
   private final ValueSetting ghostsHeadSize = new ValueSetting("setting.targetrender.ghostsheadsize.name", "setting.targetrender.ghostsheadsize.desc")
      .setValue(0.7F)
      .range(0.1F, 1.0F);
   private final ValueSetting ghostsTailSize = new ValueSetting("setting.targetrender.ghoststailsize.name", "setting.targetrender.ghoststailsize.desc")
      .setValue(0.1F)
      .range(0.1F, 1.0F);
   private final ValueSetting ghostsCount = new ValueSetting("setting.targetrender.ghostscount.name", "setting.targetrender.ghostscount.desc")
      .setValue(4.0F)
      .range(1, 8);
   private final ValueSetting ghostsSubdivision = new ValueSetting("setting.targetrender.ghostssubdivision.name", "setting.targetrender.ghostssubdivision.desc")
      .setValue(5.0F)
      .range(1, 8);
   private final ValueSetting crystalsDistance = new ValueSetting("setting.targetrender.crystalsdistance.name", "setting.targetrender.crystalsdistance.desc")
      .setValue(0.7F)
      .range(0.1F, 1.0F);
   private final ValueSetting crystalsSize = new ValueSetting("setting.targetrender.crystalssize.name", "setting.targetrender.crystalssize.desc")
      .setValue(0.35F)
      .range(0.2F, 0.4F);
   private final BooleanSetting crystalsGlow = new BooleanSetting("setting.targetrender.crystalsglow.name", "setting.targetrender.crystalsglow.desc")
      .setValue(true);
   private final ValueSetting crystalsGlowSize = new ValueSetting("setting.targetrender.crystalsglowsize.name", "setting.targetrender.crystalsglowsize.desc")
      .setValue(1.5F)
      .range(1.5F, 3.0F);
   private final SelectSetting crystalsOrientation = new SelectSetting(
         "setting.targetrender.crystalsorientation.name", "setting.targetrender.crystalsorientation.desc"
      )
      .value("Center", "Horizontal")
      .selected("Center");
   private final ValueSetting soulsCount = new ValueSetting("setting.targetrender.soulscount.name", "setting.targetrender.soulscount.desc").setValue(4.0F).range(1, 8);
   private final ValueSetting soulsSize = new ValueSetting("setting.targetrender.soulssize.name", "setting.targetrender.soulssize.desc").setValue(1.0F).range(0.4F, 2.5F);
   private final ValueSetting soulsSpeed = new ValueSetting("setting.targetrender.soulsspeed.name", "setting.targetrender.soulsspeed.desc").setValue(1.0F).range(0.4F, 2.5F);
   private final ValueSetting soulsTrail = new ValueSetting("setting.targetrender.soulstrail.name", "setting.targetrender.soulstrail.desc").setValue(1.0F).range(0.3F, 2.5F);
   private final ValueSetting chainSpeed = new ValueSetting("setting.targetrender.chainspeed.name", "setting.targetrender.chainspeed.desc").setValue(1.0F).range(0.3F, 3.0F);
   private final ValueSetting lightningWidth = new ValueSetting("setting.targetrender.lightningwidth.name", "setting.targetrender.lightningwidth.desc").setValue(1.0F).range(0.25F, 3.0F);
   private final ValueSetting lightningSpeed = new ValueSetting("setting.targetrender.lightningspeed.name", "setting.targetrender.lightningspeed.desc").setValue(1.0F).range(0.25F, 3.0F);
   private final ValueSetting dotsCount = new ValueSetting("setting.targetrender.dotscount.name", "setting.targetrender.dotscount.desc").setValue(22.0F).range(5, 32);
   private final ValueSetting dotsRadius = new ValueSetting("setting.targetrender.dotsradius.name", "setting.targetrender.dotsradius.desc").setValue(0.85F).range(0.3F, 2.5F);
   private final ValueSetting dotsSpeed = new ValueSetting("setting.targetrender.dotsspeed.name", "setting.targetrender.dotsspeed.desc").setValue(1.8F).range(0.2F, 5.0F);
   private final ValueSetting dotsSize = new ValueSetting("setting.targetrender.dotssize.name", "setting.targetrender.dotssize.desc").setValue(0.22F).range(0.05F, 0.6F);
   private final ValueSetting followTime = new ValueSetting("setting.targetrender.followtime.name", "setting.targetrender.followtime.desc")
      .setValue(3.0F)
      .range(0, 10);
   private final ValueSetting speedMod = new ValueSetting("setting.targetrender.speedmod.name", "setting.targetrender.speedmod.desc")
      .setValue(0.5F)
      .range(0.5F, 2.0F);
   private final ValueSetting maxDistance = new ValueSetting("setting.targetrender.maxdistance.name", "setting.targetrender.maxdistance.desc")
      .setValue(64.0F)
      .range(16.0F, 128.0F);
   private final BooleanSetting disableRedEffect = new BooleanSetting(
         "setting.targetrender.disableredeffect.name", "setting.targetrender.disableredeffect.desc"
      )
      .setValue(false);

   public static TargetRender getInstance() {
      return Instance.get(TargetRender.class);
   }

   public TargetRender() {
      super("module.targetrender.name", ModuleCategory.VISUALS);
      GroupSetting colorGroup = new GroupSetting("group.targetrender.colors.name", "group.targetrender.colors.desc", false)
         .settings(this.colorMode, this.customColorsCount, this.customColors);
      GroupSetting legacyGroup = new GroupSetting("group.targetrender.legacy.name", "group.targetrender.legacy.desc", false)
         .settings(this.legacyTexture, this.optimalAim, this.staticMode, this.legacySize)
         .visible(() -> this.targetRenderType.isSelected("Legacy"));
      GroupSetting soulsGroup = new GroupSetting("group.targetrender.souls.name", "group.targetrender.souls.desc", false)
         .settings(this.soulsCount, this.soulsSize, this.soulsSpeed, this.soulsTrail)
         .visible(() -> this.targetRenderType.isSelected("Souls") || this.targetRenderType.isSelected("Glass Trails") || this.targetRenderType.isSelected("Chevrons")
            || this.targetRenderType.isSelected("Birds") || this.targetRenderType.isSelected("Cards"));
      GroupSetting ghostsVisualGroup = new GroupSetting("group.targetrender.ghosts.visual.name", "group.targetrender.ghosts.visual.desc", false)
         .settings(this.ghostsTexture, this.ghostsBlend);
      GroupSetting ghostsAnimationGroup = new GroupSetting("group.targetrender.ghosts.animation.name", "group.targetrender.ghosts.animation.desc", false)
         .settings(this.ghostsLength, this.ghostsTrajectory);
      GroupSetting ghostsSizeGroup = new GroupSetting("group.targetrender.ghosts.size.name", "group.targetrender.ghosts.size.desc", false)
         .settings(this.ghostsRadiusModifier, this.ghostsHeadSize, this.ghostsTailSize, this.ghostsCount, this.ghostsSubdivision);
      GroupSetting ghostsGroup = new GroupSetting("group.targetrender.ghosts.name", "group.targetrender.ghosts.desc", false)
         .settings(ghostsVisualGroup, ghostsAnimationGroup, ghostsSizeGroup)
         .visible(() -> this.targetRenderType.isSelected("Ghosts"));
      GroupSetting crystalsGroup = new GroupSetting("group.targetrender.crystals.name", "group.targetrender.crystals.desc", false)
         .settings(this.crystalsDistance, this.crystalsSize, this.crystalsGlow, this.crystalsGlowSize, this.crystalsOrientation)
         .visible(() -> this.targetRenderType.isSelected("Crystals"));
      GroupSetting chainsGroup = new GroupSetting("group.targetrender.chains.name", "group.targetrender.chains.desc", false)
         .settings(this.chainSpeed)
         .visible(() -> this.targetRenderType.isSelected("Chains"));
      GroupSetting lightningGroup = new GroupSetting("group.targetrender.lightning.name", "group.targetrender.lightning.desc", false)
         .settings(this.lightningWidth, this.lightningSpeed)
         .visible(() -> this.targetRenderType.isSelected("Lightning"));
      GroupSetting dotsGroup = new GroupSetting("group.targetrender.dots.name", "group.targetrender.dots.desc", false)
         .settings(this.dotsCount, this.dotsRadius, this.dotsSpeed, this.dotsSize)
         .visible(() -> this.targetRenderType.isSelected("Dots"));
      GroupSetting behaviorGroup = new GroupSetting("group.targetrender.behavior.name", "group.targetrender.behavior.desc", false)
         .settings(this.followTime, this.speedMod, this.maxDistance, this.disableRedEffect);
      this.setup(colorGroup, this.targetRenderType, this.circleStyle, legacyGroup, ghostsGroup, crystalsGroup, soulsGroup, chainsGroup, lightningGroup, dotsGroup, behaviorGroup,
         this.lexoraRedOnDamage, this.lexoraSpeed, this.lexoraSpiritsCount);
   }

   @Override
   public void deactivate() {
      this.targetEntity = null;
      this.attackedEntity.clear();
      this.attackedTimestamp = 0L;
      this.renderSlots.clear();
   }

   @EventHandler
   public void onAttack(EventAttack event) {
      if (event.getTarget() instanceof LivingEntity living && living != mc.player && living.isAlive()) {
         this.attackedEntity = new WeakReference<>(living);
         this.attackedTimestamp = System.currentTimeMillis();
      }
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent e) {
      if ("Crystals".equals(this.targetRenderType.getSelected()) && TargetESPCrystals.instance.hasActiveExplosions()) {
         TargetESPCrystals.instance.tickAndRenderExplosions(e);
      }

      if (GhostExplosionEffect.hasActiveExplosions()) {
         GhostExplosionEffect.tick();
         GhostExplosionEffect.render();
         ParticleBatchRenderer.renderBatches();
      }

      if (!this.renderSlots.isEmpty()) {
         float tickDelta = tickCounter.getGameTimeDeltaPartialTick(false);
         long currentTime = System.currentTimeMillis();
         long followTimeMs = (long)(this.followTime.getValue() * 1000.0F);
         boolean needsGhostFlush = false;
         Iterator<Entry<Integer, RenderSlot>> it = this.renderSlots.entrySet().iterator();

         while (it.hasNext()) {
            Entry<Integer, RenderSlot> entry = it.next();
            RenderSlot slot = entry.getValue();
            LivingEntity entity = slot.getEntity();
            if (!this.shouldSkipDueToPriority(entity)) {
               boolean isCurrentTarget = this.targetEntity != null && this.targetEntity.getId() == entry.getKey();
               boolean shouldRender;
               if (isCurrentTarget) {
                  shouldRender = this.canRenderTargetVisual(entity);
               } else if (this.targetEntity != null) {
                  shouldRender = false;
               } else if (entry.getKey() == this.lastActiveTargetId) {
                  shouldRender = currentTime - slot.getLastActiveTime() < followTimeMs && this.canRenderTargetVisual(entity);
               } else {
                  shouldRender = false;
               }

               if (!shouldRender
                  && entity != null
                  && !entity.isAlive()
                  && ("Crystals".equals(this.targetRenderType.getSelected()) || "Ghosts".equals(this.targetRenderType.getSelected()))) {
                  if (slot.getDeathTimestamp() == 0L) {
                     slot.setDeathTimestamp(currentTime);
                  }

                  if (currentTime - slot.getDeathTimestamp() < 300L) {
                     shouldRender = true;
                  }
               }

               slot.setDirection(shouldRender ? Direction.FORWARDS : Direction.BACKWARDS);
               float animationDelta = slot.getAnimationDelta();
               if (slot.isFinishedBackwards()) {
                  it.remove();
               } else if (!(animationDelta <= 0.0F)) {
                  float red = this.disableRedEffect.isValue() ? 0.0F : Mth.clamp((entity.hurtTime - tickDelta) / 10.0F, 0.0F, 1.0F);
                  switch (this.targetRenderType.getSelected()) {
                     case "Legacy":
                        TargetRenderer.drawLegacy(entity, animationDelta, red, this);
                        break;
                     case "Square":
                        TargetRenderer.drawSquare(entity, animationDelta, red, this);
                        needsGhostFlush = true;
                        break;
                     case "Circle":
                        TargetRenderer.drawCircle(e.getStack(), entity, animationDelta, red, this);
                        break;
                     case "Ghosts":
                        TargetRenderer.drawGhosts(
                           entity,
                           animationDelta,
                           red,
                           this.speedMod.getValue(),
                           this.ghostsLength.getValue(),
                           this.ghostsRadiusModifier.getValue(),
                           this.ghostsHeadSize.getValue(),
                           this.ghostsTailSize.getValue(),
                           this.ghostsSubdivision.getValue(),
                           this
                        );
                        needsGhostFlush = true;
                        break;
                     case "Crystals":
                        TargetRenderer.drawCrystals(e, entity, animationDelta, red, this);
                        break;
                     case "Birds": case "Cards": case "Chevrons": case "Glass Trails":
                        dev.nevervisuals.base.util.render.TargetSoulsRenderer.orbit(entity, animationDelta, red, this, this.targetRenderType.getSelected());
                        needsGhostFlush = true;
                        break;
                     case "Souls":
                        TargetRenderer.drawSouls(entity, animationDelta, red, this);
                        needsGhostFlush = true;
                        break;
                     case "Chains":
                        TargetEspExtrasRenderer.drawChains(e.getStack(), entity, animationDelta, red, this);
                        break;
                     case "Lightning":
                        TargetRenderer.drawLightning(e.getStack(), entity, animationDelta, red, this);
                        break;
                     case "GhostV3":
                        TargetEspExtrasRenderer.drawGhostV3(entity, animationDelta, red, this);
                        break;
                     case "Dots":
                        TargetEspExtrasRenderer.drawDots(entity, animationDelta, red, this);
                        break;
                     case "Discharge":
                        // Rendered in TargetDischargePipeline post-pass
                        break;
                     case "Lexora Spirits":
                     case "Lexora Rhombus":
                     case "Lexora Round Rhombus":
                     case "Lexora Skull":
                        dev.nevervisuals.base.util.render.targetesp.LexoraTargetEspRenderer.render(
                           e.getStack(), entity, animationDelta, red, this,
                           this.targetRenderType.getSelected(),
                           this.lexoraSpeed.getValue(),
                           this.lexoraSpiritsCount.getInt(),
                           this.lexoraRedOnDamage.isValue()
                        );
                        needsGhostFlush = true;
                        break;
                  }
               }
            }
         }

         if (needsGhostFlush) {
            ParticleBatchRenderer.renderBatches();
         }
      }
   }

   @EventHandler
   public void onTick(TickEvent e) {
      LivingEntity previousTarget = this.targetEntity;
      long now = System.currentTimeMillis();
      long attackHoldMs = Math.max(ATTACK_HOLD_MS, (long)(this.followTime.getValue() * 1000.0F));
      LivingEntity recentAttack = this.attackedEntity.get();
      if (recentAttack != null && !recentAttack.isDeadOrDying() && recentAttack.isAlive() && now - this.attackedTimestamp <= attackHoldMs && this.canRenderTargetVisual(recentAttack)) {
         this.targetEntity = recentAttack;
      } else if (mc.hitResult instanceof EntityHitResult entityHit) {
         if (!(entityHit.getEntity() instanceof LivingEntity entity && !entity.isDeadOrDying() && entity.isAlive())) {
            this.targetEntity = null;
         } else if (this.canRenderTarget(entity)) {
            this.targetEntity = entity;
         } else {
            this.targetEntity = null;
         }
      } else {
         this.targetEntity = this.findAimTarget();
      }

      if (this.targetEntity != null && (this.targetEntity.isDeadOrDying() || !this.targetEntity.isAlive())) {
         this.targetEntity = null;
      }

      long currentTime = System.currentTimeMillis();
      if (this.targetEntity != null) {
         this.lastActiveTargetId = this.targetEntity.getId();
      }

      if (this.targetEntity != previousTarget) {
         int currentTargetId = this.targetEntity != null ? this.targetEntity.getId() : -1;

         for (Entry<Integer, RenderSlot> entry : this.renderSlots.entrySet()) {
            if (entry.getKey() != currentTargetId) {
               RenderSlot slot = entry.getValue();
               if (slot.getLastActiveTime() == 0L) {
                  slot.setLastActiveTime(currentTime);
               }

               slot.setDirection(Direction.BACKWARDS);
            }
         }

         if (this.targetEntity != null) {
            RenderSlot newSlot = this.renderSlots.computeIfAbsent(this.targetEntity.getId(), id -> new RenderSlot(this.targetEntity, 200));
            newSlot.setEntity(this.targetEntity);
            newSlot.setDirection(Direction.FORWARDS);
            newSlot.setLastActiveTime(0L);
         }
      }

      if (this.targetEntity != null) {
         RenderSlot slot = this.renderSlots.get(this.targetEntity.getId());
         if (slot != null) {
            slot.setEntity(this.targetEntity);
         }
      }

      TargetRenderer.updateAnimations(this.speedMod.getValue());
   }

   private LivingEntity findAimTarget() {
      if (mc.player == null || mc.level == null) {
         return null;
      }
      double range = Math.min(this.maxDistance.getValue(), 32.0);
      Vec3 eye = mc.player.getEyePosition();
      Vec3 look = mc.player.getLookAngle();
      Vec3 end = eye.add(look.scale(range));
      LivingEntity best = null;
      double bestDistSq = range * range;
      for (Entity e : mc.level.entitiesForRendering()) {
         if (!(e instanceof LivingEntity living) || living == mc.player || living.isDeadOrDying() || !living.isAlive()) {
            continue;
         }
         double distSq = eye.distanceToSqr(living.getBoundingBox().getCenter());
         if (distSq > bestDistSq) {
            continue;
         }
         if (living.getBoundingBox().inflate(0.25).clip(eye, end).isPresent() && this.canRenderTarget(living)) {
            best = living;
            bestDistSq = distSq;
         }
      }
      return best;
   }

   private boolean canRenderTarget(LivingEntity entity) {
      if (entity == null || mc.player == null) {
         return false;
      } else if (!entity.isDeadOrDying() && entity.isAlive()) {
         return mc.player.position().distanceToSqr(entity.position()) > this.maxDistance.getValue() * this.maxDistance.getValue()
            ? false
            : ProjectionUtil.canSeeEntity(entity, this.maxDistance.getValue());
      } else {
         return false;
      }
   }

   private boolean canRenderTargetVisual(LivingEntity entity) {
      if (entity == null || mc.player == null) {
         return false;
      } else if (!entity.isDeadOrDying() && entity.isAlive()) {
         return mc.player.position().distanceToSqr(entity.position()) > this.maxDistance.getValue() * this.maxDistance.getValue()
            ? false
            : VisibleUtils.canBeTargeted(entity);
      } else {
         return false;
      }
   }

   public void removeRenderSlot(int entityId) {
      this.renderSlots.remove(entityId);
   }

   @Override
   public int[] getCustomColors() {
      if (!this.colorMode.isSelected("Custom")) {
         return null;
      }

      return switch (this.customColorsCount.getSelected()) {
         case "Solo" -> new int[]{this.customColors.getColor1().getColor()};
         case "Duo" -> new int[]{this.customColors.getColor1().getColor(), this.customColors.getColor2().getColor()};
         case "Triple" -> new int[]{
            this.customColors.getColor1().getColor(), this.customColors.getColor2().getColor(), this.customColors.getColor3().getColor()
         };
         case "Quartet" -> this.customColors.getColorValues();
         default -> null;
      };
   }

   @Override
   public boolean isOptimalAim() {
      return this.optimalAim.isValue();
   }

   @Override
   public boolean isStaticMode() {
      return this.staticMode.isValue();
   }

   @Override
   public float getLegacySize() {
      return this.legacySize.getValue();
   }

   public float getSpeedModifier() {
      return this.speedMod.getValue();
   }

   public boolean isRedEffectDisabled() {
      return this.disableRedEffect.isValue();
   }

   @Override
   public Identifier getGhostTexture() {
      return switch (this.ghostsTexture.getSelected()) {
         case "Bloom" -> Identifier.parse("textures/particles/bloom/bloom.png");
         case "Soft" -> Identifier.parse("textures/particles/bloom/bloom_soft.png");
         default -> null;
      };
   }

   @Override
   public Identifier getLegacyTexture() {
      return switch (this.legacyTexture.getSelected()) {
         case "Amogus" -> Identifier.parse("textures/legacy/amongus.png");
         case "Bo" -> Identifier.parse("textures/legacy/bo.png");
         case "Capture" -> Identifier.parse("textures/legacy/capture.png");
         case "Debuda" -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/debuda_target_esp_5.png");
         case "TargetESP 2" -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/targetesp_2.png");
         case "TargetESP 3" -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/targetesp_3.png");
         case "Jeka" -> Identifier.parse("textures/legacy/jeka.png");
         case "Marker" -> Identifier.parse("textures/legacy/marker.png");
         case "Scifi" -> Identifier.parse("textures/legacy/scifi.png");
         case "Simple" -> Identifier.parse("textures/legacy/simple.png");
         case "Skull" -> Identifier.parse("textures/legacy/skull.png");
         case "Vegas" -> Identifier.parse("textures/legacy/vegas.png");
         case "NeverFly", "Rockfly" -> Identifier.parse("textures/legacy/rockfly.png");
         case "NeverFrame" -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/square_frame.png");
         case "NeverMarker" -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/marker.png");
         case "NeverMarker 2" -> Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/never_target.png");
         default -> null;
      };
   }

   @Override
   public String getCircleStyle() {
      return this.circleStyle.getSelected();
   }

   @Override
   public int getSoulsCount() {
      return this.soulsCount.getInt();
   }

   @Override
   public float getSoulsSize() {
      return this.soulsSize.getValue();
   }

   @Override
   public float getSoulsSpeed() {
      return this.soulsSpeed.getValue();
   }

   @Override
   public float getSoulsTrail() {
      return this.soulsTrail.getValue();
   }

   @Override
   public float getChainSpeed() {
      return this.chainSpeed.getValue();
   }

   @Override
   public float getLightningWidth() {
      return this.lightningWidth.getValue();
   }

   @Override
   public float getLightningSpeed() {
      return this.lightningSpeed.getValue();
   }

   @Override
   public int getDotsCount() {
      return this.dotsCount.getInt();
   }

   @Override
   public float getDotsRadius() {
      return this.dotsRadius.getValue();
   }

   @Override
   public float getDotsSpeed() {
      return this.dotsSpeed.getValue();
   }

   @Override
   public float getDotsSize() {
      return this.dotsSize.getValue();
   }

   public void collectDischargeTargets(List<TargetDischargePipeline.DischargeTarget> out) {
      if (this.renderSlots.isEmpty()) {
         return;
      }
      float tickDelta = tickCounter.getGameTimeDeltaPartialTick(false);
      for (RenderSlot slot : this.renderSlots.values()) {
         LivingEntity entity = slot.getEntity();
         float alpha = slot.getAnimationDelta();
         if (entity == null || !entity.isAlive() || alpha <= 0.01F || this.shouldSkipDueToPriority(entity)) {
            continue;
         }
         float red = this.disableRedEffect.isValue() ? 0.0F : Mth.clamp((entity.hurtTime - tickDelta) / 10.0F, 0.0F, 1.0F);
         int baseColor = TargetRenderer.getGradientColor(0, red, this);
         out.add(new TargetDischargePipeline.DischargeTarget(entity, alpha, red, baseColor));
      }
   }

   public float getGhostsLength() {
      return this.ghostsLength.getValue();
   }

   public float getGhostsRadiusModifier() {
      return this.ghostsRadiusModifier.getValue();
   }

   public float getGhostsHeadSize() {
      return this.ghostsHeadSize.getValue();
   }

   public float getGhostsTailSize() {
      return this.ghostsTailSize.getValue();
   }

   public float getGhostsSubdivision() {
      return this.ghostsSubdivision.getValue();
   }

   @Override
   public float getCrystalsDistance() {
      return this.crystalsDistance.getValue();
   }

   @Override
   public float getCrystalsSize() {
      return this.crystalsSize.getValue();
   }

   @Override
   public boolean isCrystalsGlow() {
      return this.crystalsGlow.isValue();
   }

   @Override
   public float getCrystalsGlowSize() {
      return this.crystalsGlowSize.getValue();
   }

   @Override
   public boolean isCrystalsHorizontal() {
      return this.crystalsOrientation.isSelected("Horizontal");
   }

   private boolean shouldSkipDueToPriority(LivingEntity entity) {
      if (entity == null) {
         return false;
      }

      FriendsTargetRender friendsTargetRender = FriendsTargetRender.getInstance();
      if (friendsTargetRender != null && friendsTargetRender.isEnabled()) {
         boolean friendTargetingSame = friendsTargetRender.isFriendTargeting(entity);
         if (!friendTargetingSame) {
            return false;
         }

         String priority = friendsTargetRender.getRenderPriority().getSelected();
         return "Friend".equals(priority);
      } else {
         return false;
      }
   }

   @Generated
   public LivingEntity getTargetEntity() {
      return this.targetEntity;
   }

   @Generated
   public Map<Integer, RenderSlot> getRenderSlots() {
      return this.renderSlots;
   }

   @Generated
   public int getLastActiveTargetId() {
      return this.lastActiveTargetId;
   }

   @Generated
   public SelectSetting getColorMode() {
      return this.colorMode;
   }

   @Generated
   public SelectSetting getCustomColorsCount() {
      return this.customColorsCount;
   }

   @Generated
   public SelectSetting getTargetRenderType() {
      return this.targetRenderType;
   }

   @Generated
   public BooleanSetting getOptimalAim() {
      return this.optimalAim;
   }

   @Generated
   public BooleanSetting getStaticMode() {
      return this.staticMode;
   }

   @Generated
   public SelectSetting getGhostsTexture() {
      return this.ghostsTexture;
   }

   @Generated
   @Override
   public SelectSetting getGhostsBlend() {
      return this.ghostsBlend;
   }

   @Generated
   @Override
   public SelectSetting getGhostsTrajectory() {
      return this.ghostsTrajectory;
   }

   @Generated
   @Override
   public ValueSetting getGhostsCount() {
      return this.ghostsCount;
   }

   @Generated
   public BooleanSetting getCrystalsGlow() {
      return this.crystalsGlow;
   }

   @Generated
   public SelectSetting getCrystalsOrientation() {
      return this.crystalsOrientation;
   }

   @Generated
   public ValueSetting getFollowTime() {
      return this.followTime;
   }

   @Generated
   public ValueSetting getSpeedMod() {
      return this.speedMod;
   }

   @Generated
   public ValueSetting getMaxDistance() {
      return this.maxDistance;
   }

   @Generated
   public BooleanSetting getDisableRedEffect() {
      return this.disableRedEffect;
   }
}
