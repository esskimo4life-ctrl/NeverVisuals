package dev.nevervisuals.mixins;
import dev.nevervisuals.base.util.render.ModernHudStyle;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.ConcurrentModificationException;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.pipeline.HudRenderPipeline;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.render.HotBarStatusRenderer;
import dev.nevervisuals.base.util.render.Render2DUtil;
import dev.nevervisuals.base.util.render.compat.GuiRenderFlusher;
import dev.nevervisuals.core.Main;
import dev.nevervisuals.core.perftest.HudProfiler;
import dev.nevervisuals.implement.features.draggables.HotBar;
import dev.nevervisuals.implement.features.draggables.TargetHud;
import dev.nevervisuals.implement.features.modules.visuals.CrossHair;
import dev.nevervisuals.implement.features.modules.visuals.NoRender;
import dev.nevervisuals.implement.features.modules.hud.Potions;
import dev.nevervisuals.implement.features.modules.hud.ScoreBoard;

@Mixin(Gui.class)
public abstract class InGameHudMixin implements QuickImports {
   @Final
   @Shadow
   private Minecraft minecraft;
   @Unique
   private float displayedHealth = 20.0F;
   @Unique
   private float displayedArmor = 0.0F;
   @Unique
   private float displayedFood = 20.0F;
   @Unique
   private float displayedAir = 300.0F;
   @Unique
   private float displayedAbsorption = 0.0F;
   @Unique
   private long lastStatusNs = 0L;
   @Unique
   private TargetHud cachedTargetHudDraggable;
   @Unique
   private HotBar cachedHotBarDraggable;

   @Shadow
   protected abstract void renderPlayerHealth(GuiGraphics var1);

   @Shadow
   protected abstract void renderVehicleHealth(GuiGraphics var1);



   @Inject(method = "render", at = @At("RETURN"))
   public void onRender(GuiGraphics context, DeltaTracker tickCounter, CallbackInfo ci) {
      ((GuiRenderFlusher)this.minecraft.gameRenderer).never$flushExtractedGui();
      EventManager.callEvent(DrawEvent.INSTANCE.set(context, drawEngine, tickCounter.getGameTimeDeltaPartialTick(false)));
      Render2DUtil.onRender(context);
      if (this.minecraft.options.hideGui) {
         return;
      } else {
         HudProfiler.frameStart();
         HudProfiler.begin(HudProfiler.Section.FRAME_TOTAL);
         List<AbstractDraggable> draggables = Main.getInstance().getDraggableRepository().draggable();
         HudProfiler.begin(HudProfiler.Section.PHASE1_COLLECT_REGIONS);

         for (AbstractDraggable draggable : draggables) {
            if (draggable.canDraw(draggable)) {
               draggable.startAnimation();
            } else {
               draggable.stopAnimation();
            }

            float scale = draggable.getScaleAnimation().getOutput().floatValue();
            if (!(scale <= 0.01F)) {
               draggable.validPosition();
            }
         }

         HudProfiler.end(HudProfiler.Section.PHASE1_COLLECT_REGIONS);
         HudProfiler.begin(HudProfiler.Section.PHASE2_BLUR_SETUP);
         HudProfiler.end(HudProfiler.Section.PHASE2_BLUR_SETUP);
         HudProfiler.begin(HudProfiler.Section.PHASE3B_DRAGGABLES);
         HudRenderPipeline pipeline = HudRenderPipeline.getInstance();
         pipeline.beginFrame(Fonts.getSize(16), context.pose());

         for (AbstractDraggable draggable : draggables) {
            float scale = draggable.getScaleAnimation().getOutput().floatValue();
            if (!(scale <= 0.01F)) {
               long perDraggableStart = HudProfiler.nano();
               MathUtil.setAlpha(scale, () -> {
                  try {
                     float draggableScale = draggable.getDraggableScale();
                     if (Math.abs(draggableScale - 1.0F) <= 0.001F) {
                        draggable.drawDraggable(context);
                        return;
                     }

                     context.pose().pushMatrix();

                     try {
                        float centerX = draggable.getX() + draggable.getWidth() / 2.0F;
                        float centerY = draggable.getY() + draggable.getHeight() / 2.0F;
                        context.pose().translate(centerX, centerY);
                        context.pose().scale(draggableScale, draggableScale);
                        context.pose().translate(-centerX, -centerY);
                        draggable.drawDraggable(context);
                     } finally {
                        context.pose().popMatrix();
                     }
                  } catch (ConcurrentModificationException ex) {
                     LoggerUtil.error("Failed to render draggable: " + ex.getMessage());
                  }
               });
               HudProfiler.recordDraggable(draggable.getName(), perDraggableStart);
            }
         }

         pipeline.endFrame();
         // Render custom status bars AFTER never$flushExtractedGui() so deferred HUD never covers them
         try {
            var hbMod = dev.nevervisuals.implement.features.modules.hud.HotBar.getInstance();
            if (hbMod != null && hbMod.isEnabled() && hbMod.getStatusBarsMode().getSelected().equals("Bars")
               && this.minecraft.gameMode != null && this.minecraft.gameMode.canHurtPlayer()) {
               this.renderCustomStatusBars(context);
            }
            HotBar hotBar = this.getHotBarDraggable(draggables);
            if (hotBar != null && dev.nevervisuals.implement.features.modules.hud.HotBar.getInstance().isEnabled()) {
               hotBar.drawOverlayInfo(context.pose());
            }
         } catch (Exception e) {
            LoggerUtil.error("Failed hotbar overlay: " + e.getMessage());
         }
         HudProfiler.end(HudProfiler.Section.PHASE3B_DRAGGABLES);
         HudProfiler.end(HudProfiler.Section.FRAME_TOTAL);
         HudProfiler.frameEnd();

         try {
            if (!dev.nevervisuals.implement.features.modules.hud.TargetHud.getInstance().isEnabled()) {
               return;
            }

            TargetHud targetHud = this.getTargetHudDraggable(draggables);
            if (targetHud != null) {
               targetHud.renderParticlesAlways(context);
            }
         } catch (Exception e) {
            LoggerUtil.error("Failed onRender: " + e.getMessage());
         }
      }
   }

   @Unique
   private HotBar getHotBarDraggable(List<AbstractDraggable> draggables) {
      if (this.cachedHotBarDraggable != null) {
         return this.cachedHotBarDraggable;
      }
      for (AbstractDraggable draggable : draggables) {
         if (draggable instanceof HotBar hotBar) {
            this.cachedHotBarDraggable = hotBar;
            return hotBar;
         }
      }
      return null;
   }

   @Unique
   private float getHotBarDraggableScale() {
      if (this.cachedHotBarDraggable != null) {
         return this.cachedHotBarDraggable.getDraggableScale();
      }

      for (AbstractDraggable draggable : Main.getInstance().getDraggableRepository().draggable()) {
         if (draggable instanceof HotBar hotBar) {
            this.cachedHotBarDraggable = hotBar;
            return hotBar.getDraggableScale();
         }
      }

      return 1.0F;
   }

   @Unique
   private TargetHud getTargetHudDraggable(List<AbstractDraggable> draggables) {
      if (this.cachedTargetHudDraggable != null) {
         return this.cachedTargetHudDraggable;
      }

      for (AbstractDraggable draggable : draggables) {
         if (draggable instanceof TargetHud targetHud) {
            this.cachedTargetHudDraggable = targetHud;
            return targetHud;
         }
      }

      return null;
   }

   @Inject(
      method = "renderCrosshair",
      at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Gui;CROSSHAIR_SPRITE:Lnet/minecraft/resources/Identifier;"),
      cancellable = true
   )
   public void renderCrosshairHook(GuiGraphics context, DeltaTracker tickCounter, CallbackInfo ci) {
      CrossHair crossHair = CrossHair.getInstance();
      if (crossHair.isState()) {
         crossHair.onRenderCrossHair();
         ci.cancel();
      }
   }

   @Inject(at = @At("HEAD"), method = "renderEffects", cancellable = true)
   public void renderStatusEffectOverlayHook(GuiGraphics context, DeltaTracker tickCounter, CallbackInfo ci) {
      if (Potions.getInstance().isEnabled()) {
         ci.cancel();
      }
   }

   @Inject(
      method = "displayScoreboardSidebar(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/scores/Objective;)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void renderScoreboardSidebarHook(GuiGraphics context, Objective objective, CallbackInfo ci) {
      if (ScoreBoard.getInstance().isEnabled()) {
         ci.cancel();
      }
   }

   @Inject(method = "renderOverlayMessage", at = @At("HEAD"), cancellable = true)
   private void renderOverlayMessage(GuiGraphics context, DeltaTracker tickCounter, CallbackInfo ci) {
      if (dev.nevervisuals.implement.features.modules.hud.HotBar.getInstance().isEnabled()) {
         ci.cancel();
      }
   }

   @WrapOperation(
      method = "renderItemHotbar",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V",
         ordinal = 1
      )
   )
   private void never$glideVanillaHotbarSelection(
      GuiGraphics instance,
      RenderPipeline pipeline,
      Identifier sprite,
      int x,
      int y,
      int width,
      int height,
      Operation<Void> original
   ) {
      var smooth = dev.nevervisuals.implement.features.modules.hud.SmoothHotbar.getInstance();
      var customHb = dev.nevervisuals.implement.features.modules.hud.HotBar.getInstance();
      if (smooth != null && smooth.isEnabled() && smooth.vanillaOverlay.isValue()
         && (customHb == null || !customHb.isEnabled()) && this.minecraft.player != null) {
         float glideX = smooth.getVanillaGlidedX(this.minecraft.player.getInventory().getSelectedSlot());
         int barLeft = instance.guiWidth() / 2 - 91 - 1;
         original.call(new Object[]{instance, pipeline, sprite, Math.round(barLeft + glideX), y, width, height});
         return;
      }
      original.call(new Object[]{instance, pipeline, sprite, x, y, width, height});
   }

   @Inject(method = "renderItemHotbar", at = @At("HEAD"), cancellable = true)
   private void never$cancelVanillaItemHotbar(GuiGraphics context, DeltaTracker tickCounter, CallbackInfo ci) {
      if (dev.nevervisuals.implement.features.modules.hud.HotBar.getInstance().isEnabled()) {
         ci.cancel();
      }
   }

   @Inject(method = "renderHotbarAndDecorations", at = @At("HEAD"), cancellable = true)
   private void renderMainHud(GuiGraphics context, DeltaTracker tickCounter, CallbackInfo ci) {
      if (dev.nevervisuals.implement.features.modules.hud.HotBar.getInstance().isEnabled()) {
         String statusBarsMode = dev.nevervisuals.implement.features.modules.hud.HotBar.getInstance().getStatusBarsMode().getSelected();
         if (statusBarsMode.equals("Bars")) {
            // Custom status bars are drawn in onRender AFTER never$flushExtractedGui()
            context.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/hotbar_attack_indicator_background"), 0, 0, 1, 1);
            this.renderVehicleHealth(context);
            ci.cancel();
         }
         // In "Default" mode, let vanilla render health/armor/food/XP/jump bar/attack indicator normally
         // while never$cancelVanillaItemHotbar hides only the vanilla item bar!
      }
   }

   @Unique
   private void renderCustomStatusBars(GuiGraphics context) {
      if (this.minecraft.player != null) {
         long nowNs = System.nanoTime();
         float dt = this.lastStatusNs == 0L ? 0.016F : Mth.clamp((nowNs - this.lastStatusNs) / 1_000_000_000.0F, 0.001F, 0.05F);
         this.lastStatusNs = nowNs;
         float smoothK = 1.0F - (float)Math.exp(-12.0F * dt);

         int screenWidth = context.guiWidth();
         int screenHeight = context.guiHeight();
         float scale = this.getHotBarDraggableScale();
         HotBar hb = this.getHotBarDraggable(Main.getInstance().getDraggableRepository().draggable());
         float pivotX = hb != null ? hb.getX() + hb.getWidth() / 2.0F : screenWidth / 2.0F;
         float pivotY = hb != null ? hb.getY() + hb.getHeight() / 2.0F : screenHeight - 16.0F;
         context.pose().pushMatrix();
         context.pose().translate(pivotX, pivotY);
         context.pose().scale(scale, scale);
         context.pose().translate(-pivotX, -pivotY);
         HotBarStatusRenderer.setScale(scale);
         int offsetT = 12;
         float maxHealth = this.minecraft.player.getMaxHealth();
         float health = this.minecraft.player.getHealth();
         float absorption = this.minecraft.player.getAbsorptionAmount();
         float armor = this.minecraft.player.getArmorValue();
         float food = this.minecraft.player.getFoodData().getFoodLevel();
         float saturation = this.minecraft.player.getFoodData().getSaturationLevel();
         int maxAir = this.minecraft.player.getMaxAirSupply();
         int air = this.minecraft.player.getAirSupply();
         this.displayedHealth = Mth.lerp(smoothK, this.displayedHealth, health);
         this.displayedAbsorption = Mth.lerp(smoothK, this.displayedAbsorption, absorption);
         this.displayedArmor = Mth.lerp(smoothK, this.displayedArmor, armor);
         this.displayedFood = Mth.lerp(smoothK, this.displayedFood, food);
         this.displayedAir = Mth.lerp(smoothK, this.displayedAir, air);
         int barWidth = 81;
         int barHeight = 9;
         int cornerRadius = 2;
         int centerX = screenWidth / 2;
         int offset = 91;
         int healthX = centerX - offset;
         int healthY = screenHeight - 55;
         HotBarStatusRenderer.renderHealthBar(
            context, healthX, healthY + offsetT, barWidth, barHeight, cornerRadius, this.displayedHealth, maxHealth, this.displayedAbsorption
         );
         if (armor > 0.0F) {
            int armorY = healthY - 15;
            HotBarStatusRenderer.renderArmorBar(context, healthX, armorY + offsetT, barWidth, barHeight, cornerRadius, this.displayedArmor);
         }

         int hungerX = centerX + offset - barWidth;
         int hungerY = screenHeight - 55;
         HotBarStatusRenderer.renderHungerBar(context, hungerX, hungerY + offsetT, barWidth, barHeight, cornerRadius, this.displayedFood, saturation);
         if (air < maxAir) {
            int airY = hungerY - 15;
            HotBarStatusRenderer.renderAirBar(context, hungerX, airY + offsetT, barWidth, barHeight, cornerRadius, this.displayedAir, maxAir);
         }

         if (dev.nevervisuals.implement.features.modules.hud.HotBar.getInstance().getExperienceBar().isValue()) {
            float experienceProgress = this.minecraft.player.experienceProgress;
            int experienceLevel = this.minecraft.player.experienceLevel;
            int expBarWidth = 186;
            int expBarHeight = 4;
            int expBarX = centerX - expBarWidth / 2 + 2;
            int expBarY = screenHeight - 33;
            HotBarStatusRenderer.renderExperienceBar(context, expBarX, expBarY, expBarWidth, expBarHeight, cornerRadius, experienceProgress, experienceLevel);
         }

         HotBarStatusRenderer.setScale(1.0F);
         context.pose().popMatrix();
      }
   }

   @Inject(method = "renderTextureOverlay", at = @At("HEAD"), cancellable = true)
   private void onExtractTextureOverlay(GuiGraphics context, Identifier texture, float alpha, CallbackInfo ci) {
      NoRender noRender = NoRender.getInstance();
      if (noRender != null && noRender.shouldCancel("Pumpkin")) {
         ci.cancel();
      }
   }

   @Inject(method = "renderVignette", at = @At("HEAD"), cancellable = true)
   private void onExtractVignette(GuiGraphics context, Entity entity, CallbackInfo ci) {
      NoRender noRender = NoRender.getInstance();
      if (noRender != null && noRender.shouldCancel("Vignette")) {
         ci.cancel();
      }
   }

   @Inject(method = "renderPortalOverlay", at = @At("HEAD"), cancellable = true)
   private void onExtractPortalOverlay(GuiGraphics context, float alpha, CallbackInfo ci) {
      NoRender noRender = NoRender.getInstance();
      if (noRender != null && noRender.shouldCancel("Portal")) {
         ci.cancel();
      }
   }
}
