package dev.nevervisuals.implement.features.modules.visuals.stylehub;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import dev.nevervisuals.implement.features.modules.visuals.StyleHub;

public final class StyleHubSkyRenderer {
   private static final Object PENDING_LOCK = new Object();
   private static final AtomicLong GENERATION = new AtomicLong(0L);

   private static GpuBuffer skyboxBuffer;
   private static DynamicTexture activeTexture;
   private static int loadedSkyId = -1;
   private static int requestedSkyId = -1;
   private static volatile NativeImage pendingImage;
   private static volatile int pendingSkyId = -1;

   private StyleHubSkyRenderer() {
   }

   public static boolean isCustomSkyActive() {
      if (!StyleHub.isActive()) {
         return false;
      }
      if (StyleHubState.get().skyId < 0) {
         return false;
      }
      Minecraft mc = Minecraft.getInstance();
      return mc.level != null && mc.level.dimension() == Level.OVERWORLD;
   }

   public static boolean shouldHideVanillaCelestials() {
      if (!isCustomSkyActive()) {
         return false;
      }
      StyleHub mod = StyleHub.getInstance();
      return mod == null || mod.hideVanillaSkyObjects.isValue();
   }

   public static boolean renderCustomSky() {
      if (!isCustomSkyActive()) {
         releaseTexture();
         return false;
      }

      int skyId = StyleHubState.get().skyId;
      ensureSkyLoaded(skyId);

      if (activeTexture == null || activeTexture.getTextureView() == null) {
         return false;
      }

      ensureSkyboxBuffer();
      if (skyboxBuffer == null) {
         return false;
      }

      RenderSystem.AutoStorageIndexBuffer seq = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
      GpuBuffer indexBuffer = seq.getBuffer(36);
      Minecraft mc = Minecraft.getInstance();
      GpuTextureView colorView = mc.getMainRenderTarget().getColorTextureView();
      GpuTextureView depthView = mc.getMainRenderTarget().getDepthTextureView();
      GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms().writeTransform(
         RenderSystem.getModelViewMatrix(),
         new Vector4f(1.0F, 1.0F, 1.0F, 1.0F),
         new Vector3f(),
         new Matrix4f()
      );
      GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

      try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
            () -> "StyleHub Custom Sky",
            colorView,
            OptionalInt.empty(),
            depthView,
            OptionalDouble.empty())) {
         pass.setPipeline(RenderPipelines.END_SKY);
         RenderSystem.bindDefaultUniforms(pass);
         pass.setUniform("DynamicTransforms", dynamicTransforms);
         pass.bindTexture("Sampler0", activeTexture.getTextureView(), sampler);
         pass.setVertexBuffer(0, skyboxBuffer);
         pass.setIndexBuffer(indexBuffer, seq.type());
         pass.drawIndexed(0, 0, 36, 1);
      }
      return true;
   }

   private static void ensureSkyLoaded(int skyId) {
      NativeImage ready = null;
      int readyId = -1;
      synchronized (PENDING_LOCK) {
         if (pendingImage != null) {
            ready = pendingImage;
            readyId = pendingSkyId;
            pendingImage = null;
            pendingSkyId = -1;
         }
      }

      if (ready != null) {
         if (readyId == skyId) {
            if (activeTexture != null) {
               activeTexture.close();
            }
            final int idLabel = readyId;
            activeTexture = new DynamicTexture(() -> "nevervisuals_stylehub_sky_" + idLabel, ready);
            loadedSkyId = readyId;
         } else {
            ready.close();
         }
      }

      if (skyId != requestedSkyId) {
         requestedSkyId = skyId;
         long gen = GENERATION.incrementAndGet();
         CompletableFuture.runAsync(() -> {
            NativeImage decoded = null;
            try {
               decoded = loadSkyImage(skyId);
            } catch (Exception ignored) {
            }
            if (decoded == null) {
               return;
            }
            if (GENERATION.get() != gen) {
               decoded.close();
               return;
            }
            synchronized (PENDING_LOCK) {
               if (GENERATION.get() != gen) {
                  decoded.close();
                  return;
               }
               if (pendingImage != null) {
                  pendingImage.close();
               }
               pendingImage = decoded;
               pendingSkyId = skyId;
            }
         });
      } else if (loadedSkyId != skyId && activeTexture != null) {
         // Keep previous sky texture until the new one finishes decoding to avoid flickering.
      }
   }

   private static void releaseTexture() {
      if (requestedSkyId != -1 || loadedSkyId != -1 || activeTexture != null || pendingImage != null) {
         GENERATION.incrementAndGet();
         requestedSkyId = -1;
         loadedSkyId = -1;
         if (activeTexture != null) {
            activeTexture.close();
            activeTexture = null;
         }
         synchronized (PENDING_LOCK) {
            if (pendingImage != null) {
               pendingImage.close();
               pendingImage = null;
            }
            pendingSkyId = -1;
         }
      }
   }

   private static NativeImage loadSkyImage(int skyId) throws IOException {
      String path = "/stylehub/skies/" + skyId + ".zip";
      try (InputStream is = StyleHubSkyRenderer.class.getResourceAsStream(path)) {
         if (is == null) {
            return null;
         }
         try (ZipInputStream zis = new ZipInputStream(is)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
               if (entry.isDirectory()) {
                  continue;
               }
               String name = entry.getName().toLowerCase(Locale.ROOT);
               if (!name.contains("optifine/sky/world0/")
                  || name.endsWith(".mcmeta")
                  || name.endsWith(".properties")) {
                  continue;
               }
               byte[] bytes = zis.readAllBytes();
               if (bytes.length < 8) {
                  return null;
               }
               if ((bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') {
                  return NativeImage.read(bytes);
               }
               BufferedImage bi = ImageIO.read(new ByteArrayInputStream(bytes));
               if (bi == null) {
                  return null;
               }
               int w = bi.getWidth();
               int h = bi.getHeight();
               int[] rgb = bi.getRGB(0, 0, w, h, null, 0, w);
               NativeImage image = new NativeImage(w, h, false);
               for (int y = 0; y < h; y++) {
                  int rowOffset = y * w;
                  for (int x = 0; x < w; x++) {
                     image.setPixel(x, y, rgb[rowOffset + x] | 0xFF000000);
                  }
               }
               return image;
            }
         }
      }
      return null;
   }

   private static void ensureSkyboxBuffer() {
      if (skyboxBuffer != null) {
         return;
      }
      final float S = 100.0F;
      int vertexBytes = 24 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize();
      try (ByteBufferBuilder bbb = ByteBufferBuilder.exactlySized(vertexBytes)) {
         BufferBuilder bb = new BufferBuilder(bbb, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
         // Bottom (col=0, row=0)
         addFace(bb, 0, 0, -S, -S, -S, -S, -S, S, S, -S, S, S, -S, -S);
         // Top (col=1, row=0)
         addFace(bb, 1, 0, -S, S, S, -S, S, -S, S, S, -S, S, S, S);
         // South (col=2, row=0)
         addFace(bb, 2, 0, S, S, S, S, -S, S, -S, -S, S, -S, S, S);
         // West (col=0, row=1)
         addFace(bb, 0, 1, -S, S, S, -S, -S, S, -S, -S, -S, -S, S, -S);
         // North (col=1, row=1)
         addFace(bb, 1, 1, -S, S, -S, -S, -S, -S, S, -S, -S, S, S, -S);
         // East (col=2, row=1)
         addFace(bb, 2, 1, S, S, -S, S, -S, -S, S, -S, S, S, S, S);

         try (MeshData mesh = bb.buildOrThrow()) {
            skyboxBuffer = RenderSystem.getDevice().createBuffer(
               () -> "StyleHub Skybox",
               GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
               mesh.vertexBuffer()
            );
         }
      }
   }

   private static void addFace(
      BufferBuilder bb,
      int col,
      int row,
      float x0, float y0, float z0,
      float x1, float y1, float z1,
      float x2, float y2, float z2,
      float x3, float y3, float z3
   ) {
      final float eps = 0.0008F;
      float u0 = col / 3.0F + eps;
      float u1 = (col + 1) / 3.0F - eps;
      float v0 = row / 2.0F + eps;
      float v1 = (row + 1) / 2.0F - eps;

      bb.addVertex(x0, y0, z0).setUv(u0, v0).setColor(0xFFFFFFFF);
      bb.addVertex(x1, y1, z1).setUv(u0, v1).setColor(0xFFFFFFFF);
      bb.addVertex(x2, y2, z2).setUv(u1, v1).setColor(0xFFFFFFFF);
      bb.addVertex(x3, y3, z3).setUv(u1, v0).setColor(0xFFFFFFFF);
   }
}
