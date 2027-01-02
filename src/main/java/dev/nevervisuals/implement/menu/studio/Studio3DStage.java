package dev.nevervisuals.implement.menu.studio;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.render.compat.GLCompat;
import dev.nevervisuals.base.util.render.compat.LegacyShaderProgram;
import dev.nevervisuals.base.util.render.compat.RawFramebuffer;
import dev.nevervisuals.base.util.render.compat.RawGlState;
import dev.nevervisuals.base.util.render.compat.RawShaderDraw;
import dev.nevervisuals.base.util.render.cosmetics.CatModel;
import dev.nevervisuals.base.util.render.cosmetics.HaloMesh;
import dev.nevervisuals.base.util.render.cosmetics.HatMesh;
import dev.nevervisuals.base.util.render.cosmetics.WeaponCharmRenderer;
import dev.nevervisuals.implement.features.modules.cosmetics.Cape;
import dev.nevervisuals.implement.features.modules.cosmetics.Halo;
import dev.nevervisuals.implement.features.modules.cosmetics.Hats;
import dev.nevervisuals.implement.features.modules.cosmetics.Pet;
import dev.nevervisuals.implement.features.modules.cosmetics.WeaponCharms;
import dev.nevervisuals.implement.features.modules.cosmetics.Wings;
import dev.nevervisuals.implement.features.modules.effects.HitBubbles;
import dev.nevervisuals.implement.features.modules.effects.HitParticles;
import dev.nevervisuals.implement.features.modules.effects.HitWaves;
import dev.nevervisuals.implement.features.modules.effects.JumpCircles;
import dev.nevervisuals.implement.features.modules.effects.KillEffect;
import dev.nevervisuals.implement.features.modules.effects.Souls;
import dev.nevervisuals.implement.features.modules.effects.Trails;
import dev.nevervisuals.implement.features.modules.visuals.TargetRender;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL33;

/**
 * Clean matte dark obsidian 3D Studio viewport for offline previewing of cosmetics & visual effects.
 * Renders real Minecraft item models via ItemModelResolver + BakedQuad, shared voxel cosmetic meshes,
 * and glowing additive textured visual effects.
 */
public final class Studio3DStage {
   private static final ShaderProgramKey POS_COL_KEY = new ShaderProgramKey(
      Identifier.fromNamespaceAndPath("minecraft", "core/never_position_color"),
      DefaultVertexFormat.POSITION_COLOR,
      ShaderDefines.EMPTY
   );
   private static final ShaderProgramKey TEX_COL_KEY = new ShaderProgramKey(
      Identifier.fromNamespaceAndPath("minecraft", "core/never_texture"),
      DefaultVertexFormat.POSITION_TEX_COLOR,
      ShaderDefines.EMPTY
   );
   private static final Identifier STEVE_SKIN = Identifier.fromNamespaceAndPath("minecraft", "textures/entity/player/wide/steve.png");
   private static final Identifier TEX_BLOOM = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/bloom.png");
   private static final Identifier TEX_STAR = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/star.png");
   private static final Identifier TEX_HEART = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/heart.png");
   private static final Identifier TEX_SHOCKWAVE = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/shockwave.png");
   private static final Identifier TEX_JUMP_MAGIC = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/jump_magic.png");
   private static final Identifier TEX_TARGET_RING = Identifier.fromNamespaceAndPath("nevervisuals", "textures/targetesp/targetesp_2.png");

   private static final Matrix4f PROJ = new Matrix4f();
   private static final Matrix4f VIEW = new Matrix4f();
   private static final Matrix4f MODEL = new Matrix4f();
   private static final Matrix4f HEAD_MAT = new Matrix4f();
   private static final Matrix4f BODY_MAT = new Matrix4f();
   private static final Matrix4f RARM_MAT = new Matrix4f();
   private static final Matrix4f WEAPON_MAT = new Matrix4f();
   private static final Matrix4f TMP = new Matrix4f();

   public enum FocusMode {
      CHARACTER,
      CHARM_CLOSEUP,
      COMBAT_DUEL
   }

   public enum PreviewWeapon {
      SWORD(Items.DIAMOND_SWORD, "Меч"),
      AXE(Items.DIAMOND_AXE, "Топор"),
      BOW(Items.BOW, "Лук"),
      CROSSBOW(Items.CROSSBOW, "Арбалет"),
      MACE(Items.MACE, "Булава"),
      TRIDENT(Items.TRIDENT, "Трезубец");

      public final Item item;
      public final String label;

      PreviewWeapon(Item item, String label) {
         this.item = item;
         this.label = label;
      }
   }

   private final ItemStackRenderState itemState = new ItemStackRenderState();
   private PreviewWeapon previewWeapon = PreviewWeapon.SWORD;

   private float camYaw = 20.0F;
   private float camPitch = 11.0F;
   private float camDist = 3.55F;
   private float targetYaw = 20.0F;
   private float targetPitch = 11.0F;
   private float targetDist = 3.55F;
   private float targetFocusX = 0.0F;
   private float targetFocusY = 0.98F;
   private float focusX = 0.0F;
   private float focusY = 0.98F;

   private float animTime = 0.0F;
   private float emoteTime = 0.0F;
   private float effectBurstTime = 0.0F;
   private float charmVelZ = 0.0F;
   private float charmAngZ = 0.0F;
   private FocusMode mode = FocusMode.CHARACTER;
   private String previewEmote = null;

   public PreviewWeapon getPreviewWeapon() {
      return this.previewWeapon;
   }

   public void setPreviewWeapon(PreviewWeapon weapon) {
      if (weapon != null) {
         this.previewWeapon = weapon;
      }
   }

   public void setFocusMode(FocusMode mode) {
      if (this.mode == mode) {
         return;
      }
      this.mode = mode;
      switch (mode) {
         case CHARM_CLOSEUP -> {
            this.targetYaw = -28.0F;
            this.targetPitch = 8.0F;
            this.targetDist = 1.45F;
            this.targetFocusX = -0.36F;
            this.targetFocusY = 0.98F;
         }
         case COMBAT_DUEL -> {
            this.targetYaw = 12.0F;
            this.targetPitch = 14.0F;
            this.targetDist = 3.75F;
            this.targetFocusX = 0.0F;
            this.targetFocusY = 0.98F;
         }
         default -> {
            this.targetYaw = 20.0F;
            this.targetPitch = 11.0F;
            this.targetDist = 3.55F;
            this.targetFocusX = 0.0F;
            this.targetFocusY = 0.98F;
         }
      }
   }

   public void setPreviewEmote(String emoteName) {
      if ((this.previewEmote == null && emoteName != null) || (this.previewEmote != null && !this.previewEmote.equals(emoteName))) {
         this.emoteTime = 0.0F;
      }
      this.previewEmote = emoteName;
   }

   public void resetCamera() {
      FocusMode m = this.mode;
      this.mode = null;
      this.setFocusMode(m == null ? FocusMode.CHARACTER : m);
   }

   public void triggerEffect() {
      this.effectBurstTime = 0.001F;
   }

   public void onDrag(double dx, double dy) {
      this.targetYaw += (float)dx * 0.55F;
      this.targetPitch = Mth.clamp(this.targetPitch + (float)dy * 0.38F, -25.0F, 58.0F);
      this.charmVelZ += (float)dx * 1.4F;
   }

   public void onScroll(double vertical) {
      this.targetDist = Mth.clamp(this.targetDist - (float)vertical * 0.28F, 1.15F, 6.8F);
   }

   private static int samplerNearest = 0;
   private static int samplerLinear = 0;
   private static float currentAlphaCutout = 0.003F;

   private static int getSampler(boolean linear) {
      int id = linear ? samplerLinear : samplerNearest;
      if (id == 0) {
         id = GL33.glGenSamplers();
         int filter = linear ? GL11.GL_LINEAR : GL11.GL_NEAREST;
         GL33.glSamplerParameteri(id, GL11.GL_TEXTURE_MIN_FILTER, filter);
         GL33.glSamplerParameteri(id, GL11.GL_TEXTURE_MAG_FILTER, filter);
         GL33.glSamplerParameteri(id, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
         GL33.glSamplerParameteri(id, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
         if (linear) samplerLinear = id; else samplerNearest = id;
      }
      return id;
   }

   public void render(float sw, float sh, float dt, int accentArgb, Module selectedVisualModule, boolean visualsTabActive) {
      this.animTime += dt;
      if (this.previewEmote != null && !this.previewEmote.isEmpty()) {
         this.emoteTime += dt;
      }
      if (this.effectBurstTime > 0.0F) {
         this.effectBurstTime += dt;
         float maxBurst = 5.5F;
         if (selectedVisualModule instanceof KillEffect ke) {
            dev.nevervisuals.implement.features.modules.effects.killeffects.KillEffectMode km =
               dev.nevervisuals.implement.features.modules.effects.killeffects.KillEffectMode.fromSettingName(ke.getSelectedEffectName());
            maxBurst = Math.max(2.5F, Math.min(10.0F, km.durationNanos * 1.0E-9F));
         }
         if (this.effectBurstTime > maxBurst) {
            this.effectBurstTime = 0.0F;
         }
      }

      // Smooth camera interpolation
      float k = 1.0F - (float)Math.exp(-dt * 9.0F);
      this.camYaw += (this.targetYaw - this.camYaw) * k;
      this.camPitch += (this.targetPitch - this.camPitch) * k;
      this.camDist += (this.targetDist - this.camDist) * k;
      this.focusX += (this.targetFocusX - this.focusX) * k;
      this.focusY += (this.targetFocusY - this.focusY) * k;

      // Damped spring pendulum for weapon charm preview
      float idleTarget = Mth.sin(this.animTime * 2.2F) * 4.5F;
      this.charmVelZ += ((idleTarget - this.charmAngZ) * 65.0F - this.charmVelZ * 8.0F) * dt;
      this.charmAngZ = Mth.clamp(this.charmAngZ + this.charmVelZ * dt, -38.0F, 38.0F);

      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.getMainRenderTarget() == null) {
         return;
      }
      RenderTarget target = mc.getMainRenderTarget();
      if (!RawFramebuffer.isUsable(target)) {
         return;
      }

      float aspect = Math.max(0.5F, sw / Math.max(1.0F, sh));
      PROJ.setPerspective((float)Math.toRadians(44.0), aspect, 0.1F, 80.0F);

      float yr = (float)Math.toRadians(this.camYaw);
      float pr = (float)Math.toRadians(this.camPitch);
      float cosP = Mth.cos(pr);
      float cx = this.focusX + Mth.sin(yr) * cosP * this.camDist;
      float cy = this.focusY + Mth.sin(pr) * this.camDist;
      float cz = Mth.cos(yr) * cosP * this.camDist;
      VIEW.setLookAt(cx, cy, cz, this.focusX, this.focusY, 0.0F, 0.0F, 1.0F, 0.0F);

      boolean duel = this.mode == FocusMode.COMBAT_DUEL;
      float mainX = duel ? -0.62F : 0.0F;
      float mainZ = 0.0F;
      float mainRotY = duel ? 1.15F : 0.0F;
      float dummyX = 0.62F;
      float dummyZ = 0.0F;

      WeaponCharms wc = WeaponCharms.getInstance();
      boolean showWeapon = (wc != null && wc.isEnabled()) || this.mode == FocusMode.CHARM_CLOSEUP || duel;

      boolean wasScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
      try (RawGlState ignoredState = RawGlState.capture(); RawFramebuffer.Binding ignoredFb = RawFramebuffer.bind(target)) {
         if (wasScissor) {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
         }
         GL11.glClearDepth(1.0);
         GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
         GL11.glEnable(GL11.GL_DEPTH_TEST);
         GL11.glDepthFunc(GL11.GL_LEQUAL);
         GL11.glDepthMask(true);
         GL11.glDisable(GL11.GL_CULL_FACE);
         GL11.glEnable(GL11.GL_BLEND);
         GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
         GLCompat.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

         // PASS 1: Matte studio floor grid & soft contact shadows
         LegacyShaderProgram pc = LegacyShaderProgram.bind(POS_COL_KEY);
         pc.setMatrices(VIEW, PROJ);
         BufferBuilder floorVb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
         buildStudioFloor(floorVb, duel, mainX, mainZ, dummyX, dummyZ);
         MeshData floorMesh = floorVb.build();
         if (floorMesh != null) {
            RawShaderDraw.drawWithoutClearing(floorMesh);
         }

         // PASS 2: Real 2-layer textured 3D player model (cutout alpha -> clean depth write, no edge seams!)
         boolean isSlim = mc.player != null && mc.player.getSkin().model() == net.minecraft.world.entity.player.PlayerModelType.SLIM;
         int skinGlId = resolveGlTexId(mc, resolvePlayerSkin(mc));
         if (skinGlId > 0) {
            currentAlphaCutout = 0.5F;
            bindTexturedShader(skinGlId, GL11.GL_NEAREST);
            BufferBuilder pb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            buildPlayerModel(pb, mainX, 0.0F, mainZ, mainRotY, this.animTime, this.emoteTime, this.previewEmote, true, isSlim);
            if (duel) {
               buildPlayerModel(pb, dummyX, 0.0F, dummyZ, -1.25F, this.animTime + 1.2F, 0.0F, null, false, false);
            }
            MeshData playerMesh = pb.build();
            if (playerMesh != null) {
               RawShaderDraw.drawWithoutClearing(playerMesh);
            }
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
            currentAlphaCutout = 0.003F;
         }

         // Compute weapon transform parented directly to the animated right arm bone!
         float[] charmAnchor = computeWeaponMatrix(this.previewWeapon);
         if (showWeapon) {
            renderRealMinecraftWeapon(mc, this.previewWeapon);
         }

         // PASS 3A: Opaque solid 3D Cosmetics (Hats, Halo, Cubic Pet, Weapon Charm)
         LegacyShaderProgram pc2 = LegacyShaderProgram.bind(POS_COL_KEY);
         pc2.setMatrices(VIEW, PROJ);
         BufferBuilder cb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
         buildEquippedCosmetics(cb, false, accentArgb, mainX, mainZ, charmAnchor);
         MeshData accMesh = cb.build();
         if (accMesh != null) {
            RawShaderDraw.drawWithoutClearing(accMesh);
         }

         // PASS 3B: Cape & Wings opaque cutout passes BEFORE any depthMask(false) glow pass!
         renderTexturedCapeAndWings(mc);

         // PASS 3C: Emissive glow pass for Hats & Halo (depthMask=false)
         GL11.glDepthMask(false);
         GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
         LegacyShaderProgram pcGlow = LegacyShaderProgram.bind(POS_COL_KEY);
         pcGlow.setMatrices(VIEW, PROJ);
         BufferBuilder cgb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
         buildEquippedCosmetics(cgb, true, accentArgb, mainX, mainZ, charmAnchor);
         MeshData accGlowMesh = cgb.build();
         if (accGlowMesh != null) {
            RawShaderDraw.drawWithoutClearing(accGlowMesh);
         }
         GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
         GL11.glDepthMask(true);

         // PASS 3.5: Depth-tested opaque/translucent 3D Kill Effect preview inside Studio!
         if (visualsTabActive && selectedVisualModule instanceof KillEffect ke && duel) {
            dev.nevervisuals.implement.features.modules.effects.killeffects.KillEffectMode km =
               dev.nevervisuals.implement.features.modules.effects.killeffects.KillEffectMode.fromSettingName(ke.getSelectedEffectName());
            double dur = Math.max(1.5, km.durationNanos * 1.0E-9);
            double kt = this.effectBurstTime > 0.0F ? Math.min(0.99, this.effectBurstTime / dur) : ((this.animTime / dur) % 1.0);
            int kCol = ke.resolvePreviewColor();
            LegacyShaderProgram kpc = LegacyShaderProgram.bind(POS_COL_KEY);
            kpc.setMatrices(VIEW, PROJ);
            BufferBuilder kb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            dev.nevervisuals.implement.features.modules.effects.killeffects.StudioKillPreview.render(
               km, kb, false, dummyX, 0.0, dummyZ, kt, this.animTime, kCol
            );
            MeshData kMesh = kb.build();
            if (kMesh != null) {
               RawShaderDraw.drawWithoutClearing(kMesh);
            }
         }

         // PASS 4: Glowing Textured & Additive Visual Effects (selected module only!)
         renderVisualEffects(mc, accentArgb, selectedVisualModule, visualsTabActive, mainX, mainZ, dummyX, dummyZ, duel);
      } catch (Throwable ignored) {
      } finally {
         try {
            GL33.glBindSampler(0, 0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
            GL11.glDepthMask(true);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            if (wasScissor) {
               GL11.glEnable(GL11.GL_SCISSOR_TEST);
            }
            LegacyShaderProgram.restoreEngineProgram();
         } catch (Throwable ignored) {
         }
      }
   }

   private void renderRealMinecraftWeapon(Minecraft mc, PreviewWeapon weapon) {
      if (mc.getItemModelResolver() == null) {
         return;
      }
      try {
         ItemStack stack = new ItemStack(weapon.item);
         this.itemState.clear();
         mc.getItemModelResolver().updateForTopItem(this.itemState, stack, ItemDisplayContext.NONE, mc.level, null, 0);
         boolean empty = this.itemState.activeLayerCount == 0
            || this.itemState.layers[0].prepareQuadList().isEmpty();
         if (empty) {
            this.itemState.clear();
            mc.getItemModelResolver().updateForTopItem(this.itemState, stack, ItemDisplayContext.GUI, mc.level, null, 0);
         }

         int lastAtlasTexId = -1;
         BufferBuilder vb = null;
         for (int l = 0; l < this.itemState.activeLayerCount; l++) {
            List<BakedQuad> quads = this.itemState.layers[l].prepareQuadList();
            if (quads == null || quads.isEmpty()) {
               continue;
            }
            for (BakedQuad quad : quads) {
               if (quad.sprite() == null) {
                  continue;
               }
               int atlasTexId = resolveGlTexId(mc, quad.sprite().atlasLocation());
               if (atlasTexId <= 0) {
                  continue;
               }
               if (atlasTexId != lastAtlasTexId) {
                  if (vb != null) {
                     MeshData md = vb.build();
                     if (md != null) {
                        RawShaderDraw.drawWithoutClearing(md);
                     }
                  }
                  bindTexturedShader(atlasTexId, GL11.GL_NEAREST);
                  vb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                  lastAtlasTexId = atlasTexId;
               }
               float shade = directionShade(quad.direction());
               int col = shiftCol(0xFFFFFFFF, shade);
               for (int v = 0; v < 4; v++) {
                  Vector3fc pos = quad.position(v);
                  long packedUv = quad.packedUV(v);
                  float u = UVPair.unpackU(packedUv);
                  float tv = UVPair.unpackV(packedUv);
                  vb.addVertex(WEAPON_MAT, pos.x() - 0.5F, pos.y() - 0.5F, pos.z() - 0.5F)
                     .setUv(u, tv)
                     .setColor(col);
               }
            }
         }
         if (vb != null) {
            MeshData md = vb.build();
            if (md != null) {
               RawShaderDraw.drawWithoutClearing(md);
            }
         }
         GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
      } catch (Throwable ignored) {
      }
   }

   private float[] computeWeaponMatrix(PreviewWeapon weapon) {
      float px = 1.0F / 16.0F;
      // Attach directly to the animated right arm bone (hand sits near y = -9.5px in arm-local space)
      WEAPON_MAT.set(RARM_MAT).translate(0.0F, -9.2F * px, 2.8F * px);

      // Rotate real vanilla item quad (oriented diagonally in XY plane) into right hand grip
      // Per-weapon natural attachment anchor (hilt/guard/collar/rail/shaft)
      return switch (weapon) {
         case AXE -> {
            WEAPON_MAT.rotateX(-0.35F).rotateY(-1.57F).rotateZ(-0.55F).scale(0.86F, 0.86F, 0.86F);
            yield new float[]{-0.04F, -0.14F, 0.02F};
         }
         case BOW -> {
            WEAPON_MAT.translate(0.0F, 0.08F, 0.14F).rotateY(-1.57F).rotateZ(0.25F).scale(0.88F, 0.88F, 0.88F);
            yield new float[]{-0.10F, -0.18F, 0.03F};
         }
         case CROSSBOW -> {
            WEAPON_MAT.translate(0.0F, 0.06F, 0.16F).rotateX(1.38F).rotateZ(0.78F).scale(0.82F, 0.82F, 0.82F);
            yield new float[]{0.06F, -0.06F, -0.03F};
         }
         case MACE -> {
            WEAPON_MAT.rotateX(-0.35F).rotateY(-1.57F).rotateZ(-0.48F).scale(0.95F, 0.95F, 0.95F);
            yield new float[]{-0.02F, -0.12F, 0.02F};
         }
         case TRIDENT -> {
            WEAPON_MAT.rotateX(-0.28F).rotateY(-1.57F).rotateZ(-0.58F).scale(0.96F, 0.96F, 0.96F);
            yield new float[]{-0.08F, -0.16F, 0.02F};
         }
         default -> { // SWORD
            WEAPON_MAT.rotateX(-0.32F).rotateY(-1.57F).rotateZ(-0.62F).scale(0.88F, 0.88F, 0.88F);
            yield new float[]{-0.18F, -0.22F, 0.02F};
         }
      };
   }

   private void buildStudioFloor(BufferBuilder vb, boolean duel, float mainX, float mainZ, float dummyX, float dummyZ) {
      MODEL.identity();
      if (duel) {
         addShadedBox(vb, MODEL, -1.75F, -0.05F, -1.25F, 1.75F, 0.0F, 1.25F, 0xFF15161F, 0xFF101119);
      } else {
         addShadedBox(vb, MODEL, -1.6F, -0.05F, -1.6F, 1.6F, 0.0F, 1.6F, 0xFF15161F, 0xFF101119);
      }
      int gridCol = 0x1AFFFFFF;
      for (int i = -5; i <= 5; i++) {
         float pos = i * 0.65F;
         float half = 3.25F;
         addFlatQuad(vb, pos - 0.008F, 0.002F, -half, pos + 0.008F, 0.002F, half, gridCol);
         addFlatQuad(vb, -half, 0.002F, pos - 0.008F, half, 0.002F, pos + 0.008F, gridCol);
      }
      // Soft contact shadows under player & target dummy
      addFlatQuad(vb, mainX - 0.36F, 0.004F, mainZ - 0.28F, mainX + 0.36F, 0.004F, mainZ + 0.28F, 0x66000000);
      if (duel) {
         addFlatQuad(vb, dummyX - 0.36F, 0.004F, dummyZ - 0.28F, dummyX + 0.36F, 0.004F, dummyZ + 0.28F, 0x66000000);
      }
   }

   private void buildEquippedCosmetics(BufferBuilder vb, boolean glowPass, int accentArgb, float mainX, float mainZ, float[] charmAnchor) {
      float px = 1.0F / 16.0F;

      // 1. Hats (unified Hats module) parented directly to animated HEAD_MAT!
      Hats hats = Hats.getInstance();
      if (hats != null && hats.isEnabled() && (!glowPass || hats.glow.isValue())) {
         String activeHatStyle = hats.style.getSelected();
         int hatTint = hats.rainbow.isValue()
            ? ColorUtil.rainbow(8, 0, 0.72F, 1.0F, 1.0F)
            : hats.color.getColor();
         float hatScale = hats.size.getValue();
         List<HatMesh.VoxelBox> boxes = HatMesh.buildStudioBoxes(activeHatStyle, hatTint, this.animTime);
         MODEL.set(HEAD_MAT).translate(0.0F, 8.0F * px, 0.0F).scale(hatScale, hatScale, hatScale);
         for (HatMesh.VoxelBox b : boxes) {
            if (b.emissive() != glowPass) continue;
            addShadedBox(vb, MODEL, b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2(), b.argb(), b.argb());
         }
      }

      // 2. 3D Cubic / Square Halo parented directly to animated HEAD_MAT!
      Halo halo = Halo.getInstance();
      if (halo != null && halo.isEnabled() && (!glowPass || halo.glow.isValue())) {
         String hs = halo.style.getSelected();
         int c1 = "Nimb".equals(hs) ? halo.getNimbColor1()
            : (halo.rainbow.isValue() ? ColorUtil.rainbow(8, 0, 0.7F, 1.0F, 1.0F) : halo.color.getColor());
         int c2 = "Nimb".equals(hs) ? halo.getNimbColor2() : shiftCol(c1, 1.25F);
         float sz = "Nimb".equals(hs) ? halo.nimbRadius.getValue() / 0.45F : halo.radius.getValue();
         // Match NeverCosmeticsFeatureRenderer vertical offset cleanly relative to top of head (8*px)
         float hy = "Crown".equals(hs)
            ? 8.0F * px
            : (10.5F * px + (halo.height.getValue() - 0.22F) + Mth.sin(this.animTime * 2.4F) * 0.02F);
         MODEL.set(HEAD_MAT).translate(0.0F, hy, 0.0F);
         if (!"Crown".equals(hs)) {
            MODEL.rotateY(this.animTime * halo.rotateSpeed.getValue() * 0.75F);
            if ("Halo".equals(hs)) {
               MODEL.rotateX(0.14F + Mth.sin(this.animTime * 1.2F) * 0.04F);
            }
         }
         List<HatMesh.VoxelBox> hBoxes = HaloMesh.buildStudioBoxes(hs, c1, c2, sz, this.animTime);
         for (HatMesh.VoxelBox b : hBoxes) {
            if (b.emissive() != glowPass) continue;
            addShadedBox(vb, MODEL, b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2(), b.argb(), b.argb());
         }
      }

      if (glowPass) {
         return;
      }

      // 3 & 4. Cape and Wings are rendered 1:1 with REAL CapeCloth & WingsMesh in renderTexturedCapeAndWings()

      // 5. Cubic 3D Pet beside player
      Pet pet = Pet.getInstance();
      if (pet != null && pet.isEnabled()) {
         CatModel.StudioPetData pd = CatModel.getStudioData(pet.style.getSelected());
         float ps = pet.scale.getValue() * (pet.baby.isValue() ? 0.032F : 0.044F);
         MODEL.identity().translate(mainX - 0.86F, 0.0F, mainZ + 0.30F).rotateY(0.45F).scale(ps, ps, ps);
         for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
               TMP.set(MODEL).translate(sx * 2.95F, 3.2F, sz * 4.5F);
               for (CatModel.VoxelBox b : pd.foot()) {
                  addShadedBox(vb, TMP, b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2(), b.argb(), b.argb());
               }
            }
         }
         for (CatModel.VoxelBox b : pd.torso()) {
            addShadedBox(vb, MODEL, b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2(), b.argb(), b.argb());
         }
         TMP.set(MODEL).translate(0.0F, 9.2F, -6.4F).rotateZ((float)Math.toRadians(22.0F * Mth.sin(this.animTime * 3.2F))).rotateX(-0.52F);
         for (CatModel.VoxelBox b : pd.tail()) {
            addShadedBox(vb, TMP, b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2(), b.argb(), b.argb());
         }
         TMP.set(MODEL).translate(0.0F, 13.0F + 0.22F * Mth.sin(this.animTime * 3.0F), 6.0F)
            .rotateZ((float)Math.toRadians(pd.tiltDeg() + 2.0F * Mth.sin(this.animTime * 2.0F)))
            .rotateY((float)Math.toRadians(9.0F * Mth.sin(this.animTime * 1.5F)));
         for (CatModel.VoxelBox b : pd.head()) {
            addShadedBox(vb, TMP, b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2(), b.argb(), b.argb());
         }
      }

      // 6. 1:1 Weapon Charm attached to the real Minecraft weapon
      WeaponCharms wc = WeaponCharms.getInstance();
      if (wc != null && wc.isEnabled()) {
         float cs = wc.scale.getValue() * 0.115F;
         boolean showChain = wc.showChain.isValue();
         List<WeaponCharmRenderer.Box> ring = WeaponCharmRenderer.getRingBoxes();
         List<WeaponCharmRenderer.Box> charm = WeaponCharmRenderer.getCharmBoxes(wc.charm.getSelected());

         // Transform charm anchor point from WEAPON_MAT space into world space so charm always hangs straight down (Y-up)
         Vector3f worldAnchor = WEAPON_MAT.transformPosition(charmAnchor[0], charmAnchor[1], charmAnchor[2], new Vector3f());
         TMP.identity().translate(worldAnchor.x, worldAnchor.y + wc.offsetY.getValue() * 0.55F, worldAnchor.z);
         if (showChain) {
            Matrix4f rMat = new Matrix4f(TMP).scale(cs, cs, cs);
            for (WeaponCharmRenderer.Box b : ring) {
               addShadedBox(vb, rMat, b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2(), b.argb(), b.argb());
            }
         }
         TMP.rotateZ((float)Math.toRadians(this.charmAngZ)).scale(cs, cs, cs);
         float dropY = showChain ? -0.72F : -0.22F;
         if (showChain) {
            addShadedBox(vb, TMP, -0.11F, -0.24F, -0.07F, 0.11F, -0.16F, 0.07F, 0xFFD9E0EC, 0xFFBAC2D0);
            addShadedBox(vb, TMP, -0.11F, -0.48F, -0.06F, -0.03F, -0.22F, 0.06F, 0xFFBAC2D0, 0xFF9AA3B3);
            addShadedBox(vb, TMP, 0.03F, -0.48F, -0.06F, 0.11F, -0.22F, 0.06F, 0xFFBAC2D0, 0xFF9AA3B3);
         }
         for (WeaponCharmRenderer.Box b : charm) {
            addShadedBox(vb, TMP, b.x1(), b.y1() + dropY, b.z1(), b.x2(), b.y2() + dropY, b.z2(), b.argb(), b.argb());
         }
      }
   }

   private void renderTexturedCapeAndWings(Minecraft mc) {
      // Exact 1:1 in-game CapeCloth mesh & UVs parented directly to animated BODY_MAT!
      Cape cape = Cape.getInstance();
      if (cape != null && cape.isEnabled()) {
         String style = cape.style.getSelected();
         String capeFile = switch (style) {
            case "AppIcon" -> "appicon.png";
            case "ASCII" -> "ascii.png";
            case "Barcode" -> "barcode.png";
            case "Glass" -> "glass.png";
            case "MinimalPattern" -> "minimalpatern.png";
            case "Motto" -> "motto.png";
            case "Vandal" -> "vandal.png";
            case "Boykisser" -> "pmcboykisser.png";
            default -> null;
         };
         String s = style == null ? "fire" : style.toLowerCase(java.util.Locale.ROOT);
         if (capeFile == null && !s.equals("fire") && !s.equals("galaxy") && !s.equals("gradient") && !s.equals("royal")) {
            s = "fire";
         }
         Identifier tex = capeFile != null
            ? Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/capes/" + capeFile)
            : Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/capes/" + s + ".png");
         Identifier glowTex = capeFile == null
            ? Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/capes/" + s + "_glow.png")
            : null;
         int texId = resolveGlTexId(mc, tex);
         if (texId > 0) {
            float[] pos = new float[405];
            float[] nrm = new float[pos.length];
            float lean = 0.25F + 0.12F * Mth.sin(this.animTime * 1.6F);
            dev.nevervisuals.base.util.render.cosmetics.CapeCloth.buildPreview(lean, cape.size.getValue(), 0.145F, pos, nrm);

            int[] rowColors = new int[15];
            if ("Gradient".equals(style)) {
               int a = cape.rainbow.isValue() ? ColorUtil.rainbow(8, 0, 0.72F, 1.0F, 1.0F) : cape.primaryColor.getColor();
               int b = cape.rainbow.isValue() ? ColorUtil.rainbow(8, 90, 0.72F, 1.0F, 1.0F) : cape.secondaryColor.getColor();
               for (int r = 0; r < 15; r++) {
                  float k = 0.5F + 0.5F * Mth.sin((r / 14.0F) * 3.2F - this.animTime * 1.4F);
                  rowColors[r] = ColorUtil.overCol(a, b, k) | 0xFF000000;
               }
            } else {
               java.util.Arrays.fill(rowColors, 0xFFFFFFFF);
            }

            // Similarity transform from Studio BODY_MAT (+Y up, +Z front) to MC model space (+Y down, +Z back)
            com.mojang.blaze3d.vertex.PoseStack ps = new com.mojang.blaze3d.vertex.PoseStack();
            ps.last().pose().set(BODY_MAT).scale(1.0F, -1.0F, -1.0F);

            currentAlphaCutout = 0.5F;
            bindTexturedShader(texId, GL11.GL_NEAREST);
            BufferBuilder cb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            StudioTexConsumer sink = new StudioTexConsumer(cb);
            dev.nevervisuals.base.util.render.cosmetics.CapeCloth.emit(ps.last(), sink, pos, nrm, rowColors, 15728880, 0, -1, capeFile != null);
            MeshData cm = cb.build();
            if (cm != null) RawShaderDraw.drawWithoutClearing(cm);
            currentAlphaCutout = 0.003F;

            if (glowTex != null && cape.glow.isValue()) {
               int gId = resolveGlTexId(mc, glowTex);
               if (gId > 0) {
                  int[] glowColors = new int[15];
                  java.util.Arrays.fill(glowColors, 0xFFFFFFFF);
                  int frame = (int)(this.animTime * 14.0F) % 32;
                  // Match in-game entityTranslucentEmissive (normal alpha blend, not blown-out additive!)
                  GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                  GL11.glDepthMask(false);
                  bindTexturedShader(gId, GL11.GL_NEAREST);
                  BufferBuilder gb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                  StudioTexConsumer gSink = new StudioTexConsumer(gb);
                  dev.nevervisuals.base.util.render.cosmetics.CapeCloth.emit(ps.last(), gSink, pos, nrm, glowColors, 15728880, 0, frame, false);
                  MeshData gm = gb.build();
                  if (gm != null) RawShaderDraw.drawWithoutClearing(gm);
                  GL11.glDepthMask(true);
                  GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
               }
            }
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
         }
      }

      // Exact 1:1 in-game sculpted WingsMesh parented directly to animated BODY_MAT!
      Wings wings = Wings.getInstance();
      if (wings != null && wings.isEnabled()) {
         dev.nevervisuals.base.util.render.cosmetics.WingStyle ws =
            dev.nevervisuals.base.util.render.cosmetics.WingStyle.byName(wings.style.getSelected());
         int texId = resolveGlTexId(mc, ws.texture());
         if (texId > 0) {
            float sz = wings.size.getValue();
            int tint = wings.rainbow.isValue()
               ? ColorUtil.rainbow(8, 0, 0.72F, 1.0F, 1.0F)
               : wings.color.getColor();
            float flapPhase = this.animTime * wings.flapSpeed.getValue() * 0.45F;
            float flap = Mth.sin(flapPhase * 6.283185F);
            com.mojang.blaze3d.vertex.PoseStack ps = new com.mojang.blaze3d.vertex.PoseStack();
            ps.last().pose().set(BODY_MAT).scale(1.0F, -1.0F, -1.0F);
            dev.nevervisuals.base.util.render.cosmetics.WingAnimator.Pose wp =
               new dev.nevervisuals.base.util.render.cosmetics.WingAnimator.Pose(
                  0.78F,
                  24.0F + flap * 4.0F,
                  18.0F,
                  22.0F,
                  42.0F + flap * 6.0F,
                  18.0F,
                  flapPhase,
                  0.32F,
                  0.12F,
                  this.animTime,
                  0.25F
               );
            dev.nevervisuals.base.util.render.cosmetics.WingsMesh mesh =
               new dev.nevervisuals.base.util.render.cosmetics.WingsMesh(wp, sz, false);

            // Alpha-cutout opaque feather pass (zero depth-buffer seam artifacts!)
            currentAlphaCutout = 0.5F;
            GL11.glDisable(GL11.GL_BLEND);
            bindTexturedShader(texId, GL11.GL_NEAREST);
            BufferBuilder wb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            StudioTexConsumer sink = new StudioTexConsumer(wb);
            mesh.emit(ps.last(), sink, tint | 0xFF000000, 15728880, 0, ws);
            MeshData wm = wb.build();
            if (wm != null) RawShaderDraw.drawWithoutClearing(wm);
            GL11.glEnable(GL11.GL_BLEND);
            currentAlphaCutout = 0.003F;

            if (wings.glow.isValue()) {
               Identifier glowId = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/wings/" + ws.id() + "_glow.png");
               int gTex = resolveGlTexId(mc, glowId);
               if (gTex > 0) {
                  GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                  GL11.glDepthMask(false);
                  bindTexturedShader(gTex, GL11.GL_LINEAR);
                  BufferBuilder wgb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                  StudioTexConsumer gSink = new StudioTexConsumer(wgb);
                  mesh.emit(ps.last(), gSink, tint | 0xFF000000, 15728880, 0, ws);
                  MeshData wgm = wgb.build();
                  if (wgm != null) RawShaderDraw.drawWithoutClearing(wgm);
                  GL11.glDepthMask(true);
                  GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
               }
            }
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
         }
      }
   }

   private static final class StudioTexConsumer implements com.mojang.blaze3d.vertex.VertexConsumer {
      private final BufferBuilder out;
      private float x, y, z, u, v;
      private int r = 255, g = 255, b = 255, a = 255;

      StudioTexConsumer(BufferBuilder out) {
         this.out = out;
      }

      @Override
      public com.mojang.blaze3d.vertex.VertexConsumer addVertex(float x, float y, float z) {
         this.x = x; this.y = y; this.z = z;
         return this;
      }

      @Override
      public com.mojang.blaze3d.vertex.VertexConsumer setColor(int r, int g, int b, int a) {
         this.r = r; this.g = g; this.b = b; this.a = a;
         return this;
      }

      @Override
      public com.mojang.blaze3d.vertex.VertexConsumer setColor(int argb) {
         this.a = (argb >>> 24) & 0xFF;
         this.r = (argb >>> 16) & 0xFF;
         this.g = (argb >>> 8) & 0xFF;
         this.b = argb & 0xFF;
         return this;
      }

      @Override
      public com.mojang.blaze3d.vertex.VertexConsumer setUv(float u, float v) {
         this.u = u; this.v = v;
         this.out.addVertex(this.x, this.y, this.z).setUv(this.u, this.v).setColor(this.r, this.g, this.b, this.a);
         return this;
      }

      @Override
      public com.mojang.blaze3d.vertex.VertexConsumer setUv1(int u, int v) { return this; }

      @Override
      public com.mojang.blaze3d.vertex.VertexConsumer setUv2(int u, int v) { return this; }

      @Override
      public com.mojang.blaze3d.vertex.VertexConsumer setNormal(float nx, float ny, float nz) { return this; }

      @Override
      public com.mojang.blaze3d.vertex.VertexConsumer setLineWidth(float width) { return this; }
   }

   private void renderVisualEffects(
      Minecraft mc, int accentArgb, Module sel, boolean visualsTab,
      float mainX, float mainZ, float dummyX, float dummyZ, boolean duel
   ) {
      if (!visualsTab || sel == null) {
         return;
      }
      int acc = accentArgb | 0xFF000000;

      // Render ONLY the currently selected module — never stack 6 additive effects together!
      boolean showTarget = sel instanceof TargetRender;
      boolean showKill = sel instanceof KillEffect;
      boolean showHitPart = sel instanceof HitParticles;
      boolean showHitBub = sel instanceof HitBubbles;
      boolean showHitWave = sel instanceof HitWaves;
      boolean showSouls = sel instanceof Souls;
      boolean showJump = sel instanceof JumpCircles;
      boolean showTrails = sel instanceof Trails;

      if (!showTarget && !showKill && !showHitPart && !showHitBub && !showHitWave && !showSouls && !showJump && !showTrails) {
         return;
      }

      // Camera basis vectors extracted from VIEW matrix rows for crisp billboards
      float rx = VIEW.m00(), ry = VIEW.m10(), rz = VIEW.m20();
      float ux = VIEW.m01(), uy = VIEW.m11(), uz = VIEW.m21();

      GL11.glDepthMask(false);
      GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);

      try {
         // 1. Continuous solid/additive ribbon & beam geometry (POS_COL)
         LegacyShaderProgram pc = LegacyShaderProgram.bind(POS_COL_KEY);
         pc.setMatrices(VIEW, PROJ);
         BufferBuilder gb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
         boolean anyGeo = false;

         if (showTarget && duel) {
            TargetRender tr = TargetRender.getInstance();
            int tCol = pickColor(tr != null ? tr.getCustomColors() : null, 0, acc);
            float tSpd = tr != null ? Math.max(0.35F, tr.getSpeedModifier()) : 1.0F;
            float ringY = 0.96F + Mth.sin(this.animTime * 2.4F * tSpd) * 0.68F;
            addGlowRing(gb, dummyX, ringY, dummyZ, 0.54F, 0.58F, 0.14F, tCol, 0.88F, 0.0F);
            anyGeo = true;
         }

         if (showKill && duel) {
            KillEffect ke = KillEffect.getInstance();
            dev.nevervisuals.implement.features.modules.effects.killeffects.KillEffectMode km = ke != null
               ? dev.nevervisuals.implement.features.modules.effects.killeffects.KillEffectMode.fromSettingName(ke.getSelectedEffectName())
               : dev.nevervisuals.implement.features.modules.effects.killeffects.KillEffectMode.END_PORTAL;
            double dur = Math.max(1.5, km.durationNanos * 1.0E-9);
            double kt = this.effectBurstTime > 0.0F ? Math.min(0.99, this.effectBurstTime / dur) : ((this.animTime / dur) % 1.0);
            int kCol = ke != null ? ke.resolvePreviewColor() : km.defaultColorRgb;
            dev.nevervisuals.implement.features.modules.effects.killeffects.StudioKillPreview.render(
               km, gb, true, dummyX, 0.0, dummyZ, kt, this.animTime, kCol
            );
            anyGeo = true;
         }

         if (showHitWave && duel) {
            for (int i = 0; i < 3; i++) {
               float phase = (this.animTime * 0.65F + i * 0.333F) % 1.0F;
               float rad = 0.18F + phase * 1.25F;
               addFloorRing(gb, dummyX, 0.022F, dummyZ, rad - 0.06F, rad + 0.06F, acc, 0.82F * (1.0F - phase));
            }
            anyGeo = true;
         }

         if (showTrails) {
            Trails trl = Trails.getInstance();
            int[] trCols = trl != null ? trl.getCustomColors() : null;
            int segs = 28;
            for (int i = 0; i < segs; i++) {
               float t0 = i / (float)segs;
               float t1 = (i + 1) / (float)segs;
               double a0 = this.animTime * 2.1 - t0 * 2.8;
               double a1 = this.animTime * 2.1 - t1 * 2.8;
               float r = 0.78F;
               float x0 = mainX + (float)Math.cos(a0) * r;
               float z0 = mainZ + (float)Math.sin(a0) * r;
               float x1 = mainX + (float)Math.cos(a1) * r;
               float z1 = mainZ + (float)Math.sin(a1) * r;
               float y0 = 0.55F + Mth.sin(this.animTime * 2.8F - t0 * 4.5F) * 0.22F + t0 * 0.45F;
               float y1 = 0.55F + Mth.sin(this.animTime * 2.8F - t1 * 4.5F) * 0.22F + t1 * 0.45F;
               float h0 = 0.24F * (1.0F - t0 * 0.55F);
               float h1 = 0.24F * (1.0F - t1 * 0.55F);
               int c0 = withAlpha(pickColor(trCols, i, acc), (1.0F - t0) * 0.78F);
               int c1 = withAlpha(pickColor(trCols, i + 1, acc), (1.0F - t1) * 0.78F);
               MODEL.identity();
               gb.addVertex(MODEL, x0, y0 - h0, z0).setColor(c0);
               gb.addVertex(MODEL, x1, y1 - h1, z1).setColor(c1);
               gb.addVertex(MODEL, x1, y1 + h1, z1).setColor(c1);
               gb.addVertex(MODEL, x0, y0 + h0, z0).setColor(c0);
            }
            anyGeo = true;
         }

         MeshData geoMesh = gb.build();
         if (anyGeo && geoMesh != null) {
            RawShaderDraw.drawWithoutClearing(geoMesh);
         } else if (geoMesh != null) {
            geoMesh.close();
         }

         // 2. Textured additive billboards & floor decals
         int bloomId = resolveGlTexId(mc, TEX_BLOOM);
         if (bloomId > 0) {
            bindTexturedShader(bloomId, GL11.GL_LINEAR);
            BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            boolean anyBloom = false;

            if (showTarget && duel) {
               // 4 orbiting glowing ghost orbs + trailing glow wisps
               for (int i = 0; i < 4; i++) {
                  double base = this.animTime * 2.6 + i * (Math.PI * 0.5);
                  for (int tail = 0; tail < 4; tail++) {
                     double a = base - tail * 0.18;
                     float ox = dummyX + (float)Math.cos(a) * 0.62F;
                     float oz = dummyZ + (float)Math.sin(a) * 0.62F;
                     float oy = 1.02F + Mth.sin(this.animTime * 3.0F + i * 1.6F - tail * 0.25F) * 0.42F;
                     float sz = (0.28F - tail * 0.048F);
                     addBillboard(bb, ox, oy, oz, sz, rx, ry, rz, ux, uy, uz, withAlpha(acc, 0.85F - tail * 0.18F));
                  }
               }
               anyBloom = true;
            }

            if (showSouls && duel) {
               // Render real rising ghostly player silhouette instead of fake bloom orbs!
               float phase = (this.animTime * 0.45F) % 1.0F;
               float sy = 0.25F + phase * 1.95F;
               float alpha = (float)Math.sin(phase * Math.PI) * 0.85F;
               int sCol = 0x7AE4FF;
               GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
               LegacyShaderProgram spc = LegacyShaderProgram.bind(POS_COL_KEY);
               spc.setMatrices(VIEW, PROJ);
               BufferBuilder sb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
               dev.nevervisuals.implement.features.modules.effects.killeffects.KillMeshHelper.emitGhostPlayerSilhouette(
                  new Matrix4f(), sb, dummyX, sy, dummyZ, this.animTime * 0.9, 0.92, sCol, 0xFFFFFF, alpha, this.animTime
               );
               MeshData sm = sb.build();
               if (sm != null) RawShaderDraw.drawWithoutClearing(sm);
               GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
               bindTexturedShader(bloomId, GL11.GL_LINEAR);
            }

            if (showKill && duel) {
               // Real 3D kill effect already rendered above; add only subtle central impact bloom
               KillEffect ke = KillEffect.getInstance();
               int kCol = ke != null ? ke.resolvePreviewColor() : acc;
               float t = this.effectBurstTime > 0.0F ? Math.min(1.0F, this.effectBurstTime / 2.2F) : ((this.animTime * 0.45F) % 1.0F);
               float fade = (float)Math.sin(t * Math.PI) * 0.45F;
               addBillboard(bb, dummyX, 0.85F, dummyZ, 0.55F + t * 0.25F, rx, ry, rz, ux, uy, uz, withAlpha(kCol, fade));
               anyBloom = true;
            }

            MeshData bm = bb.build();
            if (anyBloom && bm != null) {
               RawShaderDraw.drawWithoutClearing(bm);
            } else if (bm != null) {
               bm.close();
            }
         }

         if (showTarget && duel) {
            TargetRender tr = TargetRender.getInstance();
            int tCol = pickColor(tr != null ? tr.getCustomColors() : null, 0, acc);
            float tSz = tr != null ? Math.max(0.35F, Math.min(1.4F, tr.getLegacySize() * 0.75F)) : 0.68F;
            Identifier markerTex = tr != null ? tr.getLegacyTexture() : TEX_TARGET_RING;
            int markerId = resolveGlTexId(mc, markerTex);
            if (markerId <= 0) markerId = resolveGlTexId(mc, TEX_TARGET_RING);
            if (markerId > 0) {
               // Use normal translucent blend for non-additive markers so Skull/Never/Simple never blow out white!
               String tType = tr != null ? String.valueOf(tr.getTargetRenderType().getSelected()) : "";
               boolean additiveMarker = !(tType.equalsIgnoreCase("Skull") || tType.equalsIgnoreCase("Simple") || tType.equalsIgnoreCase("NeverMarker") || tType.equalsIgnoreCase("NeverFrame"));
               GL11.glBlendFunc(GL11.GL_SRC_ALPHA, additiveMarker ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA);
               bindTexturedShader(markerId, GL11.GL_LINEAR);
               BufferBuilder mb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
               addRotatedBillboard(mb, dummyX, 1.04F, dummyZ, tSz, this.animTime * 1.6F, rx, ry, rz, ux, uy, uz, withAlpha(tCol, 0.92F));
               MeshData mm = mb.build();
               if (mm != null) RawShaderDraw.drawWithoutClearing(mm);
               GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            }
         }

         if (showJump) {
            JumpCircles jc = JumpCircles.getInstance();
            int[] jCols = jc != null ? jc.getCustomColors() : null;
            float jSpd = jc != null ? Math.max(0.35F, jc.getRotateSpeed().getValue()) : 1.0F;
            Identifier jcTex = jc != null ? jc.getCircleTexture() : TEX_JUMP_MAGIC;
            int jcId = resolveGlTexId(mc, jcTex);
            if (jcId <= 0) jcId = resolveGlTexId(mc, TEX_JUMP_MAGIC);
            if (jcId > 0) {
               bindTexturedShader(jcId, GL11.GL_LINEAR);
               BufferBuilder jb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
               for (int i = 0; i < 2; i++) {
                  float phase = (this.animTime * 0.58F + i * 0.5F) % 1.0F;
                  float half = 0.35F + phase * 1.15F;
                  float alpha = (float)Math.sin(phase * Math.PI) * 0.95F;
                  addFloorTexturedQuad(jb, mainX, 0.028F + i * 0.002F, mainZ, half, this.animTime * jSpd + i, withAlpha(pickColor(jCols, i, acc), alpha));
               }
               MeshData jm = jb.build();
               if (jm != null) RawShaderDraw.drawWithoutClearing(jm);
            }
         }

         if (showHitBub && duel) {
            HitBubbles hb = HitBubbles.getInstance();
            int[] bCols = hb != null ? hb.getCustomColors() : null;
            float bSpd = hb != null ? Math.max(0.35F, hb.getRotateSpeed().getValue()) : 1.0F;
            Identifier hbTex = hb != null ? hb.getBubbleTexture() : TEX_SHOCKWAVE;
            int hbId = resolveGlTexId(mc, hbTex);
            if (hbId <= 0) hbId = resolveGlTexId(mc, TEX_SHOCKWAVE);
            if (hbId > 0) {
               bindTexturedShader(hbId, GL11.GL_LINEAR);
               BufferBuilder hbb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
               for (int i = 0; i < 2; i++) {
                  float phase = (this.animTime * 0.85F + i * 0.5F) % 1.0F;
                  float sz = 0.25F + phase * 0.72F;
                  addRotatedBillboard(hbb, dummyX - 0.12F, 1.06F, dummyZ + 0.12F, sz, phase * 1.5F * bSpd, rx, ry, rz, ux, uy, uz, withAlpha(pickColor(bCols, i, acc), (1.0F - phase) * 0.95F));
               }
               MeshData hbm = hbb.build();
               if (hbm != null) RawShaderDraw.drawWithoutClearing(hbm);
            }
         }

         if (showHitPart && duel) {
            HitParticles hp = HitParticles.getInstance();
            int[] pCols = hp != null ? hp.getCustomColors() : null;
            java.util.List<String> hpModes = hp != null && hp.getMode() != null ? hp.getMode().getSelected() : null;
            String pMode = (hpModes != null && !hpModes.isEmpty()) ? hpModes.get(0) : "Stars";
            Identifier pTex = switch (pMode == null ? "" : pMode.toLowerCase(java.util.Locale.ROOT)) {
               case "hearts", "heart" -> TEX_HEART;
               case "stars", "star" -> Identifier.withDefaultNamespace("textures/particles/star.png");
               case "firefly", "fireflies" -> Identifier.withDefaultNamespace("textures/particles/firefly.png");
               case "snowflakes", "snowflake", "snow" -> Identifier.withDefaultNamespace("textures/particles/snowflake.png");
               case "flames", "flame", "fire" -> Identifier.withDefaultNamespace("textures/particles/flame.png");
               case "dollars", "dollar" -> Identifier.withDefaultNamespace("textures/particles/dollar.png");
               default -> TEX_STAR;
            };
            int starId = resolveGlTexId(mc, pTex);
            if (starId <= 0) starId = resolveGlTexId(mc, TEX_STAR);
            if (starId <= 0) starId = resolveGlTexId(mc, TEX_HEART);
            if (starId > 0) {
               bindTexturedShader(starId, GL11.GL_LINEAR);
               BufferBuilder sb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
               for (int i = 0; i < 14; i++) {
                  float phase = (this.animTime * 0.90F + i * 0.071F) % 1.0F;
                  double a = i * 2.399 + this.animTime * 0.4;
                  float speed = 0.65F + (i % 3) * 0.22F;
                  float px = dummyX + (float)Math.cos(a) * phase * speed;
                  float pz = dummyZ + (float)Math.sin(a) * phase * speed;
                  float py = 1.05F + phase * 0.65F - phase * phase * 0.95F;
                  addRotatedBillboard(sb, px, py, pz, 0.16F * (1.0F - phase * 0.35F), phase * 4.0F + i, rx, ry, rz, ux, uy, uz, withAlpha(pickColor(pCols, i, acc), 1.0F - phase));
               }
               MeshData sm = sb.build();
               if (sm != null) RawShaderDraw.drawWithoutClearing(sm);
            }
         }
      } finally {
         GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
         GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
         GL11.glDepthMask(true);
      }
   }

   private static int pickColor(int[] cols, int idx, int fallback) {
      if (cols == null || cols.length == 0) {
         return fallback;
      }
      return cols[Math.floorMod(idx, cols.length)] | 0xFF000000;
   }

   private static boolean isOn(Module m) {
      return m != null && m.isEnabled();
   }

   private static void bindTexturedShader(int glTexId, int filter) {
      LegacyShaderProgram tc = LegacyShaderProgram.bind(TEX_COL_KEY);
      tc.setMatrices(VIEW, PROJ);
      GL13.glActiveTexture(GL13.GL_TEXTURE0);
      // Use dedicated sampler object so we NEVER mutate Minecraft's shared block/item atlas params!
      GL33.glBindSampler(0, getSampler(filter == GL11.GL_LINEAR));
      GL11.glBindTexture(GL11.GL_TEXTURE_2D, glTexId);
      tc.getUniform("Sampler0").set(0);
      tc.getUniform("AlphaCutout").set(currentAlphaCutout);
   }

   private static void applyMcPart(Matrix4f out, Matrix4f root, dev.nevervisuals.implement.features.modules.cosmetics.emotion.EmoteAnimation.BonePose bp) {
      float px = 1.0F / 16.0F;
      // Similarity transform S = scale(1, -1, -1) (det = +1) between MC model space (+Y down, +Z back) and Studio (+Y up, +Z front)
      out.set(root)
         .translate(0.0F, 24.0F * px, 0.0F)
         .scale(1.0F, -1.0F, -1.0F)
         .translate(bp.x() * px, bp.y() * px, bp.z() * px)
         .rotateZ(bp.zRot()).rotateY(bp.yRot()).rotateX(bp.xRot())
         .scale(1.0F, -1.0F, -1.0F);
   }

   private static void buildPlayerModel(BufferBuilder vb, float ox, float oy, float oz, float rotY, float time, float emoteSec, String emote, boolean isMain, boolean slim) {
      float px = 1.0F / 16.0F;
      float o = 0.28F * px; // 2nd skin overlay inflation
      int armW = slim ? 3 : 4;
      float armMinX = slim ? -1.5F * px : -2.0F * px;
      float armMaxX = slim ? 1.5F * px : 2.0F * px;
      MODEL.identity().translate(ox, oy, oz).rotateY(rotY);

      dev.nevervisuals.implement.features.modules.cosmetics.emotion.EmoteAnimation.StudioPose pose = null;
      if (isMain && emote != null && !emote.isEmpty()) {
         dev.nevervisuals.implement.features.modules.cosmetics.emotion.EmoteAnimation anim =
            dev.nevervisuals.implement.features.modules.cosmetics.emotion.AnimationLoader.get(emote);
         if (anim != null) {
            pose = anim.sampleForStudio(emoteSec);
         }
      }

      if (pose != null) {
         // Real 3D emote bone poses (exact 1:1 with in-game PlayerModelEmoteMixin!)
         applyMcPart(TMP, MODEL, pose.rightLeg());
         addSkinBox(vb, TMP, -2 * px, -12 * px, -2 * px, 2 * px, 0, 2 * px, 0, 16, 4, 12, 4, 0xFFFFFFFF);
         addSkinBox(vb, TMP, -2 * px - o, -12 * px - o, -2 * px - o, 2 * px + o, o, 2 * px + o, 0, 32, 4, 12, 4, 0xFFFFFFFF);

         applyMcPart(TMP, MODEL, pose.leftLeg());
         addSkinBox(vb, TMP, -2 * px, -12 * px, -2 * px, 2 * px, 0, 2 * px, 16, 48, 4, 12, 4, 0xFFFFFFFF);
         addSkinBox(vb, TMP, -2 * px - o, -12 * px - o, -2 * px - o, 2 * px + o, o, 2 * px + o, 0, 48, 4, 12, 4, 0xFFFFFFFF);

         applyMcPart(BODY_MAT, MODEL, pose.body());
         addSkinBox(vb, BODY_MAT, -4 * px, -12 * px, -2 * px, 4 * px, 0, 2 * px, 16, 16, 8, 12, 4, 0xFFFFFFFF);
         addSkinBox(vb, BODY_MAT, -4 * px - o, -12 * px - o, -2 * px - o, 4 * px + o, o, 2 * px + o, 16, 32, 8, 12, 4, 0xFFFFFFFF);

         // Offset arm boxes outward to match MC PlayerModel (-3..+1 / -1..+3) so they never clip torso
         float rOff = slim ? -0.5F * px : -1.0F * px;
         float lOff = slim ? 0.5F * px : 1.0F * px;
         applyMcPart(RARM_MAT, MODEL, pose.rightArm());
         addSkinBox(vb, RARM_MAT, armMinX + rOff, -10 * px, -2 * px, armMaxX + rOff, 2 * px, 2 * px, 40, 16, armW, 12, 4, 0xFFFFFFFF);
         addSkinBox(vb, RARM_MAT, armMinX + rOff - o, -10 * px - o, -2 * px - o, armMaxX + rOff + o, 2 * px + o, 2 * px + o, 40, 32, armW, 12, 4, 0xFFFFFFFF);

         applyMcPart(TMP, MODEL, pose.leftArm());
         addSkinBox(vb, TMP, armMinX + lOff, -10 * px, -2 * px, armMaxX + lOff, 2 * px, 2 * px, 32, 48, armW, 12, 4, 0xFFFFFFFF);
         addSkinBox(vb, TMP, armMinX + lOff - o, -10 * px - o, -2 * px - o, armMaxX + lOff + o, 2 * px + o, 2 * px + o, 48, 48, armW, 12, 4, 0xFFFFFFFF);

         applyMcPart(HEAD_MAT, MODEL, pose.head());
         addSkinBox(vb, HEAD_MAT, -4 * px, 0, -4 * px, 4 * px, 8 * px, 4 * px, 0, 0, 8, 8, 8, 0xFFFFFFFF);
         addSkinBox(vb, HEAD_MAT, -4 * px - o, -o, -4 * px - o, 4 * px + o, 8 * px + o, 4 * px + o, 32, 0, 8, 8, 8, 0xFFFFFFFF);
         return;
      }

      // Natural idle pose with full 2-layer skin (base + overlay)
      float breathe = Mth.sin(time * 2.1F) * 0.015F;
      float armSwing = Mth.sin(time * 1.5F) * 0.05F;

      addSkinBox(vb, MODEL, -4 * px, 0, -2 * px, 0, 12 * px, 2 * px, 0, 16, 4, 12, 4, 0xFFFFFFFF);
      addSkinBox(vb, MODEL, -4 * px - o, -o, -2 * px - o, o, 12 * px + o, 2 * px + o, 0, 32, 4, 12, 4, 0xFFFFFFFF);
      addSkinBox(vb, MODEL, 0, 0, -2 * px, 4 * px, 12 * px, 2 * px, 16, 48, 4, 12, 4, 0xFFFFFFFF);
      addSkinBox(vb, MODEL, -o, -o, -2 * px - o, 4 * px + o, 12 * px + o, 2 * px + o, 0, 48, 4, 12, 4, 0xFFFFFFFF);

      Matrix4f bodyM = isMain ? BODY_MAT : TMP;
      bodyM.set(MODEL).translate(0, 24 * px + breathe * 0.3F, 0);
      addSkinBox(vb, bodyM, -4 * px, -12 * px, -2 * px, 4 * px, 0, 2 * px, 16, 16, 8, 12, 4, 0xFFFFFFFF);
      addSkinBox(vb, bodyM, -4 * px - o, -12 * px - o, -2 * px - o, 4 * px + o, o, 2 * px + o, 16, 32, 8, 12, 4, 0xFFFFFFFF);

      float idleArmX = slim ? 5.5F * px : 6.0F * px;
      Matrix4f rArmM = isMain ? RARM_MAT : TMP;
      rArmM.set(MODEL).translate(-idleArmX, 22 * px, 0).rotateX(-0.42F + armSwing).rotateZ(-0.08F);
      addSkinBox(vb, rArmM, armMinX, -10 * px, -2 * px, armMaxX, 2 * px, 2 * px, 40, 16, armW, 12, 4, 0xFFFFFFFF);
      addSkinBox(vb, rArmM, armMinX - o, -10 * px - o, -2 * px - o, armMaxX + o, 2 * px + o, 2 * px + o, 40, 32, armW, 12, 4, 0xFFFFFFFF);

      TMP.set(MODEL).translate(idleArmX, 22 * px, 0).rotateX(-armSwing).rotateZ(0.08F);
      addSkinBox(vb, TMP, armMinX, -10 * px, -2 * px, armMaxX, 2 * px, 2 * px, 32, 48, armW, 12, 4, 0xFFFFFFFF);
      addSkinBox(vb, TMP, armMinX - o, -10 * px - o, -2 * px - o, armMaxX + o, 2 * px + o, 2 * px + o, 48, 48, armW, 12, 4, 0xFFFFFFFF);

      Matrix4f headM = isMain ? HEAD_MAT : TMP;
      headM.set(MODEL).translate(0, 24 * px + breathe * 0.4F, 0).rotateY(Mth.sin(time * 0.9F) * 0.14F);
      addSkinBox(vb, headM, -4 * px, 0, -4 * px, 4 * px, 8 * px, 4 * px, 0, 0, 8, 8, 8, 0xFFFFFFFF);
      addSkinBox(vb, headM, -4 * px - o, -o, -4 * px - o, 4 * px + o, 8 * px + o, 4 * px + o, 32, 0, 8, 8, 8, 0xFFFFFFFF);
   }

   private static Identifier resolvePlayerSkin(Minecraft mc) {
      try {
         if (mc.player != null) {
            Identifier s = mc.player.getSkin().body().texturePath();
            if (s != null) {
               return s;
            }
         }
      } catch (Throwable ignored) {
      }
      return STEVE_SKIN;
   }

   private static int resolveGlTexId(Minecraft mc, Identifier id) {
      if (id == null) {
         return 0;
      }
      try {
         AbstractTexture tex = mc.getTextureManager().getTexture(id);
         if (tex != null && tex.getTexture() != null && !tex.getTexture().isClosed()) {
            return RawFramebuffer.textureId(tex.getTexture());
         }
      } catch (Throwable ignored) {
      }
      return 0;
   }

   private static float directionShade(Direction d) {
      if (d == null) return 1.0F;
      return switch (d) {
         case UP -> 1.0F;
         case DOWN -> 0.65F;
         case NORTH, SOUTH -> 0.90F;
         case EAST, WEST -> 0.80F;
      };
   }

   private static void addGlowRing(BufferBuilder vb, float cx, float y, float cz, float rIn, float rOut, float height, int rgb, float alpha, float rot) {
      MODEL.identity();
      int segs = 28;
      int cBot = withAlpha(rgb, alpha);
      int cTop = withAlpha(rgb, 0.0F);
      for (int i = 0; i < segs; i++) {
         double a0 = rot + Math.PI * 2.0 * i / segs;
         double a1 = rot + Math.PI * 2.0 * (i + 1) / segs;
         float x0 = cx + (float)Math.cos(a0) * rOut;
         float z0 = cz + (float)Math.sin(a0) * rOut;
         float x1 = cx + (float)Math.cos(a1) * rOut;
         float z1 = cz + (float)Math.sin(a1) * rOut;
         vb.addVertex(MODEL, x0, y, z0).setColor(cBot);
         vb.addVertex(MODEL, x1, y, z1).setColor(cBot);
         vb.addVertex(MODEL, x1, y + height, z1).setColor(cTop);
         vb.addVertex(MODEL, x0, y + height, z0).setColor(cTop);
      }
   }

   private static void addFloorRing(BufferBuilder vb, float cx, float y, float cz, float rIn, float rOut, int rgb, float alpha) {
      MODEL.identity();
      int segs = 32;
      int col = withAlpha(rgb, alpha);
      for (int i = 0; i < segs; i++) {
         double a0 = Math.PI * 2.0 * i / segs;
         double a1 = Math.PI * 2.0 * (i + 1) / segs;
         float c0 = (float)Math.cos(a0), s0 = (float)Math.sin(a0);
         float c1 = (float)Math.cos(a1), s1 = (float)Math.sin(a1);
         vb.addVertex(MODEL, cx + c0 * rIn, y, cz + s0 * rIn).setColor(col);
         vb.addVertex(MODEL, cx + c1 * rIn, y, cz + s1 * rIn).setColor(col);
         vb.addVertex(MODEL, cx + c1 * rOut, y, cz + s1 * rOut).setColor(col);
         vb.addVertex(MODEL, cx + c0 * rOut, y, cz + s0 * rOut).setColor(col);
      }
   }

   private static void addFloorTexturedQuad(BufferBuilder vb, float cx, float y, float cz, float half, float rot, int argb) {
      MODEL.identity().translate(cx, y, cz).rotateY(rot);
      vb.addVertex(MODEL, -half, 0.0F, -half).setUv(0.0F, 0.0F).setColor(argb);
      vb.addVertex(MODEL, -half, 0.0F, half).setUv(0.0F, 1.0F).setColor(argb);
      vb.addVertex(MODEL, half, 0.0F, half).setUv(1.0F, 1.0F).setColor(argb);
      vb.addVertex(MODEL, half, 0.0F, -half).setUv(1.0F, 0.0F).setColor(argb);
   }

   private static void addBillboard(
      BufferBuilder vb, float x, float y, float z, float half,
      float rx, float ry, float rz, float ux, float uy, float uz, int argb
   ) {
      MODEL.identity();
      vb.addVertex(MODEL, x - rx * half - ux * half, y - ry * half - uy * half, z - rz * half - uz * half).setUv(0.0F, 1.0F).setColor(argb);
      vb.addVertex(MODEL, x + rx * half - ux * half, y + ry * half - uy * half, z + rz * half - uz * half).setUv(1.0F, 1.0F).setColor(argb);
      vb.addVertex(MODEL, x + rx * half + ux * half, y + ry * half + uy * half, z + rz * half + uz * half).setUv(1.0F, 0.0F).setColor(argb);
      vb.addVertex(MODEL, x - rx * half + ux * half, y - ry * half + uy * half, z - rz * half + uz * half).setUv(0.0F, 0.0F).setColor(argb);
   }

   private static void addRotatedBillboard(
      BufferBuilder vb, float x, float y, float z, float half, float angle,
      float rx, float ry, float rz, float ux, float uy, float uz, int argb
   ) {
      float c = Mth.cos(angle), s = Mth.sin(angle);
      float rrx = (rx * c + ux * s) * half;
      float rry = (ry * c + uy * s) * half;
      float rrz = (rz * c + uz * s) * half;
      float uux = (-rx * s + ux * c) * half;
      float uuy = (-ry * s + uy * c) * half;
      float uuz = (-rz * s + uz * c) * half;
      MODEL.identity();
      vb.addVertex(MODEL, x - rrx - uux, y - rry - uuy, z - rrz - uuz).setUv(0.0F, 1.0F).setColor(argb);
      vb.addVertex(MODEL, x + rrx - uux, y + rry - uuy, z + rrz - uuz).setUv(1.0F, 1.0F).setColor(argb);
      vb.addVertex(MODEL, x + rrx + uux, y + rry + uuy, z + rrz + uuz).setUv(1.0F, 0.0F).setColor(argb);
      vb.addVertex(MODEL, x - rrx + uux, y - rry + uuy, z - rrz + uuz).setUv(0.0F, 0.0F).setColor(argb);
   }

   private static void addFlatQuad(BufferBuilder vb, float x1, float y, float z1, float x2, float y2, float z2, int argb) {
      MODEL.identity();
      vb.addVertex(MODEL, x1, y, z1).setColor(argb);
      vb.addVertex(MODEL, x1, y, z2).setColor(argb);
      vb.addVertex(MODEL, x2, y, z2).setColor(argb);
      vb.addVertex(MODEL, x2, y, z1).setColor(argb);
   }

   private static void addShadedBox(
      BufferBuilder vb, Matrix4f m,
      float x1, float y1, float z1, float x2, float y2, float z2,
      int topColor, int sideColor
   ) {
      int cTop = topColor;
      int cBot = shiftCol(sideColor, 0.62F);
      int cFront = shiftCol(topColor, 0.90F);
      int cBack = shiftCol(sideColor, 0.80F);
      int cLR = shiftCol(sideColor, 0.84F);

      vb.addVertex(m, x1, y2, z1).setColor(cTop);
      vb.addVertex(m, x1, y2, z2).setColor(cTop);
      vb.addVertex(m, x2, y2, z2).setColor(cTop);
      vb.addVertex(m, x2, y2, z1).setColor(cTop);

      vb.addVertex(m, x1, y1, z2).setColor(cBot);
      vb.addVertex(m, x1, y1, z1).setColor(cBot);
      vb.addVertex(m, x2, y1, z1).setColor(cBot);
      vb.addVertex(m, x2, y1, z2).setColor(cBot);

      vb.addVertex(m, x1, y1, z2).setColor(cFront);
      vb.addVertex(m, x2, y1, z2).setColor(cFront);
      vb.addVertex(m, x2, y2, z2).setColor(cFront);
      vb.addVertex(m, x1, y2, z2).setColor(cFront);

      vb.addVertex(m, x2, y1, z1).setColor(cBack);
      vb.addVertex(m, x1, y1, z1).setColor(cBack);
      vb.addVertex(m, x1, y2, z1).setColor(cBack);
      vb.addVertex(m, x2, y2, z1).setColor(cBack);

      vb.addVertex(m, x2, y1, z2).setColor(cLR);
      vb.addVertex(m, x2, y1, z1).setColor(cLR);
      vb.addVertex(m, x2, y2, z1).setColor(cLR);
      vb.addVertex(m, x2, y2, z2).setColor(cLR);

      vb.addVertex(m, x1, y1, z1).setColor(cLR);
      vb.addVertex(m, x1, y1, z2).setColor(cLR);
      vb.addVertex(m, x1, y2, z2).setColor(cLR);
      vb.addVertex(m, x1, y2, z1).setColor(cLR);
   }

   private static void addSkinBox(
      BufferBuilder vb, Matrix4f m,
      float x1, float y1, float z1, float x2, float y2, float z2,
      int u, int v, int w, int h, int d, int argb
   ) {
      float inv = 1.0F / 64.0F;
      emitFaceUV(vb, m, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, (u + d) * inv, (v + d + h) * inv, (u + d + w) * inv, (v + d) * inv, shiftCol(argb, 1.0F));
      emitFaceUV(vb, m, x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1, (u + d + w + d) * inv, (v + d + h) * inv, (u + d + w + d + w) * inv, (v + d) * inv, shiftCol(argb, 0.85F));
      emitFaceUV(vb, m, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, u * inv, (v + d + h) * inv, (u + d) * inv, (v + d) * inv, shiftCol(argb, 0.88F));
      emitFaceUV(vb, m, x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2, (u + d + w) * inv, (v + d + h) * inv, (u + d + w + d) * inv, (v + d) * inv, shiftCol(argb, 0.88F));
      // Fixed top & bottom face vertex order so UVs map X->U (width) and Z->V (depth) without 90-degree rotation!
      emitFaceUV(vb, m, x1, y2, z2, x2, y2, z2, x2, y2, z1, x1, y2, z1, (u + d) * inv, (v + d) * inv, (u + d + w) * inv, v * inv, shiftCol(argb, 1.0F));
      emitFaceUV(vb, m, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, (u + d + w) * inv, v * inv, (u + d + w + w) * inv, (v + d) * inv, shiftCol(argb, 0.72F));
   }

   private static void emitFaceUV(
      BufferBuilder vb, Matrix4f m,
      float ax, float ay, float az, float bx, float by, float bz,
      float cx, float cy, float cz, float dx, float dy, float dz,
      float u0, float v1, float u1, float v0, int argb
   ) {
      vb.addVertex(m, ax, ay, az).setUv(u0, v1).setColor(argb);
      vb.addVertex(m, bx, by, bz).setUv(u1, v1).setColor(argb);
      vb.addVertex(m, cx, cy, cz).setUv(u1, v0).setColor(argb);
      vb.addVertex(m, dx, dy, dz).setUv(u0, v0).setColor(argb);
   }

   private static int withAlpha(int rgb, float alpha) {
      int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
      return (a << 24) | (rgb & 0x00FFFFFF);
   }

   private static int shiftCol(int argb, float f) {
      int a = (argb >>> 24) & 0xFF;
      int r = Math.min(255, Math.max(0, Math.round(((argb >> 16) & 0xFF) * f)));
      int g = Math.min(255, Math.max(0, Math.round(((argb >> 8) & 0xFF) * f)));
      int b = Math.min(255, Math.max(0, Math.round((argb & 0xFF) * f)));
      return (a << 24) | (r << 16) | (g << 8) | b;
   }
}
