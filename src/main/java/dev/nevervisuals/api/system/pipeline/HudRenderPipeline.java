package dev.nevervisuals.api.system.pipeline;

import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.shape.implement.ArcBatch;
import dev.nevervisuals.api.system.shape.implement.BlurBatch;
import dev.nevervisuals.api.system.shape.implement.RectangleBatch;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.render.compat.GLCompat;
import dev.nevervisuals.base.util.render.compat.LegacyShaderProgram;
import dev.nevervisuals.base.util.render.compat.RawFramebuffer;
import net.minecraft.client.Minecraft;

public final class HudRenderPipeline {
   private static final int LAYER_COUNT = HudRenderPipeline.VanillaLayer.values().length;
   private static final HudRenderPipeline INSTANCE = new HudRenderPipeline();
   private final List<HudRenderPipeline.VanillaEntry>[] vanillaSlots = new List[LAYER_COUNT];
   private final List<HudRenderPipeline.VanillaEntry> outlineSlot = new ArrayList<>(4);
   private boolean active = false;
   private FontRenderer hintFont = null;
   private Matrix3x2fStack framePose = null;

   public static HudRenderPipeline getInstance() {
      return INSTANCE;
   }

   private HudRenderPipeline() {
      for (int i = 0; i < LAYER_COUNT; i++) {
         this.vanillaSlots[i] = new ArrayList<>(16);
      }
   }

   public void beginFrame(FontRenderer hintFont) {
      this.beginFrame(hintFont, null);
   }

   public void beginFrame(FontRenderer hintFont, Matrix3x2fStack pose) {
      this.hintFont = hintFont;
      this.framePose = pose;
      this.active = true;

      for (int i = 0; i < LAYER_COUNT; i++) {
         this.vanillaSlots[i].clear();
      }

      this.outlineSlot.clear();
      BlurBatch.begin();
      RectangleBatch.begin();
      ArcBatch.begin();
      if (hintFont != null) {
         FontRenderer.FontBatch.begin(hintFont);
      }
   }

   public void endFrame() {
      if (this.active) {
         this.active = false;
         GLCompat.disableDepthTest();

         try {
            Minecraft mc = Minecraft.getInstance();
            boolean canBind = !RawFramebuffer.hasManagedBinding() && mc != null && mc.gameRenderer != null && mc.getMainRenderTarget() != null;

            if (canBind) {
               try (RawFramebuffer.Binding ignored = RawFramebuffer.bind(mc.getMainRenderTarget())) {
                  BlurBatch batch0 = BlurBatch.active();
                  if (batch0 != null) {
                     batch0.end();
                  }
               }
            } else {
               BlurBatch batch0 = BlurBatch.active();
               if (batch0 != null) {
                  batch0.end();
               }
            }

            this.flushVanilla(HudRenderPipeline.VanillaLayer.AFTER_BLUR);
            if (canBind) {
               try (RawFramebuffer.Binding ignored = RawFramebuffer.bind(mc.getMainRenderTarget())) {
                  RectangleBatch batch1 = RectangleBatch.active();
                  if (batch1 != null) {
                     batch1.end();
                  }
               }
            } else {
               RectangleBatch batch1 = RectangleBatch.active();
               if (batch1 != null) {
                  batch1.end();
               }
            }

            this.flushVanilla(HudRenderPipeline.VanillaLayer.AFTER_RECT);
            this.flushOutlines();
            this.flushVanilla(HudRenderPipeline.VanillaLayer.AFTER_OUTLINE);
            if (canBind) {
               try (RawFramebuffer.Binding ignored = RawFramebuffer.bind(mc.getMainRenderTarget())) {
                  FontRenderer.FontBatch batch3 = FontRenderer.activeBatch();
                  if (batch3 != null) {
                     batch3.end();
                  }
               }
            } else {
               FontRenderer.FontBatch batch3 = FontRenderer.activeBatch();
               if (batch3 != null) {
                  batch3.end();
               }
            }

            this.flushVanilla(HudRenderPipeline.VanillaLayer.AFTER_FONT);
            if (canBind) {
               try (RawFramebuffer.Binding ignored = RawFramebuffer.bind(mc.getMainRenderTarget())) {
                  ArcBatch batch4 = ArcBatch.active();
                  if (batch4 != null) {
                     batch4.end();
                  }
               }
            } else {
               ArcBatch batch4 = ArcBatch.active();
               if (batch4 != null) {
                  batch4.end();
               }
            }

            this.flushVanilla(HudRenderPipeline.VanillaLayer.AFTER_ARC);
         } finally {
            GLCompat.enableDepthTest();
            LegacyShaderProgram.restoreEngineProgram();
         }
      }
   }

   public void recordVanilla(Runnable action, HudRenderPipeline.VanillaLayer layer) {
      if (!this.active) {
         action.run();
      } else {
         float alpha = GLCompat.getShaderColor()[3];
         this.vanillaSlots[layer.ordinal()].add(new HudRenderPipeline.VanillaEntry(action, alpha, this.snapshotPose()));
      }
   }

   private Matrix3x2f snapshotPose() {
      return this.framePose != null ? new Matrix3x2f(this.framePose) : null;
   }

   private void runEntry(HudRenderPipeline.VanillaEntry entry) {
      if (entry.pose != null && this.framePose != null) {
         this.framePose.pushMatrix();
         this.framePose.set(entry.pose);

         try {
            MathUtil.setAlpha(entry.alpha, entry.action);
         } finally {
            this.framePose.popMatrix();
         }
      } else {
         MathUtil.setAlpha(entry.alpha, entry.action);
      }
   }

   public void recordOutline(Runnable action) {
      if (!this.active) {
         action.run();
      } else {
         float alpha = GLCompat.getShaderColor()[3];
         this.outlineSlot.add(new HudRenderPipeline.VanillaEntry(action, alpha, this.snapshotPose()));
      }
   }

   public boolean isActive() {
      return this.active;
   }

   private void flushVanilla(HudRenderPipeline.VanillaLayer layer) {
      List<HudRenderPipeline.VanillaEntry> entries = this.vanillaSlots[layer.ordinal()];
      if (!entries.isEmpty()) {
         GLCompat.enableBlend();
         GLCompat.defaultBlendFunc();
         GLCompat.enableDepthTest();

         for (HudRenderPipeline.VanillaEntry entry : entries) {
            this.runEntry(entry);
         }

         GLCompat.disableDepthTest();
      }
   }

   private void flushOutlines() {
      if (!this.outlineSlot.isEmpty()) {
         for (HudRenderPipeline.VanillaEntry entry : this.outlineSlot) {
            this.runEntry(entry);
         }
      }
   }

   private static final class VanillaEntry {
      final Runnable action;
      final float alpha;
      final Matrix3x2f pose;

      VanillaEntry(Runnable action, float alpha, Matrix3x2f pose) {
         this.action = action;
         this.alpha = alpha;
         this.pose = pose;
      }
   }

   public enum VanillaLayer {
      AFTER_BLUR,
      AFTER_RECT,
      AFTER_OUTLINE,
      AFTER_FONT,
      AFTER_ARC;
   }
}
