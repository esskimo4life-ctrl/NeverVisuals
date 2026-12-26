package dev.nevervisuals.implement.features.modules.effects;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.math.ProjectionUtil;
import dev.nevervisuals.base.util.other.Instance;

public class TntTimer extends Module {
   private final BooleanSetting onlyVisible = new BooleanSetting("setting.tnttimer.visible.name", "setting.tnttimer.visible.desc").setValue(true);

   public static TntTimer getInstance() {
      return Instance.get(TntTimer.class);
   }

   public TntTimer() {
      super("module.tnttimer.name", ModuleCategory.EFFECTS);
      this.setup(this.onlyVisible);
   }

   @EventHandler
   public void onDraw(DrawEvent event) {
      if (!this.isEnabled() || mc.level == null || mc.player == null) {
         return;
      }

      GuiGraphics context = event.getDrawContext();
      Matrix3x2fStack matrix = context.pose();
      FontRenderer font = Fonts.getSize(13);
      Vec3 camPos = mc.gameRenderer.getMainCamera().position();

      for (Entity entity : mc.level.entitiesForRendering()) {
         if (!(entity instanceof PrimedTnt tnt)) {
            continue;
         }
         Vec3 targetPt = MathUtil.interpolate(tnt).add(0.0, 0.9, 0.0);
         if (this.onlyVisible.isValue()) {
            var hit = mc.level.clip(new ClipContext(camPos, targetPt, Block.COLLIDER, Fluid.NONE, mc.player));
            if (hit.getType() != Type.MISS && camPos.distanceToSqr(hit.getLocation()) < camPos.distanceToSqr(targetPt) - 0.35) {
               continue;
            }
         }
         Vec3 screen = ProjectionUtil.worldSpaceToScreenSpace(targetPt);
         if (screen.z <= 0.0 || screen.z >= 1.0) {
            continue;
         }

         int fuse = Math.max(0, tnt.getFuse());
         float seconds = fuse / 20.0F;
         int color = seconds <= 1.2F ? 0xFFFF5555 : (seconds <= 2.5F ? 0xFFFACC15 : 0xFF4ADE80);
         String text = String.format(Locale.US, "%.1fs", seconds);
         float w = font.getStringWidth(text) + 8.0F;
         float h = 13.0F;
         float x = (float)screen.x - w / 2.0F;
         float y = (float)screen.y - h;

         rectangle.render(
            ShapeProperties.create(matrix, x, y, w, h)
               .round(3.0F)
               .thickness(1.0F)
               .outlineColor(color)
               .color(0xCC0D1017)
               .build()
         );
         font.drawString(matrix, text, x + 4.0F, y + 3.5F, color);
      }
   }
}
