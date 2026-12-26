package dev.nevervisuals.base.util.render.motionblur;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import java.util.function.Consumer;
import org.lwjgl.system.MemoryUtil;

public final class MotionBlurGpuUtil {
   private static final int UBO_USAGE = 136;

   private MotionBlurGpuUtil() {
   }

   public static GpuBuffer createUBO(String label, int sizeBytes) {
      return RenderSystem.getDevice().createBuffer(() -> label, UBO_USAGE, sizeBytes);
   }

   public static void writeStd140(GpuBuffer buffer, int sizeBytes, Consumer<Std140Builder> writer) {
      ByteBuffer mem = MemoryUtil.memCalloc(sizeBytes);
      try {
         Std140Builder builder = Std140Builder.intoBuffer(mem);
         writer.accept(builder);
         ByteBuffer written = builder.get();
         RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(0L, sizeBytes), written);
      } finally {
         MemoryUtil.memFree(mem);
      }
   }

   public static void closeQuietly(GpuBuffer buffer) {
      if (buffer != null) {
         try {
            buffer.close();
         } catch (Throwable ignored) {
         }
      }
   }

   public static boolean isNotClosedBufferException(RuntimeException e) {
      Throwable cur = e;
      while (cur != null) {
         String msg = cur.getMessage();
         if (msg != null && (msg.contains("closed") || msg.contains("Closed") || msg.contains("disposed"))) {
            return true;
         }
         cur = cur.getCause();
      }
      return false;
   }
}
