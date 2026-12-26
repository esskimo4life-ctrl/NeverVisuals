package dev.nevervisuals.implement.features.draggables;
import dev.nevervisuals.base.util.render.CompactHud;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.awt.Color;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import lombok.Generated;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix4f;
import org.joml.Vector4d;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.animation.Animation;
import dev.nevervisuals.api.system.animation.Direction;
import dev.nevervisuals.api.system.animation.implement.DecelerateAnimation;
import dev.nevervisuals.api.system.animation.implement.EaseInOutAnimation;
import dev.nevervisuals.api.system.animation.implement.LinearAnimation;
import dev.nevervisuals.api.system.pipeline.HudRenderPipeline;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.entity.VisibleUtils;
import dev.nevervisuals.base.util.item.ItemUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.math.ProjectionUtil;
import dev.nevervisuals.base.util.other.StopWatch;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.base.util.render.ScissorManager;
import dev.nevervisuals.base.util.render.TargetHudRenderer;
import dev.nevervisuals.base.util.render.compat.GLCompat;
import dev.nevervisuals.base.util.render.compat.GuiMatrixCompat;
import dev.nevervisuals.base.util.spatial.SpatialGrid2D;
import dev.nevervisuals.core.Main;
import dev.nevervisuals.core.perftest.HudProfiler;
import dev.nevervisuals.implement.features.draggables.particles.TargetHudParticle;
import dev.nevervisuals.implement.features.modules.effects.render.ParticleBatchRenderer;

public class TargetHud extends AbstractDraggable {
   private final Animation animation = new DecelerateAnimation().setMs(200).setValue(1.0);
   private final Animation healthAnimation = new DecelerateAnimation().setMs(150).setValue(1.0);
   private final StopWatch stopWatch = new StopWatch();
   private LivingEntity targetEntity;
   private LivingEntity lastTarget;
   private long lastTargetTime;
   private WeakReference<LivingEntity> attackedEntity = new WeakReference<>(null);
   private long attackedAt = 0L;
   private Item lastItem = Items.AIR;
   private float health;
   private float targetHealth;
   private float animatedHealth;
   private String lastAnimationType = "Decelerate";
   private final List<TargetHudParticle> particles = new ArrayList<>();
   private final List<TargetHudParticle> networkParticles = new ArrayList<>();
   private SpatialGrid2D<TargetHudParticle> spatialGrid;
   private boolean sentParticles = false;
   private int lastHurtTime = 0;
   private final Set<Long> reusableProcessedPairs = new HashSet<>();
   private final Map<TargetHudParticle, Integer> reusableLinkCounts = new HashMap<>();
   private final Map<Identifier, List<TargetHud.ParticleRenderData>> reusableTexturedBatches = new HashMap<>();
   private final List<TargetHud.ParticleRenderData> reusableBloomParticles = new ArrayList<>();
   private String cachedDisplayName = "";
   private String cachedHpString = "??";
   private boolean cachedShouldShowSkin = false;
   private boolean cachedIsPartiallyVisible = false;
   private boolean cachedShowHp = false;
   private boolean cachedShowItems = false;
   private boolean cachedShowItemsOverlay = false;
   private boolean cachedShowItemUsingProgress = false;
   private boolean cachedShowStatusLine = true;
   private boolean cachedShowPing = true;
   private static final EquipmentSlot[] GEAR_ORDER = new EquipmentSlot[]{
      EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
      EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
   };
   private final List<ItemStack> cachedEquippedItems = new ArrayList<>(6);
   private Identifier cachedFaceTexture = null;
   private String cachedAnchor = "BODY";
   private String cachedDisplayMode = "Static";
   private String cachedAnimationMode = "Both";
   private float cachedScale = 1.0F;
   private float cachedXOffset = 0.0F;
   private float cachedLinkDistance = 30.0F;
   private int cachedMaxLinks = 3;
   private float cachedParticleSize = 1.0F;

   public TargetHud() {
      super("TargetHud", 10, 40, 100, 36, true);
      this.health = 0.0F;
      this.targetHealth = 0.0F;
      this.animatedHealth = 0.0F;
   }

   @Override
   public boolean visible() {
      return this.scaleAnimation.isDirection(Direction.FORWARDS);
   }

   private void updateScaleAnimation() {
      dev.nevervisuals.implement.features.modules.hud.TargetHud hudModule = dev.nevervisuals.implement.features.modules.hud.TargetHud.getInstance();
      String currentType = hudModule.animationType.getSelected();
      int currentSpeed = (int)hudModule.animationSpeed.getValue();
      if (!currentType.equals(this.lastAnimationType) || this.scaleAnimation.getMs() != currentSpeed) {
         this.lastAnimationType = currentType;
         Direction currentDirection = this.scaleAnimation.isDirection(Direction.FORWARDS) ? Direction.FORWARDS : Direction.BACKWARDS;

         Animation newAnimation = switch (currentType) {
            case "Linear" -> new LinearAnimation();
            case "EaseInOut" -> new EaseInOutAnimation();
            default -> new DecelerateAnimation();
         };
         newAnimation.setMs(currentSpeed);
         newAnimation.setValue(1.0);
         newAnimation.setDirection(currentDirection);
         this.scaleAnimation = newAnimation;
      }
   }

   public void renderParticlesAlways(GuiGraphics context) {
      if (!this.particles.isEmpty() || !this.networkParticles.isEmpty()) {
         Matrix3x2fStack matrices = context.pose();
         long tp = HudProfiler.nano();
         this.renderParticlesIndependent(context);
         HudProfiler.recordComponent("TH:Particles", tp);
         long tn = HudProfiler.nano();
         this.renderNetworkLinksIndependent(matrices);
         HudProfiler.recordComponent("TH:NetworkLinks", tn);
      }
   }

   @Override
   public void drawDraggable(GuiGraphics context) {
      if (this.lastTarget != null && VisibleUtils.canBeTargeted(this.lastTarget)) {
         Matrix3x2fStack matrix = context.pose();
         this.updateDimensions();
         float scale = getInteractionScale();
         matrix.pushMatrix();
         if (this.cachedDisplayMode.equals("3D")) {
            Vector4d projection = ProjectionUtil.getVector4DForAnchor(this.lastTarget, this.cachedAnchor);
            if (projection == null || ProjectionUtil.cantSee(projection)) {
               matrix.popMatrix();
               return;
            }

            double centerX = ProjectionUtil.centerX(projection);
            double centerY = projection.y;
            switch (this.cachedAnchor) {
               case "HEAD":
                  centerY -= this.getHeight() / 2.0F + 5.0F;
               case "BODY":
               default:
                  break;
               case "FEET":
                  centerY += this.getHeight() / 2.0F + 5.0F;
            }

            double hudX = centerX + this.cachedXOffset;
            matrix.translate((float)hudX, (float)centerY);
         } else {
            matrix.translate(this.getX() + this.getWidth() / 2.0F, this.getY() + this.getHeight() / 2.0F);
         }

         float animationValue = this.scaleAnimation.getOutputFloat();
         float scaleMultiplier = 1.0F;
         if (this.cachedAnimationMode.equals("Scale") || this.cachedAnimationMode.equals("Both")) {
            scaleMultiplier = animationValue;
         }

         matrix.scale(scale * scaleMultiplier, scale * scaleMultiplier);
         matrix.translate(-this.getWidth() / 2.0F, -this.getHeight() / 2.0F);
         this.drawUsingItem(context, matrix);
         float alpha = 1.0F;
         if (this.cachedAnimationMode.equals("Fade") || this.cachedAnimationMode.equals("Both")) {
            alpha = animationValue;
         }

         float currentHealth = this.health;
         if (this.targetHealth > 0.0F) {
            float healthProgress = this.healthAnimation.getOutputFloat();
            this.animatedHealth = Mth.lerp(healthProgress, currentHealth, this.targetHealth);
            this.animatedHealth = Mth.clamp(this.animatedHealth, 2.0F, 61.0F);
            if (this.healthAnimation.isDone()) {
               this.health = this.targetHealth;
            }
         } else {
            this.animatedHealth = currentHealth;
         }

         float displayHealth = this.cachedShowHp ? this.animatedHealth : 61.0F;
         float hpRatio = Mth.clamp(displayHealth / 61.0F, 0.0F, 1.0F);
         MathUtil.setAlpha(
            alpha,
            () -> {
                  TargetHudRenderer.renderNever(
                     context,
                     this.lastTarget,
                     0.0F,
                     0.0F,
                     this.getWidth(),
                     this.getHeight(),
                     hpRatio,
                     this.cachedDisplayName,
                     this.cachedHpString,
                     this.cachedShouldShowSkin,
                     this.cachedIsPartiallyVisible,
                     this.cachedShowItems,
                     this.cachedShowItemsOverlay,
                     this.cachedShowStatusLine,
                     this.cachedShowPing,
                     this.cachedEquippedItems,
                     this.cachedFaceTexture
                  );
            }
         );
         matrix.popMatrix();
      }
   }

   private void renderNetworkLinksIndependent(Matrix3x2fStack matrices) {
      if (this.networkParticles.size() >= 2 && this.spatialGrid != null) {
         matrices.pushMatrix();
         if (this.cachedDisplayMode.equals("3D") && this.lastTarget != null) {
            Vector4d projection = ProjectionUtil.getVector4DForAnchor(this.lastTarget, this.cachedAnchor);
            if (projection != null && !ProjectionUtil.cantSee(projection)) {
               double centerX = ProjectionUtil.centerX(projection);
               double centerY = projection.y;
               switch (this.cachedAnchor) {
                  case "HEAD":
                     centerY -= this.getHeight() / 2.0F + 5.0F;
                  case "BODY":
                  default:
                     break;
                  case "FEET":
                     centerY += this.getHeight() / 2.0F + 5.0F;
               }

               double hudX = centerX + this.cachedXOffset;
               matrices.translate((float)hudX, (float)centerY);
               matrices.scale(this.cachedScale, this.cachedScale);
               matrices.translate(-this.getWidth() / 2.0F, -this.getHeight() / 2.0F);
               this.renderNetworkLinksInternal(matrices);
            }
         } else {
            matrices.translate(this.getX() + this.getWidth() / 2.0F, this.getY() + this.getHeight() / 2.0F);
            matrices.scale(this.cachedScale, this.cachedScale);
            matrices.translate(-this.getWidth() / 2.0F, -this.getHeight() / 2.0F);
            this.renderNetworkLinksInternal(matrices);
         }

         matrices.popMatrix();
      }
   }

   private void renderNetworkLinksInternal(Matrix3x2fStack matrices) {
      float maxLinkDistance = this.cachedLinkDistance;
      int maxLinksPerNode = this.cachedMaxLinks;
      GLCompat.enableBlend();
      GLCompat.defaultBlendFunc();
      GLCompat.setShader(ShaderProgramKeys.POSITION_COLOR);
      Matrix4f matrix = GuiMatrixCompat.positionMatrix(matrices);
      BufferBuilder bufferBuilder = Tesselator.getInstance().begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
      this.reusableProcessedPairs.clear();
      this.reusableLinkCounts.clear();
      Set<Long> processedPairs = this.reusableProcessedPairs;
      Map<TargetHudParticle, Integer> linkCounts = this.reusableLinkCounts;
      int lineCount = 0;

      for (TargetHudParticle p1 : this.networkParticles) {
         int p1LinkCount = linkCounts.getOrDefault(p1, 0);
         if (p1LinkCount < maxLinksPerNode) {
            float posX1 = MathUtil.interpolate(p1.getPrevX(), p1.getX());
            float posY1 = MathUtil.interpolate(p1.getPrevY(), p1.getY());
            List<SpatialGrid2D.GridEntry2D<TargetHudParticle>> nearbyEntries = this.spatialGrid.queryRadiusWithPositions(posX1, posY1, maxLinkDistance);
            float sortRefX = posX1;
            float sortRefY = posY1;
            nearbyEntries.sort((ax, bx) -> {
               float dx1 = ax.getX() - sortRefX;
               float dy1 = ax.getY() - sortRefY;
               float dist1 = dx1 * dx1 + dy1 * dy1;
               float dx2 = bx.getX() - sortRefX;
               float dy2 = bx.getY() - sortRefY;
               float dist2 = dx2 * dx2 + dy2 * dy2;
               return Float.compare(dist1, dist2);
            });

            for (SpatialGrid2D.GridEntry2D<TargetHudParticle> entry : nearbyEntries) {
               TargetHudParticle p2 = entry.getObject();
               if (p1 != p2) {
                  int p2LinkCount = linkCounts.getOrDefault(p2, 0);
                  if (p2LinkCount < maxLinksPerNode) {
                     long pair = pairKey(p1, p2);
                     if (!processedPairs.contains(pair)) {
                        if (p1LinkCount >= maxLinksPerNode) {
                           break;
                        }

                        float posX2 = entry.getX();
                        float posY2 = entry.getY();
                        float dx = posX2 - posX1;
                        float dy = posY2 - posY1;
                        float dist = (float)Math.sqrt(dx * dx + dy * dy);
                        if (dist < maxLinkDistance && dist > 0.01F) {
                           float lineAlpha = 1.0F - dist / maxLinkDistance;
                           float particleAlpha1 = p1.getAlpha();
                           float particleAlpha2 = p2.getAlpha();
                           float alpha = Math.min(lineAlpha, Math.min(particleAlpha1, particleAlpha2));
                           int baseColor = ColorUtil.getClientColor();
                           int color = ColorUtil.multAlpha(baseColor, alpha);
                           int r = color >> 16 & 0xFF;
                           int g = color >> 8 & 0xFF;
                           int b = color & 0xFF;
                           int a = (int)(alpha * 255.0F);
                           bufferBuilder.addVertex(matrix, posX1, posY1, 0.0F).setColor(r, g, b, a);
                           bufferBuilder.addVertex(matrix, posX2, posY2, 0.0F).setColor(r, g, b, a);
                           lineCount++;
                           processedPairs.add(pair);
                           linkCounts.put(p1, p1LinkCount + 1);
                           linkCounts.put(p2, p2LinkCount + 1);
                           p1LinkCount++;
                        }
                     }
                  }
               }
            }
         }
      }

      if (lineCount > 0) {
         BufferRenderer.drawWithGlobalProgram(bufferBuilder.buildOrThrow());
      }

      GLCompat.disableBlend();
   }

   private static long pairKey(TargetHudParticle a, TargetHudParticle b) {
      int h1 = System.identityHashCode(a);
      int h2 = System.identityHashCode(b);
      if (h1 > h2) {
         int tmp = h1;
         h1 = h2;
         h2 = tmp;
      }

      return (long)h1 << 32 | h2 & 4294967295L;
   }

   private void renderParticlesIndependent(GuiGraphics context) {
      if (!this.particles.isEmpty()) {
         Matrix3x2fStack matrices = context.pose();
         matrices.pushMatrix();
         if (this.cachedDisplayMode.equals("3D") && this.lastTarget != null) {
            Vector4d projection = ProjectionUtil.getVector4DForAnchor(this.lastTarget, this.cachedAnchor);
            if (projection != null && !ProjectionUtil.cantSee(projection)) {
               double centerX = ProjectionUtil.centerX(projection);
               double centerY = projection.y;
               switch (this.cachedAnchor) {
                  case "HEAD":
                     centerY -= this.getHeight() / 2.0F + 5.0F;
                  case "BODY":
                  default:
                     break;
                  case "FEET":
                     centerY += this.getHeight() / 2.0F + 5.0F;
               }

               double hudX = centerX + this.cachedXOffset;
               matrices.translate((float)hudX, (float)centerY);
               matrices.scale(this.cachedScale, this.cachedScale);
               matrices.translate(-this.getWidth() / 2.0F, -this.getHeight() / 2.0F);
               this.renderParticlesInternal(matrices);
            }
         } else {
            matrices.translate(this.getX() + this.getWidth() / 2.0F, this.getY() + this.getHeight() / 2.0F);
            matrices.scale(this.cachedScale, this.cachedScale);
            matrices.translate(-this.getWidth() / 2.0F, -this.getHeight() / 2.0F);
            this.renderParticlesInternal(matrices);
         }

         matrices.popMatrix();
      }
   }

   private void renderParticlesInternal(Matrix3x2fStack matrices) {
      float depthFactor = 1.0F;
      if (this.cachedDisplayMode.equals("3D") && this.lastTarget != null) {
         Vector4d projection = ProjectionUtil.getVector4DForAnchor(this.lastTarget, this.cachedAnchor);
         if (projection != null) {
            depthFactor = Mth.clamp(1.0F - (float)projection.z / 10.0F, 0.1F, 1.0F);
         }
      }

      for (List<TargetHud.ParticleRenderData> list : this.reusableTexturedBatches.values()) {
         list.clear();
      }

      this.reusableBloomParticles.clear();
      Map<Identifier, List<TargetHud.ParticleRenderData>> texturedBatches = this.reusableTexturedBatches;
      List<TargetHud.ParticleRenderData> bloomParticles = this.reusableBloomParticles;

      for (TargetHudParticle particle : this.particles) {
         if (!(particle.getAlpha() <= 0.01F) && !particle.isNetworkParticle()) {
            float interpolatedX = MathUtil.interpolate(particle.getPrevX(), particle.getX());
            float interpolatedY = MathUtil.interpolate(particle.getPrevY(), particle.getY());
            float finalScale = this.cachedParticleSize * depthFactor;
            TargetHud.ParticleRenderData data = new TargetHud.ParticleRenderData(particle, interpolatedX, interpolatedY, finalScale);
            if (particle.getType() != TargetHudParticle.ParticleType.CUBE && particle.getType() != TargetHudParticle.ParticleType.PYRAMID) {
               Identifier texture = particle.getTextureForType();
               if (texture != null) {
                  texturedBatches.computeIfAbsent(texture, k -> new ArrayList<>()).add(data);
               }
            } else {
               bloomParticles.add(data);
               particle.render(GuiMatrixCompat.matrixStack(matrices), 0.0F, 0.0F, depthFactor);
            }
         }
      }

      this.renderTexturedBatches(matrices, texturedBatches);
      ParticleBatchRenderer.renderBatches();
   }

   private void renderTexturedBatches(Matrix3x2fStack matrices, Map<Identifier, List<TargetHud.ParticleRenderData>> batches) {
      if (!batches.isEmpty()) {
         GLCompat.enableBlend();
         GLCompat.blendFunc(770, 1);
         GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
         Matrix4f parentMatrix = GuiMatrixCompat.positionMatrix(matrices);

         for (Entry<Identifier, List<TargetHud.ParticleRenderData>> entry : batches.entrySet()) {
            List<TargetHud.ParticleRenderData> batchData = entry.getValue();
            if (!batchData.isEmpty()) {
               Identifier texture = entry.getKey();
               GLCompat.setShaderTexture(0, texture);
               BufferBuilder bufferBuilder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

               for (TargetHud.ParticleRenderData data : batchData) {
                  float rotDeg = MathUtil.interpolate(data.particle.getPrevRotation(), data.particle.getRotation());
                  float rotRad = (float)Math.toRadians(rotDeg);
                  float cos = Mth.cos(rotRad);
                  float sin = Mth.sin(rotRad);
                  float s = data.scale;
                  float halfSize = 0.5F;
                  float sc = s * halfSize * cos;
                  float ss = s * halfSize * sin;
                  float tx = data.x;
                  float ty = data.y;
                  float x0 = tx + (-sc - ss);
                  float y0 = ty + (-ss + sc);
                  float x1 = tx + (sc - ss);
                  float y1 = ty + (ss + sc);
                  float x2 = tx + (sc + ss);
                  float y2 = ty + (ss - sc);
                  float x3 = tx + (-sc + ss);
                  float y3 = ty + (-ss - sc);
                  int color = data.particle.getColor().getRGB();
                  int r = color >> 16 & 0xFF;
                  int g = color >> 8 & 0xFF;
                  int b = color & 0xFF;
                  int a = (int)(data.particle.getAlpha() * 255.0F);
                  bufferBuilder.addVertex(parentMatrix, x0, y0, 0.0F).setUv(0.0F, 1.0F).setColor(r, g, b, a);
                  bufferBuilder.addVertex(parentMatrix, x1, y1, 0.0F).setUv(1.0F, 1.0F).setColor(r, g, b, a);
                  bufferBuilder.addVertex(parentMatrix, x2, y2, 0.0F).setUv(1.0F, 0.0F).setColor(r, g, b, a);
                  bufferBuilder.addVertex(parentMatrix, x3, y3, 0.0F).setUv(0.0F, 0.0F).setColor(r, g, b, a);
               }

               BufferRenderer.drawWithGlobalProgram(bufferBuilder.buildOrThrow());
            }
         }

         GLCompat.defaultBlendFunc();
         GLCompat.disableBlend();
      }
   }

   private void updateParticles() {
      this.particles.removeIf(particlex -> {
         boolean isDead = particlex.update();
         if (isDead && particlex.isNetworkParticle()) {
            this.networkParticles.remove(particlex);
            if (this.spatialGrid != null) {
               this.spatialGrid.remove(particlex, particlex.getX(), particlex.getY());
            }
         }

         return isDead;
      });
      if (this.spatialGrid != null && !this.networkParticles.isEmpty()) {
         for (TargetHudParticle particle : this.networkParticles) {
            this.spatialGrid.update(particle, particle.getX(), particle.getY(), particle.getX(), particle.getY());
         }
      }
   }

   private String getRandomMode() {
      dev.nevervisuals.implement.features.modules.hud.TargetHud hudModule = dev.nevervisuals.implement.features.modules.hud.TargetHud.getInstance();
      List<String> selected = hudModule.particleMode.getSelected();
      return selected.isEmpty() ? "Stars" : selected.get(QuickImports.random().nextInt(selected.size()));
   }

   private void spawnParticlesOnHurt() {
      dev.nevervisuals.implement.features.modules.hud.TargetHud hudModule = dev.nevervisuals.implement.features.modules.hud.TargetHud.getInstance();
      if (hudModule.particles.isValue() && this.lastTarget != null) {
         int count = (int)hudModule.particleCount.getValue();
         float size = hudModule.particleSize.getValue();
         float speed = hudModule.particleSpeed.getValue();
         float lifetime = hudModule.particleLifetime.getValue();
         int[] customColors = hudModule.getCustomColors();
         double spawnX;
         double spawnY;
         if (hudModule.particleSpawnLoc.isSelected("HP Bar")) {
            float currentHealth = this.animatedHealth;

            spawnX = 34 + currentHealth;
            spawnY = 28;
         } else {
            spawnX = 15;
            spawnY = 18;
         }

         boolean isCustomColor = hudModule.particleColorMode.isSelected("Custom") && customColors != null && customColors.length > 0;
         boolean isVertexAnim = isCustomColor && hudModule.particleColorAnimation.isSelected("Vertex");
         int syncColor1 = 0;
         int syncColor2 = 0;
         if (!isCustomColor) {
            syncColor1 = ColorUtil.getClientColor();
            syncColor2 = ColorUtil.getClientColor(200.0F);
         }

         for (int i = 0; i < count; i++) {
            String randomMode = this.getRandomMode();
            TargetHudParticle.ParticleType type = TargetHudParticle.parseType(randomMode);
            double motionX = (QuickImports.random().nextDouble() * 2.0 - 1.0) * speed;
            double motionY = (QuickImports.random().nextDouble() * 2.0 - 1.0) * speed;
            Color particleColor;
            if (isCustomColor) {
               int colorIndex;
               if (isVertexAnim) {
                  colorIndex = i % customColors.length;
               } else {
                  long time = System.currentTimeMillis();
                  float phase = ((float)time / 1000.0F + i * 0.1F) % 1.0F;
                  colorIndex = (int)(phase * customColors.length);
               }

               particleColor = new Color(customColors[colorIndex], true);
            } else {
               double colorMix = (Math.sin(System.currentTimeMillis() * 0.001 + i) + 1.0) * 0.5;
               particleColor = new Color(mixColorsRgb(syncColor1, syncColor2, colorMix));
            }

            TargetHudParticle particle = new TargetHudParticle(
               (float)spawnX,
               (float)spawnY,
               (float)motionX,
               (float)motionY,
               size,
               particleColor,
               type,
               lifetime,
               hudModule.particleSpeed.getValue(),
               hudModule.particleMaxRadius.getValue(),
               "Fly"
            );
            this.particles.add(particle);
            if (type == TargetHudParticle.ParticleType.NETWORK2D) {
               if (this.spatialGrid == null) {
                  this.spatialGrid = new SpatialGrid2D<>(hudModule.linkDistance.getValue());
               }

               this.networkParticles.add(particle);
               this.spatialGrid.insert(particle, particle.getX(), particle.getY());
            }
         }
      }
   }

   private static int mixColorsRgb(int argb1, int argb2, double percent) {
      double inverse = 1.0 - percent;
      int r = (int)((argb1 >> 16 & 0xFF) * percent + (argb2 >> 16 & 0xFF) * inverse);
      int g = (int)((argb1 >> 8 & 0xFF) * percent + (argb2 >> 8 & 0xFF) * inverse);
      int b = (int)((argb1 & 0xFF) * percent + (argb2 & 0xFF) * inverse);
      return r << 16 | g << 8 | b;
   }

   @Override
   public void tick() {
      super.tick();
      dev.nevervisuals.implement.features.modules.hud.TargetHud hudModule = dev.nevervisuals.implement.features.modules.hud.TargetHud.getInstance();
      this.updateScaleAnimation();
      this.updateParticles();
      LivingEntity previousTarget = this.targetEntity;
      LivingEntity hovered = null;
      if (mc.hitResult instanceof EntityHitResult entityHit) {
         if (entityHit.getEntity() instanceof Player player && !player.isDeadOrDying() && player.isAlive() && VisibleUtils.canBeTargeted(player)) {
            hovered = player;
         }
      }

      long now = System.currentTimeMillis();
      long attackHoldMs = Math.max(1500L, (long)(hudModule.liveTime.getValue() * 1000.0F));
      LivingEntity attacked = this.attackedEntity.get();
      if (hovered != null) {
         this.targetEntity = hovered;
         this.lastTargetTime = now;
      } else if (attacked != null && !attacked.isDeadOrDying() && attacked.isAlive() && VisibleUtils.canBeTargeted(attacked) && now - this.attackedAt <= attackHoldMs) {
         this.targetEntity = attacked;
         this.lastTargetTime = now;
      } else {
         this.targetEntity = null;
      }

      if (this.targetEntity != null && (this.targetEntity.isDeadOrDying() || !this.targetEntity.isAlive())) {
         this.targetEntity = null;
         if (previousTarget != null) {
            this.lastTargetTime = System.currentTimeMillis();
         }
      }

      if (previousTarget != null && this.targetEntity == null) {
         this.lastTargetTime = System.currentTimeMillis();
      }

      LivingEntity displayTarget = this.getDisplayTarget();
      if (displayTarget != null) {
         this.lastTarget = displayTarget;
         if (hudModule.isEnabled()) {
            int currentHurtTime = displayTarget.hurtTime;
            if (currentHurtTime == 9 && !this.sentParticles && currentHurtTime != this.lastHurtTime) {
               this.spawnParticlesOnHurt();
               this.sentParticles = true;
            }

            if (currentHurtTime == 8) {
               this.sentParticles = false;
            }

            this.lastHurtTime = currentHurtTime;
         }

         float hp = Math.max(0.0F, displayTarget.getHealth());
         float widthHp = 61.0F;
         float newTargetHealth = Mth.clamp(hp / Math.max(1.0F, displayTarget.getMaxHealth()), 0.0F, 1.0F) * widthHp;
         if (this.health == 0.0F || Math.abs(this.targetHealth - newTargetHealth) > 0.1F) {
            if (this.health == 0.0F) {
               this.health = newTargetHealth;
               this.targetHealth = newTargetHealth;
               this.animatedHealth = newTargetHealth;
            } else {
               this.targetHealth = newTargetHealth;
               this.healthAnimation.reset();
               this.healthAnimation.setDirection(Direction.FORWARDS);
            }
         }
      }

      if (mc.screen != null && mc.player != null && mc.player.isAlive() && PlayerIntersectionUtil.isChat(mc.screen)) {
         this.lastTarget = mc.player;
         this.startAnimation();
      } else {
         boolean shouldShow = displayTarget != null;
         if (shouldShow && !VisibleUtils.canBeTargeted(displayTarget)) {
            shouldShow = false;
         }

         if (shouldShow && hudModule.displayMode.getSelected().equals("3D")) {
            shouldShow = ProjectionUtil.canSeeEntity(displayTarget);
         }

         if (shouldShow) {
            this.startAnimation();
         } else {
            this.stopAnimation();
         }
      }

      this.updateRenderCache(hudModule);
   }

   private void updateRenderCache(dev.nevervisuals.implement.features.modules.hud.TargetHud hudModule) {
      this.cachedAnchor = hudModule.anchor.getSelected();
      this.cachedDisplayMode = hudModule.displayMode.getSelected();
      this.cachedAnimationMode = hudModule.animationMode.getSelected();
      this.cachedScale = CompactHud.active()?compactScale():hudModule.scale.getValue();
      this.cachedXOffset = hudModule.xOffset.getValue();
      this.cachedLinkDistance = hudModule.linkDistance.getValue();
      this.cachedMaxLinks = (int)hudModule.maxLinks.getValue();
      this.cachedParticleSize = hudModule.particleSize.getValue();
      this.cachedShowItems = hudModule.showGear.isValue();
      this.cachedShowItemsOverlay = true;
      this.cachedShowItemUsingProgress = true;
      this.cachedShowStatusLine = hudModule.showStatusLine.isValue();
      this.cachedShowPing = hudModule.showPing.isValue();
      if (this.lastTarget == null) {
         this.cachedDisplayName = "";
         this.cachedHpString = "??";
         this.cachedShouldShowSkin = false;
         this.cachedIsPartiallyVisible = false;
         this.cachedShowHp = false;
         this.cachedFaceTexture = null;
         this.cachedEquippedItems.clear();
      } else {
         this.cachedDisplayName = VisibleUtils.getDisplayName(this.lastTarget);
         this.cachedShouldShowSkin = VisibleUtils.shouldShowSkin(this.lastTarget);
         this.cachedIsPartiallyVisible = VisibleUtils.isPartiallyVisible(this.lastTarget);
         this.cachedShowHp = true;
         if (!this.cachedShouldShowSkin && !this.cachedIsPartiallyVisible) {
            this.cachedFaceTexture = null;
         } else {
            this.cachedFaceTexture = TargetHudRenderer.resolveFaceTexture(this.lastTarget);
         }

         if (this.cachedShowHp) {
            float hp = Math.max(0.0F, this.lastTarget.getHealth());
            this.cachedHpString = PlayerIntersectionUtil.getHealthString(hp);
         } else {
            this.cachedHpString = "??";
         }

         this.cachedEquippedItems.clear();
         if (this.cachedShowItems) {
            for (EquipmentSlot slot : GEAR_ORDER) {
               ItemStack stack = this.lastTarget.getItemBySlot(slot);
               if (!stack.isEmpty()) {
                  this.cachedEquippedItems.add(stack);
               }
            }
         }
      }
   }

   private void drawUsingItem(GuiGraphics context, Matrix3x2fStack matrix) {
      if (this.lastTarget != null && this.cachedShowItemUsingProgress) {
         this.animation.setDirection(this.lastTarget.isUsingItem() ? Direction.FORWARDS : Direction.BACKWARDS);
         if (!this.lastTarget.getUseItem().isEmpty() && this.lastTarget.getUseItem().getCount() != 0) {
            this.lastItem = this.lastTarget.getUseItem().getItem();
         }

         if (!this.animation.isFinished(Direction.BACKWARDS) && !this.lastItem.equals(Items.AIR)) {
            int size = 24;
            float anim = this.animation.getOutputFloat();
            float progress = (this.lastTarget.getTicksUsingItem() + tickCounter.getGameTimeDeltaPartialTick(false))
               / ItemUtil.maxUseTick(this.lastItem)
               * 360.0F;
            float x = -(size + 5) * anim;
            float y = 6.0F;
            ScissorManager scissorManager = Main.getInstance().getScissorManager();
            scissorManager.push(GuiMatrixCompat.positionMatrix(matrix), -50.0F, 0.0F, 50.0F, this.getHeight());
            MathUtil.setAlpha(
               anim,
               () -> {
                  HudStyleRenderer.drawPill(matrix, x, y, size, size);
                  arc.render(
                     ShapeProperties.create(matrix, x, y, size, size)
                        .round(0.4F)
                        .thickness(0.2F)
                        .end(progress)
                        .color(ColorUtil.fade(0), ColorUtil.fade(200), ColorUtil.fade(0), ColorUtil.fade(200))
                        .build()
                  );
               }
            );
            float fx = x;
            float fy = y;
            Matrix3x2f itemMatrix = new Matrix3x2f(matrix);
            HudRenderPipeline.getInstance().recordVanilla(() -> {
               matrix.pushMatrix();
               matrix.set(itemMatrix);
               matrix.pushMatrix();
               matrix.translate(fx + 4.0F, fy + 4.0F);
               context.renderItem(this.lastItem.getDefaultInstance(), 0, 0);
               matrix.popMatrix();
               matrix.popMatrix();
            }, HudRenderPipeline.VanillaLayer.AFTER_ARC);
            scissorManager.pop();
         }
      }
   }

   private void updateDimensions() {
      boolean hasGear = this.cachedShowItems && !this.cachedEquippedItems.isEmpty();
      boolean hasStatus = this.cachedShowStatusLine;
      if (CompactHud.active()) {
         this.setWidth(164);
      } else {
         this.setWidth(168);
      }
      this.setHeight(hasGear ? (hasStatus ? 58 : 48) : (hasStatus ? 44 : 38));
   }

   public void setAttackedTarget(LivingEntity entity) {
      if (entity == null) {
         return;
      }
      long now = System.currentTimeMillis();
      this.attackedEntity = new WeakReference<>(entity);
      this.attackedAt = now;
      this.lastTarget = entity;
      this.lastTargetTime = now;
   }

   private LivingEntity getDisplayTarget() {
      if (this.targetEntity != null) {
         return this.targetEntity;
      }

      if (this.lastTarget != null) {
         dev.nevervisuals.implement.features.modules.hud.TargetHud hudModule = dev.nevervisuals.implement.features.modules.hud.TargetHud.getInstance();
         long currentTime = System.currentTimeMillis();
         long liveTimeMs = (long)(hudModule.liveTime.getValue() * 1000.0F);
         if (hudModule.liveTime.getValue() == 0.0F) {
            return null;
         }

         if (currentTime - this.lastTargetTime < liveTimeMs) {
            if (!this.lastTarget.isDeadOrDying() && this.lastTarget.isAlive()) {
               return this.lastTarget;
            }

            return null;
         }
      }

      return null;
   }

   @Override
   public float getCustomScale() {
      dev.nevervisuals.implement.features.modules.hud.TargetHud mod = dev.nevervisuals.implement.features.modules.hud.TargetHud.getInstance();
      return mod != null ? Mth.clamp(mod.scale.getValue(), MIN_HUD_SCALE, MAX_HUD_SCALE) : DEFAULT_HUD_SCALE;
   }

   @Override
   public void setCustomScale(float scale) {
      float clamped = Mth.clamp(scale, MIN_HUD_SCALE, MAX_HUD_SCALE);
      this.cachedScale = clamped;
      dev.nevervisuals.implement.features.modules.hud.TargetHud mod = dev.nevervisuals.implement.features.modules.hud.TargetHud.getInstance();
      if (mod != null) {
         mod.scale.setValue(clamped);
      }
   }

   @Override
   protected float getInteractionScale() {
      return CompactHud.active()?compactScale():this.cachedScale;
   }

   @Override
   public float getDraggableScale() {
      return 1.0F;
   }

   @Generated
   public StopWatch getStopWatch() {
      return this.stopWatch;
   }

   private record ParticleRenderData(TargetHudParticle particle, float x, float y, float scale) {
   }
}
