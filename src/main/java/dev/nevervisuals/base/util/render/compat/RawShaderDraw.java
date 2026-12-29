package dev.nevervisuals.base.util.render.compat;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.MeshData.DrawState;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;

public final class RawShaderDraw {
   private static int vertexArray;
   private static int vertexBuffer;
   private static int indexBuffer;
   private static int indexedQuadCapacity;
   private static int vertexBufferCapacity;
   private static final Map<Long, int[]> ATTRIB_CACHE = new HashMap<>();

   private RawShaderDraw() {
   }

   public static void draw(MeshData buffer) {
      if (buffer != null) {
         RenderSystem.assertOnRenderThread();
         RawFramebuffer.Binding mainTarget = null;
         if (!RawFramebuffer.hasManagedBinding()) {
            Minecraft client = Minecraft.getInstance();
            if (client != null && client.gameRenderer != null && client.getMainRenderTarget() != null) {
               mainTarget = RawFramebuffer.bind(client.getMainRenderTarget());
            }
         }

         int previousVertexArray = GL11.glGetInteger(34229);
         int previousArrayBuffer = GL11.glGetInteger(34964);

         try {
            ensureBuffers();
            GL11.glColorMask(true, true, true, true);
            GL14.glBlendEquation(32774);
            GL30.glBindVertexArray(vertexArray);
            GL15.glBindBuffer(34962, vertexBuffer);
            uploadVertexData(buffer.vertexBuffer());
            DrawState parameters = buffer.drawState();
            configureAttributes(parameters.format());
            drawArrays(parameters.mode(), parameters.vertexCount());
         } finally {
            GL15.glBindBuffer(34962, previousArrayBuffer);
            GL30.glBindVertexArray(previousVertexArray);
            buffer.close();
            if (mainTarget != null) {
               mainTarget.close();
            }
         }
      }
   }

   public static void drawWithoutClearing(MeshData buffer) {
      if (buffer != null) {
         RenderSystem.assertOnRenderThread();
         int previousVertexArray = GL11.glGetInteger(34229);
         int previousArrayBuffer = GL11.glGetInteger(34964);

         try {
            ensureBuffers();
            GL11.glColorMask(true, true, true, true);
            GL14.glBlendEquation(32774);
            GL30.glBindVertexArray(vertexArray);
            GL15.glBindBuffer(34962, vertexBuffer);
            uploadVertexData(buffer.vertexBuffer());
            DrawState parameters = buffer.drawState();
            configureAttributes(parameters.format());
            drawArrays(parameters.mode(), parameters.vertexCount());
         } finally {
            GL15.glBindBuffer(34962, previousArrayBuffer);
            GL30.glBindVertexArray(previousVertexArray);
            buffer.close();
         }
      }
   }

   private static void uploadVertexData(ByteBuffer vb) {
      int needed = vb.remaining();
      if (needed <= vertexBufferCapacity && vertexBufferCapacity > 0) {
         GL15.glBufferSubData(34962, 0L, vb);
      } else {
         int newCap = ((Math.max(needed, 4096) + 4095) / 4096) * 4096;
         if (newCap > needed) {
            GL15.glBufferData(34962, newCap, 35048);
            GL15.glBufferSubData(34962, 0L, vb);
         } else {
            GL15.glBufferData(34962, vb, 35048);
         }
         vertexBufferCapacity = newCap;
      }
   }

   private static void ensureBuffers() {
      if (vertexArray == 0) {
         vertexArray = GL30.glGenVertexArrays();
      }

      if (vertexBuffer == 0) {
         vertexBuffer = GL15.glGenBuffers();
         vertexBufferCapacity = 0;
      }

      if (indexBuffer == 0) {
         indexBuffer = GL15.glGenBuffers();
      }
   }

   private static void configureAttributes(VertexFormat format) {
      List<VertexFormatElement> elements = format.getElements();
      int stride = format.getVertexSize();
      int program = LegacyShaderProgram.getActiveProgramId();
      if (program == 0) {
         program = GL11.glGetInteger(35725);
      }
      long key = ((long)program << 32) ^ (System.identityHashCode(format) & 0xFFFFFFFFL);
      int[] locations = ATTRIB_CACHE.get(key);
      if (locations == null || locations.length != elements.size()) {
         locations = new int[elements.size()];
         for (int i = 0; i < elements.size(); i++) {
            VertexFormatElement element = elements.get(i);
            locations[i] = resolveAttributeLocation(program, element, format.getElementName(element));
         }
         ATTRIB_CACHE.put(key, locations);
      }

      for (int location = 0; location < 8; location++) {
         GL20.glDisableVertexAttribArray(location);
      }

      for (int i = 0; i < elements.size(); i++) {
         int location = locations[i];
         if (location >= 0) {
            VertexFormatElement element = elements.get(i);
            GL20.glEnableVertexAttribArray(location);
            GL20.glVertexAttribPointer(location, element.count(), toGlType(element.type()), shouldNormalize(element), stride, format.getOffset(element));
         }
      }
   }

   private static int resolveAttributeLocation(int program, VertexFormatElement element, String name) {
      int location = GL20.glGetAttribLocation(program, name);
      if (location >= 0) {
         return location;
      } else if ((element.usage() == VertexFormatElement.Usage.UV && element.index() == 0) || "UV0".equals(name)) {
         return GL20.glGetAttribLocation(program, "TexCoord");
      } else if (element.usage() == VertexFormatElement.Usage.POSITION || "Position".equals(name)) {
         return GL20.glGetAttribLocation(program, "Position");
      } else if (element.usage() == VertexFormatElement.Usage.COLOR || "Color".equals(name)) {
         return GL20.glGetAttribLocation(program, "Color");
      } else {
         return -1;
      }
   }

   private static void drawArrays(VertexFormat.Mode mode, int vertexCount) {
      switch (mode) {
         case QUADS:
            int quadCount = vertexCount / 4;
            ensureQuadIndices(quadCount);
            GL15.glBindBuffer(34963, indexBuffer);
            GL11.glDrawElements(4, quadCount * 6, 5125, 0L);
            break;
         case TRIANGLES:
            GL11.glDrawArrays(4, 0, vertexCount);
            break;
         case TRIANGLE_STRIP:
            GL11.glDrawArrays(5, 0, vertexCount);
            break;
         case TRIANGLE_FAN:
            GL11.glDrawArrays(6, 0, vertexCount);
            break;
         case LINES:
         case DEBUG_LINES:
            GL11.glDrawArrays(1, 0, vertexCount);
            break;
         case DEBUG_LINE_STRIP:
            GL11.glDrawArrays(3, 0, vertexCount);
            break;
         case POINTS:
            GL11.glDrawArrays(0, 0, vertexCount);
      }
   }

   private static void ensureQuadIndices(int quadCount) {
      if (quadCount > indexedQuadCapacity) {
         int newCapacity = Math.max(quadCount, Math.max(16, indexedQuadCapacity * 2));
         IntBuffer indices = MemoryUtil.memAllocInt(newCapacity * 6);

         try {
            for (int quad = 0; quad < newCapacity; quad++) {
               int base = quad * 4;
               indices.put(base).put(base + 1).put(base + 2);
               indices.put(base).put(base + 2).put(base + 3);
            }

            indices.flip();
            GL15.glBindBuffer(34963, indexBuffer);
            GL15.glBufferData(34963, indices, 35044);
            indexedQuadCapacity = newCapacity;
         } finally {
            MemoryUtil.memFree(indices);
         }
      }
   }

   private static int toGlType(VertexFormatElement.Type type) {
      return switch (type) {
         case FLOAT -> 5126;
         case UBYTE -> 5121;
         case BYTE -> 5120;
         case USHORT -> 5123;
         case SHORT -> 5122;
         case UINT -> 5125;
         case INT -> 5124;
      };
   }

   private static boolean shouldNormalize(VertexFormatElement element) {
      return element.usage() == VertexFormatElement.Usage.COLOR || element.usage() == VertexFormatElement.Usage.NORMAL;
   }
}
