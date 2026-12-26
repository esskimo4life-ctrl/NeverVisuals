package dev.nevervisuals.api.system.font.msdf;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.resources.Identifier;

public final class MsdfShaders {
   public static final ShaderProgramKey MSDF_FONT_SHADER_KEY = new ShaderProgramKey(
      Identifier.fromNamespaceAndPath("minecraft", "core/msdf_font/data"), DefaultVertexFormat.POSITION_TEX_COLOR, ShaderDefines.EMPTY
   );

   private MsdfShaders() {
   }
}
