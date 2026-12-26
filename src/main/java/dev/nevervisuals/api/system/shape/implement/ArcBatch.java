package dev.nevervisuals.api.system.shape.implement;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.Arrays;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.render.compat.GLCompat;
import dev.nevervisuals.base.util.render.compat.LegacyShaderProgram;
import dev.nevervisuals.base.util.render.compat.RawShaderDraw;

public final class ArcBatch implements QuickImports, AutoCloseable {
   public static final int MAX_BATCH = 32;
   public static final int STRIDE = 16;
   private static final ShaderProgramKey SHADER_KEY = new ShaderProgramKey(
      Identifier.fromNamespaceAndPath("minecraft", "core/arc_batch"), DefaultVertexFormat.POSITION, ShaderDefines.EMPTY
   );
   private static final Vector3f SCRATCH_POS = new Vector3f();
   private static final Vector3f SCRATCH_SIZE = new Vector3f();
   private static final Vector3f SCRATCH_VERT = new Vector3f();
   private static final Matrix4f IDENTITY = new Matrix4f();
   private static ArcBatch ACTIVE = null;
   private static final ArcBatch INSTANCE = new ArcBatch();
   private final float[] shapeData = new float[512];
   private final float[] quadCoords = new float[256];
   private int count = 0;
   private boolean closed = false;

   public static ArcBatch active() {
      return ACTIVE;
   }

   public static ArcBatch begin() {
      if (ACTIVE != null) {
         ACTIVE.end();
      }

      INSTANCE.count = 0;
      INSTANCE.closed = false;
      ACTIVE = INSTANCE;
      return INSTANCE;
   }

   private ArcBatch() {
   }

   public void submit(ShapeProperties shape) {
      if (!this.closed) {
         arc.renderDirect(shape);
      }
   }

   private static void packColor(float[] dst, int offset, int rgba, float alpha) {
      dst[offset + 0] = ColorUtil.redf(rgba);
      dst[offset + 1] = ColorUtil.greenf(rgba);
      dst[offset + 2] = ColorUtil.bluef(rgba);
      dst[offset + 3] = ColorUtil.alphaf(ColorUtil.multAlpha(rgba, alpha));
   }

   public void flush() {
      this.count = 0;
   }

   @Override
   public void close() {
      this.end();
   }

   public void end() {
      if (!this.closed) {
         this.closed = true;
         if (ACTIVE == this) {
            ACTIVE = null;
         }

         if (this.count > 0) {
            this.flush();
         }

         GLCompat.disableBlend();
      }
   }
}
