package dev.nevervisuals.base.util.render.motionblur;

import com.mojang.blaze3d.buffers.GpuBuffer;
import java.util.Map;
import net.minecraft.client.renderer.PostChain;

public final class MotionBlurManagedUniformBuffer {
   private final String debugName;
   private final int sizeBytes;
   private PostChain owner;
   private GpuBuffer buffer;

   public MotionBlurManagedUniformBuffer(String debugName, int sizeBytes) {
      this.debugName = debugName;
      this.sizeBytes = sizeBytes;
   }

   public GpuBuffer put(PostChain chain, Map<String, GpuBuffer> customUniforms, String uniformName) {
      GpuBuffer buf = get(chain);
      GpuBuffer prev = customUniforms.put(uniformName, buf);
      if (prev != null && prev != buf) {
         MotionBlurGpuUtil.closeQuietly(prev);
      }
      return buf;
   }

   public void reset() {
      MotionBlurGpuUtil.closeQuietly(this.buffer);
      this.buffer = null;
      this.owner = null;
   }

   public boolean resetIfClosed(RuntimeException e) {
      if (MotionBlurGpuUtil.isNotClosedBufferException(e)) {
         reset();
         return true;
      }
      return false;
   }

   private GpuBuffer get(PostChain chain) {
      if (this.owner != chain) {
         reset();
         this.owner = chain;
      }
      if (this.buffer == null || this.buffer.isClosed()) {
         this.buffer = MotionBlurGpuUtil.createUBO(this.debugName, this.sizeBytes);
      }
      return this.buffer;
   }

   public static final class Ring {
      private final String debugName;
      private final int sizeBytes;
      private final GpuBuffer[] buffers = new GpuBuffer[4];
      private PostChain owner;
      private int index;

      public Ring(String debugName, int sizeBytes) {
         this.debugName = debugName;
         this.sizeBytes = sizeBytes;
      }

      public GpuBuffer putNext(PostChain chain, Map<String, GpuBuffer> customUniforms, String uniformName) {
         if (this.owner != chain) {
            reset();
            this.owner = chain;
         }
         int slot = this.index++ & 3;
         GpuBuffer buf = this.buffers[slot];
         if (buf == null || buf.isClosed()) {
            buf = MotionBlurGpuUtil.createUBO(this.debugName + "_" + slot, this.sizeBytes);
            this.buffers[slot] = buf;
         }
         customUniforms.put(uniformName, buf);
         return buf;
      }

      public void reset() {
         for (int i = 0; i < this.buffers.length; i++) {
            MotionBlurGpuUtil.closeQuietly(this.buffers[i]);
            this.buffers[i] = null;
         }
         this.owner = null;
         this.index = 0;
      }

      public boolean resetIfClosed(RuntimeException e) {
         if (MotionBlurGpuUtil.isNotClosedBufferException(e)) {
            reset();
            return true;
         }
         return false;
      }
   }
}
