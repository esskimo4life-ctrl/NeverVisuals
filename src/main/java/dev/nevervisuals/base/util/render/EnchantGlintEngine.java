package dev.nevervisuals.base.util.render;

import com.mojang.blaze3d.platform.NativeImage;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.implement.features.modules.visuals.EnchantGlint;
import dev.nevervisuals.mixins.accessor.RenderTypeAccessor;
import java.io.InputStream;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Util;
import org.joml.Matrix4f;

/**
 * Dynamic tinted enchantment glint textures & RenderTypes for Minecraft 1.21.11.
 */
public final class EnchantGlintEngine {
   private static final Identifier ITEM_TEX_ID = Identifier.fromNamespaceAndPath("nevervisuals", "dynamic/enchant_glint_item");
   private static final Identifier ARMOR_TEX_ID = Identifier.fromNamespaceAndPath("nevervisuals", "dynamic/enchant_glint_armor");

   private static boolean initialized = false;
   private static GlintTex itemTex;
   private static GlintTex armorTex;

   private static RenderType customArmorGlint;
   private static RenderType customGlint;
   private static RenderType customGlintTranslucent;
   private static RenderType customEntityGlint;

   private static int lastRgb = -1;
   private static int lastBrightQ = -1;
   private static long lastUploadMs = 0L;

   private static final class GlintTex {
      final int w;
      final int h;
      final float[] lum;
      final NativeImage img;
      final net.minecraft.client.renderer.texture.DynamicTexture tex;

      GlintTex(int w, int h, float[] lum, NativeImage img, net.minecraft.client.renderer.texture.DynamicTexture tex) {
         this.w = w;
         this.h = h;
         this.lum = lum;
         this.img = img;
         this.tex = tex;
      }

      void apply(int rgb, float bright) {
         int rr = (rgb >> 16) & 0xFF;
         int gg = (rgb >> 8) & 0xFF;
         int bb = rgb & 0xFF;
         for (int y = 0; y < this.h; y++) {
            int row = y * this.w;
            for (int x = 0; x < this.w; x++) {
               float l = this.lum[row + x] * bright;
               int r = Math.min(255, Math.max(0, Math.round(rr * l)));
               int g = Math.min(255, Math.max(0, Math.round(gg * l)));
               int b = Math.min(255, Math.max(0, Math.round(bb * l)));
               this.img.setPixel(x, y, 0xFF000000 | (r << 16) | (g << 8) | b);
            }
         }
         this.tex.upload();
      }
   }

   private EnchantGlintEngine() {
   }

   public static boolean isActiveForArmor() {
      EnchantGlint mod = EnchantGlint.getInstance();
      return initialized && mod != null && mod.isEnabled() && mod.applyArmor.isValue() && customArmorGlint != null;
   }

   public static boolean isActiveForItems() {
      EnchantGlint mod = EnchantGlint.getInstance();
      return initialized && mod != null && mod.isEnabled() && mod.applyItems.isValue() && customGlint != null;
   }

   public static RenderType armorEntityGlint() { return customArmorGlint; }
   public static RenderType glint() { return customGlint; }
   public static RenderType glintTranslucent() { return customGlintTranslucent; }
   public static RenderType entityGlint() { return customEntityGlint; }

   public static void syncFrame() {
      EnchantGlint mod = EnchantGlint.getInstance();
      if (mod == null || !mod.isEnabled()) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.getTextureManager() == null) {
         return;
      }
      if (!initialized) {
         init(mc);
         if (!initialized) return;
      }

      long now = System.currentTimeMillis();
      String mode = mod.colorMode.getSelected();
      int rgb;
      float bright;
      if ("Disabled".equals(mode)) {
         rgb = 0x000000;
         bright = 0.0F;
      } else {
         bright = mod.brightness.getValue();
         rgb = switch (mode) {
            case "Custom" -> mod.customColor.getColor() & 0x00FFFFFF;
            case "Rainbow" -> ColorUtil.rainbow(10, 0, 0.78F, 1.0F, 1.0F) & 0x00FFFFFF;
            default -> ColorUtil.getClientColor() & 0x00FFFFFF;
         };
      }
      int bq = Math.round(bright * 50.0F);
      boolean rainbow = "Rainbow".equals(mode);
      if (rgb != lastRgb || bq != lastBrightQ) {
         if (rainbow && now - lastUploadMs < 35L) {
            return;
         }
         lastRgb = rgb;
         lastBrightQ = bq;
         lastUploadMs = now;
         itemTex.apply(rgb, bright);
         armorTex.apply(rgb, bright);
      }
   }

   private static void init(Minecraft mc) {
      try {
         itemTex = loadTemplate(mc, ItemRenderer.ENCHANTED_GLINT_ITEM, ITEM_TEX_ID, "nevervisuals_glint_item");
         armorTex = loadTemplate(mc, ItemRenderer.ENCHANTED_GLINT_ARMOR, ARMOR_TEX_ID, "nevervisuals_glint_armor");

         TextureTransform itemTransform = new TextureTransform("never_glint_item", () -> buildGlintMatrix(8.0F));
         TextureTransform entityTransform = new TextureTransform("never_glint_entity", () -> buildGlintMatrix(0.16F));
         TextureTransform armorTransform = new TextureTransform("never_glint_armor", () -> buildGlintMatrix(1.0F));

         customArmorGlint = RenderTypeAccessor.of(
            "never_armor_entity_glint",
            RenderSetup.builder(RenderPipelines.GLINT)
               .withTexture("Sampler0", ARMOR_TEX_ID)
               .setTextureTransform(armorTransform)
               .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
               .createRenderSetup()
         );
         customGlintTranslucent = RenderTypeAccessor.of(
            "never_glint_translucent",
            RenderSetup.builder(RenderPipelines.GLINT)
               .withTexture("Sampler0", ITEM_TEX_ID)
               .setTextureTransform(itemTransform)
               .setOutputTarget(OutputTarget.ITEM_ENTITY_TARGET)
               .createRenderSetup()
         );
         customGlint = RenderTypeAccessor.of(
            "never_glint",
            RenderSetup.builder(RenderPipelines.GLINT)
               .withTexture("Sampler0", ITEM_TEX_ID)
               .setTextureTransform(itemTransform)
               .createRenderSetup()
         );
         customEntityGlint = RenderTypeAccessor.of(
            "never_entity_glint",
            RenderSetup.builder(RenderPipelines.GLINT)
               .withTexture("Sampler0", ITEM_TEX_ID)
               .setTextureTransform(entityTransform)
               .createRenderSetup()
         );
         initialized = true;
      } catch (Throwable ignored) {
      }
   }

   private static Matrix4f buildGlintMatrix(float baseScale) {
      EnchantGlint mod = EnchantGlint.getInstance();
      float spd = mod != null && mod.isEnabled() ? mod.speed.getValue() : 1.0F;
      float scl = mod != null && mod.isEnabled() ? mod.scale.getValue() : 1.0F;
      long time = (long)(Util.getMillis() * Minecraft.getInstance().options.glintSpeed().get() * 8.0 * spd);
      float u = (float)(time % 110000L) / 110000.0F;
      float v = (float)(time % 30000L) / 30000.0F;
      return new Matrix4f()
         .translation(-u, v, 0.0F)
         .rotateZ((float)Math.toRadians(10.0))
         .scale(baseScale / Math.max(0.25F, scl));
   }

   private static GlintTex loadTemplate(Minecraft mc, Identifier source, Identifier targetId, String debugName) {
      NativeImage src = null;
      try {
         Optional<Resource> res = mc.getResourceManager().getResource(source);
         if (res.isPresent()) {
            try (InputStream is = res.get().open()) {
               src = NativeImage.read(is);
            }
         }
      } catch (Throwable ignored) {
      }

      int w;
      int h;
      float[] lum;
      if (src != null) {
         w = src.getWidth();
         h = src.getHeight();
         lum = new float[w * h];
         for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
               int argb = src.getPixel(x, y);
               int r = (argb >> 16) & 0xFF;
               int g = (argb >> 8) & 0xFF;
               int b = argb & 0xFF;
               float l = Math.max(r, Math.max(g, b)) / 255.0F;
               lum[y * w + x] = Math.min(1.0F, l * 1.15F);
            }
         }
         src.close();
      } else {
         // Procedural diagonal shimmer fallback
         w = 128;
         h = 128;
         lum = new float[w * h];
         for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
               double d1 = Math.sin((x + y) * 0.19) * 0.5 + 0.5;
               double d2 = Math.sin((x - y * 0.5) * 0.31) * 0.5 + 0.5;
               lum[y * w + x] = (float)Math.pow(d1 * 0.7 + d2 * 0.3, 2.2);
            }
         }
      }

      NativeImage out = new NativeImage(NativeImage.Format.RGBA, w, h, false);
      net.minecraft.client.renderer.texture.DynamicTexture dyn = new net.minecraft.client.renderer.texture.DynamicTexture(() -> debugName, out);
      mc.getTextureManager().register(targetId, dyn);
      return new GlintTex(w, h, lum, out, dyn);
   }
}
