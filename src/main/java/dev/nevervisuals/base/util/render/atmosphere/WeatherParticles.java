package dev.nevervisuals.base.util.render.atmosphere;

import dev.nevervisuals.implement.features.modules.world.Atmosphere.Mode;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.FloatBuffer;
import java.util.SplittableRandom;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryStack;

/**
 * Instanced precipitation batch anchored in world space and clipped against world depth.
 * Uses instanced VBO attributes (GLES 3.2 safe, no samplerBuffer / textureBuffer).
 */
final class WeatherParticles implements AutoCloseable {
   private static final int MAX_PARTICLES = 1600;
   private static final int SPAWN_ATTEMPTS_PER_FRAME = 240;
   private static final int STRIDE = 12;
   private static final float RADIUS = 28.0F;
   private static final float TAU = (float)(Math.PI * 2.0);
   private static final float X_WIND = 0.94F;
   private static final float Z_WIND = 0.34F;

   private final Particle[] particles = new Particle[MAX_PARTICLES];
   private final FloatBuffer instances = BufferUtils.createFloatBuffer(MAX_PARTICLES * STRIDE);
   private final WeatherSurface surface = new WeatherSurface();
   private final SplittableRandom random = new SplittableRandom();
   private final BlockPos.MutableBlockPos landingBlock = new BlockPos.MutableBlockPos();
   private WeakReference<ClientLevel> previousWorld = new WeakReference<>(null);
   private Profile previousProfile;
   private double lastX;
   private double lastY;
   private double lastZ;
   private float time;
   private float exposure;
   private int vao;
   private int quadVbo;
   private int instanceVbo;
   private AtmosphereProgram program;

   WeatherParticles() {
      for (int i = 0; i < this.particles.length; i++) {
         this.particles[i] = new Particle();
      }
   }

   void draw(
      ClientLevel world,
      Camera camera,
      Matrix4f viewProjection,
      float rightX,
      float rightY,
      float rightZ,
      float upX,
      float upY,
      float upZ,
      Mode mode,
      float amount,
      float speed,
      float gusts,
      float dt,
      int depthTexture,
      int depthSampler,
      int screenWidth,
      int screenHeight,
      boolean useShaderDepth,
      boolean depthZeroToOne
   ) throws IOException {
      Profile profile = switch (mode) {
         case DUST -> Profile.DUST;
         case SNOW -> Profile.SNOW;
         case EMBERS -> Profile.EMBERS;
         case JAPAN -> Profile.JAPAN;
         case AUTUMN -> Profile.AUTUMN;
         case STORM -> Profile.RAIN;
         case AURORA -> Profile.ICE_SPARK;
         case BLOOD_MOON -> Profile.BLOOD_ASH;
         case SUNSET -> Profile.POLLEN;
         case MISTY_FOREST -> Profile.SPORES;
         default -> null;
      };

      Vec3 eye = camera.position();
      if (this.previousWorld.get() != world
         || profile != this.previousProfile
         || Math.abs(eye.x - this.lastX) > RADIUS
         || Math.abs(eye.y - this.lastY) > RADIUS
         || Math.abs(eye.z - this.lastZ) > RADIUS) {
         this.reset();
         this.previousWorld = new WeakReference<>(world);
         this.previousProfile = profile;
      }
      this.lastX = eye.x;
      this.lastY = eye.y;
      this.lastZ = eye.z;
      if (profile == null) {
         return;
      }

      this.exposure = Math.min(1.0F, this.exposure + dt * 3.5F);
      float movementDt = dt * speed;
      this.time = (this.time + movementDt) % 512.0F;
      float gust = (float)Math.sin(this.time * TAU / 8.0F) * 0.32F * gusts;
      int count = Math.min(MAX_PARTICLES, Math.round(profile.budget * amount));
      if (count == 0) {
         return;
      }
      this.surface.update(world, camera.blockPosition());

      this.instances.clear();
      int spawnAttempts = SPAWN_ATTEMPTS_PER_FRAME;
      for (int i = 0; i < count; i++) {
         Particle p = this.particles[i];
         float dx = (float)(p.x - eye.x);
         float dz = (float)(p.z - eye.z);
         float horizontalSquared = dx * dx + dz * dz;
         if (p.remaining <= 0.0F || horizontalSquared > RADIUS * RADIUS || Math.abs(p.y - eye.y) > 34.0) {
            if (spawnAttempts == 0) {
               continue;
            }
            spawnAttempts--;
            if (!this.spawn(p, profile, eye.x, eye.y, eye.z)) {
               continue;
            }
         }
         this.advance(p, world, profile, movementDt, gust);
         if (p.remaining <= 0.0F) {
            continue;
         }

         dx = (float)(p.x - eye.x);
         float dy = (float)(p.y - eye.y);
         dz = (float)(p.z - eye.z);
         float distanceSquared = dx * dx + dy * dy + dz * dz;
         float near = profile == Profile.SNOW ? 0.70F : 0.25F;
         float fullOpacity = profile == Profile.JAPAN ? 1.15F : 1.65F;
         float alpha = smooth(near * near, fullOpacity * fullOpacity, distanceSquared)
            * (1.0F - smooth(19.0F * 19.0F, RADIUS * RADIUS, distanceSquared))
            * smooth(0.0F, 0.45F, p.age)
            * smooth(0.0F, 0.45F, p.remaining)
            * this.exposure;
         if (alpha <= 0.004F) {
            continue;
         }
         float settle = p.landed ? smooth(0.0F, 0.32F, p.rest) : -1.0F;
         this.instances.put(dx).put(dy).put(dz).put(p.size);
         this.instances.put(p.rotation).put(p.tilt).put(p.seed).put(alpha);
         this.instances.put(profile.wind * (1.0F + gust) * X_WIND).put(profile.fall).put(profile.wind * (1.0F + gust) * Z_WIND).put(settle);
      }

      int visible = this.instances.position() / STRIDE;
      if (visible == 0) {
         return;
      }
      this.instances.flip();

      try (MemoryStack stack = MemoryStack.stackPush()) {
         if (this.program == null) {
            this.initialize();
         }
         FloatBuffer matrix = stack.mallocFloat(16);
         this.program.bind();
         GL20.glUniformMatrix4fv(this.program.at("uViewProjection"), false, viewProjection.get(matrix));
         GL20.glUniform1i(this.program.at("uMode"), mode.ordinal());
         GL20.glUniform3f(this.program.at("uRight"), rightX, rightY, rightZ);
         GL20.glUniform3f(this.program.at("uUp"), upX, upY, upZ);
         com.mojang.blaze3d.opengl.GlStateManager._activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE0);
         com.mojang.blaze3d.opengl.GlStateManager._bindTexture(depthTexture);
         GL33.glBindSampler(0, depthSampler);
         GL20.glUniform1i(this.program.at("uDepth"), 0);
         GL20.glUniform2f(this.program.at("uResolution"), Math.max(1, screenWidth), Math.max(1, screenHeight));
         GL20.glUniform1f(this.program.at("uUseShaderDepth"), useShaderDepth ? 1.0F : 0.0F);
         GL20.glUniform1f(this.program.at("uDepthZeroToOne"), depthZeroToOne ? 1.0F : 0.0F);

         GL30.glBindVertexArray(this.vao);
         GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.instanceVbo);
         GL15.glBufferData(GL15.GL_ARRAY_BUFFER, (long)MAX_PARTICLES * STRIDE * Float.BYTES, GL15.GL_STREAM_DRAW);
         GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, 0L, this.instances);
         GL31.glDrawArraysInstanced(GL11.GL_TRIANGLE_STRIP, 0, 4, visible);
      }
   }

   private boolean spawn(Particle p, Profile profile, double eyeX, double eyeY, double eyeZ) {
      float spawnRadius = profile == Profile.SNOW && this.random.nextFloat() < 0.25F ? RADIUS * 0.55F : RADIUS;
      float x = (this.random.nextFloat() * 2.0F - 1.0F) * spawnRadius;
      float z = (this.random.nextFloat() * 2.0F - 1.0F) * spawnRadius;
      if (x * x + z * z > spawnRadius * spawnRadius) {
         return false;
      }
      double wx = eyeX + x;
      double wz = eyeZ + z;
      int top = this.surface.top(wx, wz);
      double low = top == Integer.MAX_VALUE ? eyeY - 12.0 : Math.max(top + 0.16, eyeY - 14.0);
      double high = eyeY + (profile == Profile.DUST ? 9.0 : 18.0);
      if (low >= high) {
         return false;
      }
      p.x = wx;
      p.z = wz;
      p.y = low + this.random.nextFloat() * (high - low);
      p.seed = this.random.nextFloat();
      boolean variedDrift = profile == Profile.SNOW || profile == Profile.AUTUMN;
      p.windScale = variedDrift ? 0.68F + this.random.nextFloat() * 0.64F : 1.0F;
      p.fallScale = variedDrift ? 0.70 + p.seed * 0.60 : 0.80 + p.seed * 0.40;
      float sizeVariation = this.random.nextFloat();
      float minimumSize = profile == Profile.SNOW ? 0.58F : 0.50F;
      p.size = profile.size * (minimumSize + sizeVariation * sizeVariation * 1.15F);
      p.rotation = this.random.nextFloat() * TAU;
      p.tilt = this.random.nextFloat() * TAU;
      p.age = 0.15F + p.seed * 0.62F;
      p.remaining = (profile == Profile.RAIN ? 2.8F : 8.0F) + this.random.nextFloat() * 5.0F;
      p.rest = 0.0F;
      p.landed = false;
      return true;
   }

   private void advance(Particle p, ClientLevel world, Profile profile, float dt, float gust) {
      p.age += dt;
      p.remaining -= dt;
      if (p.landed) {
         p.rest += dt;
         if (this.surface.top(p.x, p.z) != p.landingY) {
            p.remaining = 0.0F;
         }
         return;
      }

      float wobble = (float)Math.sin(p.tilt);
      float wind = profile.wind * (1.0F + gust) * p.windScale;
      float sideways = profile.flutter * wobble;
      double x = p.x + (wind * X_WIND - sideways * Z_WIND) * dt;
      double z = p.z + (wind * Z_WIND + sideways * X_WIND) * dt;
      double lift = profile == Profile.AUTUMN ? 0.32 : 0.18;
      double y = p.y + (profile.fall * p.fallScale + wobble * profile.flutter * lift) * dt;
      int top = this.surface.top(x, z);
      if (top != Integer.MAX_VALUE) {
         double floor = top + (profile.leaf ? 0.012 : 0.055);
         if (y <= floor) {
            this.landingBlock.set(Mth.floor(x), top - 1, Mth.floor(z));
            if (profile == Profile.SNOW) {
               SnowFieldSimulation snowField = AtmospherePostPipeline.snowField();
               if (snowField != null) {
                  snowField.onSnowflakeLanded(x, z);
               }
            }
            if (!profile.leaf || p.y < floor || !world.getBlockState(this.landingBlock).isFaceSturdy(world, this.landingBlock, Direction.UP)) {
               p.remaining = 0.0F;
               return;
            }
            p.landed = true;
            p.landingY = top;
            p.remaining = 2.0F + p.seed * 2.5F;
            y = floor;
         }
      } else if (y < this.lastY - 14.0) {
         p.remaining = 0.0F;
         return;
      }
      p.x = x;
      p.y = y;
      p.z = z;
      p.rotation = (p.rotation + dt * (0.66F + p.seed * 1.7F)) % TAU;
      p.tilt = (p.tilt + dt * (2.1F - p.seed * 1.05F)) % TAU;
   }

   private void initialize() throws IOException {
      this.program = new AtmosphereProgram("weather.vsh", "weather.fsh");
      this.vao = GL30.glGenVertexArrays();
      this.quadVbo = GL15.glGenBuffers();
      this.instanceVbo = GL15.glGenBuffers();

      GL30.glBindVertexArray(this.vao);

      // Location 0: quad corners for TRIANGLE_STRIP (divisor 0)
      FloatBuffer quadData = BufferUtils.createFloatBuffer(8);
      quadData.put(new float[]{-1.0F, -1.0F, 1.0F, -1.0F, -1.0F, 1.0F, 1.0F, 1.0F}).flip();
      GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.quadVbo);
      GL15.glBufferData(GL15.GL_ARRAY_BUFFER, quadData, GL15.GL_STATIC_DRAW);
      GL20.glEnableVertexAttribArray(0);
      GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 2 * Float.BYTES, 0L);
      GL33.glVertexAttribDivisor(0, 0);

      // Locations 1..3: per-instance attributes (divisor 1, stride = 12 floats)
      int byteStride = STRIDE * Float.BYTES;
      GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.instanceVbo);
      GL15.glBufferData(GL15.GL_ARRAY_BUFFER, (long)MAX_PARTICLES * byteStride, GL15.GL_STREAM_DRAW);

      GL20.glEnableVertexAttribArray(1);
      GL20.glVertexAttribPointer(1, 4, GL11.GL_FLOAT, false, byteStride, 0L);
      GL33.glVertexAttribDivisor(1, 1);

      GL20.glEnableVertexAttribArray(2);
      GL20.glVertexAttribPointer(2, 4, GL11.GL_FLOAT, false, byteStride, 4L * Float.BYTES);
      GL33.glVertexAttribDivisor(2, 1);

      GL20.glEnableVertexAttribArray(3);
      GL20.glVertexAttribPointer(3, 4, GL11.GL_FLOAT, false, byteStride, 8L * Float.BYTES);
      GL33.glVertexAttribDivisor(3, 1);
   }

   private static float smooth(float a, float b, float value) {
      float t = Math.min(1.0F, Math.max(0.0F, (value - a) / (b - a)));
      return t * t * (3.0F - 2.0F * t);
   }

   void reset() {
      for (Particle p : this.particles) {
         p.remaining = 0.0F;
      }
      this.exposure = 0.0F;
      this.previousWorld.clear();
      this.surface.clear();
   }

   void clearInactive() {
      if (this.previousWorld.get() != null) {
         this.reset();
      }
   }

   @Override
   public void close() {
      this.reset();
      if (this.program != null) {
         this.program.close();
      }
      if (this.quadVbo != 0) {
         GL15.glDeleteBuffers(this.quadVbo);
      }
      if (this.instanceVbo != 0) {
         GL15.glDeleteBuffers(this.instanceVbo);
      }
      if (this.vao != 0) {
         GL30.glDeleteVertexArrays(this.vao);
      }
      this.program = null;
      this.vao = 0;
      this.quadVbo = 0;
      this.instanceVbo = 0;
   }

   private static final class Particle {
      double x;
      double y;
      double z;
      double fallScale;
      float size;
      float seed;
      float windScale;
      float rotation;
      float tilt;
      float age;
      float remaining;
      float rest;
      int landingY;
      boolean landed;
   }

   private enum Profile {
      DUST(1560, 0.050F, 4.1F, -0.08F, 0.32F, false),
      SNOW(1600, 0.069F, 0.72F, -0.79F, 0.54F, false),
      EMBERS(1140, 0.046F, 1.02F, 0.67F, 0.44F, false),
      JAPAN(1430, 0.148F, 0.98F, -0.59F, 0.83F, true),
      AUTUMN(1080, 0.163F, 1.50F, -0.89F, 0.85F, true),
      RAIN(1450, 0.34F, 3.2F, -13.0F, 0.20F, false),
      ICE_SPARK(720, 0.042F, 0.48F, -0.35F, 0.28F, false),
      BLOOD_ASH(860, 0.048F, 0.85F, 0.38F, 0.38F, false),
      POLLEN(900, 0.044F, 1.45F, -0.14F, 0.26F, false),
      SPORES(980, 0.046F, 0.52F, 0.16F, 0.36F, false);

      final int budget;
      final float size;
      final float wind;
      final float fall;
      final float flutter;
      final boolean leaf;

      Profile(int budget, float size, float wind, float fall, float flutter, boolean leaf) {
         this.budget = budget;
         this.size = size;
         this.wind = wind;
         this.fall = fall;
         this.flutter = flutter;
         this.leaf = leaf;
      }
   }
}
