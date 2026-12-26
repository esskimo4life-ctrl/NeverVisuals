package net.minecraft.client.gl;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.resources.Identifier;

public final class ShaderProgramKey {
   private final Identifier id;
   private final VertexFormat format;
   private final ShaderDefines defines;

   public ShaderProgramKey(Identifier id, VertexFormat format, ShaderDefines defines) {
      this.id = id;
      this.format = format;
      this.defines = defines;
   }

   public Identifier id() {
      return this.id;
   }

   public VertexFormat format() {
      return this.format;
   }

   public ShaderDefines defines() {
      return this.defines;
   }
}
