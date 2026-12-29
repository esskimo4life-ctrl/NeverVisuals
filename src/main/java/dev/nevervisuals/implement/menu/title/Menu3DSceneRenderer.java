package dev.nevervisuals.implement.menu.title;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.nevervisuals.base.util.render.compat.GLCompat;
import dev.nevervisuals.base.util.render.compat.LegacyShaderProgram;
import dev.nevervisuals.base.util.render.compat.RawFramebuffer;
import dev.nevervisuals.base.util.render.compat.RawGlState;
import dev.nevervisuals.base.util.render.compat.RawShaderDraw;
import dev.nevervisuals.implement.menu.title.NewMainMenuRenderer.Biome;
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
 * Genuine OpenGL 3D scene renderer for the "New" Main Menu:
 * curved 3D voxel planet, distant mountain, trees/crystals/volcano, orbiting 3D items & skulls,
 * planted 3D diamond sword, sitting 3D wolf pet, and real skin-textured 3D Minecraft player model.
 */
public final class Menu3DSceneRenderer {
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
   private static final Matrix4f TEMP = new Matrix4f();
   private static final Matrix4f TMP_PART = new Matrix4f();
   private static final float PLANET_R = 13.5F;

   private Menu3DSceneRenderer() {
   }

   public static void render(float sw, float sh, Biome b, float time, float charYawDeg, float parX, float parY, int accentArgb) {
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.gameRenderer == null || mc.getMainRenderTarget() == null) {
         return;
      }
      RenderTarget target = mc.getMainRenderTarget();
      if (!RawFramebuffer.isUsable(target)) {
         return;
      }

      float aspect = Math.max(0.5F, sw / Math.max(1.0F, sh));
      PROJ.setPerspective((float)Math.toRadians(48.0), aspect, 0.15F, 140.0F);
      float camX = 0.0F + parX * 1.15F + Mth.sin(time * 0.18F) * 0.25F;
      float camY = 2.65F - parY * 0.45F + Mth.sin(time * 0.25F) * 0.06F;
      float camZ = 7.4F;
      VIEW.setLookAt(camX, camY, camZ, 0.0F, 1.35F, 0.0F, 0.0F, 1.0F, 0.0F);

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

         // PASS 1: 3D colored voxel world, mountains, props, pet wolf, planted sword, orbiting objects
         LegacyShaderProgram pc = LegacyShaderProgram.bind(POS_COL_KEY);
         pc.setMatrices(VIEW, PROJ);
         BufferBuilder vb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
         MODEL.identity();

         buildPlanet(vb, b, time);
         buildBackgroundMountainAndLandmarks(vb, b, time);
         buildTreesAndFlora(vb, b, time);
         buildPlantedSword(vb, accentArgb, time);
         buildWolfPet(vb, time);
         buildOrbitingProps(vb, b, time);
         build3DParticles(vb, b, time);

         MeshData worldMesh = vb.build();
         if (worldMesh != null) {
            RawShaderDraw.drawWithoutClearing(worldMesh);
         }

         // PASS 2: Real 3D textured Minecraft Player Model with cape & subtle cosmetics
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
            buildPlayerModel(pb, charYawDeg, time, parX, parY);
            MeshData playerMesh = pb.build();
            if (playerMesh != null) {
               RawShaderDraw.drawWithoutClearing(playerMesh);
            }
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
         }

         // PASS 3: 3D player cape, antlers/wings accent & contact shadow
         LegacyShaderProgram pc2 = LegacyShaderProgram.bind(POS_COL_KEY);
         pc2.setMatrices(VIEW, PROJ);
         BufferBuilder cb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
         buildPlayerAccessories(cb, charYawDeg, time, accentArgb, b);
         MeshData accMesh = cb.build();
         if (accMesh != null) {
            RawShaderDraw.drawWithoutClearing(accMesh);
         }

         LegacyShaderProgram.restoreEngineProgram();
      } catch (Throwable ignored) {
      }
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

   private static float planetY(float x, float z) {
      float d2 = x * x + z * z;
      float r2 = PLANET_R * PLANET_R;
      if (d2 >= r2 * 0.96F) {
         return -PLANET_R;
      }
      return (float)Math.sqrt(r2 - d2) - PLANET_R;
   }

   private static int hash(int x, int z) {
      int h = x * 374761393 + z * 668265263;
      h = (h ^ (h >>> 13)) * 1274126177;
      return h ^ (h >>> 16);
   }

   private static void buildPlanet(BufferBuilder vb, Biome b, float time) {
      int topA = b.hillTop;
      int topB = shiftCol(b.hillTop, 0.92F);
      int sideCol = b.hillBot;
      int underCol = shiftCol(b.hillBot, 0.78F);

      int half = 11;
      for (int gx = -half; gx <= half; gx++) {
         for (int gz = -half; gz <= half; gz++) {
            float dist2 = gx * gx + gz * gz;
            if (dist2 > (half + 0.5F) * (half + 0.5F)) {
               continue;
            }
            float base = planetY(gx, gz);
            int h = hash(gx, gz);
            int bump = 0;
            if (dist2 > 5.5F && dist2 < 78.0F && (h & 7) == 0) {
               bump = 1;
            }
            float yTop = (float)Math.floor(base * 2.0F + 0.5F) * 0.5F + bump * 0.35F;
            if (Math.abs(gx) <= 2 && Math.abs(gz) <= 2) {
               yTop = 0.0F; // flat podium under player, wolf, sword
            }

            boolean alt = ((gx + gz) & 1) == 0;
            int cTop = alt ? topA : topB;
            int cSide = sideCol;

            if (b == Biome.VOLCANO && (h & 15) == 0 && dist2 > 6.0F) {
               float glow = 0.85F + 0.15F * Mth.sin(time * 3.0F + gx + gz);
               cTop = shiftCol(0xFFFF4D1A, glow);
               cSide = 0xFFAA2208;
            } else if (b == Biome.SPACE && (h & 15) == 1 && dist2 > 6.0F) {
               cTop = 0xFF4C3D6E;
               cSide = 0xFF281F3D;
            } else if (b == Biome.UNDERWATER && (h & 15) == 2 && dist2 > 8.0F) {
               cTop = 0xFF3DA6B5;
               cSide = 0xFF1F6B7A;
            } else if (b == Biome.WINTER && dist2 > 36.0F && (h & 3) == 0) {
               cTop = 0xFFCDE0F2;
            }

            MODEL.identity();
            // Cap block
            addShadedBox(vb, MODEL, gx - 0.5F, yTop - 0.42F, gz - 0.5F, gx + 0.5F, yTop, gz + 0.5F, cTop, cSide);
            // Deeper soil/rock skirt so planet looks thick & solid
            if (dist2 < 100.0F) {
               addShadedBox(vb, MODEL, gx - 0.5F, yTop - 1.8F, gz - 0.5F, gx + 0.5F, yTop - 0.42F, gz + 0.5F, underCol, shiftCol(underCol, 0.85F));
            }
         }
      }
   }

   private static void buildBackgroundMountainAndLandmarks(BufferBuilder vb, Biome b, float time) {
      MODEL.identity();
      if (b == Biome.SPACE) {
         // Ringed cosmic planet hanging in the back-right sky
         MODEL.translate(8.5F, 8.2F, -18.0F).rotateY(time * 0.08F).rotateZ(-0.28F);
         addShadedBox(vb, MODEL, -2.5F, -2.5F, -2.5F, 2.5F, 2.5F, 2.5F, 0xFF6D28D9, 0xFF4C1D95);
         addShadedBox(vb, MODEL, -1.9F, 1.4F, -2.65F, 1.9F, 2.2F, 2.65F, 0xFF8B5CF6, 0xFF5B21B6);
         addShadedBox(vb, MODEL, -4.4F, -0.18F, -4.4F, 4.4F, 0.18F, 4.4F, 0x99C4B5FD, 0x66A78BFA);
         return;
      }

      if (b == Biome.VOLCANO) {
         // Glowing stepped volcanic peak behind player
         for (int layer = 0; layer < 7; layer++) {
            float r = 6.2F - layer * 0.72F;
            float y = -2.2F + layer * 1.15F;
            MODEL.identity();
            addShadedBox(vb, MODEL, -r + 0.5F, y, -12.5F - r, r + 0.5F, y + 1.18F, -12.5F + r, 0xFF281A20, 0xFF1A1115);
         }
         // Lava core pouring from peak
         float lavaPulse = 0.85F + 0.15F * Mth.sin(time * 4.0F);
         int lava = shiftCol(0xFFFF5514, lavaPulse);
         MODEL.identity();
         addShadedBox(vb, MODEL, -1.2F, 5.85F, -13.7F, 2.2F, 6.45F, -11.3F, lava, 0xFFCC2E0A);
         addShadedBox(vb, MODEL, -0.2F, -1.2F, -10.8F, 0.8F, 6.0F, -9.9F, lava, 0xFFDD3B0E);
         return;
      }

      // Stepped voxel peak matching the snowy mountain behind player in vid_2035_1.jpg
      int rockCol = switch (b) {
         case WINTER -> 0xFF5A6980;
         case UNDERWATER -> 0xFF195166;
         case AUTUMN -> 0xFF6B4C38;
         default -> 0xFF5D6B5E;
      };
      int capCol = switch (b) {
         case WINTER -> 0xFFE6EFFA;
         case UNDERWATER -> 0xFF398C9E;
         case AUTUMN -> 0xFFC97834;
         case SPRING -> 0xFF5CB84B;
         default -> 0xFF4FBF4A;
      };
      for (int layer = 0; layer < 8; layer++) {
         float r = 5.4F - layer * 0.58F;
         float y = -2.2F + layer * 0.95F;
         int c = layer >= 5 ? capCol : rockCol;
         MODEL.identity();
         addShadedBox(vb, MODEL, -r + 0.6F, y, -12.2F - r * 0.7F, r + 0.6F, y + 0.98F, -12.2F + r * 0.7F, c, shiftCol(c, 0.80F));
      }
   }

   private static void buildTreesAndFlora(BufferBuilder vb, Biome b, float time) {
      float[][] spots = {
         {-4.8F, -3.5F}, {4.9F, -3.2F}, {-6.4F, 0.8F}, {6.2F, 0.4F},
         {-3.2F, -5.8F}, {3.6F, -5.4F}, {-2.6F, 2.5F}, {2.9F, 2.3F}
      };

      for (int i = 0; i < spots.length; i++) {
         float sx = spots[i][0];
         float sz = spots[i][1];
         float sy = (float)Math.floor(planetY(sx, sz) * 2.0F + 0.5F) * 0.5F;
         MODEL.identity();

         if (b == Biome.SPACE) {
            // Glowing amethyst crystal clusters
            float h = 1.1F + (i % 3) * 0.55F;
            float pulse = 0.85F + 0.15F * Mth.sin(time * 2.2F + i);
            int cry = shiftCol(0xFFA855F7, pulse);
            MODEL.translate(sx, sy, sz).rotateY(i * 1.1F).rotateZ((i % 2 == 0 ? 1 : -1) * 0.22F);
            addShadedBox(vb, MODEL, -0.22F, 0.0F, -0.22F, 0.22F, h, 0.22F, cry, 0xFF6B21A8);
            addShadedBox(vb, MODEL, 0.12F, 0.0F, -0.14F, 0.42F, h * 0.65F, 0.14F, 0xFFD8B4FE, 0xFF7E22CE);
         } else if (b == Biome.UNDERWATER) {
            // Kelp & coral spires
            int coral = (i % 2 == 0) ? 0xFFFF6B9D : 0xFF2DD4BF;
            float h = 1.4F + (i % 3) * 0.45F;
            addShadedBox(vb, MODEL, sx - 0.18F, sy, sz - 0.18F, sx + 0.18F, sy + h, sz + 0.18F, coral, shiftCol(coral, 0.78F));
            addShadedBox(vb, MODEL, sx - 0.45F, sy + h * 0.45F, sz - 0.15F, sx + 0.45F, sy + h * 0.75F, sz + 0.15F, coral, shiftCol(coral, 0.78F));
         } else if (b == Biome.VOLCANO) {
            // Basalt magma spires
            float h = 1.3F + (i % 3) * 0.6F;
            addShadedBox(vb, MODEL, sx - 0.30F, sy, sz - 0.30F, sx + 0.30F, sy + h, sz + 0.30F, 0xFF271C22, 0xFF171014);
            addShadedBox(vb, MODEL, sx - 0.16F, sy + h, sz - 0.16F, sx + 0.16F, sy + h + 0.45F, sz + 0.16F, 0xFFFF5A1F, 0xFFC22D0A);
         } else {
            // Trees (spruce for Winter, sakura for Spring, oak for Summer, maple for Autumn)
            int trunk = 0xFF5C4028;
            int leaf = switch (b) {
               case WINTER -> 0xFF234D46;
               case SPRING -> 0xFFFFB7D5;
               case AUTUMN -> (i % 2 == 0 ? 0xFFE86A28 : 0xFFF2A93B);
               default -> 0xFF39A13B;
            };
            addShadedBox(vb, MODEL, sx - 0.18F, sy, sz - 0.18F, sx + 0.18F, sy + 1.55F, sz + 0.18F, trunk, shiftCol(trunk, 0.78F));
            if (b == Biome.WINTER) {
               addShadedBox(vb, MODEL, sx - 0.95F, sy + 1.0F, sz - 0.95F, sx + 0.95F, sy + 1.65F, sz + 0.95F, leaf, shiftCol(leaf, 0.8F));
               addShadedBox(vb, MODEL, sx - 0.68F, sy + 1.65F, sz - 0.68F, sx + 0.68F, sy + 2.25F, sz + 0.68F, leaf, shiftCol(leaf, 0.8F));
               addShadedBox(vb, MODEL, sx - 0.38F, sy + 2.25F, sz - 0.38F, sx + 0.38F, sy + 2.75F, sz + 0.38F, 0xFFE8F3FF, 0xFFB8CFE8);
            } else {
               addShadedBox(vb, MODEL, sx - 0.95F, sy + 1.35F, sz - 0.95F, sx + 0.95F, sy + 2.45F, sz + 0.95F, leaf, shiftCol(leaf, 0.82F));
               addShadedBox(vb, MODEL, sx - 0.60F, sy + 2.40F, sz - 0.60F, sx + 0.60F, sy + 2.95F, sz + 0.60F, shiftCol(leaf, 1.06F), shiftCol(leaf, 0.85F));
            }
         }
      }

      // Small decorative flowers / snow tufts near podium
      float[][] flowers = {{-1.9F, 1.4F}, {1.9F, 1.6F}, {-2.8F, -0.4F}, {2.6F, -0.8F}};
      for (int i = 0; i < flowers.length; i++) {
         float fx = flowers[i][0];
         float fz = flowers[i][1];
         float fy = (float)Math.floor(planetY(fx, fz) * 2.0F + 0.5F) * 0.5F;
         MODEL.identity();
         int fc = switch (b) {
            case WINTER -> 0xFFEDF6FF;
            case SPACE -> 0xFFD8B4FE;
            case VOLCANO -> 0xFFFF6D28;
            case UNDERWATER -> 0xFF38BDF8;
            default -> (i % 2 == 0 ? 0xFFFFEB6B : 0xFFFFFFFF);
         };
         addShadedBox(vb, MODEL, fx - 0.08F, fy, fz - 0.08F, fx + 0.08F, fy + 0.35F, fz + 0.08F, 0xFF398532, 0xFF2B6826);
         addShadedBox(vb, MODEL, fx - 0.16F, fy + 0.32F, fz - 0.16F, fx + 0.16F, fy + 0.50F, fz + 0.16F, fc, shiftCol(fc, 0.88F));
      }
   }

   private static void buildPlantedSword(BufferBuilder vb, int accentArgb, float time) {
      // Planted 3D diamond sword leaning at the left of the character (just like vid_2035_1.jpg)
      MODEL.identity().translate(-1.35F, 0.0F, 0.55F).rotateY(0.35F).rotateZ(-0.18F);
      // Blade
      addShadedBox(vb, MODEL, -0.09F, 0.0F, -0.04F, 0.09F, 1.38F, 0.04F, 0xFF47F5E3, 0xFF1BB8AA);
      // Guard
      addShadedBox(vb, MODEL, -0.34F, 1.30F, -0.07F, 0.34F, 1.44F, 0.07F, 0xFF1C7A72, 0xFF145952);
      // Handle
      addShadedBox(vb, MODEL, -0.06F, 1.44F, -0.05F, 0.06F, 1.78F, 0.05F, 0xFF5A3921, 0xFF422816);
      // Pommel tinted to accent
      addShadedBox(vb, MODEL, -0.11F, 1.78F, -0.08F, 0.11F, 1.92F, 0.08F, accentArgb | 0xFF000000, shiftCol(accentArgb | 0xFF000000, 0.8F));

      // Floating glowing purple/enchanted pickaxe or axe right foreground (like vid_2035_1.jpg)
      float bob = Mth.sin(time * 2.1F) * 0.08F;
      MODEL.identity().translate(1.25F, 0.65F + bob, 1.85F).rotateY(0.55F + time * 0.35F).rotateX(1.05F).rotateZ(0.45F);
      addShadedBox(vb, MODEL, -0.05F, -0.55F, -0.05F, 0.05F, 0.55F, 0.05F, 0xFF6B3EC7, 0xFF472594);
      addShadedBox(vb, MODEL, -0.45F, 0.42F, -0.06F, 0.45F, 0.62F, 0.06F, 0xFFA855F7, 0xFF7E22CE);
   }

   private static void buildWolfPet(BufferBuilder vb, float time) {
      // Cute 3D sitting wolf pet beside the player (matching vid_2035_1.jpg)
      float wag = Mth.sin(time * 5.0F) * 0.18F;
      int fur = 0xFFEAE8ED;
      int furD = 0xFFC5C2CC;
      int collar = 0xFFEF4444;
      int nose = 0xFF1F1D24;

      MODEL.identity().translate(-0.78F, 0.0F, 0.92F).rotateY(0.28F);
      // Legs
      addShadedBox(vb, MODEL, -0.18F, 0.0F, 0.05F, -0.07F, 0.36F, 0.16F, fur, furD);
      addShadedBox(vb, MODEL, 0.07F, 0.0F, 0.05F, 0.18F, 0.36F, 0.16F, fur, furD);
      addShadedBox(vb, MODEL, -0.18F, 0.0F, -0.26F, -0.07F, 0.24F, -0.15F, furD, furD);
      addShadedBox(vb, MODEL, 0.07F, 0.0F, -0.26F, 0.18F, 0.24F, -0.15F, furD, furD);
      // Body
      addShadedBox(vb, MODEL, -0.20F, 0.22F, -0.28F, 0.20F, 0.54F, 0.18F, fur, furD);
      // Red collar
      addShadedBox(vb, MODEL, -0.22F, 0.44F, 0.08F, 0.22F, 0.55F, 0.21F, collar, 0xFFB91C1C);
      // Head
      addShadedBox(vb, MODEL, -0.19F, 0.52F, 0.08F, 0.19F, 0.86F, 0.42F, fur, furD);
      // Snout & nose
      addShadedBox(vb, MODEL, -0.10F, 0.53F, 0.42F, 0.10F, 0.67F, 0.58F, furD, shiftCol(furD, 0.85F));
      addShadedBox(vb, MODEL, -0.05F, 0.60F, 0.57F, 0.05F, 0.66F, 0.61F, nose, nose);
      // Eyes
      addShadedBox(vb, MODEL, -0.14F, 0.69F, 0.415F, -0.06F, 0.76F, 0.435F, nose, nose);
      addShadedBox(vb, MODEL, 0.06F, 0.69F, 0.415F, 0.14F, 0.76F, 0.435F, nose, nose);
      // Ears
      addShadedBox(vb, MODEL, -0.18F, 0.86F, 0.14F, -0.07F, 1.00F, 0.24F, fur, furD);
      addShadedBox(vb, MODEL, 0.07F, 0.86F, 0.14F, 0.18F, 1.00F, 0.24F, fur, furD);
      // Wagging tail
      TMP_PART.set(MODEL).translate(0.0F, 0.34F, -0.26F).rotateZ(wag).rotateX(-0.45F);
      addShadedBox(vb, TMP_PART, -0.06F, -0.06F, -0.34F, 0.06F, 0.06F, 0.0F, fur, furD);
   }

   private static void buildOrbitingProps(BufferBuilder vb, Biome b, float time) {
      // Orbiting 3D diamond armor pieces, skeleton skulls & crystals floating around the sky (vid_2035_1.jpg)
      int armorMain = switch (b) {
         case VOLCANO -> 0xFFFF6D28;
         case SPACE -> 0xFF9F7AEA;
         case AUTUMN -> 0xFFF59E0B;
         default -> 0xFF5BF2E3;
      };
      int armorDark = shiftCol(armorMain, 0.72F);

      float[][] orbits = {
         {-3.8F, 3.6F, -1.6F, 0.0F},
         {3.9F, 3.3F, -1.2F, 1.4F},
         {-2.8F, 4.7F, -3.4F, 2.7F},
         {3.1F, 4.6F, -3.1F, 4.1F},
         {4.8F, 2.1F, -2.5F, 5.2F},
         {-4.9F, 2.3F, -2.3F, 3.4F}
      };

      for (int i = 0; i < orbits.length; i++) {
         float ox = orbits[i][0] + Mth.sin(time * 0.55F + orbits[i][3]) * 0.35F;
         float oy = orbits[i][1] + Mth.cos(time * 0.9F + orbits[i][3]) * 0.25F;
         float oz = orbits[i][2];
         MODEL.identity().translate(ox, oy, oz).rotateY(time * (0.65F + (i % 2) * 0.25F) + orbits[i][3]).rotateX(Mth.sin(time * 0.7F + i) * 0.2F);

         if (i == 0 || i == 2) {
            // 3D Skeleton Skull
            addShadedBox(vb, MODEL, -0.34F, -0.34F, -0.34F, 0.34F, 0.34F, 0.34F, 0xFFEBEBF2, 0xFFC0C0CF);
            addShadedBox(vb, MODEL, -0.22F, -0.02F, 0.335F, -0.07F, 0.14F, 0.365F, 0xFF1A1922, 0xFF1A1922);
            addShadedBox(vb, MODEL, 0.07F, -0.02F, 0.335F, 0.22F, 0.14F, 0.365F, 0xFF1A1922, 0xFF1A1922);
            addShadedBox(vb, MODEL, -0.06F, -0.14F, 0.335F, 0.06F, -0.04F, 0.365F, 0xFF282634, 0xFF282634);
         } else if (i == 1 || i == 4) {
            // 3D Diamond Chestplate
            addShadedBox(vb, MODEL, -0.36F, -0.40F, -0.18F, 0.36F, 0.36F, 0.18F, armorMain, armorDark);
            addShadedBox(vb, MODEL, -0.60F, 0.04F, -0.18F, -0.36F, 0.36F, 0.18F, armorMain, armorDark);
            addShadedBox(vb, MODEL, 0.36F, 0.04F, -0.18F, 0.60F, 0.36F, 0.18F, armorMain, armorDark);
         } else {
            // 3D Diamond Helmet / Crystal
            addShadedBox(vb, MODEL, -0.32F, -0.24F, -0.32F, 0.32F, 0.32F, 0.32F, armorMain, armorDark);
            addShadedBox(vb, MODEL, -0.08F, -0.10F, 0.31F, 0.08F, 0.22F, 0.36F, 0xFFFFFFFF, armorDark);
         }
      }
   }

   private static void build3DParticles(BufferBuilder vb, Biome b, float time) {
      int col = b.particleCol;
      for (int i = 0; i < 42; i++) {
         float seed = i * 1.732F;
         float x = ((i * 37 % 100) / 100.0F - 0.5F) * 14.0F + Mth.sin(time * 0.7F + seed) * 0.45F;
         float z = ((i * 53 % 100) / 100.0F - 0.5F) * 10.0F - 1.5F;
         float rawY = (time * (b == Biome.VOLCANO || b == Biome.UNDERWATER ? 1.1F : -0.95F) + i * 0.41F) % 8.5F;
         float y = rawY < 0 ? rawY + 8.5F : rawY;
         float s = 0.055F + (i % 3) * 0.025F;
         MODEL.identity().translate(x, y - 0.3F, z).rotateY(time + seed);
         addShadedBox(vb, MODEL, -s, -s, -s, s, s, s, col, shiftCol(col, 0.85F));
      }
   }

   private static void buildPlayerModel(BufferBuilder vb, float charYawDeg, float time, float parX, float parY) {
      float breathe = Mth.sin(time * 2.1F) * 0.025F;
      float armSwing = Mth.sin(time * 1.6F) * 0.07F;
      float headYaw = Mth.clamp(parX * 0.42F, -0.55F, 0.55F);
      float headPitch = Mth.clamp(-parY * 0.24F, -0.35F, 0.35F);

      MODEL.identity().translate(0.0F, 0.0F, 0.0F).rotateY((float)Math.toRadians(charYawDeg));
      float px = 1.0F / 16.0F; // 1 Minecraft pixel = 1/16 block

      // Legs (4x12x4)
      addSkinBox(vb, MODEL, -4 * px, 0, -2 * px, 0, 12 * px, 2 * px, 0, 16, 4, 12, 4, 0xFFFFFFFF); // Right leg
      addSkinBox(vb, MODEL, 0, 0, -2 * px, 4 * px, 12 * px, 2 * px, 16, 48, 4, 12, 4, 0xFFFFFFFF); // Left leg

      // Torso (8x12x4)
      addSkinBox(vb, MODEL, -4 * px, 12 * px, -2 * px, 4 * px, 24 * px + breathe * 0.3F, 2 * px, 16, 16, 8, 12, 4, 0xFFFFFFFF);

      // Right Arm (4x12x4)
      TMP_PART.set(MODEL).translate(-6 * px, 22 * px, 0).rotateZ(-0.08F - armSwing * 0.4F).rotateX(armSwing);
      addSkinBox(vb, TMP_PART, -2 * px, -10 * px, -2 * px, 2 * px, 2 * px, 2 * px, 40, 16, 4, 12, 4, 0xFFFFFFFF);

      // Left Arm (4x12x4)
      TMP_PART.set(MODEL).translate(6 * px, 22 * px, 0).rotateZ(0.08F + armSwing * 0.4F).rotateX(-armSwing);
      addSkinBox(vb, TMP_PART, -2 * px, -10 * px, -2 * px, 2 * px, 2 * px, 2 * px, 32, 48, 4, 12, 4, 0xFFFFFFFF);

      // Head (8x8x8) looking subtly toward mouse cursor
      TMP_PART.set(MODEL).translate(0, 24 * px + breathe * 0.4F, 0).rotateY(headYaw).rotateX(headPitch);
      addSkinBox(vb, TMP_PART, -4 * px, 0, -4 * px, 4 * px, 8 * px, 4 * px, 0, 0, 8, 8, 8, 0xFFFFFFFF);
      // Outer hat layer slightly expanded
      addSkinBox(vb, TMP_PART, -4.3F * px, -0.3F * px, -4.3F * px, 4.3F * px, 8.3F * px, 4.3F * px, 32, 0, 8, 8, 8, 0xFFFFFFFF);
   }

   private static void buildPlayerAccessories(BufferBuilder vb, float charYawDeg, float time, int accentArgb, Biome b) {
      float px = 1.0F / 16.0F;
      int acc = accentArgb | 0xFF000000;
      float flap = Mth.sin(time * 2.6F) * 0.16F;

      MODEL.identity().translate(0.0F, 0.0F, 0.0F).rotateY((float)Math.toRadians(charYawDeg));

      // Ground contact shadow ellipse under player & wolf
      addShadedBox(vb, MODEL, -0.58F, 0.01F, -0.45F, 0.58F, 0.02F, 0.45F, 0x55000000, 0x44000000);

      // Dark billowing 3D cape tinted with client accent
      float capeSwing = 0.24F + Mth.sin(time * 1.9F) * 0.07F;
      TMP_PART.set(MODEL).translate(0.0F, 23 * px, -2.2F * px).rotateX(-capeSwing);
      addShadedBox(vb, TMP_PART, -4.6F * px, -15.5F * px, -0.9F * px, 4.6F * px, 0.0F, 0.0F, 0xFF14121C, 0xFF0B0A10);
      addShadedBox(vb, TMP_PART, -1.2F * px, -13.0F * px, -1.0F * px, 1.2F * px, -4.0F * px, -0.85F * px, acc, shiftCol(acc, 0.85F));

      // Stylized dark-accent wings behind shoulders (inspired by vid_2035_1.jpg)
      int wingCol = 0xFF191524;
      TMP_PART.set(MODEL).translate(-3.0F * px, 20.5F * px, -2.6F * px).rotateY(-0.55F - flap).rotateZ(0.18F);
      addShadedBox(vb, TMP_PART, -12.0F * px, -4.0F * px, -0.4F * px, 0.0F, 3.0F * px, 0.4F * px, wingCol, acc);
      TMP_PART.set(MODEL).translate(3.0F * px, 20.5F * px, -2.6F * px).rotateY(0.55F + flap).rotateZ(-0.18F);
      addShadedBox(vb, TMP_PART, 0.0F, -4.0F * px, -0.4F * px, 12.0F * px, 3.0F * px, 0.4F * px, wingCol, acc);
   }

   private static void addShadedBox(
      BufferBuilder vb, Matrix4f m,
      float x1, float y1, float z1, float x2, float y2, float z2,
      int topColor, int sideColor
   ) {
      int cTop = topColor;
      int cBot = shiftCol(sideColor, 0.62F);
      int cFront = shiftCol(topColor, 0.88F);
      int cBack = shiftCol(sideColor, 0.80F);
      int cLR = shiftCol(sideColor, 0.90F);

      // +Y top
      vCol(vb, m, x1, y2, z1, cTop);
      vCol(vb, m, x1, y2, z2, cTop);
      vCol(vb, m, x2, y2, z2, cTop);
      vCol(vb, m, x2, y2, z1, cTop);
      // -Y bottom
      vCol(vb, m, x1, y1, z2, cBot);
      vCol(vb, m, x1, y1, z1, cBot);
      vCol(vb, m, x2, y1, z1, cBot);
      vCol(vb, m, x2, y1, z2, cBot);
      // +Z front
      vCol(vb, m, x1, y1, z2, cFront);
      vCol(vb, m, x2, y1, z2, cFront);
      vCol(vb, m, x2, y2, z2, cFront);
      vCol(vb, m, x1, y2, z2, cFront);
      // -Z back
      vCol(vb, m, x2, y1, z1, cBack);
      vCol(vb, m, x1, y1, z1, cBack);
      vCol(vb, m, x1, y2, z1, cBack);
      vCol(vb, m, x2, y2, z1, cBack);
      // +X right
      vCol(vb, m, x2, y1, z2, cLR);
      vCol(vb, m, x2, y1, z1, cLR);
      vCol(vb, m, x2, y2, z1, cLR);
      vCol(vb, m, x2, y2, z2, cLR);
      // -X left
      vCol(vb, m, x1, y1, z1, cLR);
      vCol(vb, m, x1, y1, z2, cLR);
      vCol(vb, m, x1, y2, z2, cLR);
      vCol(vb, m, x1, y2, z1, cLR);
   }

   private static void addSkinBox(
      BufferBuilder vb, Matrix4f m,
      float x1, float y1, float z1, float x2, float y2, float z2,
      int u, int v, int w, int h, int d, int argb
   ) {
      float inv = 1.0F / 64.0F;
      // Front (+Z)
      emitFaceUV(vb, m, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, (u + d) * inv, (v + d + h) * inv, (u + d + w) * inv, (v + d) * inv, shade(argb, 1.0F));
      // Back (-Z)
      emitFaceUV(vb, m, x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1, (u + d + w + d) * inv, (v + d + h) * inv, (u + d + w + d + w) * inv, (v + d) * inv, shade(argb, 0.85F));
      // Left (-X)
      emitFaceUV(vb, m, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, u * inv, (v + d + h) * inv, (u + d) * inv, (v + d) * inv, shade(argb, 0.88F));
      // Right (+X)
      emitFaceUV(vb, m, x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2, (u + d + w) * inv, (v + d + h) * inv, (u + d + w + d) * inv, (v + d) * inv, shade(argb, 0.88F));
      // Top (+Y)
      emitFaceUV(vb, m, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, (u + d) * inv, v * inv, (u + d + w) * inv, (v + d) * inv, shade(argb, 1.0F));
      // Bottom (-Y)
      emitFaceUV(vb, m, x1, y1, z2, x1, y1, z1, x2, y1, z1, x2, y1, z2, (u + d + w) * inv, (v + d) * inv, (u + d + w + w) * inv, v * inv, shade(argb, 0.72F));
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

   private static void vCol(BufferBuilder vb, Matrix4f m, float x, float y, float z, int argb) {
      vb.addVertex(m, x, y, z).setColor(argb);
   }

   private static int shiftCol(int argb, float f) {
      int a = (argb >>> 24) & 0xFF;
      int r = Math.min(255, Math.max(0, Math.round(((argb >> 16) & 0xFF) * f)));
      int g = Math.min(255, Math.max(0, Math.round(((argb >> 8) & 0xFF) * f)));
      int b = Math.min(255, Math.max(0, Math.round((argb & 0xFF) * f)));
      return (a << 24) | (r << 16) | (g << 8) | b;
   }

   private static int shade(int argb, float f) {
      return shiftCol(argb, f);
   }
}
