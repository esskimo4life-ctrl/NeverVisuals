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
      .value("Halo", "Crown", "Starlight", "Nimb")
      .selected("Halo");
   public final ValueSetting radius = new ValueSetting("setting.halo.radius.name", "setting.halo.radius.desc")
      .setValue(1.0F)
      .range(0.6F, 1.5F)
      .visible(() -> !this.style.isSelected("Nimb"));
   public final ValueSetting height = new ValueSetting("setting.halo.height.name", "setting.halo.height.desc")
      .setValue(0.22F)
      .range(0.05F, 0.5F);
   public final ValueSetting rotateSpeed = new ValueSetting("setting.halo.speed.name", "setting.halo.speed.desc")
      .setValue(1.0F)
      .range(-3.0F, 3.0F);
   public final BooleanSetting glow = new BooleanSetting("setting.halo.glow.name", "setting.halo.glow.desc").setValue(true);
   public final BooleanSetting rainbow = new BooleanSetting("setting.halo.rainbow.name", "setting.halo.rainbow.desc").setValue(false);
   public final BooleanSetting showOnFriends = new BooleanSetting("setting.halo.friends.name", "setting.halo.friends.desc").setValue(true);
   public final ColorSetting color = new ColorSetting("setting.halo.color.name", "setting.halo.color.desc").value(0xFFFDE047);

   // Nimb settings
   public final BooleanSetting showFirstPerson = new BooleanSetting("setting.halo.firstperson.name", "setting.halo.firstperson.desc")
      .setValue(false)
      .visible(() -> this.style.isSelected("Nimb"));
   public final ValueSetting nimbRadius = new ValueSetting("setting.halo.nimbradius.name", "setting.halo.nimbradius.desc")
      .setValue(0.45F)
      .range(0.2F, 1.5F)
      .visible(() -> this.style.isSelected("Nimb"));
   public final SelectSetting nimbColorSource = new SelectSetting("setting.halo.nimbcolorsrc.name", "setting.halo.nimbcolorsrc.desc")
      .value("Client", "Custom")
      .selected("Client")
      .visible(() -> this.style.isSelected("Nimb"));
   public final SelectSetting nimbColorMode = new SelectSetting("setting.halo.nimbcolormode.name", "setting.halo.nimbcolormode.desc")
      .value("Single", "Gradient")
      .selected("Gradient")
      .visible(() -> this.style.isSelected("Nimb") && this.nimbColorSource.isSelected("Custom"));
   public final ColorSetting nimbColor1 = new ColorSetting("setting.halo.nimbcolor1.name", "setting.halo.nimbcolor1.desc")
      .value(0xFFD4BFFF)
      .visible(() -> this.style.isSelected("Nimb") && this.nimbColorSource.isSelected("Custom"));
   public final ColorSetting nimbColor2 = new ColorSetting("setting.halo.nimbcolor2.name", "setting.halo.nimbcolor2.desc")
      .value(0xFF87B3FF)
      .visible(() -> this.style.isSelected("Nimb") && this.nimbColorSource.isSelected("Custom") && this.nimbColorMode.isSelected("Gradient"));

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
      if (!this.isEnabled() || !this.style.isSelected("Nimb") || !this.showFirstPerson.isValue()) {
         return;
      }
      if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) {
         return;
      }
      float r = this.nimbRadius.getValue() * 0.88F;
      float h = 0.055F;
      float bob = (float)Math.sin(System.currentTimeMillis() / 400.0) * 0.04F;
      Vec3 center = mc.player.getEyePosition(event.getPartialTicks()).add(0.0, 0.35 + this.height.getValue() + bob, 0.0);
      int c1 = this.getNimbColor1();
      int c2 = this.getNimbColor2();
      var pose = event.getStack().last();
      double rot = (System.currentTimeMillis() * 0.001) * this.rotateSpeed.getValue();
      double cos = Math.cos(rot);
      double sin = Math.sin(rot);
      double[][] local = {{-r, -r}, {r, -r}, {r, r}, {-r, r}};
      Vec3[] bot = new Vec3[4];
      Vec3[] top = new Vec3[4];
      for (int i = 0; i < 4; i++) {
         double rx = local[i][0] * cos - local[i][1] * sin;
         double rz = local[i][0] * sin + local[i][1] * cos;
         bot[i] = center.add(rx, -h * 0.5, rz);
         top[i] = center.add(rx, h * 0.5, rz);
      }
      for (int i = 0; i < 4; i++) {
         int next = (i + 1) & 3;
         int colA = (i & 1) == 0 ? c1 : c2;
         int colB = (next & 1) == 0 ? c1 : c2;
         Render3DUtil.drawLine(pose, bot[i], bot[next], colA, colB, 3.0F, true);
         Render3DUtil.drawLine(pose, top[i], top[next], colB, colA, 3.0F, true);
         Render3DUtil.drawLine(pose, bot[i], top[i], colA, colB, 3.0F, true);
      }
   }

   public CosmeticStyleData toCosmeticData() {
      float sz = this.style.isSelected("Nimb") ? this.nimbRadius.getValue() / 0.45F : this.radius.getValue();
      int col = this.style.isSelected("Nimb") ? this.getNimbColor1() : this.color.getColor();
      return new CosmeticStyleData(this.style.getSelected(), col, this.rainbow.isValue(), sz);
   }
}
