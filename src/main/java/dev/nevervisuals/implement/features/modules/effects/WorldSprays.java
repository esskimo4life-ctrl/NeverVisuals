package dev.nevervisuals.implement.features.modules.effects;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.api.event.events.world.PlayerLeaveWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BindSetting;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.features.modules.hud.SessionAchievements;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 3D world graffiti / sprays placed on any block face with a 6-sector radial wheel (default: G).
 * Includes 6 anti-aliased SDF artworks + 6 bundled meme cat stickers.
 */
public class WorldSprays extends Module {
   public static final String[] ALL_SPRAYS = {
      "Never Logo", "GG Neon", "EZ Crown", "Череп", "Сердце", "Огонь",
      "Котокрол", "Серость", "Куки", "Рыжий", "Тилкайо", "Глупенький"
   };

   public static final int WHEEL_SLOTS = 6;
   private static final int TEX_SIZE = 128;
   private static final int MIST_SIZE = 32;
   private static final int MIST_COUNT = 14;
   private static final double PLACE_RANGE = 12.0;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final File WHEEL_FILE = new File("./NeverVisuals/files/spray_wheel.json");

   private static final Map<String, Identifier> CAT_TEXTURES = Map.of(
      "Котокрол", Identifier.fromNamespaceAndPath("nevervisuals", "textures/sprays/cat_lop.png"),
      "Серость", Identifier.fromNamespaceAndPath("nevervisuals", "textures/sprays/cat_british.png"),
      "Куки", Identifier.fromNamespaceAndPath("nevervisuals", "textures/sprays/cat_calico.png"),
      "Рыжий", Identifier.fromNamespaceAndPath("nevervisuals", "textures/sprays/cat_ginger.png"),
      "Тилкайо", Identifier.fromNamespaceAndPath("nevervisuals", "textures/sprays/cat_serval.png"),
      "Глупенький", Identifier.fromNamespaceAndPath("nevervisuals", "textures/sprays/cat_shock.png")
   );

   public final BindSetting sprayKey = new BindSetting("Клавиша спрея", "Открывает колесо граффити или сразу наносит спрей")
      .setKey(71); // GLFW_KEY_G

   public final SelectSetting keyMode = new SelectSetting("Режим клавиши", "Открывать 6-секционное колесо или сразу распылять")
      .value("Колесо", "Сразу спрей")
      .selected("Колесо");

   public final SelectSetting style = new SelectSetting("Стиль спрея", "Выбранное граффити для быстрого режима")
      .value(ALL_SPRAYS)
      .selected("Never Logo");

   public final ValueSetting size = new ValueSetting("Размер", "Размер граффити в блоках")
      .setValue(1.3F)
      .range(0.5F, 3.5F);

   public final ValueSetting lifetime = new ValueSetting("Время жизни", "Через сколько секунд спрей исчезнет")
      .setValue(45.0F)
      .range(5.0F, 180.0F);

   public final ValueSetting opacity = new ValueSetting("Прозрачность", "Плотность краски спрея")
      .setValue(0.95F)
      .range(0.25F, 1.0F);

   public final ValueSetting maxSprays = new ValueSetting("Макс. спреев", "Максимум одновременных спреев в мире")
      .setValue(16.0F)
      .range(4.0F, 40.0F)
      .setInteger(true);

   public final BooleanSetting useThemeColor = new BooleanSetting("Цвет темы", "Тонировать векторные спреи акцентом NeverVisuals")
      .setValue(true);

   public final BooleanSetting playSound = new BooleanSetting("Звук баллончика", "Воспроизводить звук распыления")
      .setValue(true);

   public final BooleanSetting sprayMist = new BooleanSetting("Облако краски", "Анимированная дымка при нанесении спрея")
      .setValue(true);

   private final List<Spray> sprays = new ArrayList<>();
   private final Map<String, Identifier> builtInTextures = new HashMap<>();
   private final String[] wheelSlots = new String[WHEEL_SLOTS];
   private boolean wheelLoaded = false;
   private Identifier mistTexture;
   private final Random rng = new Random();

   public static WorldSprays getInstance() {
      return Instance.get(WorldSprays.class);
   }

   public WorldSprays() {
      super("WorldSprays", ModuleCategory.EFFECTS);
      ButtonSetting openWheelBtn = new ButtonSetting("Открыть колесо", "Открывает радиальное колесо на 6 секций")
         .onClick(() -> {
            if (mc.player != null) {
               mc.setScreen(new SprayWheelScreen(this, this.sprayKey.getKey()));
            }
         });
      ButtonSetting clearBtn = new ButtonSetting("Очистить спреи", "Удаляет все нанесённые спреи в мире")
         .onClick(this.sprays::clear);
      this.setup(
         this.sprayKey,
         this.keyMode,
         this.style,
         this.size,
         this.lifetime,
         this.opacity,
         this.maxSprays,
         this.useThemeColor,
         this.playSound,
         this.sprayMist,
         openWheelBtn,
         clearBtn
      );
   }

   @Override
   public void deactivate() {
      this.sprays.clear();
      super.deactivate();
   }

   @EventHandler
   public void onWorldJoin(PlayerJoinWorldEvent e) {
      this.sprays.clear();
   }

   @EventHandler
   public void onWorldLeave(PlayerLeaveWorldEvent e) {
      this.sprays.clear();
   }

   @EventHandler
   public void onKey(KeyEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.level == null) {
         return;
      }
      int key = this.sprayKey.getKey();
      if (key == -1) {
         return;
      }
      if (event.isKeyDown(key) && mc.screen == null) {
         if (this.keyMode.isSelected("Колесо")) {
            mc.setScreen(new SprayWheelScreen(this, key));
         } else {
            this.placeSprayByName(this.style.getSelected());
         }
      } else if (event.isKeyReleased(key, false) && mc.screen instanceof SprayWheelScreen wheel) {
         wheel.onTriggerKeyReleased();
      }
   }

   public String[] getAllSprayNames() {
      return ALL_SPRAYS;
   }

   public String getWheelSlot(int index) {
      this.ensureWheelLoaded();
      if (index < 0 || index >= WHEEL_SLOTS) {
         return null;
      }
      return this.wheelSlots[index];
   }

   public void setWheelSlot(int index, String name) {
      this.ensureWheelLoaded();
      if (index < 0 || index >= WHEEL_SLOTS) {
         return;
      }
      if (name != null && !isValidSpray(name)) {
         name = null;
      }
      this.wheelSlots[index] = name;
      if (name != null) {
         this.style.setSelected(name);
      }
      this.saveWheelConfig();
   }

   private static boolean isValidSpray(String name) {
      for (String s : ALL_SPRAYS) {
         if (s.equals(name)) {
            return true;
         }
      }
      return false;
   }

   private void ensureWheelLoaded() {
      if (this.wheelLoaded) {
         return;
      }
      this.wheelLoaded = true;
      // Default 6-slot layout: 4 pre-filled + 2 empty "+" slots ready for user customization
      this.wheelSlots[0] = "Never Logo";
      this.wheelSlots[1] = "Котокрол";
      this.wheelSlots[2] = "Рыжий";
      this.wheelSlots[3] = "Глупенький";
      this.wheelSlots[4] = null;
      this.wheelSlots[5] = null;

      if (!WHEEL_FILE.exists()) {
         return;
      }
      try (FileReader reader = new FileReader(WHEEL_FILE, StandardCharsets.UTF_8)) {
         Type type = new TypeToken<List<String>>() {}.getType();
         List<String> loaded = GSON.fromJson(reader, type);
         if (loaded != null) {
            for (int i = 0; i < WHEEL_SLOTS; i++) {
               if (i < loaded.size()) {
                  String v = loaded.get(i);
                  this.wheelSlots[i] = (v != null && isValidSpray(v)) ? v : null;
               } else {
                  this.wheelSlots[i] = null;
               }
            }
         }
      } catch (Throwable ignored) {
      }
   }

   private void saveWheelConfig() {
      try {
         File parent = WHEEL_FILE.getParentFile();
         if (parent != null && !parent.exists()) {
            //noinspection ResultOfMethodCallIgnored
            parent.mkdirs();
         }
         List<String> list = new ArrayList<>(WHEEL_SLOTS);
         for (String s : this.wheelSlots) {
            list.add(s);
         }
         try (FileWriter writer = new FileWriter(WHEEL_FILE, StandardCharsets.UTF_8)) {
            GSON.toJson(list, writer);
         }
      } catch (Throwable ignored) {
      }
   }

   public void placeSprayByName(String selected) {
      if (mc.player == null || mc.level == null || selected == null || selected.isEmpty()) {
         return;
      }
      Vec3 start = mc.player.getEyePosition(1.0F);
      Vec3 look = mc.player.getViewVector(1.0F);
      Vec3 end = start.add(look.scale(PLACE_RANGE));
      BlockHitResult hit = mc.level.clip(new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
      if (hit.getType() != HitResult.Type.BLOCK) {
         return;
      }

      Direction dir = hit.getDirection();
      Vec3 normal = Vec3.atLowerCornerOf(dir.getUnitVec3i());
      Vec3 up;
      if (dir.getAxis().isVertical()) {
         Vec3 lookXZ = new Vec3(look.x, 0.0, look.z);
         if (lookXZ.lengthSqr() < 1.0E-4) {
            lookXZ = new Vec3(0.0, 0.0, -1.0);
         } else {
            lookXZ = lookXZ.normalize();
         }
         up = dir == Direction.UP ? lookXZ : lookXZ.scale(-1.0);
      } else {
         up = new Vec3(0.0, 1.0, 0.0);
      }
      // Right-handed basis guarantees upright, non-mirrored text and stickers on every wall, floor & ceiling
      Vec3 right = up.cross(normal).normalize();

      Identifier tex = this.resolveTexture(selected);
      int tint = this.resolveTint(selected);
      Vec3 pos = hit.getLocation().add(normal.scale(0.016));

      MistPuff[] puffs = new MistPuff[MIST_COUNT];
      for (int i = 0; i < MIST_COUNT; i++) {
         float ang = (float)(i * (Math.PI * 2.0 / MIST_COUNT) + (this.rng.nextFloat() - 0.5F) * 0.45);
         float spd = 0.55F + this.rng.nextFloat() * 0.95F;
         float lift = 0.16F + this.rng.nextFloat() * 0.34F;
         float sz = 0.16F + this.rng.nextFloat() * 0.24F;
         puffs[i] = new MistPuff((float)Math.cos(ang) * spd, (float)Math.sin(ang) * spd, lift, sz);
      }

      int maxCount = Math.max(1, this.maxSprays.getInt());
      while (this.sprays.size() >= maxCount) {
         this.sprays.removeFirst();
      }
      this.sprays.add(new Spray(pos, right, up, normal, tex, this.size.getValue(), this.lifetime.getValue(), tint, System.currentTimeMillis(), puffs));

      if (this.playSound.isValue()) {
         mc.level.playLocalSound(pos.x, pos.y, pos.z, SoundEvents.BREEZE_WHIRL, SoundSource.PLAYERS, 0.42F, 1.85F, false);
      }

      SessionAchievements.onSprayPlaced();
   }

   private int resolveTint(String selected) {
      // Never theme-tint photo cat stickers so their natural meme colors stay crisp!
      if (CAT_TEXTURES.containsKey(selected)) {
         return 0xFFFFFFFF;
      }
      if ("Never Logo".equals(selected)) {
         return this.useThemeColor.isValue() ? ColorUtil.overCol(0xFFFFFFFF, ColorUtil.getClientColor(), 0.28F) : 0xFFFFFFFF;
      }
      if (this.useThemeColor.isValue()) {
         return ColorUtil.overCol(0xFFFFFFFF, ColorUtil.getClientColor(), 0.42F);
      }
      return 0xFFFFFFFF;
   }

   public Identifier resolveTexture(String selected) {
      if (selected == null || "Never Logo".equals(selected)) {
         return UiIcons.NEVER_LOGO;
      }
      Identifier catTex = CAT_TEXTURES.get(selected);
      if (catTex != null) {
         return catTex;
      }
      Identifier cached = this.builtInTextures.get(selected);
      if (cached != null) {
         return cached;
      }
      NativeImage img = generateArtwork(selected);
      String key = switch (selected) {
         case "GG Neon" -> "gg_neon";
         case "EZ Crown" -> "ez_crown";
         case "Череп" -> "skull";
         case "Сердце" -> "heart";
         case "Огонь" -> "fire";
         default -> "gg_neon";
      };
      String label = "nevervisuals_spray_" + key;
      DynamicTexture dyn = new DynamicTexture(() -> label, img);
      Identifier id = Identifier.fromNamespaceAndPath("nevervisuals", "sprays/" + key);
      mc.getTextureManager().register(id, dyn);
      this.builtInTextures.put(selected, id);
      return id;
   }

   private Identifier ensureMistTexture() {
      if (this.mistTexture != null) {
         return this.mistTexture;
      }
      NativeImage img = new NativeImage(MIST_SIZE, MIST_SIZE, false);
      float c = (MIST_SIZE - 1) * 0.5F;
      for (int y = 0; y < MIST_SIZE; y++) {
         for (int x = 0; x < MIST_SIZE; x++) {
            float dx = (x - c) / c;
            float dy = (y - c) / c;
            float d = (float)Math.sqrt(dx * dx + dy * dy);
            float a = Mth.clamp(1.0F - d, 0.0F, 1.0F);
            a = a * a * (3.0F - 2.0F * a);
            img.setPixel(x, y, packArgb(a, 255, 255, 255));
         }
      }
      DynamicTexture dyn = new DynamicTexture(() -> "nevervisuals_spray_mist", img);
      Identifier id = Identifier.fromNamespaceAndPath("nevervisuals", "sprays/mist");
      mc.getTextureManager().register(id, dyn);
      this.mistTexture = id;
      return id;
   }

   public void submitWorld(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos) {
      if (!this.isEnabled() || this.sprays.isEmpty() || mc.level == null) {
         return;
      }
      long now = System.currentTimeMillis();
      float baseAlpha = this.opacity.getValue();
      boolean drawMist = this.sprayMist.isValue();
      Identifier mistTex = drawMist ? this.ensureMistTexture() : null;
      int fullBright = LightTexture.FULL_BRIGHT;
      int noOverlay = OverlayTexture.NO_OVERLAY;

      Iterator<Spray> it = this.sprays.iterator();
      while (it.hasNext()) {
         Spray s = it.next();
         float ageSec = (now - s.createdMs) / 1000.0F;
         if (ageSec >= s.lifetimeSec) {
            it.remove();
            continue;
         }

         float popT = Mth.clamp(ageSec / 0.22F, 0.0F, 1.0F);
         float popScale = 0.2F + 0.8F * easeOutBack(popT);
         float fadeIn = smoothstep(0.0F, 0.08F, ageSec);
         float fadeOut = 1.0F - smoothstep(Math.max(0.1F, s.lifetimeSec - 1.5F), s.lifetimeSec, ageSec);
         float alpha = Mth.clamp(baseAlpha * fadeIn * fadeOut, 0.0F, 1.0F);
         if (alpha <= 0.01F) {
            continue;
         }

         final float half = (s.size * 0.5F) * popScale;
         final float cx = (float)(s.pos.x - camPos.x);
         final float cy = (float)(s.pos.y - camPos.y);
         final float cz = (float)(s.pos.z - camPos.z);
         final float rx = (float)s.right.x;
         final float ry = (float)s.right.y;
         final float rz = (float)s.right.z;
         final float ux = (float)s.up.x;
         final float uy = (float)s.up.y;
         final float uz = (float)s.up.z;
         final float nx = (float)s.normal.x;
         final float ny = (float)s.normal.y;
         final float nz = (float)s.normal.z;
         final int col = ColorUtil.multAlpha(s.tint, alpha);

         collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(s.texture), (pose, vc) -> {
            Matrix4f m = pose.pose();
            emitQuad(vc, pose, m, cx, cy, cz, rx, ry, rz, ux, uy, uz, nx, ny, nz, half, col, noOverlay, fullBright);
         });

         if (drawMist && mistTex != null && ageSec < 0.78F) {
            final float mt = Mth.clamp(ageSec / 0.78F, 0.0F, 1.0F);
            final float ease = 1.0F - (1.0F - mt) * (1.0F - mt);
            final float mAlpha = (1.0F - mt) * (1.0F - mt) * 0.58F;
            final int mCol = ColorUtil.multAlpha(ColorUtil.overCol(s.tint, 0xFFFFFFFF, 0.25F), mAlpha);
            final MistPuff[] puffs = s.puffs;
            final float spread = s.size * 0.42F * ease;
            final float liftScale = ease * 0.48F;
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(mistTex), (pose, vc) -> {
               Matrix4f m = pose.pose();
               for (MistPuff p : puffs) {
                  float pcx = cx + rx * (p.vx * spread) + ux * (p.vy * spread) + nx * (0.04F + p.lift * liftScale);
                  float pcy = cy + ry * (p.vx * spread) + uy * (p.vy * spread) + ny * (0.04F + p.lift * liftScale);
                  float pcz = cz + rz * (p.vx * spread) + uz * (p.vy * spread) + nz * (0.04F + p.lift * liftScale);
                  float ph = p.size * (0.7F + 0.9F * ease);
                  emitQuad(vc, pose, m, pcx, pcy, pcz, rx, ry, rz, ux, uy, uz, nx, ny, nz, ph, mCol, noOverlay, fullBright);
               }
            });
         }
      }
   }

   private static void emitQuad(
      VertexConsumer vc,
      PoseStack.Pose pose,
      Matrix4f m,
      float cx,
      float cy,
      float cz,
      float rx,
      float ry,
      float rz,
      float ux,
      float uy,
      float uz,
      float nx,
      float ny,
      float nz,
      float half,
      int col,
      int overlay,
      int light
   ) {
      vc.addVertex(m, cx - rx * half - ux * half, cy - ry * half - uy * half, cz - rz * half - uz * half)
         .setColor(col).setUv(0.0F, 1.0F).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
      vc.addVertex(m, cx + rx * half - ux * half, cy + ry * half - uy * half, cz + rz * half - uz * half)
         .setColor(col).setUv(1.0F, 1.0F).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
      vc.addVertex(m, cx + rx * half + ux * half, cy + ry * half + uy * half, cz + rz * half + uz * half)
         .setColor(col).setUv(1.0F, 0.0F).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
      vc.addVertex(m, cx - rx * half + ux * half, cy - ry * half + uy * half, cz - rz * half + uz * half)
         .setColor(col).setUv(0.0F, 0.0F).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
   }

   // ==================== Pure-Java 128x128 Anti-Aliased SDF Artworks ====================

   private static NativeImage generateArtwork(String style) {
      NativeImage img = new NativeImage(TEX_SIZE, TEX_SIZE, false);
      Random r = new Random(style.hashCode() ^ 0x51A7BEEFL);
      float[][] splatters = new float[18][3];
      for (int i = 0; i < splatters.length; i++) {
         float ang = (float)(r.nextFloat() * Math.PI * 2.0);
         float dist = 0.62F + r.nextFloat() * 0.28F;
         splatters[i][0] = (float)Math.cos(ang) * dist;
         splatters[i][1] = (float)Math.sin(ang) * dist;
         splatters[i][2] = 0.018F + r.nextFloat() * 0.042F;
      }

      for (int py = 0; py < TEX_SIZE; py++) {
         float ny = 1.0F - (py / (float)(TEX_SIZE - 1)) * 2.0F;
         for (int px = 0; px < TEX_SIZE; px++) {
            float nx = (px / (float)(TEX_SIZE - 1)) * 2.0F - 1.0F;
            int argb = switch (style) {
               case "GG Neon" -> sampleGGNeon(nx, ny, splatters);
               case "EZ Crown" -> sampleEZCrown(nx, ny, splatters);
               case "Череп" -> sampleSkull(nx, ny, splatters);
               case "Сердце" -> sampleHeart(nx, ny, splatters);
               case "Огонь" -> sampleFlame(nx, ny, splatters);
               default -> sampleGGNeon(nx, ny, splatters);
            };
            img.setPixel(px, py, argb);
         }
      }
      return img;
   }

   private static int sampleGGNeon(float x, float y, float[][] splats) {
      float[] dst = new float[4];

      float splatD = minSplatDist(x, y, splats);
      if (splatD < 0.01F) {
         float a = aa(splatD, 0.015F) * 0.85F;
         float mix = Mth.clamp((x + 1.0F) * 0.5F, 0.0F, 1.0F);
         blendOver(dst, lerpColor(0xFF00E5FF, 0xFFFF2E97, mix), a);
      }

      float badge = sdRoundedBox(x, y, 0.72F, 0.52F, 0.22F);
      float bgA = aa(badge, 0.025F) * 0.88F;
      float ringA = (1.0F - smoothstep(0.0F, 0.055F, Math.abs(badge + 0.03F))) * 0.96F;
      float glowA = (1.0F - smoothstep(0.0F, 0.16F, Math.abs(badge + 0.02F))) * 0.48F;
      float t = Mth.clamp((x + 0.75F) / 1.5F, 0.0F, 1.0F);
      int neonCol = lerpColor(0xFF00F0FF, 0xFFFF3CAC, t);

      blendOver(dst, neonCol, glowA);
      blendOver(dst, lerpColor(0xFF0E1019, 0xFF1A142C, 0.5F - y * 0.5F), bgA);
      blendOver(dst, neonCol, ringA);

      float g1 = sdGlyphG(x + 0.30F, y);
      float g2 = sdGlyphG(x - 0.30F, y);
      float gd = Math.min(g1, g2);
      blendOver(dst, neonCol, (1.0F - smoothstep(0.0F, 0.095F, gd)) * 0.65F);
      blendOver(dst, 0xFF080A12, aa(gd - 0.022F, 0.018F) * 0.92F);
      blendOver(dst, lerpColor(0xFFFFFFFF, neonCol, 0.28F), aa(gd, 0.016F));

      float shine = sdSegment(x, y, -0.45F, 0.39F, 0.45F, 0.39F) - 0.014F;
      blendOver(dst, 0xFFFFFFFF, aa(shine, 0.014F) * 0.55F);

      return packFloat(dst);
   }

   private static int sampleEZCrown(float x, float y, float[][] splats) {
      float[] dst = new float[4];

      float splatD = minSplatDist(x, y, splats);
      if (splatD < 0.01F) {
         blendOver(dst, 0xFFFFD166, aa(splatD, 0.015F) * 0.85F);
      }

      float shield = sdCircle(x, y + 0.02F, 0.74F);
      blendOver(dst, 0xFFFFB703, (1.0F - smoothstep(0.0F, 0.16F, Math.abs(shield))) * 0.38F);
      blendOver(dst, 0xFF101018, aa(shield, 0.02F) * 0.84F);
      blendOver(dst, lerpColor(0xFFFFD166, 0xFFFB8500, 0.5F - y * 0.5F), (1.0F - smoothstep(0.0F, 0.036F, Math.abs(shield + 0.03F))));

      float cy = y - 0.22F;
      float crownBase = sdRoundedBox(x, cy + 0.09F, 0.42F, 0.08F, 0.035F);
      float pLeft = sdTriangle(x, cy, -0.42F, -0.02F, -0.14F, -0.02F, -0.34F, 0.30F);
      float pMid = sdTriangle(x, cy, -0.19F, -0.02F, 0.19F, -0.02F, 0.0F, 0.36F);
      float pRight = sdTriangle(x, cy, 0.14F, -0.02F, 0.42F, -0.02F, 0.34F, 0.30F);
      float crown = Math.min(Math.min(crownBase, pLeft), Math.min(pMid, pRight));
      int goldCol = lerpColor(0xFFFFF3B0, 0xFFF59E0B, Mth.clamp((0.35F - cy) * 1.9F, 0.0F, 1.0F));
      blendOver(dst, 0xFFFFC107, (1.0F - smoothstep(0.0F, 0.08F, crown)) * 0.45F);
      blendOver(dst, 0xFF1C1304, aa(crown - 0.022F, 0.015F));
      blendOver(dst, goldCol, aa(crown, 0.015F));

      blendOver(dst, 0xFFFF2E63, aa(sdCircle(x, cy + 0.08F, 0.048F), 0.012F));
      blendOver(dst, 0xFF00E5FF, aa(sdCircle(x + 0.23F, cy + 0.08F, 0.036F), 0.012F));
      blendOver(dst, 0xFF00E5FF, aa(sdCircle(x - 0.23F, cy + 0.08F, 0.036F), 0.012F));
      blendOver(dst, 0xFFFFFFFF, aa(sdCircle(x, cy - 0.36F, 0.042F), 0.012F));
      blendOver(dst, 0xFFFFFFFF, aa(sdCircle(x + 0.34F, cy - 0.30F, 0.034F), 0.012F));
      blendOver(dst, 0xFFFFFFFF, aa(sdCircle(x - 0.34F, cy - 0.30F, 0.034F), 0.012F));

      float eGlyph = sdGlyphE(x + 0.26F, y + 0.28F);
      float zGlyph = sdGlyphZ(x - 0.24F, y + 0.28F);
      float ez = Math.min(eGlyph, zGlyph);
      blendOver(dst, 0xFFFFD166, (1.0F - smoothstep(0.0F, 0.08F, ez)) * 0.52F);
      blendOver(dst, 0xFF080A12, aa(ez - 0.022F, 0.015F));
      blendOver(dst, lerpColor(0xFFFFFFFF, 0xFFFFD166, 0.3F), aa(ez, 0.015F));

      return packFloat(dst);
   }

   private static int sampleSkull(float x, float y, float[][] splats) {
      float[] dst = new float[4];

      float splatD = minSplatDist(x, y, splats);
      if (splatD < 0.01F) {
         blendOver(dst, 0xFFA855F7, aa(splatD, 0.015F) * 0.85F);
      }

      float head = sdCircle(x, y - 0.14F, 0.52F);
      float jaw = sdRoundedBox(x, y + 0.36F, 0.30F, 0.22F, 0.09F);
      float skull = Math.min(head, jaw);

      float d1 = sdCapsule(x, y, -0.18F, -0.52F, -0.18F, -0.78F, 0.038F);
      float d2 = sdCapsule(x, y, 0.05F, -0.52F, 0.05F, -0.88F, 0.044F);
      float d3 = sdCapsule(x, y, 0.24F, -0.50F, 0.24F, -0.70F, 0.032F);
      float drips = Math.min(d1, Math.min(d2, d3));

      blendOver(dst, 0xFFA855F7, (1.0F - smoothstep(0.0F, 0.16F, skull)) * 0.6F);
      blendOver(dst, 0xFF140D22, aa(Math.min(skull - 0.045F, drips - 0.025F), 0.02F));

      int bone = lerpColor(0xFFF8FAFC, 0xFFCBD5E1, Mth.clamp((0.4F - y) * 0.72F, 0.0F, 1.0F));
      blendOver(dst, lerpColor(0xFFA855F7, 0xFFEC4899, (x + 0.5F) * 0.8F), aa(drips, 0.016F));
      blendOver(dst, bone, aa(skull, 0.018F));

      float exL = x + 0.21F;
      float eyL = y - 0.05F;
      float exR = x - 0.21F;
      float eyR = y - 0.05F;
      float eyeL = sdEllipse(exL * 0.96F + eyL * 0.24F, -exL * 0.24F + eyL * 0.96F, 0.145F, 0.165F);
      float eyeR = sdEllipse(exR * 0.96F - eyR * 0.24F, exR * 0.24F + eyR * 0.96F, 0.145F, 0.165F);
      float eyes = Math.min(eyeL, eyeR);
      blendOver(dst, 0xFF110D1C, aa(eyes, 0.016F));
      blendOver(dst, 0xFFEC4899, aa(sdCircle(x + 0.20F, y - 0.05F, 0.062F), 0.025F) * 0.92F);
      blendOver(dst, 0xFF00F0FF, aa(sdCircle(x - 0.20F, y - 0.05F, 0.062F), 0.025F) * 0.92F);

      float nose = sdTriangle(x, y, -0.07F, -0.24F, 0.07F, -0.24F, 0.0F, -0.07F);
      blendOver(dst, 0xFF110D1C, aa(nose, 0.015F));

      float t1 = sdRoundedBox(x + 0.14F, y + 0.44F, 0.024F, 0.10F, 0.012F);
      float t2 = sdRoundedBox(x, y + 0.44F, 0.024F, 0.11F, 0.012F);
      float t3 = sdRoundedBox(x - 0.14F, y + 0.44F, 0.024F, 0.10F, 0.012F);
      blendOver(dst, 0xFF110D1C, aa(Math.min(t1, Math.min(t2, t3)), 0.012F));

      return packFloat(dst);
   }

   private static int sampleHeart(float x, float y, float[][] splats) {
      float[] dst = new float[4];

      float splatD = minSplatDist(x, y, splats);
      if (splatD < 0.01F) {
         blendOver(dst, 0xFFFF3B7F, aa(splatD, 0.015F) * 0.85F);
      }

      float d = sdHeart(x * 0.82F, (y + 0.56F) * 0.82F);
      float drip = sdCapsule(x, y, 0.02F, -0.45F, 0.02F, -0.82F, 0.045F);
      float full = Math.min(d, drip);

      blendOver(dst, 0xFFFF2E97, (1.0F - smoothstep(0.0F, 0.18F, d)) * 0.65F);
      blendOver(dst, 0xFF1D0712, aa(full - 0.04F, 0.018F));
      int col = lerpColor(0xFFFF6BA9, 0xFFE11D48, Mth.clamp((0.45F - y) * 0.78F, 0.0F, 1.0F));
      blendOver(dst, col, aa(full, 0.018F));

      float spec = sdEllipse((x + 0.25F) * 0.85F - (y - 0.24F) * 0.52F, (x + 0.25F) * 0.52F + (y - 0.24F) * 0.85F, 0.14F, 0.07F);
      blendOver(dst, 0xFFFFFFFF, aa(spec, 0.02F) * 0.75F);
      blendOver(dst, 0xFFFFFFFF, aa(sdCircle(x + 0.10F, y - 0.36F, 0.036F), 0.014F) * 0.7F);

      return packFloat(dst);
   }

   private static int sampleFlame(float x, float y, float[][] splats) {
      float[] dst = new float[4];

      float splatD = minSplatDist(x, y, splats);
      if (splatD < 0.01F) {
         blendOver(dst, 0xFFFF6B00, aa(splatD, 0.015F) * 0.85F);
      }

      float wave = (float)Math.sin(y * 3.4F) * 0.09F;
      float wx = x - wave * Mth.clamp((y + 0.6F) * 0.7F, 0.0F, 1.0F);
      float outer = sdFlame(wx, y, 0.56F, 1.38F);
      float mid = sdFlame(wx * 1.15F, y + 0.09F, 0.41F, 1.05F);
      float core = sdFlame(wx * 1.35F, y + 0.20F, 0.26F, 0.72F);

      blendOver(dst, 0xFFFF2E63, (1.0F - smoothstep(0.0F, 0.22F, outer)) * 0.6F);
      blendOver(dst, 0xFF1A080C, aa(outer - 0.04F, 0.018F));
      blendOver(dst, lerpColor(0xFFEF4444, 0xFFFF7A00, Mth.clamp((0.4F - y) * 0.7F, 0.0F, 1.0F)), aa(outer, 0.018F));
      blendOver(dst, 0xFFFFB703, aa(mid, 0.022F));
      blendOver(dst, 0xFFFFF8C9, aa(core, 0.024F));

      blendOver(dst, 0xFFFFD166, aa(sdCircle(x - 0.34F, y - 0.56F, 0.042F), 0.016F));
      blendOver(dst, 0xFFFF7A00, aa(sdCircle(x + 0.38F, y - 0.42F, 0.036F), 0.016F));
      blendOver(dst, 0xFFFFFFFF, aa(sdCircle(x + 0.08F, y - 0.76F, 0.032F), 0.016F));

      return packFloat(dst);
   }

   private static float sdCircle(float x, float y, float r) {
      return (float)Math.sqrt(x * x + y * y) - r;
   }

   private static float sdEllipse(float x, float y, float rx, float ry) {
      float nx = x / rx;
      float ny = y / ry;
      return ((float)Math.sqrt(nx * nx + ny * ny) - 1.0F) * Math.min(rx, ry);
   }

   private static float sdRoundedBox(float x, float y, float bx, float by, float r) {
      float qx = Math.abs(x) - bx + r;
      float qy = Math.abs(y) - by + r;
      float out = (float)Math.sqrt(Math.max(qx, 0.0F) * Math.max(qx, 0.0F) + Math.max(qy, 0.0F) * Math.max(qy, 0.0F));
      float in = Math.min(Math.max(qx, qy), 0.0F);
      return out + in - r;
   }

   private static float sdSegment(float px, float py, float ax, float ay, float bx, float by) {
      float pax = px - ax, pay = py - ay;
      float bax = bx - ax, bay = by - ay;
      float h = Mth.clamp((pax * bax + pay * bay) / Math.max(1.0E-6F, bax * bax + bay * bay), 0.0F, 1.0F);
      float dx = pax - bax * h;
      float dy = pay - bay * h;
      return (float)Math.sqrt(dx * dx + dy * dy);
   }

   private static float sdCapsule(float px, float py, float ax, float ay, float bx, float by, float r) {
      return sdSegment(px, py, ax, ay, bx, by) - r;
   }

   private static float sdTriangle(float px, float py, float ax, float ay, float bx, float by, float cx, float cy) {
      float e0x = bx - ax, e0y = by - ay;
      float e1x = cx - bx, e1y = cy - by;
      float e2x = ax - cx, e2y = ay - cy;
      float v0x = px - ax, v0y = py - ay;
      float v1x = px - bx, v1y = py - by;
      float v2x = px - cx, v2y = py - cy;

      float d0 = sdSegment(px, py, ax, ay, bx, by);
      float d1 = sdSegment(px, py, bx, by, cx, cy);
      float d2 = sdSegment(px, py, cx, cy, ax, ay);
      float d = Math.min(d0, Math.min(d1, d2));

      float c0 = e0x * v0y - e0y * v0x;
      float c1 = e1x * v1y - e1y * v1x;
      float c2 = e2x * v2y - e2y * v2x;
      boolean inside = (c0 >= 0 && c1 >= 0 && c2 >= 0) || (c0 <= 0 && c1 <= 0 && c2 <= 0);
      return inside ? -d : d;
   }

   private static float sdHeart(float x, float y) {
      float ax = Math.abs(x);
      if (y + ax > 1.0F) {
         float dx = ax - 0.25F;
         float dy = y - 0.75F;
         return (float)Math.sqrt(dx * dx + dy * dy) - 0.3535534F;
      }
      float d1 = ax * ax + (y - 1.0F) * (y - 1.0F);
      float m = Math.max(ax + y, 0.0F) * 0.5F;
      float d2 = (ax - m) * (ax - m) + (y - m) * (y - m);
      return (float)Math.sqrt(Math.min(d1, d2)) * Math.signum(ax - y);
   }

   private static float sdFlame(float x, float y, float width, float height) {
      float ny = (y + height * 0.45F) / height;
      if (ny < 0.0F) {
         return sdEllipse(x, y + height * 0.45F, width, width * 0.65F);
      }
      float profile = Math.max(0.0F, 1.0F - ny);
      float r = width * (float)Math.pow(profile, 0.72) * (float)Math.sin(Math.min(1.0F, ny * 1.4F + 0.35F) * Math.PI * 0.5);
      if (ny > 1.0F) {
         return (float)Math.sqrt(x * x + (y - height * 0.55F) * (y - height * 0.55F));
      }
      return Math.abs(x) - r;
   }

   private static float sdGlyphG(float x, float y) {
      float top = sdSegment(x, y, -0.15F, 0.22F, 0.16F, 0.22F);
      float left = sdSegment(x, y, -0.16F, 0.21F, -0.16F, -0.21F);
      float bot = sdSegment(x, y, -0.15F, -0.22F, 0.16F, -0.22F);
      float right = sdSegment(x, y, 0.16F, -0.22F, 0.16F, 0.0F);
      float bar = sdSegment(x, y, 0.01F, 0.0F, 0.16F, 0.0F);
      return Math.min(Math.min(Math.min(top, left), Math.min(bot, right)), bar) - 0.056F;
   }

   private static float sdGlyphE(float x, float y) {
      float left = sdSegment(x, y, -0.12F, 0.18F, -0.12F, -0.18F);
      float top = sdSegment(x, y, -0.12F, 0.18F, 0.14F, 0.18F);
      float mid = sdSegment(x, y, -0.12F, 0.0F, 0.10F, 0.0F);
      float bot = sdSegment(x, y, -0.12F, -0.18F, 0.14F, -0.18F);
      return Math.min(Math.min(left, top), Math.min(mid, bot)) - 0.05F;
   }

   private static float sdGlyphZ(float x, float y) {
      float top = sdSegment(x, y, -0.14F, 0.18F, 0.14F, 0.18F);
      float diag = sdSegment(x, y, 0.14F, 0.18F, -0.14F, -0.18F);
      float bot = sdSegment(x, y, -0.14F, -0.18F, 0.14F, -0.18F);
      return Math.min(Math.min(top, diag), bot) - 0.05F;
   }

   private static float minSplatDist(float x, float y, float[][] splats) {
      float best = 99.0F;
      for (float[] s : splats) {
         float d = sdCircle(x - s[0], y - s[1], s[2]);
         if (d < best) {
            best = d;
         }
      }
      return best;
   }

   private static float aa(float d, float width) {
      return 1.0F - smoothstep(-width, width, d);
   }

   private static float smoothstep(float edge0, float edge1, float x) {
      float t = Mth.clamp((x - edge0) / Math.max(1.0E-5F, edge1 - edge0), 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   private static float easeOutBack(float t) {
      float c1 = 1.70158F;
      float c3 = c1 + 1.0F;
      float f = t - 1.0F;
      return 1.0F + c3 * f * f * f + c1 * f * f;
   }

   private static void blendOver(float[] dst, int srcArgb, float extraAlpha) {
      float sa = (((srcArgb >>> 24) & 0xFF) / 255.0F) * Mth.clamp(extraAlpha, 0.0F, 1.0F);
      if (sa <= 0.001F) {
         return;
      }
      float sr = ((srcArgb >> 16) & 0xFF) / 255.0F;
      float sg = ((srcArgb >> 8) & 0xFF) / 255.0F;
      float sb = (srcArgb & 0xFF) / 255.0F;
      float da = dst[3];
      float oa = sa + da * (1.0F - sa);
      if (oa <= 0.0001F) {
         return;
      }
      dst[0] = (sr * sa + dst[0] * da * (1.0F - sa)) / oa;
      dst[1] = (sg * sa + dst[1] * da * (1.0F - sa)) / oa;
      dst[2] = (sb * sa + dst[2] * da * (1.0F - sa)) / oa;
      dst[3] = oa;
   }

   private static int packFloat(float[] dst) {
      int a = Mth.clamp(Math.round(dst[3] * 255.0F), 0, 255);
      int r = Mth.clamp(Math.round(dst[0] * 255.0F), 0, 255);
      int g = Mth.clamp(Math.round(dst[1] * 255.0F), 0, 255);
      int b = Mth.clamp(Math.round(dst[2] * 255.0F), 0, 255);
      return (a << 24) | (r << 16) | (g << 8) | b;
   }

   private static int packArgb(float a, int r, int g, int b) {
      return (Mth.clamp(Math.round(a * 255.0F), 0, 255) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
   }

   private static int lerpColor(int c1, int c2, float t) {
      t = Mth.clamp(t, 0.0F, 1.0F);
      int a = Math.round(((c1 >>> 24) & 0xFF) + (((c2 >>> 24) & 0xFF) - ((c1 >>> 24) & 0xFF)) * t);
      int r = Math.round(((c1 >> 16) & 0xFF) + (((c2 >> 16) & 0xFF) - ((c1 >> 16) & 0xFF)) * t);
      int g = Math.round(((c1 >> 8) & 0xFF) + (((c2 >> 8) & 0xFF) - ((c1 >> 8) & 0xFF)) * t);
      int b = Math.round((c1 & 0xFF) + ((c2 & 0xFF) - (c1 & 0xFF)) * t);
      return (a << 24) | (r << 16) | (g << 8) | b;
   }

   private record MistPuff(float vx, float vy, float lift, float size) {
   }

   private record Spray(
      Vec3 pos,
      Vec3 right,
      Vec3 up,
      Vec3 normal,
      Identifier texture,
      float size,
      float lifetimeSec,
      int tint,
      long createdMs,
      MistPuff[] puffs
   ) {
   }
}
