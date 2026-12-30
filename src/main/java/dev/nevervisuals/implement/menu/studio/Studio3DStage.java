package dev.nevervisuals.implement.menu.studio;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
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
import dev.nevervisuals.implement.features.modules.cosmetics.ChinaHat;
import dev.nevervisuals.implement.features.modules.cosmetics.ExtraCosmetics;
import dev.nevervisuals.implement.features.modules.cosmetics.Halo;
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
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL33;

/**
 * Clean matte dark obsidian 3D Studio viewport for offline previewing of cosmetics & visual effects.
 * Uses the exact same cubic models from HatMesh, CatModel & WeaponCharmRenderer.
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

   private static final Matrix4f PROJ = new Matrix4f();
   private static final Matrix4f VIEW = new Matrix4f();
   private static final Matrix4f MODEL = new Matrix4f();
   private static final Matrix4f TMP = new Matrix4f();

   public enum FocusMode {
      CHARACTER,
      CHARM_CLOSEUP,
      COMBAT_DUEL
   }

   private float camYaw = 22.0F;
   private float camPitch = 12.0F;
   private float camDist = 3.55F;
   private float targetYaw = 22.0F;
   private float targetPitch = 12.0F;
   private float targetDist = 3.55F;
   private float targetFocusX = 0.0F;
   private float targetFocusY = 0.96F;
   private float focusX = 0.0F;
   private float focusY = 0.96F;

   private float animTime = 0.0F;
   private float effectBurstTime = 0.0F;
   private float charmVelZ = 0.0F;
   private float charmAngZ = 0.0F;
   private FocusMode mode = FocusMode.CHARACTER;
   private String previewEmote = null;

   public void setFocusMode(FocusMode mode) {
      if (this.mode == mode) {
         return;
      }
      this.mode = mode;
      switch (mode) {
         case CHARM_CLOSEUP -> {
            this.targetYaw = -34.0F;
            this.targetPitch = 10.0F;
            this.targetDist = 1.68F;
            this.targetFocusX = -0.38F;
            this.targetFocusY = 1.06F;
         }
         case COMBAT_DUEL -> {
            this.targetYaw = 18.0F;
            this.targetPitch = 15.0F;
            this.targetDist = 4.6F;
            this.targetFocusX = 0.72F;
            this.targetFocusY = 1.02F;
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
      this.targetDist = Mth.clamp(this.targetDist - (float)vertical * 0.28F, 1.35F, 6.8F);
   }

   public void render(float sw, float sh, float dt, int accentArgb, String activeEffectModule) {
      this.animTime += dt;
      if (this.effectBurstTime > 0.0F) {
         this.effectBurstTime += dt;
         if (this.effectBurstTime > 3.2F) {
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

      try (RawGlState ignoredState = RawGlState.capture(); RawFramebuffer.Binding ignoredFb = RawFramebuffer.bind(target)) {
         GL11.glClearDepth(1.0);
         GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
         GL11.glEnable(GL11.GL_DEPTH_TEST);
         GL11.glDepthFunc(GL11.GL_LEQUAL);
         GL11.glDepthMask(true);
         GL11.glDisable(GL11.GL_CULL_FACE);
         GL11.glEnable(GL11.GL_BLEND);
         GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
         GLCompat.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

         // PASS 1: Matte floor grid, soft contact shadow, pedestal
         LegacyShaderProgram pc = LegacyShaderProgram.bind(POS_COL_KEY);
         pc.setMatrices(VIEW, PROJ);
         BufferBuilder floorVb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
         buildStudioFloor(floorVb, accentArgb);
         MeshData floorMesh = floorVb.build();
         if (floorMesh != null) {
            RawShaderDraw.drawWithoutClearing(floorMesh);
         }

         // PASS 2: Real textured 3D player model (+ optional target dummy)
         int skinGlId = resolveSkinGlId(mc);
         if (skinGlId > 0) {
            LegacyShaderProgram tc = LegacyShaderProgram.bind(TEX_COL_KEY);
            tc.setMatrices(VIEW, PROJ);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL33.glBindSampler(0, 0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, skinGlId);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            tc.getUniform("Sampler0").set(0);

            BufferBuilder pb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            buildPlayerModel(pb, 0.0F, 0.0F, 0.0F, this.animTime, this.previewEmote, true);
            if (this.mode == FocusMode.COMBAT_DUEL) {
               buildPlayerModel(pb, 1.48F, 0.0F, -0.15F, this.animTime + 1.2F, null, false);
            }
            MeshData playerMesh = pb.build();
            if (playerMesh != null) {
               RawShaderDraw.drawWithoutClearing(playerMesh);
            }
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
         }

         // PASS 3: Cosmetics (Hats, Halo, Wings, Cape, Cubic Pet, 1:1 Sword + Weapon Charm) & Visual Effects
         LegacyShaderProgram pc2 = LegacyShaderProgram.bind(POS_COL_KEY);
         pc2.setMatrices(VIEW, PROJ);
         BufferBuilder cb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

         buildEquippedCosmetics(cb, accentArgb);
         buildActiveEffects(cb, accentArgb, activeEffectModule);

         MeshData accMesh = cb.build();
         if (accMesh != null) {
            RawShaderDraw.drawWithoutClearing(accMesh);
         }

         LegacyShaderProgram.restoreEngineProgram();
      } catch (Throwable ignored) {
      }
   }

   private void buildStudioFloor(BufferBuilder vb, int accentArgb) {
      // Subtle matte studio pedestal disc
      MODEL.identity();
      addShadedBox(vb, MODEL, -1.6F, -0.05F, -1.6F, 1.6F, 0.0F, 1.6F, 0xFF15161F, 0xFF101119);
      if (this.mode == FocusMode.COMBAT_DUEL) {
         addShadedBox(vb, MODEL, 0.45F, -0.05F, -1.35F, 2.5F, 0.0F, 1.15F, 0xFF15161F, 0xFF101119);
      }
      // Subtle neutral grid lines (NO mega neon glow!)
      int gridCol = 0x1AFFFFFF;
      for (int i = -5; i <= 5; i++) {
         float pos = i * 0.65F;
         float half = 3.25F;
         addFlatQuad(vb, pos - 0.008F, 0.002F, -half, pos + 0.008F, 0.002F, half, gridCol);
         addFlatQuad(vb, -half, 0.002F, pos - 0.008F, half, 0.002F, pos + 0.008F, gridCol);
      }
      // Soft contact shadow under player
      addFlatQuad(vb, -0.36F, 0.004F, -0.28F, 0.36F, 0.004F, 0.28F, 0x66000000);
      if (this.mode == FocusMode.COMBAT_DUEL) {
         addFlatQuad(vb, 1.48F - 0.36F, 0.004F, -0.15F - 0.28F, 1.48F + 0.36F, 0.004F, -0.15F + 0.28F, 0x66000000);
      }
   }

   private void buildEquippedCosmetics(BufferBuilder vb, int accentArgb) {
      float px = 1.0F / 16.0F;
      float breathe = Mth.sin(this.animTime * 2.0F) * 0.015F;

      // 1. Hats (ChinaHat or ExtraCosmetics)
      ChinaHat chinaHat = ChinaHat.getInstance();
      ExtraCosmetics extra = ExtraCosmetics.getInstance();
      String activeHatStyle = null;
      int hatTint = accentArgb;
      float hatScale = 1.0F;
      if (chinaHat != null && chinaHat.isEnabled()) {
         String s = chinaHat.getHatStyle().getSelected();
         activeHatStyle = switch (s) {
            case "ChinaHat 3D", "ChinaHat" -> "China Hat";
            case "TopHat" -> "Top Hat";
            case "Wizard" -> "Witch Hat";
            case "DevilHorns" -> "Devil Horns";
            case "CatEars" -> "Cat Ears";
            case "FoxEars" -> "Fox Ears";
            case "BunnyEars" -> "Bunny Ears";
            case "SantaHat" -> "Santa Hat";
            case "CowboyHat" -> "Cowboy Hat";
            default -> s;
         };
         int[] custom = chinaHat.getCustomColors();
         hatTint = (custom != null && custom.length > 0) ? custom[0] : accentArgb;
      } else if (extra != null && extra.isEnabled()) {
         activeHatStyle = extra.style.getSelected();
         hatTint = extra.color.getColor();
         hatScale = extra.size.getValue();
      }
      if (activeHatStyle != null) {
         List<HatMesh.VoxelBox> boxes = HatMesh.buildStudioBoxes(activeHatStyle, hatTint, this.animTime);
         MODEL.identity().translate(0.0F, 32 * px + breathe * 0.4F, 0.0F).scale(hatScale, hatScale, hatScale);
         for (HatMesh.VoxelBox b : boxes) {
            addShadedBox(vb, MODEL, b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2(), b.argb(), b.argb());
         }
      }

      // 2. 3D Cubic / Square Halo
      Halo halo = Halo.getInstance();
      if (halo != null && halo.isEnabled()) {
         String hs = halo.style.getSelected();
         int c1 = "Nimb".equals(hs) ? halo.getNimbColor1()
            : (halo.rainbow.isValue() ? ColorUtil.rainbow(8, 0, 0.7F, 1.0F, 1.0F) : halo.color.getColor());
         int c2 = "Nimb".equals(hs) ? halo.getNimbColor2() : shiftCol(c1, 1.25F);
         float sz = "Nimb".equals(hs) ? halo.nimbRadius.getValue() / 0.45F : halo.radius.getValue();
         float hy = "Crown".equals(hs)
            ? (32.0F * px + breathe * 0.4F)
            : (34.5F * px + halo.height.getValue() * 0.25F + Mth.sin(this.animTime * 2.4F) * 0.025F);
         MODEL.identity().translate(0.0F, hy, 0.0F);
         if (!"Crown".equals(hs)) {
            MODEL.rotateY(this.animTime * halo.rotateSpeed.getValue() * 0.75F);
            if ("Halo".equals(hs)) {
               MODEL.rotateX(0.14F + Mth.sin(this.animTime * 1.2F) * 0.04F);
            }
         }
         List<HatMesh.VoxelBox> hBoxes = HaloMesh.buildStudioBoxes(hs, c1, c2, sz, this.animTime);
         for (HatMesh.VoxelBox b : hBoxes) {
            addShadedBox(vb, MODEL, b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2(), b.argb(), b.argb());
         }
      }

      // 3. Cape
      Cape cape = Cape.getInstance();
      if (cape != null && cape.isEnabled()) {
         int c1 = cape.primaryColor.getColor();
         int c2 = cape.secondaryColor.getColor();
         float sz = cape.size.getValue();
         float swing = 0.16F + Mth.sin(this.animTime * 2.0F) * 0.05F;
         MODEL.identity().translate(0.0F, 23 * px, -2.2F * px).rotateX(-swing).scale(sz, sz, sz);
         addShadedBox(vb, MODEL, -4.6F * px, -15.0F * px, -0.9F * px, 4.6F * px, 0.0F, 0.0F, c1, shiftCol(c1, 0.82F));
         addShadedBox(vb, MODEL, -3.2F * px, -14.2F * px, -1.0F * px, 3.2F * px, -7.0F * px, -0.85F * px, c2, c2);
      }

      // 4. Wings
      Wings wings = Wings.getInstance();
      if (wings != null && wings.isEnabled()) {
         String ws = wings.style.getSelected();
         int wc = switch (ws) {
            case "Phoenix" -> 0xFFF97316;
            case "Void" -> 0xFF6D28D9;
            case "Frost" -> 0xFF67E8F9;
            case "Demon" -> 0xFF991B1B;
            default -> wings.color.getColor();
         };
         int wcDark = shiftCol(wc, 0.72F);
         float sz = wings.size.getValue();
         float flap = Mth.sin(this.animTime * wings.flapSpeed.getValue() * 2.4F) * 0.22F;
         for (int s = -1; s <= 1; s += 2) {
            MODEL.identity()
               .translate(s * 2.8F * px, 20.5F * px, -2.4F * px)
               .rotateY(s * (0.48F + flap))
               .rotateZ(-s * 0.12F)
               .scale(sz, sz, sz);
            float xA = s < 0 ? -1.0F : 0.0F;
            float xB = s < 0 ? 0.0F : 1.0F;
            // Multi-feather stepped cubic wings
            addShadedBox(vb, MODEL, xA * 0.92F, 0.08F, -0.025F, xB * 0.92F, 0.28F, 0.025F, wc, wcDark);
            addShadedBox(vb, MODEL, xA * 0.78F, -0.10F, -0.02F, xB * 0.78F, 0.10F, 0.02F, wcDark, shiftCol(wcDark, 0.8F));
            addShadedBox(vb, MODEL, xA * 0.56F, -0.28F, -0.018F, xB * 0.56F, -0.08F, 0.018F, wc, wcDark);
            addShadedBox(vb, MODEL, xA * 0.34F, -0.44F, -0.015F, xB * 0.34F, -0.26F, 0.015F, wcDark, shiftCol(wcDark, 0.8F));
         }
      }

      // 5. Cubic 3D Pet beside player
      Pet pet = Pet.getInstance();
      if (pet != null && pet.isEnabled()) {
         CatModel.StudioPetData pd = CatModel.getStudioData(pet.style.getSelected());
         float ps = pet.scale.getValue() * (pet.baby.isValue() ? 0.032F : 0.044F);
         MODEL.identity().translate(-0.88F, 0.0F, 0.32F).rotateY(0.45F).scale(ps, ps, ps);
         // 4 paws
         for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
               TMP.set(MODEL).translate(sx * 2.95F, 3.2F, sz * 4.5F);
               for (CatModel.VoxelBox b : pd.foot()) {
                  addShadedBox(vb, TMP, b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2(), b.argb(), b.argb());
               }
            }
         }
         // Torso
         for (CatModel.VoxelBox b : pd.torso()) {
            addShadedBox(vb, MODEL, b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2(), b.argb(), b.argb());
         }
         // Wagging tail
         TMP.set(MODEL).translate(0.0F, 9.2F, -6.4F).rotateZ((float)Math.toRadians(22.0F * Mth.sin(this.animTime * 3.2F))).rotateX(-0.52F);
         for (CatModel.VoxelBox b : pd.tail()) {
            addShadedBox(vb, TMP, b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2(), b.argb(), b.argb());
         }
         // Bobbing head
         TMP.set(MODEL).translate(0.0F, 13.0F + 0.22F * Mth.sin(this.animTime * 3.0F), 6.0F)
            .rotateZ((float)Math.toRadians(pd.tiltDeg() + 2.0F * Mth.sin(this.animTime * 2.0F)))
            .rotateY((float)Math.toRadians(9.0F * Mth.sin(this.animTime * 1.5F)));
         for (CatModel.VoxelBox b : pd.head()) {
            addShadedBox(vb, TMP, b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2(), b.argb(), b.argb());
         }
      }

      // 6. Held 3D Diamond Sword + Exact 1:1 Weapon Charm & Dark-Iron Ring
      WeaponCharms wc = WeaponCharms.getInstance();
      if (wc != null && wc.isEnabled() || this.mode == FocusMode.CHARM_CLOSEUP || this.mode == FocusMode.COMBAT_DUEL) {
         MODEL.identity().translate(-6 * px, 13.0F * px, 3.0F * px).rotateX(-0.55F).rotateY(-0.22F).rotateZ(0.18F);
         // Sword handle
         addShadedBox(vb, MODEL, -0.032F, -0.10F, -0.032F, 0.032F, 0.14F, 0.032F, 0xFF5A3921, 0xFF422816);
         // Crossguard
         addShadedBox(vb, MODEL, -0.16F, 0.13F, -0.042F, 0.16F, 0.20F, 0.042F, 0xFF1F7A72, 0xFF14544F);
         // Diamond blade
         addShadedBox(vb, MODEL, -0.055F, 0.20F, -0.025F, 0.055F, 0.88F, 0.025F, 0xFF52F5E5, 0xFF21B8AA);
         addShadedBox(vb, MODEL, -0.035F, 0.88F, -0.022F, 0.035F, 0.96F, 0.022F, 0xFF8CFFF4, 0xFF33CFC0);

         if (wc != null && wc.isEnabled()) {
            float cs = wc.scale.getValue() * 0.115F;
            boolean showChain = wc.showChain.isValue();
            List<WeaponCharmRenderer.Box> ring = WeaponCharmRenderer.getRingBoxes();
            List<WeaponCharmRenderer.Box> charm = WeaponCharmRenderer.getCharmBoxes(wc.charm.getSelected());

            TMP.set(MODEL).translate(-0.11F, 0.16F, 0.01F);
            if (showChain) {
               Matrix4f rMat = new Matrix4f(TMP).scale(cs, cs, cs);
               for (WeaponCharmRenderer.Box b : ring) {
                  addShadedBox(vb, rMat, b.x1(), b.y1(), b.z1(), b.x2(), b.y2(), b.z2(), b.argb(), b.argb());
               }
            }
            TMP.rotateZ((float)Math.toRadians(this.charmAngZ)).scale(cs, cs, cs);
            float dropY = showChain ? -0.92F : -0.25F;
            if (showChain) {
               addShadedBox(vb, TMP, -0.11F, -0.36F, -0.07F, 0.11F, -0.26F, 0.07F, 0xFFD9E0EC, 0xFFBAC2D0);
               addShadedBox(vb, TMP, -0.11F, -0.60F, -0.06F, -0.03F, -0.26F, 0.06F, 0xFFBAC2D0, 0xFF9AA3B3);
               addShadedBox(vb, TMP, 0.03F, -0.60F, -0.06F, 0.11F, -0.26F, 0.06F, 0xFFBAC2D0, 0xFF9AA3B3);
            }
            for (WeaponCharmRenderer.Box b : charm) {
               addShadedBox(vb, TMP, b.x1(), b.y1() + dropY, b.z1(), b.x2(), b.y2() + dropY, b.z2(), b.argb(), b.argb());
            }
         }
      }
   }

   private void buildActiveEffects(BufferBuilder vb, int accentArgb, String activeEffectModule) {
      int acc = accentArgb | 0xFF000000;

      // TargetRender around dummy
      TargetRender tr = TargetRender.getInstance();
      if (this.mode == FocusMode.COMBAT_DUEL && tr != null && tr.isEnabled()) {
         float tx = 1.48F;
         float tz = -0.15F;
         float ry = 0.95F + Mth.sin(this.animTime * 2.4F) * 0.65F;
         int segs = 24;
         float rad = 0.56F;
         MODEL.identity().translate(tx, ry, tz).rotateY(this.animTime * 1.8F);
         for (int i = 0; i < segs; i++) {
            double a = Math.PI * 2.0 * i / segs;
            float rx = (float)Math.cos(a) * rad;
            float rz = (float)Math.sin(a) * rad;
            addShadedBox(vb, MODEL, rx - 0.035F, -0.025F, rz - 0.035F, rx + 0.035F, 0.025F, rz + 0.035F, acc, acc);
         }
         // Orbiting soul cubes
         for (int i = 0; i < 4; i++) {
            double a = this.animTime * 2.6F + i * (Math.PI * 0.5);
            float sx = tx + (float)Math.cos(a) * 0.62F;
            float sz = tz + (float)Math.sin(a) * 0.62F;
            float sy = 1.05F + Mth.sin(this.animTime * 3.0F + i * 1.6F) * 0.45F;
            MODEL.identity().translate(sx, sy, sz).rotateY(this.animTime * 3.0F).rotateX(this.animTime * 2.0F);
            addShadedBox(vb, MODEL, -0.06F, -0.06F, -0.06F, 0.06F, 0.06F, 0.06F, acc, acc);
         }
      }

      // KillEffect preview on dummy (looping or manually triggered)
      KillEffect ke = KillEffect.getInstance();
      if (this.mode == FocusMode.COMBAT_DUEL && (ke != null && ke.isEnabled() || "KillEffect".equals(activeEffectModule))) {
         float t = this.effectBurstTime > 0.0F ? (this.effectBurstTime / 3.0F) : ((this.animTime * 0.42F) % 1.0F);
         float tx = 1.48F;
         float tz = -0.15F;
         int alpha = Math.round(Mth.clamp(1.0F - t * 0.7F, 0.0F, 1.0F) * 230.0F);
         int ec = (alpha << 24) | (acc & 0x00FFFFFF);
         // Rising voxel burst / pillar
         MODEL.identity().translate(tx, 0.0F, tz);
         float ph = t * 2.8F;
         addShadedBox(vb, MODEL, -0.18F * (1.0F - t * 0.5F), 0.0F, -0.18F * (1.0F - t * 0.5F),
            0.18F * (1.0F - t * 0.5F), ph, 0.18F * (1.0F - t * 0.5F), ec, ec);
         for (int i = 0; i < 10; i++) {
            double a = i * (Math.PI * 2.0 / 10.0) + t * 2.5;
            float dist = t * 1.15F;
            float px = tx + (float)Math.cos(a) * dist;
            float pz = tz + (float)Math.sin(a) * dist;
            float py = 0.9F + (float)Math.sin(t * Math.PI) * 1.15F - (i % 3) * 0.18F;
            MODEL.identity().translate(px, py, pz).rotateY(t * 6.0F);
            addShadedBox(vb, MODEL, -0.055F, -0.055F, -0.055F, 0.055F, 0.055F, 0.055F, ec, ec);
         }
      }

      // HitParticles / HitBubbles / HitWaves / Souls preview
      boolean hitActive = (HitParticles.getInstance() != null && HitParticles.getInstance().isEnabled())
         || (HitBubbles.getInstance() != null && HitBubbles.getInstance().isEnabled())
         || (HitWaves.getInstance() != null && HitWaves.getInstance().isEnabled())
         || (Souls.getInstance() != null && Souls.getInstance().isEnabled());
      if (this.mode == FocusMode.COMBAT_DUEL && hitActive) {
         float tx = 1.48F;
         float tz = -0.15F;
         for (int i = 0; i < 8; i++) {
            float phase = (this.animTime * 0.85F + i * 0.125F) % 1.0F;
            double a = i * 0.785 + this.animTime * 0.8;
            float r = phase * 0.85F;
            float py = 1.0F + Mth.sin(phase * (float)Math.PI) * 0.65F;
            int aCol = (Math.round((1.0F - phase) * 220.0F) << 24) | (acc & 0x00FFFFFF);
            MODEL.identity().translate(tx + (float)Math.cos(a) * r, py, tz + (float)Math.sin(a) * r).rotateY(phase * 5.0F);
            addShadedBox(vb, MODEL, -0.045F, -0.045F, -0.045F, 0.045F, 0.045F, 0.045F, aCol, aCol);
         }
      }

      // JumpCircles expanding rings beneath player
      JumpCircles jc = JumpCircles.getInstance();
      if (jc != null && jc.isEnabled() || "JumpCircles".equals(activeEffectModule)) {
         for (int ring = 0; ring < 2; ring++) {
            float phase = (this.animTime * 0.62F + ring * 0.5F) % 1.0F;
            float rad = 0.25F + phase * 1.15F;
            int aCol = (Math.round((1.0F - phase) * 200.0F) << 24) | (acc & 0x00FFFFFF);
            int segs = 24;
            MODEL.identity().translate(0.0F, 0.02F, 0.0F);
            for (int i = 0; i < segs; i++) {
               double a = Math.PI * 2.0 * i / segs;
               float rx = (float)Math.cos(a) * rad;
               float rz = (float)Math.sin(a) * rad;
               addShadedBox(vb, MODEL, rx - 0.03F, 0.0F, rz - 0.03F, rx + 0.03F, 0.02F, rz + 0.03F, aCol, aCol);
            }
         }
      }

      // Trails curved ribbon floating behind player
      Trails trails = Trails.getInstance();
      if (trails != null && trails.isEnabled() || "Trails".equals(activeEffectModule)) {
         for (int i = 0; i < 18; i++) {
            float age = i / 18.0F;
            double a = this.animTime * 1.8 - age * 2.6;
            float rx = (float)Math.cos(a) * 0.92F;
            float rz = (float)Math.sin(a) * 0.92F;
            float ry = 0.45F + age * 0.9F + Mth.sin(this.animTime * 2.2F - age * 4.0F) * 0.14F;
            int aCol = (Math.round((1.0F - age) * 210.0F) << 24) | (acc & 0x00FFFFFF);
            MODEL.identity().translate(rx, ry, rz);
            addShadedBox(vb, MODEL, -0.03F, -0.06F, -0.03F, 0.03F, 0.06F, 0.03F, aCol, aCol);
         }
      }
   }

   private static void buildPlayerModel(BufferBuilder vb, float ox, float oy, float oz, float time, String emote, boolean isMain) {
      float px = 1.0F / 16.0F;
      float breathe = Mth.sin(time * 2.1F) * 0.02F;
      float armSwing = Mth.sin(time * 1.5F) * 0.06F;
      boolean wave = isMain && emote != null && !emote.isEmpty();

      MODEL.identity().translate(ox, oy, oz).rotateY(isMain ? 0.0F : -2.65F);

      // Legs
      addSkinBox(vb, MODEL, -4 * px, 0, -2 * px, 0, 12 * px, 2 * px, 0, 16, 4, 12, 4, 0xFFFFFFFF);
      addSkinBox(vb, MODEL, 0, 0, -2 * px, 4 * px, 12 * px, 2 * px, 16, 48, 4, 12, 4, 0xFFFFFFFF);
      // Torso
      addSkinBox(vb, MODEL, -4 * px, 12 * px, -2 * px, 4 * px, 24 * px + breathe * 0.3F, 2 * px, 16, 16, 8, 12, 4, 0xFFFFFFFF);
      // Right arm (raises smoothly when holding sword or emoting)
      TMP.set(MODEL).translate(-6 * px, 22 * px, 0)
         .rotateX(wave ? -2.2F + Mth.sin(time * 6.0F) * 0.35F : -0.45F + armSwing)
         .rotateZ(-0.08F);
      addSkinBox(vb, TMP, -2 * px, -10 * px, -2 * px, 2 * px, 2 * px, 2 * px, 40, 16, 4, 12, 4, 0xFFFFFFFF);
      // Left arm
      TMP.set(MODEL).translate(6 * px, 22 * px, 0)
         .rotateX(wave ? -0.6F + Mth.cos(time * 4.5F) * 0.4F : -armSwing)
         .rotateZ(0.08F);
      addSkinBox(vb, TMP, -2 * px, -10 * px, -2 * px, 2 * px, 2 * px, 2 * px, 32, 48, 4, 12, 4, 0xFFFFFFFF);
      // Head + outer hat layer
      TMP.set(MODEL).translate(0, 24 * px + breathe * 0.4F, 0).rotateY(Mth.sin(time * 0.9F) * 0.14F);
      addSkinBox(vb, TMP, -4 * px, 0, -4 * px, 4 * px, 8 * px, 4 * px, 0, 0, 8, 8, 8, 0xFFFFFFFF);
      addSkinBox(vb, TMP, -4.28F * px, -0.28F * px, -4.28F * px, 4.28F * px, 8.28F * px, 4.28F * px, 32, 0, 8, 8, 8, 0xFFFFFFFF);
   }

   private static int resolveSkinGlId(Minecraft mc) {
      Identifier skinId = STEVE_SKIN;
      try {
         if (mc.player != null) {
            Identifier s = mc.player.getSkin().body().texturePath();
            if (s != null) {
               skinId = s;
            }
         }
      } catch (Throwable ignored) {
      }
      try {
         AbstractTexture tex = mc.getTextureManager().getTexture(skinId);
         if (tex != null && tex.getTexture() != null && !tex.getTexture().isClosed()) {
            return RawFramebuffer.textureId(tex.getTexture());
         }
      } catch (Throwable ignored) {
      }
      return 0;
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
      emitFaceUV(vb, m, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, (u + d) * inv, v * inv, (u + d + w) * inv, (v + d) * inv, shiftCol(argb, 1.0F));
      emitFaceUV(vb, m, x1, y1, z2, x1, y1, z1, x2, y1, z1, x2, y1, z2, (u + d + w) * inv, (v + d) * inv, (u + d + w + w) * inv, v * inv, shiftCol(argb, 0.72F));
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

   private static int shiftCol(int argb, float f) {
      int a = (argb >>> 24) & 0xFF;
      int r = Math.min(255, Math.max(0, Math.round(((argb >> 16) & 0xFF) * f)));
      int g = Math.min(255, Math.max(0, Math.round(((argb >> 8) & 0xFF) * f)));
      int b = Math.min(255, Math.max(0, Math.round((argb & 0xFF) * f)));
      return (a << 24) | (r << 16) | (g << 8) | b;
   }
}
