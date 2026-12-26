package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.ProjectionUtil;
import dev.nevervisuals.base.util.render.compat.RawFramebuffer;
import dev.nevervisuals.mixins.accessor.RenderTypeAccessor;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class KillEffectBridge {
   private static final int MAX_ACTIVE_EFFECTS = 16;
   private static final Deque<ParticleEffect> EFFECTS = new ArrayDeque<>();
   private static volatile List<ParticleEffect> renderEffects = List.of();
   private static ClientLevel trackedLevel;
   private static boolean gpuEnabled = true;
   private static boolean gpuActive = false;

   private static final RenderPipeline PULSE_SOLID_PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
      .withLocation(Identifier.parse("nevervisuals:pipeline/pulse_solid_quads"))
      .withVertexShader("core/position_color")
      .withFragmentShader("core/position_color")
      .withBlend(BlendFunction.TRANSLUCENT)
      .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
      .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
      .withDepthWrite(true)
      .withCull(false)
      .build();

   private static final RenderPipeline PULSE_TRANSLUCENT_PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
      .withLocation(Identifier.parse("nevervisuals:pipeline/pulse_translucent_quads"))
      .withVertexShader("core/position_color")
      .withFragmentShader("core/position_color")
      .withBlend(BlendFunction.TRANSLUCENT)
      .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
      .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
      .withDepthWrite(false)
      .withCull(false)
      .build();

   private static final RenderPipeline PULSE_ENERGY_PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
      .withLocation(Identifier.parse("nevervisuals:pipeline/pulse_energy_quads"))
      .withVertexShader("core/position_color")
      .withFragmentShader("core/position_color")
      .withBlend(BlendFunction.LIGHTNING)
      .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
      .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
      .withDepthWrite(false)
      .withCull(false)
      .build();

   private static final RenderType PULSE_SOLID_QUADS = RenderTypeAccessor.of(
      "pulse_solid_quads",
      RenderSetup.builder(PULSE_SOLID_PIPELINE).sortOnUpload().createRenderSetup()
   );

   private static final RenderType PULSE_TRANSLUCENT_QUADS = RenderTypeAccessor.of(
      "pulse_translucent_quads",
      RenderSetup.builder(PULSE_TRANSLUCENT_PIPELINE).sortOnUpload().createRenderSetup()
   );

   private static final RenderType PULSE_ENERGY_QUADS = RenderTypeAccessor.of(
      "pulse_energy_quads",
      RenderSetup.builder(PULSE_ENERGY_PIPELINE).sortOnUpload().createRenderSetup()
   );

   private KillEffectBridge() {
   }

   public static void spawn(LivingEntity target, Vec3 feet, Vec3 attackerPos, EffectConfig cfg) {
      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level;
      if (level == null || feet == null || cfg == null) {
         return;
      }
      setLevel(level);
      if (EFFECTS.size() >= MAX_ACTIVE_EFFECTS) {
         EFFECTS.removeFirst().clear(level);
      }

      boolean isShahed = cfg.mode() == KillEffectMode.SHAHED;
      Vec3 cameraPos = mc.gameRenderer.getMainCamera().position();
      Vec3 viewerPos = isShahed ? cameraPos : (attackerPos != null ? attackerPos : feet);
      Entity clipEntity = target != null ? target : mc.player;
      boolean onGround = target == null || target.onGround();
      ShahedSurface surface = clipEntity != null ? ShahedSurface.find(level, clipEntity, feet, onGround) : null;
      double seedAngle = isShahed ? ThreadLocalRandom.current().nextFloat() * 10.0F : 0.0;
      ShahedGround ground = isShahed ? ShahedGround.capture(level, surface, seedAngle / (2.0 * Math.PI)) : ShahedGround.EMPTY;
      double skyFactor = 0.65 + 0.35 * Math.max(0, level.getBrightness(LightLayer.SKY, BlockPos.containing(feet)) - level.getSkyDarken()) / 15.0;

      EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
      EntitySnapshot snapshot = isShahed && target != null ? EntityVisual.captureModel(dispatcher, target) : null;
      long startNanos = System.nanoTime();
      Vec3 modelOrigin = surface != null && (cfg.mode() == KillEffectMode.BUS || cfg.mode() == KillEffectMode.SPIRIT)
         ? surface.origin() : feet;
      EntityVisual entityVisual = !isShahed && cfg.mode() != KillEffectMode.SPIRIT && target != null
         ? EntityVisual.capture(dispatcher, target, modelOrigin, viewerPos, cfg.mode(), startNanos) : null;
      GhostPlayerSprite ghostSprite = cfg.mode() == KillEffectMode.SPIRIT
         ? GhostPlayerSprite.capture(target, modelOrigin, cfg.primaryColor(), startNanos) : null;

      EFFECTS.addLast(new ParticleEffect(
         level,
         target,
         feet,
         viewerPos,
         cfg,
         surface,
         ground,
         seedAngle,
         skyFactor,
         entityVisual,
         ghostSprite,
         snapshot,
         startNanos
      ));
      refreshRenderList();
   }

   public static void tick() {
      Minecraft mc = Minecraft.getInstance();
      setLevel(mc.level);
      if (trackedLevel == null || mc.isPaused() || EFFECTS.isEmpty()) {
         return;
      }
      EFFECTS.removeIf(effect -> effect.tick(trackedLevel));
      refreshRenderList();
   }

   public static void clear() {
      for (ParticleEffect effect : EFFECTS) {
         effect.clear(trackedLevel);
      }
      EFFECTS.clear();
      renderEffects = List.of();
   }

   public static boolean hidesVanillaEntity(Entity entity) {
      if (!(entity instanceof LivingEntity)) {
         return false;
      }
      List<ParticleEffect> active = renderEffects;
      if (active.isEmpty()) {
         return false;
      }
      long now = System.nanoTime();
      for (ParticleEffect effect : active) {
         if (effect.hides(entity, now)) {
            return true;
         }
      }
      return false;
   }

   public static void submitEntities(PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState) {
      List<ParticleEffect> active = renderEffects;
      if (active.isEmpty() || cameraState == null) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      Vec3 camPos = cameraState.pos;
      long now = System.nanoTime();
      EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
      EffectRenderContext ctx = context(poseStack,collector,camPos,
         snapshot -> dispatcher.submit(snapshot.state(), cameraState, 0.0, 0.0, 0.0, poseStack, collector));
      for (ParticleEffect effect : active) {
         if (effect.shahedVisual() != null) {
            effect.shahedVisual().submit(ctx, camPos, now);
         }
         if (effect.entityVisual() != null) {
            effect.entityVisual().submit(ctx, camPos, now);
         }
         if (effect.ghostSprite() != null) {
            effect.ghostSprite().submit(ctx, camPos, now);
         }
         if (effect.energyVisual() != null) {
            effect.energyVisual().submit(ctx, camPos, now);
         }
         if (effect.customKillVisual() != null) {
            effect.customKillVisual().submit(ctx, camPos, now);
         }
      }
   }

   public static void renderHud(GuiGraphics context) {
      List<ParticleEffect> active = renderEffects;
      if (active.isEmpty() || context == null) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.getWindow() == null) {
         return;
      }
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      long now = System.nanoTime();
      FontRenderer font = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
      var matrix = context.pose();

      for (ParticleEffect effect : active) {
         if (effect.mode() != KillEffectMode.GRAVE || effect.victimName() == null || effect.victimName().isEmpty()) {
            continue;
         }
         long elapsed = now - effect.startedAtNanos();
         if (elapsed < 0L || elapsed >= KillEffectMode.GRAVE.durationNanos) {
            continue;
         }
         double t = (double)elapsed / KillEffectMode.GRAVE.durationNanos;
         if (t < 0.22 || t > 0.92) {
            continue;
         }
         float alpha = (float)(KillMeshHelper.smooth(0.22, 0.30, t) * (1.0 - KillMeshHelper.smooth(0.80, 0.92, t)));
         if (alpha <= 0.03F) {
            continue;
         }
         Vec3 worldPt = effect.origin().add(0.0, 2.05, 0.0);
         Vec3 screen = ProjectionUtil.worldSpaceToScreenSpace(worldPt);
         if (screen.z <= 0.0 || screen.z >= 1.0) {
            continue;
         }
         if (screen.x < -40.0 || screen.x > sw + 40.0 || screen.y < -20.0 || screen.y > sh + 20.0) {
            continue;
         }
         String label = "⚔ " + effect.victimName();
         float textW = font.getStringWidth(label);
         float pillW = textW + 12.0F;
         float pillH = 15.0F;
         float px = (float)screen.x - pillW * 0.5F;
         float py = (float)screen.y - pillH;
         int accent = ColorUtil.multAlpha(0xFF000000 | (effect.primaryRgb() & 0xFFFFFF), alpha * 0.85F);
         int bg = ColorUtil.multAlpha(0xDD0B0C14, alpha);
         int fg = ColorUtil.multAlpha(0xFFF3F4F6, alpha);
         dev.nevervisuals.base.QuickImports.rectangle.render(
            ShapeProperties.create(matrix, px, py, pillW, pillH)
               .round(4.0F)
               .thickness(0.8F)
               .outlineColor(accent)
               .color(bg)
               .build()
         );
         font.drawCenteredInRow(matrix, label, px, py, pillW, pillH, fg);
      }
   }

   private static EffectRenderContext context(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos,
                                              java.util.function.Consumer<EntitySnapshot> entities) {
      return new EffectRenderContext(
         poseStack,
         camPos,
         consumer -> collector.submitCustomGeometry(poseStack, PULSE_SOLID_QUADS, consumer::accept),
         consumer -> collector.submitCustomGeometry(poseStack, PULSE_TRANSLUCENT_QUADS, consumer::accept),
         consumer -> collector.submitCustomGeometry(poseStack, PULSE_ENERGY_QUADS, consumer::accept),
         entities,
         (tex, consumer) -> collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(tex), consumer::accept),
         (tex, consumer) -> collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(tex), consumer::accept),
         (tex, consumer) -> collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(tex), consumer::accept)
      );
   }

   public static void soulLight(PoseStack pose, SubmitNodeCollector collector, Vec3 camera, Vec3 point,
                                double t, double height, int rgb, boolean particles) {
      Vec3 p = point.subtract(camera);
      Ritual.ascend(context(pose, collector, camera, ignored -> {}),p.x,p.y,p.z,t,height,rgb & 0xffffff,particles);
   }

   public static void renderGpu(CameraRenderState cameraState, Matrix4f view, Matrix4f proj) {
      if (!gpuEnabled || cameraState == null) {
         gpuActive = false;
         return;
      }
      List<ShahedVisual> visuals = renderEffects.stream()
         .map(ParticleEffect::shahedVisual)
         .filter(Objects::nonNull)
         .toList();
      if (visuals.isEmpty()) {
         gpuActive = false;
         return;
      }
      try {
         RenderTarget rt = Minecraft.getInstance().getMainRenderTarget();
         int colorId = RawFramebuffer.textureId(rt.getColorTexture());
         int depthId = RawFramebuffer.textureId(rt.getDepthTexture());
         gpuActive = ShahedLegacyGpuRenderer.render(
            colorId,
            depthId,
            rt.width,
            rt.height,
            new Matrix4f(proj).mul(view),
            cameraState.pos,
            visuals,
            System.nanoTime()
         );
      } catch (Throwable ignored) {
         gpuActive = false;
         gpuEnabled = false;
         ShahedLegacyGpuRenderer.close();
      }
   }

   public static boolean shahedGpuBlast() {
      return gpuEnabled && gpuActive;
   }

   public static void closeGpu() {
      ShahedLegacyGpuRenderer.close();
   }

   private static void setLevel(ClientLevel level) {
      if (trackedLevel != level) {
         clear();
         trackedLevel = level;
      }
   }

   private static void refreshRenderList() {
      if (EFFECTS.isEmpty()) {
         renderEffects = List.of();
      } else {
         renderEffects = EFFECTS.stream().filter(ParticleEffect::hasVisual).toList();
      }
   }
}
