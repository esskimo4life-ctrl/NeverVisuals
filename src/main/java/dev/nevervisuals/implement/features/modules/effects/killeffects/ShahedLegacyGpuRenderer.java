package dev.nevervisuals.implement.features.modules.effects.killeffects;

import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL32;
import org.lwjgl.opengl.GL33;

final class ShahedLegacyGpuRenderer {
   private static final ByteBuffer FIRE = BufferUtils.createByteBuffer(ShahedFireUniforms.FIRE_SIZE);
   private static final ByteBuffer UP = BufferUtils.createByteBuffer(ShahedFireUniforms.UP_SIZE);

   private static int fire;
   private static int up;
   private static int vao;
   private static int vertices;
   private static int uniforms;
   private static int noise;
   private static int volume;
   private static int volumeFbo;
   private static int outputFbo;
   private static int nearest;
   private static int linear;
   private static int width;
   private static int height;

   private ShahedLegacyGpuRenderer() {
   }

   static boolean render(
      int colorTex,
      int depthTex,
      int w,
      int h,
      Matrix4f viewProj,
      Vec3 camPos,
      List<ShahedVisual> visuals,
      long nowNanos
   ) {
      if (visuals.isEmpty() || colorTex <= 0 || depthTex <= 0 || w <= 0 || h <= 0) {
         return false;
      }
      CompletableFuture<ByteBuffer> atlas = ShahedNoiseAtlas.data();
      if (!atlas.isDone()) {
         return false;
      }
      boolean depthZeroToOne = false;
      try (State ignored = new State()) {
         if (fire == 0) {
            initialize(atlas.join());
         }
         targets(w, h, colorTex);

         GL11.glDisable(GL11.GL_DEPTH_TEST);
         GL11.glDepthMask(false);
         GL11.glDisable(GL11.GL_CULL_FACE);
         GL11.glDisable(GL11.GL_SCISSOR_TEST);
         GL11.glDisable(GL30.GL_FRAMEBUFFER_SRGB);
         GL11.glColorMask(true, true, true, true);
         GL11.glEnable(GL11.GL_BLEND);
         GL20.glBlendEquationSeparate(GL14.GL_FUNC_ADD, GL14.GL_FUNC_ADD);
         GL14.glBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);

         GL30.glBindVertexArray(vao);
         GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER, 0, uniforms);

         Matrix4f inv = new Matrix4f(viewProj).invert();
         double scale = (double) w / width;
         GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, volumeFbo);
         GL11.glViewport(0, 0, width, height);
         GL30.glClearBufferfv(GL11.GL_COLOR, 0, new float[]{0.0F, 0.0F, 0.0F, 0.0F});

         int rendered = 0;
         for (ShahedVisual v : visuals) {
            if (rendered >= 16) {
               break;
            }
            double elapsed = (nowNanos - v.startedAtNanos()) * 1.0E-9;
            if (elapsed < ShahedTiming.IMPACT || elapsed >= ShahedTiming.FIRE_END) {
               continue;
            }
            double t = elapsed - ShahedTiming.IMPACT;
            Vec3 camLocal = camPos.subtract(v.origin());
            ShahedFireUniforms.fire(FIRE, inv, camLocal, scale, t, v.blast().fireParameters(camLocal, t), depthZeroToOne);
            upload(FIRE);
            GL20.glUseProgram(fire);
            texture(0, depthTex, nearest);
            texture(1, noise, linear);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
            rendered++;
         }

         if (rendered > 0) {
            ShahedFireUniforms.up(UP, inv, scale, depthZeroToOne);
            upload(UP);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, outputFbo);
            GL11.glViewport(0, 0, w, h);
            GL20.glUseProgram(up);
            texture(0, depthTex, nearest);
            texture(1, volume, linear);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
         }
         return true;
      }
   }

   private static void initialize(ByteBuffer atlasBuf) {
      fire = program("shahed_fire", "ShahedFire", "NoiseAtlas");
      up = program("shahed_up", "ShahedUp", "Volume");

      vao = GL30.glGenVertexArrays();
      GL30.glBindVertexArray(vao);
      vertices = GL15.glGenBuffers();
      GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vertices);
      FloatBuffer quad = BufferUtils.createFloatBuffer(15);
      quad.put(new float[]{-1.0F, -1.0F, 0.0F, 0.0F, 0.0F, 3.0F, -1.0F, 0.0F, 2.0F, 0.0F, -1.0F, 3.0F, 0.0F, 0.0F, 2.0F}).flip();
      GL15.glBufferData(GL15.GL_ARRAY_BUFFER, quad, GL15.GL_STATIC_DRAW);
      GL20.glEnableVertexAttribArray(0);
      GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, 20, 0L);
      GL20.glEnableVertexAttribArray(1);
      GL20.glVertexAttribPointer(1, 2, GL11.GL_FLOAT, false, 20, 12L);

      uniforms = GL15.glGenBuffers();
      GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER, uniforms);
      GL15.glBufferData(GL31.GL_UNIFORM_BUFFER, ShahedFireUniforms.FIRE_SIZE, GL15.GL_STREAM_DRAW);

      nearest = GL33.glGenSamplers();
      GL33.glSamplerParameteri(nearest, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
      GL33.glSamplerParameteri(nearest, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
      GL33.glSamplerParameteri(nearest, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
      GL33.glSamplerParameteri(nearest, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
      GL33.glSamplerParameteri(nearest, GL14.GL_TEXTURE_COMPARE_MODE, 0);

      linear = GL33.glGenSamplers();
      GL33.glSamplerParameteri(linear, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
      GL33.glSamplerParameteri(linear, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
      GL33.glSamplerParameteri(linear, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
      GL33.glSamplerParameteri(linear, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
      GL33.glSamplerParameteri(linear, GL14.GL_TEXTURE_COMPARE_MODE, 0);

      noise = GL11.glGenTextures();
      texture(1, noise, linear);
      GL15.glBindBuffer(GL30.GL_PIXEL_UNPACK_BUFFER, 0);
      GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
      GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
      GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
      GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
      GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RG8, ShahedNoiseAtlas.SIZE, ShahedNoiseAtlas.SIZE, 0, GL30.GL_RG, GL11.GL_UNSIGNED_BYTE, atlasBuf.duplicate());

      volumeFbo = GL30.glGenFramebuffers();
      outputFbo = GL30.glGenFramebuffers();
   }

   private static void targets(int w, int h, int outColorTex) {
      int lw = Math.max(1, w / 2);
      int lh = Math.max(1, h / 2);
      if (volume == 0 || width != lw || height != lh) {
         width = lw;
         height = lh;
         if (volume != 0) {
            GL11.glDeleteTextures(volume);
         }
         volume = GL11.glGenTextures();
         GL13.glActiveTexture(GL13.GL_TEXTURE0);
         GL11.glBindTexture(GL11.GL_TEXTURE_2D, volume);
         GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
         GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, volumeFbo);
         GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, volume, 0);
         if (GL30.glCheckFramebufferStatus(GL30.GL_DRAW_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
            throw new IllegalStateException("Shahed volume FBO incomplete");
         }
      }
      GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, outputFbo);
      GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, outColorTex, 0);
      if (GL30.glCheckFramebufferStatus(GL30.GL_DRAW_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
         throw new IllegalStateException("Shahed output FBO incomplete");
      }
   }

   private static void upload(ByteBuffer buf) {
      GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER, uniforms);
      GL15.glBufferSubData(GL31.GL_UNIFORM_BUFFER, 0L, buf);
   }

   private static void texture(int unit, int tex, int sampler) {
      GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
      GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
      GL33.glBindSampler(unit, sampler);
   }

   private static int program(String name, String blockName, String secondSampler) {
      int vsh = compile(GL20.GL_VERTEX_SHADER, loadShader("shahed_fullscreen.vsh"));
      int fsh = compile(GL20.GL_FRAGMENT_SHADER, loadShader(name + ".fsh"));
      int prog = GL20.glCreateProgram();
      GL20.glAttachShader(prog, vsh);
      GL20.glAttachShader(prog, fsh);
      GL20.glLinkProgram(prog);
      GL20.glDeleteShader(vsh);
      GL20.glDeleteShader(fsh);
      if (GL20.glGetProgrami(prog, GL20.GL_LINK_STATUS) == 0) {
         String log = GL20.glGetProgramInfoLog(prog);
         GL20.glDeleteProgram(prog);
         throw new IllegalStateException("Shahed shader link failed (" + name + "): " + log);
      }
      GL20.glUseProgram(prog);
      int depthLoc = GL20.glGetUniformLocation(prog, "SceneDepth");
      if (depthLoc >= 0) {
         GL20.glUniform1i(depthLoc, 0);
      }
      int secondLoc = GL20.glGetUniformLocation(prog, secondSampler);
      if (secondLoc >= 0) {
         GL20.glUniform1i(secondLoc, 1);
      }
      int blockIdx = GL31.glGetUniformBlockIndex(prog, blockName);
      if (blockIdx >= 0) {
         GL31.glUniformBlockBinding(prog, blockIdx, 0);
      }
      return prog;
   }

   private static int compile(int type, String src) {
      int id = GL20.glCreateShader(type);
      GL20.glShaderSource(id, src);
      GL20.glCompileShader(id);
      if (GL20.glGetShaderi(id, GL20.GL_COMPILE_STATUS) == 0) {
         String log = GL20.glGetShaderInfoLog(id);
         GL20.glDeleteShader(id);
         throw new IllegalStateException("Shahed shader compile failed: " + log);
      }
      return id;
   }

   private static String loadShader(String file) {
      String path = "/assets/nevervisuals/shaders/core/" + file;
      try (InputStream in = ShahedLegacyGpuRenderer.class.getResourceAsStream(path)) {
         if (in == null) {
            throw new IllegalStateException("Missing shader: " + path);
         }
         return new String(in.readAllBytes(), StandardCharsets.UTF_8);
      } catch (IOException e) {
         throw new IllegalStateException("Failed to read shader: " + path, e);
      }
   }

   static void close() {
      if (fire != 0) {
         GL20.glDeleteProgram(fire);
         fire = 0;
      }
      if (up != 0) {
         GL20.glDeleteProgram(up);
         up = 0;
      }
      if (vao != 0) {
         GL30.glDeleteVertexArrays(vao);
         vao = 0;
      }
      if (vertices != 0) {
         GL15.glDeleteBuffers(vertices);
         vertices = 0;
      }
      if (uniforms != 0) {
         GL15.glDeleteBuffers(uniforms);
         uniforms = 0;
      }
      if (noise != 0) {
         GL11.glDeleteTextures(noise);
         noise = 0;
      }
      if (volume != 0) {
         GL11.glDeleteTextures(volume);
         volume = 0;
      }
      if (volumeFbo != 0) {
         GL30.glDeleteFramebuffers(volumeFbo);
         volumeFbo = 0;
      }
      if (outputFbo != 0) {
         GL30.glDeleteFramebuffers(outputFbo);
         outputFbo = 0;
      }
      if (nearest != 0) {
         GL33.glDeleteSamplers(nearest);
         nearest = 0;
      }
      if (linear != 0) {
         GL33.glDeleteSamplers(linear);
         linear = 0;
      }
      width = 0;
      height = 0;
   }

   private static final class State implements AutoCloseable {
      private final int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
      private final int vao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
      private final int array = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
      private final int uniform = GL11.glGetInteger(GL31.GL_UNIFORM_BUFFER_BINDING);
      private final int indexedUniform = GL30.glGetIntegeri(GL31.GL_UNIFORM_BUFFER_BINDING, 0);
      private final long indexedStart = GL32.glGetInteger64i(GL31.GL_UNIFORM_BUFFER_START, 0);
      private final long indexedSize = GL32.glGetInteger64i(GL31.GL_UNIFORM_BUFFER_SIZE, 0);
      private final int drawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
      private final int readFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
      private final int[] viewport = new int[4];
      private final int active = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
      private final int tex0;
      private final int tex1;
      private final int sampler0;
      private final int sampler1;
      private final int unpack = GL11.glGetInteger(GL30.GL_PIXEL_UNPACK_BUFFER_BINDING);
      private final int align = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
      private final int rowLen = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
      private final int skipPix = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
      private final int skipRows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
      private final int srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
      private final int dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
      private final int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
      private final int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
      private final int eqRgb = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
      private final int eqAlpha = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);
      private final boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
      private final boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
      private final boolean cullFace = GL11.glIsEnabled(GL11.GL_CULL_FACE);
      private final boolean scissorTest = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
      private final boolean srgb = GL11.glIsEnabled(GL30.GL_FRAMEBUFFER_SRGB);
      private final boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
      private final ByteBuffer colorMask = BufferUtils.createByteBuffer(4);

      State() {
         GL11.glGetIntegerv(GL11.GL_VIEWPORT, this.viewport);
         GL13.glActiveTexture(GL13.GL_TEXTURE0);
         this.tex0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
         this.sampler0 = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
         GL13.glActiveTexture(GL13.GL_TEXTURE1);
         this.tex1 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
         this.sampler1 = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
         GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, this.colorMask);
      }

      @Override
      public void close() {
         setEnabled(GL11.GL_BLEND, this.blend);
         setEnabled(GL11.GL_DEPTH_TEST, this.depthTest);
         setEnabled(GL11.GL_CULL_FACE, this.cullFace);
         setEnabled(GL11.GL_SCISSOR_TEST, this.scissorTest);
         setEnabled(GL30.GL_FRAMEBUFFER_SRGB, this.srgb);
         GL11.glDepthMask(this.depthMask);
         GL11.glColorMask(this.colorMask.get(0) != 0, this.colorMask.get(1) != 0, this.colorMask.get(2) != 0, this.colorMask.get(3) != 0);
         GL20.glBlendEquationSeparate(this.eqRgb, this.eqAlpha);
         GL14.glBlendFuncSeparate(this.srcRgb, this.dstRgb, this.srcAlpha, this.dstAlpha);

         GL15.glBindBuffer(GL30.GL_PIXEL_UNPACK_BUFFER, this.unpack);
         GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, this.align);
         GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, this.rowLen);
         GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, this.skipPix);
         GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, this.skipRows);

         GL13.glActiveTexture(GL13.GL_TEXTURE0);
         GL11.glBindTexture(GL11.GL_TEXTURE_2D, this.tex0);
         GL33.glBindSampler(0, this.sampler0);
         GL13.glActiveTexture(GL13.GL_TEXTURE1);
         GL11.glBindTexture(GL11.GL_TEXTURE_2D, this.tex1);
         GL33.glBindSampler(1, this.sampler1);
         GL13.glActiveTexture(this.active);

         if (this.indexedUniform != 0 && this.indexedSize > 0L) {
            GL30.glBindBufferRange(GL31.GL_UNIFORM_BUFFER, 0, this.indexedUniform, this.indexedStart, this.indexedSize);
         } else {
            GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER, 0, this.indexedUniform);
         }
         GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER, this.uniform);
         GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.array);
         GL30.glBindVertexArray(this.vao);
         GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, this.drawFbo);
         GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, this.readFbo);
         GL11.glViewport(this.viewport[0], this.viewport[1], this.viewport[2], this.viewport[3]);
         GL20.glUseProgram(this.program);
      }

      private static void setEnabled(int cap, boolean enable) {
         if (enable) {
            GL11.glEnable(cap);
         } else {
            GL11.glDisable(cap);
         }
      }
   }
}
