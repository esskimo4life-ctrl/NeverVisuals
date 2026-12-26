package dev.nevervisuals.base.util.render.atmosphere;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.lwjgl.opengl.GL20;

final class AtmosphereProgram implements AutoCloseable {
   private static final String SHADER_BASE = "/assets/nevervisuals/shaders/atmosphere/";
   private final Map<String, Integer> locations = new HashMap<>();
   private final int program;

   AtmosphereProgram(String vertexFile, String fragmentFile) throws IOException {
      int vertex = compile(vertexFile, GL20.GL_VERTEX_SHADER);
      int fragment = 0;
      int linked = 0;
      try {
         fragment = compile(fragmentFile, GL20.GL_FRAGMENT_SHADER);
         linked = GL20.glCreateProgram();
         GL20.glAttachShader(linked, vertex);
         GL20.glAttachShader(linked, fragment);
         GL20.glLinkProgram(linked);
         if (GL20.glGetProgrami(linked, GL20.GL_LINK_STATUS) == 0) {
            throw new IllegalStateException(fragmentFile + ": " + GL20.glGetProgramInfoLog(linked));
         }
         this.program = linked;
      } catch (IOException | RuntimeException err) {
         if (linked != 0) {
            GL20.glDeleteProgram(linked);
         }
         throw err;
      } finally {
         GL20.glDeleteShader(vertex);
         if (fragment != 0) {
            GL20.glDeleteShader(fragment);
         }
      }
   }

   private static int compile(String name, int type) throws IOException {
      String source = readSource(name);
      if (source.contains("/* atmosphere:leaf */")) {
         source = source.replace("/* atmosphere:leaf */", readSource("leaf.glsl"));
      }
      int shader = GL20.glCreateShader(type);
      GL20.glShaderSource(shader, source);
      GL20.glCompileShader(shader);
      if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) {
         String log = GL20.glGetShaderInfoLog(shader);
         GL20.glDeleteShader(shader);
         throw new IllegalStateException(name + ": " + log);
      }
      return shader;
   }

   static String readSource(String name) throws IOException {
      String path = SHADER_BASE + name;
      try (InputStream stream = AtmosphereProgram.class.getResourceAsStream(path)) {
         if (stream == null) {
            throw new IOException("Missing Atmosphere shader: " + path);
         }
         return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
      }
   }

   void bind() {
      GL20.glUseProgram(this.program);
   }

   int at(String name) {
      return this.locations.computeIfAbsent(name, key -> GL20.glGetUniformLocation(this.program, key));
   }

   @Override
   public void close() {
      GL20.glDeleteProgram(this.program);
      this.locations.clear();
   }
}
