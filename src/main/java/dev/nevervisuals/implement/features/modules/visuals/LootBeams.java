package dev.nevervisuals.implement.features.modules.visuals;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.math.ProjectionUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.mixins.accessor.RenderTypeAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 100% legit depth-tested Diablo/Borderlands-style loot beams for valuable dropped items.
 * Never renders beams or labels through solid blocks.
 */
public class LootBeams extends Module {
   private static final double TAU = Math.PI * 2.0;

   private static final RenderPipeline BEAM_PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
      .withLocation(Identifier.parse("nevervisuals:pipeline/loot_beams_quads"))
      .withVertexShader("core/position_color")
      .withFragmentShader("core/position_color")
      .withBlend(BlendFunction.LIGHTNING)
      .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
      .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
      .withDepthWrite(false)
      .withCull(false)
      .build();

   private static final RenderType BEAM_QUADS = RenderTypeAccessor.of(
      "never_loot_beams_quads",
      RenderSetup.builder(BEAM_PIPELINE).sortOnUpload().createRenderSetup()
   );

   public enum Rarity {
      COMMON(0xFFE2E8F0, 0.55F),
      RARE(0xFF38BDF8, 0.85F),
      EPIC(0xFFD946EF, 1.00F),
      MYTHIC(0xFFFFB830, 1.20F);

      public final int color;
      public final float heightScale;

      Rarity(int color, float heightScale) {
         this.color = color;
         this.heightScale = heightScale;
      }
   }

   private record BeamEntry(double x, double y, double z, int rgb, float height, float width, float phase, float distFade) {
   }

   public final BooleanSetting onlyValuable = new BooleanSetting("setting.lootbeams.onlyvaluable.name", "setting.lootbeams.onlyvaluable.desc")
      .setValue(true);

   public final ValueSetting beamHeight = new ValueSetting("setting.lootbeams.height.name", "setting.lootbeams.height.desc")
      .setValue(3.2F)
      .range(1.0F, 8.0F);

   public final ValueSetting beamWidth = new ValueSetting("setting.lootbeams.width.name", "setting.lootbeams.width.desc")
      .setValue(0.18F)
      .range(0.06F, 0.40F);

   public final BooleanSetting showRing = new BooleanSetting("setting.lootbeams.ring.name", "setting.lootbeams.ring.desc")
      .setValue(true);

   public final BooleanSetting showLabel = new BooleanSetting("setting.lootbeams.label.name", "setting.lootbeams.label.desc")
      .setValue(true);

   public final SelectSetting colorMode = new SelectSetting("setting.lootbeams.colormode.name", "setting.lootbeams.colormode.desc")
      .value("Rarity", "Sync", "Custom")
      .selected("Rarity");

   public final ColorSetting customColor = new ColorSetting("setting.lootbeams.color.name", "setting.lootbeams.color.desc")
      .setColor(0xFFFFB830)
      .visible(() -> this.colorMode.isSelected("Custom"));

   public final ValueSetting maxDistance = new ValueSetting("setting.lootbeams.distance.name", "setting.lootbeams.distance.desc")
      .setValue(32.0F)
      .range(8.0F, 64.0F);

   public LootBeams() {
      super("module.lootbeams.name", ModuleCategory.VISUALS);
      this.setup(
         this.onlyValuable,
         this.beamHeight,
         this.beamWidth,
         this.showRing,
         this.showLabel,
         this.colorMode,
         this.customColor,
         this.maxDistance
      );
   }

   public static LootBeams getInstance() {
      return Instance.get(LootBeams.class);
   }

   public static Rarity classifyRarity(ItemStack stack) {
      if (stack == null || stack.isEmpty()) {
         return Rarity.COMMON;
      }
      Item item = stack.getItem();
      Identifier key = BuiltInRegistries.ITEM.getKey(item);
      String path = key != null ? key.getPath() : "";

      if (item == Items.TOTEM_OF_UNDYING
         || item == Items.ENCHANTED_GOLDEN_APPLE
         || item == Items.ELYTRA
         || item == Items.MACE
         || item == Items.NETHER_STAR
         || item == Items.DRAGON_EGG
         || item == Items.HEAVY_CORE
         || item == Items.BEACON
         || item == Items.TRIDENT
         || item == Items.OMINOUS_TRIAL_KEY
         || path.contains("shulker_box")) {
         return Rarity.MYTHIC;
      }

      if (path.contains("netherite")
         || item == Items.END_CRYSTAL
         || item == Items.GOLDEN_APPLE
         || item == Items.EXPERIENCE_BOTTLE
         || item == Items.WIND_CHARGE
         || item == Items.ENCHANTED_BOOK
         || item == Items.SPLASH_POTION
         || item == Items.LINGERING_POTION
         || !EnchantmentHelper.getEnchantmentsForCrafting(stack).isEmpty()) {
         return Rarity.EPIC;
      }

      if (path.contains("diamond")
         || item == Items.ENDER_PEARL
         || item == Items.ENDER_EYE
         || item == Items.CHORUS_FRUIT
         || item == Items.EMERALD
         || item == Items.GOLD_INGOT
         || item == Items.OBSIDIAN
         || item == Items.RESPAWN_ANCHOR
         || item == Items.GLOWSTONE
         || item == Items.TNT
         || item == Items.CROSSBOW
         || item == Items.BOW
         || item == Items.SHIELD) {
         return Rarity.RARE;
      }

      return Rarity.COMMON;
   }

   private int resolveRgb(Rarity rarity) {
      if (this.colorMode.isSelected("Sync")) {
         return ColorUtil.getClientColor() & 0x00FFFFFF;
      }
      if (this.colorMode.isSelected("Custom")) {
         return this.customColor.getColor() & 0x00FFFFFF;
      }
      return rarity.color & 0x00FFFFFF;
   }

   public void submitWorld(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos) {
      if (!this.isEnabled() || mc.level == null || mc.player == null) {
         return;
      }

      float maxDist = this.maxDistance.getValue();
      double maxDistSq = maxDist * maxDist;
      float baseH = this.beamHeight.getValue();
      float baseW = this.beamWidth.getValue();
      boolean valuableOnly = this.onlyValuable.isValue();

      List<BeamEntry> entries = new ArrayList<>();
      for (Entity entity : mc.level.entitiesForRendering()) {
         if (!(entity instanceof ItemEntity itemEntity)) {
            continue;
         }
         ItemStack stack = itemEntity.getItem();
         if (stack.isEmpty()) {
            continue;
         }
         Rarity rarity = classifyRarity(stack);
         if (valuableOnly && rarity == Rarity.COMMON) {
            continue;
         }
         double distSq = itemEntity.distanceToSqr(camPos);
         if (distSq > maxDistSq) {
            continue;
         }
         if (!ProjectionUtil.canSee(itemEntity.getBoundingBox().inflate(0.25, baseH * 0.5, 0.25))) {
            continue;
         }
         Vec3 interp = MathUtil.interpolate(itemEntity);
         float dist = (float)Math.sqrt(distSq);
         float distFade = Mth.clamp(1.0F - Math.max(0.0F, dist - maxDist * 0.72F) / (maxDist * 0.28F), 0.0F, 1.0F);
         if (distFade <= 0.02F) {
            continue;
         }
         int rgb = this.resolveRgb(rarity);
         float h = baseH * rarity.heightScale;
         float w = baseW * (rarity == Rarity.MYTHIC ? 1.25F : (rarity == Rarity.EPIC ? 1.05F : 0.90F));
         float phase = (itemEntity.getId() * 0.618034F) % 1.0F;
         entries.add(new BeamEntry(interp.x - camPos.x, interp.y - camPos.y, interp.z - camPos.z, rgb, h, w, phase, distFade));
      }

      if (entries.isEmpty()) {
         return;
      }

      final boolean drawRing = this.showRing.isValue();
      final double sec = (System.currentTimeMillis() % 600_000L) * 0.001;

      collector.submitCustomGeometry(poseStack, BEAM_QUADS, (pose, vc) -> {
         Matrix4f mat = pose.pose();
         for (BeamEntry e : entries) {
            float pulse = 0.88F + 0.12F * Mth.sin((float)(sec * 3.1 + e.phase() * TAU));
            float aBase = e.distFade() * pulse;
            int coreRgb = mixRgb(e.rgb(), 0xFFFFFF, 0.72F);

            // 3 concentric vertical fading quad cylinders (bright inner core, main beam, soft wide aura)
            emitColumn(mat, vc, e.x(), e.y() + 0.05, e.z(), e.width() * 0.24F, e.width() * 0.08F, e.height() * 0.88F, 8, coreRgb, 0.78F * aBase);
            emitColumn(mat, vc, e.x(), e.y() + 0.04, e.z(), e.width() * 0.62F, e.width() * 0.36F, e.height(), 10, e.rgb(), 0.42F * aBase);
            emitColumn(mat, vc, e.x(), e.y() + 0.03, e.z(), e.width() * 1.18F, e.width() * 0.85F, e.height() * 0.78F, 10, e.rgb(), 0.18F * aBase);

            if (drawRing) {
               float rPulse = 1.0F + 0.12F * Mth.sin((float)(sec * 4.0 + e.phase() * TAU));
               float outerR = e.width() * 2.15F * rPulse;
               float innerR = outerR * 0.62F;
               emitRing(mat, vc, e.x(), e.y() + 0.035, e.z(), innerR, outerR, 18, e.rgb(), 0.70F * aBase);
               emitRing(mat, vc, e.x(), e.y() + 0.032, e.z(), 0.02F, innerR, 14, coreRgb, 0.26F * aBase);
            }

            // 4 tiny rising diamond sparks inside the beam column
            for (int i = 0; i < 4; i++) {
               float u = (float)((sec * (0.28 + 0.07 * i) + e.phase() + i * 0.27) % 1.0);
               double ang = sec * 1.8 + i * 1.7 + e.phase() * TAU;
               double rad = e.width() * (0.25 + 0.45 * (1.0F - u * 0.5F));
               double sx = e.x() + Math.cos(ang) * rad;
               double sz = e.z() + Math.sin(ang) * rad;
               double sy = e.y() + 0.12 + u * e.height() * 0.78;
               float sa = Mth.sin(u * (float)Math.PI) * aBase * 0.90F;
               if (sa > 0.03F) {
                  emitDiamond(mat, vc, sx, sy, sz, 0.035F, 0.068F, argb(coreRgb, sa));
               }
            }
         }
      });
   }

   @EventHandler
   public void onDraw(DrawEvent event) {
      if (!this.isEnabled() || !this.showLabel.isValue() || mc.level == null || mc.player == null) {
         return;
      }
      GuiGraphics context = event.getDrawContext();
      Vec3 camPos = mc.gameRenderer.getMainCamera().position();
      float maxDist = Math.min(this.maxDistance.getValue(), 28.0F);
      double maxDistSq = maxDist * maxDist;
      boolean valuableOnly = this.onlyValuable.isValue();
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      FontRenderer font = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
      var matrix = context.pose();

      for (Entity entity : mc.level.entitiesForRendering()) {
         if (!(entity instanceof ItemEntity itemEntity)) {
            continue;
         }
         ItemStack stack = itemEntity.getItem();
         if (stack.isEmpty()) {
            continue;
         }
         Rarity rarity = classifyRarity(stack);
         if (valuableOnly && rarity == Rarity.COMMON) {
            continue;
         }
         double distSq = itemEntity.distanceToSqr(camPos);
         if (distSq > maxDistSq) {
            continue;
         }
         // Strict anti-wallhack line-of-sight check for labels
         if (!this.canSeeEntity(camPos, itemEntity)) {
            continue;
         }
         Vec3 interp = MathUtil.interpolate(itemEntity);
         Vec3 screen = ProjectionUtil.worldSpaceToScreenSpace(new Vec3(interp.x, interp.y + itemEntity.getBbHeight() + 0.42, interp.z));
         if (screen.z <= 0.0 || screen.z >= 1.0) {
            continue;
         }
         if (screen.x < -30.0 || screen.x > sw + 30.0 || screen.y < -20.0 || screen.y > sh + 20.0) {
            continue;
         }

         String name = stack.getHoverName().getString();
         if (stack.getCount() > 1) {
            name = name + " ×" + stack.getCount();
         }
         float textW = font.getStringWidth(name);
         float pillW = textW + 10.0F;
         float pillH = 14.0F;
         float px = (float)screen.x - pillW * 0.5F;
         float py = (float)screen.y - pillH;

         int accent = 0xFF000000 | this.resolveRgb(rarity);
         rectangle.render(
            ShapeProperties.create(matrix, px, py, pillW, pillH)
               .round(4.0F)
               .thickness(0.75F)
               .outlineColor(ColorUtil.multAlpha(accent, 0.72F))
               .color(0xCC0D0F16)
               .build()
         );
         font.drawCenteredInRow(matrix, name, px, py, pillW, pillH, mixArgb(0xFFFFFFFF, accent, 0.35F));
      }
   }

   private boolean canSeeEntity(Vec3 camPos, Entity target) {
      Vec3 pt = target.position().add(0.0, target.getBbHeight() * 0.5 + 0.1, 0.0);
      HitResult hit = mc.level.clip(new ClipContext(camPos, pt, Block.COLLIDER, Fluid.NONE, mc.player));
      if (hit.getType() == Type.MISS) {
         return true;
      }
      return camPos.distanceToSqr(hit.getLocation()) >= camPos.distanceToSqr(pt) - 0.30;
   }

   private static void emitColumn(
      Matrix4f mat, VertexConsumer vc, double x, double y, double z,
      float rBot, float rTop, float h, int segs, int rgb, float alpha
   ) {
      int cBot = argb(rgb, alpha);
      int cTop = argb(rgb, 0.0F);
      for (int i = 0; i < segs; i++) {
         double a0 = TAU * i / segs;
         double a1 = TAU * (i + 1) / segs;
         float c0 = (float)Math.cos(a0);
         float s0 = (float)Math.sin(a0);
         float c1 = (float)Math.cos(a1);
         float s1 = (float)Math.sin(a1);

         vtx(mat, vc, x + c0 * rBot, y, z + s0 * rBot, cBot);
         vtx(mat, vc, x + c1 * rBot, y, z + s1 * rBot, cBot);
         vtx(mat, vc, x + c1 * rTop, y + h, z + s1 * rTop, cTop);
         vtx(mat, vc, x + c0 * rTop, y + h, z + s0 * rTop, cTop);
      }
   }

   private static void emitRing(
      Matrix4f mat, VertexConsumer vc, double x, double y, double z,
      float rIn, float rOut, int segs, int rgb, float alpha
   ) {
      int cIn = argb(rgb, alpha);
      int cOut = argb(rgb, alpha * 0.12F);
      for (int i = 0; i < segs; i++) {
         double a0 = TAU * i / segs;
         double a1 = TAU * (i + 1) / segs;
         float c0 = (float)Math.cos(a0);
         float s0 = (float)Math.sin(a0);
         float c1 = (float)Math.cos(a1);
         float s1 = (float)Math.sin(a1);

         vtx(mat, vc, x + c0 * rIn, y, z + s0 * rIn, cIn);
         vtx(mat, vc, x + c0 * rOut, y, z + s0 * rOut, cOut);
         vtx(mat, vc, x + c1 * rOut, y, z + s1 * rOut, cOut);
         vtx(mat, vc, x + c1 * rIn, y, z + s1 * rIn, cIn);
      }
   }

   private static void emitDiamond(Matrix4f mat, VertexConsumer vc, double x, double y, double z, float rx, float ry, int col) {
      vtx(mat, vc, x, y + ry, z, col);
      vtx(mat, vc, x + rx, y, z, col);
      vtx(mat, vc, x, y - ry, z, col);
      vtx(mat, vc, x - rx, y, z, col);

      vtx(mat, vc, x, y + ry, z, col);
      vtx(mat, vc, x, y, z + rx, col);
      vtx(mat, vc, x, y - ry, z, col);
      vtx(mat, vc, x, y, z - rx, col);
   }

   private static void vtx(Matrix4f mat, VertexConsumer vc, double x, double y, double z, int argb) {
      vc.addVertex(mat, (float)x, (float)y, (float)z)
         .setColor((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF);
   }

   private static int argb(int rgb, float alpha) {
      int ia = Math.clamp(Math.round(alpha * 255.0F), 0, 255);
      return (ia << 24) | (rgb & 0x00FFFFFF);
   }

   private static int mixRgb(int a, int b, float t) {
      float f = Mth.clamp(t, 0.0F, 1.0F);
      int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * f);
      int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * f);
      int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * f);
      return (Math.clamp(r, 0, 255) << 16) | (Math.clamp(g, 0, 255) << 8) | Math.clamp(bl, 0, 255);
   }

   private static int mixArgb(int a, int b, float t) {
      return 0xFF000000 | mixRgb(a, b, t);
   }
}
