package dev.nevervisuals.implement.features.modules.visuals;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.textures.FilterMode;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.compat.GuiTextureRenderer;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;

/**
 * Screen-edge atmospheric lens effects (pure-Java 64x64 DynamicTexture sprites, zero java.awt):
 * - Raindrops sliding along screen edges (center 44% stays completely clear for combat)
 * - Frost crystals and icy vignette in cold/snowy biomes or powder snow
 * - Underwater lens bubbles & caustic shimmer when submerged
 */
public class ScreenWeather extends Module {
   private static final int SPRITE_SIZE = 64;
   private static final int DROP_COUNT = 26;
   private static final int FROST_COUNT = 24;
   private static final int BUBBLE_COUNT = 20;

   public final BooleanSetting rainDrops = new BooleanSetting("Капли дождя", "Скользящие капли по краям экрана во время дождя")
      .setValue(true);

   public final BooleanSetting frostEdges = new BooleanSetting("Иней и мороз", "Ледяные кристаллы и морозная кромка в холодных биомах")
      .setValue(true);

   public final BooleanSetting underwaterLens = new BooleanSetting("Эффект под водой", "Пузырьки и блики воды на экране при погружении")
      .setValue(true);

   public final ValueSetting intensity = new ValueSetting("Интенсивность", "Насыщенность и прозрачность погодных эффектов")
      .setValue(0.85F)
      .range(0.2F, 1.6F);

   public final SelectSetting mode = new SelectSetting("Режим", "Авто-определение погоды или принудительный тест эффекта")
      .value("Авто", "Тест: Дождь", "Тест: Мороз", "Тест: Вода")
      .selected("Авто");

   private Identifier dropletTex;
   private Identifier frostTex;
   private Identifier bubbleTex;

   private final Drop[] drops = new Drop[DROP_COUNT];
   private final Frost[] frosts = new Frost[FROST_COUNT];
   private final Bubble[] bubbles = new Bubble[BUBBLE_COUNT];
   private final Random rng = new Random(0x5CA7F00DL);

   private float rainAmt = 0.0F;
   private float frostAmt = 0.0F;
   private float waterAmt = 0.0F;
   private long lastNs = 0L;

   public static ScreenWeather getInstance() {
      return Instance.get(ScreenWeather.class);
   }

   public ScreenWeather() {
      super("ScreenWeather", ModuleCategory.VISUALS);
      this.setup(this.rainDrops, this.frostEdges, this.underwaterLens, this.intensity, this.mode);
      this.initParticles();
   }

   private void initParticles() {
      for (int i = 0; i < DROP_COUNT; i++) {
         this.drops[i] = this.newDrop(true);
      }
      for (int i = 0; i < FROST_COUNT; i++) {
         // Anchor frost crystals around the 4 outer edges & corners
         int edge = i % 4;
         float fx, fy;
         if (edge == 0) {
            fx = this.rng.nextFloat();
            fy = this.rng.nextFloat() * 0.16F;
         } else if (edge == 1) {
            fx = this.rng.nextFloat();
            fy = 1.0F - this.rng.nextFloat() * 0.16F;
         } else if (edge == 2) {
            fx = this.rng.nextFloat() * 0.14F;
            fy = this.rng.nextFloat();
         } else {
            fx = 1.0F - this.rng.nextFloat() * 0.14F;
            fy = this.rng.nextFloat();
         }
         float sz = 16.0F + this.rng.nextFloat() * 26.0F;
         float phase = this.rng.nextFloat() * 6.283185F;
         this.frosts[i] = new Frost(fx, fy, sz, phase);
      }
      for (int i = 0; i < BUBBLE_COUNT; i++) {
         this.bubbles[i] = this.newBubble(true);
      }
   }

   private Drop newDrop(boolean randomY) {
      // Keep center 44% (0.28..0.72) clear of rain droplets
      boolean leftSide = this.rng.nextBoolean();
      float x = leftSide ? (0.015F + this.rng.nextFloat() * 0.245F) : (0.74F + this.rng.nextFloat() * 0.245F);
      float y = randomY ? this.rng.nextFloat() : (-0.08F - this.rng.nextFloat() * 0.2F);
      float vy = 0.04F + this.rng.nextFloat() * 0.11F;
      float sz = 7.0F + this.rng.nextFloat() * 11.0F;
      float wobble = this.rng.nextFloat() * 6.283185F;
      float alpha = 0.45F + this.rng.nextFloat() * 0.45F;
      return new Drop(x, y, vy, sz, wobble, alpha);
   }

   private Bubble newBubble(boolean randomY) {
      boolean leftSide = this.rng.nextBoolean();
      float x = leftSide ? (0.02F + this.rng.nextFloat() * 0.26F) : (0.72F + this.rng.nextFloat() * 0.26F);
      float y = randomY ? this.rng.nextFloat() : (1.04F + this.rng.nextFloat() * 0.22F);
      float vy = 0.07F + this.rng.nextFloat() * 0.12F;
      float sz = 8.0F + this.rng.nextFloat() * 14.0F;
      float phase = this.rng.nextFloat() * 6.283185F;
      return new Bubble(x, y, vy, sz, phase);
   }

   private void ensureSprites() {
      if (this.dropletTex == null) {
         this.dropletTex = register("droplet", buildDropletImage());
      }
      if (this.frostTex == null) {
         this.frostTex = register("frost", buildFrostImage());
      }
      if (this.bubbleTex == null) {
         this.bubbleTex = register("bubble", buildBubbleImage());
      }
   }

   private static Identifier register(String name, NativeImage img) {
      String label = "nevervisuals_screenweather_" + name;
      DynamicTexture dyn = new DynamicTexture(() -> label, img);
      Identifier id = Identifier.fromNamespaceAndPath("nevervisuals", "fx/screenweather_" + name);
      mc.getTextureManager().register(id, dyn);
      return id;
   }

   @EventHandler
   public void onDraw(DrawEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.level == null || mc.options.hideGui) {
         return;
      }

      long now = System.nanoTime();
      float dt = this.lastNs == 0L ? 0.016F : Mth.clamp((now - this.lastNs) / 1_000_000_000.0F, 0.001F, 0.05F);
      this.lastNs = now;

      float targetRain = 0.0F;
      float targetFrost = 0.0F;
      float targetWater = 0.0F;

      String m = this.mode.getSelected();
      if ("Тест: Дождь".equals(m)) {
         targetRain = 1.0F;
      } else if ("Тест: Мороз".equals(m)) {
         targetFrost = 1.0F;
      } else if ("Тест: Вода".equals(m)) {
         targetWater = 1.0F;
      } else {
         BlockPos pos = mc.player.blockPosition();
         Biome biome = mc.level.getBiome(pos).value();
         float rainLvl = mc.level.getRainLevel(1.0F);
         boolean cold = biome.coldEnoughToSnow(pos, mc.level.getSeaLevel());
         boolean seeSky = mc.level.canSeeSky(pos);
         boolean underWater = mc.player.isUnderWater();

         if (underWater) {
            targetWater = 1.0F;
         }
         if (!underWater && rainLvl > 0.15F && seeSky && !cold) {
            targetRain = Mth.clamp((rainLvl - 0.1F) / 0.85F, 0.0F, 1.0F);
         }
         float freezePct = mc.player.getPercentFrozen();
         if (freezePct > 0.01F) {
            targetFrost = Math.max(targetFrost, Mth.clamp(0.35F + freezePct * 0.65F, 0.0F, 1.0F));
         }
         if (rainLvl > 0.15F && seeSky && cold) {
            targetFrost = Math.max(targetFrost, Mth.clamp(rainLvl * 0.9F, 0.0F, 0.95F));
         } else if (biome.getBaseTemperature() <= 0.15F) {
            targetFrost = Math.max(targetFrost, 0.28F);
         }
      }

      float rainRate = targetRain > this.rainAmt ? 2.5F : 0.7F;
      float frostRate = targetFrost > this.frostAmt ? 2.2F : 0.85F;
      float waterRate = targetWater > this.waterAmt ? 4.5F : 0.65F; // slower decay when surfacing
      this.rainAmt = Mth.lerp(1.0F - (float)Math.exp(-rainRate * dt), this.rainAmt, targetRain);
      this.frostAmt = Mth.lerp(1.0F - (float)Math.exp(-frostRate * dt), this.frostAmt, targetFrost);
      this.waterAmt = Mth.lerp(1.0F - (float)Math.exp(-waterRate * dt), this.waterAmt, targetWater);

      float mult = this.intensity.getValue();
      boolean doRain = this.rainDrops.isValue() && this.rainAmt > 0.02F;
      boolean doFrost = this.frostEdges.isValue() && this.frostAmt > 0.02F;
      boolean doWater = this.underwaterLens.isValue() && this.waterAmt > 0.02F;
      if (!doRain && !doFrost && !doWater) {
         return;
      }

      this.ensureSprites();
      GuiGraphics ctx = event.getDrawContext();
      var matrix = ctx.pose();
      int sw = ctx.guiWidth();
      int sh = ctx.guiHeight();
      float time = (now / 1_000_000_000.0F);

      if (doRain) {
         float ra = Mth.clamp(this.rainAmt * mult, 0.0F, 1.0F);
         // Subtle damp mist vignette on left/right edges
         int edgeCol = UiPalette.withAlpha(0xFF9AC6FF, 0.075F * ra);
         ctx.fillGradient(0, 0, Math.round(sw * 0.14F), sh, edgeCol, 0x009AC6FF);
         ctx.fillGradient(Math.round(sw * 0.86F), 0, sw, sh, 0x009AC6FF, edgeCol);

         for (int i = 0; i < this.drops.length; i++) {
            Drop d = this.drops[i];
            d.vy = Math.min(0.42F, d.vy + 0.032F * dt);
            d.y += d.vy * dt;
            float dx = (float)Math.sin(time * 2.2F + d.wobble) * 0.0025F;
            if (d.y > 1.08F) {
               this.drops[i] = this.newDrop(false);
               continue;
            }
            float px = (d.x + dx) * sw;
            float py = d.y * sh;
            float da = Mth.clamp(ra * d.alpha, 0.0F, 1.0F);
            // Delicate vertical water streak tail
            int streakCol = UiPalette.withAlpha(0xFFD6EEFF, da * 0.22F);
            ctx.fill(Math.round(px - 0.5F), Math.round(py - d.size * 1.4F), Math.round(px + 0.5F), Math.round(py), streakCol);
            GuiTextureRenderer.draw(
               matrix, this.dropletTex, px - d.size * 0.5F, py - d.size * 0.5F, d.size, d.size * 1.18F,
               0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(0xFFFFFFFF, da * 0.86F), 0.0F, FilterMode.LINEAR
            );
         }
      }

      if (doFrost) {
         float fa = Mth.clamp(this.frostAmt * mult, 0.0F, 1.0F);
         int topFrost = UiPalette.withAlpha(0xFFCDEFFF, 0.16F * fa);
         int clearFrost = 0x00CDEFFF;
         int bh = Math.round(sh * 0.16F);
         ctx.fillGradient(0, 0, sw, bh, topFrost, clearFrost);
         ctx.fillGradient(0, sh - bh, sw, sh, clearFrost, topFrost);

         for (Frost f : this.frosts) {
            float shimmer = 0.72F + 0.28F * (float)Math.sin(time * 1.8F + f.phase);
            float alpha = Mth.clamp(fa * shimmer * 0.78F, 0.0F, 1.0F);
            float px = f.x * sw - f.size * 0.5F;
            float py = f.y * sh - f.size * 0.5F;
            GuiTextureRenderer.draw(
               matrix, this.frostTex, px, py, f.size, f.size,
               0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(0xFFE3F7FF, alpha), 0.0F, FilterMode.LINEAR
            );
         }
      }

      if (doWater) {
         float wa = Mth.clamp(this.waterAmt * mult, 0.0F, 1.0F);
         int waterTop = UiPalette.withAlpha(0xFF2CC2E8, 0.18F * wa);
         int waterBot = UiPalette.withAlpha(0xFF0A4E7A, 0.22F * wa);
         ctx.fillGradient(0, 0, sw, Math.round(sh * 0.22F), waterTop, 0x002CC2E8);
         ctx.fillGradient(0, Math.round(sh * 0.76F), sw, sh, 0x000A4E7A, waterBot);

         // Soft animated caustic shimmer bars near the top edge
         for (int i = 0; i < 4; i++) {
            float cx = ((i * 0.28F + (float)Math.sin(time * 0.9F + i * 1.7F) * 0.08F) * sw);
            float w = 54.0F + 24.0F * (float)Math.sin(time * 1.4F + i);
            int cCol = UiPalette.withAlpha(0xFF9DF0FF, 0.14F * wa);
            ctx.fill(Math.round(cx), 0, Math.round(cx + w), 3, cCol);
         }

         for (int i = 0; i < this.bubbles.length; i++) {
            Bubble b = this.bubbles[i];
            b.y -= b.vy * dt;
            if (b.y < -0.08F) {
               this.bubbles[i] = this.newBubble(false);
               continue;
            }
            float bx = (b.x + (float)Math.sin(time * 2.5F + b.phase) * 0.008F) * sw;
            float by = b.y * sh;
            GuiTextureRenderer.draw(
               matrix, this.bubbleTex, bx - b.size * 0.5F, by - b.size * 0.5F, b.size, b.size,
               0.0F, 0.0F, 1.0F, 1.0F, UiPalette.withAlpha(0xFFDFFAFF, wa * 0.75F), 0.0F, FilterMode.LINEAR
            );
         }
      }
   }

   // ==================== Pure-Java 64x64 SDF Sprites ====================

   private static NativeImage buildDropletImage() {
      NativeImage img = new NativeImage(SPRITE_SIZE, SPRITE_SIZE, false);
      for (int y = 0; y < SPRITE_SIZE; y++) {
         float ny = 1.0F - (y / (float)(SPRITE_SIZE - 1)) * 2.0F;
         for (int x = 0; x < SPRITE_SIZE; x++) {
            float nx = (x / (float)(SPRITE_SIZE - 1)) * 2.0F - 1.0F;
            // Tapered teardrop profile
            float taper = Mth.clamp(1.0F - Math.max(0.0F, ny) * 0.55F, 0.25F, 1.0F);
            float d = (float)Math.sqrt((nx / taper) * (nx / taper) + (ny + 0.1F) * (ny + 0.1F)) - 0.68F;
            float bodyA = 1.0F - smoothstep(-0.06F, 0.06F, d);
            if (bodyA <= 0.005F) {
               img.setPixel(x, y, 0);
               continue;
            }
            float rim = 1.0F - smoothstep(0.0F, 0.18F, Math.abs(d + 0.05F));
            float specD = (float)Math.sqrt((nx + 0.24F) * (nx + 0.24F) + (ny - 0.18F) * (ny - 0.18F)) - 0.16F;
            float spec = 1.0F - smoothstep(-0.04F, 0.08F, specD);
            float r = 175 + rim * 65 + spec * 80;
            float g = 212 + rim * 38 + spec * 43;
            float b = 250 + rim * 5 + spec * 5;
            float a = bodyA * (0.28F + rim * 0.42F + spec * 0.65F);
            img.setPixel(x, y, pack(a, r, g, b));
         }
      }
      return img;
   }

   private static NativeImage buildFrostImage() {
      NativeImage img = new NativeImage(SPRITE_SIZE, SPRITE_SIZE, false);
      for (int y = 0; y < SPRITE_SIZE; y++) {
         float ny = 1.0F - (y / (float)(SPRITE_SIZE - 1)) * 2.0F;
         for (int x = 0; x < SPRITE_SIZE; x++) {
            float nx = (x / (float)(SPRITE_SIZE - 1)) * 2.0F - 1.0F;
            float best = 99.0F;
            for (int k = 0; k < 6; k++) {
               double ang = k * (Math.PI / 3.0);
               float ca = (float)Math.cos(ang);
               float sa = (float)Math.sin(ang);
               float rx = nx * ca + ny * sa;
               float ry = -nx * sa + ny * ca;
               float arm = sdSeg(rx, ry, 0.0F, 0.0F, 0.85F, 0.0F) - 0.045F;
               float b1 = sdSeg(rx, ry, 0.45F, 0.0F, 0.66F, 0.22F) - 0.032F;
               float b2 = sdSeg(rx, ry, 0.45F, 0.0F, 0.66F, -0.22F) - 0.032F;
               best = Math.min(best, Math.min(arm, Math.min(b1, b2)));
            }
            float core = (float)Math.sqrt(nx * nx + ny * ny) - 0.14F;
            best = Math.min(best, core);
            float glow = (1.0F - smoothstep(0.0F, 0.22F, best)) * 0.42F;
            float line = 1.0F - smoothstep(-0.02F, 0.04F, best);
            float a = Mth.clamp(glow + line * 0.88F, 0.0F, 1.0F);
            img.setPixel(x, y, pack(a, 225 + line * 30, 245 + line * 10, 255));
         }
      }
      return img;
   }

   private static NativeImage buildBubbleImage() {
      NativeImage img = new NativeImage(SPRITE_SIZE, SPRITE_SIZE, false);
      for (int y = 0; y < SPRITE_SIZE; y++) {
         float ny = 1.0F - (y / (float)(SPRITE_SIZE - 1)) * 2.0F;
         for (int x = 0; x < SPRITE_SIZE; x++) {
            float nx = (x / (float)(SPRITE_SIZE - 1)) * 2.0F - 1.0F;
            float d = (float)Math.sqrt(nx * nx + ny * ny) - 0.72F;
            float inside = 1.0F - smoothstep(-0.05F, 0.05F, d);
            float ring = 1.0F - smoothstep(0.0F, 0.12F, Math.abs(d + 0.04F));
            float spec = 1.0F - smoothstep(-0.03F, 0.07F, (float)Math.sqrt((nx + 0.26F) * (nx + 0.26F) + (ny - 0.28F) * (ny - 0.28F)) - 0.14F);
            float a = Mth.clamp(inside * 0.14F + ring * 0.72F + spec * 0.82F, 0.0F, 1.0F);
            img.setPixel(x, y, pack(a, 200 + spec * 55, 240 + spec * 15, 255));
         }
      }
      return img;
   }

   private static float sdSeg(float px, float py, float ax, float ay, float bx, float by) {
      float pax = px - ax, pay = py - ay;
      float bax = bx - ax, bay = by - ay;
      float h = Mth.clamp((pax * bax + pay * bay) / Math.max(1.0E-6F, bax * bax + bay * bay), 0.0F, 1.0F);
      float dx = pax - bax * h;
      float dy = pay - bay * h;
      return (float)Math.sqrt(dx * dx + dy * dy);
   }

   private static float smoothstep(float e0, float e1, float x) {
      float t = Mth.clamp((x - e0) / Math.max(1.0E-5F, e1 - e0), 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   private static int pack(float a, float r, float g, float b) {
      return (Mth.clamp(Math.round(a * 255.0F), 0, 255) << 24)
         | (Mth.clamp(Math.round(r), 0, 255) << 16)
         | (Mth.clamp(Math.round(g), 0, 255) << 8)
         | Mth.clamp(Math.round(b), 0, 255);
   }

   private static final class Drop {
      float x, y, vy, size, wobble, alpha;
      Drop(float x, float y, float vy, float size, float wobble, float alpha) {
         this.x = x; this.y = y; this.vy = vy; this.size = size; this.wobble = wobble; this.alpha = alpha;
      }
   }

   private record Frost(float x, float y, float size, float phase) {
   }

   private static final class Bubble {
      float x, y, vy, size, phase;
      Bubble(float x, float y, float vy, float size, float phase) {
         this.x = x; this.y = y; this.vy = vy; this.size = size; this.phase = phase;
      }
   }
}
