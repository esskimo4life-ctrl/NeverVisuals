package dev.nevervisuals.implement.features.modules.effects;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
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
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.phys.Vec3;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.EventAttack;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.Render3DUtil;
import dev.nevervisuals.implement.features.modules.client.Optimizations;

public class Afterimage extends Module {
   private static final Identifier BLOOM = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/bloom.png");
   private static final Identifier WHITE_TEX_ID = Identifier.fromNamespaceAndPath("nevervisuals", "afterimage_white");
   private static final double MOTE_WIND = 0.55;

   private final SelectSetting style = new SelectSetting("setting.afterimage.style.name", "setting.afterimage.style.desc")
      .value("Ghost", "Hologram", "Statue", "Shadow", "Sandevistan")
      .selected("Sandevistan");
   private final ValueSetting lifetime = new ValueSetting("setting.afterimage.lifetime.name", "setting.afterimage.lifetime.desc")
      .setValue(0.85F)
      .range(0.3F, 3.0F);
   private final ValueSetting limit = new ValueSetting("setting.afterimage.limit.name", "setting.afterimage.limit.desc")
      .setValue(12.0F)
      .range(1.0F, 24.0F);
   private final ValueSetting rise = new ValueSetting("setting.afterimage.rise.name", "setting.afterimage.rise.desc")
      .setValue(100.0F)
      .range(0.0F, 300.0F);
   private final ValueSetting opacity = new ValueSetting("setting.afterimage.opacity.name", "setting.afterimage.opacity.desc")
      .setValue(100.0F)
      .range(10.0F, 100.0F);
   private final BooleanSetting dust = new BooleanSetting("setting.afterimage.dust.name", "setting.afterimage.dust.desc")
      .setValue(true);
   private final BooleanSetting onWalk = new BooleanSetting("setting.afterimage.onwalk.name", "setting.afterimage.onwalk.desc")
      .setValue(true);
   private final ValueSetting walkStep = new ValueSetting("setting.afterimage.walkstep.name", "setting.afterimage.walkstep.desc")
      .setValue(0.38F)
      .range(0.15F, 1.50F)
      .visible(this.onWalk::isValue);
   private final BooleanSetting onJump = new BooleanSetting("setting.afterimage.onjump.name", "setting.afterimage.onjump.desc")
      .setValue(true);
   private final BooleanSetting onLand = new BooleanSetting("setting.afterimage.onland.name", "setting.afterimage.onland.desc")
      .setValue(true);
   private final BooleanSetting onSprint = new BooleanSetting("setting.afterimage.onsprint.name", "setting.afterimage.onsprint.desc")
      .setValue(false);
   private final ValueSetting sprintInterval = new ValueSetting("setting.afterimage.interval.name", "setting.afterimage.interval.desc")
      .setValue(0.25F)
      .range(0.1F, 1.0F)
      .visible(this.onSprint::isValue);
   private final BooleanSetting onHit = new BooleanSetting("setting.afterimage.onhit.name", "setting.afterimage.onhit.desc")
      .setValue(false);
   private final BooleanSetting sandevistanLines = new BooleanSetting("setting.afterimage.sandevistanlines.name", "setting.afterimage.sandevistanlines.desc")
      .setValue(true)
      .visible(() -> this.style.isSelected("Sandevistan"));
   private final SelectSetting colorMode = new SelectSetting("setting.afterimage.colormode.name", "setting.afterimage.colormode.desc")
      .value("Sync", "Custom")
      .selected("Sync");
   private final ColorSetting customColor = new ColorSetting("setting.afterimage.customcolor.name", "setting.afterimage.customcolor.desc")
      .setColor(0xFF64B5F6)
      .visible(() -> this.colorMode.isSelected("Custom"));
   private final ColorSetting customColor2 = new ColorSetting("setting.afterimage.customcolor2.name", "setting.afterimage.customcolor2.desc")
      .setColor(0xFFFFFFFF)
      .visible(() -> this.colorMode.isSelected("Custom"));

   private final List<Afterimage.Echo> echoes = new ArrayList<>();
   private final List<double[]> motes = new ArrayList<>();
   private final Random random = new Random();
   private boolean wasOnGround = true;
   private int airTicks;
   private int sprintTicks;
   private float moteBudget;
   private long lastFrameNanos = -1L;
   private Vec3 lastWalkCapturePos;
   private int echoSequence;

   private PlayerModel wideModel;
   private PlayerModel slimModel;
   private boolean whiteRegistered;

   public static Afterimage getInstance() {
      return Instance.get(Afterimage.class);
   }

   public Afterimage() {
      super("module.afterimage.name", ModuleCategory.EFFECTS);
      this.setup(
         this.style,
         this.lifetime,
         this.limit,
         this.rise,
         this.opacity,
         this.dust,
         this.onWalk,
         this.walkStep,
         this.onJump,
         this.onLand,
         this.onSprint,
         this.sprintInterval,
         this.onHit,
         this.sandevistanLines,
         this.colorMode,
         this.customColor,
         this.customColor2
      );
   }

   @Override
   public void deactivate() {
      super.deactivate();
      this.clearState();
   }

   @EventHandler
   public void onWorldJoin(PlayerJoinWorldEvent event) {
      this.clearState();
   }

   private void clearState() {
      this.echoes.clear();
      this.motes.clear();
      this.sprintTicks = 0;
      this.airTicks = 0;
      this.moteBudget = 0.0F;
      this.lastFrameNanos = -1L;
      this.lastWalkCapturePos = null;
      this.echoSequence = 0;
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.level == null) {
         return;
      }

      LocalPlayer player = mc.player;
      boolean ground = player.onGround();
      if (!ground) {
         this.airTicks++;
      }

      if (this.wasOnGround && !ground && player.getDeltaMovement().y > 0.2 && this.onJump.isValue()) {
         this.capture(player);
      }

      if (!this.wasOnGround && ground && this.airTicks > 5 && this.onLand.isValue()) {
         this.capture(player);
      }

      if (ground) {
         this.airTicks = 0;
      }

      this.wasOnGround = ground;
      if (this.onWalk.isValue()) {
         Vec3 curPos = player.position();
         double step = Math.max(0.12, this.walkStep.getValue());
         if (this.lastWalkCapturePos == null) {
            this.lastWalkCapturePos = curPos;
         } else if (curPos.distanceToSqr(this.lastWalkCapturePos) >= step * step) {
            this.lastWalkCapturePos = curPos;
            this.capture(player);
         }
      } else {
         this.lastWalkCapturePos = null;
      }

      if (this.onSprint.isValue() && player.isSprinting()) {
         if (++this.sprintTicks >= Math.max(2, Math.round(this.sprintInterval.getValue() * 20.0F))) {
            this.sprintTicks = 0;
            this.capture(player);
         }
      } else {
         this.sprintTicks = 0;
      }
   }

   @EventHandler
   public void onAttack(EventAttack event) {
      if (this.isEnabled() && this.onHit.isValue() && !event.isPre() && mc.player != null) {
         this.capture(mc.player);
      }
   }

   @SuppressWarnings("unchecked")
   private void capture(LocalPlayer player) {
      if (player.isSpectator()
         || player.isInvisible()
         || player.isFallFlying()
         || player.isVisuallySwimming()
         || player.isSleeping()
         || player.isPassenger()) {
         return;
      }

      boolean isSlim = player.getSkin().model() == PlayerModelType.SLIM;
      PlayerModel model = this.getModel(isSlim);
      if (model == null) {
         return;
      }

      EntityRenderer<?, ?> renderer = mc.getEntityRenderDispatcher().getRenderer(player);
      if (!(renderer instanceof AvatarRenderer<?> rawRenderer)) {
         return;
      }

      AvatarRenderer<AbstractClientPlayer> avatarRenderer = (AvatarRenderer<AbstractClientPlayer>)rawRenderer;
      AvatarRenderState state = avatarRenderer.createRenderState();
      avatarRenderer.extractRenderState(player, state, 1.0F);
      model.setupAnim(state);

      Afterimage.Echo echo = new Afterimage.Echo();
      echo.x = player.getX();
      echo.y = player.getY();
      echo.z = player.getZ();
      echo.yaw = Mth.rotLerp(1.0F, player.yBodyRotO, player.yBodyRot);
      echo.crouching = state.isCrouching;
      echo.light = mc.getEntityRenderDispatcher().getPackedLightCoords(player, 1.0F);
      echo.skin = player.getSkin().body().texturePath();
      echo.slim = isSlim;
      echo.head = model.head.storePose();
      echo.body = model.body.storePose();
      echo.rightArm = model.rightArm.storePose();
      echo.leftArm = model.leftArm.storePose();
      echo.rightLeg = model.rightLeg.storePose();
      echo.leftLeg = model.leftLeg.storePose();
      echo.hat = player.isModelPartShown(PlayerModelPart.HAT);
      echo.jacket = player.isModelPartShown(PlayerModelPart.JACKET);
      echo.leftSleeve = player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
      echo.rightSleeve = player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
      echo.leftPants = player.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG);
      echo.rightPants = player.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG);
      echo.seq = this.echoSequence++;
      this.echoes.add(echo);

      int cap = Math.max(1, this.limit.getInt());
      while (this.echoes.size() > cap) {
         this.echoes.remove(0);
      }
   }

   public void submitWorld(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos) {
      if (!this.isEnabled() || mc.player == null || mc.level == null) {
         return;
      }

      long nowNanos = System.nanoTime();
      float dt = this.lastFrameNanos > 0L ? Math.min(0.1F, (float)(nowNanos - this.lastFrameNanos) / 1.0E9F) : 0.0F;
      this.lastFrameNanos = nowNanos;
      float life = Math.max(0.2F, this.lifetime.getValue());

      for (int i = this.echoes.size() - 1; i >= 0; i--) {
         Afterimage.Echo echo = this.echoes.get(i);
         echo.age += dt;
         if (echo.age >= life) {
            this.echoes.remove(i);
         }
      }

      this.advanceMotes(dt, life, (float)(nowNanos % 1_000_000_000_000L) / 1.0E9F);
      if (this.echoes.isEmpty()) {
         return;
      }

      this.ensureWhiteTexture();
      String styleName = this.style.getSelected();
      float baseOpacity = this.opacity.getValue() / 100.0F;
      float lift = this.rise.getValue() / 100.0F;

      for (Afterimage.Echo echo : this.echoes) {
         PlayerModel model = this.getModel(echo.slim);
         if (model == null) {
            continue;
         }

         float t = Math.max(0.0F, Math.min(1.0F, echo.age / life));
         float fade = "Statue".equals(styleName)
            ? 1.0F - Math.max(0.0F, Math.min(1.0F, (t - 0.45F) / 0.55F))
            : (float)Math.pow(1.0F - t, 1.5);

         double dx = echo.x - camPos.x;
         double dy = echo.y + 1.0 - camPos.y;
         double dz = echo.z - camPos.z;
         float nearFade = smoothstep(0.7F, 1.5F, (float)Math.sqrt(dx * dx + dy * dy + dz * dz));
         float visible = fade * nearFade * baseOpacity;
         if (visible <= 0.01F) {
            continue;
         }

         int tint = "Sandevistan".equals(styleName) ? sandevistanColor(echo.seq, t) : this.getAccentColor(t);
         int light = "Statue".equals(styleName) ? echo.light : 15728880;
         int argb;
         RenderType renderType;

         switch (styleName) {
            case "Sandevistan" -> {
               renderType = RenderTypes.entityTranslucentEmissive(WHITE_TEX_ID);
               argb = ColorUtil.multAlpha(tint, visible * 0.72F);
            }
            case "Hologram" -> {
               renderType = RenderTypes.entityTranslucentEmissive(WHITE_TEX_ID);
               argb = ColorUtil.multAlpha(tint, visible * 0.62F);
            }
            case "Statue" -> {
               renderType = RenderTypes.entityTranslucent(WHITE_TEX_ID);
               argb = ColorUtil.multAlpha(ColorUtil.overCol(0xFF8C929A, tint, 0.20F), visible * 0.92F);
            }
            case "Shadow" -> {
               renderType = RenderTypes.entityTranslucent(WHITE_TEX_ID);
               argb = ColorUtil.multAlpha(0xFF07080C, visible * 0.72F);
            }
            default -> {
               Identifier skinTex = echo.skin != null ? echo.skin : WHITE_TEX_ID;
               renderType = RenderTypes.entityTranslucent(skinTex);
               argb = ColorUtil.multAlpha(ColorUtil.overCol(0xFFFFFFFF, tint, 0.55F), visible * 0.80F);
            }
         }

         boolean isSandevistan = "Sandevistan".equals(styleName);
         double liftOffset = isSandevistan ? 0.0 : (double)(t * t * 0.45F * lift);
         float grow = 0.9375F * (1.0F + (isSandevistan || "Statue".equals(styleName) ? 0.0F : 0.05F * t));

         poseStack.pushPose();
         poseStack.setIdentity();
         poseStack.translate(echo.x - camPos.x, echo.y + liftOffset + (echo.crouching ? -0.125 : 0.0) - camPos.y, echo.z - camPos.z);
         poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - echo.yaw));
         poseStack.scale(-grow, -grow, grow);
         poseStack.translate(0.0F, -1.501F, 0.0F);

         final Afterimage.Echo snap = echo;
         final PlayerModel targetModel = model;
         final int finalLight = light;
         final int finalColor = argb;

         collector.submitCustomGeometry(poseStack, renderType, (pose, consumer) -> {
            targetModel.allParts().forEach(part -> part.visible = true);
            targetModel.head.loadPose(snap.head);
            targetModel.body.loadPose(snap.body);
            targetModel.rightArm.loadPose(snap.rightArm);
            targetModel.leftArm.loadPose(snap.leftArm);
            targetModel.rightLeg.loadPose(snap.rightLeg);
            targetModel.leftLeg.loadPose(snap.leftLeg);
            targetModel.hat.visible = snap.hat;
            targetModel.jacket.visible = snap.jacket;
            targetModel.leftSleeve.visible = snap.leftSleeve;
            targetModel.rightSleeve.visible = snap.rightSleeve;
            targetModel.leftPants.visible = snap.leftPants;
            targetModel.rightPants.visible = snap.rightPants;

            PoseStack localStack = new PoseStack();
            localStack.last().pose().set(pose.pose());
            localStack.last().normal().set(pose.normal());
            targetModel.renderToBuffer(localStack, consumer, finalLight, OverlayTexture.NO_OVERLAY, finalColor);
         });

         poseStack.popPose();
      }
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent event) {
      if (!this.isEnabled() || mc.gameRenderer == null) {
         return;
      }

      if (this.style.isSelected("Sandevistan") && this.sandevistanLines.isValue() && this.echoes.size() >= 2) {
         float life = Math.max(0.2F, this.lifetime.getValue());
         float baseOp = this.opacity.getValue() / 100.0F;
         for (int i = 1; i < this.echoes.size(); i++) {
            Afterimage.Echo a = this.echoes.get(i - 1);
            Afterimage.Echo b = this.echoes.get(i);
            float tb = Math.max(0.0F, Math.min(1.0F, b.age / life));
            float alpha = (float)Math.pow(1.0F - tb, 1.4) * baseOp * 0.75F;
            if (alpha <= 0.02F) {
               continue;
            }
            int cA = ColorUtil.multAlpha(sandevistanColor(a.seq, Math.min(1.0F, a.age / life)), alpha);
            int cB = ColorUtil.multAlpha(sandevistanColor(b.seq, tb), alpha);
            double[] heights = {0.35, 0.95, 1.45};
            for (double hOff : heights) {
               Render3DUtil.drawLine(
                  null,
                  new Vec3(a.x, a.y + hOff, a.z),
                  new Vec3(b.x, b.y + hOff, b.z),
                  cA,
                  cB,
                  1.8F,
                  true
               );
            }
         }
      }

      if (!this.dust.isValue() || this.motes.isEmpty()) {
         return;
      }

      Vec3 camPos = mc.gameRenderer.getMainCamera().position();
      float time = (float)(System.currentTimeMillis() % 100000L) / 1000.0F;
      for (double[] mote : this.motes) {
         Vec3 pos = new Vec3(mote[0], mote[1], mote[2]);
         float dist = (float)pos.distanceTo(camPos);
         float t = (float)(mote[3] / mote[4]);
         float visible = (float)Math.min(1.0, mote[3] / 0.1) * (1.0F - t) * smoothstep(0.4F, 0.9F, dist);
         if (visible <= 0.01F) {
            continue;
         }
         float sz = (float)(mote[5] * (1.0F - 0.5F * t) * 2.2);
         int col = ColorUtil.multAlpha(this.getAccentColor((float)mote[6] + time * 0.15F), visible * 0.9F);
         Render3DUtil.drawBillboardAdditive(BLOOM, pos, sz, col, true);
      }
   }

   private void advanceMotes(float dt, float life, float time) {
      for (int i = this.motes.size() - 1; i >= 0; i--) {
         double[] mote = this.motes.get(i);
         mote[3] += dt;
         if (mote[3] >= mote[4]) {
            this.motes.remove(i);
         } else {
            double wx = Math.sin(mote[1] * 1.4 + time * 1.1) * 0.35;
            double wy = Math.cos(mote[0] * 1.1 + mote[2] * 1.1 + time * 0.8) * 0.20 + 0.15;
            double wz = Math.cos(mote[1] * 1.4 - time * 1.0) * 0.35;
            mote[1] += mote[7] * dt;
            mote[0] += (Math.sin(mote[3] * 3.0 + mote[6] * 20.0) * 0.12 + wx * MOTE_WIND) * dt;
            mote[1] += wy * MOTE_WIND * 0.5 * dt;
            mote[2] += wz * MOTE_WIND * dt;
         }
      }

      if (this.dust.isValue() && !this.echoes.isEmpty() && dt > 0.0F) {
         Optimizations opt = Optimizations.getInstance();
         int maxMotes = (opt != null && opt.isParticleLimitEnabled()) ? Math.min(220, Math.max(24, opt.getMaxParticles() / 2)) : 220;
         this.moteBudget += dt * 16.0F * this.echoes.size();

         while (this.moteBudget >= 1.0F && this.motes.size() < maxMotes) {
            this.moteBudget--;
            Afterimage.Echo echo = this.echoes.get(this.random.nextInt(this.echoes.size()));
            float t = echo.age / life;
            if (t >= 0.15F) {
               double angle = this.random.nextDouble() * Math.PI * 2.0;
               double radius = this.random.nextDouble() * 0.28;
               this.motes.add(
                  new double[]{
                     echo.x + Math.cos(angle) * radius,
                     echo.y + this.random.nextDouble() * 1.8,
                     echo.z + Math.sin(angle) * radius,
                     0.0,
                     0.6 + this.random.nextDouble() * 0.7,
                     0.024 + this.random.nextDouble() * 0.03,
                     this.random.nextDouble(),
                     0.35 + this.random.nextDouble() * 0.6
                  }
               );
            }
         }
         if (this.moteBudget > 4.0F) {
            this.moteBudget = 4.0F;
         }
      }
   }

   private static int sandevistanColor(int seq, float ageFraction) {
      int[] edgerunnerPalette = new int[]{
         0xFF00F0FF, // Electric Cyan
         0xFF00FF9F, // Acid Emerald
         0xFFFCEE0A, // Cyberpunk Yellow
         0xFFFF4D6D, // Hot Neon Coral
         0xFFFF00A8, // Edgerunners Magenta
         0xFF7B5CFF  // Netrunner Violet
      };
      float pos = ((seq * 0.65F) + ageFraction * 1.4F) % edgerunnerPalette.length;
      if (pos < 0.0F) pos += edgerunnerPalette.length;
      int idx0 = (int) pos % edgerunnerPalette.length;
      int idx1 = (idx0 + 1) % edgerunnerPalette.length;
      float frac = pos - (int) pos;
      return ColorUtil.overCol(edgerunnerPalette[idx0], edgerunnerPalette[idx1], frac);
   }

   private int getAccentColor(float phase) {
      float k = (float)(0.5 + 0.5 * Math.sin(phase * Math.PI * 2.0));
      if (this.colorMode.isSelected("Custom")) {
         return ColorUtil.overCol(this.customColor.getColor(), this.customColor2.getColor(), k);
      }
      return ColorUtil.overCol(ColorUtil.getClientColor(), ColorUtil.getClientColorFade(180), k);
   }

   private PlayerModel getModel(boolean slim) {
      EntityModelSet models = mc.getEntityModels();
      if (models == null) {
         return null;
      }
      try {
         if (slim) {
            if (this.slimModel == null) {
               this.slimModel = new PlayerModel(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
            }
            return this.slimModel;
         }
         if (this.wideModel == null) {
            this.wideModel = new PlayerModel(models.bakeLayer(ModelLayers.PLAYER), false);
         }
         return this.wideModel;
      } catch (Throwable ignored) {
         return null;
      }
   }

   private void ensureWhiteTexture() {
      if (this.whiteRegistered || mc.getTextureManager() == null) {
         return;
      }
      try {
         NativeImage img = new NativeImage(1, 1, false);
         img.setPixel(0, 0, 0xFFFFFFFF);
         DynamicTexture tex = new DynamicTexture(() -> "nevervisuals_afterimage_white", img);
         mc.getTextureManager().register(WHITE_TEX_ID, tex);
         this.whiteRegistered = true;
      } catch (Throwable ignored) {
      }
   }

   private static float smoothstep(float edge0, float edge1, float x) {
      float t = Math.max(0.0F, Math.min(1.0F, (x - edge0) / Math.max(1.0E-4F, edge1 - edge0)));
      return t * t * (3.0F - 2.0F * t);
   }

   private static final class Echo {
      double x;
      double y;
      double z;
      float yaw;
      boolean crouching;
      int light;
      Identifier skin;
      boolean slim;
      float age;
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
      int seq;
   }
}
