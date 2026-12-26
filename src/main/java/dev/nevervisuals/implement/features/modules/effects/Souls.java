package dev.nevervisuals.implement.features.modules.effects;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.phys.Vec3;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.entity.EntityDeathEvent;
import dev.nevervisuals.api.event.events.player.EventAttack;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.api.event.events.world.PlayerLeaveWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.MultiSelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.Render3DUtil;
import dev.nevervisuals.implement.features.modules.client.Optimizations;

/**
 * Releases a rising luminous soul on entity death and totem pop for players, mobs, and self.
 */
public class Souls extends Module {
   private static final Identifier BLOOM = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/bloom.png");
   private static final Identifier STAR = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/star.png");
   private static final Identifier WHITE_TEX_ID = Identifier.fromNamespaceAndPath("nevervisuals", "souls_white");
   private static final float GHOST_ALPHA_START = 0.82F;
   private static final float SPIN_DEGREES = 180.0F;
   private static final long LAST_HIT_WINDOW_MS = 4000L;
   private static final long DEDUP_COOLDOWN_MS = 600L;

   private final MultiSelectSetting targets = new MultiSelectSetting("Targets", "Entities that release a soul")
      .value("Players", "Mobs", "Self")
      .selected("Players", "Mobs", "Self");
   private final BooleanSetting onDeath = new BooleanSetting("setting.souls.ondeath.name", "setting.souls.ondeath.desc").setValue(true);
   private final BooleanSetting onTotem = new BooleanSetting("setting.souls.ontotem.name", "setting.souls.ontotem.desc").setValue(true);
   private final ValueSetting duration = new ValueSetting("setting.souls.duration.name", "setting.souls.duration.desc")
      .setValue(14.6F)
      .range(0.6F, 16F);
   private final ValueSetting riseHeight = new ValueSetting("setting.souls.rise.name", "setting.souls.rise.desc")
      .setValue(12F)
      .range(0.8F, 16F);
   private final SelectSetting colorMode = new SelectSetting("setting.souls.colormode.name", "setting.souls.colormode.desc")
      .value("Gold", "Sync", "Ghost White", "Custom")
      .selected("Gold");
   private final ColorSetting soulColor = new ColorSetting("setting.souls.color.name", "setting.souls.color.desc")
      .setColor(0xFF93C5FD)
      .visible(() -> this.colorMode.isSelected("Custom"));
   private final BooleanSetting particles = new BooleanSetting("setting.souls.particles.name", "setting.souls.particles.desc").setValue(true);

   private final List<Soul> souls = new ArrayList<>();
   private final Map<Integer, Long> recentEntitySpawns = new HashMap<>();
   private LivingEntity lastTarget;
   private long lastHitAt;
   private PlayerModel wideModel;
   private PlayerModel slimModel;
   private boolean whiteRegistered;

   public static Souls getInstance() {
      return Instance.get(Souls.class);
   }

   public Souls() {
      super("module.souls.name", ModuleCategory.EFFECTS);
      this.setup(this.targets, this.onDeath, this.onTotem, this.duration, this.riseHeight, this.colorMode, this.soulColor, this.particles);
   }

   @Override
   public void deactivate() {
      this.souls.clear();
      this.recentEntitySpawns.clear();
      this.lastTarget = null;
      super.deactivate();
   }

   @EventHandler
   public void onWorldJoin(PlayerJoinWorldEvent event) {
      this.souls.clear();
      this.recentEntitySpawns.clear();
      this.lastTarget = null;
   }

   @EventHandler
   public void onWorldLeave(PlayerLeaveWorldEvent event) {
      this.souls.clear();
      this.recentEntitySpawns.clear();
      this.lastTarget = null;
   }

   @EventHandler
   public void onAttack(EventAttack event) {
      if (this.isEnabled() && event.isPre() && event.getTarget() instanceof LivingEntity living && living != mc.player) {
         this.lastTarget = living;
         this.lastHitAt = System.currentTimeMillis();
      }
   }

   @EventHandler
   public void onDeath(EntityDeathEvent event) {
      if (!this.isEnabled() || !this.onDeath.isValue()) {
         return;
      }
      if (event.entity() instanceof LivingEntity living && this.accepts(living)) {
         if (this.lastTarget == living) {
            this.lastTarget = null;
         }
         this.trySpawnSoul(living);
      }
   }

   public void onTotemPop(Entity entity) {
      if (!this.isEnabled() || !this.onTotem.isValue() || mc.level == null) {
         return;
      }
      if (entity instanceof LivingEntity living && this.accepts(living)) {
         this.trySpawnSoul(living);
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.level == null || mc.player == null) {
         return;
      }
      long now = System.currentTimeMillis();
      this.recentEntitySpawns.entrySet().removeIf(e -> now - e.getValue() > DEDUP_COOLDOWN_MS);

      if (this.onDeath.isValue() && this.lastTarget != null) {
         boolean dead = !this.lastTarget.isAlive() || this.lastTarget.isDeadOrDying() || this.lastTarget.getHealth() <= 0.0F;
         if (dead && now - this.lastHitAt <= LAST_HIT_WINDOW_MS) {
            if (this.accepts(this.lastTarget)) {
               this.trySpawnSoul(this.lastTarget);
            }
            this.lastTarget = null;
         } else if (dead || now - this.lastHitAt > LAST_HIT_WINDOW_MS) {
            this.lastTarget = null;
         }
      }
   }

   private boolean accepts(LivingEntity entity) {
      if (entity == mc.player) {
         return this.targets.isSelected("Self");
      }
      if (entity instanceof Player) {
         return this.targets.isSelected("Players");
      }
      return this.targets.isSelected("Mobs");
   }

   private void trySpawnSoul(LivingEntity entity) {
      long now = System.currentTimeMillis();
      int id = entity.getId();
      Long prev = this.recentEntitySpawns.get(id);
      if (prev != null && now - prev < DEDUP_COOLDOWN_MS) {
         return;
      }
      this.recentEntitySpawns.put(id, now);
      this.spawnSoul(entity);
   }

   private void spawnSoul(LivingEntity entity) {
      Soul soul = new Soul();
      soul.x = entity.getX();
      soul.y = entity.getY() + 0.1;
      soul.z = entity.getZ();
      soul.height = Math.max(0.6F, entity.getBbHeight());
      soul.width = Math.max(0.5F, entity.getBbWidth());
      soul.yaw = Mth.rotLerp(1.0F, entity.yBodyRotO, entity.yBodyRot);
      soul.startMs = System.currentTimeMillis();

      if (entity instanceof AbstractClientPlayer player) {
         this.ensureModels();
         boolean slim = player.getSkin().model() == PlayerModelType.SLIM;
         PlayerModel model = slim ? this.slimModel : this.wideModel;
         EntityRenderer<?, ?> renderer = model != null ? mc.getEntityRenderDispatcher().getRenderer(player) : null;
         if (model != null && renderer instanceof AvatarRenderer<?> rawRenderer) {
            @SuppressWarnings("unchecked")
            AvatarRenderer<AbstractClientPlayer> avatarRenderer = (AvatarRenderer<AbstractClientPlayer>)rawRenderer;
            AvatarRenderState state = avatarRenderer.createRenderState();
            avatarRenderer.extractRenderState(player, state, 1.0F);
            model.setupAnim(state);

            soul.hasPlayerPose = true;
            soul.slim = slim;
            soul.skin = player.getSkin().body().texturePath();
            soul.head = model.head.storePose();
            soul.body = model.body.storePose();
            soul.rightArm = model.rightArm.storePose();
            soul.leftArm = model.leftArm.storePose();
            soul.rightLeg = model.rightLeg.storePose();
            soul.leftLeg = model.leftLeg.storePose();
            soul.hat = player.isModelPartShown(PlayerModelPart.HAT);
            soul.jacket = player.isModelPartShown(PlayerModelPart.JACKET);
            soul.leftSleeve = player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
            soul.rightSleeve = player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
            soul.leftPants = player.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG);
            soul.rightPants = player.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG);
         }
      }

      this.souls.add(soul);
      while (this.souls.size() > 20) {
         this.souls.removeFirst();
      }
   }

   public void submitWorld(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos) {
      if (!this.isEnabled() || this.souls.isEmpty() || mc.level == null) {
         return;
      }
      this.ensureWhiteTexture();

      long now = System.currentTimeMillis();
      long durMs = Math.max(400L, Math.round(this.duration.getValue() * 1000.0F));
      float maxRise = this.riseHeight.getValue();

      Iterator<Soul> it = this.souls.iterator();
      while (it.hasNext()) {
         Soul soul = it.next();
         float t = (float)(now - soul.startMs) / durMs;
         if (t >= 1.0F) {
            it.remove();
            continue;
         }
         dev.nevervisuals.implement.features.modules.effects.killeffects.KillEffectBridge.soulLight(
            poseStack, collector, camPos, new Vec3(soul.x,soul.y,soul.z),t,maxRise,resolveTint(),particles.isValue());
         if (!soul.hasPlayerPose) {
            continue;
         }
         PlayerModel model = soul.slim ? this.slimModel : this.wideModel;
         if (model == null) {
            continue;
         }

         float riseT = smoothstep(.18F,.68F,t);
         float alphaK = 1.0F - smoothstep(.52F,.66F,t);
         float alpha = Mth.clamp(alphaK * GHOST_ALPHA_START, 0.0F, 1.0F);
         if (alpha <= 0.015F) {
            continue;
         }

         double wy = soul.y + riseT * maxRise;
         float rotYaw = soul.yaw + t * SPIN_DEGREES;
         int tint = ColorUtil.overCol(0xFFFFFFFF, this.resolveTint(), 0.62F);
         int argb = ColorUtil.multAlpha(tint, alpha);
         Identifier tex = soul.skin != null ? soul.skin : WHITE_TEX_ID;
         RenderType rt = RenderTypes.entityTranslucent(tex);

         final PartPose pHead = soul.head;
         final PartPose pBody = soul.body;
         final PartPose pRArm = soul.rightArm;
         final PartPose pLArm = soul.leftArm;
         final PartPose pRLeg = soul.rightLeg;
         final PartPose pLLeg = soul.leftLeg;
         final boolean hat = soul.hat;
         final boolean jacket = soul.jacket;
         final boolean lSleeve = soul.leftSleeve;
         final boolean rSleeve = soul.rightSleeve;
         final boolean lPants = soul.leftPants;
         final boolean rPants = soul.rightPants;

         poseStack.pushPose();
         poseStack.setIdentity();
         poseStack.translate(soul.x - camPos.x, wy - camPos.y, soul.z - camPos.z);
         poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - rotYaw));
         poseStack.scale(-0.9375F, -0.9375F, 0.9375F);
         poseStack.translate(0.0F, -1.501F, 0.0F);

         collector.submitCustomGeometry(poseStack, rt, (pose, consumer) -> {
            model.allParts().forEach(part -> part.visible = true);
            model.head.loadPose(pHead);
            model.body.loadPose(pBody);
            model.rightArm.loadPose(pRArm);
            model.leftArm.loadPose(pLArm);
            model.rightLeg.loadPose(pRLeg);
            model.leftLeg.loadPose(pLLeg);
            model.hat.visible = hat;
            model.jacket.visible = jacket;
            model.leftSleeve.visible = lSleeve;
            model.rightSleeve.visible = rSleeve;
            model.leftPants.visible = lPants;
            model.rightPants.visible = rPants;
            PoseStack localStack = new PoseStack();
            localStack.last().pose().set(pose.pose());
            localStack.last().normal().set(pose.normal());
            model.renderToBuffer(localStack, consumer, 15728880, OverlayTexture.NO_OVERLAY, argb);
         });
         poseStack.popPose();
      }
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent event) {
      if (!this.isEnabled() || this.souls.isEmpty() || mc.level == null) {
         return;
      }
      long now = System.currentTimeMillis();
      long durMs = Math.max(400L, Math.round(this.duration.getValue() * 1000.0F));
      float maxRise = this.riseHeight.getValue();
      int tint = this.resolveTint();
      int wisps = this.particles.isValue() ? Math.min(6, Math.max(2, Optimizations.scaleParticleCount(6))) : 0;

      Iterator<Soul> it = this.souls.iterator();
      while (it.hasNext()) {
         Soul soul = it.next();
         float t = (float)(now - soul.startMs) / durMs;
         if (t >= 1.0F) {
            it.remove();
            continue;
         }
         if (t < 0.0F) {
            continue;
         }

         float riseT = smoothstep(.18F,.68F,t);
         float alphaK = 1.0F - smoothstep(.52F,.66F,t);
         if (alphaK <= .005F) continue;
         float scale = Mth.clamp(soul.height * 0.6F, 0.7F, 1.4F);
         double centerY = soul.y + riseT * maxRise + soul.height * 0.55;
         Vec3 origin = new Vec3(soul.x, soul.y + 0.15, soul.z);
         Vec3 center = new Vec3(soul.x, centerY, soul.z);

         // Ethereal ascending spirit tail + multi-layer glowing soul orb/star
         Render3DUtil.drawLine(
            event.getStack().last(),
            origin,
            center,
            ColorUtil.multAlpha(tint, alphaK * 0.08F),
            ColorUtil.multAlpha(tint, alphaK * 0.78F),
            2.6F * scale,
            true
         );
         Render3DUtil.drawBillboard(BLOOM, center, 1.35F * scale, ColorUtil.multAlpha(tint, alphaK * 0.72F), true);
         Render3DUtil.drawBillboardAdditive(BLOOM, center, 0.85F * scale, ColorUtil.multAlpha(tint, alphaK * 0.90F), true);
         Render3DUtil.drawBillboardAdditive(STAR, center, 0.50F * scale, ColorUtil.multAlpha(0xFFFFFFFF, alphaK * 0.95F), true);

         if (wisps > 0) {
            double rad = Math.max(0.45, soul.width * 0.72);
            for (int i = 0; i < wisps; i++) {
               double ang = (now / 320.0) + i * (Math.PI * 2.0 / wisps);
               double wpx = soul.x + Math.cos(ang) * rad;
               double wpz = soul.z + Math.sin(ang) * rad;
               double wpy = centerY + Math.sin(ang * 1.6 + t * 5.0) * 0.35;
               Vec3 wp = new Vec3(wpx, wpy, wpz);
               double prevAng = ang - 0.38;
               Vec3 prevWp = new Vec3(
                  soul.x + Math.cos(prevAng) * rad * 0.92,
                  wpy - 0.14,
                  soul.z + Math.sin(prevAng) * rad * 0.92
               );
               Render3DUtil.drawLine(
                  event.getStack().last(),
                  prevWp,
                  wp,
                  ColorUtil.multAlpha(tint, alphaK * 0.05F),
                  ColorUtil.multAlpha(tint, alphaK * 0.65F),
                  1.8F,
                  true
               );
               Render3DUtil.drawBillboard(BLOOM, wp, 0.30F * scale, ColorUtil.multAlpha(tint, alphaK * 0.62F), true);
               Render3DUtil.drawBillboardAdditive(BLOOM, wp, 0.34F * scale, ColorUtil.multAlpha(tint, alphaK * 0.78F), true);
            }
         }
      }
   }

   private int resolveTint() {
      if (this.colorMode.isSelected("Gold")) return 0xFFFFDA72;
      if (this.colorMode.isSelected("Ghost White")) {
         return 0xFFEAF2FF;
      }
      if (this.colorMode.isSelected("Custom")) {
         return this.soulColor.getColor();
      }
      return ColorUtil.getClientColor();
   }

   private void ensureModels() {
      if (this.wideModel != null && this.slimModel != null) {
         return;
      }
      EntityModelSet models = mc.getEntityModels();
      if (models != null) {
         this.wideModel = new PlayerModel(models.bakeLayer(ModelLayers.PLAYER), false);
         this.slimModel = new PlayerModel(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
         this.wideModel.allParts().forEach(p -> p.visible = true);
         this.slimModel.allParts().forEach(p -> p.visible = true);
      }
   }

   private void ensureWhiteTexture() {
      if (!this.whiteRegistered && mc.getTextureManager() != null) {
         NativeImage img = new NativeImage(1, 1, false);
         img.setPixel(0, 0, -1);
         mc.getTextureManager().register(WHITE_TEX_ID, new DynamicTexture(() -> "souls_white", img));
         this.whiteRegistered = true;
      }
   }

   private static float smoothstep(float e0, float e1, float x) {
      float t = Math.max(0.0F, Math.min(1.0F, (x - e0) / (e1 - e0)));
      return t * t * (3.0F - 2.0F * t);
   }

   private static final class Soul {
      double x;
      double y;
      double z;
      float height;
      float width;
      float yaw;
      long startMs;
      boolean hasPlayerPose;
      boolean slim;
      Identifier skin;
      PartPose head;
      PartPose body;
      PartPose rightArm;
      PartPose leftArm;
      PartPose rightLeg;
      PartPose leftLeg;
      boolean hat;
      boolean jacket;
      boolean leftSleeve;
      boolean rightSleeve;
      boolean leftPants;
      boolean rightPants;
   }
}
