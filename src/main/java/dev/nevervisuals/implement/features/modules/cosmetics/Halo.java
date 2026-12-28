package dev.nevervisuals.implement.features.modules.cosmetics;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.Render3DUtil;
import dev.nevervisuals.base.util.render.cosmetics.CosmeticStyleData;
import net.minecraft.world.phys.Vec3;

public class Halo extends Module {
   public final SelectSetting style = new SelectSetting("setting.halo.style.name", "setting.halo.style.desc")
      .value("Halo", "Crown", "Starlight", "Lexora Nimb")
      .selected("Halo");
   public final ValueSetting radius = new ValueSetting("setting.halo.radius.name", "setting.halo.radius.desc")
      .setValue(1.0F)
      .range(0.6F, 1.5F)
      .visible(() -> !this.style.isSelected("Lexora Nimb"));
   public final ValueSetting height = new ValueSetting("setting.halo.height.name", "setting.halo.height.desc")
      .setValue(0.22F)
      .range(0.05F, 0.5F);
   public final ValueSetting rotateSpeed = new ValueSetting("setting.halo.speed.name", "setting.halo.speed.desc")
      .setValue(1.0F)
      .range(-3.0F, 3.0F);
   public final BooleanSetting glow = new BooleanSetting("Glow", "Enable halo glow layer").setValue(true);
   public final BooleanSetting rainbow = new BooleanSetting("Rainbow", "Cycle halo color").setValue(false);
   public final BooleanSetting showOnFriends = new BooleanSetting("setting.halo.friends.name", "setting.halo.friends.desc").setValue(true);
   public final ColorSetting color = new ColorSetting("setting.halo.color.name", "setting.halo.color.desc").value(0xFFFDE047);

   // Lexora Nimb settings
   public final BooleanSetting showFirstPerson = new BooleanSetting("setting.halo.firstperson.name", "setting.halo.firstperson.desc")
      .setValue(false)
      .visible(() -> this.style.isSelected("Lexora Nimb"));
   public final ValueSetting nimbRadius = new ValueSetting("setting.halo.nimbradius.name", "setting.halo.nimbradius.desc")
      .setValue(0.45F)
      .range(0.2F, 1.5F)
      .visible(() -> this.style.isSelected("Lexora Nimb"));
   public final SelectSetting nimbColorSource = new SelectSetting("setting.halo.nimbcolorsrc.name", "setting.halo.nimbcolorsrc.desc")
      .value("Client", "Custom")
      .selected("Client")
      .visible(() -> this.style.isSelected("Lexora Nimb"));
   public final SelectSetting nimbColorMode = new SelectSetting("setting.halo.nimbcolormode.name", "setting.halo.nimbcolormode.desc")
      .value("Single", "Gradient")
      .selected("Gradient")
      .visible(() -> this.style.isSelected("Lexora Nimb") && this.nimbColorSource.isSelected("Custom"));
   public final ColorSetting nimbColor1 = new ColorSetting("setting.halo.nimbcolor1.name", "setting.halo.nimbcolor1.desc")
      .value(0xFFD4BFFF)
      .visible(() -> this.style.isSelected("Lexora Nimb") && this.nimbColorSource.isSelected("Custom"));
   public final ColorSetting nimbColor2 = new ColorSetting("setting.halo.nimbcolor2.name", "setting.halo.nimbcolor2.desc")
      .value(0xFF87B3FF)
      .visible(() -> this.style.isSelected("Lexora Nimb") && this.nimbColorSource.isSelected("Custom") && this.nimbColorMode.isSelected("Gradient"));

   public static Halo getInstance() {
      return Instance.get(Halo.class);
   }

   public Halo() {
      super("module.halo.name", ModuleCategory.COSMETICS);
      this.setup(
         this.style, this.radius, this.height, this.rotateSpeed, this.glow, this.rainbow, this.showOnFriends, this.color,
         this.showFirstPerson, this.nimbRadius, this.nimbColorSource, this.nimbColorMode, this.nimbColor1, this.nimbColor2
      );
   }

   public int getNimbColor1() {
      return this.nimbColorSource.isSelected("Custom") ? this.nimbColor1.getColor() : ColorUtil.getClientColor();
   }

   public int getNimbColor2() {
      if (this.nimbColorSource.isSelected("Custom")) {
         return this.nimbColorMode.isSelected("Gradient") ? this.nimbColor2.getColor() : this.nimbColor1.getColor();
      }
      return ColorUtil.getClientColorFade(180);
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent event) {
      if (!this.isEnabled() || !this.style.isSelected("Lexora Nimb") || !this.showFirstPerson.isValue()) {
         return;
      }
      if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) {
         return;
      }
      float r = this.nimbRadius.getValue();
      float bob = (float)Math.sin(System.currentTimeMillis() / 400.0) * 0.04F;
      Vec3 center = mc.player.getEyePosition(event.getPartialTicks()).add(0.0, 0.35 + this.height.getValue() + bob, 0.0);
      int c1 = this.getNimbColor1();
      int c2 = this.getNimbColor2();
      var pose = event.getStack().last();
      int segs = 36;
      for (int i = 0; i < segs; i++) {
         double a0 = (i * Math.PI * 2.0) / segs;
         double a1 = ((i + 1) * Math.PI * 2.0) / segs;
         float t0 = (float)(0.5 + 0.5 * Math.sin(a0 + System.currentTimeMillis() * 0.002 * this.rotateSpeed.getValue()));
         float t1 = (float)(0.5 + 0.5 * Math.sin(a1 + System.currentTimeMillis() * 0.002 * this.rotateSpeed.getValue()));
         Vec3 p0 = center.add(Math.cos(a0) * r, 0.0, Math.sin(a0) * r);
         Vec3 p1 = center.add(Math.cos(a1) * r, 0.0, Math.sin(a1) * r);
         Render3DUtil.drawLine(pose, p0, p1, ColorUtil.overCol(c1, c2, t0), ColorUtil.overCol(c1, c2, t1), 3.0F, true);
      }
   }

   public CosmeticStyleData toCosmeticData() {
      float sz = this.style.isSelected("Lexora Nimb") ? this.nimbRadius.getValue() / 0.45F : this.radius.getValue();
      int col = this.style.isSelected("Lexora Nimb") ? this.getNimbColor1() : this.color.getColor();
      return new CosmeticStyleData(this.style.getSelected(), col, this.rainbow.isValue(), sz);
   }
}
