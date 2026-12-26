package dev.nevervisuals.implement.features.modules.effects.types;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.awt.Color;
import lombok.Generated;
import net.minecraft.world.phys.Vec3;
import dev.nevervisuals.api.feature.module.IParticleModule;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.particle.AbstractParticle;
import dev.nevervisuals.implement.features.modules.effects.render.ParticleRenderer;

public class WorldParticle extends AbstractParticle implements QuickImports {
   private final String particleMode;
   private final String glyphTexture;
   private final float health;
   private final IParticleModule module;

   public WorldParticle(
      double x,
      double y,
      double z,
      Color color,
      float rotationAngle,
      float rotationSpeed,
      float health,
      String mode,
      String physics,
      String glyphTexture,
      float lifeTime,
      float scale,
      float speed,
      IParticleModule module
   ) {
      super(x, y, z, color, rotationAngle, rotationSpeed, lifeTime, scale, physics, !mode.equals("Network"));
      this.health = health;
      this.particleMode = mode;
      this.glyphTexture = glyphTexture;
      this.module = module;
      this.initMotion(speed);
   }

   @Override
   public void render(PoseStack matrixStack, long currentTime) {
      float size = this.scale;
      float renderScale = this.particleMode.equals("Text") ? 0.025F * size : 0.07F;
      float alpha = this.cachedAlpha;
      double posX = MathUtil.interpolate(this.px, this.x);
      double posY = MathUtil.interpolate(this.py, this.y);
      double posZ = MathUtil.interpolate(this.pz, this.z);
      Vec3 cameraPos = mc.gameRenderer.getMainCamera().position();
      float interpolatedAngle = MathUtil.interpolate(this.prevRotationAngle, this.rotationAngle);
      PoseStack localStack = new PoseStack();
      localStack.last().pose().set(matrixStack.last().pose());
      localStack.last().pose().setTranslation(0.0F, 0.0F, 0.0F);
      localStack.last().normal().set(matrixStack.last().normal());
      localStack.pushPose();
      localStack.translate(posX - cameraPos.x, posY - cameraPos.y, posZ - cameraPos.z);
      localStack.scale(renderScale, renderScale, renderScale);
      localStack.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));
      localStack.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot()));
      boolean isZAxisLocked = this.particleMode.equals("Text") || this.particleMode.equals("Flame");
      if (isZAxisLocked) {
         localStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
      } else if (!this.particleMode.equals("Cube")) {
         localStack.mulPose(Axis.ZP.rotationDegrees(interpolatedAngle));
      }

      if (!this.particleMode.equals("Cube") && !this.particleMode.equals("Pyramid")) {
         localStack.translate(-size / 2.0F, -size / 2.0F, 0.0F);
         ParticleRenderer.render(localStack, this.particleMode, size, alpha, this.color, this.glyphTexture, this.health, this.module, this.colorOffset);
      } else if (this.particleMode.equals("Cube")) {
         ParticleRenderer.drawCubeBloom(localStack, size, alpha, this.module, this.color, this.colorOffset);
         localStack.mulPose(Axis.YP.rotationDegrees(interpolatedAngle));
         localStack.mulPose(Axis.XP.rotationDegrees(interpolatedAngle * 0.7F));
         ParticleRenderer.render(localStack, this.particleMode, size, alpha, this.color, this.glyphTexture, this.health, this.module, this.colorOffset);
      } else {
         ParticleRenderer.drawPyramidBloom(localStack, size, alpha, this.module, this.color, this.colorOffset);
         localStack.mulPose(Axis.YP.rotationDegrees(interpolatedAngle));
         ParticleRenderer.render(localStack, this.particleMode, size, alpha, this.color, this.glyphTexture, this.health, this.module, this.colorOffset);
      }

      localStack.popPose();
   }

   @Generated
   public String getParticleMode() {
      return this.particleMode;
   }

   @Generated
   public float getHealth() {
      return this.health;
   }
}
